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

import static io.meeds.content.utils.ApplicationSettingsUtils.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import org.exoplatform.commons.exception.ObjectNotFoundException;

import io.meeds.content.activitylist.constant.ActivityListConstants;
import io.meeds.content.activitylist.constant.ActivityListPeriod;
import io.meeds.content.activitylist.constant.ActivityListType;
import io.meeds.content.activitylist.model.ActivityListSelection;
import io.meeds.content.activitylist.model.ActivityListSettings;
import io.meeds.content.activitylist.service.ActivityListSettingsService;
import io.meeds.content.activitylist.util.ActivityListPeriodUtils;
import io.meeds.content.activitylist.util.ActivityListPreferenceUtils;
import io.meeds.layout.model.ApplicationSettingsContext;
import io.meeds.layout.plugin.ApplicationSettingsPlugin;
import io.meeds.layout.service.ApplicationSettingsService;
import io.meeds.layout.service.LayoutAclService;

import jakarta.annotation.PostConstruct;

/**
 * The Activity List's settings for layout's AI tools: the same rules as the
 * settings drawer ({@link ActivityListSettingsService}), a value the request
 * does not give keeping the stored one. The right is layout's edit answer on
 * the page storing the window, never the CMS right.
 */
@Component
@Profile("layout")
public class ActivityListApplicationSettingsPlugin implements ApplicationSettingsPlugin {

  public static final String          TYPE                 = "type";

  public static final String          SPACE_IDS            = "space_ids";

  public static final String          TARGET_NAMES         = "target_names";

  public static final String          INCLUDE_CATEGORY_IDS = "include_category_ids";

  public static final String          EXCLUDE_CATEGORY_IDS = "exclude_category_ids";

  public static final String          PERIOD               = "period";

  public static final String          PERIOD_FROM          = "period_from";

  public static final String          PERIOD_TO            = "period_to";

  public static final String          SELECTED_ITEMS       = "selected_items";

  public static final String          LIMIT                = "limit";

  public static final String          TITLE                = "title";

  public static final String          SHOW_NUMBERS         = "show_numbers";

  public static final String          SEE_ALL_URL          = "see_all_url";

  private static final List<String>   OPTIONS              = List.of(TYPE,
                                                                     SPACE_IDS,
                                                                     TARGET_NAMES,
                                                                     INCLUDE_CATEGORY_IDS,
                                                                     EXCLUDE_CATEGORY_IDS,
                                                                     PERIOD,
                                                                     PERIOD_FROM,
                                                                     PERIOD_TO,
                                                                     SELECTED_ITEMS,
                                                                     LIMIT,
                                                                     TITLE,
                                                                     SHOW_NUMBERS,
                                                                     SEE_ALL_URL);

  @Autowired
  private ActivityListSettingsService activityListSettingsService;

  @Autowired
  private LayoutAclService            layoutAclService;

  @Autowired(required = false)
  private ApplicationSettingsService  applicationSettingsService;

  @PostConstruct
  public void init() {
    if (applicationSettingsService != null) {
      applicationSettingsService.addPlugin(this);
    }
  }

  @Override
  public String getPortletName() {
    return ActivityListConstants.PORTLET_NAME;
  }

  @Override
  public Map<String, Object> getSettingsSchema() {
    Map<String, Object> properties = new LinkedHashMap<>();
    properties.put(TYPE,
                   enumSchema(names(ActivityListType.values()),
                              "What is listed: every activity of the spaces, the posts (every activity but the articles), the articles, or SELECTED items"));
    properties.put(SPACE_IDS, idsSchema("Technical ids of the source spaces; any space for a platform administrator, the spaces the user manages otherwise"));
    properties.put(TARGET_NAMES,
                   arraySchema(stringSchema(null),
                               "Names of the source news targets, for ARTICLES only; any for a platform administrator, those the user may publish to otherwise"));
    properties.put(INCLUDE_CATEGORY_IDS, idsSchema("When not empty, only the items in one of these categories"));
    properties.put(EXCLUDE_CATEGORY_IDS, idsSchema("The items in none of these categories; a category can't be in both lists"));
    properties.put(PERIOD, enumSchema(names(ActivityListPeriod.values()), "Period covered: by the posted date, by the date a news target listed the article for a news target source; CUSTOM needs period_from and period_to"));
    properties.put(PERIOD_FROM, stringSchema("First day of a CUSTOM period, uuuu-MM-dd, from 2000-01-01"));
    properties.put(PERIOD_TO, stringSchema("Last day of a CUSTOM period, uuuu-MM-dd, up to 2100-12-31, not before period_from"));
    properties.put(SELECTED_ITEMS,
                   arraySchema(stringSchema(null),
                               "For SELECTED: the items in order, each 'activity:<activity id>' or 'news:<article id>', at most 20, each one the user may view"));
    properties.put(LIMIT, integerSchema(ActivityListConstants.MIN_LIMIT, ActivityListConstants.MAX_LIMIT, "Maximum number of items"));
    properties.put(TITLE, stringSchema("Header title, at most 100 characters; an empty text removes it"));
    properties.put(SHOW_NUMBERS, booleanSchema("Shows each item's numbers of reactions and comments"));
    properties.put(SEE_ALL_URL, stringSchema("Address of the See All link: an http(s) URL or a path of the platform; an empty text removes it"));
    return objectSchema(properties);
  }

  @Override
  public Map<String, Object> read(ApplicationSettingsContext context) throws IllegalAccessException, ObjectNotFoundException {
    requireEditor(context);
    ActivityListSettings settings = activityListSettingsService.readSettings(context.getPreferences());
    Map<String, Object> values = new LinkedHashMap<>();
    values.put(TYPE, settings.type().name());
    values.put(SPACE_IDS, settings.spaceIds());
    values.put(TARGET_NAMES, settings.targetNames());
    values.put(INCLUDE_CATEGORY_IDS, settings.includeCategoryIds());
    values.put(EXCLUDE_CATEGORY_IDS, settings.excludeCategoryIds());
    values.put(PERIOD, settings.period().name());
    values.put(PERIOD_FROM, StringUtils.defaultString(ActivityListPeriodUtils.formatDay(settings.periodFrom())));
    values.put(PERIOD_TO, StringUtils.defaultString(ActivityListPeriodUtils.formatDay(settings.periodTo())));
    values.put(SELECTED_ITEMS, settings.selections().stream().map(s -> s.objectType() + ":" + s.objectId()).toList());
    values.put(LIMIT, settings.limit());
    values.put(TITLE, StringUtils.defaultString(settings.title()));
    values.put(SHOW_NUMBERS, settings.showNumbers());
    values.put(SEE_ALL_URL, StringUtils.defaultString(settings.seeAllUrl()));
    return values;
  }

  @Override
  public void validate(ApplicationSettingsContext context, Map<String, Object> settings) throws IllegalAccessException,
                                                                                         ObjectNotFoundException {
    toPreferences(context, settings);
  }

  @Override
  public void apply(ApplicationSettingsContext context, Map<String, Object> settings) throws IllegalAccessException,
                                                                                      ObjectNotFoundException {
    applicationSettingsService.updatePreferences(context, toPreferences(context, settings));
  }

  private Map<String, String> toPreferences(ApplicationSettingsContext context,
                                            Map<String, Object> settings) throws IllegalAccessException {
    requireEditor(context);
    requireKnownOptions(settings, OPTIONS);
    ActivityListSettings stored = activityListSettingsService.readSettings(context.getPreferences());
    ActivityListSettings submitted = merge(stored, settings);
    return ActivityListPreferenceUtils.write(activityListSettingsService.validateSettings(stored,
                                                                                         submitted,
                                                                                         context.getUsername()));
  }

  private ActivityListSettings merge(ActivityListSettings stored, Map<String, Object> settings) {
    return new ActivityListSettings(settings.containsKey(TYPE) ? toEnum(settings.get(TYPE), TYPE, ActivityListType.class)
                                                               : stored.type(),
                                    settings.containsKey(SPACE_IDS) ? toIds(settings.get(SPACE_IDS), SPACE_IDS)
                                                                    : stored.spaceIds(),
                                    settings.containsKey(TARGET_NAMES) ? toNames(settings.get(TARGET_NAMES))
                                                                       : stored.targetNames(),
                                    settings.containsKey(INCLUDE_CATEGORY_IDS) ? toIds(settings.get(INCLUDE_CATEGORY_IDS),
                                                                                       INCLUDE_CATEGORY_IDS)
                                                                               : stored.includeCategoryIds(),
                                    settings.containsKey(EXCLUDE_CATEGORY_IDS) ? toIds(settings.get(EXCLUDE_CATEGORY_IDS),
                                                                                       EXCLUDE_CATEGORY_IDS)
                                                                               : stored.excludeCategoryIds(),
                                    settings.containsKey(PERIOD) ? toEnum(settings.get(PERIOD), PERIOD, ActivityListPeriod.class)
                                                                 : stored.period(),
                                    settings.containsKey(PERIOD_FROM) ? toDay(settings.get(PERIOD_FROM), PERIOD_FROM)
                                                                      : stored.periodFrom(),
                                    settings.containsKey(PERIOD_TO) ? toDay(settings.get(PERIOD_TO), PERIOD_TO)
                                                                    : stored.periodTo(),
                                    settings.containsKey(SELECTED_ITEMS) ? toSelections(settings.get(SELECTED_ITEMS))
                                                                         : stored.selections(),
                                    settings.containsKey(LIMIT) ? toInt(settings.get(LIMIT),
                                                                        LIMIT,
                                                                        ActivityListConstants.MIN_LIMIT,
                                                                        ActivityListConstants.MAX_LIMIT)
                                                                : stored.limit(),
                                    settings.containsKey(TITLE) ? StringUtils.trimToNull(toText(settings.get(TITLE),
                                                                                                TITLE,
                                                                                                ActivityListConstants.MAX_TITLE_LENGTH))
                                                                : stored.title(),
                                    settings.containsKey(SHOW_NUMBERS) ? toBoolean(settings.get(SHOW_NUMBERS), SHOW_NUMBERS)
                                                                       : stored.showNumbers(),
                                    settings.containsKey(SEE_ALL_URL) ? StringUtils.trimToNull(toText(settings.get(SEE_ALL_URL),
                                                                                                      SEE_ALL_URL,
                                                                                                      2000))
                                                                      : stored.seeAllUrl());
  }

  private void requireEditor(ApplicationSettingsContext context) throws IllegalAccessException {
    if (context.isSiteContainer()
        || context.getPageKey() == null
        || StringUtils.isBlank(context.getUsername())
        || !layoutAclService.canEditPage(context.getPageKey(), context.getUsername())) {
      throw new IllegalAccessException(ApplicationSettingsService.APPLICATION_NOT_ALLOWED);
    }
  }

  private <E extends Enum<E>> E toEnum(Object value, String option, Class<E> enumClass) {
    String name = toValue(value, option, names(enumClass.getEnumConstants()));
    return Enum.valueOf(enumClass, name);
  }

  private LocalDate toDay(Object value, String option) {
    String text = toText(value, option, 10);
    if (StringUtils.isBlank(text)) {
      return null;
    }
    LocalDate day = ActivityListPeriodUtils.parseDay(text);
    if (day == null) {
      throw notAccepted(option);
    }
    return day;
  }

  private List<String> toNames(Object value) {
    if (!(value instanceof List<?> list)) {
      throw notAccepted(TARGET_NAMES);
    }
    List<String> names = new ArrayList<>();
    for (Object item : list) {
      if (!(item instanceof String name) || !ActivityListPreferenceUtils.isName(name) || names.contains(name)) {
        throw notAccepted(TARGET_NAMES);
      }
      names.add(name);
    }
    return names;
  }

  private List<ActivityListSelection> toSelections(Object value) {
    if (!(value instanceof List<?> list)) {
      throw notAccepted(SELECTED_ITEMS);
    }
    List<String> items = new ArrayList<>();
    for (Object item : list) {
      items.add(toText(item, SELECTED_ITEMS, 100));
    }
    try {
      return ActivityListPreferenceUtils.parse(Map.of(ActivityListConstants.SELECTED_ITEMS_PREFERENCE, String.join(",", items)))
                                        .selections();
    } catch (IllegalArgumentException e) {
      throw notAccepted(SELECTED_ITEMS);
    }
  }

  private <E extends Enum<E>> List<String> names(E[] values) {
    List<String> names = new ArrayList<>();
    for (E value : values) {
      names.add(value.name());
    }
    return names;
  }

}
