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
package io.meeds.content.link.storage.cache;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import org.exoplatform.commons.cache.future.FutureExoCache;
import org.exoplatform.commons.cache.future.Loader;
import org.exoplatform.services.cache.CacheService;
import org.exoplatform.services.cache.ExoCache;

import io.meeds.content.link.entity.LinkSettingEntity;
import io.meeds.content.link.model.Link;
import io.meeds.content.link.model.LinkListKey;
import io.meeds.content.link.model.LinkSetting;
import io.meeds.content.link.storage.LinkStorage;

import jakarta.annotation.PostConstruct;

@Component
public class CachedLinkStorage extends LinkStorage {

  public static final String                                CACHE_NAME = "social.linkSettings";

  @Autowired
  private CacheService                                      cacheService;

  private FutureExoCache<Serializable, LinkSetting, Object> futureCache;

  private FutureExoCache<LinkListKey, ArrayList<Link>, Object> linksFutureCache;

  @PostConstruct
  public void init() {
    ExoCache<Serializable, LinkSetting> cache = cacheService.getCacheInstance(CACHE_NAME);
    Loader<Serializable, LinkSetting, Object> loader = new Loader<>() {
      @Override
      public LinkSetting retrieve(Object context, Serializable key) throws Exception {
        return switch (key) {
        case String name -> CachedLinkStorage.super.getLinkSetting(name);
        case Long id -> CachedLinkStorage.super.getLinkSetting(id);
        default -> null;
        };
      }
    };
    this.futureCache = new FutureExoCache<>(loader, cache);
    // The links are kept in the cache of their settings, under a key of their own
    ExoCache<LinkListKey, ArrayList<Link>> linksCache = cacheService.getCacheInstance(CACHE_NAME);
    this.linksFutureCache = new FutureExoCache<>((context, key) -> readLinks(key.linkSettingName()), linksCache);
  }

  @Override
  public LinkSetting getLinkSetting(String name) {
    return clone(futureCache.get(null, name));
  }

  @Override
  public LinkSetting getLinkSetting(Long id) {
    return clone(futureCache.get(null, id));
  }

  /**
   * @return copies of the cached links, which hold no name nor description:
   *         callers set them, and other values, on the links they receive
   */
  @Override
  public List<Link> getLinks(String linkSettingName) {
    return linksFutureCache.get(null, new LinkListKey(linkSettingName)).stream().map(this::copy).toList();
  }

  @Override
  public LinkSetting initLinkSetting(String name, String pageId, long spaceId) {
    try {
      return forgetById(super.initLinkSetting(name, pageId, spaceId));
    } finally {
      clearLinkSetting(name);
    }
  }

  @Override
  public LinkSetting saveLinkSetting(LinkSetting linkSetting) {
    try {
      return forgetById(super.saveLinkSetting(linkSetting));
    } finally {
      clearLinkSetting(linkSetting.getName());
    }
  }

  @Override
  public Link createLink(String linkSettingName, Link link) {
    try {
      return super.createLink(linkSettingName, link);
    } finally {
      clearLinkSetting(linkSettingName);
    }
  }

  @Override
  public Link updateLink(String linkSettingName, Link link) {
    try {
      return super.updateLink(linkSettingName, link);
    } finally {
      clearLinkSetting(linkSettingName);
    }
  }

  @Override
  public void deleteLink(String linkSettingName, long id) {
    try {
      super.deleteLink(linkSettingName, id);
    } finally {
      clearLinkSetting(linkSettingName);
    }
  }

  /**
   * A write of a link changes the settings of its application too
   */
  @Override
  protected void updateLastModifiedTime(LinkSettingEntity linkSettingEntity) {
    super.updateLastModifiedTime(linkSettingEntity);
    forget(futureCache, linkSettingEntity.getId());
  }

  /**
   * Forgets what the cache holds under the name of a links application, its
   * settings and its links. The keys are removed even when this node holds
   * nothing for them: the removal is what the other nodes of a cluster receive.
   */
  private void clearLinkSetting(String name) {
    forget(futureCache, name);
    forget(linksFutureCache, new LinkListKey(name));
  }

  /**
   * Forgets the settings kept by id. The id is the one of the written settings:
   * this node may hold nothing under their name.
   */
  private LinkSetting forgetById(LinkSetting writtenSetting) {
    forget(futureCache, writtenSetting.getId());
    return writtenSetting;
  }

  private <K extends Serializable, V> void forget(FutureExoCache<K, V, Object> cache, K key) {
    // The load in flight first, so that it doesn't keep what it read before
    cache.removeFuture(key);
    cache.remove(key);
  }

  private ArrayList<Link> readLinks(String linkSettingName) {
    return new ArrayList<>(super.getLinks(linkSettingName));
  }

  private LinkSetting clone(LinkSetting linkSetting) {
    return linkSetting == null ? null : linkSetting.clone();
  }

  private Link copy(Link link) {
    return new Link(link.getId(),
                    link.getName(),
                    link.getDescription(),
                    link.getUrl(),
                    link.getIcon(),
                    link.isSameTab(),
                    link.getOrder(),
                    link.getIconFileId(),
                    link.getColor());
  }

}
