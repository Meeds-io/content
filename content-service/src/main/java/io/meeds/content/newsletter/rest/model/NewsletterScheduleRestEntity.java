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
package io.meeds.content.newsletter.rest.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A newsletter's recurring sending, as the stepper's Sending step reads and
 * saves it
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NewsletterScheduleRestEntity {

  /** WEEKLY or MONTHLY */
  private String  frequency;

  /** When weekly, the day of the week, 1 for Monday to 7 for Sunday; when monthly, the day of the month, 1 to 31 */
  private Integer day;

  /** The time of the day, HH:mm, read in the platform's time zone for newsletters */
  private String  time;

  /** AUTOMATIC, or VALIDATION: a prepared campaign waits for an approval */
  private String  mode;

}
