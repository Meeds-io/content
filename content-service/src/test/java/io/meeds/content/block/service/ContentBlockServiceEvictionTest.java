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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessException;
import org.springframework.orm.jpa.JpaSystemException;

import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.resources.LocaleConfig;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.MembershipEntry;
import org.exoplatform.social.attachment.AttachmentService;

import io.meeds.content.block.constant.ContentBlockScope;
import io.meeds.content.block.model.ContentBlock;
import io.meeds.content.block.model.ContentBlockField;
import io.meeds.content.block.model.ContentBlockSchema;
import io.meeds.content.block.plugin.ButtonBlockTypePlugin;
import io.meeds.content.block.storage.ContentBlockStorage;
import io.meeds.content.block.util.ContentBlockSettingsUtils;
import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.service.CMSService;

/**
 * The order of a save: the block is written in its transaction, then
 * evicted, then the listeners are told
 */
@ExtendWith(MockitoExtension.class)
class ContentBlockServiceEvictionTest {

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

  /** A block with no image and none stored: the save writes its row only */
  @Mock
  private AttachmentService        attachmentService;

  /** A block of a page: the site writes nothing, the block is written alone */
  @Mock
  private ContentBlockSiteService  contentBlockSiteService;

  @InjectMocks
  private ContentBlockService      contentBlockService;

  @BeforeEach
  void setUp() {
    ContentBlock block = new ContentBlock(1L, NAME, ButtonBlockTypePlugin.TYPE, ContentBlockScope.PAGE, null, null, null, Instant.now());
    lenient().when(contentBlockStorage.getBlock(NAME)).thenReturn(block);
    lenient().when(contentBlockTypeRegistry.getSchema(ButtonBlockTypePlugin.TYPE)).thenReturn(new ButtonBlockTypePlugin().getSchema());
    lenient().when(cmsService.getSetting(ContentBlockService.CONTENT_TYPE, NAME)).thenReturn(new CMSSetting());
    lenient().when(cmsService.hasAccessPermission(EDITOR, ContentBlockService.CONTENT_TYPE, NAME)).thenReturn(true);
    lenient().when(cmsService.hasEditPermission(EDITOR, ContentBlockService.CONTENT_TYPE, NAME)).thenReturn(true);
  }

  @Test
  void testSaveBlockEvictsThenBroadcastsOnceWritten() throws Exception {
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
  void testTextStoredUnderARegionalFormOfThePlatformLanguage() throws Exception {
    ContentBlock block = new ContentBlock(1L,
                                          NAME,
                                          ButtonBlockTypePlugin.TYPE,
                                          ContentBlockScope.PAGE,
                                          null,
                                          null,
                                          "{\"label\":{\"de\":\"Kontakt\",\"pt_BR\":\"Contato\"}}",
                                          Instant.now());
    when(contentBlockStorage.getBlock(NAME)).thenReturn(block);
    LocaleConfig localeConfig = mock(LocaleConfig.class);
    when(localeConfig.getLocale()).thenReturn(Locale.forLanguageTag("pt-BR"));
    when(localeConfigService.getDefaultLocaleConfig()).thenReturn(localeConfig);

    // Italian is not written: the platform's language is read, under the form it is stored with
    assertEquals("Contato", contentBlockService.getBlockView(NAME, "it", EDITOR).settings().get("label"));
  }

  @Test
  void testReadForEditSanitizesAStoredHtmlText() throws Exception {
    ContentBlock block = new ContentBlock(1L,
                                          NAME,
                                          "text",
                                          ContentBlockScope.PAGE,
                                          null,
                                          null,
                                          "{\"body\":{\"en\":\"<p>Hello</p><script>alert(1)</script>\"}}",
                                          Instant.now());
    when(contentBlockStorage.getBlock(NAME)).thenReturn(block);
    when(contentBlockTypeRegistry.getSchema("text")).thenReturn(new ContentBlockSchema("text",
                                                                                       List.of(ContentBlockField.richText("body",
                                                                                                                          200))));

    // A text stored before a sanitizer rule changed is not handed raw to its editor
    String body = contentBlockService.getBlockForEdit(NAME, EDITOR).settings().get("body").toString();
    assertTrue(body.contains("Hello"), body);
    assertFalse(body.contains("script"), body);
  }

  @Test
  void testSaveBlockEvictsWhenTheWriteFails() throws Exception {
    when(contentBlockWriter.write(eq(NAME), anyString())).thenThrow(new IllegalStateException("rolled back"));

    assertThrows(IllegalStateException.class, () -> contentBlockService.saveBlock(NAME, Map.of("style", "text"), EDITOR));

    verify(contentBlockStorage).evictBlock(NAME);
    verify(listenerService, never()).broadcast(anyString(), any(), any());
  }

  @Test
  void testSaveBlockRefusedWritesNothing() throws Exception {
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> contentBlockService.saveBlock(NAME, Map.of("style", "danger"), EDITOR));
    assertEquals(ContentBlockSettingsUtils.INVALID_VALUE, exception.getMessage());

    verify(contentBlockWriter, never()).write(anyString(), any());
    verify(contentBlockStorage, never()).evictBlock(anyString());
    verify(listenerService, never()).broadcast(anyString(), any(), any());
  }

  @Test
  void testInitBlockLostToAnotherFirstRender() {
    String name = "evictionRacedBlock";
    ContentBlock created = new ContentBlock(2L, name, ButtonBlockTypePlugin.TYPE, ContentBlockScope.PAGE, null, null, null, Instant.now());
    // Not there when checked, there once the engine has refused the insert
    when(contentBlockStorage.getBlock(name)).thenReturn(null, created);
    when(contentBlockStorage.createBlock(name, ButtonBlockTypePlugin.TYPE, ContentBlockScope.PAGE, null))
                                                                                                         .thenThrow(new JpaSystemException(new IllegalStateException("unique constraint violation")));

    contentBlockService.initBlock(name, ButtonBlockTypePlugin.TYPE);

    InOrder order = inOrder(contentBlockStorage);
    order.verify(contentBlockStorage).createBlock(name, ButtonBlockTypePlugin.TYPE, ContentBlockScope.PAGE, null);
    order.verify(contentBlockStorage).evictBlock(name);
    verify(listenerService, never()).broadcast(anyString(), any(), any());
  }

  @Test
  void testInitBlockFailureIsNotHiddenWhenNoBlockExists() {
    String name = "evictionFailedBlock";
    when(contentBlockStorage.getBlock(name)).thenReturn(null);
    when(contentBlockStorage.createBlock(name, ButtonBlockTypePlugin.TYPE, ContentBlockScope.PAGE, null))
                                                                                                         .thenThrow(new JpaSystemException(new IllegalStateException("connection lost")));

    assertThrows(DataAccessException.class, () -> contentBlockService.initBlock(name, ButtonBlockTypePlugin.TYPE));
  }

}
