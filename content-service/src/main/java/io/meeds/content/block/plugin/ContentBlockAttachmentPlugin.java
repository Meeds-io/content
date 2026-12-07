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
import org.springframework.stereotype.Component;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.attachment.AttachmentPlugin;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.content.block.service.ContentBlockService;
import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.service.CMSService;

import jakarta.annotation.PostConstruct;

/**
 * The images of a block are its attachments, keyed on the block name: they
 * are read and written under the block's own rights
 */
@Component
public class ContentBlockAttachmentPlugin extends AttachmentPlugin {

  @Autowired
  private ContentBlockService contentBlockService;

  @Autowired
  private CMSService          cmsService;

  @Autowired
  private IdentityManager     identityManager;

  @Autowired
  private SpaceService        spaceService;

  @Autowired
  private AttachmentService   attachmentService;

  @PostConstruct
  public void init() {
    attachmentService.addPlugin(this);
  }

  @Override
  public String getObjectType() {
    return ContentBlockService.CONTENT_TYPE;
  }

  @Override
  public boolean hasAccessPermission(Identity userIdentity, String name) throws ObjectNotFoundException {
    return contentBlockService.hasAccessPermission(name, userIdentity);
  }

  /**
   * A block's files are written by its save only, which checks each image:
   * the platform's generic attachment writes, which check none, are refused
   * to everyone.
   */
  @Override
  public boolean hasEditPermission(Identity userIdentity, String name) {
    return false;
  }

  @Override
  public boolean canUpdateAttachmentList() {
    return false;
  }

  @Override
  public boolean isPublic(String name) {
    return contentBlockService.isPublic(name);
  }

  @Override
  public long getAudienceId(String name) throws ObjectNotFoundException {
    long spaceId = getSpaceId(name);
    if (spaceId > 0) {
      Space space = spaceService.getSpaceById(String.valueOf(spaceId));
      if (space != null) {
        return Long.parseLong(identityManager.getOrCreateSpaceIdentity(space.getPrettyName()).getId());
      }
    }
    return 0;
  }

  @Override
  public long getSpaceId(String name) throws ObjectNotFoundException {
    CMSSetting setting = cmsService.getSetting(ContentBlockService.CONTENT_TYPE, name);
    return setting == null ? 0l : setting.getSpaceId();
  }

}
