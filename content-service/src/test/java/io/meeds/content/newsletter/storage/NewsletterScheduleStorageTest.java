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
package io.meeds.content.newsletter.storage;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import io.meeds.content.AbstractSpringConfigurationTest;
import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterFrequency;
import io.meeds.content.newsletter.constant.NewsletterSendingMode;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.entity.NewsletterAudienceEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignEntity;
import io.meeds.content.newsletter.entity.NewsletterEntity;
import io.meeds.content.newsletter.entity.NewsletterManagingSpaceEntity;
import io.meeds.content.newsletter.constant.NewsletterContentWarning;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterWrite;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterPreparation;
import io.meeds.content.newsletter.model.NewsletterSchedule;
import io.meeds.content.newsletter.model.NewsletterScheduledRun;
import io.meeds.content.newsletter.model.NewsletterWaitingCampaign;
import io.meeds.content.newsletter.service.NewsletterCampaignWriter;
import io.meeds.content.newsletter.service.NewsletterScheduleWriter;
import io.meeds.content.newsletter.service.NewsletterWriter;

/**
 * A newsletter's schedule on the test database the changelog created: each
 * statement that decides (a claim, a notice, the end of a schedule) answers
 * one caller only, and the lists read what the stepper and the job wrote.
 */
public class NewsletterScheduleStorageTest extends AbstractSpringConfigurationTest {

  private static final Instant            NOW         = Instant.parse("2026-12-25T16:30:00Z");

  private static final Instant            FRIDAY      = Instant.parse("2026-12-25T17:00:00Z");

  private static final Instant            NEXT_FRIDAY = Instant.parse("2027-01-01T17:00:00Z");

  private static final LocalDate          DATE        = LocalDate.of(2026, 12, 25);

  private static final NewsletterSchedule WEEKLY      = schedule(NewsletterFrequency.WEEKLY, DayOfWeek.FRIDAY, NewsletterSendingMode.AUTOMATIC);

  @Autowired
  private NewsletterStorage               newsletterStorage;

  @Autowired
  private NewsletterCampaignStorage       newsletterCampaignStorage;

  /** The statements that decide run in the transactions of the module's writers, as they do outside the tests */
  @Autowired
  private NewsletterScheduleWriter        newsletterScheduleWriter;

  @Autowired
  private NewsletterCampaignWriter        newsletterCampaignWriter;

  @Autowired
  private NewsletterWriter                newsletterWriter;

  /** The place of the day of the next campaign a claim stores */
  private int                             suffix      = 20;

  @Test
  public void testADraftScheduledTakesItsRuleItsFirstRunAndTheStatus() {
    long id = createNewsletter("schedule-1");

    Newsletter scheduled = schedule(id, WEEKLY, FRIDAY);
    restartTransaction();

    assertEquals(NewsletterStatus.SCHEDULED, scheduled.status());
    assertEquals(WEEKLY, scheduled.schedule());
    NewsletterEntity stored = newsletterDAO.findById(id).orElseThrow();
    assertEquals(NewsletterStatus.SCHEDULED, stored.getStatus());
    assertEquals(NewsletterFrequency.WEEKLY, stored.getScheduleFrequency());
    assertEquals(Integer.valueOf(5), stored.getScheduleDay());
    assertEquals(Integer.valueOf(18 * 60), stored.getScheduleTime());
    assertEquals(NewsletterSendingMode.AUTOMATIC, stored.getScheduleMode());
    assertEquals(FRIDAY, stored.getNextRun());
    assertNull(stored.getNoticedRun());
    assertEquals(WEEKLY, newsletterStorage.getNewsletter(id).schedule());
    assertNull(schedule(id + 1000, WEEKLY, FRIDAY));
  }

  /** The occurrence planned stays, and its managers are not told of it twice */
  @Test
  public void testAChangeOfTheModeAloneKeepsTheRunPlannedAndTheRunTold() {
    long id = createNewsletter("schedule-2");
    schedule(id, WEEKLY, FRIDAY);
    restartTransaction();
    assertTrue(newsletterScheduleWriter.markNoticed(id, FRIDAY));
    restartTransaction();

    NewsletterSchedule validated = schedule(NewsletterFrequency.WEEKLY, DayOfWeek.FRIDAY, NewsletterSendingMode.VALIDATION);
    schedule(id, validated, NEXT_FRIDAY);
    restartTransaction();

    NewsletterEntity stored = newsletterDAO.findById(id).orElseThrow();
    assertEquals(NewsletterSendingMode.VALIDATION, stored.getScheduleMode());
    assertEquals(FRIDAY, stored.getNextRun());
    assertEquals(FRIDAY, stored.getNoticedRun());
  }

  @Test
  public void testAChangeOfTheRuleComputesTheRunAnewAndForgetsTheRunTold() {
    long id = createNewsletter("schedule-3");
    schedule(id, WEEKLY, FRIDAY);
    restartTransaction();
    assertTrue(newsletterScheduleWriter.markNoticed(id, FRIDAY));
    restartTransaction();

    Instant nextRun = Instant.parse("2027-01-04T17:00:00Z");
    for (NewsletterSchedule changed : List.of(new NewsletterSchedule(NewsletterFrequency.MONTHLY, 5, LocalTime.of(18, 0), NewsletterSendingMode.AUTOMATIC),
                                              schedule(NewsletterFrequency.WEEKLY, DayOfWeek.MONDAY, NewsletterSendingMode.AUTOMATIC),
                                              new NewsletterSchedule(NewsletterFrequency.WEEKLY, DayOfWeek.FRIDAY.getValue(), LocalTime.of(18, 1), NewsletterSendingMode.AUTOMATIC))) {
      schedule(id, WEEKLY, FRIDAY);
      restartTransaction();
      newsletterScheduleWriter.markNoticed(id, FRIDAY);
      restartTransaction();

      schedule(id, changed, nextRun);
      restartTransaction();

      NewsletterEntity stored = newsletterDAO.findById(id).orElseThrow();
      assertEquals(changed.toString(), nextRun, stored.getNextRun());
      assertNull(changed.toString(), stored.getNoticedRun());
      assertEquals(changed, newsletterStorage.getNewsletter(id).schedule());
    }
  }

  @Test
  public void testAScheduleThatEndsLeavesADraftWithNoRuleAndNoRun() {
    long id = createNewsletter("schedule-4");
    long draft = createNewsletter("schedule-4-draft");
    schedule(id, WEEKLY, FRIDAY);
    restartTransaction();

    // Sent now, each in the transaction of its campaign: the one that has no schedule stays as it is
    newsletterCampaignWriter.createCampaign(id, "request-1", 7, "secret", DATE, 1);
    newsletterCampaignWriter.createCampaign(id, "request-2", 7, "secret", DATE, 2);
    newsletterCampaignWriter.createCampaign(draft, "request-1", 7, "secret", DATE, 1);
    restartTransaction();
    assertEquals(NewsletterStatus.DRAFT, newsletterDAO.findById(draft).orElseThrow().getStatus());

    NewsletterEntity stored = newsletterDAO.findById(id).orElseThrow();
    assertEquals(NewsletterStatus.DRAFT, stored.getStatus());
    assertNull(stored.getScheduleFrequency());
    assertNull(stored.getScheduleDay());
    assertNull(stored.getScheduleTime());
    assertNull(stored.getScheduleMode());
    assertNull(stored.getNextRun());
    assertNull(stored.getNoticedRun());
    assertNull(newsletterStorage.getNewsletter(id).schedule());
    assertEquals("schedule-4", stored.getName());
  }

  @Test
  public void testOnlyTheScheduledNewslettersWhoseRunIsDueAreRead() {
    long due = createNewsletter("schedule-5-due");
    long dueFirst = createNewsletter("schedule-5-due-first");
    long ahead = createNewsletter("schedule-5-ahead");
    long deleted = createNewsletter("schedule-5-deleted");
    createNewsletter("schedule-5-draft");
    schedule(due, WEEKLY, FRIDAY);
    schedule(dueFirst, WEEKLY, FRIDAY.minusSeconds(3600));
    schedule(ahead, WEEKLY, FRIDAY.plusSeconds(60));
    schedule(deleted, WEEKLY, FRIDAY);
    restartTransaction();
    newsletterWriter.delete(deleted, false);
    restartTransaction();

    // Due at its very instant
    assertEquals(List.of(new NewsletterScheduledRun(dueFirst, WEEKLY, FRIDAY.minusSeconds(3600)), new NewsletterScheduledRun(due, WEEKLY, FRIDAY)),
                 newsletterStorage.getDueRuns(FRIDAY, 10));
    assertEquals(List.of(dueFirst), newsletterStorage.getDueRuns(FRIDAY.minusSeconds(1), 10).stream().map(NewsletterScheduledRun::newsletterId).toList());
    assertEquals(1, newsletterStorage.getDueRuns(FRIDAY, 1).size());
    assertEquals(3, newsletterStorage.getDueRuns(FRIDAY.plusSeconds(60), 10).size());
  }

  @Test
  public void testARunIsClaimedOnceAndNeverOnAScheduleThatChangedOrEnded() {
    long id = createNewsletter("schedule-6");
    schedule(id, WEEKLY, FRIDAY);
    restartTransaction();

    assertTrue(claim(id, FRIDAY, NEXT_FRIDAY));
    restartTransaction();
    assertEquals(NEXT_FRIDAY, newsletterDAO.findById(id).orElseThrow().getNextRun());
    // The run it read as due is no longer the next one
    assertFalse(claim(id, FRIDAY, NEXT_FRIDAY));

    newsletterCampaignWriter.createCampaign(id, "request-1", 7, "secret", DATE, 9);
    restartTransaction();
    assertFalse(claim(id, NEXT_FRIDAY, NEXT_FRIDAY.plusSeconds(7 * 86400L)));

    long deleted = createNewsletter("schedule-6-deleted");
    schedule(deleted, WEEKLY, FRIDAY);
    restartTransaction();
    newsletterWriter.delete(deleted, false);
    restartTransaction();
    assertFalse(claim(deleted, FRIDAY, NEXT_FRIDAY));
    restartTransaction();
    assertEquals(FRIDAY, newsletterDAO.findById(deleted).orElseThrow().getNextRun());
  }

  /** Told once of each run, within the delay, and never of a run that is already due */
  @Test
  public void testManagersAreToldOnceOfARunStillAhead() {
    long id = createNewsletter("schedule-7");
    schedule(id, WEEKLY, FRIDAY);
    restartTransaction();
    Instant hourBefore = FRIDAY.minusSeconds(3600);

    // Beyond the delay, then within it, then due
    assertTrue(newsletterStorage.getRunsToNotice(hourBefore.minusSeconds(60), FRIDAY.minusSeconds(60), 10).isEmpty());
    assertEquals(List.of(new NewsletterScheduledRun(id, WEEKLY, FRIDAY)), newsletterStorage.getRunsToNotice(hourBefore, FRIDAY, 10));
    assertTrue(newsletterStorage.getRunsToNotice(FRIDAY, FRIDAY.plusSeconds(3600), 10).isEmpty());

    assertFalse(newsletterScheduleWriter.markNoticed(id, NEXT_FRIDAY));
    assertTrue(newsletterScheduleWriter.markNoticed(id, FRIDAY));
    restartTransaction();
    assertFalse(newsletterScheduleWriter.markNoticed(id, FRIDAY));
    assertTrue(newsletterStorage.getRunsToNotice(hourBefore, FRIDAY, 10).isEmpty());

    // The next run, once the claim moved to it, is told in its turn
    assertTrue(claim(id, FRIDAY, NEXT_FRIDAY));
    restartTransaction();
    assertEquals(1, newsletterStorage.getRunsToNotice(NEXT_FRIDAY.minusSeconds(3600), NEXT_FRIDAY, 10).size());
    assertTrue(newsletterScheduleWriter.markNoticed(id, NEXT_FRIDAY));
    restartTransaction();

    newsletterWriter.delete(id, false);
    restartTransaction();
    assertFalse(newsletterScheduleWriter.markNoticed(id, NEXT_FRIDAY));
  }

  /** Its schedule may have ended since the campaign was prepared: it stays where its managers approve it */
  @Test
  public void testANewsletterWhoseCampaignWaitsIsListedWithTheScheduledOnes() {
    long scheduled = createNewsletter("schedule-8-scheduled");
    long waiting = createNewsletter("schedule-8-waiting");
    long draft = createNewsletter("schedule-8-draft");
    schedule(scheduled, WEEKLY, FRIDAY);
    createCampaign(waiting, CampaignStatus.WAITING, null, 1);
    createCampaign(draft, CampaignStatus.SKIPPED, null, 1);
    newsletterManagingSpaceDAO.save(new NewsletterManagingSpaceEntity(null, waiting, 44L));
    newsletterManagingSpaceDAO.save(new NewsletterManagingSpaceEntity(null, scheduled, 45L));
    restartTransaction();

    assertEquals(Set.of(scheduled, waiting), ids(newsletterStorage.getNewsletters(NewsletterStatus.SCHEDULED, null, 0, 10)));
    assertEquals(Set.of(draft), ids(newsletterStorage.getNewsletters(NewsletterStatus.DRAFT, null, 0, 10)));
    assertEquals(Set.of(waiting), ids(newsletterStorage.getManagedNewsletters(NewsletterStatus.SCHEDULED, null, List.of(44L), 0L, 0, 10)));
    assertEquals(Set.of(44L, 45L), Set.copyOf(newsletterStorage.getManagingSpaceIds(NewsletterStatus.SCHEDULED)));
    assertEquals(Set.of(44L), Set.copyOf(newsletterStorage.getManagingSpaceIds(NewsletterStatus.DRAFT)));
    assertEquals(Set.of(waiting), newsletterStorage.getWaitingCampaigns(List.of(scheduled, waiting, draft)).keySet());
    assertTrue(newsletterStorage.getWaitingCampaigns(List.of()).isEmpty());
  }

  /**
   * The row's options act on one campaign: of several that wait, the one
   * prepared first, read with the day of its occurrence and what its
   * managers are warned of. A campaign that no longer waits, a test and
   * another newsletter's campaign are none of it.
   */
  @Test
  public void testTheCampaignThatWaitsIsTheOnePreparedFirstWithItsDayAndItsWarning() {
    long newsletter = createNewsletter("schedule-12-waiting");
    long other = createNewsletter("schedule-12-other");
    long none = createNewsletter("schedule-12-none");
    // Stored before every campaign: a test is none, whatever its status
    NewsletterCampaignEntity test = new NewsletterCampaignEntity(null, newsletter, CampaignKind.TEST, null, 1, "request-test", CampaignStatus.WAITING, null, NOW);
    newsletterCampaignDAO.save(test);
    createCampaign(newsletter, CampaignStatus.CANCELLED, null, 1);
    long first = createCampaign(newsletter, CampaignStatus.WAITING, null, 2);
    createCampaign(newsletter, CampaignStatus.WAITING, null, 3);
    long otherWaiting = createCampaign(other, CampaignStatus.WAITING, null, 1);
    createCampaign(none, CampaignStatus.SENDING, null, 1);
    NewsletterCampaignEntity warned = newsletterCampaignDAO.findById(first).orElseThrow();
    warned.setContentWarning(NewsletterContentWarning.NO_SELECTION);
    warned.setScheduledRun(FRIDAY);
    newsletterCampaignDAO.save(warned);
    restartTransaction();

    Map<Long, NewsletterWaitingCampaign> waiting = newsletterStorage.getWaitingCampaigns(List.of(newsletter, other, none));

    assertEquals(Map.of(newsletter,
                        new NewsletterWaitingCampaign(first, newsletter, LocalDate.of(2026, 12, 25), FRIDAY, NewsletterContentWarning.NO_SELECTION),
                        other,
                        new NewsletterWaitingCampaign(otherWaiting, other, LocalDate.of(2026, 12, 25), null, null)),
                 waiting);
    // Asked of one newsletter, another's campaign is not read
    assertEquals(Set.of(other), newsletterStorage.getWaitingCampaigns(List.of(other)).keySet());
  }

  @Test
  public void testTheCampaignEachNewsletterSentLastIsRead() {
    long first = createNewsletter("schedule-9-first");
    long second = createNewsletter("schedule-9-second");
    long none = createNewsletter("schedule-9-none");
    createCampaign(first, CampaignStatus.SENT, Instant.parse("2026-12-11T17:00:00Z"), 1);
    long last = createCampaign(first, CampaignStatus.SENT, Instant.parse("2026-12-18T17:00:00Z"), 2);
    createCampaign(first, CampaignStatus.SKIPPED, null, 3);
    long only = createCampaign(second, CampaignStatus.SENT, Instant.parse("2026-12-04T17:00:00Z"), 1);
    createCampaign(none, CampaignStatus.WAITING, null, 1);
    restartTransaction();

    Map<Long, NewsletterCampaign> campaigns = newsletterStorage.getLastSentCampaigns(List.of(first, second, none));

    assertEquals(Set.of(first, second), campaigns.keySet());
    assertEquals(last, campaigns.get(first).id());
    assertEquals(2, campaigns.get(first).dateSuffix());
    assertEquals(only, campaigns.get(second).id());
    assertTrue(newsletterStorage.getLastSentCampaigns(List.of()).isEmpty());
  }

  @Test
  public void testACampaignOfAnOccurrenceKeepsItsOccurrenceItsModeAndTheAudienceOfThatMoment() {
    long id = createNewsletter("schedule-10");
    newsletterAudienceDAO.save(new NewsletterAudienceEntity(null, id, NewsletterAudienceKind.ALL_USERS, null));
    restartTransaction();

    long campaignId = newsletterCampaignStorage.createScheduledCampaign(id,
                                                                        FRIDAY,
                                                                        NewsletterSendingMode.VALIDATION,
                                                                        9,
                                                                        "secret",
                                                                        LocalDate.of(2026, 12, 25),
                                                                        1,
                                                                        NOW);
    restartTransaction();

    NewsletterCampaignEntity stored = newsletterCampaignDAO.findById(campaignId).orElseThrow();
    assertEquals(CampaignKind.CAMPAIGN, stored.getKind());
    assertEquals(CampaignStatus.PREPARING, stored.getStatus());
    assertEquals(FRIDAY, stored.getScheduledRun());
    assertEquals(NewsletterSendingMode.VALIDATION, stored.getSendingMode());
    assertNull(stored.getRequestId());
    assertEquals(1, newsletterStorage.getCampaignAudience(campaignId).size());
    NewsletterPreparation preparation = newsletterCampaignStorage.getPreparation(campaignId);
    assertTrue(preparation.isScheduled());
    assertEquals(FRIDAY, preparation.scheduledRun());
    assertEquals(NewsletterSendingMode.VALIDATION, preparation.mode());
    assertEquals(9, preparation.requesterId());

    // A campaign a manager asked for names no occurrence
    long requested = newsletterCampaignStorage.createCampaign(id, "request-1", 7, "secret", LocalDate.of(2026, 12, 25), 2, NOW);
    restartTransaction();
    assertFalse(newsletterCampaignStorage.getPreparation(requested).isScheduled());
    assertNull(newsletterCampaignStorage.getPreparation(requested).mode());
  }

  /** As the stepper's Schedule saves it: with the newsletter, in the writer's transaction */
  private Newsletter schedule(long newsletterId, NewsletterSchedule schedule, Instant firstRun) {
    NewsletterEntity stored = newsletterDAO.findById(newsletterId).orElse(null);
    NewsletterWrite write = new NewsletterWrite(stored == null ? "unknown" : stored.getName(), "Weekly", NewsletterAudienceType.ALL_USERS,
                                                List.of(new NewsletterAudience(NewsletterAudienceKind.ALL_USERS, null)), List.of(), List.of(), 1, false);
    return newsletterWriter.updateAndSchedule(newsletterId, write, schedule, firstRun, saved -> true);
  }

  private boolean claim(long newsletterId, Instant dueRun, Instant nextRun) {
    return newsletterScheduleWriter.claimRun(newsletterId, dueRun, dueRun, nextRun, 1, "secret", DATE, suffix++) > 0;
  }

  private static NewsletterSchedule schedule(NewsletterFrequency frequency, DayOfWeek day, NewsletterSendingMode mode) {
    return new NewsletterSchedule(frequency, day.getValue(), LocalTime.of(18, 0), mode);
  }

  private static Set<Long> ids(List<Newsletter> newsletters) {
    return Set.copyOf(newsletters.stream().map(Newsletter::id).toList());
  }

  private long createCampaign(long newsletterId, CampaignStatus status, Instant sentDate, int suffix) {
    return newsletterCampaignDAO.save(new NewsletterCampaignEntity(null,
                                                                   newsletterId,
                                                                   CampaignKind.CAMPAIGN,
                                                                   LocalDate.of(2026, 12, 25),
                                                                   suffix,
                                                                   "request-" + suffix,
                                                                   status,
                                                                   sentDate,
                                                                   NOW))
                                .getId();
  }

  private long createNewsletter(String address) {
    NewsletterEntity newsletter = new NewsletterEntity();
    newsletter.setName(address);
    newsletter.setEmailSubject("Weekly");
    newsletter.setAddress(address);
    newsletter.setAudienceType(NewsletterAudienceType.ALL_USERS);
    newsletter.setCreatorId(1L);
    newsletter.setStatus(NewsletterStatus.DRAFT);
    newsletter.setCreatedDate(NOW);
    newsletter.setUpdatedDate(NOW);
    return newsletterDAO.save(newsletter).getId();
  }

}
