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
package io.meeds.content.block.util;

import static io.meeds.content.block.model.ContentBlockField.bool;
import static io.meeds.content.block.model.ContentBlockField.color;
import static io.meeds.content.block.model.ContentBlockField.enumeration;
import static io.meeds.content.block.model.ContentBlockField.icon;
import static io.meeds.content.block.model.ContentBlockField.integer;
import static io.meeds.content.block.model.ContentBlockField.object;
import static io.meeds.content.block.model.ContentBlockField.richText;
import static io.meeds.content.block.model.ContentBlockField.text;
import static io.meeds.content.block.model.ContentBlockField.url;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import org.exoplatform.commons.utils.HTMLSanitizer;

import io.meeds.content.block.model.ContentBlockSchema;

class ContentBlockSettingsUtilsTest {

  private static final ContentBlockSchema SCHEMA = new ContentBlockSchema("test",
                                                                          List.of(text("label", 10),
                                                                                  richText("body", 200),
                                                                                  enumeration("style", "primary", "text"),
                                                                                  bool("sameTab"),
                                                                                  integer("size", 8, 96),
                                                                                  color("textColor"),
                                                                                  url("url"),
                                                                                  icon("icon"),
                                                                                  object("background",
                                                                                         enumeration("type", "color", "linear"),
                                                                                         color("from"),
                                                                                         integer("angle", 0, 360),
                                                                                         richText("note", 100))));

  @Test
  void testAcceptedSettingsAreKept() {
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("label", Map.of("en", "Read more"));
    settings.put("style", "primary");
    settings.put("sameTab", true);
    settings.put("size", 24);
    settings.put("textColor", "#FFFFFFAA");
    settings.put("url", "https://example.com/page?a=1");
    settings.put("icon", "fas fa-play");
    settings.put("background", new LinkedHashMap<>(Map.of("type", "linear", "from", "#fff", "angle", 90)));

    assertEquals(settings, ContentBlockSettingsUtils.validate(SCHEMA, settings));
  }

  @Test
  void testNullAndBlankValuesAreNotStored() {
    Map<String, Object> settings = new HashMap<>();
    settings.put("style", null);
    settings.put("url", "  ");
    Map<String, String> label = new HashMap<>();
    label.put("en", " ");
    label.put("fr", null);
    settings.put("label", label);
    settings.put("background", new HashMap<>());

    assertTrue(ContentBlockSettingsUtils.validate(SCHEMA, settings).isEmpty());
    assertTrue(ContentBlockSettingsUtils.validate(SCHEMA, null).isEmpty());
  }

  @Test
  void testUnknownKeyIsRefused() {
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, "onclick", "alert(1)");
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, "background", Map.of("image", "x"));
  }

  @Test
  void testValueOfAnotherKindIsRefused() {
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "style", "danger");
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "style", 1);
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "sameTab", "true");
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "size", 7);
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "size", 97);
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "size", 12.5d);
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "size", "12");
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "icon", "fa-play\" onload=\"x");
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "background", "red");
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "background", Map.of("angle", 361));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "label", "Read more");
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "label", Map.of("en", 1));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "label", Map.of("<script>", "x"));
  }

  @Test
  void testIntegerBoundsAreAccepted() {
    assertEquals(8, ContentBlockSettingsUtils.validate(SCHEMA, Map.of("size", 8)).get("size"));
    assertEquals(96, ContentBlockSettingsUtils.validate(SCHEMA, Map.of("size", 96L)).get("size"));
  }

  @Test
  void testTextLength() {
    assertEquals(Map.of("en", "0123456789"), ContentBlockSettingsUtils.validate(SCHEMA, Map.of("label", Map.of("en", "0123456789"))).get("label"));
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG, "label", Map.of("en", "01234567890"));
  }

  @Test
  void testTooManyLanguagesAreRefused() {
    Map<String, String> label = new HashMap<>();
    for (int i = 0; i <= ContentBlockSettingsUtils.MAX_LANGUAGES; i++) {
      label.put("l" + (char) ('a' + i / 26) + (char) ('a' + i % 26), "x");
    }
    assertRefused(ContentBlockSettingsUtils.TOO_MANY_LANGUAGES, "label", label);
  }

  @Test
  void testColors() {
    for (String valid : Arrays.asList("#fff", "#FFFA", "#a1B2c3", "#a1B2c3D4")) {
      assertEquals(valid, ContentBlockSettingsUtils.validate(SCHEMA, Map.of("textColor", valid)).get("textColor"));
    }
    for (String invalid : Arrays.asList("fff", "#ff", "#fffff", "#ggg", "red", "#fff;background:url(x)", "rgb(0,0,0)", "")) {
      assertRefused(ContentBlockSettingsUtils.INVALID_COLOR, "textColor", invalid);
    }
  }

  @Test
  void testAllowedLinkTargets() {
    assertEquals("https://example.com/a", ContentBlockSettingsUtils.toAllowedUrl("https://example.com/a"));
    assertEquals("HTTP://example.com", ContentBlockSettingsUtils.toAllowedUrl("HTTP://example.com"));
    assertEquals("mailto:john@example.com", ContentBlockSettingsUtils.toAllowedUrl(" mailto:john@example.com "));
    assertEquals("tel:+33123456789", ContentBlockSettingsUtils.toAllowedUrl("tel:+33 1 23 45 67 89"));
    assertEquals("/portal/public/contact", ContentBlockSettingsUtils.toAllowedUrl("/portal/public/contact"));
    assertEquals("/", ContentBlockSettingsUtils.toAllowedUrl("/"));
    assertEquals("#pricing", ContentBlockSettingsUtils.toAllowedUrl("#pricing"));
    // Characters a copy and paste leaves and nobody sees are not kept
    assertEquals("https://example.com/a", ContentBlockSettingsUtils.toAllowedUrl("\uFEFFhttps://exam\u200Bple.com/a"));
  }

  @Test
  void testRefusedLinkTargets() {
    for (String refused : Arrays.asList("javascript:alert(1)",
                                        "JavaScript:alert(1)",
                                        "java\tscript:alert(1)",
                                        "java\nscript:alert(1)",
                                        " \u0001javascript:alert(1)",
                                        "java​script:alert(1)",
                                        "data:text/html,<script>alert(1)</script>",
                                        "vbscript:x",
                                        "ftp://example.com",
                                        "//example.com/a",
                                        "/\\example.com/a",
                                        "/\t/example.com",
                                        "example.com",
                                        "www.example.com/a",
                                        ":x",
                                        "",
                                        "   ")) {
      assertNull(ContentBlockSettingsUtils.toAllowedUrl(refused), refused);
    }
    assertNull(ContentBlockSettingsUtils.toAllowedUrl(null));
    assertNull(ContentBlockSettingsUtils.toAllowedUrl("https://example.com/" + "a".repeat(ContentBlockSettingsUtils.MAX_URL_LENGTH)));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, "url", "javascript:alert(1)");
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, "url", 1);
  }

  @Test
  void testStoredLinkTargetHasNoWhitespace() {
    assertEquals("https://example.com/a", ContentBlockSettingsUtils.validate(SCHEMA, Map.of("url", " https://exam\tple.com/a\n")).get("url"));
  }

  @Test
  void testResolveReadsEachTextInTheFirstLanguageStored() {
    Map<String, Object> label = new LinkedHashMap<>();
    label.put("de", "Mehr");
    label.put("en", "More");
    label.put("fr", "Plus");
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("label", label);
    settings.put("style", "primary");
    settings.put("background", Map.of("type", "linear", "angle", 90));

    Map<String, Object> resolved = ContentBlockSettingsUtils.resolve(SCHEMA, settings, List.of("fr", "en"));
    assertEquals("Plus", resolved.get("label"));
    assertEquals("primary", resolved.get("style"));
    assertEquals(Map.of("type", "linear", "angle", 90), resolved.get("background"));

    assertEquals("More", ContentBlockSettingsUtils.resolve(SCHEMA, settings, List.of("it", "en")).get("label"));
    assertEquals("Mehr", ContentBlockSettingsUtils.resolve(SCHEMA, settings, List.of("it")).get("label"));
    assertEquals("Mehr", ContentBlockSettingsUtils.resolve(SCHEMA, settings, List.of()).get("label"));
    assertTrue(ContentBlockSettingsUtils.resolve(SCHEMA, null, List.of("en")).isEmpty());
  }

  @Test
  void testResolveLeavesOutAKeyTheSchemaDoesNotHold() {
    Map<String, Object> settings = Map.of("style", "primary", "removedKey", "x");
    assertEquals(Map.of("style", "primary"), ContentBlockSettingsUtils.resolve(SCHEMA, settings, List.of("en")));
  }

  @Test
  void testResolveSanitizesHtmlTexts() {
    Map<String, Object> settings = Map.of("body", Map.of("en", "<p>Hello</p><script>alert(1)</script>"),
                                          "label", Map.of("en", "<b>kept</b>"));
    Map<String, Object> resolved = ContentBlockSettingsUtils.resolve(SCHEMA, settings, List.of("en"));
    String body = (String) resolved.get("body");
    assertTrue(body.contains("Hello"), body);
    assertFalse(body.contains("script"), body);
    // A plain text is stored and read as typed: its reader prints it as text
    assertEquals("<b>kept</b>", resolved.get("label"));
  }

  @Test
  void testHtmlTextTheSanitizerFailsOnIsReadEmpty() {
    Map<String, Object> settings = Map.of("body", Map.of("en", "<p>Hello</p>"), "style", "text");
    try (MockedStatic<HTMLSanitizer> sanitizer = mockStatic(HTMLSanitizer.class)) {
      sanitizer.when(() -> HTMLSanitizer.sanitize(anyString())).thenThrow(new AssertionError("policy"));
      Map<String, Object> resolved = ContentBlockSettingsUtils.resolve(SCHEMA, settings, List.of("en"));
      assertEquals("", resolved.get("body"));
      assertEquals("text", resolved.get("style"));
    }
    try (MockedStatic<HTMLSanitizer> sanitizer = mockStatic(HTMLSanitizer.class)) {
      sanitizer.when(() -> HTMLSanitizer.sanitize(anyString())).thenThrow(new IllegalStateException("policy"));
      assertEquals("", ContentBlockSettingsUtils.resolve(SCHEMA, settings, List.of("en")).get("body"));
    }
  }

  @Test
  void testHtmlTextIsSanitizedBeforeItIsStored() {
    Map<String, Object> settings = Map.of("body", Map.of("en", "<p>Hello</p><script>alert(1)</script>", "fr", "<script>alert(1)</script>"),
                                          "label", Map.of("en", "<b>ok</b>"));
    Map<String, Object> stored = ContentBlockSettingsUtils.validate(SCHEMA, settings);
    Map<?, ?> body = (Map<?, ?>) stored.get("body");
    assertTrue(((String) body.get("en")).contains("Hello"), body.toString());
    assertFalse(body.toString().contains("script"), body.toString());
    // Nothing is left of the French text: it is not stored
    assertFalse(body.containsKey("fr"));
    assertEquals(Map.of("en", "<b>ok</b>"), stored.get("label"));
  }

  @Test
  void testHtmlTextIsBoundedAsStored() {
    // 23 characters as typed, more once the sanitizer has written its entities
    String typed = "Tom's \"x\" a&b 1+1=2 a@b";
    ContentBlockSchema schema = new ContentBlockSchema("test", List.of(richText("body", 60), richText("short", 30)));
    Map<?, ?> stored = (Map<?, ?>) ContentBlockSettingsUtils.validate(schema, Map.of("body", Map.of("en", typed))).get("body");
    String storedText = (String) stored.get("en");
    assertTrue(storedText.length() > 30, storedText);
    // What an editor receives is accepted again, unchanged
    assertEquals(stored, ContentBlockSettingsUtils.validate(schema, Map.of("body", stored)).get("body"));
    Map<String, Object> tooLong = Map.of("short", Map.of("en", typed));
    assertEquals(ContentBlockSettingsUtils.TEXT_TOO_LONG,
                 assertThrows(IllegalArgumentException.class, () -> ContentBlockSettingsUtils.validate(schema, tooLong)).getMessage());
  }

  @Test
  void testHtmlTextTheSanitizerFailsOnIsNotStored() {
    try (MockedStatic<HTMLSanitizer> sanitizer = mockStatic(HTMLSanitizer.class)) {
      sanitizer.when(() -> HTMLSanitizer.sanitize(anyString())).thenThrow(new AssertionError("policy"));
      assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "body", Map.of("en", "<p>Hello</p>"));
    }
  }

  @Test
  void testSanitizeKeepsEveryLanguageAndCleansHtmlTexts() {
    Map<String, Object> settings = Map.of("body", Map.of("en", "<p>Hello</p><script>alert(1)</script>", "fr", "<p>Bonjour</p>"),
                                          "label", Map.of("en", "<b>kept</b>", "fr", "gardé"),
                                          "style", "text",
                                          "background", Map.of("type", "color", "note", Map.of("en", "<i>n</i><script>alert(2)</script>")));
    Map<String, Object> sanitized = ContentBlockSettingsUtils.sanitize(SCHEMA, settings);
    Map<?, ?> body = (Map<?, ?>) sanitized.get("body");
    assertEquals(2, body.size());
    assertTrue(((String) body.get("en")).contains("Hello"), body.toString());
    assertTrue(((String) body.get("fr")).contains("Bonjour"), body.toString());
    assertFalse(body.toString().contains("script"), body.toString());
    assertEquals(Map.of("en", "<b>kept</b>", "fr", "gardé"), sanitized.get("label"));
    assertEquals("text", sanitized.get("style"));
    Map<?, ?> background = (Map<?, ?>) sanitized.get("background");
    assertEquals("color", background.get("type"));
    assertFalse(background.get("note").toString().contains("script"), background.toString());
    assertTrue(ContentBlockSettingsUtils.sanitize(SCHEMA, null).isEmpty());
  }

  private void assertRefused(String messageCode, String key, Object value) {
    Map<String, Object> settings = new HashMap<>();
    settings.put(key, value);
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> ContentBlockSettingsUtils.validate(SCHEMA, settings));
    assertEquals(messageCode, exception.getMessage());
  }

}
