/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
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
package io.meeds.content.image.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.portal.pom.spi.portlet.Preference;

import io.meeds.content.image.service.ImageService;
import io.meeds.layout.model.PortletInstanceContext;
import io.meeds.layout.model.PortletInstancePreference;
import io.meeds.layout.service.PortletInstanceService;

@ExtendWith(MockitoExtension.class)
class ImagePortletInstancePreferencePluginTest {

  private static final String            SETTING_NAME = "Untitled-3-source";

  private static final String            EXPORTED     = "{\"image\":\"AQID\",\"format\":\"square\",\"altText\":\"Team\"}";

  @Mock
  private ImageService                   imageService;

  @Mock
  private PortletInstanceService         portletInstanceService;

  @InjectMocks
  private ImagePortletInstancePreferencePlugin plugin;

  @Test
  void testPortletNameIsTheImagePortlets() {
    assertEquals("Image", plugin.getPortletName());
  }

  /**
   * A window keyed on a setting is copied by value, in every context its
   * callers pass, a site draft included: its copy carries the picture with
   * its display properties in data.init, and no setting name
   */
  @Test
  void testWindowKeyedOnASettingIsCopiedWithItsImageAndProperties() throws Exception {
    when(imageService.exportImage(SETTING_NAME)).thenReturn(EXPORTED);

    for (PortletInstanceContext context : contexts()) {
      List<PortletInstancePreference> exported = plugin.generatePreferences(mock(Application.class), namedWindow(), context);

      assertEquals(List.of(new PortletInstancePreference("data.init", EXPORTED)), exported, String.valueOf(context));
    }
  }

  @Test
  void testWindowKeyedOnASettingWithoutImageIsCopiedEmpty() throws Exception {
    when(imageService.exportImage(SETTING_NAME)).thenReturn(null);

    for (PortletInstanceContext context : contexts()) {
      assertTrue(plugin.generatePreferences(mock(Application.class), namedWindow(), context).isEmpty(), String.valueOf(context));
    }
  }

  /**
   * A window not imported yet passes its own data.init on unchanged, whatever
   * its shape: a template stored before the properties were exported keeps
   * the bare picture it holds
   */
  @Test
  void testWindowNotImportedYetPassesItsDataInitOn() throws Exception {
    for (String data : List.of(EXPORTED, "AQID")) {
      Portlet preferences = new Portlet().putPreference(new Preference("data.init", data, false));
      for (PortletInstanceContext context : contexts()) {
        assertEquals(List.of(new PortletInstancePreference("data.init", data)),
                     plugin.generatePreferences(mock(Application.class), preferences, context),
                     String.valueOf(context));
      }
    }
    verify(imageService, never()).exportImage(anyString());
  }

  @Test
  void testWindowWithoutImageIsCopiedEmpty() throws Exception {
    for (PortletInstanceContext context : contexts()) {
      assertTrue(plugin.generatePreferences(mock(Application.class), null, context).isEmpty(), String.valueOf(context));
      assertTrue(plugin.generatePreferences(mock(Application.class), new Portlet(), context).isEmpty(), String.valueOf(context));
    }
    verify(imageService, never()).exportImage(anyString());
  }

  private Portlet namedWindow() {
    return new Portlet().putPreference(new Preference("name", SETTING_NAME, false));
  }

  private List<PortletInstanceContext> contexts() {
    Map<String, String> draft = new HashMap<>();
    draft.put(PortletInstanceContext.DRAFT_PROPERTY, "true");
    return Arrays.asList(null,
                         new PortletInstanceContext(false, null),
                         new PortletInstanceContext(true, null),
                         new PortletInstanceContext(true, Collections.emptyMap()),
                         new PortletInstanceContext(true, draft));
  }

}
