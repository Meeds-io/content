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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.meeds.content.block.util.ContentBlockSettingsUtils;

class FeatureListBlockTypePluginTest {

  // The bounds of the Feature List, written out: a test reading the plugin's constants would move with them
  private static final int MAX_ITEMS = 20;

  private static final int MAX_CHIPS = 6;

  private static final int MAX_TITLE_LENGTH = 100;

  private static final int MAX_DESCRIPTION_LENGTH = 300;

  private static final int MAX_LINK_LABEL_LENGTH = 50;

  private static final int MAX_CHIP_LENGTH = 40;

  private final FeatureListBlockTypePlugin plugin = new FeatureListBlockTypePlugin();

  @Test
  void testFeatureListSettingsAreAccepted() {
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("display", "stack");
    settings.put("dividers", true);
    settings.put("iconBackground", "#476A9C1A");
    settings.put("hoverColor", "#F5F5F5");
    settings.put("items", new ArrayList<>(List.of(item("item-1", "#controlled-ai"), item("item-2", "https://meeds.io"))));

    assertEquals("feature-list", plugin.getType());
    assertEquals(settings, ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
  }

  @Test
  void testAnItemNeedsNoLinkNorIcon() {
    Map<String, Object> item = new LinkedHashMap<>();
    item.put(ITEM_ID, "item-1");
    item.put("icon", "none");
    item.put("title", Map.of("en", "Open source"));
    Map<String, Object> settings = Map.of("display", "list", "items", List.of(item));
    assertEquals(settings, ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
  }

  @Test
  void testAnUploadedIconIsAccepted() {
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(),
                                                                      itemWith("iconImage", Map.of("uploadId", "1234")));
    assertEquals(1, ContentBlockSettingsUtils.getImages(plugin.getSchema(), settings).size());
  }

  @Test
  void testEachChipGetsAnId() {
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(),
                                                                      itemWith("chips", List.of(Map.of("label", Map.of("en", "GDPR")))));
    Map<?, ?> chip = (Map<?, ?>) ((List<?>) ((Map<?, ?>) ((List<?>) settings.get("items")).get(0)).get("chips")).get(0);
    assertNotNull(chip.get(ITEM_ID));
    assertEquals(Map.of("en", "GDPR"), chip.get("label"));
  }

  @Test
  void testFeatureListRefusesWhatItsSettingsDoNotOffer() {
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("display", "grid"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("dividers", "true"));
    assertRefused(ContentBlockSettingsUtils.INVALID_COLOR, Map.of("iconBackground", "blue"));
    assertRefused(ContentBlockSettingsUtils.INVALID_COLOR, Map.of("hoverColor", "#12"));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, Map.of("accentColor", "#476A9C"));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, itemWith("url", "javascript:alert(1)"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, itemWith("icon", "image"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, itemWith("iconName", "users\" onload"));
    assertRefused(ContentBlockSettingsUtils.INVALID_IMAGE, itemWith("iconImage", "icon.png"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, itemWith("background", Map.of("type", "image")));
    assertRefused(ContentBlockSettingsUtils.INVALID_COLOR, itemWith("background", Map.of("color", "red")));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, itemWith("chips", List.of(Map.of("color", "#FFFFFF"))));
    assertRefused(ContentBlockSettingsUtils.TOO_MANY_ITEMS,
                  Map.of("items", new ArrayList<>(Collections.nCopies(MAX_ITEMS + 1, Map.of()))));
    assertRefused(ContentBlockSettingsUtils.TOO_MANY_ITEMS,
                  itemWith("chips", new ArrayList<>(Collections.nCopies(MAX_CHIPS + 1, Map.of()))));
  }

  @Test
  void testTextsAreBoundedToTheirLength() {
    assertBounded("title", MAX_TITLE_LENGTH);
    assertBounded("description", MAX_DESCRIPTION_LENGTH);
    assertBounded("linkLabel", MAX_LINK_LABEL_LENGTH);
    ContentBlockSettingsUtils.validate(plugin.getSchema(),
                                       itemWith("chips", List.of(Map.of("label", Map.of("en", "a".repeat(MAX_CHIP_LENGTH))))));
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG,
                  itemWith("chips", List.of(Map.of("label", Map.of("en", "a".repeat(MAX_CHIP_LENGTH + 1))))));
  }

  @Test
  void testTextsAreReadInTheVisitorLanguage() {
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(),
                                                                      Map.of("items", List.of(item("item-1", "#controlled-ai"))));
    Map<String, Object> resolved = ContentBlockSettingsUtils.resolve(plugin.getSchema(), settings, List.of("fr"));
    Map<?, ?> item = (Map<?, ?>) ((List<?>) resolved.get("items")).get(0);
    assertEquals("IA maîtrisée", item.get("title"));
    assertEquals("RGPD", ((Map<?, ?>) ((List<?>) item.get("chips")).get(0)).get("label"));
  }

  private Map<String, Object> item(String id, String url) {
    Map<String, Object> item = new LinkedHashMap<>();
    item.put(ITEM_ID, id);
    item.put("icon", "icon");
    item.put("iconName", "fas fa-shield-alt");
    item.put("title", Map.of("en", "Controlled AI", "fr", "IA maîtrisée"));
    item.put("description", Map.of("en", "Your data stays yours."));
    item.put("linkLabel", Map.of("en", "Learn more"));
    item.put("url", url);
    item.put("sameTab", true);
    Map<String, Object> chip = new LinkedHashMap<>();
    chip.put(ITEM_ID, "chip-1");
    chip.put("label", Map.of("en", "GDPR", "fr", "RGPD"));
    item.put("chips", new ArrayList<>(List.of(chip)));
    Map<String, Object> background = new LinkedHashMap<>();
    background.put("type", "linear");
    background.put("from", "#476A9C");
    background.put("to", "#FFFFFF");
    background.put("angle", 90);
    item.put("background", background);
    return item;
  }

  private Map<String, Object> itemWith(String key, Object value) {
    return Map.of("items", List.of(Map.of(key, value)));
  }

  private void assertBounded(String key, int length) {
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(),
                                                                      itemWith(key, Map.of("en", "a".repeat(length))));
    assertEquals("a".repeat(length),
                 ((Map<?, ?>) ((Map<?, ?>) ((List<?>) settings.get("items")).get(0)).get(key)).get("en"));
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG, itemWith(key, Map.of("en", "a".repeat(length + 1))));
  }

  private void assertRefused(String messageCode, Map<String, Object> settings) {
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
    assertEquals(messageCode, exception.getMessage());
  }

}
