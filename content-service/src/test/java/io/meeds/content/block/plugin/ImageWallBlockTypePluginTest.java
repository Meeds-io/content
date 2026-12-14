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

class ImageWallBlockTypePluginTest {

  // The bounds of the Image Wall, written out: a test reading the plugin's constants would move with them
  private static final int MAX_IMAGES = 48;

  private static final int MAX_TITLE_LENGTH = 100;

  private final ImageWallBlockTypePlugin plugin = new ImageWallBlockTypePlugin();

  @Test
  void testImageWallSettingsAreAccepted() {
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("display", "band");
    settings.put("imagesPerRow", 6);
    settings.put("boxSize", "m");
    settings.put("imageFit", "contain");
    settings.put("greyscale", true);
    settings.put("images", new ArrayList<>(List.of(image("image-1"), image("image-2"))));

    assertEquals("image-wall", plugin.getType());
    assertEquals(settings, ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
  }

  @Test
  void testImageWallRefusesWhatItsSettingsDoNotOffer() {
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("display", "carousel"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("imagesPerRow", 2));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("imagesPerRow", 9));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("imagesPerRow", "6"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("boxSize", "xl"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("imageFit", "fill"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("greyscale", "true"));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, Map.of("radius", 8));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, imageWith("titleVertical", "center"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, imageWith("titleHorizontal", "middle"));
    assertRefused(ContentBlockSettingsUtils.INVALID_COLOR, imageWith("titleColor", "black"));
    assertRefused(ContentBlockSettingsUtils.INVALID_COLOR, imageWith("titleBackground", "transparent"));
    assertRefused(ContentBlockSettingsUtils.INVALID_IMAGE, imageWith("image", "logo.png"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, imageWith("sameTab", "true"));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, imageWith("icon", "fas fa-image"));
    assertRefused(ContentBlockSettingsUtils.TOO_MANY_ITEMS,
                  Map.of("images", new ArrayList<>(Collections.nCopies(MAX_IMAGES + 1, Map.of()))));
  }

  @Test
  void testALinkOpensAnAllowedAddressOnly() {
    assertEquals("https://meeds.io", validated("url", "https://meeds.io"));
    assertEquals("#partners", validated("url", "#partners"));
    assertEquals("/portal/public/partners", validated("url", "/portal/public/partners"));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, imageWith("url", "javascript:alert(1)"));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, imageWith("url", "//meeds.io"));
  }

  @Test
  void testATitleBackgroundAcceptsTransparency() {
    assertEquals("#FFFFFF00", validated("titleBackground", "#FFFFFF00"));
    assertEquals("#000000FF", validated("titleColor", "#000000FF"));
  }

  @Test
  void testATitleIsBoundedToItsLength() {
    Map<String, Object> title = Map.of("en", "a".repeat(MAX_TITLE_LENGTH));
    assertEquals(title, validated("title", title));
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG,
                  imageWith("title", Map.of("en", "a".repeat(MAX_TITLE_LENGTH + 1))));
  }

  @Test
  void testFortyEightImagesAreAccepted() {
    List<Map<String, Object>> images = new ArrayList<>();
    for (int i = 0; i < MAX_IMAGES; i++) {
      images.add(image("image-" + i));
    }
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of("images", images));
    assertEquals(MAX_IMAGES, ((List<?>) settings.get("images")).size());
  }

  private Map<String, Object> image(String id) {
    Map<String, Object> image = new LinkedHashMap<>();
    image.put(ITEM_ID, id);
    image.put("title", Map.of("en", "Partner", "fr", "Partenaire"));
    image.put("titleVertical", "bottom");
    image.put("titleHorizontal", "center");
    image.put("titleColor", "#000000FF");
    image.put("titleBackground", "#FFFFFFFF");
    image.put("url", "https://meeds.io");
    image.put("sameTab", false);
    return image;
  }

  private Map<String, Object> imageWith(String key, Object value) {
    return Map.of("images", List.of(Map.of(key, value)));
  }

  private Object validated(String key, Object value) {
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(), imageWith(key, value));
    return ((Map<?, ?>) ((List<?>) settings.get("images")).get(0)).get(key);
  }

  private void assertRefused(String messageCode, Map<String, Object> settings) {
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
    assertEquals(messageCode, exception.getMessage());
  }

}
