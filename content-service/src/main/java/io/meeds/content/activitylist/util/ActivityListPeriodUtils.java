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
package io.meeds.content.activitylist.util;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.TemporalAdjusters;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import io.meeds.content.activitylist.constant.ActivityListConstants;
import io.meeds.content.activitylist.constant.ActivityListPeriod;
import io.meeds.content.activitylist.model.ActivityListPeriodRange;

/**
 * The bounds of the periods an Activity List covers, computed in the time
 * zone {@code meeds.newsletter.timezone} names, with java.time only
 */
public class ActivityListPeriodUtils {

  private static final Log               LOG = ExoLogger.getLogger(ActivityListPeriodUtils.class);

  private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("uuuu-MM-dd")
                                                                .withResolverStyle(ResolverStyle.STRICT);

  private ActivityListPeriodUtils() {
    // Utility class
  }

  /**
   * @param  value the configured time zone, blank for the server's
   * @return       the zone it names, the server's when it names none
   */
  public static ZoneId resolveZone(String value) {
    if (StringUtils.isBlank(value)) {
      return ZoneId.systemDefault();
    }
    try {
      return ZoneId.of(value.trim());
    } catch (DateTimeException e) {
      LOG.error("The time zone '{}' of meeds.newsletter.timezone is unknown: the server's, {}, is used",
                value,
                ZoneId.systemDefault());
      return ZoneId.systemDefault();
    }
  }

  /**
   * @param  period        the period kind
   * @param  periodFrom    the first day of a chosen period
   * @param  periodTo      the last day of a chosen period
   * @param  referenceDate the day the week, month or quarter holds
   * @param  zone          the time zone of the days
   * @return               the half-open period, from the start of its first
   *                       day to the start of the day after its last; null for
   *                       a chosen period whose days are not valid, which
   *                       lists nothing
   */
  public static ActivityListPeriodRange bounds(ActivityListPeriod period,
                                               LocalDate periodFrom,
                                               LocalDate periodTo,
                                               LocalDate referenceDate,
                                               ZoneId zone) {
    LocalDate start;
    LocalDate end;
    switch (period == null ? ActivityListPeriod.WEEK : period) {
    case CUSTOM -> {
      if (!isValidPeriod(periodFrom, periodTo)) {
        return null;
      }
      start = periodFrom;
      end = periodTo.plusDays(1);
    }
    case MONTH -> {
      start = referenceDate.withDayOfMonth(1);
      end = start.plusMonths(1);
    }
    case QUARTER -> {
      start = LocalDate.of(referenceDate.getYear(), ((referenceDate.getMonthValue() - 1) / 3) * 3 + 1, 1);
      end = start.plusMonths(3);
    }
    default -> {
      start = referenceDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
      end = start.plusWeeks(1);
    }
    }
    return new ActivityListPeriodRange(start.atStartOfDay(zone).toInstant(), end.atStartOfDay(zone).toInstant());
  }

  /**
   * @return true when both days are given, within the accepted years, the
   *         first not after the last
   */
  public static boolean isValidPeriod(LocalDate periodFrom, LocalDate periodTo) {
    return periodFrom != null
           && periodTo != null
           && !periodFrom.isBefore(ActivityListConstants.MIN_PERIOD_DAY)
           && !periodTo.isAfter(ActivityListConstants.MAX_PERIOD_DAY)
           && !periodFrom.isAfter(periodTo);
  }

  /**
   * @return the day a strict {@code uuuu-MM-dd} text names, null otherwise
   */
  public static LocalDate parseDay(String value) {
    if (StringUtils.isBlank(value)) {
      return null;
    }
    try {
      return LocalDate.parse(value.trim(), DAY);
    } catch (DateTimeParseException e) {
      return null;
    }
  }

  public static String formatDay(LocalDate day) {
    return day == null ? null : DAY.format(day);
  }

}
