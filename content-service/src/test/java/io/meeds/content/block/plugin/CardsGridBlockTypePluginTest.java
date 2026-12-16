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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.meeds.content.block.util.ContentBlockSettingsUtils;

class CardsGridBlockTypePluginTest {

  private final CardsGridBlockTypePlugin plugin = new CardsGridBlockTypePlugin();

  @Test
  void testCardsGridSettingsAreAccepted() {
    Map<String, Object> card = new LinkedHashMap<>();
    card.put("id", "card-1");
    card.put("imageIcon", "fas fa-leaf");
    card.put("badgeIcon", "fas fa-star");
    card.put("badgeImage", Map.of("fileId", "12"));
    card.put("accentColor", "#476A9C");
    card.put("topic", Map.of("en", "Topic"));
    card.put("name", Map.of("en", "Name"));
    card.put("subtitle", Map.of("en", "Subtitle"));
    card.put("url", "/portal/public/page");
    card.put("sameTab", true);
    card.put("buttonLabel", Map.of("en", "Read"));
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("display", "carousel");
    settings.put("cardsPerRow", 4);
    settings.put("imageFit", "contain");
    settings.put("labelColor", "#20282C");
    settings.put("clickable", "button");
    settings.put("shadow", false);
    settings.put("radius", Map.of("topLeft", 8, "topRight", 8, "bottomRight", 0, "bottomLeft", 0));
    settings.put("cards", new ArrayList<>(List.of(card)));

    assertEquals(CardsGridBlockTypePlugin.TYPE, plugin.getType());
    assertEquals(settings, ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
  }

  @Test
  void testCardsGridRefusesWhatItsSettingsDoNotOffer() {
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "display", "masonry");
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "cardsPerRow", 5);
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "cards", List.of(Map.of("imageIcon", "<svg onload=x>")));
    assertRefused(ContentBlockSettingsUtils.INVALID_IMAGE, "cards", List.of(Map.of("badgeImage", "fas fa-star")));
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG, "cards", List.of(Map.of("name", Map.of("en", "a".repeat(151)))));
    assertRefused(ContentBlockSettingsUtils.TOO_MANY_ITEMS,
                  "cards",
                  new ArrayList<>(Collections.nCopies(CardsGridBlockTypePlugin.MAX_CARDS + 1, Map.of())));
  }

  private void assertRefused(String messageCode, String key, Object value) {
    IllegalArgumentException exception =
                                       assertThrows(IllegalArgumentException.class,
                                                    () -> ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of(key, value)));
    assertEquals(messageCode, exception.getMessage());
  }

}
