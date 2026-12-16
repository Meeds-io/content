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

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.Container;
import org.exoplatform.portal.config.model.ModelObject;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.localization.LocaleContextInfoUtils;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.SiteType;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.resources.LocaleConfig;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.services.resources.LocaleContextInfo;
import org.exoplatform.services.security.Identity;

import io.meeds.content.block.constant.ContentBlockScope;
import io.meeds.content.block.model.ContentBlock;
import io.meeds.content.block.plugin.LanguageSwitcherBlockTypePlugin;
import io.meeds.content.block.storage.ContentBlockStorage;
import io.meeds.layout.service.LayoutDraftService;
import io.meeds.social.cms.utils.PageContentBlockUtils;
import io.meeds.social.util.JsonUtils;

/**
 * The blocks whose window is in a site's layout, such as its top bar: they
 * belong to the site, which their rights are read from, and the Language
 * Switcher's languages become the site's own while its window is in the
 * published layout.
 */
@Service
public class ContentBlockSiteService {

  /** The site property holding the languages a site offers, in their order */
  public static final String  SITE_LANGUAGES_PROPERTY = LocaleContextInfoUtils.SITE_LANGUAGES_PROPERTY;

  private static final Log    LOG                     = ExoLogger.getLogger(ContentBlockSiteService.class);

  @Autowired
  private LayoutService       layoutService;

  @Autowired
  private UserACL             userAcl;

  @Autowired
  private LocaleConfigService localeConfigService;

  @Autowired
  private ContentBlockStorage contentBlockStorage;

  @Autowired
  private ContentBlockWriter  contentBlockWriter;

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
   * Writes the settings of a Language Switcher of a site's published layout
   * with the languages of the site, in one transaction: neither is written
   * without the other.
   *
   * @param  block    a block
   * @param  settings the settings to store, as validated
   * @return          the block written, null when the block is not a Language
   *                  Switcher of a site's published layout: nothing is
   *                  written then
   */
  public ContentBlock writeWithSiteLanguages(ContentBlock block, Map<String, Object> settings) {
    SiteKey siteKey = getPublishedSwitcherSite(block);
    if (siteKey == null) {
      return null;
    }
    ContentBlock[] written = new ContentBlock[1];
    try {
      layoutService.updateSiteProperty(siteKey,
                                       SITE_LANGUAGES_PROPERTY,
                                       toSiteLanguages(settings),
                                       () -> written[0] = contentBlockWriter.writeBlock(block.name(),
                                                                                        JsonUtils.toJsonString(settings)));
    } finally {
      contentBlockStorage.evictBlock(block.name());
    }
    return written[0];
  }

  /**
   * Gives a site the languages of the Language Switcher its layout holds, or
   * none when it holds none: the site then shows each signed-in user's own
   * language again. Called once a site's layout changed.
   *
   * @param siteKey the site whose layout changed
   */
  public void updateSiteLanguages(SiteKey siteKey) {
    PortalConfig site = siteKey == null || siteKey.getType() == SiteType.DRAFT ? null : layoutService.getPortalConfig(siteKey);
    if (site == null || site.getPortalLayout() == null) {
      return;
    }
    String languages = getSwitcherLanguages(site);
    if (!Objects.equals(languages, site.getProperty(SITE_LANGUAGES_PROPERTY))) {
      layoutService.updateSiteProperty(siteKey, SITE_LANGUAGES_PROPERTY, languages, null);
    }
  }

  private String getSwitcherLanguages(PortalConfig site) {
    ContentBlock block = findFirstSwitcher(site.getPortalLayout());
    if (block == null) {
      return null;
    }
    @SuppressWarnings("unchecked")
    Map<String, Object> settings = JsonUtils.fromJsonString(block.settings(), Map.class);
    return toSiteLanguages(settings);
  }

  /**
   * @return the first Language Switcher met walking the layout top to bottom,
   *         so that with two of them the site's languages do not depend on an
   *         iteration order
   */
  private ContentBlock findFirstSwitcher(ModelObject node) {
    if (node instanceof Application application) {
      String name = readWidgetSettingName(application);
      ContentBlock block = StringUtils.isBlank(name) ? null : contentBlockStorage.getBlock(name);
      return block != null && LanguageSwitcherBlockTypePlugin.TYPE.equals(block.type()) ? block : null;
    } else if (node instanceof Container container && container.getChildren() != null) {
      for (ModelObject child : container.getChildren()) {
        ContentBlock block = findFirstSwitcher(child);
        if (block != null) {
          return block;
        }
      }
    }
    return null;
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

  private SiteKey getPublishedSwitcherSite(ContentBlock block) {
    if (!LanguageSwitcherBlockTypePlugin.TYPE.equals(block.type())) {
      return null;
    }
    PortalConfig site = getSite(block);
    // A switcher added to a draft only rules nothing until it is published
    return site != null && site.getPortalLayout() != null
           && PageContentBlockUtils.hasWidgetWithSettingName(layoutService, site.getPortalLayout(), block.name())
                                                                                                                   ? new SiteKey(site.getType(),
                                                                                                                                 site.getName())
                                                                                                                   : null;
  }

  /**
   * @return the platform languages of the settings, in their order, joined
   *         by commas; null with fewer than two of them, so that a switcher
   *         hidden for offering one language leaves the site as it is
   *         without one
   */
  private String toSiteLanguages(Map<String, Object> settings) {
    Object value = settings == null ? null : settings.get(LanguageSwitcherBlockTypePlugin.LANGUAGES);
    if (!(value instanceof Collection<?> languages)) {
      return null;
    }
    Collection<LocaleConfig> configs = localeConfigService.getLocalConfigs();
    List<Locale> configuredLocales = configs == null ? List.of() : configs.stream().map(LocaleConfig::getLocale).toList();
    List<String> siteLanguages = new ArrayList<>();
    for (Object language : languages) {
      Locale locale = language instanceof String name ? LocaleContextInfoUtils.getConfiguredLocale(name, configuredLocales) : null;
      String siteLanguage = locale == null ? null : LocaleContextInfo.getLocaleAsString(locale);
      if (siteLanguage != null && !siteLanguages.contains(siteLanguage)) {
        siteLanguages.add(siteLanguage);
      } else if (siteLanguage == null) {
        LOG.debug("Language {} of a language switcher isn't a platform language, the site doesn't offer it", language);
      }
    }
    return siteLanguages.size() < 2 ? null : StringUtils.join(siteLanguages, ',');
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
