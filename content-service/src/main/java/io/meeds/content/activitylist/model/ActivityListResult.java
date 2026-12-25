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
import java.util.List;

/**
 * What an Activity List lists for an audience
 *
 * @param items   the items, the limit at most
 * @param hasMore whether one more item than the limit passes, which shows the
 *                  "See All" link
 * @param cut     whether the candidates read stopped at their bound before
 *                  their end: the list keeps what it found
 * @param leftOut the items the audience alone keeps from being listed, empty
 *                  unless the audience names a manager to tell
 */
public record ActivityListResult(List<ActivityListItem> items,
                                 boolean hasMore,
                                 boolean cut,
                                 List<ActivityListLeftOutItem> leftOut) implements Serializable {

  public ActivityListResult(List<ActivityListItem> items, boolean hasMore, boolean cut) {
    this(items, hasMore, cut, List.of());
  }

  public static ActivityListResult empty() {
    return new ActivityListResult(List.of(), false, false);
  }

}
