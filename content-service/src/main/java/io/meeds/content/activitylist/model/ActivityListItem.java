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

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * One item an Activity List lists
 *
 * @param objectType     {@code activity} or {@code news}
 * @param objectId       the activity's id, or the article's
 * @param activityId     the id of the activity that displays it
 * @param title          its title, its address when it has none
 * @param url            the address it leads to
 * @param reactionsCount its reactions of every type, none when the numbers
 *                         are not shown
 * @param commentsCount  its comments, replies included, none when the
 *                         numbers are not shown
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ActivityListItem(String objectType,
                               String objectId,
                               String activityId,
                               String title,
                               String url,
                               Integer reactionsCount,
                               Integer commentsCount) implements Serializable {
}
