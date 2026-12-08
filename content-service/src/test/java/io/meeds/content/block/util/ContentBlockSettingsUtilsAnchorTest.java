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

import static io.meeds.content.block.model.ContentBlockField.anchor;
import static io.meeds.content.block.model.ContentBlockField.list;
import static io.meeds.content.block.model.ContentBlockField.reference;
import static io.meeds.content.block.model.ContentBlockField.text;
import static io.meeds.content.block.util.ContentBlockSettingsUtils.ITEM_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.meeds.content.block.model.ContentBlockSchema;

class ContentBlockSettingsUtilsAnchorTest {

  private static final ContentBlockSchema SCHEMA = new ContentBlockSchema("anchor-test",
                                                                          List.of(list("groups", 5, text("name", 10)),
                                                                                  list("items",
                                                                                       5,
                                                                                       reference("group", "groups"),
                                                                                       anchor("anchor"))));

  @Test
  void testAnchorsAndReferencesAreKeptAsGiven() {
    Map<String, Object> settings = Map.of("groups",
                                          List.of(Map.of(ITEM_ID, "g-1")),
                                          "items",
                                          List.of(Map.of(ITEM_ID, "i-1", "group", "g-1", "anchor", "Free-Trial-2"),
                                                  Map.of(ITEM_ID, "i-2", "anchor", "free-trial-2")));

    Map<String, Object> validated = ContentBlockSettingsUtils.validate(SCHEMA, settings);
    assertEquals(settings, validated);
    assertEquals(settings, ContentBlockSettingsUtils.resolve(SCHEMA, validated, List.of("en")));
  }

  @Test
  void testAnEmptyAnchorOrReferenceIsNone() {
    Map<?, ?> item = (Map<?, ?>) ((List<?>) ContentBlockSettingsUtils.validate(SCHEMA,
                                                                              Map.of("items",
                                                                                     List.of(Map.of(ITEM_ID,
                                                                                                    "i-1",
                                                                                                    "group",
                                                                                                    "",
                                                                                                    "anchor",
                                                                                                    ""))))
                                                                     .get("items")).get(0);
    assertFalse(item.containsKey("group"));
    assertFalse(item.containsKey("anchor"));
  }

  @Test
  void testAnchorRefusals() {
    assertRefused(ContentBlockSettingsUtils.INVALID_ANCHOR, Map.of("items", List.of(Map.of("anchor", "#faq"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_ANCHOR, Map.of("items", List.of(Map.of("anchor", "a\"onclick=x"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_ANCHOR, Map.of("items", List.of(Map.of("anchor", "a".repeat(65)))));
    assertRefused(ContentBlockSettingsUtils.INVALID_ANCHOR, Map.of("items", List.of(Map.of("anchor", 12))));
    assertRefused(ContentBlockSettingsUtils.DUPLICATE_ANCHOR,
                  Map.of("items", List.of(Map.of("anchor", "faq"), Map.of(), Map.of("anchor", "faq"))));
  }

  @Test
  void testReferenceRefusals() {
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_REFERENCE, Map.of("items", List.of(Map.of("group", "g-1"))));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_REFERENCE,
                  Map.of("groups", List.of(Map.of(ITEM_ID, "g-1")), "items", List.of(Map.of("group", "g-2"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("items", List.of(Map.of("group", "not/an id"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("items", List.of(Map.of("group", 1))));
  }

  private void assertRefused(String messageCode, Map<String, Object> settings) {
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> ContentBlockSettingsUtils.validate(SCHEMA, settings));
    assertEquals(messageCode, exception.getMessage());
  }

}
