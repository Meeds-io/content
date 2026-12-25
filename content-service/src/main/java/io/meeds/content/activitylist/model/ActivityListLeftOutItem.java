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

import io.meeds.content.activitylist.constant.ActivityListLeftOutReason;

/**
 * An item the settings of a newsletter's Activity List admit and its audience
 * does not. All those the manager who is told can't open make one entry, which
 * says neither how many they are nor whether they are published
 *
 * @param title  its title, its address when it has none; null in the entry of
 *                 those the manager can't open
 * @param reason why it is left out
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ActivityListLeftOutItem(String title, ActivityListLeftOutReason reason) implements Serializable {
}
