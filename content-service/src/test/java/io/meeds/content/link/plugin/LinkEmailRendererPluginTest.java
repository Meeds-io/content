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

import io.meeds.layout.model.EmailRenderContext;
import io.meeds.layout.model.EmailBlock;
import org.exoplatform.commons.file.model.FileItem;
import java.util.Locale;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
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

  @Test
  void testTheReachableLinksAreRenderedWithWhatTheSettingShows() throws Exception {
    LinkSetting setting = new LinkSetting();
    setting.setName(NAME);
    setting.setHeader(Map.of("en", "Useful <links>"));
    setting.setShowName(true);
    setting.setShowIcon(true);
    Link intranet = link(5, "Intranet & co", "https://example.com/?a=1&b=2");
    Link gone = link(6, "Gone", "/portal/site/gone");
    when(linkService.getLinkSettingByName(NAME, "en", MANAGER)).thenReturn(setting);
    when(linkService.getLinks(NAME, "en", true)).thenReturn(List.of(intranet, gone));
    when(linkService.isLinkTargetAvailable(setting, intranet.getUrl(), MANAGER)).thenReturn(true);
    when(linkService.isLinkTargetAvailable(setting, gone.getUrl(), MANAGER)).thenReturn(false);
    when(linkService.getLinkIconFile(NAME, 5)).thenReturn(new FileItem(9L, "icon.png", "image/png", "links", 3, null, "", false, new java.io.ByteArrayInputStream(new byte[] { 1, 2, 3 })));

    EmailBlock block = plugin.render(renderContext(Map.of("name", NAME)));

    assertTrue(block.html().startsWith("<h3>Useful &lt;links&gt;</h3>"), block.html());
    assertTrue(block.html().contains("<a href=\"https://example.com/?a=1&amp;b=2\">"), block.html());
    assertTrue(block.html().contains("Intranet &amp; co</a>"), block.html());
    assertFalse(block.html().contains("Gone"), block.html());
    assertEquals(1, block.pictures().size());
    assertEquals("image/png", block.pictures().getFirst().mimeType());
    assertTrue(block.html().contains("src=\"" + block.pictures().getFirst().reference() + "\""), block.html());
    assertArrayEquals(new byte[] { 1, 2, 3 }, block.pictures().getFirst().source().open().readAllBytes());
  }

  @Test
  void testLinksTheUserMayNotReadOrNoneRenderNoBlock() throws Exception {
    when(linkService.getLinkSettingByName("refused", "en", MANAGER)).thenThrow(new IllegalAccessException("refused"));
    when(linkService.getLinkSettingByName("empty", "en", MANAGER)).thenReturn(new LinkSetting());

    assertNull(plugin.render(renderContext(Map.of("name", "refused"))));
    assertNull(plugin.render(renderContext(Map.of("name", "empty"))));
    assertNull(plugin.render(renderContext(Map.of("name", "gone"))));
    assertNull(plugin.render(renderContext(Map.of())));
  }

  private Link link(long id, String name, String url) {
    Link link = new Link();
    link.setId(id);
    link.setName(Map.of("en", name));
    link.setUrl(url);
    return link;
  }

  private EmailRenderContext renderContext(Map<String, String> preferences) {
    return new EmailRenderContext(preferences, Locale.ENGLISH, "https://platform.example", null, MANAGER);
  }

  @Test
  void testAnIconThatCantBeReadLeavesItsLinkWithItsName() throws Exception {
    LinkSetting setting = new LinkSetting();
    setting.setName(NAME);
    Link link = link(5, "Intranet", "https://example.com");
    when(linkService.getLinkSettingByName(NAME, "en", MANAGER)).thenReturn(setting);
    when(linkService.getLinks(NAME, "en", true)).thenReturn(List.of(link));
    when(linkService.isLinkTargetAvailable(setting, link.getUrl(), MANAGER)).thenReturn(true);
    when(linkService.getLinkIconFile(NAME, 5)).thenThrow(new java.io.IOException("storage"));

    EmailBlock block = plugin.render(renderContext(Map.of("name", NAME)));

    assertTrue(block.html().contains(">Intranet</a>"), block.html());
    assertTrue(block.pictures().isEmpty());
  }

}
