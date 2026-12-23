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
package io.meeds.content.link.plugin;

import static org.mockito.Mockito.doThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.services.security.Identity;

import io.meeds.content.link.model.Link;
import io.meeds.content.link.model.LinkData;
import io.meeds.content.link.model.LinkSetting;
import io.meeds.content.link.service.LinkService;
import io.meeds.layout.model.EmailRendererSettingContext;

@ExtendWith(MockitoExtension.class)
class LinkEmailRendererPluginTest {

  private static final String     PAGE    = "portal::newsletters::nl3_abc";

  private static final String     NAME    = "Untitled-12-5f0c";

  private static final Identity   MANAGER = new Identity("manager");

  @Mock
  private LinkService             linkService;

  @InjectMocks
  private LinkEmailRendererPlugin plugin;

  /** The deletion is the owning Service's, its refusals included */
  @Test
  void testADeletionIsTransferredToTheServiceWithItsRefusals() throws Exception {
    plugin.deleteSetting(NAME, MANAGER);

    verify(linkService).deleteLinkSetting(NAME, MANAGER);

    doThrow(new IllegalAccessException("refused")).when(linkService).deleteLinkSetting(NAME, MANAGER);

    assertThrows(IllegalAccessException.class, () -> plugin.deleteSetting(NAME, MANAGER));
  }

  @Test
  void testKeysAndASettingsPage() {
    assertEquals("content/Links", plugin.getApplicationKey());
    assertEquals("link-settings", plugin.getSettingType());
    LinkSetting known = new LinkSetting();
    known.setPageReference(PAGE);
    when(linkService.getLinkSettingByName("known")).thenReturn(known);

    assertEquals(PAGE, plugin.getSettingPageReference("known"));
    assertNull(plugin.getSettingPageReference("unknown"));
  }

  @Test
  void testTheSettingsRecordedUnderAPageAreThoseTheLinksServiceLists() {
    when(linkService.getLinkSettingNames(PAGE)).thenReturn(List.of("first", "second"));

    assertEquals(List.of("first", "second"), plugin.getSettingNames(PAGE));
  }

  @Test
  void testSettingIsCreatedUnderTheModulesNameKeyedOnThePage() throws Exception {
    String name = plugin.createSetting(context(Map.of()));

    assertEquals(NAME, name);
    verify(linkService).initLinkSetting(NAME, PAGE, 5L);
    verify(linkService, never()).saveLinkData(anyString(), any(), any());
  }

  @Test
  void testANameASettingAlreadyHoldsIsRefusedBeforeAnyWrite() throws Exception {
    when(linkService.hasLinkSetting(NAME)).thenReturn(true);
    when(linkService.hasLinkSetting("source")).thenReturn(true);
    when(linkService.hasAccessPermission("source", MANAGER)).thenReturn(true);
    when(linkService.getLinkSettingByName("source", null, true)).thenReturn(new LinkSetting());

    var settingContext = context(Map.of());
    assertThrows(IllegalStateException.class, () -> plugin.createSetting(settingContext));
    assertThrows(IllegalStateException.class, () -> plugin.copySetting("source", settingContext));
    verify(linkService, never()).initLinkSetting(anyString(), anyString(), anyLong());
    verify(linkService, never()).copyLinkSetting(anyString(), anyString(), anyLong(), any(), any(), any());
  }

  @Test
  void testDataInitLinksAreImported() throws Exception {
    String name = plugin.createSetting(context(Map.of("data.init", "{\"sourceName\":\"source\",\"links\":[]}")));

    ArgumentCaptor<LinkData> data = ArgumentCaptor.forClass(LinkData.class);
    verify(linkService).initLinkSetting(name, PAGE, 5L);
    verify(linkService).saveLinkData(eq(name), data.capture(), eq(MANAGER));
    assertEquals("source", data.getValue().getSourceName());
  }

  @Test
  void testCopyCopiesTheSettingAndItsLinksAsTheRequester() throws Exception {
    LinkSetting source = new LinkSetting();
    source.setName("source");
    List<Link> links = List.of(new Link());
    when(linkService.hasLinkSetting("source")).thenReturn(true);
    when(linkService.hasAccessPermission("source", MANAGER)).thenReturn(true);
    when(linkService.getLinkSettingByName("source", null, true)).thenReturn(source);
    when(linkService.getLinkCopies("source")).thenReturn(links);

    String name = plugin.copySetting("source", context(Map.of("name", "source")));

    ArgumentCaptor<LinkSetting> copied = ArgumentCaptor.forClass(LinkSetting.class);
    verify(linkService).copyLinkSetting(eq(name), eq(PAGE), eq(5L), copied.capture(), eq(links), eq(MANAGER));
    assertNotSame(source, copied.getValue(), "the stored setting is never renamed in place");
    assertEquals("source", copied.getValue().getName());
  }

  @Test
  void testCopyOfUnreadableOrMissingLinksIsRefusedBeforeAnyWrite() throws Exception {
    when(linkService.hasLinkSetting("source")).thenReturn(true);
    when(linkService.hasAccessPermission("source", MANAGER)).thenReturn(false);

    assertThrows(IllegalAccessException.class, () -> plugin.copySetting("source", context(Map.of())));
    assertThrows(ObjectNotFoundException.class, () -> plugin.copySetting("gone", context(Map.of())));
    verify(linkService, never()).copyLinkSetting(anyString(), anyString(), anyLong(), any(), any(), any());
  }

  private EmailRendererSettingContext context(Map<String, String> preferences) {
    return new EmailRendererSettingContext(NAME, preferences, PAGE, 5, MANAGER, 7);
  }

}
