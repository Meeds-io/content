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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.meeds.content.block.util.ContentBlockSettingsUtils;

class ButtonBlockTypePluginTest {

  private static final String         DOCUMENT_URL = "/portal/rest/v1/documents/content/3f2a-91";

  private final ButtonBlockTypePlugin plugin       = new ButtonBlockTypePlugin();

  @Test
  void testButtonSettingsAreAccepted() {
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("label", Map.of("en", "Contact us", "fr", "Contactez-nous"));
    settings.put("action", "link");
    settings.put("url", "/portal/public/contact");
    settings.put("sameTab", true);
    settings.put("style", "outline");
    settings.put("background", Map.of("type", "angular", "from", "#000000", "to", "#FFFFFF", "startAngle", 45));
    settings.put("textColor", "#FFFFFF");
    settings.put("radius", Map.of("topLeft", 8, "topRight", 8, "bottomRight", 0, "bottomLeft", 0));
    settings.put("icon", Map.of("position", "before", "name", "fa-envelope", "size", 16));
    settings.put("alignment", "center");

    assertEquals("button", plugin.getType());
    assertEquals(settings, ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
  }

  @Test
  void testButtonShowsAnUploadedImageInsteadOfAnIcon() {
    Map<String, Object> settings = Map.of("icon",
                                          Map.of("position",
                                                 "before",
                                                 "image",
                                                 Map.of("uploadId", "4521-1765700000000"),
                                                 "imageAltText",
                                                 Map.of("en", "LinkedIn", "fr", "Page LinkedIn"),
                                                 "size",
                                                 20));
    Map<String, Object> validated = ContentBlockSettingsUtils.validate(plugin.getSchema(), settings);
    assertEquals(settings, validated);
    // An image of the block: it is checked, kept and copied as those of the other applications
    assertEquals(List.of(Map.of("uploadId", "4521-1765700000000")),
                 ContentBlockSettingsUtils.getImages(plugin.getSchema(), validated));

    assertRefused(ContentBlockSettingsUtils.INVALID_IMAGE, "icon", Map.of("image", Map.of("fileId", "../12")));
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG, "icon", Map.of("imageAltText", Map.of("en", "a".repeat(251))));
  }

  @Test
  void testButtonRefusesWhatItsSettingsDoNotOffer() {
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG, "label", Map.of("en", "a".repeat(101)));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "action", "script");
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, "url", "javascript:alert(1)");
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "style", "danger");
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "background", Map.of("type", "image"));
    assertRefused(ContentBlockSettingsUtils.INVALID_COLOR, "background", Map.of("from", "red"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "radius", Map.of("topLeft", 101));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "icon", Map.of("position", "above"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "alignment", "justify");
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, "html", "<b>x</b>");
  }

  @Test
  void testButtonPlaysAVideoOfTheVideoAppSources() {
    Map<String, Object> byUrl = new LinkedHashMap<>();
    byUrl.put("action", "video");
    byUrl.put("video", Map.of("source", "url", "url", "https://www.youtube.com/watch?v=abcdefghijk"));
    assertEquals(byUrl, ContentBlockSettingsUtils.validate(plugin.getSchema(), byUrl));

    Map<String, Object> fromDocuments = Map.of("action",
                                               "video",
                                               "video",
                                               Map.of("source", "documents", "document", Map.of("url", DOCUMENT_URL, "name", "Film.mp4")));
    assertEquals(fromDocuments, ContentBlockSettingsUtils.validate(plugin.getSchema(), fromDocuments));

    // The uploaded video of the popup is a video of the block: it is checked,
    // kept, copied and noticed in templates as the Video app's
    Map<String, Object> uploaded = ContentBlockSettingsUtils.validate(plugin.getSchema(),
                                                                      Map.of("action",
                                                                             "video",
                                                                             "video",
                                                                             Map.of("source",
                                                                                    "upload",
                                                                                    "video",
                                                                                    Map.of("uploadId", "4521-1765700000000"))));
    assertEquals(List.of(Map.of("uploadId", "4521-1765700000000")),
                 ContentBlockSettingsUtils.getVideos(plugin.getSchema(), uploaded));
    assertEquals(List.of(), ContentBlockSettingsUtils.getImages(plugin.getSchema(), uploaded));
  }

  @Test
  void testButtonVideoFollowsTheVideoAppRules() {
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "video", Map.of("source", "library"));
    // A link of the page is no video: a video address is a web address only
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, "video", Map.of("url", "#video"));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, "video", Map.of("url", "/portal/rest/files/a.mp4"));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, "video", Map.of("url", "javascript:alert(1)"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VIDEO, "video", Map.of("video", Map.of("fileId", "../12")));
    assertRefused(ContentBlockSettingsUtils.INVALID_FILE_LINK, "video", Map.of("document", Map.of("url", "/portal/rest/files/a.mp4")));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, "video", Map.of("cover", Map.of("fileId", "13")));
    // The link of the button keeps its own rules: an anchor of the page
    assertEquals(Map.of("url", "#contact"), ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of("url", "#contact")));
  }

  @Test
  void testAReaderGetsThePathOfTheButtonDocumentWithoutItsName() {
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(),
                                                                      Map.of("video",
                                                                             Map.of("source",
                                                                                    "documents",
                                                                                    "document",
                                                                                    Map.of("url", DOCUMENT_URL, "name", "Film.mp4"))));
    assertEquals(Map.of("video", Map.of("source", "documents", "document", Map.of("url", DOCUMENT_URL))),
                 ContentBlockSettingsUtils.resolve(plugin.getSchema(), settings, List.of("en")));
  }

  private void assertRefused(String messageCode, String key, Object value) {
    IllegalArgumentException exception =
                                       assertThrows(IllegalArgumentException.class,
                                                    () -> ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of(key, value)));
    assertEquals(messageCode, exception.getMessage());
  }

}
