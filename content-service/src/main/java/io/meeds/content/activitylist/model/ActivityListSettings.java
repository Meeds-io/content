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
package io.meeds.content.activitylist.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;

import io.meeds.content.activitylist.constant.ActivityListPeriod;
import io.meeds.content.activitylist.constant.ActivityListType;

/**
 * The settings of an Activity List window, as its preferences hold them once
 * read through the app's rules
 *
 * @param type               what it lists
 * @param spaceIds           the technical ids of its source spaces
 * @param targetNames        the names of its source news targets, articles
 *                             only
 * @param includeCategoryIds when not empty, only the items in one of them
 * @param excludeCategoryIds the items in none of them
 * @param period             the period covered: by the posted date, by the
 *                             date a news target listed the article for a
 *                             news target source
 * @param periodFrom         the first day of a chosen period
 * @param periodTo           the last day of a chosen period
 * @param selections         the selected items, in their chosen order
 * @param limit              the maximum number of items listed
 * @param title              the header title, none when blank
 * @param showNumbers        whether each item shows its numbers of reactions
 *                             and comments
 * @param seeAllUrl          the address of the "See All" link, none when blank
 */
public record ActivityListSettings(ActivityListType type,
                                   List<Long> spaceIds,
                                   List<String> targetNames,
                                   List<Long> includeCategoryIds,
                                   List<Long> excludeCategoryIds,
                                   ActivityListPeriod period,
                                   LocalDate periodFrom,
                                   LocalDate periodTo,
                                   List<ActivityListSelection> selections,
                                   int limit,
                                   String title,
                                   boolean showNumbers,
                                   String seeAllUrl) implements Serializable {

  /**
   * @return whether it reads news targets: a list of articles that names one
   */
  public boolean hasTargets() {
    return type == ActivityListType.ARTICLES && !targetNames.isEmpty();
  }

  /**
   * @return whether a list of a period names where its items are read: a
   *         space, or a news target for a list of articles. One that names
   *         none lists nothing, whatever is published. A list of selected
   *         items reads none.
   */
  public boolean hasSource() {
    return !spaceIds.isEmpty() || hasTargets();
  }

}
