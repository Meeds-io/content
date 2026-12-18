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
package io.meeds.content.activitylist.util;

import static io.meeds.content.activitylist.constant.ActivityListConstants.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.meeds.content.activitylist.constant.ActivityListPeriod;
import io.meeds.content.activitylist.constant.ActivityListType;
import io.meeds.content.activitylist.model.ActivityListSelection;
import io.meeds.content.activitylist.model.ActivityListSettings;

class ActivityListPreferenceUtilsTest {

  @Test
  void emptyPreferencesReadAsTheDefaults() {
    ActivityListSettings settings = ActivityListPreferenceUtils.read(Map.of());
    assertEquals(ActivityListType.ANY_ACTIVITY, settings.type());
    assertEquals(ActivityListPeriod.WEEK, settings.period());
    assertEquals(DEFAULT_LIMIT, settings.limit());
    assertTrue(settings.showNumbers());
    assertNull(settings.title());
    assertNull(settings.seeAllUrl());
    assertTrue(settings.spaceIds().isEmpty());
    assertTrue(settings.selections().isEmpty());
  }

  /**
   * A value failing its rule reads as none, or as its default: written by
   * layout's preferences PATCH, which checks nothing of the app's rules
   */
  @Test
  void failingValuesReadAsNone() {
    Map<String, String> preferences = new HashMap<>();
    preferences.put(TYPE_PREFERENCE, "EVERYTHING");
    preferences.put(LIMIT_PREFERENCE, "21");
    preferences.put(PERIOD_PREFERENCE, "YEAR");
    preferences.put(SEE_ALL_URL_PREFERENCE, "javascript:alert(1)");
    preferences.put(TITLE_PREFERENCE, "x".repeat(MAX_TITLE_LENGTH + 1));
    preferences.put(SHOW_NUMBERS_PREFERENCE, "no");
    preferences.put(INCLUDE_CATEGORIES_PREFERENCE, "1,2,3");
    preferences.put(EXCLUDE_CATEGORIES_PREFERENCE, "2");
    preferences.put(SELECTED_ITEMS_PREFERENCE, "activity:12,space:3,news:abc,news:7");
    preferences.put(TARGET_NAMES_PREFERENCE, "snapshot,Company+News,Actualit%C3%A9s%2C+Europe,snapshot,%ZZ");
    preferences.put(PERIOD_FROM_PREFERENCE, "2026-02-30");
    ActivityListSettings settings = ActivityListPreferenceUtils.read(preferences);
    assertEquals(ActivityListType.ANY_ACTIVITY, settings.type());
    assertEquals(DEFAULT_LIMIT, settings.limit());
    assertEquals(ActivityListPeriod.WEEK, settings.period());
    assertNull(settings.seeAllUrl());
    assertNull(settings.title());
    assertTrue(settings.showNumbers());
    assertEquals(List.of(1L, 3L), settings.includeCategoryIds());
    assertEquals(List.of(2L), settings.excludeCategoryIds());
    assertEquals(List.of(new ActivityListSelection(ACTIVITY_OBJECT_TYPE, "12"), new ActivityListSelection(ARTICLE_OBJECT_TYPE, "7")),
                 settings.selections());
    // A target's name is its free label, URL-encoded in the preference: an
    // undecodable one reads as none
    assertEquals(List.of("snapshot", "Company News", "Actualités, Europe"), settings.targetNames());
    assertNull(settings.periodFrom());
  }

  @Test
  void writtenSettingsReadBackTheSame() {
    ActivityListSettings settings = new ActivityListSettings(ActivityListType.ARTICLES,
                                                             List.of(4L, 2L),
                                                             List.of("Company News", "Actualités, Europe"),
                                                             List.of(7L),
                                                             List.of(9L),
                                                             ActivityListPeriod.CUSTOM,
                                                             LocalDate.of(2026, 11, 1),
                                                             LocalDate.of(2026, 11, 30),
                                                             List.of(),
                                                             12,
                                                             "Latest articles",
                                                             false,
                                                             "/portal/dw/news");
    Map<String, String> preferences = ActivityListPreferenceUtils.write(settings);
    assertEquals(PREFERENCE_NAMES, List.copyOf(preferences.keySet()));
    assertEquals(settings, ActivityListPreferenceUtils.read(preferences));
    assertEquals("4,2", preferences.get(SPACE_IDS_PREFERENCE));
    assertEquals("Company+News,Actualit%C3%A9s%2C+Europe", preferences.get(TARGET_NAMES_PREFERENCE));
    assertEquals("2026-11-01", preferences.get(PERIOD_FROM_PREFERENCE));
    assertEquals("false", preferences.get(SHOW_NUMBERS_PREFERENCE));
  }

  @Test
  void submittedValuesAreParsedStrictly() {
    assertThrows(IllegalArgumentException.class, () -> ActivityListPreferenceUtils.parse(Map.of(TYPE_PREFERENCE, "EVERYTHING")));
    assertThrows(IllegalArgumentException.class, () -> ActivityListPreferenceUtils.parse(Map.of(SPACE_IDS_PREFERENCE, "1,x")));
    assertThrows(IllegalArgumentException.class, () -> ActivityListPreferenceUtils.parse(Map.of(SPACE_IDS_PREFERENCE, "1,1")));
    assertThrows(IllegalArgumentException.class, () -> ActivityListPreferenceUtils.parse(Map.of(PERIOD_FROM_PREFERENCE, "2026-13-01")));
    assertThrows(IllegalArgumentException.class, () -> ActivityListPreferenceUtils.parse(Map.of(SHOW_NUMBERS_PREFERENCE, "yes")));
    assertThrows(IllegalArgumentException.class,
                 () -> ActivityListPreferenceUtils.parse(Map.of(SELECTED_ITEMS_PREFERENCE, "activity:1,task:2")));
    assertThrows(IllegalArgumentException.class, () -> ActivityListPreferenceUtils.parse(Map.of(TARGET_NAMES_PREFERENCE, "%ZZ")));
    // Any name its store holds, 255 characters at most
    String longest = "x".repeat(ActivityListPreferenceUtils.MAX_NAME_LENGTH);
    assertEquals(List.of(longest), ActivityListPreferenceUtils.parse(Map.of(TARGET_NAMES_PREFERENCE, longest)).targetNames());
    assertThrows(IllegalArgumentException.class,
                 () -> ActivityListPreferenceUtils.parse(Map.of(TARGET_NAMES_PREFERENCE, longest + "x")));
    // Counted by character: an emoji is one, not two UTF-16 units
    String withEmoji = "x".repeat(ActivityListPreferenceUtils.MAX_NAME_LENGTH - 1) + "\uD83D\uDCF0";
    assertEquals(List.of(withEmoji), ActivityListPreferenceUtils.parse(Map.of(TARGET_NAMES_PREFERENCE, withEmoji)).targetNames());
    assertEquals(List.of("Company News", "Actualités, Europe"),
                 ActivityListPreferenceUtils.parse(Map.of(TARGET_NAMES_PREFERENCE, "Company%20News,Actualit%C3%A9s%2C%20Europe"))
                                            .targetNames());
    ActivityListSettings settings = ActivityListPreferenceUtils.parse(Map.of(TYPE_PREFERENCE,
                                                                             "SELECTED",
                                                                             SELECTED_ITEMS_PREFERENCE,
                                                                             "news:5,activity:3",
                                                                             LIMIT_PREFERENCE,
                                                                             "abc"));
    assertEquals(List.of(new ActivityListSelection(ARTICLE_OBJECT_TYPE, "5"), new ActivityListSelection(ACTIVITY_OBJECT_TYPE, "3")),
                 settings.selections());
    // An unreadable limit is left to the rules, which refuse it
    assertEquals(-1, settings.limit());
    assertFalse(ActivityListPreferenceUtils.parse(Map.of(SHOW_NUMBERS_PREFERENCE, "false")).showNumbers());
  }

}
