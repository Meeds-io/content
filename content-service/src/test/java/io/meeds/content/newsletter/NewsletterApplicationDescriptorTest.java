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
package io.meeds.content.newsletter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import io.meeds.social.util.JsonUtils;

/**
 * The App Center application the newsletters ship, read as app-center reads
 * it: a classpath applications.json, its title and description from the
 * locale.addon.appcenter bundle.
 */
class NewsletterApplicationDescriptorTest {

  /** app-center's ApplicationCenterService#ICON_PATTERN. */
  private static final Pattern ICON_PATTERN = Pattern.compile("^[a-z0-9 -]{1,100}$");

  @Test
  @SuppressWarnings("unchecked")
  void testTheNewslettersApplicationOpensItsPageForEveryUserWithItsIcon() throws Exception {
    Map<String, Object> descriptors;
    try (InputStream stream = getClass().getClassLoader().getResourceAsStream("applications.json")) {
      descriptors = JsonUtils.fromJsonString(new String(stream.readAllBytes()), Map.class);
    }
    List<Map<String, Object>> list = (List<Map<String, Object>>) descriptors.get("descriptors");
    assertEquals(1, list.size());
    Map<String, Object> descriptor = list.get(0);
    assertEquals("newsletters", descriptor.get("name"));
    assertEquals(Boolean.TRUE, descriptor.get("enabled"));
    Map<String, Object> application = (Map<String, Object>) descriptor.get("application");
    assertEquals("Newsletters", application.get("title"));
    assertEquals("./newsletters", application.get("url"));
    assertEquals(Boolean.TRUE, application.get("sameTab"));
    assertEquals("fa-newspaper", application.get("icon"));
    assertTrue(ICON_PATTERN.matcher((String) application.get("icon")).matches());
    assertEquals(List.of("*:/platform/users", "*:/platform/externals"), application.get("permissions"));
  }

  @Test
  void testTheApplicationTitleAndDescriptionAreInTheAppCenterBundle() throws Exception {
    Properties bundle = new Properties();
    try (InputStream stream = getClass().getClassLoader().getResourceAsStream("locale/addon/appcenter_en.properties")) {
      bundle.load(stream);
    }
    assertEquals("Newsletters", bundle.getProperty("appCenter.system.application.newsletters"));
    assertEquals("Read the newsletters you received, past campaigns included.",
                 bundle.getProperty("appCenter.system.application.newsletters.description"));
  }

}
