/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */
package io.meeds.content.block.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.apache.commons.collections4.MapUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.Container;
import org.exoplatform.portal.config.model.ModelObject;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.SiteType;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.Identity;

import io.meeds.content.block.constant.ContentBlockScope;
import io.meeds.content.block.model.ContentBlock;
import io.meeds.content.block.plugin.SiteBlockTypePlugin;
import io.meeds.content.block.storage.ContentBlockStorage;
import io.meeds.layout.service.LayoutDraftService;
import io.meeds.social.cms.utils.PageContentBlockUtils;
import io.meeds.social.util.JsonUtils;

/**
 * The blocks whose window is in a site's layout, such as its top bar: they
 * belong to the site, which their rights are read from, and some rule it while
 * their window is in the published layout, as {@link SiteBlockTypePlugin} says.
 */
@Service
public class ContentBlockSiteService {

  private static final Log    LOG                     = ExoLogger.getLogger(ContentBlockSiteService.class);

  @Autowired
  private LayoutService       layoutService;

  @Autowired
  private UserACL             userAcl;

  @Autowired
  private ContentBlockStorage contentBlockStorage;

  @Autowired
  private ContentBlockWriter  contentBlockWriter;

  @Autowired
  private List<SiteBlockTypePlugin> siteBlockTypePlugins;

  @Autowired(required = false)
  private LayoutDraftService  layoutDraftService;

  /**
   * @param  name         the name of a window's block
   * @param  renderedSite the site whose page renders the window, a draft of a
   *                        site included
   * @param  username     the user rendering it
   * @return              the live site whose layout holds the window, null
   *                      when the window is in a page's layout
   */
  public SiteKey getLayoutSite(String name, SiteKey renderedSite, String username) {
    PortalConfig site = renderedSite == null ? null : layoutService.getPortalConfig(renderedSite);
    if (site == null || site.getPortalLayout() == null
        || !PageContentBlockUtils.hasWidgetWithSettingName(layoutService, site.getPortalLayout(), name)) {
      return null;
    } else if (PortalConfig.DRAFT.equals(site.getType())) {
      // A site's draft is published back over its site: its windows keep the
      // name of their block
      return layoutDraftService == null ? null : layoutDraftService.getLiveSiteKey(site, username);
    } else {
      return new SiteKey(site.getType(), site.getName());
    }
  }

  /**
   * @param  block a block
   * @return       true when the block belongs to a site that exists
   */
  public boolean isBoundToSite(ContentBlock block) {
    return getSite(block) != null;
  }

  /**
   * @param  block    a block of a site
   * @param  identity the reader, null when anonymous
   * @return          true when the reader may view the site
   */
  public boolean hasAccessPermission(ContentBlock block, Identity identity) {
    PortalConfig site = getSite(block);
    return site != null && userAcl.hasAccessPermission(site, identity);
  }

  /**
   * @param  block    a block of a site
   * @param  identity the writer
   * @return          true when the writer may edit the site
   */
  public boolean hasEditPermission(ContentBlock block, Identity identity) {
    PortalConfig site = getSite(block);
    return identity != null && site != null && userAcl.hasEditPermission(site, identity);
  }

  /**
   * Writes the settings of a block that rules its site with the property it
   * gives the site, in one transaction: neither is written without the other.
   *
   * @param  block    a block
   * @param  settings the settings to store, as validated
   * @return          the block written, null when the block doesn't rule its
   *                  site, being of another type or not the first of its type in
   *                  the published layout: nothing is written then
   */
  public ContentBlock writeWithSiteProperty(ContentBlock block, Map<String, Object> settings) {
    SiteBlockTypePlugin plugin = getSiteBlockTypePlugin(block.type());
    SiteKey siteKey = plugin == null ? null : getRuledSite(block);
    if (siteKey == null) {
      return null;
    }
    ContentBlock[] written = new ContentBlock[1];
    try {
      layoutService.updateSiteProperty(siteKey,
                                       plugin.getSiteProperty(),
                                       plugin.toSiteProperty(block, settings),
                                       () -> written[0] = contentBlockWriter.writeBlock(block.name(),
                                                                                        JsonUtils.toJsonString(settings)));
    } finally {
      contentBlockStorage.evictBlock(block.name());
    }
    return written[0];
  }

  /**
   * Gives a site the properties of the blocks its layout holds, and removes
   * those of the blocks it doesn't hold anymore. Called once a site's layout
   * changed.
   *
   * @param siteKey the site whose layout changed
   */
  public void updateSiteProperties(SiteKey siteKey) {
    PortalConfig site = siteKey == null || siteKey.getType() == SiteType.DRAFT ? null : layoutService.getPortalConfig(siteKey);
    if (site == null || site.getPortalLayout() == null) {
      return;
    }
    for (SiteBlockTypePlugin plugin : siteBlockTypePlugins) {
      try {
        updateSiteProperty(siteKey, site, plugin);
      } catch (RuntimeException e) {
        // The property of another block doesn't depend on this one
        LOG.warn("The property {} of site {} could not be updated after its layout changed", plugin.getSiteProperty(), siteKey, e);
      }
    }
  }

  /**
   * Gives the site of a block just created, or filled with the content of the
   * block it is a copy of, the property it gives it: its window may have been
   * published before its first render created the block. The render goes on
   * whatever happens here.
   *
   * @param block a block
   */
  public void updateSiteProperty(ContentBlock block) {
    if (block != null && getSiteBlockTypePlugin(block.type()) != null && block.scope() == ContentBlockScope.SITE) {
      try {
        updateSiteProperties(new SiteKey(block.siteType(), block.siteName()));
      } catch (RuntimeException e) {
        LOG.warn("The properties of the site of block {} could not be updated", block.name(), e);
      }
    }
  }

  private void updateSiteProperty(SiteKey siteKey, PortalConfig site, SiteBlockTypePlugin plugin) {
    Application window = findFirstWindow(site.getPortalLayout(), plugin);
    ContentBlock block = window == null ? null : getBlock(window);
    Map<String, Object> settings = block == null ? null : parseSettings(block);
    String storedValue = site.getProperty(plugin.getSiteProperty());
    String value = null;
    if (MapUtils.isNotEmpty(settings)) {
      value = plugin.toSiteProperty(block, settings);
    } else if (window != null) {
      // Never saved. Until its first render creates its block, the property the
      // site has, such as the one it was copied with, is kept. Afterwards the
      // type tells: the block may replace a configured one
      boolean kept = storedValue != null && (block == null || plugin.isSitePropertyKept());
      value = kept ? storedValue : plugin.toSiteProperty(block, null);
    }
    if (!Objects.equals(value, storedValue)) {
      layoutService.updateSiteProperty(siteKey, plugin.getSiteProperty(), value, null);
    }
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> parseSettings(ContentBlock block) {
    return JsonUtils.fromJsonString(block.settings(), Map.class);
  }

  private SiteBlockTypePlugin getSiteBlockTypePlugin(String type) {
    return siteBlockTypePlugins.stream().filter(plugin -> plugin.getType().equals(type)).findFirst().orElse(null);
  }

  /**
   * @return the first window of the type met walking the layout top to bottom,
   *         so that with two of them the site's property does not depend on an
   *         iteration order
   */
  private Application findFirstWindow(ModelObject node, SiteBlockTypePlugin plugin) {
    if (node instanceof Application application) {
      return isWindowOf(application, plugin) ? application : null;
    } else if (node instanceof Container container && container.getChildren() != null) {
      for (ModelObject child : container.getChildren()) {
        Application window = findFirstWindow(child, plugin);
        if (window != null) {
          return window;
        }
      }
    }
    return null;
  }

  private boolean isWindowOf(Application application, SiteBlockTypePlugin plugin) {
    ContentBlock block = getBlock(application);
    if (block != null) {
      return plugin.getType().equals(block.type());
    }
    try {
      return application.getState() != null && plugin.getContentId().equals(layoutService.getId(application.getState()));
    } catch (Exception e) {
      LOG.debug("Cannot read the content of application {}", application.getStorageId(), e);
      return false;
    }
  }

  private ContentBlock getBlock(Application application) {
    String name = readWidgetSettingName(application);
    return StringUtils.isBlank(name) ? null : contentBlockStorage.getBlock(name);
  }

  /** Reads the window's block name as social's PageContentBlockUtils does */
  private String readWidgetSettingName(Application application) {
    try {
      Portlet preferences = layoutService.load(application.getState());
      return preferences == null ? null : preferences.getValue(PageContentBlockUtils.WIDGET_SETTING_NAME_PREFERENCE);
    } catch (Exception e) {
      LOG.debug("Cannot load the preferences of application {}", application.getStorageId(), e);
      return null;
    }
  }

  private SiteKey getRuledSite(ContentBlock block) {
    PortalConfig site = getSite(block);
    if (site == null || site.getPortalLayout() == null) {
      return null;
    }
    // Only the first block of the type of the published layout rules the site:
    // one added to a draft rules nothing until it is published, and a second one
    // leaves the first one's rules as they are
    Application firstWindow = findFirstWindow(site.getPortalLayout(), getSiteBlockTypePlugin(block.type()));
    return firstWindow != null && block.name().equals(readWidgetSettingName(firstWindow)) ? new SiteKey(site.getType(), site.getName()) : null;
  }

  private PortalConfig getSite(ContentBlock block) {
    if (block == null || block.scope() != ContentBlockScope.SITE
        || StringUtils.isBlank(block.siteType())
        || StringUtils.isBlank(block.siteName())) {
      return null;
    }
    return layoutService.getPortalConfig(new SiteKey(block.siteType(), block.siteName()));
  }

}
