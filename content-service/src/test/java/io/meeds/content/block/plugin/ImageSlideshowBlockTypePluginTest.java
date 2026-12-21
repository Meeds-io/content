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

class ImageSlideshowBlockTypePluginTest {

  // The bound of the Image Slideshow, written out: a test reading the plugin's constant would move with it
  private static final int MAX_IMAGES = 20;

  private final ImageSlideshowBlockTypePlugin plugin = new ImageSlideshowBlockTypePlugin();

  @Test
  void testImageSlideshowSettingsAreAccepted() {
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("frameColor", "dark");
    settings.put("autoplay", true);
    settings.put("interval", "8");
    settings.put("pauseOnHover", false);
    settings.put("transition", "slide");
    settings.put("showDots", true);
    Map<String, Object> phone = image("image-3", "phone");
    phone.put("orientation", "vertical");
    settings.put("images", new ArrayList<>(List.of(image("image-1", "landscape"), image("image-2", "portrait"), phone)));

    assertEquals("image-slideshow", plugin.getType());
    assertEquals(settings, ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
  }

  @Test
  void testEachChoiceOfTheSettingsIsAccepted() {
    for (String frameColor : List.of("light", "dark")) {
      assertEquals(frameColor, validatedSetting("frameColor", frameColor));
    }
    for (String interval : List.of("3", "5", "8")) {
      assertEquals(interval, validatedSetting("interval", interval));
    }
    for (String transition : List.of("fade", "slide")) {
      assertEquals(transition, validatedSetting("transition", transition));
    }
    for (String format : List.of("custom", "landscape", "portrait", "square", "phone", "tablet", "laptop", "browser")) {
      assertEquals(format, validated("format", format));
    }
    for (String orientation : List.of("horizontal", "vertical")) {
      assertEquals(orientation, validated("orientation", orientation));
    }
  }

  @Test
  void testImageSlideshowRefusesWhatItsSettingsDoNotOffer() {
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("frameColor", "grey"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("autoplay", "true"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("interval", "4"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("interval", 5));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("pauseOnHover", "true"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("transition", "zoom"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("showDots", 1));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, Map.of("display", "grid"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, imageWith("format", "watch"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, imageWith("orientation", "diagonal"));
    assertRefused(ContentBlockSettingsUtils.INVALID_IMAGE, imageWith("image", "slide.png"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, imageWith("sameTab", "true"));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, imageWith("title", Map.of("en", "Slide")));
  }

  @Test
  void testALinkOpensAnAllowedAddressOnly() {
    assertEquals("https://meeds.io", validated("url", "https://meeds.io"));
    assertEquals("#contact", validated("url", "#contact"));
    assertEquals("/portal/public/contact", validated("url", "/portal/public/contact"));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, imageWith("url", "javascript:alert(1)"));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, imageWith("url", "//meeds.io"));
    assertRefused(ContentBlockSettingsUtils.INVALID_URL, imageWith("url", "meeds.io"));
  }

  @Test
  void testTwentyImagesAreAcceptedAndNoMore() {
    List<Map<String, Object>> images = new ArrayList<>();
    for (int i = 0; i < MAX_IMAGES; i++) {
      images.add(image("image-" + i, "custom"));
    }
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of("images", images));
    assertEquals(MAX_IMAGES, ((List<?>) settings.get("images")).size());

    assertRefused(ContentBlockSettingsUtils.TOO_MANY_ITEMS,
                  Map.of("images", new ArrayList<>(Collections.nCopies(MAX_IMAGES + 1, Map.of()))));
  }

  private Map<String, Object> image(String id, String format) {
    Map<String, Object> image = new LinkedHashMap<>();
    image.put(ITEM_ID, id);
    image.put("format", format);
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

  private Object validatedSetting(String key, Object value) {
    return ContentBlockSettingsUtils.validate(plugin.getSchema(), Map.of(key, value)).get(key);
  }

  private void assertRefused(String messageCode, Map<String, Object> settings) {
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
    assertEquals(messageCode, exception.getMessage());
  }

}
