/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.Serializable;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.services.cache.CacheService;
import org.exoplatform.services.cache.ExoCache;

import io.meeds.content.link.constant.LinkDisplayType;
import io.meeds.content.link.dao.LinkDAO;
import io.meeds.content.link.dao.LinkSettingDAO;
import io.meeds.content.link.entity.LinkEntity;
import io.meeds.content.link.entity.LinkSettingEntity;
import io.meeds.content.link.model.Link;
import io.meeds.content.link.model.LinkListKey;
import io.meeds.content.link.model.LinkSetting;

/**
 * A node of a cluster that holds nothing of a links application must still
 * remove its entries after a write: the removal is what the other nodes receive
 */
@ExtendWith(MockitoExtension.class)
class CachedLinkStorageClusterTest {

  private static final String            NAME       = "clusteredLinks";

  private static final Long              SETTING_ID = 1L;

  @Mock
  private CacheService                   cacheService;

  @Mock
  private ExoCache<Serializable, Object> cache;

  @Mock
  private LinkDAO                        linkDAO;

  @Mock
  private LinkSettingDAO                 linkSettingDAO;

  @InjectMocks
  private CachedLinkStorage              linkStorage;

  @BeforeEach
  void setUp() {
    when(cacheService.<Serializable, Object> getCacheInstance(CachedLinkStorage.CACHE_NAME)).thenReturn(cache);
    linkStorage.init();

    LinkSettingEntity setting = new LinkSettingEntity();
    setting.setId(SETTING_ID);
    setting.setName(NAME);
    setting.setType(LinkDisplayType.ROW);
    setting.setLastModified(Instant.now());
    when(linkSettingDAO.findByName(NAME)).thenReturn(setting);
    lenient().when(linkSettingDAO.save(any())).thenReturn(setting);
    lenient().when(linkDAO.save(any())).thenAnswer(invocation -> {
      LinkEntity link = invocation.getArgument(0);
      link.setId(2L);
      return link;
    });
  }

  @Test
  void testInitialisationRemovesTheEntries() {
    linkStorage.initLinkSetting(NAME, "portal::test::page", 0);
    verifyRemoved();
  }

  @Test
  void testSaveOfTheSettingsRemovesTheEntries() {
    LinkSetting setting = new LinkSetting();
    setting.setName(NAME);
    setting.setType(LinkDisplayType.ROW);
    linkStorage.saveLinkSetting(setting);
    verifyRemoved();
  }

  @Test
  void testLinkCreationRemovesTheEntries() {
    linkStorage.createLink(NAME, newLink(0));
    verifyRemoved();
  }

  @Test
  void testLinkUpdateRemovesTheEntries() {
    linkStorage.updateLink(NAME, newLink(2));
    verifyRemoved();
  }

  @Test
  void testLinkDeletionRemovesTheEntries() {
    linkStorage.deleteLink(NAME, 2);
    verifyRemoved();
  }

  private void verifyRemoved() {
    verify(cache).remove(NAME);
    verify(cache).remove(SETTING_ID);
    verify(cache).remove(new LinkListKey(NAME));
  }

  private Link newLink(long id) {
    return new Link(id, null, null, "https://meeds.io", null, false, 0, 0);
  }

}
