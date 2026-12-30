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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;

import io.meeds.content.block.service.ContentBlockCopyService;
import io.meeds.layout.model.PortletInstanceContext;
import io.meeds.layout.model.PortletInstancePreference;
import io.meeds.layout.service.PortletInstanceService;

class ContentBlockPortletInstancePreferencePluginTest {

  private static final String                               NAME    = "Untitled-12-block";

  private static final PortletInstanceContext               COPY    = new PortletInstanceContext(false, null);

  private static final PortletInstanceContext               EXPORT  = new PortletInstanceContext(true, null);

  private static final PortletInstanceContext               DRAFT   =
                                                                  new PortletInstanceContext(false,
                                                                                             Map.of(PortletInstanceContext.DRAFT_PROPERTY,
                                                                                                    "true"));

  private final ContentBlockCopyService                     service = mock(ContentBlockCopyService.class);

  private final ContentBlockPortletInstancePreferencePlugin plugin  = new ContentBlockPortletInstancePreferencePlugin("Video", service);

  @Test
  void testACopyStartsWithTheContentOfTheBlockAndNotItsName() {
    when(service.exportBlock(NAME, false, null)).thenReturn("copied");
    when(service.exportBlock(NAME, true, null)).thenReturn("exported");

    assertEquals("Video", plugin.getPortletName());
    assertEquals(Map.of("data.init", "copied"), generate(window(NAME, null), COPY));
    assertEquals(Map.of("data.init", "copied"), generate(window(NAME, null), null));
    assertEquals(Map.of("data.init", "exported"), generate(window(NAME, null), EXPORT));
    // The contexts of the exports of a site and of an application of the catalogue, and of a copy with other properties
    assertEquals(Map.of("data.init", "exported"), generate(window(NAME, null), new PortletInstanceContext(true, new HashMap<>())));
    assertEquals(Map.of("data.init", "copied"), generate(window(NAME, null), new PortletInstanceContext(false, new HashMap<>())));
    assertEquals(Map.of("data.init", "copied"),
                 generate(window(NAME, null), new PortletInstanceContext(false, Map.of(PortletInstanceContext.DRAFT_PROPERTY, "false"))));
    // The content a window kept from an earlier copy is not the one of its block
    assertEquals(Map.of("data.init", "copied"), generate(window(NAME, "older"), COPY));
  }

  @Test
  void testAWindowOfASiteDraftKeepsTheNameOfItsBlock() {
    assertEquals(Map.of("name", NAME), generate(window(NAME, null), DRAFT));
    verify(service, never()).exportBlock(any(), anyBoolean(), any());

    // An export never keeps a name, whatever its properties say
    when(service.exportBlock(NAME, true, null)).thenReturn("exported");
    PortletInstanceContext exportedDraft = new PortletInstanceContext(true, Map.of(PortletInstanceContext.DRAFT_PROPERTY, "true"));
    assertEquals(Map.of("data.init", "exported"), generate(window(NAME, null), exportedDraft));
  }

  @Test
  void testAWindowNeverRenderedSinceItsCopyKeepsTheContentItWasCopiedWith() {
    when(service.toExported("copied")).thenReturn("exported");

    assertEquals(Map.of("data.init", "copied"), generate(window(null, "copied"), COPY));
    assertEquals(Map.of("data.init", "copied"), generate(window(" ", "copied"), DRAFT));
    assertEquals(Map.of("data.init", "exported"), generate(window(null, "copied"), EXPORT));
    assertEquals(Map.of(), generate(window(null, null), COPY));
    assertEquals(Map.of(), generate(null, COPY));
    verify(service, never()).exportBlock(any(), anyBoolean(), any());
  }

  @Test
  void testTheBlockIsAskedForWhoCopiesTheWindow() {
    Identity identity = new Identity("copier");
    when(service.exportBlock(NAME, false, identity)).thenReturn("readable");
    ConversationState.setCurrent(new ConversationState(identity));
    try {
      assertEquals(Map.of("data.init", "readable"), generate(window(NAME, null), COPY));
    } finally {
      ConversationState.setCurrent(null);
    }
    // And for a visitor who is not signed in otherwise: the mock gives them nothing
    assertEquals(Map.of(), generate(window(NAME, null), COPY));
  }

  @Test
  void testAWindowWhoseBlockIsGoneStartsEmpty() {
    when(service.exportBlock(NAME, false, null)).thenReturn(null);

    assertEquals(Map.of(), generate(window(NAME, null), COPY));
  }

  @Test
  void testEachBlockApplicationHasItsPlugin() {
    PortletInstanceService portletInstanceService = mock(PortletInstanceService.class);
    List<String> registered = new ArrayList<>();
    org.mockito.Mockito.doAnswer(invocation -> registered.add(invocation.<ContentBlockPortletInstancePreferencePlugin> getArgument(0)
                                                                        .getPortletName()))
                       .when(portletInstanceService)
                       .addPortletInstancePreferencePlugin(any());
    ContentBlockPortletInstancePreferencePlugins plugins = new ContentBlockPortletInstancePreferencePlugins();
    org.springframework.test.util.ReflectionTestUtils.setField(plugins, "portletInstanceService", portletInstanceService);
    org.springframework.test.util.ReflectionTestUtils.setField(plugins, "contentBlockCopyService", service);

    plugins.init();

    assertEquals(List.of("Button", "CardsGrid", "Accordion", "Tabs", "Video", "KeyFigures", "FeatureList", "ImageWall", "ComparisonTable", "ResourceList", "LanguageSwitcher", "ImageSlideshow", "AnnouncementBar", "CookieConsent"),
                 registered);
  }

  private Map<String, String> generate(Portlet preferences, PortletInstanceContext context) {
    Map<String, String> result = new java.util.LinkedHashMap<>();
    for (PortletInstancePreference preference : plugin.generatePreferences(null, preferences, context)) {
      result.put(preference.getName(), preference.getValue());
    }
    return result;
  }

  private Portlet window(String name, String data) {
    Portlet preferences = new Portlet();
    if (name != null) {
      preferences.setValue("name", name);
    }
    if (data != null) {
      preferences.setValue("data.init", data);
    }
    return preferences;
  }

}
