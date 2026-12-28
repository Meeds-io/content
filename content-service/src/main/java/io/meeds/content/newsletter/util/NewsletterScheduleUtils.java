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
package io.meeds.content.newsletter.util;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;

import io.meeds.content.newsletter.constant.NewsletterFrequency;
import io.meeds.content.newsletter.model.NewsletterSchedule;

/**
 * The occurrences of a newsletter's schedule. Each one is a date the rule
 * names (a day of the week, or a day of the month, the last one of a shorter
 * month), at the schedule's time in the module's time zone: a time a clock
 * change skips moves later by what the clock skips (02:30 becomes 03:30), a
 * time a clock change repeats is its first passing, and a date a zone skips
 * altogether runs once, on the day after. An occurrence is never computed from
 * the current time, nor by adding a period to another one.
 */
public final class NewsletterScheduleUtils {

  private NewsletterScheduleUtils() {
    // Utility class
  }

  /**
   * @param  schedule the schedule as saved
   * @param  savedAt  when it was saved
   * @param  zone     the module's time zone
   * @return          its first occurrence: on the first date its rule names
   *                  from the day of the save on, the first that follows the
   *                  save
   */
  public static Instant getFirstRun(NewsletterSchedule schedule, Instant savedAt, ZoneId zone) {
    LocalDate date = getRuleDate(schedule, savedAt.atZone(zone).toLocalDate(), true);
    Instant run = toInstant(schedule, date, zone);
    while (!run.isAfter(savedAt)) {
      date = getRuleDate(schedule, date, false);
      run = toInstant(schedule, date, zone);
    }
    return run;
  }

  /**
   * @param  schedule the schedule
   * @param  run      one of its occurrences
   * @param  zone     the module's time zone
   * @return          the occurrence that follows it: on the next date the rule
   *                  names after the local date of that occurrence
   */
  public static Instant getNextRun(NewsletterSchedule schedule, Instant run, ZoneId zone) {
    LocalDate date = run.atZone(zone).toLocalDate();
    Instant next;
    do {
      date = getRuleDate(schedule, date, false);
      next = toInstant(schedule, date, zone);
    } while (!next.isAfter(run));
    return next;
  }

  /**
   * @param  schedule the schedule
   * @param  dueRun   an occurrence that is due
   * @param  now      the current time
   * @param  zone     the module's time zone
   * @return          the latest occurrence that is due: the given one, unless
   *                  occurrences that follow it are due too, as after a stop
   *                  of the platform; only the latest one makes a campaign
   */
  public static Instant getLatestDueRun(NewsletterSchedule schedule, Instant dueRun, Instant now, ZoneId zone) {
    Instant run = dueRun;
    Instant next = getNextRun(schedule, run, zone);
    while (!next.isAfter(now)) {
      run = next;
      next = getNextRun(schedule, run, zone);
    }
    return run;
  }

  /**
   * @return the first date the rule names after the given one, or from it on
   */
  private static LocalDate getRuleDate(NewsletterSchedule schedule, LocalDate from, boolean orSame) {
    if (schedule.frequency() == NewsletterFrequency.WEEKLY) {
      DayOfWeek day = DayOfWeek.of(schedule.day());
      return from.with(orSame ? TemporalAdjusters.nextOrSame(day) : TemporalAdjusters.next(day));
    }
    LocalDate ofTheMonth = atDay(from, schedule.day());
    boolean passed = orSame ? ofTheMonth.isBefore(from) : !ofTheMonth.isAfter(from);
    return passed ? atDay(from.with(TemporalAdjusters.firstDayOfNextMonth()), schedule.day()) : ofTheMonth;
  }

  /** The day of that month a monthly rule names: its last day when the month is shorter */
  private static LocalDate atDay(LocalDate month, int day) {
    return month.withDayOfMonth(Math.min(day, month.lengthOfMonth()));
  }

  private static Instant toInstant(NewsletterSchedule schedule, LocalDate date, ZoneId zone) {
    return ZonedDateTime.of(date, schedule.time(), zone).toInstant();
  }

}
