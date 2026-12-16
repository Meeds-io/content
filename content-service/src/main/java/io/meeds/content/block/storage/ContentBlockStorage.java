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
package io.meeds.content.block.storage;

import java.time.Instant;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import io.meeds.content.block.constant.ContentBlockScope;
import io.meeds.content.block.dao.ContentBlockDAO;
import io.meeds.content.block.entity.ContentBlockEntity;
import io.meeds.content.block.model.ContentBlock;

@Component
public class ContentBlockStorage {

  public static final String CACHE_NAME = "content.blocks";

  @Autowired
  private ContentBlockDAO    contentBlockDAO;

  @Cacheable(cacheNames = CACHE_NAME, key = "#p0", sync = true)
  public ContentBlock getBlock(String name) {
    return toModel(contentBlockDAO.findByName(name));
  }

  @CacheEvict(cacheNames = CACHE_NAME, key = "#p0")
  public ContentBlock createBlock(String name, String type, ContentBlockScope scope, String settings) {
    return createBlock(name, type, scope, null, null, settings);
  }

  /**
   * @param  name     the block name
   * @param  type     the block type
   * @param  scope    the block scope
   * @param  siteType the type of the site a {@link ContentBlockScope#SITE}
   *                    block belongs to, null otherwise
   * @param  siteName the name of that site, null otherwise
   * @param  settings the settings, null for none
   * @return          the block created
   */
  @CacheEvict(cacheNames = CACHE_NAME, key = "#p0")
  public ContentBlock createBlock(String name,
                                  String type,
                                  ContentBlockScope scope,
                                  String siteType,
                                  String siteName,
                                  String settings) {
    ContentBlockEntity entity = new ContentBlockEntity(null, name, type, scope, siteType, siteName, settings, Instant.now());
    return toModel(contentBlockDAO.save(entity));
  }

  /**
   * Writes the settings of an existing block. It evicts nothing: its caller
   * may hold a transaction, and evicts once that transaction has ended
   * ({@link #evictBlock(String)}).
   *
   * @return the saved block, null when no block has this name
   */
  public ContentBlock saveSettings(String name, String settings) {
    ContentBlockEntity entity = contentBlockDAO.findByName(name);
    if (entity == null) {
      return null;
    }
    entity.setSettings(settings);
    entity.setLastModified(Instant.now());
    return toModel(contentBlockDAO.save(entity));
  }

  @CacheEvict(cacheNames = CACHE_NAME, key = "#p0")
  public void evictBlock(String name) {
    // Evicts the cached block only
  }

  private ContentBlock toModel(ContentBlockEntity entity) {
    return entity == null ? null :
                          new ContentBlock(entity.getId(),
                                           entity.getName(),
                                           entity.getType(),
                                           entity.getScope(),
                                           entity.getSiteType(),
                                           entity.getSiteName(),
                                           entity.getSettings(),
                                           entity.getLastModified());
  }

}
