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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit4.SpringRunner;

import io.meeds.content.block.constant.ContentBlockScope;
import io.meeds.content.block.dao.ContentBlockDAO;
import io.meeds.content.block.entity.ContentBlockEntity;

/**
 * Runs the storage behind a real cache manager: a cache key that drifts
 * between the read and its evictions makes every eviction a no-op, which a
 * mock cannot show
 */
@SpringBootTest(classes = { ContentBlockStorage.class, ContentBlockStorageTest.CacheTestConfiguration.class })
@RunWith(SpringRunner.class)
public class ContentBlockStorageTest {

  private static final String NAME = "storageBlock";

  @MockitoBean
  private ContentBlockDAO     contentBlockDAO;

  @Autowired
  private ContentBlockStorage contentBlockStorage;

  @Autowired
  private CacheManager        cacheManager;

  @Configuration
  @EnableCaching
  static class CacheTestConfiguration {
    @Bean
    ConcurrentMapCacheManager cacheManager() {
      return new ConcurrentMapCacheManager(ContentBlockStorage.CACHE_NAME);
    }
  }

  @Before
  public void setUp() {
    cacheManager.getCache(ContentBlockStorage.CACHE_NAME).clear();
    when(contentBlockDAO.save(any())).thenAnswer(invocation -> {
      ContentBlockEntity entity = invocation.getArgument(0);
      if (entity.getId() == null) {
        entity.setId(2L);
      }
      return entity;
    });
  }

  @Test
  public void testBlockIsReadOnce() {
    when(contentBlockDAO.findByName(NAME)).thenReturn(newEntity("{\"style\":\"primary\"}"));

    assertEquals("{\"style\":\"primary\"}", contentBlockStorage.getBlock(NAME).settings());
    assertEquals(NAME, contentBlockStorage.getBlock(NAME).name());
    verify(contentBlockDAO, times(1)).findByName(NAME);
  }

  @Test
  public void testSaveSettingsLeavesTheCacheToItsCaller() {
    when(contentBlockDAO.findByName(NAME)).thenReturn(newEntity(null));
    assertNull(contentBlockStorage.getBlock(NAME).settings());

    assertEquals("{\"style\":\"text\"}", contentBlockStorage.saveSettings(NAME, "{\"style\":\"text\"}").settings());
    // The write may be inside a transaction: the cached block is the one
    // read before it until its caller evicts it
    assertNull(contentBlockStorage.getBlock(NAME).settings());

    contentBlockStorage.evictBlock(NAME);
    assertEquals("{\"style\":\"text\"}", contentBlockStorage.getBlock(NAME).settings());
  }

  @Test
  public void testSaveSettingsOfAMissingBlock() {
    assertNull(contentBlockStorage.saveSettings("storageMissingBlock", "{}"));
    verify(contentBlockDAO, times(0)).save(any());
  }

  @Test
  public void testCreateBlockEvictsTheCachedOne() {
    ContentBlockEntity first = newEntity(null);
    first.setType("first");
    when(contentBlockDAO.findByName(NAME)).thenReturn(first);
    assertEquals("first", contentBlockStorage.getBlock(NAME).type());

    ContentBlockEntity second = newEntity(null);
    second.setType("second");
    when(contentBlockDAO.findByName(NAME)).thenReturn(second);
    assertEquals("button", contentBlockStorage.createBlock(NAME, "button", ContentBlockScope.PAGE, null).type());
    assertEquals("second", contentBlockStorage.getBlock(NAME).type());
  }

  private ContentBlockEntity newEntity(String settings) {
    return new ContentBlockEntity(1L, NAME, "button", ContentBlockScope.PAGE, null, null, settings, Instant.now());
  }

}
