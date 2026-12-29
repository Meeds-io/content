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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import io.meeds.content.block.constant.ContentBlockScope;
import io.meeds.content.block.model.ContentBlock;
import io.meeds.content.block.service.ConsentEmbeddedContentService;
import io.meeds.content.block.util.ContentBlockSettingsUtils;

class CookieConsentBlockTypePluginTest {

  private final CookieConsentBlockTypePlugin plugin = new CookieConsentBlockTypePlugin();

  private final ContentBlock                 block  = new ContentBlock(1,
                                                                       "consentBlock",
                                                                       CookieConsentBlockTypePlugin.TYPE,
                                                                       ContentBlockScope.SITE,
                                                                       "portal",
                                                                       "site",
                                                                       null,
                                                                       null);

  @BeforeEach
  void setUp() {
    // The file content declares
    ConsentEmbeddedContentService embeddedContentService = new ConsentEmbeddedContentService();
    embeddedContentService.init();
    ReflectionTestUtils.setField(plugin, "consentEmbeddedContentService", embeddedContentService);
  }

  @Test
  void testANewConsentHasTheDefaultCategories() {
    JSONObject rules = rules(null);

    assertEquals("consentBlock", rules.getString("block"));
    assertEquals(6, rules.getInt("months"));
    assertEquals(List.of("necessary", "audience", "videos"), ids(rules));
    assertEquals(List.of(), items(rules, 1));
    assertEquals(List.of("embed-video"), items(rules, 2));
    assertEquals(true, category(rules, 0).getBoolean("necessary"));
    assertEquals(false, category(rules, 2).getBoolean("necessary"));
  }

  @Test
  void testTheStoredCategoriesAreTheRules() {
    JSONObject rules = rules(settings("12",
                                      category("ads", "js-1", "js-2"),
                                      category("necessary", "js-3"),
                                      category("audience", "js-2", "js-4")));

    assertEquals(12, rules.getInt("months"));
    // Necessary first and without items, an item in the first category that has it
    assertEquals(List.of("necessary", "ads", "audience"), ids(rules));
    assertEquals(List.of(), items(rules, 0));
    assertEquals(List.of("js-1", "js-2"), items(rules, 1));
    assertEquals(List.of("js-4"), items(rules, 2));

    // Necessary can't be removed, the other ones can
    assertEquals(List.of("necessary"), ids(rules(settings("6"))));
  }

  @Test
  void testTheVisitorsAreAskedAgainOnlyWhenACategoryOrItsItemsChange() {
    String hash = hash(settings("6", category("a", "js-1", "js-2"), category("b")));

    assertEquals(hash, hash(settings("3", category("b"), category("a", "js-2", "js-1"))), "moved, duration");
    Map<String, Object> renamed = category("a", "js-1", "js-2");
    renamed = new HashMap<>(renamed);
    renamed.put("name", Map.of("en", "Renamed"));
    assertEquals(hash, hash(settings("6", renamed, category("b"))), "renamed");

    assertNotEquals(hash, hash(settings("6", category("a", "js-1", "js-2"), category("b"), category("c"))), "added");
    assertNotEquals(hash, hash(settings("6", category("a", "js-1"), category("b"))), "covers less");
    assertNotEquals(hash, hash(settings("6", category("a", "js-1"), category("b", "js-2"))), "item moved");
    assertEquals(hash(null),
                 hash(settings("6", category("necessary"), category("audience"), category("videos", "embed-video"))),
                 "the first save of the default categories");
  }

  @Test
  void testTheSettingsAreValidated() {
    Map<String, Object> settings = Map.of("title",
                                          Map.of("en", "We use cookies"),
                                          "policyUrl",
                                          "/cookie-policy",
                                          "position",
                                          "box",
                                          "duration",
                                          "3",
                                          "categories",
                                          List.of(category("audience", "js-1", "embed-video")));
    assertEquals(settings, ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));

    for (Map<String, Object> refused : List.<Map<String, Object>> of(Map.of("position", "top"),
                                                                     Map.of("duration", "24"),
                                                                     Map.of("policyUrl", "javascript:alert(1)"))) {
      assertThrows(IllegalArgumentException.class,
                   () -> ContentBlockSettingsUtils.validate(plugin.getSchema(), refused),
                   refused.toString());
    }
  }

  private JSONObject rules(Map<String, Object> settings) {
    return new JSONObject(plugin.toSiteProperty(block, settings));
  }

  private String hash(Map<String, Object> settings) {
    return rules(settings).getString("hash");
  }

  @SafeVarargs
  private Map<String, Object> settings(String duration, Map<String, Object>... categories) {
    return Map.of("duration", duration, "categories", List.of(categories));
  }

  private Map<String, Object> category(String id, String... items) {
    return Map.of("id", id, "items", List.of(items).stream().map(item -> Map.of("id", item)).toList());
  }

  private JSONObject category(JSONObject rules, int index) {
    return rules.getJSONArray("categories").getJSONObject(index);
  }

  private List<Object> ids(JSONObject rules) {
    JSONArray categories = rules.getJSONArray("categories");
    List<Object> ids = new ArrayList<>();
    categories.forEach(category -> ids.add(((JSONObject) category).get("id")));
    return ids;
  }

  private List<Object> items(JSONObject rules, int index) {
    return category(rules, index).getJSONArray("items").toList();
  }

}
