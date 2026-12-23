/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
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
package io.meeds.content.image.plugin;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.attachment.AttachmentPlugin;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.service.CMSService;

import jakarta.annotation.PostConstruct;

@Component
public class ImageAttachmentPlugin extends AttachmentPlugin {

  public static final String OBJECT_TYPE = "imagePortlet";

  @Autowired
  private CMSService         cmsService;

  @Autowired
  private IdentityManager    identityManager;

  @Autowired
  private SpaceService       spaceService;

  @Autowired
  private AttachmentService  attachmentService;

  @PostConstruct
  public void init() {
    attachmentService.addPlugin(this);
  }

  @Override
  public String getObjectType() {
    return OBJECT_TYPE;
  }

  @Override
  public boolean hasAccessPermission(Identity userIdentity, String settingName) throws ObjectNotFoundException {
    return cmsService.hasAccessPermission(userIdentity, OBJECT_TYPE, settingName);
  }

  @Override
  public boolean hasEditPermission(Identity userIdentity, String settingName) throws ObjectNotFoundException {
    // A name no Image setting carries is no image's to write: without the
    // setting, the content rights answer for the content managers alone,
    // whatever the page the name is meant for, and a file attached under it
    // would show once a setting takes that name
    return cmsService.isSettingNameExists(OBJECT_TYPE, settingName)
           && cmsService.hasEditPermission(userIdentity, OBJECT_TYPE, settingName);
  }

  @Override
  public long getAudienceId(String settingName) throws ObjectNotFoundException {
    long spaceId = getSpaceId(settingName);
    if (spaceId > 0) {
      Space space = spaceService.getSpaceById(String.valueOf(spaceId));
      if (space != null) {
        return Long.parseLong(identityManager.getOrCreateSpaceIdentity(space.getPrettyName()).getId());
      }
    }
    return 0;
  }

  @Override
  public long getSpaceId(String settingName) throws ObjectNotFoundException {
    CMSSetting setting = cmsService.getSetting(OBJECT_TYPE, settingName);
    return setting == null ? 0l : setting.getSpaceId();
  }

}
