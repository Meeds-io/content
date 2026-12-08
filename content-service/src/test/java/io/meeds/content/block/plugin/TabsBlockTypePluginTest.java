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
package io.meeds.content.block.plugin;

import static io.meeds.content.block.util.ContentBlockSettingsUtils.ITEM_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.meeds.content.block.util.ContentBlockSettingsUtils;

class TabsBlockTypePluginTest {

  // The bounds of the Tabs, written out: a test reading the plugin's constants would move with them
  private static final int MAX_TABS = 12;

  private static final int MAX_NAME_LENGTH = 100;

  private static final int MAX_CONTENT_LENGTH = 20000;

  private static final int MAX_CAPTION_LENGTH = 300;

  private static final int MAX_LINK_LABEL_LENGTH = 50;

  private final TabsBlockTypePlugin plugin = new TabsBlockTypePlugin();

  @Test
  void testTabsSettingsAreAccepted() {
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("tabPosition", "left");
    settings.put("autoplay", true);
    settings.put("timePerTab", "8");
    settings.put("showProgress", false);
    settings.put("tabs", new ArrayList<>(List.of(tab("tab-1", "overview"), tab("tab-2", "pricing"))));

    assertEquals(TabsBlockTypePlugin.TYPE, plugin.getType());
    assertEquals(settings, ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
  }

  @Test
  void testContentIsSanitizedWhenStored() {
    Map<String, Object> tab = new LinkedHashMap<>();
    tab.put("content", Map.of("en", "<p>Plans<script>alert(1)</script></p>"));
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of("tabs", List.of(tab)));

    String content = (String) ((Map<?, ?>) ((Map<?, ?>) ((List<?>) settings.get("tabs")).get(0)).get("content")).get("en");
    assertTrue(content.contains("Plans"));
    assertFalse(content.contains("script"));
  }

  @Test
  void testTabsRefuseWhatTheirSettingsDoNotOffer() {
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("tabPosition", "bottom"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("timePerTab", "4"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("timePerTab", 5));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("autoplay", "true"));
    // The video of a tab comes with the Video application's field: until then a tab offers no video
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("tabs", List.of(Map.of("media", "video"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("tabs", List.of(Map.of("mediaPosition", "top"))));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, Map.of("tabs", List.of(Map.of("video", "https://example.org/a.mp4"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_COLOR, Map.of("tabs", List.of(Map.of("activeColor", "red"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL,
                  Map.of("tabs", List.of(Map.of("captionLinkUrl", "javascript:alert(1)"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("tabs", List.of(Map.of("captionLinkSameTab", "yes"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_ANCHOR, Map.of("tabs", List.of(Map.of("anchor", "our plans"))));
    assertRefused(ContentBlockSettingsUtils.DUPLICATE_ANCHOR,
                  Map.of("tabs", List.of(Map.of("anchor", "plans"), Map.of("anchor", "plans"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_IMAGE, Map.of("tabs", List.of(Map.of("image", "photo.png"))));
    assertRefused(ContentBlockSettingsUtils.TOO_MANY_ITEMS,
                  Map.of("tabs", new ArrayList<>(Collections.nCopies(MAX_TABS + 1, Map.of()))));
  }

  @Test
  void testTextsAreBoundedToTheirLength() {
    assertAccepted("name", MAX_NAME_LENGTH);
    assertAccepted("caption", MAX_CAPTION_LENGTH);
    assertAccepted("captionLinkLabel", MAX_LINK_LABEL_LENGTH);
    assertAccepted("content", MAX_CONTENT_LENGTH);
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG, tabWithText("name", MAX_NAME_LENGTH + 1));
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG, tabWithText("caption", MAX_CAPTION_LENGTH + 1));
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG,
                  tabWithText("captionLinkLabel", MAX_LINK_LABEL_LENGTH + 1));
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG,
                  Map.of("tabs",
                         List.of(Map.of("content",
                                        Map.of("en", "a".repeat(MAX_CONTENT_LENGTH + 1))))));
  }

  @Test
  void testTwelveTabsAreAccepted() {
    List<Map<String, Object>> tabs = new ArrayList<>();
    for (int i = 0; i < MAX_TABS; i++) {
      tabs.add(tab("tab-" + i, "tab-" + i));
    }
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of("tabs", tabs));
    assertEquals(MAX_TABS, ((List<?>) settings.get("tabs")).size());
  }

  private Map<String, Object> tab(String id, String anchor) {
    Map<String, Object> tab = new LinkedHashMap<>();
    tab.put(ITEM_ID, id);
    tab.put("name", Map.of("en", "Overview", "fr", "Aperçu"));
    tab.put("content", Map.of("en", "<p>Everything in <strong>one place</strong>.</p>"));
    tab.put("activeColor", "#476A9C");
    tab.put("media", "image");
    tab.put("mediaPosition", "right");
    tab.put("caption", Map.of("en", "The dashboard"));
    tab.put("captionLinkLabel", Map.of("en", "Learn more"));
    tab.put("captionLinkUrl", "https://meeds.io/dashboard");
    tab.put("captionLinkSameTab", true);
    tab.put("anchor", anchor);
    return tab;
  }

  private Map<String, Object> tabWithText(String key, int length) {
    return Map.of("tabs", List.of(Map.of(key, Map.of("en", "a".repeat(length)))));
  }

  private void assertAccepted(String key, int length) {
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(), tabWithText(key, length));
    assertEquals("a".repeat(length),
                 ((Map<?, ?>) ((Map<?, ?>) ((List<?>) settings.get("tabs")).get(0)).get(key)).get("en"));
  }

  private void assertRefused(String messageCode, Map<String, Object> settings) {
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
    assertEquals(messageCode, exception.getMessage());
  }

}
