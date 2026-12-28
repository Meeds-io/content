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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.zone.ZoneOffsetTransition;
import java.time.zone.ZoneRules;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.meeds.content.newsletter.constant.NewsletterFrequency;
import io.meeds.content.newsletter.constant.NewsletterSendingMode;
import io.meeds.content.newsletter.model.NewsletterSchedule;

/**
 * The occurrences of a schedule against a reference that walks the calendar a
 * day at a time and resolves each local time against the zone's rules by
 * hand: across clock changes of an hour and of half an hour, a date a zone
 * skipped, zones with no clock change, and seventeen years of occurrences.
 */
class NewsletterScheduleUtilsTest {

  private static final ZoneId          PARIS = ZoneId.of("Europe/Paris");

  /** Skipped the whole of 2011-12-30, a Friday */
  private static final ZoneId          APIA  = ZoneId.of("Pacific/Apia");

  private static final List<ZoneId>    ZONES = List.of(PARIS,
                                                       APIA,
                                                       ZoneId.of("America/New_York"),
                                                       ZoneId.of("Australia/Lord_Howe"),
                                                       ZoneId.of("Asia/Kolkata"),
                                                       ZoneId.of("America/Sao_Paulo"),
                                                       ZoneOffset.UTC);

  private static final List<LocalTime> TIMES = List.of(LocalTime.MIDNIGHT,
                                                       LocalTime.of(1, 30),
                                                       LocalTime.of(2, 30),
                                                       LocalTime.of(18, 0),
                                                       LocalTime.of(23, 59));

  private static final Instant         START = Instant.parse("2010-12-28T10:15:00Z");

  private static final Instant         END   = Instant.parse("2028-01-01T00:00:00Z");

  @Test
  void everyOccurrenceIsTheOneTheReferenceFinds() {
    int checked = 0;
    for (ZoneId zone : ZONES) {
      for (NewsletterFrequency frequency : NewsletterFrequency.values()) {
        // Every day of the week; of the month, the days every month has and those a shorter one lacks
        for (int day : frequency == NewsletterFrequency.WEEKLY ? new int[] { 1, 2, 3, 4, 5, 6, 7 } : new int[] { 1, 15, 28, 29, 30, 31 }) {
          for (LocalTime time : TIMES) {
            NewsletterSchedule schedule = new NewsletterSchedule(frequency, day, time, NewsletterSendingMode.AUTOMATIC);
            Instant run = NewsletterScheduleUtils.getFirstRun(schedule, START, zone);
            assertEquals(referenceFirst(schedule, START, zone), run, () -> "first run of " + schedule + " in " + zone);
            while (run.isBefore(END)) {
              Instant next = NewsletterScheduleUtils.getNextRun(schedule, run, zone);
              Instant claimed = run;
              assertEquals(referenceNext(schedule, claimed, zone), next, () -> "run after " + claimed + " of " + schedule + " in " + zone);
              assertTrue(next.isAfter(run));
              run = next;
              checked++;
            }
          }
        }
      }
    }
    // Seven zones, five times, seven days of the week and six of the month: seventeen years of occurrences
    assertTrue(checked > 250000, "occurrences checked: " + checked);
  }

  @Test
  void aTimeTheClockSkipsMovesLaterByWhatTheClockSkips() {
    // 2026-03-29, a Sunday: 02:00 becomes 03:00 in Paris
    NewsletterSchedule schedule = schedule(NewsletterFrequency.WEEKLY, DayOfWeek.SUNDAY, LocalTime.of(2, 30));
    Instant before = ZonedDateTime.of(2026, 3, 22, 2, 30, 0, 0, PARIS).toInstant();

    Instant skipped = NewsletterScheduleUtils.getNextRun(schedule, before, PARIS);

    assertEquals(Instant.parse("2026-03-29T01:30:00Z"), skipped);
    assertEquals(LocalTime.of(3, 30), skipped.atZone(PARIS).toLocalTime());
    assertEquals(ZonedDateTime.of(2026, 4, 5, 2, 30, 0, 0, PARIS).toInstant(), NewsletterScheduleUtils.getNextRun(schedule, skipped, PARIS));
  }

  @Test
  void aTimeTheClockRepeatsRunsAtItsFirstPassingAndOnce() {
    // 2026-10-25, a Sunday: 03:00 becomes 02:00 in Paris, 02:30 passes twice
    NewsletterSchedule schedule = schedule(NewsletterFrequency.WEEKLY, DayOfWeek.SUNDAY, LocalTime.of(2, 30));
    Instant before = ZonedDateTime.of(2026, 10, 18, 2, 30, 0, 0, PARIS).toInstant();

    Instant repeated = NewsletterScheduleUtils.getNextRun(schedule, before, PARIS);

    assertEquals(Instant.parse("2026-10-25T00:30:00Z"), repeated);
    // The second passing, an hour later, is not an occurrence: the next one is a week away
    assertEquals(Instant.parse("2026-11-01T01:30:00Z"), NewsletterScheduleUtils.getNextRun(schedule, repeated, PARIS));
  }

  @Test
  void aDateAZoneSkipsRunsOnceOnTheDayAfter() {
    NewsletterSchedule schedule = schedule(NewsletterFrequency.WEEKLY, DayOfWeek.FRIDAY, LocalTime.of(18, 0));
    Instant before = ZonedDateTime.of(2011, 12, 23, 18, 0, 0, 0, APIA).toInstant();

    Instant skipped = NewsletterScheduleUtils.getNextRun(schedule, before, APIA);

    assertEquals(LocalDateTime.of(2011, 12, 31, 18, 0), skipped.atZone(APIA).toLocalDateTime());
    assertEquals(LocalDateTime.of(2012, 1, 6, 18, 0), NewsletterScheduleUtils.getNextRun(schedule, skipped, APIA).atZone(APIA).toLocalDateTime());
  }

  /** The 31st of a month that has none is its last day: the 28th of February, the 29th in a leap year, the 30th of April */
  @Test
  void aMonthlyScheduleRunsOnItsDayOfEachMonthOrOnTheLastDayOfAShorterOne() {
    NewsletterSchedule schedule = monthly(31, LocalTime.of(9, 0));
    Instant run = ZonedDateTime.of(2027, 1, 31, 9, 0, 0, 0, PARIS).toInstant();

    Instant february = NewsletterScheduleUtils.getNextRun(schedule, run, PARIS);
    Instant march = NewsletterScheduleUtils.getNextRun(schedule, february, PARIS);
    Instant april = NewsletterScheduleUtils.getNextRun(schedule, march, PARIS);

    assertEquals(LocalDateTime.of(2027, 2, 28, 9, 0), february.atZone(PARIS).toLocalDateTime());
    // Back on the 31st after a shorter month: the day is the rule's, never the last run's
    assertEquals(LocalDateTime.of(2027, 3, 31, 9, 0), march.atZone(PARIS).toLocalDateTime());
    assertEquals(LocalDateTime.of(2027, 4, 30, 9, 0), april.atZone(PARIS).toLocalDateTime());
    assertEquals(LocalDateTime.of(2028, 2, 29, 9, 0),
                 NewsletterScheduleUtils.getNextRun(schedule, ZonedDateTime.of(2028, 1, 31, 9, 0, 0, 0, PARIS).toInstant(), PARIS).atZone(PARIS).toLocalDateTime());

    // A day every month has runs on that very day
    NewsletterSchedule fifteenth = monthly(15, LocalTime.of(9, 0));
    assertEquals(LocalDateTime.of(2027, 2, 15, 9, 0),
                 NewsletterScheduleUtils.getNextRun(fifteenth, ZonedDateTime.of(2027, 1, 15, 9, 0, 0, 0, PARIS).toInstant(), PARIS).atZone(PARIS).toLocalDateTime());
  }

  @Test
  void aSavedScheduleFirstRunsOnTheDayOfTheSaveOnlyWhenItsTimeIsStillAhead() {
    // 2026-12-25 is a Friday
    NewsletterSchedule weekly = schedule(NewsletterFrequency.WEEKLY, DayOfWeek.FRIDAY, LocalTime.of(18, 0));
    Instant today = ZonedDateTime.of(2026, 12, 25, 18, 0, 0, 0, PARIS).toInstant();
    Instant nextWeek = ZonedDateTime.of(2027, 1, 1, 18, 0, 0, 0, PARIS).toInstant();

    assertEquals(today, NewsletterScheduleUtils.getFirstRun(weekly, today.minusSeconds(1), PARIS));
    assertEquals(nextWeek, NewsletterScheduleUtils.getFirstRun(weekly, today, PARIS));
    assertEquals(nextWeek, NewsletterScheduleUtils.getFirstRun(weekly, today.plusSeconds(1), PARIS));
    assertEquals(today, NewsletterScheduleUtils.getFirstRun(weekly, today.minusSeconds(4 * 86400L), PARIS));

    NewsletterSchedule monthly = monthly(7, LocalTime.of(9, 0));
    Instant seventh = ZonedDateTime.of(2026, 12, 7, 9, 0, 0, 0, PARIS).toInstant();
    Instant nextSeventh = ZonedDateTime.of(2027, 1, 7, 9, 0, 0, 0, PARIS).toInstant();

    assertEquals(seventh, NewsletterScheduleUtils.getFirstRun(monthly, seventh.minusSeconds(60), PARIS));
    assertEquals(nextSeventh, NewsletterScheduleUtils.getFirstRun(monthly, seventh, PARIS));
    assertEquals(nextSeventh, NewsletterScheduleUtils.getFirstRun(monthly, ZonedDateTime.of(2026, 12, 14, 8, 0, 0, 0, PARIS).toInstant(), PARIS));
    // Saved on the 30th of April, a schedule on the 31st first runs that day: April's last
    assertEquals(ZonedDateTime.of(2027, 4, 30, 9, 0, 0, 0, PARIS).toInstant(),
                 NewsletterScheduleUtils.getFirstRun(monthly(31, LocalTime.of(9, 0)), ZonedDateTime.of(2027, 4, 30, 8, 0, 0, 0, PARIS).toInstant(), PARIS));
  }

  @Test
  void ofTheOccurrencesMissedDuringAStopOnlyTheLatestIsDue() {
    NewsletterSchedule schedule = schedule(NewsletterFrequency.WEEKLY, DayOfWeek.FRIDAY, LocalTime.of(18, 0));
    Instant due = ZonedDateTime.of(2026, 12, 4, 18, 0, 0, 0, PARIS).toInstant();
    Instant third = ZonedDateTime.of(2026, 12, 18, 18, 0, 0, 0, PARIS).toInstant();

    // Due a minute ago, nothing missed
    assertEquals(due, NewsletterScheduleUtils.getLatestDueRun(schedule, due, due.plusSeconds(60), PARIS));
    // The following one is due at its very instant
    assertEquals(third, NewsletterScheduleUtils.getLatestDueRun(schedule, due, third, PARIS));
    // Three weeks of stop: the occurrences of the 4th and of the 11th are passed over
    assertEquals(third, NewsletterScheduleUtils.getLatestDueRun(schedule, due, third.plusSeconds(3 * 86400L), PARIS));
    // A second before the third one, the second one is the latest
    assertEquals(ZonedDateTime.of(2026, 12, 11, 18, 0, 0, 0, PARIS).toInstant(),
                 NewsletterScheduleUtils.getLatestDueRun(schedule, due, third.minusSeconds(1), PARIS));
  }

  private static NewsletterSchedule schedule(NewsletterFrequency frequency, DayOfWeek day, LocalTime time) {
    return new NewsletterSchedule(frequency, day.getValue(), time, NewsletterSendingMode.AUTOMATIC);
  }

  private static NewsletterSchedule monthly(int day, LocalTime time) {
    return new NewsletterSchedule(NewsletterFrequency.MONTHLY, day, time, NewsletterSendingMode.AUTOMATIC);
  }

  /** A schedule names its days by their number, and refuses one its frequency does not have */
  @Test
  void aScheduleIsCompleteOnlyWithADayItsFrequencyHas() {
    assertTrue(schedule(NewsletterFrequency.WEEKLY, DayOfWeek.SUNDAY, LocalTime.NOON).isComplete());
    assertTrue(monthly(31, LocalTime.NOON).isComplete());
    assertTrue(monthly(1, LocalTime.NOON).isComplete());
    assertFalse(monthly(32, LocalTime.NOON).isComplete());
    assertFalse(monthly(0, LocalTime.NOON).isComplete());
    assertFalse(new NewsletterSchedule(NewsletterFrequency.WEEKLY, 8, LocalTime.NOON, NewsletterSendingMode.AUTOMATIC).isComplete());
    assertFalse(new NewsletterSchedule(null, 5, LocalTime.NOON, NewsletterSendingMode.AUTOMATIC).isComplete());
    assertFalse(new NewsletterSchedule(NewsletterFrequency.WEEKLY, 5, null, NewsletterSendingMode.AUTOMATIC).isComplete());
    assertFalse(new NewsletterSchedule(NewsletterFrequency.WEEKLY, 5, LocalTime.NOON, null).isComplete());
  }

  /** The reference's first occurrence: the days walked from the day of the save */
  private static Instant referenceFirst(NewsletterSchedule schedule, Instant savedAt, ZoneId zone) {
    LocalDate date = LocalDateTime.ofInstant(savedAt, zone).toLocalDate().minusDays(1);
    return referenceAfter(schedule, date, savedAt, zone);
  }

  /** The reference's next occurrence: the days walked from the day after the occurrence's */
  private static Instant referenceNext(NewsletterSchedule schedule, Instant run, ZoneId zone) {
    return referenceAfter(schedule, LocalDateTime.ofInstant(run, zone).toLocalDate(), run, zone);
  }

  private static Instant referenceAfter(NewsletterSchedule schedule, LocalDate afterDate, Instant afterInstant, ZoneId zone) {
    LocalDate date = afterDate;
    while (true) {
      date = date.plusDays(1);
      boolean named = schedule.frequency() == NewsletterFrequency.WEEKLY ? date.getDayOfWeek().getValue() == schedule.day()
                                                                        : date.getDayOfMonth() == Math.min(schedule.day(), date.lengthOfMonth());
      if (named) {
        Instant instant = resolve(LocalDateTime.of(date, schedule.time()), zone);
        if (instant.isAfter(afterInstant)) {
          return instant;
        }
      }
    }
  }

  /** A local time against the zone's rules: later by the gap in a gap, the first passing in an overlap */
  private static Instant resolve(LocalDateTime local, ZoneId zone) {
    ZoneRules rules = zone.getRules();
    List<ZoneOffset> offsets = rules.getValidOffsets(local);
    if (offsets.size() == 1) {
      return local.toInstant(offsets.get(0));
    }
    ZoneOffsetTransition transition = rules.getTransition(local);
    if (offsets.isEmpty()) {
      return local.plus(transition.getDuration()).toInstant(transition.getOffsetAfter());
    }
    return local.toInstant(transition.getOffsetBefore());
  }

}
