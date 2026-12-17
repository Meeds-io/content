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
package io.meeds.content.link.rest.util;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.StringUtils;

import io.meeds.content.link.model.Link;
import io.meeds.content.link.model.LinkSetting;
import io.meeds.content.link.model.LinkWithIconAttachment;
import io.meeds.content.link.rest.model.LinkRestEntity;
import io.meeds.content.link.rest.model.LinkSettingRestEntity;

public class LinkEntityBuilder {

  private LinkEntityBuilder() {
    // Utils class
  }

  public static LinkSettingRestEntity build(LinkSetting linkSetting, List<Link> links) {
    return new LinkSettingRestEntity(linkSetting.getId(),
                                     linkSetting.getName(),
                                     linkSetting.getHeader(),
                                     linkSetting.getType(),
                                     linkSetting.getVAlign(),
                                     linkSetting.getHAlign(),
                                     linkSetting.isLargeIcon(),
                                     linkSetting.getIconSize(),
                                     linkSetting.isShowName(),
                                     linkSetting.isShowIcon(),
                                     linkSetting.isShowDescription(),
                                     linkSetting.getSeeMore(),
                                     CollectionUtils.isEmpty(links) ? Collections.emptyList() :
                                                                    links.stream().map(l -> build(linkSetting, l)).toList(),
                                     linkSetting.isAllowHide(),
                                     false,
                                     linkSetting.isCompact(),
                                     linkSetting.getRadius(),
                                     linkSetting.isTransparent(),
                                     linkSetting.isBorder(),
                                     linkSetting.isHoverAnimation(),
                                     linkSetting.getHoverEffect(),
                                     linkSetting.isOutlined(),
                                     linkSetting.isLinkColors(),
                                     linkSetting.getColor(),
                                     linkSetting.getNamePosition());
  }

  public static LinkRestEntity build(LinkSetting linkSetting, Link link) {
    LinkRestEntity linkEntity = new LinkRestEntity(link.getId(),
                                                   link.getName(),
                                                   link.getDescription(),
                                                   link.getUrl(),
                                                   link.getIcon(),
                                                   link.isSameTab(),
                                                   link.getOrder(),
                                                   buildLinkIconUrl(linkSetting, link),
                                                   link.getIconFileId(),
                                                   null);
    linkEntity.setColor(link.getColor());
    return linkEntity;
  }

  public static String buildLinkIconUrl(LinkSetting linkSetting, Link link) {
    if (link.getIconFileId() == 0) {
      return null;
    } else {
      return "/content/rest/links/" + linkSetting.getName() + "/" + link.getId() + "/icon?v=" +
          Objects.hash(linkSetting.getLastModified());
    }
  }

  public static LinkSetting toLinkSetting(LinkSettingRestEntity linkSettingEntity) {
    return new LinkSetting(linkSettingEntity.getId(),
                           linkSettingEntity.getName(),
                           null,
                           0,
                           linkSettingEntity.getHeader(),
                           linkSettingEntity.getType(),
                           linkSettingEntity.getVAlign(),
                           linkSettingEntity.getHAlign(),
                           linkSettingEntity.isLargeIcon(),
                           linkSettingEntity.getIconSize(),
                           linkSettingEntity.isShowName(),
                           linkSettingEntity.isShowIcon(),
                           linkSettingEntity.isShowDescription(),
                           linkSettingEntity.getSeeMore(),
                           0,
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

  public static List<Link> toLinks(LinkSettingRestEntity linkSettingEntity) {
    List<LinkRestEntity> links = linkSettingEntity.getLinks();
    return CollectionUtils.isEmpty(links) ? Collections.emptyList() : links.stream().map(l -> toLink(l)).toList();
  }

  public static Link toLink(LinkRestEntity linkEntity) {
    if (StringUtils.isBlank(linkEntity.getIconUploadId())) {
      return new Link(linkEntity.getId(),
                      linkEntity.getName(),
                      linkEntity.getDescription(),
                      linkEntity.getUrl(),
                      linkEntity.getIcon(),
                      linkEntity.isSameTab(),
                      linkEntity.getOrder(),
                      linkEntity.getIconFileId(),
                      linkEntity.getColor());
    } else {
      LinkWithIconAttachment link = new LinkWithIconAttachment(linkEntity.getId(),
                                                             linkEntity.getName(),
                                                             linkEntity.getDescription(),
                                                             linkEntity.getUrl(),
                                                             linkEntity.getIcon(),
                                                             linkEntity.isSameTab(),
                                                             linkEntity.getOrder(),
                                                             linkEntity.getIconFileId(),
                                                             linkEntity.getIconUploadId());
      link.setColor(linkEntity.getColor());
      return link;
    }
  }

}
