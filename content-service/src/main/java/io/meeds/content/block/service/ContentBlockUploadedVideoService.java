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

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.Container;
import org.exoplatform.portal.config.model.ModelObject;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.page.PageContext;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.services.security.Identity;

import io.meeds.content.block.model.ContentBlock;
import io.meeds.content.block.model.ContentBlockSchema;
import io.meeds.content.block.util.ContentBlockSettingsUtils;
import io.meeds.social.cms.utils.PageContentBlockUtils;

/**
 * Tells whether the blocks of a page, of a section of it or of a site hold an
 * uploaded video, which a template made from them does not include
 */
@Service
public class ContentBlockUploadedVideoService {

  private static final String DRAFT_SEPARATOR = "_draft_";

  @Autowired
  private ContentBlockService     contentBlockService;

  @Autowired
  private ContentBlockCopyService contentBlockCopyService;

  @Autowired
  private LayoutService           layoutService;

  @Autowired
  private UserACL                 userAcl;

  /**
   * @param  pageReference           the reference of a page, or of its draft
   * @param  containerId             the storage id of a section of the page,
   *                                   or nothing for the whole page
   * @param  identity                the user who asks
   * @return                         whether a block shown in the page, or in
   *                                 the section, holds an uploaded video
   * @throws ObjectNotFoundException when the page or the section does not
   *                                   exist, or the user may not edit the page
   */
  public boolean hasUploadedVideoInPage(String pageReference,
                                        String containerId,
                                        Identity identity) throws ObjectNotFoundException {
    PageKey pageKey = toPageKey(pageReference);
    Page page = pageKey == null ? null : layoutService.getPage(pageKey);
    if (page == null || identity == null || !userAcl.hasEditPermission(page, identity)) {
      throw new ObjectNotFoundException("Page not found");
    }
    ModelObject root = StringUtils.isBlank(containerId) ? page : findContainer(page, containerId);
    if (root == null) {
      throw new ObjectNotFoundException("Section not found");
    }
    // A window names its block: only a block of this very page counts
    String blocksPageReference = getBlocksPageReference(pageReference, identity);
    // The copy of a block of a site template takes its uploaded videos
    if (contentBlockCopyService.isTemplatePage(blocksPageReference)) {
      return false;
    }
    return PageContentBlockUtils.collectWidgetSettingNames(layoutService, root)
                                .stream()
                                .filter(name -> StringUtils.equals(contentBlockService.getPageReference(name),
                                                                   blocksPageReference))
                                .anyMatch(this::holdsUploadedVideo);
  }

  /**
   * @param  siteId                  the id of a site
   * @param  identity                the user who asks
   * @return                         whether a block shown in a page of the
   *                                 site, or in the site's layout, holds an
   *                                 uploaded video
   * @throws ObjectNotFoundException when the site does not exist or the user
   *                                   may not edit it
   */
  public boolean hasUploadedVideoInSite(long siteId, Identity identity) throws ObjectNotFoundException {
    PortalConfig site = layoutService.getPortalConfig(siteId);
    if (site == null || identity == null || !userAcl.hasEditPermission(site, identity)) {
      throw new ObjectNotFoundException("Site not found");
    }
    String sitePrefix = site.getType() + "::" + site.getName() + "::";
    // The windows of the site's layout and of each of its pages: a window
    // names its block, and only a block of a page of this site, or of this
    // site's layout, counts
    Set<String> names = new HashSet<>();
    if (site.getPortalLayout() != null) {
      names.addAll(PageContentBlockUtils.collectWidgetSettingNames(layoutService, site.getPortalLayout()));
    }
    for (PageContext pageContext : layoutService.findPages(new SiteKey(site.getType(), site.getName()))) {
      // The draft of a page is not part of the site: a template takes none
      Page page = StringUtils.contains(pageContext.getKey().getName(), DRAFT_SEPARATOR) ? null :
                                                                                         layoutService.getPage(pageContext.getKey());
      if (page != null) {
        names.addAll(PageContentBlockUtils.collectWidgetSettingNames(layoutService, page));
      }
    }
    return names.stream()
                .filter(name -> StringUtils.startsWith(contentBlockService.getPageReference(name), sitePrefix)
                                || isBlockOfSiteLayout(name, site))
                .anyMatch(this::holdsUploadedVideo);
  }

  /**
   * A block of a site's layout, such as its top bar, is bound to the site and
   * to no page: only such a block records a site
   */
  private boolean isBlockOfSiteLayout(String name, PortalConfig site) {
    ContentBlock block = contentBlockService.getBlock(name);
    return block != null
           && StringUtils.equalsIgnoreCase(block.siteType(), site.getType())
           && StringUtils.equals(block.siteName(), site.getName());
  }

  /**
   * The blocks of a draft are bound to its page: the draft of the user who
   * asks is the page's, and no other name is read as a draft
   */
  private String getBlocksPageReference(String pageReference, Identity identity) {
    return StringUtils.removeEnd(pageReference, DRAFT_SEPARATOR + identity.getUserId());
  }

  private boolean holdsUploadedVideo(String name) {
    ContentBlock block = contentBlockService.getBlock(name);
    ContentBlockSchema schema = block == null ? null : contentBlockService.getSchema(block.type());
    if (schema == null) {
      return false;
    }
    List<Map<String, Object>> videos = ContentBlockSettingsUtils.getVideos(schema, contentBlockService.getStoredSettings(name));
    return videos.stream().anyMatch(video -> video.get(ContentBlockSettingsUtils.IMAGE_FILE_ID) != null);
  }

  private Container findContainer(Container container, String containerId) {
    if (StringUtils.equals(container.getStorageId(), containerId)) {
      return container;
    }
    if (container.getChildren() == null) {
      return null;
    }
    return container.getChildren()
                    .stream()
                    .filter(Container.class::isInstance)
                    .map(child -> findContainer((Container) child, containerId))
                    .filter(Objects::nonNull)
                    .findFirst()
                    .orElse(null);
  }

  private PageKey toPageKey(String pageReference) {
    try {
      return StringUtils.isBlank(pageReference) ? null : PageKey.parse(pageReference);
    } catch (RuntimeException e) {
      return null;
    }
  }

}
