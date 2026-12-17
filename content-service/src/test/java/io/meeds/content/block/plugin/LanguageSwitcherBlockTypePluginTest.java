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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.meeds.content.block.util.ContentBlockSettingsUtils;

class LanguageSwitcherBlockTypePluginTest {

  private final LanguageSwitcherBlockTypePlugin plugin = new LanguageSwitcherBlockTypePlugin();

  @Test
  void testLanguageSwitcherSettingsAreAccepted() {
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("languages", List.of("fr", "en", "pt-BR"));
    settings.put("display", "inline");
    settings.put("label", "code");
    settings.put("shape", "circle");
    settings.put("backgroundColor", "#F0F0F0");
    settings.put("selectedColor", "#476A9C");

    assertEquals("language-switcher", plugin.getType());
    assertEquals(settings, ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
  }

  @Test
  void testLanguagesKeepTheirOrderInTheHyphenatedFormOnce() {
    Map<String, Object> validated = ContentBlockSettingsUtils.validate(plugin.getSchema(),
                                                                       Map.of("languages", List.of("pt_BR", "fr", "pt-BR", "en", "fr")));
    assertEquals(List.of("pt-BR", "fr", "en"), validated.get("languages"));
    assertNull(ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of("languages", List.of())).get("languages"));
  }

  @Test
  void testLanguageSwitcherRefusesWhatItsSettingsDoNotOffer() {
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "languages", "fr");
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "languages", List.of("fr", 1));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "languages", List.of("<b>fr</b>"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "languages", List.of("fr;en"));
    assertRefused(ContentBlockSettingsUtils.TOO_MANY_ITEMS,
                  "languages",
                  Collections.nCopies(LanguageSwitcherBlockTypePlugin.MAX_LANGUAGES + 1, "fr"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "display", "list");
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "label", "flag");
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "shape", "square");
    assertRefused(ContentBlockSettingsUtils.INVALID_COLOR, "backgroundColor", "red");
    assertRefused(ContentBlockSettingsUtils.INVALID_COLOR, "selectedColor", "url(x)");
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, "flags", true);
  }

  private void assertRefused(String messageCode, String key, Object value) {
    IllegalArgumentException exception =
                                       assertThrows(IllegalArgumentException.class,
                                                    () -> ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of(key, value)));
    assertEquals(messageCode, exception.getMessage());
  }

}
