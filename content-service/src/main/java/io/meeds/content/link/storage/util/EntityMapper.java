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
package io.meeds.content.link.storage.util;

import java.time.Instant;

import org.apache.commons.lang3.StringUtils;

import io.meeds.content.link.entity.LinkEntity;
import io.meeds.content.link.entity.LinkSettingEntity;
import io.meeds.content.link.model.Link;
import io.meeds.content.link.model.LinkSetting;

public class EntityMapper {

  private EntityMapper() {
    // Utils class
  }

  public static LinkSetting toModel(LinkSettingEntity linkSettingEntity) {
    if (linkSettingEntity == null) {
      return null;
    }
    return new LinkSetting(linkSettingEntity.getId(),
                           linkSettingEntity.getName(),
                           linkSettingEntity.getPageReference(),
                           linkSettingEntity.getSpaceId(),
                           null,
                           linkSettingEntity.getType(),
                           linkSettingEntity.getVAlign(),
                           linkSettingEntity.getHAlign(),
                           linkSettingEntity.isLargeIcon(),
                           linkSettingEntity.getIconSize(),
                           linkSettingEntity.isShowName(),
                           linkSettingEntity.isShowIcon(),
                           linkSettingEntity.isShowDescription(),
                           linkSettingEntity.getSeeMore(),
                           linkSettingEntity.getLastModified().toEpochMilli(),
                           linkSettingEntity.isAllowHide(),
                           linkSettingEntity.isCompact(),
                           linkSettingEntity.getRadius(),
                           linkSettingEntity.isTransparent(),
                           linkSettingEntity.isBorder(),
                           linkSettingEntity.isHoverAnimation(),
                           linkSettingEntity.getHoverEffect(),
                           linkSettingEntity.isOutlined(),
                           linkSettingEntity.isLinkColors(),
                           linkSettingEntity.getColor(),
                           linkSettingEntity.getNamePosition());
  }

  public static LinkSettingEntity fromModel(LinkSetting linkSetting, LinkSettingEntity existingLinkSettingEntity) {
    if (linkSetting == null) {
      return null;
    }
    Long id = existingLinkSettingEntity == null ? null : existingLinkSettingEntity.getId();
    long spaceId = existingLinkSettingEntity == null ? linkSetting.getSpaceId() : existingLinkSettingEntity.getSpaceId();
    String pageReference = existingLinkSettingEntity == null
        || StringUtils.isNotBlank(linkSetting.getPageReference()) ? linkSetting.getPageReference() : existingLinkSettingEntity.getPageReference();
    return new LinkSettingEntity(id,
                                 linkSetting.getName(),
                                 pageReference,
                                 spaceId,
                                 linkSetting.getType(),
                                 linkSetting.getVAlign(),
                                 linkSetting.getHAlign(),
                                 linkSetting.isLargeIcon(),
                                 linkSetting.getIconSize(),
                                 linkSetting.isShowName(),
                                 linkSetting.isShowIcon(),
                                 linkSetting.isShowDescription(),
                                 linkSetting.getSeeMore(),
                                 Instant.now(),
                                 linkSetting.isAllowHide(),
                                 linkSetting.isCompact(),
                                 linkSetting.getRadius(),
                                 linkSetting.isTransparent(),
                                 linkSetting.isBorder(),
                                 linkSetting.isHoverAnimation(),
                                 linkSetting.getHoverEffect(),
                                 linkSetting.isOutlined(),
                                 linkSetting.isLinkColors(),
                                 linkSetting.getColor(),
                                 linkSetting.getNamePosition(),
                                 null);
  }

  public static Link toModel(LinkEntity linkEntity) {
    return new Link(linkEntity.getId(),
                    null,
                    null,
                    linkEntity.getUrl(),
                    linkEntity.getIcon(),
                    linkEntity.isSameTab(),
                    linkEntity.getOrder(),
                    linkEntity.getIconFileId(),
                    linkEntity.getColor());
  }

  public static LinkEntity fromModel(Link link, LinkSettingEntity linkSettingEntity) {
    return new LinkEntity(link.getId() == 0 ? null : link.getId(),
                          link.getUrl(),
                          link.getIcon(),
                          link.isSameTab(),
                          link.getOrder(),
                          link.getIconFileId(),
                          link.getColor(),
                          linkSettingEntity);
  }

}
