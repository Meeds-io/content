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
package io.meeds.content.activitylist.constant;

import java.time.LocalDate;
import java.util.List;

/**
 * The Activity List's window preferences, their bounds and their defaults
 */
public class ActivityListConstants {

  public static final String          PORTLET_NAME                  = "ActivityList";

  public static final String          CONTENT_ID                    = "content/" + PORTLET_NAME;

  public static final String          TYPE_PREFERENCE               = "type";

  public static final String          SPACE_IDS_PREFERENCE          = "spaceIds";

  public static final String          TARGET_NAMES_PREFERENCE       = "targetNames";

  public static final String          INCLUDE_CATEGORIES_PREFERENCE = "includeCategoryIds";

  public static final String          EXCLUDE_CATEGORIES_PREFERENCE = "excludeCategoryIds";

  public static final String          PERIOD_PREFERENCE             = "period";

  public static final String          PERIOD_FROM_PREFERENCE        = "periodFrom";

  public static final String          PERIOD_TO_PREFERENCE          = "periodTo";

  public static final String          SELECTED_ITEMS_PREFERENCE     = "selectedItems";

  public static final String          LIMIT_PREFERENCE              = "limit";

  public static final String          TITLE_PREFERENCE              = "headerTitle";

  public static final String          SHOW_NUMBERS_PREFERENCE       = "showNumbers";

  public static final String          SEE_ALL_URL_PREFERENCE        = "seeAllUrl";

  /** Every preference the app stores: nothing else is written */
  public static final List<String>    PREFERENCE_NAMES              = List.of(TYPE_PREFERENCE,
                                                                              SPACE_IDS_PREFERENCE,
                                                                              TARGET_NAMES_PREFERENCE,
                                                                              INCLUDE_CATEGORIES_PREFERENCE,
                                                                              EXCLUDE_CATEGORIES_PREFERENCE,
                                                                              PERIOD_PREFERENCE,
                                                                              PERIOD_FROM_PREFERENCE,
                                                                              PERIOD_TO_PREFERENCE,
                                                                              SELECTED_ITEMS_PREFERENCE,
                                                                              LIMIT_PREFERENCE,
                                                                              TITLE_PREFERENCE,
                                                                              SHOW_NUMBERS_PREFERENCE,
                                                                              SEE_ALL_URL_PREFERENCE);

  public static final String          ACTIVITY_OBJECT_TYPE          = "activity";

  public static final String          ARTICLE_OBJECT_TYPE           = "news";

  public static final String          ARTICLE_ACTIVITY_TYPE         = "news";

  public static final int             MIN_LIMIT                     = 1;

  public static final int             MAX_LIMIT                     = 20;

  public static final int             DEFAULT_LIMIT                 = 3;

  /**
   * A list examines at most this many pages of candidates, a page holding
   * the limit (200 candidates for a limit of 20); each source reads its first
   * page, then the sources share this many further pages
   */
  public static final int             MAX_PAGES                     = 10;

  public static final int             MAX_TITLE_LENGTH              = 100;

  /** An activity's title is its text, cut at the content links' length */
  public static final int             MAX_ITEM_TITLE_LENGTH         = 50;

  public static final int             MAX_SOURCES                   = 50;

  public static final int             MAX_CATEGORIES                = 50;

  public static final LocalDate       MIN_PERIOD_DAY                = LocalDate.of(2000, 1, 1);

  public static final LocalDate       MAX_PERIOD_DAY                = LocalDate.of(2100, 12, 31);

  public static final String          CATEGORY_IN_BOTH_LISTS        = "activityList.categoryInBothLists";

  private ActivityListConstants() {
    // Constants class
  }

}
