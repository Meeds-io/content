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
package io.meeds.content.activitylist.plugin;

import static io.meeds.content.activitylist.plugin.ActivityListApplicationSettingsPlugin.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.portal.mop.page.PageKey;

import io.meeds.content.activitylist.constant.ActivityListPeriod;
import io.meeds.content.activitylist.constant.ActivityListType;
import io.meeds.content.activitylist.model.ActivityListSettings;
import io.meeds.content.activitylist.service.ActivityListSettingsService;
import io.meeds.content.activitylist.util.ActivityListPreferenceUtils;
import io.meeds.layout.model.ApplicationSettingsContext;
import io.meeds.layout.service.ApplicationSettingsService;
import io.meeds.layout.service.LayoutAclService;

import jakarta.annotation.PostConstruct;

@ExtendWith(MockitoExtension.class)
class ActivityListApplicationSettingsPluginTest {

  private static final PageKey                PAGE_KEY = PageKey.parse("portal::dw::highlights");

  @Mock
  private ActivityListSettingsService         activityListSettingsService;

  @Mock
  private LayoutAclService                    layoutAclService;

  @Mock
  private ApplicationSettingsService          applicationSettingsService;

  @InjectMocks
  private ActivityListApplicationSettingsPlugin plugin;

  private ApplicationSettingsContext          context;

  @BeforeEach
  void setUp() {
    context = mock(ApplicationSettingsContext.class);
    lenient().when(context.getPageKey()).thenReturn(PAGE_KEY);
    lenient().when(context.getUsername()).thenReturn("mary");
    lenient().when(context.getPreferences()).thenReturn(Map.of("limit", "4", "headerTitle", "Latest articles"));
    lenient().when(activityListSettingsService.readSettings(any())).thenAnswer(i -> ActivityListPreferenceUtils.read(i.getArgument(0)));
  }

  /**
   * The right is layout's edit answer on the page storing the window, never
   * the CMS right, and a site container is refused
   */
  @Test
  void onlyAnEditorOfThePageReadsOrWrites() throws Exception {
    when(layoutAclService.canEditPage(PAGE_KEY, "mary")).thenReturn(false);
    assertThrows(IllegalAccessException.class, () -> plugin.read(context));
    assertThrows(IllegalAccessException.class, () -> plugin.apply(context, Map.of(LIMIT, 5)));
    verify(applicationSettingsService, never()).updatePreferences(any(), any());

    lenient().when(layoutAclService.canEditPage(PAGE_KEY, "mary")).thenReturn(true);
    when(context.isSiteContainer()).thenReturn(true);
    assertThrows(IllegalAccessException.class, () -> plugin.validate(context, Map.of(LIMIT, 5)));
    verify(activityListSettingsService, never()).validateSettings(any(), any(), anyString());
  }

  @Test
  void aValueTheRequestDoesNotGiveKeepsTheStoredOne() throws Exception {
    when(layoutAclService.canEditPage(PAGE_KEY, "mary")).thenReturn(true);
    when(activityListSettingsService.validateSettings(any(), any(), eq("mary"))).thenAnswer(i -> i.getArgument(1));
    plugin.apply(context, Map.of(TYPE, "POSTS", SPACE_IDS, List.of(5), PERIOD, "MONTH"));
    ArgumentCaptor<ActivityListSettings> submitted = ArgumentCaptor.forClass(ActivityListSettings.class);
    verify(activityListSettingsService).validateSettings(any(), submitted.capture(), eq("mary"));
    assertEquals(ActivityListType.POSTS, submitted.getValue().type());
    assertEquals(List.of(5L), submitted.getValue().spaceIds());
    assertEquals(ActivityListPeriod.MONTH, submitted.getValue().period());
    assertEquals(4, submitted.getValue().limit());
    assertEquals("Latest articles", submitted.getValue().title());
    ArgumentCaptor<Map<String, String>> preferences = ArgumentCaptor.forClass(Map.class);
    verify(applicationSettingsService).updatePreferences(eq(context), preferences.capture());
    assertEquals("POSTS", preferences.getValue().get("type"));
    assertEquals("5", preferences.getValue().get("spaceIds"));
  }

  /**
   * A news target's name is its free label: the AI tools store and read back
   * one with a space, an accented letter and a comma
   */
  @Test
  void aTargetNameIsAnyLabel() throws Exception {
    when(layoutAclService.canEditPage(PAGE_KEY, "mary")).thenReturn(true);
    when(activityListSettingsService.validateSettings(any(), any(), eq("mary"))).thenAnswer(i -> i.getArgument(1));
    String longest = "x".repeat(254) + "\uD83D\uDCF0";
    plugin.apply(context, Map.of(TYPE, "ARTICLES", TARGET_NAMES, List.of("Actualités, Europe", "Company News", longest)));
    ArgumentCaptor<Map<String, String>> preferences = ArgumentCaptor.forClass(Map.class);
    verify(applicationSettingsService).updatePreferences(eq(context), preferences.capture());
    when(context.getPreferences()).thenReturn(preferences.getValue());
    assertEquals(List.of("Actualités, Europe", "Company News", longest), plugin.read(context).get(TARGET_NAMES));
  }

  @Test
  void anUnknownOptionOrAnUnreadableValueIsRefused() {
    when(layoutAclService.canEditPage(PAGE_KEY, "mary")).thenReturn(true);
    assertThrows(IllegalArgumentException.class, () -> plugin.validate(context, Map.of("view_template", "slider")));
    assertThrows(IllegalArgumentException.class, () -> plugin.validate(context, Map.of(TYPE, "EVERYTHING")));
    assertThrows(IllegalArgumentException.class, () -> plugin.validate(context, Map.of(PERIOD_FROM, "2026-02-30")));
    assertThrows(IllegalArgumentException.class, () -> plugin.validate(context, Map.of(SELECTED_ITEMS, List.of("task:3"))));
    assertThrows(IllegalArgumentException.class, () -> plugin.validate(context, Map.of(LIMIT, 21)));
    String longest = "x".repeat(255);
    assertThrows(IllegalArgumentException.class, () -> plugin.validate(context, Map.of(TYPE, "ARTICLES", TARGET_NAMES, List.of(longest + "x"))));
  }

  /**
   * The plugin registers itself with layout's settings service at startup:
   * the annotation-removed mutant is killed by the reflective assertion
   */
  @Test
  void thePluginRegistersAtStartup() throws Exception {
    plugin.init();
    verify(applicationSettingsService).addPlugin(plugin);
    assertTrue(ActivityListApplicationSettingsPlugin.class.getMethod("init").isAnnotationPresent(PostConstruct.class));
  }

  @Test
  void theStoredSettingsAreRead() throws Exception {
    when(layoutAclService.canEditPage(PAGE_KEY, "mary")).thenReturn(true);
    Map<String, Object> values = plugin.read(context);
    assertEquals(4, values.get(LIMIT));
    assertEquals("Latest articles", values.get(TITLE));
    assertEquals("ANY_ACTIVITY", values.get(TYPE));
  }

}
