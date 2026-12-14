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
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.meeds.content.block.util.ContentBlockSettingsUtils;

class ResourceListBlockTypePluginTest {

  private final ResourceListBlockTypePlugin plugin = new ResourceListBlockTypePlugin();

  @Test
  void testResourceListSettingsAreAccepted() {
    Map<String, Object> category = new LinkedHashMap<>();
    category.put(ITEM_ID, "category-1");
    category.put("name", Map.of("en", "Case study", "fr", "Étude de cas"));
    Map<String, Object> resource = new LinkedHashMap<>();
    resource.put(ITEM_ID, "resource-1");
    resource.put("imageIcon", "fas fa-file-alt");
    resource.put("category", "category-1");
    resource.put("title", Map.of("en", "Ministry of Finance"));
    resource.put("summary", Map.of("en", "Oversees strategic missions."));
    resource.put("url", "/portal/public/case-studies/finance");
    resource.put("sameTab", true);
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("cardsPerRow", 4);
    settings.put("showSearch", true);
    settings.put("showFilters", true);
    settings.put("filterStyle", "pills");
    settings.put("showImage", true);
    settings.put("showCategory", false);
    settings.put("showSummary", true);
    settings.put("resourcesPerPage", 6);
    settings.put("pagination", "loadMore");
    settings.put("loadMoreLabel", Map.of("en", "Load more stories"));
    settings.put("categories", new ArrayList<>(List.of(category)));
    settings.put("resources", new ArrayList<>(List.of(resource)));

    assertEquals(ResourceListBlockTypePlugin.TYPE, plugin.getType());
    assertEquals(settings, ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
  }

  /**
   * The drawer offers these bounds (ResourceListStyle.js): one lowered or
   * raised here alone lets the drawer offer what the store refuses
   */
  @Test
  void testResourceListAcceptsWhatTheDrawerOffersAtItsBounds() {
    assertEquals(20, ResourceListBlockTypePlugin.MAX_CATEGORIES);
    assertEquals(100, ResourceListBlockTypePlugin.MAX_RESOURCES);
    assertEquals(24, ResourceListBlockTypePlugin.MAX_RESOURCES_PER_PAGE);

    assertAccepted(Map.of("cardsPerRow", 2));
    assertAccepted(Map.of("cardsPerRow", 4));
    assertAccepted(Map.of("resourcesPerPage", 1));
    assertAccepted(Map.of("resourcesPerPage", 24));
    assertAccepted(Map.of("loadMoreLabel", Map.of("en", "a".repeat(50))));
    assertAccepted(Map.of("categories", List.of(Map.of("name", Map.of("en", "a".repeat(100))))));
    assertAccepted(Map.of("resources", List.of(Map.of("title", Map.of("en", "a".repeat(150))))));
    assertAccepted(Map.of("resources", List.of(Map.of("summary", Map.of("en", "a".repeat(300))))));
    assertEquals(20, itemsAccepted("categories", 20));
    assertEquals(100, itemsAccepted("resources", 100));
  }

  @Test
  void testResourceListRefusesWhatItsSettingsDoNotOffer() {
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("cardsPerRow", 5));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("filterStyle", "chips"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("pagination", "infinite"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("resourcesPerPage", 0));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE,
                  Map.of("resourcesPerPage", ResourceListBlockTypePlugin.MAX_RESOURCES_PER_PAGE + 1));
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG, Map.of("loadMoreLabel", Map.of("en", "a".repeat(51))));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, Map.of("resources", List.of(Map.of("url", "javascript:alert(1)"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE,
                  Map.of("resources", List.of(Map.of("imageIcon", "<svg onload=x>"))));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_REFERENCE, Map.of("resources", List.of(Map.of("category", "missing"))));
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG,
                  Map.of("resources", List.of(Map.of("title", Map.of("en", "a".repeat(151))))));
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG,
                  Map.of("resources", List.of(Map.of("summary", Map.of("en", "a".repeat(301))))));
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG,
                  Map.of("categories", List.of(Map.of("name", Map.of("en", "a".repeat(101))))));
    assertRefused(ContentBlockSettingsUtils.TOO_MANY_ITEMS,
                  Map.of("categories",
                         new ArrayList<>(Collections.nCopies(ResourceListBlockTypePlugin.MAX_CATEGORIES + 1, Map.of()))));
    assertRefused(ContentBlockSettingsUtils.TOO_MANY_ITEMS,
                  Map.of("resources",
                         new ArrayList<>(Collections.nCopies(ResourceListBlockTypePlugin.MAX_RESOURCES + 1, Map.of()))));
  }

  private void assertAccepted(Map<String, Object> settings) {
    assertEquals(settings.keySet(), ContentBlockSettingsUtils.validate(plugin.getSchema(), settings).keySet());
  }

  private int itemsAccepted(String key, int count) {
    List<Object> items = new ArrayList<>();
    for (int i = 0; i < count; i++) {
      items.add(new LinkedHashMap<>(Map.of(ITEM_ID, key + "-" + i)));
    }
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of(key, items));
    return ((List<?>) settings.get(key)).size();
  }

  private void assertRefused(String messageCode, Map<String, Object> settings) {
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
    assertEquals(messageCode, exception.getMessage());
  }

}
