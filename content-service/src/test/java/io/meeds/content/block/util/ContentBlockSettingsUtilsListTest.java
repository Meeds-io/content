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

import static io.meeds.content.block.model.ContentBlockField.image;
import static io.meeds.content.block.model.ContentBlockField.list;
import static io.meeds.content.block.model.ContentBlockField.richText;
import static io.meeds.content.block.model.ContentBlockField.text;
import static io.meeds.content.block.util.ContentBlockSettingsUtils.IMAGE_ALT_TEXT;
import static io.meeds.content.block.util.ContentBlockSettingsUtils.IMAGE_FILE_ID;
import static io.meeds.content.block.util.ContentBlockSettingsUtils.IMAGE_UPLOAD_ID;
import static io.meeds.content.block.util.ContentBlockSettingsUtils.ITEM_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.meeds.content.block.model.ContentBlockSchema;

class ContentBlockSettingsUtilsListTest {

  private static final ContentBlockSchema SCHEMA = new ContentBlockSchema("list-test",
                                                                          List.of(image("cover"),
                                                                                  list("cards",
                                                                                       2,
                                                                                       image("image"),
                                                                                       text("name", 10),
                                                                                       richText("body", 100))));

  @Test
  void testItemWithNoIdGetsOneAndKeepsItsOrder() {
    Map<String, Object> settings = validate(Map.of("cards",
                                                   List.of(Map.of("name", Map.of("en", "First")),
                                                           Map.of(ITEM_ID, "kept-1", "name", Map.of("en", "Second")))));
    List<Map<String, Object>> cards = cards(settings);
    assertEquals(2, cards.size());
    assertTrue(((String) cards.get(0).get(ITEM_ID)).matches("[0-9a-f-]{36}"));
    assertEquals(Map.of("en", "First"), cards.get(0).get("name"));
    assertEquals("kept-1", cards.get(1).get(ITEM_ID));
    assertEquals(Map.of("en", "Second"), cards.get(1).get("name"));
  }

  @Test
  void testListRefusals() {
    assertRefused(Map.of("cards", "not a list"), ContentBlockSettingsUtils.INVALID_VALUE);
    assertRefused(Map.of("cards", List.of("not an item")), ContentBlockSettingsUtils.INVALID_VALUE);
    assertRefused(Map.of("cards", List.of(Map.of(), Map.of(), Map.of())), ContentBlockSettingsUtils.TOO_MANY_ITEMS);
    assertRefused(Map.of("cards", List.of(Map.of(ITEM_ID, "same"), Map.of(ITEM_ID, "same"))), ContentBlockSettingsUtils.INVALID_VALUE);
    assertRefused(Map.of("cards", List.of(Map.of(ITEM_ID, "not/an id"))), ContentBlockSettingsUtils.INVALID_VALUE);
    assertRefused(Map.of("cards", List.of(Map.of(ITEM_ID, 12))), ContentBlockSettingsUtils.INVALID_VALUE);
    assertRefused(Map.of("cards", List.of(Map.of("color", "#fff"))), ContentBlockSettingsUtils.UNKNOWN_FIELD);
    assertRefused(Map.of("cards", List.of(Map.of("name", Map.of("en", "Longer than ten")))),
                  ContentBlockSettingsUtils.TEXT_TOO_LONG);
  }

  @Test
  void testAListAtItsBoundIsAccepted() {
    assertEquals(2, cards(validate(Map.of("cards", List.of(Map.of(), Map.of())))).size());
    assertNull(validate(Map.of("cards", List.of())).get("cards"));
  }

  @Test
  void testImageIsAFileIdOrAnUploadId() {
    assertEquals(Map.of(IMAGE_FILE_ID, "12", IMAGE_ALT_TEXT, "A tree"),
                 validate(Map.of("cover", Map.of(IMAGE_FILE_ID, "12", IMAGE_ALT_TEXT, "A tree"))).get("cover"));
    assertEquals(Map.of(IMAGE_UPLOAD_ID, "1733-224"), validate(Map.of("cover", Map.of(IMAGE_UPLOAD_ID, "1733-224"))).get("cover"));
    assertEquals(Map.of(IMAGE_FILE_ID, "12"), validate(Map.of("cover", Map.of(IMAGE_FILE_ID, "12", IMAGE_ALT_TEXT, " "))).get("cover"));
    assertNull(validate(Map.of("cover", Map.of())).get("cover"));
    assertNull(validate(Map.of("cover", Map.of(IMAGE_ALT_TEXT, "No image"))).get("cover"));
  }

  @Test
  void testImageRefusals() {
    assertRefused(Map.of("cover", "12"), ContentBlockSettingsUtils.INVALID_IMAGE);
    assertRefused(Map.of("cover", Map.of(IMAGE_FILE_ID, "12", IMAGE_UPLOAD_ID, "1733")), ContentBlockSettingsUtils.INVALID_IMAGE);
    assertRefused(Map.of("cover", Map.of(IMAGE_FILE_ID, "abc")), ContentBlockSettingsUtils.INVALID_IMAGE);
    assertRefused(Map.of("cover", Map.of(IMAGE_FILE_ID, 12)), ContentBlockSettingsUtils.INVALID_IMAGE);
    assertRefused(Map.of("cover", Map.of(IMAGE_UPLOAD_ID, "../upload")), ContentBlockSettingsUtils.INVALID_IMAGE);
    assertRefused(Map.of("cover", Map.of(IMAGE_FILE_ID, "12", "url", "/file")), ContentBlockSettingsUtils.UNKNOWN_FIELD);
    assertRefused(Map.of("cover", Map.of(IMAGE_FILE_ID, "12", IMAGE_ALT_TEXT, "a".repeat(251))),
                  ContentBlockSettingsUtils.TEXT_TOO_LONG);
    assertEquals("a".repeat(250),
                 ((Map<?, ?>) validate(Map.of("cover",
                                              Map.of(IMAGE_FILE_ID, "12", IMAGE_ALT_TEXT, "a".repeat(250)))).get("cover")).get(IMAGE_ALT_TEXT));
  }

  @Test
  void testGetImagesFindsTheImagesOfItemsAsTheSettingsHoldThem() {
    Map<String, Object> settings = validate(Map.of("cover",
                                                   Map.of(IMAGE_FILE_ID, "1"),
                                                   "cards",
                                                   List.of(Map.of("image", Map.of(IMAGE_UPLOAD_ID, "1733")), Map.of())));
    List<Map<String, Object>> images = ContentBlockSettingsUtils.getImages(SCHEMA, settings);
    assertEquals(2, images.size());
    assertSame(settings.get("cover"), images.get(0));
    assertSame(cards(settings).get(0).get("image"), images.get(1));

    images.get(1).remove(IMAGE_UPLOAD_ID);
    images.get(1).put(IMAGE_FILE_ID, "2");
    assertEquals(Map.of(IMAGE_FILE_ID, "2"), cards(settings).get(0).get("image"));
    assertTrue(ContentBlockSettingsUtils.getImages(SCHEMA, Map.of()).isEmpty());
  }

  @Test
  void testResolveReadsEachItemInTheLanguageAsked() {
    Map<String, Object> stored = Map.of("cards",
                                        List.of(Map.of(ITEM_ID, "a", "name", Map.of("en", "Tree", "fr", "Arbre")),
                                                Map.of(ITEM_ID, "b", "name", Map.of("en", "Sea"))));
    List<Map<String, Object>> cards = cards(ContentBlockSettingsUtils.resolve(SCHEMA, stored, List.of("fr")));
    assertEquals(List.of(Map.of(ITEM_ID, "a", "name", "Arbre"), Map.of(ITEM_ID, "b", "name", "Sea")), cards);
  }

  @Test
  void testRichTextOfAnItemIsSanitizedOnEveryRead() {
    Map<String, Object> stored = Map.of("cards",
                                        List.of(Map.of(ITEM_ID, "a", "body", Map.of("en", "<p>Hi<script>alert(1)</script></p>"))));
    String resolved = (String) cards(ContentBlockSettingsUtils.resolve(SCHEMA, stored, List.of("en"))).get(0).get("body");
    assertFalse(resolved.contains("script"));
    Map<?, ?> sanitized = (Map<?, ?>) cards(ContentBlockSettingsUtils.sanitize(SCHEMA, stored)).get(0).get("body");
    assertFalse(((String) sanitized.get("en")).contains("script"));
    assertNotNull(cards(ContentBlockSettingsUtils.sanitize(SCHEMA, stored)).get(0).get(ITEM_ID));
  }

  private Map<String, Object> validate(Map<String, Object> settings) {
    return ContentBlockSettingsUtils.validate(SCHEMA, new HashMap<>(settings));
  }

  @SuppressWarnings("unchecked")
  private List<Map<String, Object>> cards(Map<String, Object> settings) {
    Object cards = settings.get("cards");
    return cards == null ? Collections.emptyList() : new ArrayList<>((List<Map<String, Object>>) cards);
  }

  private void assertRefused(Map<String, Object> settings, String messageCode) {
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> validate(settings));
    assertEquals(messageCode, exception.getMessage());
  }

}
