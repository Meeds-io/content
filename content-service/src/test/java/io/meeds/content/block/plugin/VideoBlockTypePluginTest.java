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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.meeds.content.block.util.ContentBlockSettingsUtils;

class VideoBlockTypePluginTest {

  private final VideoBlockTypePlugin plugin = new VideoBlockTypePlugin();

  private static final String DOCUMENT_URL = "/portal/rest/v1/documents/content/3f2a-91";

  @Test
  void testVideoSettingsAreAccepted() {
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("source", "url");
    settings.put("url", "https://www.youtube.com/watch?v=abcdefghijk");
    settings.put("video", new LinkedHashMap<>(Map.of("fileId", "12")));
    settings.put("cover", new LinkedHashMap<>(Map.of("fileId", "13", "altText", "A harbour at dawn")));
    settings.put("format", "9:16");

    assertEquals("video", plugin.getType());
    assertEquals(settings, ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
    assertEquals(Map.of("source", "upload", "video", Map.of("uploadId", "4521-1765700000000")),
                 ContentBlockSettingsUtils.validate(plugin.getSchema(),
                                                    Map.of("source", "upload", "video", Map.of("uploadId", "4521-1765700000000"))));
    for (String format : List.of("16:9", "4:3", "1:1", "9:16")) {
      assertEquals(Map.of("format", format), ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of("format", format)));
    }
  }

  @Test
  void testVideoRefusesWhatItsSettingsDoNotOffer() {
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("source", "library"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("format", "21:9"));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, Map.of("autoplay", true));
    assertRefused(ContentBlockSettingsUtils.INVALID_VIDEO, Map.of("video", "film.mp4"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VIDEO, Map.of("video", Map.of("fileId", "12", "uploadId", "34")));
    assertRefused(ContentBlockSettingsUtils.INVALID_VIDEO, Map.of("video", Map.of("fileId", "../12")));
    assertRefused(ContentBlockSettingsUtils.INVALID_VIDEO, Map.of("video", Map.of("uploadId", "a b")));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, Map.of("video", Map.of("fileId", "12", "altText", "A film")));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, Map.of("video", Map.of("fileId", "12", "url", "https://example.org")));
    assertRefused(ContentBlockSettingsUtils.INVALID_IMAGE, Map.of("cover", "cover.png"));
  }

  @Test
  void testVideoAddressIsAWebAddressOnly() {
    assertEquals("http://example.org/a.mp4", validatedUrl("http://example.org/a.mp4"));
    assertEquals("HTTPS://example.org/a.mp4", validatedUrl("HTTPS://example.org/a.mp4"));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, Map.of("url", "/portal/rest/files/a.mp4"));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, Map.of("url", "#video"));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, Map.of("url", "mailto:john@example.org"));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, Map.of("url", "tel:0612345678"));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, Map.of("url", "javascript:alert(1)"));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, Map.of("url", "data:video/mp4;base64,AAAA"));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, Map.of("url", "//example.org/a.mp4"));
    assertTrue(ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of("url", " ")).isEmpty());
  }

  @Test
  void testADocumentIsReadFromAServiceOfThePlatformOnly() {
    Map<String, Object> document = Map.of("url", DOCUMENT_URL, "name", " Film.mp4 ");
    assertEquals(Map.of("url", DOCUMENT_URL, "name", "Film.mp4"), validatedDocument(document));
    assertEquals(Map.of("url", DOCUMENT_URL), validatedDocument(Map.of("url", DOCUMENT_URL)));
    assertTrue(ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of("document", Map.of())).isEmpty());

    for (String url : List.of("https://example.org/portal/rest/v1/documents/content/3f2a-91",
                              "//example.org/portal/rest/v1/documents/content/3f2a-91",
                              // Another service of the platform, one that acts on a simple read included
                              "/portal/rest/files/a.mp4",
                              "/portal/rest/social/notifications/validateRequestToJoinSpace/12/john",
                              "/portal/rest/v1/documents/3f2a-91",
                              "/portal/rest/v1/documents/content",
                              "/portal/rest/v1/documents/content/",
                              "/portal/rest/v1/documents/content/3f2a-91/",
                              "/portal/rest/v1/documents/content/3f2a/91",
                              "/portal/rest/v1/documents/content/..",
                              "/portal/rest/v1/documents/content/3f2a.91",
                              "/portal/rest/v1/documents/content/3f2a-91?delete=true",
                              "/portal/rest/v1/documents/content/3f2a-91#b",
                              "/portal/rest/v1/documents/content/3f2a%2e91",
                              "/portal/rest/v1/documents/content/3f2a 91",
                              "/portal/rest/v1/documents/content/" + "a".repeat(65),
                              "/portal/rest/x/v1/documents/content/3f2a-91",
                              "/portal/v1/documents/content/3f2a-91",
                              "portal/rest/v1/documents/content/3f2a-91",
                              "/portal/dw/home",
                              "javascript:alert(1)",
                              "/" + "a".repeat(ContentBlockSettingsUtils.MAX_URL_LENGTH) + "/rest/v1/documents/content/3f2a-91")) {
      assertRefused(ContentBlockSettingsUtils.INVALID_FILE_LINK, Map.of("document", Map.of("url", url)));
    }
    assertRefused(ContentBlockSettingsUtils.INVALID_FILE_LINK, Map.of("document", DOCUMENT_URL));
    assertRefused(ContentBlockSettingsUtils.INVALID_FILE_LINK, Map.of("document", Map.of("name", "Film.mp4")));
    assertRefused(ContentBlockSettingsUtils.INVALID_FILE_LINK, Map.of("document", Map.of("url", 12)));
    assertRefused(ContentBlockSettingsUtils.INVALID_FILE_LINK,
                  Map.of("document", Map.of("url", DOCUMENT_URL, "name", Map.of("en", "Film"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_FILE_LINK,
                  Map.of("document",
                         Map.of("url", DOCUMENT_URL, "name", "a".repeat(ContentBlockSettingsUtils.MAX_FILE_NAME_LENGTH + 1))));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD,
                  Map.of("document", Map.of("url", DOCUMENT_URL, "fileId", "12")));
    // A linked file is no file of the block
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of("document", document));
    assertEquals(List.of(), ContentBlockSettingsUtils.getVideos(plugin.getSchema(), settings));
    assertEquals(List.of(), ContentBlockSettingsUtils.getImages(plugin.getSchema(), settings));
  }

  @Test
  void testAReaderGetsThePathOfTheDocumentWithoutItsName() {
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(),
                                                                      Map.of("source",
                                                                             "documents",
                                                                             "document",
                                                                             Map.of("url", DOCUMENT_URL, "name", "Salaries 2026.mp4")));
    assertEquals(Map.of("url", DOCUMENT_URL, "name", "Salaries 2026.mp4"), settings.get("document"));
    // The block's editor reads the name it chose the file under
    assertEquals(Map.of("url", DOCUMENT_URL, "name", "Salaries 2026.mp4"),
                 ContentBlockSettingsUtils.sanitize(plugin.getSchema(), settings).get("document"));
    assertEquals(Map.of("source", "documents", "document", Map.of("url", DOCUMENT_URL)),
                 ContentBlockSettingsUtils.resolve(plugin.getSchema(), settings, List.of("en")));
    assertEquals(Map.of("source", "documents"),
                 ContentBlockSettingsUtils.resolve(plugin.getSchema(),
                                                   Map.of("source", "documents", "document", Map.of("name", "Salaries 2026.mp4")),
                                                   List.of("en")));
  }

  @Test
  void testAVideoWithNoFileIsNotKept() {
    assertTrue(ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of("video", Map.of())).isEmpty());
    assertEquals(List.of(), ContentBlockSettingsUtils.getVideos(plugin.getSchema(), Map.of("source", "url")));
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(),
                                                                      Map.of("video",
                                                                             Map.of("fileId", "12"),
                                                                             "cover",
                                                                             Map.of("fileId", "13")));
    // A video is no image of the block, and its cover no video
    assertEquals(List.of(Map.of("fileId", "12")), ContentBlockSettingsUtils.getVideos(plugin.getSchema(), settings));
    assertEquals(List.of(Map.of("fileId", "13")), ContentBlockSettingsUtils.getImages(plugin.getSchema(), settings));
  }

  private Object validatedDocument(Map<String, Object> document) {
    return ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of("document", document)).get("document");
  }

  private Object validatedUrl(String url) {
    return ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of("url", url)).get("url");
  }

  private void assertRefused(String messageCode, Map<String, Object> settings) {
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
    assertEquals(messageCode, exception.getMessage());
  }

}
