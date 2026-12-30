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
package io.meeds.content.block.portlet;

import javax.portlet.PortletConfig;
import javax.portlet.PortletException;
import javax.portlet.PortletPreferences;
import javax.portlet.RenderRequest;
import javax.portlet.RenderResponse;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.portal.application.PortalRequestContext;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.rest.api.RestUtils;

import io.meeds.content.block.service.ContentBlockCopyService;
import io.meeds.content.block.service.ContentBlockService;
import io.meeds.content.block.service.ContentBlockSiteService;
import io.meeds.social.portlet.CMSPortlet;

/**
 * The portlet of every page builder application kept as a block: declared
 * once per block type, which its <code>block-type</code> parameter names. The
 * render that binds the window to its page creates its block. A render opens
 * no transaction, which {@link ContentBlockService#initBlock(String, String)}
 * requires.
 */
public class BlockPortlet extends CMSPortlet {

  public static final String         BLOCK_TYPE_PARAM = "block-type";

  private static ContentBlockService contentBlockService;

  private static ContentBlockCopyService contentBlockCopyService;

  private static ContentBlockSiteService contentBlockSiteService;

  private String                     blockType;

  @Override
  public void init(PortletConfig config) throws PortletException {
    super.init(config);
    this.contentType = ContentBlockService.CONTENT_TYPE;
    this.blockType = config.getInitParameter(BLOCK_TYPE_PARAM);
  }

  @Override
  protected void postSettingInit(PortletPreferences preferences, String name) {
    getContentBlockService().initBlock(name, blockType, getLayoutSite(name));
    // A copied window holds the content of the block it was copied from: its
    // own block is created from it, once
    String data = preferences == null ? null : preferences.getValue(DATA_INIT_PREFERENCE_NAME, null);
    if (StringUtils.isNotBlank(data)) {
      getContentBlockCopyService().importBlock(name, data, RestUtils.getCurrentUserIdentityId());
      savePreference(DATA_INIT_PREFERENCE_NAME, null);
    } else {
      getContentBlockService().updateSiteProperty(name);
    }
  }

  /**
   * The view's edit button follows the right the block's save is checked
   * against: the site's edit right for a block of a site layout, the page
   * content right otherwise. The render asks it before
   * {@link #setViewRequestAttributes(String, RenderRequest, RenderResponse)},
   * so the block is ensured first.
   */
  @Override
  protected boolean canEdit(String name, Identity userAclIdentity) {
    ensureBlock(name);
    return getContentBlockService().hasEditPermission(name, userAclIdentity);
  }

  @Override
  protected void setViewRequestAttributes(String name, RenderRequest request, RenderResponse response) {
    ensureBlock(name);
  }

  private void ensureBlock(String name) {
    if (getContentBlockService().getBlock(name) == null) {
      // The window was bound to its page by a render that did not reach the
      // creation of its block
      getContentBlockService().initBlock(name, blockType, getLayoutSite(name));
    }
  }

  /**
   * @return the live site whose layout holds the window, such as its top bar,
   *         null for a window of a page
   */
  private SiteKey getLayoutSite(String name) {
    PortalRequestContext requestContext = PortalRequestContext.getCurrentInstance();
    return requestContext == null ? null
                                  : getContentBlockSiteService().getLayoutSite(name,
                                                                               requestContext.getSiteKey(),
                                                                               requestContext.getRemoteUser());
  }

  private static ContentBlockSiteService getContentBlockSiteService() {
    if (contentBlockSiteService == null) {
      contentBlockSiteService = ExoContainerContext.getService(ContentBlockSiteService.class);
    }
    return contentBlockSiteService;
  }

  private static ContentBlockCopyService getContentBlockCopyService() {
    if (contentBlockCopyService == null) {
      contentBlockCopyService = ExoContainerContext.getService(ContentBlockCopyService.class);
    }
    return contentBlockCopyService;
  }

  private static ContentBlockService getContentBlockService() {
    if (contentBlockService == null) {
      contentBlockService = ExoContainerContext.getService(ContentBlockService.class);
    }
    return contentBlockService;
  }

}
