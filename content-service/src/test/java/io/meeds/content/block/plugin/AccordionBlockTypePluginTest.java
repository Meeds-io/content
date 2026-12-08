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

class AccordionBlockTypePluginTest {

  private final AccordionBlockTypePlugin plugin = new AccordionBlockTypePlugin();

  @Test
  void testAccordionSettingsAreAccepted() {
    Map<String, Object> group = new LinkedHashMap<>();
    group.put(ITEM_ID, "group-1");
    group.put("name", Map.of("en", "Pricing", "fr", "Tarifs"));
    Map<String, Object> groupedItem = item("item-1", "group-1", "free-trial");
    Map<String, Object> ungroupedItem = item("item-2", null, null);
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("firstItemOpen", true);
    settings.put("oneOpenAtATime", false);
    settings.put("openItemColor", "#476A9C");
    settings.put("groups", new ArrayList<>(List.of(group)));
    settings.put("items", new ArrayList<>(List.of(groupedItem, ungroupedItem)));

    assertEquals(AccordionBlockTypePlugin.TYPE, plugin.getType());
    assertEquals(settings, ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
  }

  @Test
  void testAnswerIsSanitizedWhenStored() {
    Map<String, Object> item = new LinkedHashMap<>();
    item.put("answer", Map.of("en", "<p>Yes<script>alert(1)</script></p>"));
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of("items", List.of(item)));

    String answer = (String) ((Map<?, ?>) ((Map<?, ?>) ((List<?>) settings.get("items")).get(0)).get("answer")).get("en");
    assertTrue(answer.contains("Yes"));
    assertFalse(answer.contains("script"));
  }

  @Test
  void testAccordionRefusesWhatItsSettingsDoNotOffer() {
    assertRefused(ContentBlockSettingsUtils.INVALID_COLOR, Map.of("openItemColor", "red"));
    assertRefused(ContentBlockSettingsUtils.INVALID_ANCHOR, Map.of("items", List.of(Map.of("anchor", "free trial"))));
    assertRefused(ContentBlockSettingsUtils.DUPLICATE_ANCHOR,
                  Map.of("items", List.of(Map.of("anchor", "faq"), Map.of("anchor", "faq"))));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_REFERENCE, Map.of("items", List.of(Map.of("group", "missing"))));
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG,
                  Map.of("items", List.of(Map.of("heading", Map.of("en", "a".repeat(301))))));
    assertRefused(ContentBlockSettingsUtils.TOO_MANY_ITEMS,
                  Map.of("groups", new ArrayList<>(Collections.nCopies(AccordionBlockTypePlugin.MAX_GROUPS + 1, Map.of()))));
    assertRefused(ContentBlockSettingsUtils.TOO_MANY_ITEMS,
                  Map.of("items", new ArrayList<>(Collections.nCopies(AccordionBlockTypePlugin.MAX_ITEMS + 1, Map.of()))));
  }

  private Map<String, Object> item(String id, String group, String anchor) {
    Map<String, Object> item = new LinkedHashMap<>();
    item.put(ITEM_ID, id);
    if (group != null) {
      item.put("group", group);
    }
    item.put("heading", Map.of("en", "Is there a free trial?"));
    item.put("answer", Map.of("en", "<p>Yes, <strong>30 days</strong>.</p>"));
    if (anchor != null) {
      item.put("anchor", anchor);
    }
    return item;
  }

  private void assertRefused(String messageCode, Map<String, Object> settings) {
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
    assertEquals(messageCode, exception.getMessage());
  }

}
