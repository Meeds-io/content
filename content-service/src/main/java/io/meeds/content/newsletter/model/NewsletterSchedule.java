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
package io.meeds.content.newsletter.model;

import java.io.Serializable;
import java.time.LocalTime;

import io.meeds.content.newsletter.constant.NewsletterFrequency;
import io.meeds.content.newsletter.constant.NewsletterSendingMode;

/**
 * A newsletter's recurring sending
 *
 * @param frequency every week, or every month
 * @param day       when weekly, the day of the week, 1 for Monday to 7 for
 *                    Sunday; when monthly, the day of the month, 1 to 31: a
 *                    month that is shorter runs on its last day
 * @param time      the time of the day, to the minute, read in the module's
 *                    time zone
 * @param mode      whether a campaign leaves once prepared or waits for an
 *                    approval
 */
public record NewsletterSchedule(NewsletterFrequency frequency, int day, LocalTime time, NewsletterSendingMode mode) implements Serializable {

  /** The last day a week names */
  public static final int LAST_WEEK_DAY  = 7;

  /** The last day a month names */
  public static final int LAST_MONTH_DAY = 31;

  /**
   * @return whether it names a frequency, a day that frequency has, a time
   *         and a mode
   */
  public boolean isComplete() {
    return frequency != null && time != null && mode != null && day >= 1
        && day <= (frequency == NewsletterFrequency.WEEKLY ? LAST_WEEK_DAY : LAST_MONTH_DAY);
  }

}
