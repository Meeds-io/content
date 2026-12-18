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

/**
 * An item an Activity List may list, before its access is checked: an
 * activity of a space stream or an article of a news target, with the date it
 * is ordered by
 *
 * @param date       its posted date, or the date its target listed it, in
 *                     milliseconds since the epoch
 * @param activityId the activity's id, for an activity of a space stream
 * @param newsId     the article's id, for an article of a news target
 */
public record ActivityListCandidate(long date, String activityId, String newsId) {
}
