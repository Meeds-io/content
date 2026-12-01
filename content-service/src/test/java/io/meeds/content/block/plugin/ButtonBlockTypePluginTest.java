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

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.meeds.content.block.util.ContentBlockSettingsUtils;

class ButtonBlockTypePluginTest {

  private final ButtonBlockTypePlugin plugin = new ButtonBlockTypePlugin();

  @Test
  void testButtonSettingsAreAccepted() {
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("label", Map.of("en", "Contact us", "fr", "Contactez-nous"));
    settings.put("action", "link");
    settings.put("url", "/portal/public/contact");
    settings.put("sameTab", true);
    settings.put("style", "outline");
    settings.put("background", Map.of("type", "angular", "from", "#000000", "to", "#FFFFFF", "startAngle", 45));
    settings.put("textColor", "#FFFFFF");
    settings.put("radius", Map.of("topLeft", 8, "topRight", 8, "bottomRight", 0, "bottomLeft", 0));
    settings.put("icon", Map.of("position", "before", "name", "fa-envelope", "size", 16));
    settings.put("alignment", "center");

    assertEquals("button", plugin.getType());
    assertEquals(settings, ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
  }

  @Test
  void testButtonRefusesWhatItsSettingsDoNotOffer() {
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG, "label", Map.of("en", "a".repeat(101)));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "action", "script");
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, "url", "javascript:alert(1)");
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "style", "danger");
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "background", Map.of("type", "image"));
    assertRefused(ContentBlockSettingsUtils.INVALID_COLOR, "background", Map.of("from", "red"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "radius", Map.of("topLeft", 101));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "icon", Map.of("position", "above"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "alignment", "justify");
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, "html", "<b>x</b>");
  }

  private void assertRefused(String messageCode, String key, Object value) {
    IllegalArgumentException exception =
                                       assertThrows(IllegalArgumentException.class,
                                                    () -> ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of(key, value)));
    assertEquals(messageCode, exception.getMessage());
  }

}
