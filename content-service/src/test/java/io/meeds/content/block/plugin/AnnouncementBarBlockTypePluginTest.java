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

class AnnouncementBarBlockTypePluginTest {

  private final AnnouncementBarBlockTypePlugin plugin = new AnnouncementBarBlockTypePlugin();

  @Test
  void testAnnouncementBarSettingsAreAccepted() {
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("badge", Map.of("en", "NEW", "fr", "NOUVEAU"));
    settings.put("badgeColor", "#FDCA10FF");
    settings.put("message", Map.of("en", "a".repeat(200)));
    settings.put("linkLabel", Map.of("en", "See what's new"));
    settings.put("url", "https://www.exoplatform.com/8-0");
    settings.put("sameTab", true);
    settings.put("backgroundColor", "#0A2354FF");
    settings.put("textColor", "#FFFFFFFF");
    settings.put("closable", true);

    assertEquals("announcement-bar", plugin.getType());
    assertEquals(settings, ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
  }

  @Test
  void testAnnouncementBarRefusesWhatItsSettingsDoNotOffer() {
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG, "badge", Map.of("en", "a".repeat(31)));
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG, "message", Map.of("en", "a".repeat(201)));
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG, "linkLabel", Map.of("en", "a".repeat(101)));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, "url", "javascript:alert(1)");
    assertRefused(ContentBlockSettingsUtils.INVALID_COLOR, "badgeColor", "yellow");
    assertRefused(ContentBlockSettingsUtils.INVALID_COLOR, "backgroundColor", "url(/x)");
    assertRefused(ContentBlockSettingsUtils.INVALID_COLOR, "textColor", "white");
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, "closable", "yes");
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, "html", "<b>x</b>");
  }

  private void assertRefused(String messageCode, String key, Object value) {
    IllegalArgumentException exception =
                                       assertThrows(IllegalArgumentException.class,
                                                    () -> ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of(key, value)));
    assertEquals(messageCode, exception.getMessage());
  }

}
