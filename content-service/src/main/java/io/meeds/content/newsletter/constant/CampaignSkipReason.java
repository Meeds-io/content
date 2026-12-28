/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2026 Meeds Association contact@meeds.io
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
package io.meeds.content.newsletter.constant;

/**
 * Why a campaign or a test ended unsent
 */
public enum CampaignSkipReason {
  /** It could not be composed or sent */
  FAILED,
  /** A scheduled one: nothing its Activity Lists admit was published in their period */
  NOTHING_PUBLISHED,
  /** A scheduled one: contents were published in the period, and its Activity Lists could show none of them to those it is read for */
  NOTHING_OPEN,
  /** A scheduled one: an Activity List stopped at its bound before finding a content */
  LIST_CUT
}
