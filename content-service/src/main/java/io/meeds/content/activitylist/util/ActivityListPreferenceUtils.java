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

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.apache.commons.lang3.EnumUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import io.meeds.content.activitylist.constant.ActivityListPeriod;
import io.meeds.content.activitylist.constant.ActivityListType;
import io.meeds.content.activitylist.model.ActivityListSelection;
import io.meeds.content.activitylist.model.ActivityListSettings;
import io.meeds.content.utils.ApplicationSettingsUtils;

/**
 * How an Activity List's settings are held in its window preferences: read
 * leniently (a value failing its rule reads as none), parsed strictly from a
 * submitted form, and written back
 */
public class ActivityListPreferenceUtils {

  /**
   * A news target's name is its metadata name, 255 characters at most: one
   * created from the targets drawer is its label cleaned, with a time suffix,
   * while an older one or a renamed one may hold spaces, accented letters or
   * commas. Any name its store holds is read, its target's existence and the
   * writer's right being the settings' rule
   */
  public static final int     MAX_NAME_LENGTH = 255;

  private ActivityListPreferenceUtils() {
    // Utility class
  }

  /**
   * @return the settings a window's preferences hold, each value failing its
   *         rule read as none, or as its default
   */
  public static ActivityListSettings read(Map<String, String> preferences) {
    Map<String, String> values = preferences == null ? Collections.emptyMap() : preferences;
    ActivityListType type = EnumUtils.getEnum(ActivityListType.class, values.get(TYPE_PREFERENCE), ActivityListType.ANY_ACTIVITY);
    ActivityListPeriod period = EnumUtils.getEnum(ActivityListPeriod.class,
                                                  values.get(PERIOD_PREFERENCE),
                                                  ActivityListPeriod.WEEK);
    int limit = ApplicationSettingsUtils.parseInt(values.get(LIMIT_PREFERENCE), DEFAULT_LIMIT);
    if (limit < MIN_LIMIT || limit > MAX_LIMIT) {
      limit = DEFAULT_LIMIT;
    }
    List<Long> excludeCategoryIds = limit(ApplicationSettingsUtils.parseIds(values.get(EXCLUDE_CATEGORIES_PREFERENCE)),
                                          MAX_CATEGORIES);
    // A category in both lists is a value no rule admits: it is read as an
    // excluded one only
    List<Long> includeCategoryIds = limit(ApplicationSettingsUtils.parseIds(values.get(INCLUDE_CATEGORIES_PREFERENCE)),
                                          MAX_CATEGORIES).stream()
                                                         .filter(id -> !excludeCategoryIds.contains(id))
                                                         .toList();
    String title = StringUtils.trimToNull(values.get(TITLE_PREFERENCE));
    if (title != null && title.length() > MAX_TITLE_LENGTH) {
      title = null;
    }
    String seeAllUrl = StringUtils.trimToNull(values.get(SEE_ALL_URL_PREFERENCE));
    if (seeAllUrl != null && !isUrl(seeAllUrl)) {
      seeAllUrl = null;
    }
    return new ActivityListSettings(type,
                                    limit(ApplicationSettingsUtils.parseIds(values.get(SPACE_IDS_PREFERENCE)), MAX_SOURCES),
                                    limit(parseNames(values.get(TARGET_NAMES_PREFERENCE), false), MAX_SOURCES),
                                    includeCategoryIds,
                                    excludeCategoryIds,
                                    period,
                                    ActivityListPeriodUtils.parseDay(values.get(PERIOD_FROM_PREFERENCE)),
                                    ActivityListPeriodUtils.parseDay(values.get(PERIOD_TO_PREFERENCE)),
                                    limit(parseSelections(values.get(SELECTED_ITEMS_PREFERENCE), false), MAX_LIMIT),
                                    limit,
                                    title,
                                    !StringUtils.equalsIgnoreCase(values.get(SHOW_NUMBERS_PREFERENCE), "false"),
                                    seeAllUrl);
  }

  /**
   * @param  submitted the values a settings form posted, by preference name
   * @return           the settings they state, an absent value taking the
   *                   default
   * @throws IllegalArgumentException when a value is not readable
   */
  public static ActivityListSettings parse(Map<String, String> submitted) {
    String typeValue = submitted.get(TYPE_PREFERENCE);
    ActivityListType type = parseEnum(ActivityListType.class, typeValue, ActivityListType.ANY_ACTIVITY, TYPE_PREFERENCE);
    ActivityListPeriod period = parseEnum(ActivityListPeriod.class,
                                          submitted.get(PERIOD_PREFERENCE),
                                          ActivityListPeriod.WEEK,
                                          PERIOD_PREFERENCE);
    String limitValue = StringUtils.trimToNull(submitted.get(LIMIT_PREFERENCE));
    int limit = limitValue == null ? DEFAULT_LIMIT : NumberUtils.toInt(limitValue, -1);
    return new ActivityListSettings(type,
                                    parseIds(submitted.get(SPACE_IDS_PREFERENCE), SPACE_IDS_PREFERENCE),
                                    parseNames(submitted.get(TARGET_NAMES_PREFERENCE), true),
                                    parseIds(submitted.get(INCLUDE_CATEGORIES_PREFERENCE), INCLUDE_CATEGORIES_PREFERENCE),
                                    parseIds(submitted.get(EXCLUDE_CATEGORIES_PREFERENCE), EXCLUDE_CATEGORIES_PREFERENCE),
                                    period,
                                    parseDay(submitted.get(PERIOD_FROM_PREFERENCE), PERIOD_FROM_PREFERENCE),
                                    parseDay(submitted.get(PERIOD_TO_PREFERENCE), PERIOD_TO_PREFERENCE),
                                    parseSelections(submitted.get(SELECTED_ITEMS_PREFERENCE), true),
                                    limit,
                                    StringUtils.trimToNull(submitted.get(TITLE_PREFERENCE)),
                                    parseBoolean(submitted.get(SHOW_NUMBERS_PREFERENCE), SHOW_NUMBERS_PREFERENCE),
                                    StringUtils.trimToNull(submitted.get(SEE_ALL_URL_PREFERENCE)));
  }

  /**
   * @return the preferences holding the settings, one per name of
   *         {@link io.meeds.content.activitylist.constant.ActivityListConstants#PREFERENCE_NAMES},
   *         an unset value empty
   */
  public static Map<String, String> write(ActivityListSettings settings) {
    Map<String, String> preferences = new LinkedHashMap<>();
    preferences.put(TYPE_PREFERENCE, settings.type().name());
    preferences.put(SPACE_IDS_PREFERENCE, join(settings.spaceIds(), String::valueOf));
    // A target's name is any label: each one is URL-encoded before the join
    preferences.put(TARGET_NAMES_PREFERENCE, join(settings.targetNames(), name -> URLEncoder.encode(name, StandardCharsets.UTF_8)));
    preferences.put(INCLUDE_CATEGORIES_PREFERENCE, join(settings.includeCategoryIds(), String::valueOf));
    preferences.put(EXCLUDE_CATEGORIES_PREFERENCE, join(settings.excludeCategoryIds(), String::valueOf));
    preferences.put(PERIOD_PREFERENCE, settings.period().name());
    preferences.put(PERIOD_FROM_PREFERENCE, StringUtils.defaultString(ActivityListPeriodUtils.formatDay(settings.periodFrom())));
    preferences.put(PERIOD_TO_PREFERENCE, StringUtils.defaultString(ActivityListPeriodUtils.formatDay(settings.periodTo())));
    preferences.put(SELECTED_ITEMS_PREFERENCE,
                    join(settings.selections(), selection -> selection.objectType() + ":" + selection.objectId()));
    preferences.put(LIMIT_PREFERENCE, String.valueOf(settings.limit()));
    preferences.put(TITLE_PREFERENCE, StringUtils.defaultString(settings.title()));
    preferences.put(SHOW_NUMBERS_PREFERENCE, String.valueOf(settings.showNumbers()));
    preferences.put(SEE_ALL_URL_PREFERENCE, StringUtils.defaultString(settings.seeAllUrl()));
    return preferences;
  }

  public static boolean isUrl(String url) {
    try {
      ApplicationSettingsUtils.toUrl(url, SEE_ALL_URL_PREFERENCE);
      return true;
    } catch (IllegalArgumentException e) {
      return false;
    }
  }

  private static <T> List<T> limit(List<T> values, int max) {
    return values.size() > max ? values.subList(0, max) : values;
  }

  private static <T> String join(List<T> values, Function<T, String> mapper) {
    return values == null ? "" : StringUtils.join(values.stream().map(mapper).toList(), ',');
  }

  private static <E extends Enum<E>> E parseEnum(Class<E> enumClass, String value, E defaultValue, String option) {
    if (StringUtils.isBlank(value)) {
      return defaultValue;
    }
    E parsed = EnumUtils.getEnum(enumClass, value.trim());
    if (parsed == null) {
      throw ApplicationSettingsUtils.notAccepted(option);
    }
    return parsed;
  }

  private static boolean parseBoolean(String value, String option) {
    if (StringUtils.isBlank(value) || "true".equals(value.trim())) {
      return true;
    } else if ("false".equals(value.trim())) {
      return false;
    }
    throw ApplicationSettingsUtils.notAccepted(option);
  }

  private static LocalDate parseDay(String value, String option) {
    if (StringUtils.isBlank(value)) {
      return null;
    }
    LocalDate day = ActivityListPeriodUtils.parseDay(value);
    if (day == null) {
      throw ApplicationSettingsUtils.notAccepted(option);
    }
    return day;
  }

  private static List<Long> parseIds(String value, String option) {
    List<Long> ids = new ArrayList<>();
    for (String item : StringUtils.split(StringUtils.defaultString(value), ',')) {
      long id = NumberUtils.toLong(item.trim(), -1);
      if (id <= 0 || ids.contains(id)) {
        throw ApplicationSettingsUtils.notAccepted(option);
      }
      ids.add(id);
    }
    return ids;
  }

  /**
   * @return the names a comma separated list of URL-encoded names holds; the
   *         rule on a name is that its target exists and the writer may use
   *         it, checked by the settings' rules
   */
  private static List<String> parseNames(String value, boolean strict) {
    List<String> names = new ArrayList<>();
    for (String item : StringUtils.split(StringUtils.defaultString(value), ',')) {
      String name = decode(item.trim());
      if (isName(name) && !names.contains(name)) {
        names.add(name);
      } else if (strict) {
        throw ApplicationSettingsUtils.notAccepted(TARGET_NAMES_PREFERENCE);
      }
    }
    return names;
  }

  /**
   * A bound no stored target name exceeds, never a check that a name can be
   * stored: not blank, and 255 code points at most, which no name its
   * 255-long column holds exceeds, whatever unit the database counts. A name
   * its store can't hold is refused by the settings' rule that its target
   * exists.
   *
   * @return true for a name a target may have
   */
  public static boolean isName(String name) {
    return StringUtils.isNotBlank(name) && name.codePointCount(0, name.length()) <= MAX_NAME_LENGTH;
  }

  private static String decode(String value) {
    try {
      return URLDecoder.decode(value, StandardCharsets.UTF_8);
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  private static List<ActivityListSelection> parseSelections(String value, boolean strict) {
    List<ActivityListSelection> selections = new ArrayList<>();
    for (String item : StringUtils.split(StringUtils.defaultString(value), ',')) {
      String objectType = StringUtils.substringBefore(item.trim(), ":");
      String objectId = StringUtils.substringAfter(item.trim(), ":");
      ActivityListSelection selection = new ActivityListSelection(objectType, objectId);
      if ((ACTIVITY_OBJECT_TYPE.equals(objectType) || ARTICLE_OBJECT_TYPE.equals(objectType))
          && NumberUtils.toLong(objectId, -1) > 0
          && !selections.contains(selection)) {
        selections.add(selection);
      } else if (strict) {
        throw ApplicationSettingsUtils.notAccepted(SELECTED_ITEMS_PREFERENCE);
      }
    }
    return selections;
  }

}
