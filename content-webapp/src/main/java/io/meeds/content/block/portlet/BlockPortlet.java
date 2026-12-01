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

import org.exoplatform.container.ExoContainerContext;

import io.meeds.content.block.service.ContentBlockService;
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

  private String                     blockType;

  @Override
  public void init(PortletConfig config) throws PortletException {
    super.init(config);
    this.contentType = ContentBlockService.CONTENT_TYPE;
    this.blockType = config.getInitParameter(BLOCK_TYPE_PARAM);
  }

  @Override
  protected void postSettingInit(PortletPreferences preferences, String name) {
    getContentBlockService().initBlock(name, blockType);
  }

  @Override
  protected void setViewRequestAttributes(String name, RenderRequest request, RenderResponse response) {
    if (getContentBlockService().getBlock(name) == null) {
      // The window was bound to its page by a render that did not reach the
      // creation of its block
      getContentBlockService().initBlock(name, blockType);
    }
    request.setAttribute("blockType", blockType);
  }

  private static ContentBlockService getContentBlockService() {
    if (contentBlockService == null) {
      contentBlockService = ExoContainerContext.getService(ContentBlockService.class);
    }
    return contentBlockService;
  }

}
