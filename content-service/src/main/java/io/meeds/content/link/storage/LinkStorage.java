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
package io.meeds.content.link.storage;

import static io.meeds.content.link.storage.util.EntityMapper.fromModel;
import static io.meeds.content.link.storage.util.EntityMapper.toModel;

import java.time.Instant;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;

import io.meeds.content.link.constant.LinkAlignType;
import io.meeds.content.link.constant.LinkDisplayType;
import io.meeds.content.link.dao.LinkDAO;
import io.meeds.content.link.dao.LinkSettingDAO;
import io.meeds.content.link.entity.LinkEntity;
import io.meeds.content.link.entity.LinkSettingEntity;
import io.meeds.content.link.model.Link;
import io.meeds.content.link.model.LinkSetting;
import io.meeds.content.link.storage.util.EntityMapper;

public abstract class LinkStorage {

  @Autowired
  private LinkSettingDAO linkSettingDAO;

  @Autowired
  private LinkDAO        linkDAO;

  public LinkSetting getLinkSetting(String name) {
    LinkSettingEntity linkSettingEntity = linkSettingDAO.findByName(name);
    return toModel(linkSettingEntity);
  }

  public LinkSetting getLinkSetting(Long linkSettingId) {
    LinkSettingEntity linkSettingEntity = linkSettingDAO.findById(linkSettingId).orElse(null);
    return toModel(linkSettingEntity);
  }

  public boolean hasLinkSetting(String linkSettingName) {
    // Reuse cached DTO instead of requesting Database using DAO
    return getLinkSetting(linkSettingName) != null;
  }

  /**
   * @param  pageReference a page reference
   * @return               the names of the link settings recorded under it
   */
  public List<String> getLinkSettingNames(String pageReference) {
    return linkSettingDAO.findNamesByPageReference(pageReference);
  }

  public LinkSetting initLinkSetting(String name, String pageReference, long spaceId) {
    LinkSettingEntity linkSettingEntity = linkSettingDAO.findByName(name);
    if (linkSettingEntity == null) {
      linkSettingEntity = new LinkSettingEntity();
      linkSettingEntity.setName(name);
      linkSettingEntity.setPageReference(pageReference);
      linkSettingEntity.setSpaceId(spaceId);
      linkSettingEntity.setShowIcon(true);
      linkSettingEntity.setIconSize(34);
      linkSettingEntity.setType(LinkDisplayType.ROW);
      linkSettingEntity.setVAlign(LinkAlignType.CENTER);
      linkSettingEntity.setHAlign(LinkAlignType.CENTER);
      linkSettingEntity.setLastModified(Instant.now());
      return toModel(linkSettingDAO.save(linkSettingEntity));
    } else {
      linkSettingEntity.setPageReference(pageReference);
      return toModel(linkSettingDAO.save(linkSettingEntity));
    }
  }

  public LinkSetting saveLinkSetting(LinkSetting linkSetting) {
    LinkSettingEntity existingLinkSettingEntity = linkSettingDAO.findByName(linkSetting.getName());
    LinkSettingEntity linkSettingEntity = fromModel(linkSetting, existingLinkSettingEntity);
    return toModel(linkSettingDAO.save(linkSettingEntity));
  }

  public List<Link> getLinks(String linkSettingName) {
    List<LinkEntity> linkEntities = linkDAO.getLinks(linkSettingName);
    return linkEntities.stream().map(EntityMapper::toModel).toList();
  }

  public Link createLink(String linkSettingName, Link link) {
    LinkSettingEntity linkSettingEntity = linkSettingDAO.findByName(linkSettingName);
    LinkEntity linkEntity = fromModel(link, linkSettingEntity);
    linkEntity.setId(null);
    linkEntity = linkDAO.save(linkEntity);
    updateLastModifiedTime(linkSettingEntity);
    return toModel(linkEntity);
  }

  public Link updateLink(String linkSettingName, Link link) {
    LinkSettingEntity linkSettingEntity = linkSettingDAO.findByName(linkSettingName);
    LinkEntity linkEntity = fromModel(link, linkSettingEntity);
    linkEntity = linkDAO.save(linkEntity);
    updateLastModifiedTime(linkSettingEntity);
    return toModel(linkEntity);
  }

  public void deleteLink(String linkSettingName, long id) {
    LinkSettingEntity linkSettingEntity = linkSettingDAO.findByName(linkSettingName);
    linkDAO.deleteById(id);
    updateLastModifiedTime(linkSettingEntity);
  }

  /**
   * Deletes a setting's row. Its links go with it in the database; what they
   * hold elsewhere (an icon file, labels) is deleted by the Service first.
   */
  public void deleteLinkSetting(String linkSettingName) {
    LinkSettingEntity linkSettingEntity = linkSettingDAO.findByName(linkSettingName);
    if (linkSettingEntity != null) {
      linkSettingDAO.delete(linkSettingEntity);
    }
  }

  private void updateLastModifiedTime(LinkSettingEntity linkSettingEntity) {
    linkSettingEntity.setLastModified(Instant.now());
    linkSettingDAO.save(linkSettingEntity);
  }

  public LinkSetting getLinkSettingByLinkId(long linkId) {
    long linkSettingId = linkDAO.getLinkSettingByLinkId(linkId);
    return getLinkSetting(linkSettingId);
  }

}
