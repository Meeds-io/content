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

class KeyFiguresBlockTypePluginTest {

  // The bounds of the Key Figures, written out: a test reading the plugin's constants would move with them
  private static final int MAX_FIGURES = 12;

  private static final int MAX_NUMBER = 999999999;

  private static final int MAX_UNIT_LENGTH = 20;

  private static final int MAX_LABEL_LENGTH = 100;

  private final KeyFiguresBlockTypePlugin plugin = new KeyFiguresBlockTypePlugin();

  @Test
  void testKeyFiguresSettingsAreAccepted() {
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("figuresPerRow", 4);
    settings.put("numberColor", "#476A9CFF");
    settings.put("countUp", true);
    settings.put("figures", new ArrayList<>(List.of(figure("figure-1", 500), figure("figure-2", 0))));

    assertEquals("key-figures", plugin.getType());
    assertEquals(settings, ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
  }

  @Test
  void testKeyFiguresRefuseWhatTheirSettingsDoNotOffer() {
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("figuresPerRow", 1));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("figuresPerRow", 5));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("figuresPerRow", "4"));
    assertRefused(ContentBlockSettingsUtils.INVALID_COLOR, Map.of("numberColor", "blue"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("countUp", "true"));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, Map.of("labelColor", "#476A9C"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("figures", List.of(Map.of("icon", "image"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("figures", List.of(Map.of("iconName", "users\" onload"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_IMAGE, Map.of("figures", List.of(Map.of("iconImage", "icon.png"))));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, Map.of("figures", List.of(Map.of("link", "https://meeds.io"))));
    assertRefused(ContentBlockSettingsUtils.TOO_MANY_ITEMS,
                  Map.of("figures", new ArrayList<>(Collections.nCopies(MAX_FIGURES + 1, Map.of()))));
  }

  @Test
  void testNumberHoldsDigitsOnly() {
    assertEquals(0, validatedNumber(0));
    assertEquals(MAX_NUMBER, validatedNumber(MAX_NUMBER));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, figureWith("number", -1));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, figureWith("number", MAX_NUMBER + 1));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, figureWith("number", 12.5));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, figureWith("number", "500"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, figureWith("number", "1 000"));
  }

  @Test
  void testTextsAreBoundedToTheirLength() {
    assertAccepted("unit", MAX_UNIT_LENGTH);
    assertAccepted("label", MAX_LABEL_LENGTH);
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG, figureWith("unit", Map.of("en", "a".repeat(MAX_UNIT_LENGTH + 1))));
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG,
                  figureWith("label", Map.of("en", "a".repeat(MAX_LABEL_LENGTH + 1))));
  }

  @Test
  void testTwelveFiguresAreAccepted() {
    List<Map<String, Object>> figures = new ArrayList<>();
    for (int i = 0; i < MAX_FIGURES; i++) {
      figures.add(figure("figure-" + i, i));
    }
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of("figures", figures));
    assertEquals(MAX_FIGURES, ((List<?>) settings.get("figures")).size());
  }

  private Map<String, Object> figure(String id, int number) {
    Map<String, Object> figure = new LinkedHashMap<>();
    figure.put(ITEM_ID, id);
    figure.put("number", number);
    figure.put("unit", Map.of("en", "+"));
    figure.put("label", Map.of("en", "customers", "fr", "clients"));
    figure.put("icon", "icon");
    figure.put("iconName", "fas fa-users");
    return figure;
  }

  private Map<String, Object> figureWith(String key, Object value) {
    return Map.of("figures", List.of(Map.of(key, value)));
  }

  private Object validatedNumber(int number) {
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(), figureWith("number", number));
    return ((Map<?, ?>) ((List<?>) settings.get("figures")).get(0)).get("number");
  }

  private void assertAccepted(String key, int length) {
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(),
                                                                      figureWith(key, Map.of("en", "a".repeat(length))));
    assertEquals("a".repeat(length),
                 ((Map<?, ?>) ((Map<?, ?>) ((List<?>) settings.get("figures")).get(0)).get(key)).get("en"));
  }

  private void assertRefused(String messageCode, Map<String, Object> settings) {
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
    assertEquals(messageCode, exception.getMessage());
  }

}
