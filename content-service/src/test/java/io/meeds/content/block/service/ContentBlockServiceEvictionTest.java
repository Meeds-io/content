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
package io.meeds.content.block.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Arrays;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.MembershipEntry;

import io.meeds.content.block.constant.ContentBlockScope;
import io.meeds.content.block.model.ContentBlock;
import io.meeds.content.block.plugin.ButtonBlockTypePlugin;
import io.meeds.content.block.storage.ContentBlockStorage;
import io.meeds.content.block.util.ContentBlockSettingsUtils;
import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.service.CMSService;

/**
 * The order of a save: the block is written in its transaction, then
 * evicted, then the listeners are told
 */
@RunWith(MockitoJUnitRunner.class)
public class ContentBlockServiceEvictionTest {

  private static final String      NAME   = "evictionBlock";

  private static final Identity    EDITOR = new Identity("editor", Arrays.asList(MembershipEntry.parse("*:/platform/users")));

  @Mock
  private ContentBlockStorage      contentBlockStorage;

  @Mock
  private ContentBlockWriter       contentBlockWriter;

  @Mock
  private ContentBlockTypeRegistry contentBlockTypeRegistry;

  @Mock
  private CMSService               cmsService;

  @Mock
  private LocaleConfigService      localeConfigService;

  @Mock
  private ListenerService          listenerService;

  @InjectMocks
  private ContentBlockService      contentBlockService;

  @Before
  public void setUp() {
    ContentBlock block = new ContentBlock(1L, NAME, ButtonBlockTypePlugin.TYPE, ContentBlockScope.PAGE, null, null, null, Instant.now());
    when(contentBlockStorage.getBlock(NAME)).thenReturn(block);
    when(contentBlockTypeRegistry.getSchema(ButtonBlockTypePlugin.TYPE)).thenReturn(new ButtonBlockTypePlugin().getSchema());
    when(cmsService.getSetting(ContentBlockService.CONTENT_TYPE, NAME)).thenReturn(new CMSSetting());
    when(cmsService.hasAccessPermission(EDITOR, ContentBlockService.CONTENT_TYPE, NAME)).thenReturn(true);
    when(cmsService.hasEditPermission(EDITOR, ContentBlockService.CONTENT_TYPE, NAME)).thenReturn(true);
  }

  @Test
  public void testSaveBlockEvictsThenBroadcastsOnceWritten() throws Exception {
    ContentBlock saved = new ContentBlock(1L,
                                          NAME,
                                          ButtonBlockTypePlugin.TYPE,
                                          ContentBlockScope.PAGE,
                                          null,
                                          null,
                                          "{\"style\":\"text\"}",
                                          Instant.now());
    when(contentBlockWriter.write(NAME, "{\"style\":\"text\"}")).thenReturn(saved);

    assertEquals(Map.of("style", "text"), contentBlockService.saveBlock(NAME, Map.of("style", "text"), EDITOR).settings());

    InOrder order = inOrder(contentBlockWriter, contentBlockStorage, listenerService);
    order.verify(contentBlockWriter).write(NAME, "{\"style\":\"text\"}");
    order.verify(contentBlockStorage).evictBlock(NAME);
    order.verify(listenerService).broadcast(ContentBlockService.BLOCK_UPDATED_EVENT, "editor", saved);
    // Told once, and only after the eviction: a listener reads the saved block
    verify(listenerService, times(1)).broadcast(anyString(), any(), any());
  }

  @Test
  public void testSaveBlockEvictsWhenTheWriteFails() throws Exception {
    when(contentBlockWriter.write(eq(NAME), anyString())).thenThrow(new IllegalStateException("rolled back"));

    assertThrows(IllegalStateException.class, () -> contentBlockService.saveBlock(NAME, Map.of("style", "text"), EDITOR));

    verify(contentBlockStorage).evictBlock(NAME);
    verify(listenerService, never()).broadcast(anyString(), any(), any());
  }

  @Test
  public void testSaveBlockRefusedWritesNothing() throws Exception {
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> contentBlockService.saveBlock(NAME, Map.of("style", "danger"), EDITOR));
    assertEquals(ContentBlockSettingsUtils.INVALID_VALUE, exception.getMessage());

    verify(contentBlockWriter, never()).write(anyString(), any());
    verify(contentBlockStorage, never()).evictBlock(anyString());
    verify(listenerService, never()).broadcast(anyString(), any(), any());
  }

}
