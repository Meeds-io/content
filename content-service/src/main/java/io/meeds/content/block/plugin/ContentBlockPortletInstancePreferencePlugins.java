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
package io.meeds.content.block.plugin;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import org.exoplatform.container.ExoContainerContext;

import io.meeds.content.block.service.ContentBlockCopyService;
import io.meeds.layout.service.PortletInstanceService;

import jakarta.annotation.PostConstruct;

/**
 * Registers what the copy of a window starts with for each block
 * application: the page builder reads it by the application's portlet name.
 */
@Component
@Profile("layout")
public class ContentBlockPortletInstancePreferencePlugins {

  @Autowired
  private ContentBlockCopyService  contentBlockCopyService;

  @Autowired(required = false)
  private PortletInstanceService   portletInstanceService;

  @PostConstruct
  public void init() {
    if (portletInstanceService == null) {
      portletInstanceService = ExoContainerContext.getService(PortletInstanceService.class);
    }
    ContentBlockCopyService.BLOCK_PORTLET_NAMES.forEach(portletName -> portletInstanceService.addPortletInstancePreferencePlugin(new ContentBlockPortletInstancePreferencePlugin(portletName,
                                                                                                                                              contentBlockCopyService)));
  }

}
