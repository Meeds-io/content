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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.meeds.content.activitylist.constant.ActivityListPeriod;
import io.meeds.content.activitylist.model.ActivityListPeriodRange;

class ActivityListPeriodUtilsTest {

  private static final List<ZoneId> ZONES = List.of(ZoneId.of("Europe/Paris"),
                                                    ZoneId.of("America/New_York"),
                                                    ZoneId.of("Australia/Lord_Howe"),
                                                    ZoneId.of("Pacific/Apia"),
                                                    ZoneId.of("UTC"));

  /**
   * Every day from 2010 to 2032, in zones with daylight saving changes (one of
   * them by half an hour, one with a skipped day), against a reference that
   * walks the calendar day by day: the period holds the day, starts at the
   * start of its first day and ends at the start of the day after its last,
   * and its first and last days are the calendar's
   */
  @Test
  void weekMonthAndQuarterHoldTheReferenceDayAndStartAtLocalMidnight() {
    for (ZoneId zone : ZONES) {
      for (LocalDate day = LocalDate.of(2010, 1, 1); day.isBefore(LocalDate.of(2033, 1, 1)); day = day.plusDays(1)) {
        assertPeriod(ActivityListPeriod.WEEK, day, zone, referenceWeekStart(day), 7);
        assertPeriod(ActivityListPeriod.MONTH, day, zone, LocalDate.of(day.getYear(), day.getMonthValue(), 1), -1);
        assertPeriod(ActivityListPeriod.QUARTER, day, zone, referenceQuarterStart(day), -3);
      }
    }
  }

  @Test
  void customPeriodRunsFromItsFirstDayToTheDayAfterItsLast() {
    ZoneId zone = ZoneId.of("Europe/Paris");
    ActivityListPeriodRange range = ActivityListPeriodUtils.bounds(ActivityListPeriod.CUSTOM,
                                                                   LocalDate.of(2026, 3, 28),
                                                                   LocalDate.of(2026, 3, 29),
                                                                   LocalDate.of(2026, 12, 18),
                                                                   zone);
    assertEquals(ZonedDateTime.of(2026, 3, 28, 0, 0, 0, 0, zone).toInstant(), range.start());
    // The day of the summer time change lasts 23 hours
    assertEquals(ZonedDateTime.of(2026, 3, 30, 0, 0, 0, 0, zone).toInstant(), range.end());
    assertEquals(47L * 3600, range.end().getEpochSecond() - range.start().getEpochSecond());

    range = ActivityListPeriodUtils.bounds(ActivityListPeriod.CUSTOM,
                                           LocalDate.of(2000, 1, 1),
                                           LocalDate.of(2100, 12, 31),
                                           LocalDate.of(2026, 12, 18),
                                           zone);
    assertEquals(ZonedDateTime.of(2101, 1, 1, 0, 0, 0, 0, zone).toInstant(), range.end());
  }

  @Test
  void customPeriodWithInvalidDaysListsNothing() {
    LocalDate today = LocalDate.of(2026, 12, 18);
    ZoneId zone = ZoneId.of("UTC");
    assertNull(ActivityListPeriodUtils.bounds(ActivityListPeriod.CUSTOM, null, today, today, zone));
    assertNull(ActivityListPeriodUtils.bounds(ActivityListPeriod.CUSTOM, today, null, today, zone));
    assertNull(ActivityListPeriodUtils.bounds(ActivityListPeriod.CUSTOM, today, today.minusDays(1), today, zone));
    assertNull(ActivityListPeriodUtils.bounds(ActivityListPeriod.CUSTOM, LocalDate.of(1999, 12, 31), today, today, zone));
    assertNull(ActivityListPeriodUtils.bounds(ActivityListPeriod.CUSTOM, today, LocalDate.of(2101, 1, 1), today, zone));
    assertTrue(ActivityListPeriodUtils.isValidPeriod(today, today));
    assertFalse(ActivityListPeriodUtils.isValidPeriod(today.plusDays(1), today));
  }

  @Test
  void unknownOrBlankZoneIsTheServerZone() {
    assertEquals(ZoneId.systemDefault(), ActivityListPeriodUtils.resolveZone(null));
    assertEquals(ZoneId.systemDefault(), ActivityListPeriodUtils.resolveZone(" "));
    assertEquals(ZoneId.systemDefault(), ActivityListPeriodUtils.resolveZone("Mars/Olympus_Mons"));
    assertEquals(ZoneId.of("Asia/Tokyo"), ActivityListPeriodUtils.resolveZone(" Asia/Tokyo "));
  }

  @Test
  void dayIsReadStrictly() {
    assertEquals(LocalDate.of(2026, 2, 28), ActivityListPeriodUtils.parseDay("2026-02-28"));
    assertNull(ActivityListPeriodUtils.parseDay("2026-02-29"));
    assertNull(ActivityListPeriodUtils.parseDay("2026-2-28"));
    assertNull(ActivityListPeriodUtils.parseDay("28/02/2026"));
    assertEquals("2026-02-03", ActivityListPeriodUtils.formatDay(LocalDate.of(2026, 2, 3)));
  }

  private void assertPeriod(ActivityListPeriod period, LocalDate day, ZoneId zone, LocalDate firstDay, int length) {
    ActivityListPeriodRange range = ActivityListPeriodUtils.bounds(period, null, null, day, zone);
    LocalDate afterLastDay = length > 0 ? firstDay.plusDays(length) : firstDay.plusMonths(-length);
    assertEquals(firstDay.atStartOfDay(zone).toInstant(), range.start(), period + " " + day + " " + zone);
    assertEquals(afterLastDay.atStartOfDay(zone).toInstant(), range.end(), period + " " + day + " " + zone);
    Instant dayStart = day.atStartOfDay(zone).toInstant();
    assertTrue(!dayStart.isBefore(range.start()) && dayStart.isBefore(range.end()), period + " " + day + " " + zone);
  }

  private LocalDate referenceWeekStart(LocalDate day) {
    LocalDate start = day;
    while (start.getDayOfWeek() != DayOfWeek.MONDAY) {
      start = start.minusDays(1);
    }
    return start;
  }

  private LocalDate referenceQuarterStart(LocalDate day) {
    LocalDate start = LocalDate.of(day.getYear(), day.getMonthValue(), 1);
    while ((start.getMonthValue() - 1) % 3 != 0) {
      start = start.minusMonths(1);
    }
    return start;
  }

}
