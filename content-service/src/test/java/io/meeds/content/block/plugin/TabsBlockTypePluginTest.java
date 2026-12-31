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

  private static final String DOCUMENT_URL = "/portal/rest/v1/documents/content/3f2a-91";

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
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("tabs", List.of(Map.of("media", "audio"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("tabs", List.of(Map.of("mediaPosition", "top"))));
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
  void testTheMediaOfTheTabsShowInAFrame() {
    Map<String, Object> frame = new LinkedHashMap<>();
    frame.put("frameColor", "dark");
    frame.put("backgroundColor", "#f0f4f8");
    frame.put("accentPosition", "bottom-left");
    frame.put("radius", 200);
    frame.put("marginTop", 24);
    frame.put("marginRight", 24);
    frame.put("marginBottom", 0);
    frame.put("marginLeft", 24);
    Map<String, Object> settings = Map.of("frame", frame);
    assertEquals(settings, ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));

    for (Map<String, Object> refused : List.of(Map.<String, Object> of("frameColor", "red"),
                                               Map.<String, Object> of("accentPosition", "top-left"),
                                               Map.<String, Object> of("radius", 201),
                                               Map.<String, Object> of("marginTop", -1),
                                               Map.<String, Object> of("marginLeft", "24px"))) {
      assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("frame", refused));
    }
    assertRefused(ContentBlockSettingsUtils.INVALID_COLOR, Map.of("frame", Map.of("backgroundColor", "red")));
  }

  @Test
  void testTheImageOfATabHasAFormatAndAnOrientation() {
    for (String format : List.of("custom", "landscape", "portrait", "square", "phone", "tablet", "laptop", "browser")) {
      Map<String, Object> settings = Map.of("tabs",
                                            List.of(Map.of("id", "tab-1", "format", format, "orientation", "vertical")));
      assertEquals(settings, ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
    }
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("tabs", List.of(Map.of("format", "watch"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("tabs", List.of(Map.of("orientation", "diagonal"))));
  }

  @Test
  void testATabShowsAVideoOfTheVideoAppSources() {
    for (Map<String, Object> video : List.of(Map.<String, Object> of("source", "url", "url", "https://www.youtube.com/watch?v=abcdefghijk"),
                                             Map.<String, Object> of("source",
                                                                     "documents",
                                                                     "document",
                                                                     Map.of("url", DOCUMENT_URL, "name", "Film.mp4")),
                                             Map.<String, Object> of("source",
                                                                     "upload",
                                                                     "video",
                                                                     Map.of("fileId", "12"),
                                                                     "cover",
                                                                     Map.of("fileId", "13", "altText", "The dashboard")))) {
      Map<String, Object> settings = tabWithVideo(video);
      assertEquals(settings, ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
    }
  }

  @Test
  void testTheFilesOfATabVideoAreThoseOfTheBlock() {
    // Found there, they are checked, kept, copied and deleted as the Video app's, and the notice of the templates
    // tells the uploaded video is not included
    Map<String, Object> settings = tabWithVideo(Map.of("source",
                                                       "upload",
                                                       "video",
                                                       Map.of("uploadId", "4521-1765700000000"),
                                                       "cover",
                                                       Map.of("fileId", "13")));
    settings = ContentBlockSettingsUtils.validate(plugin.getSchema(), settings);
    assertEquals(List.of(Map.of("uploadId", "4521-1765700000000")),
                 ContentBlockSettingsUtils.getVideos(plugin.getSchema(), settings));
    assertEquals(List.of(Map.of("fileId", "13")), ContentBlockSettingsUtils.getImages(plugin.getSchema(), settings));
  }

  @Test
  void testATabVideoFollowsTheVideoAppRules() {
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, tabWithVideo(Map.of("source", "library")));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, tabWithVideo(Map.of("url", "/portal/rest/files/a.mp4")));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, tabWithVideo(Map.of("url", "javascript:alert(1)")));
    assertRefused(ContentBlockSettingsUtils.INVALID_VIDEO, tabWithVideo(Map.of("video", Map.of("fileId", "../12"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_FILE_LINK,
                  tabWithVideo(Map.of("document", Map.of("url", "/portal/rest/files/a.mp4"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_IMAGE, tabWithVideo(Map.of("cover", "photo.png")));
    // A tab's video is always 16:9
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, tabWithVideo(Map.of("format", "4:3")));
  }

  @Test
  void testAReaderGetsThePathOfATabDocumentWithoutItsName() {
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(),
                                                                      tabWithVideo(Map.of("source",
                                                                                          "documents",
                                                                                          "document",
                                                                                          Map.of("url",
                                                                                                 DOCUMENT_URL,
                                                                                                 "name",
                                                                                                 "Film.mp4"))));
    Map<?, ?> tab = (Map<?, ?>) ((List<?>) ContentBlockSettingsUtils.resolve(plugin.getSchema(), settings, List.of("en"))
                                                                   .get("tabs")).get(0);
    assertEquals(Map.of("source", "documents", "document", Map.of("url", DOCUMENT_URL)), tab.get("video"));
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

  private Map<String, Object> tabWithVideo(Map<String, Object> video) {
    return Map.of("tabs", List.of(Map.of("id", "tab-1", "media", "video", "video", video)));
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
