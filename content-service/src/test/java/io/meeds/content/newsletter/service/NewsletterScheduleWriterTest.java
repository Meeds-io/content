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
package io.meeds.content.newsletter.service;

import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.any;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.container.ExoContainerContext;

import io.meeds.content.AbstractSpringConfigurationTest;
import io.meeds.content.newsletter.constant.CampaignItemAccess;
import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.NewsletterContentWarning;
import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterFrequency;
import io.meeds.content.newsletter.constant.NewsletterSendingMode;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.entity.NewsletterCampaignEntity;
import io.meeds.content.newsletter.entity.NewsletterEntity;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterCampaignItem;
import io.meeds.content.newsletter.model.NewsletterCampaignWrite;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.model.NewsletterSchedule;
import io.meeds.content.newsletter.model.NewsletterWrite;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;

/**
 * The schedule's writes on the real database, each in its own transaction: a
 * claim and its campaign are stored together or not at all, an occurrence is
 * claimed by one caller only, and a newsletter sent now loses its schedule as
 * its campaign is stored. The claims' tests fail once {@code atomic = true}
 * is removed from {@link NewsletterScheduleWriter#claimRun}: the statement
 * that moves the next run then has no transaction to run in. A claim whose
 * campaign the database refuses leaves the run as it was read, which a claim
 * committed apart from its campaign would not.
 */
public class NewsletterScheduleWriterTest extends AbstractSpringConfigurationTest { // NOSONAR

  private static final Instant            FRIDAY      = Instant.parse("2026-12-25T17:00:00Z");

  private static final Instant            NEXT_FRIDAY = Instant.parse("2027-01-01T17:00:00Z");

  private static final LocalDate          DATE        = LocalDate.of(2026, 12, 25);

  private static final Instant            STALE       = Instant.now().minusSeconds(720);

  private static final NewsletterEmailContent EMAIL   = new NewsletterEmailContent("This week", "<p>Hello</p>", "Hello");

  private static final NewsletterSchedule WEEKLY      = new NewsletterSchedule(NewsletterFrequency.WEEKLY,
                                                                               DayOfWeek.FRIDAY.getValue(),
                                                                               LocalTime.of(18, 0),
                                                                               NewsletterSendingMode.VALIDATION);

  @Autowired
  private NewsletterScheduleWriter        newsletterScheduleWriter;

  @Autowired
  private NewsletterCampaignWriter        newsletterCampaignWriter;

  @Autowired
  private NewsletterWriter                newsletterWriter;

  @Autowired
  private NewsletterCampaignStorage       newsletterCampaignStorage;

  @Autowired
  private NewsletterRequestRunner         newsletterRequestRunner;

  @Test
  public void testASaveSchedulesTheNewsletterAtItsFirstRunWithWhatItSaves() {
    long id = createNewsletter("schedule-writer-1");
    restartTransaction();

    Newsletter scheduled = newsletterWriter.updateAndSchedule(id, write("Renamed"), WEEKLY, FRIDAY, saved -> true);
    restartTransaction();

    assertEquals(NewsletterStatus.SCHEDULED, scheduled.status());
    assertEquals(WEEKLY, scheduled.schedule());
    assertEquals("Renamed", scheduled.name());
    NewsletterEntity stored = newsletterDAO.findById(id).orElseThrow();
    assertEquals("Renamed", stored.getName());
    assertEquals(FRIDAY, stored.getNextRun());
    assertNull(newsletterWriter.updateAndSchedule(id + 1000, write("Unknown"), WEEKLY, FRIDAY, saved -> true));
  }

  /**
   * One write: a schedule that can't be written leaves the save unwritten. The
   * save's own write runs for real, then the schedule's fails. Fails once
   * {@code atomic = true} is removed from
   * {@link NewsletterWriter#updateAndSchedule}: the save then commits on its
   * own, and the newsletter is renamed though it was not scheduled.
   */
  @Test
  public void testASaveWhoseScheduleCantBeWrittenSavesNothing() {
    long id = createNewsletter("schedule-writer-9");
    restartTransaction();
    Object realStorage = ReflectionTestUtils.getField(newsletterWriter, "newsletterStorage");
    NewsletterStorage failing = spy((NewsletterStorage) realStorage);
    doThrow(new IllegalStateException("the schedule can't be written")).when(failing).schedule(anyLong(), any(), any(), any());
    ReflectionTestUtils.setField(newsletterWriter, "newsletterStorage", failing);
    try {
      assertThrows(IllegalStateException.class, () -> newsletterWriter.updateAndSchedule(id, write("Renamed"), WEEKLY, FRIDAY, saved -> true));
    } finally {
      ReflectionTestUtils.setField(newsletterWriter, "newsletterStorage", realStorage);
    }
    restartTransaction();

    NewsletterEntity stored = newsletterDAO.findById(id).orElseThrow();
    assertEquals("schedule-writer-9", stored.getName());
    assertEquals(NewsletterStatus.DRAFT, stored.getStatus());
    assertNull(stored.getNextRun());
  }

  /**
   * Whether the newsletter can be scheduled is asked of it as the save leaves
   * it, inside the write: refused, neither the save nor the schedule is kept
   */
  @Test
  public void testANewsletterItsSaveLeavesUnschedulableIsNeitherSavedNorScheduled() {
    long id = createNewsletter("schedule-writer-13");
    restartTransaction();
    List<String> asked = new java.util.ArrayList<>();

    assertThrows(NewsletterNotSchedulableException.class, () -> newsletterWriter.updateAndSchedule(id, write("Renamed"), WEEKLY, FRIDAY, saved -> {
      asked.add(saved.name());
      return false;
    }));
    restartTransaction();

    // It was asked of the newsletter as saved
    assertEquals(List.of("Renamed"), asked);
    NewsletterEntity stored = newsletterDAO.findById(id).orElseThrow();
    assertEquals("schedule-writer-13", stored.getName());
    assertEquals(NewsletterStatus.DRAFT, stored.getStatus());
    assertNull(stored.getNextRun());
  }

  /** Sent now in between, a newsletter scheduled again under the rule it had is scheduled whole: status, rule and first run */
  @Test
  public void testANewsletterScheduledAgainAfterItsScheduleEndedIsScheduledWhole() {
    long id = createScheduledNewsletter("schedule-writer-10");
    newsletterCampaignWriter.createCampaign(id, "request-1", 7, "secret", DATE, 1);
    restartTransaction();
    assertEquals(NewsletterStatus.DRAFT, newsletterDAO.findById(id).orElseThrow().getStatus());

    newsletterWriter.updateAndSchedule(id, write("schedule-writer-10"), WEEKLY, NEXT_FRIDAY, saved -> true);
    restartTransaction();

    NewsletterEntity stored = newsletterDAO.findById(id).orElseThrow();
    assertEquals(NewsletterStatus.SCHEDULED, stored.getStatus());
    assertEquals(NewsletterFrequency.WEEKLY, stored.getScheduleFrequency());
    assertEquals(Integer.valueOf(5), stored.getScheduleDay());
    assertEquals(NewsletterSendingMode.VALIDATION, stored.getScheduleMode());
    assertEquals(NEXT_FRIDAY, stored.getNextRun());
  }

  /** The mode is read once the claim has moved the next run: the one a manager saved since the occurrence was read as due */
  @Test
  public void testAClaimTakesTheModeTheScheduleHoldsWhenItIsWritten() {
    long id = createScheduledNewsletter("schedule-writer-11");
    NewsletterSchedule automatic = new NewsletterSchedule(NewsletterFrequency.WEEKLY, DayOfWeek.FRIDAY.getValue(), LocalTime.of(18, 0), NewsletterSendingMode.AUTOMATIC);
    newsletterWriter.updateAndSchedule(id, write("schedule-writer-11"), automatic, NEXT_FRIDAY, saved -> true);
    restartTransaction();
    // A change of the mode alone keeps the run planned
    assertEquals(FRIDAY, newsletterDAO.findById(id).orElseThrow().getNextRun());

    long campaignId = newsletterScheduleWriter.claimRun(id, FRIDAY, FRIDAY, NEXT_FRIDAY, 9, "secret", DATE, 1);
    restartTransaction();

    assertEquals(NewsletterSendingMode.AUTOMATIC, newsletterCampaignDAO.findById(campaignId).orElseThrow().getSendingMode());
  }

  /** As a campaign that is sent: rows the database refuses midway leave it to be prepared again, with nothing of it frozen */
  @Test
  public void testACampaignToValidateWhoseRowsAreRefusedIsNotFrozen() {
    long id = createScheduledNewsletter("schedule-writer-12");
    long campaignId = newsletterScheduleWriter.claimRun(id, FRIDAY, FRIDAY, NEXT_FRIDAY, 9, "secret", DATE, 1);
    newsletterCampaignWriter.claim(campaignId, 3, STALE);
    restartTransaction();
    NewsletterCampaignItem item = new NewsletterCampaignItem(0, "news", "7", CampaignItemAccess.ALL_USERS, 0, false);
    List<NewsletterCampaignItem> twice = List.of(item, item);

    assertThrows(RuntimeException.class, () -> newsletterCampaignWriter.holdCampaign(campaignId, 1, 0, EMAIL, List.of(), twice, List.of(), null));
    restartTransaction();

    NewsletterCampaignEntity campaign = newsletterCampaignDAO.findById(campaignId).orElseThrow();
    assertEquals(CampaignStatus.PREPARING, campaign.getStatus());
    assertNull(campaign.getEmailHtml());
    assertEquals(0, newsletterCampaignItemDAO.findAll().stream().filter(row -> row.getCampaignId() == campaignId).count());
  }

  @Test
  public void testAClaimStoresTheCampaignOfTheOccurrenceAndMovesTheNextRun() {
    long id = createScheduledNewsletter("schedule-writer-2");

    long campaignId = newsletterScheduleWriter.claimRun(id, FRIDAY, FRIDAY, NEXT_FRIDAY, 9, "secret", DATE, 1);
    restartTransaction();

    assertTrue(campaignId > 0);
    NewsletterCampaignEntity campaign = newsletterCampaignDAO.findById(campaignId).orElseThrow();
    assertEquals(CampaignStatus.PREPARING, campaign.getStatus());
    assertEquals(FRIDAY, campaign.getScheduledRun());
    assertEquals(NewsletterSendingMode.VALIDATION, campaign.getSendingMode());
    assertEquals(Long.valueOf(9), campaign.getRequesterId());
    assertEquals(DATE, campaign.getCampaignDate());
    assertEquals(NEXT_FRIDAY, newsletterDAO.findById(id).orElseThrow().getNextRun());

    // The occurrence is claimed: a second call stores nothing
    assertEquals(0, newsletterScheduleWriter.claimRun(id, FRIDAY, FRIDAY, NEXT_FRIDAY, 9, "secret", DATE, 2));
    restartTransaction();
    assertEquals(1, countCampaigns(id));
  }

  /** The campaign's place of the day was taken in between: the claim comes back with it, and the next run of the job takes the occurrence again */
  @Test
  public void testAClaimWhoseCampaignIsRefusedLeavesTheOccurrenceDue() {
    long id = createScheduledNewsletter("schedule-writer-3");
    newsletterCampaignDAO.save(new NewsletterCampaignEntity(null, id, CampaignKind.CAMPAIGN, DATE, 1, "request-1", CampaignStatus.SENT, FRIDAY, FRIDAY));
    restartTransaction();

    assertThrows(RuntimeException.class,
                 () -> newsletterScheduleWriter.claimRun(id, FRIDAY, FRIDAY, NEXT_FRIDAY, 9, "secret", DATE, 1));
    restartTransaction();

    assertEquals(FRIDAY, newsletterDAO.findById(id).orElseThrow().getNextRun());
    assertEquals(1, countCampaigns(id));

    assertTrue(newsletterScheduleWriter.claimRun(id, FRIDAY, FRIDAY, NEXT_FRIDAY, 9, "secret", DATE, 2) > 0);
    restartTransaction();
    assertEquals(NEXT_FRIDAY, newsletterDAO.findById(id).orElseThrow().getNextRun());
  }

  /**
   * The first claim is held once its statement has moved the next run and
   * before it commits; the second one is started then, in a transaction of
   * its own, and the first is released. Each asks for a place of its own in
   * the day, so only the claim decides between them: one campaign.
   */
  @Test
  public void testTwoRacingClaimsOfOneOccurrenceStoreOneCampaign() throws Exception {
    long id = createScheduledNewsletter("schedule-writer-4");
    CountDownLatch firstClaimed = new CountDownLatch(1);
    CountDownLatch secondStarted = new CountDownLatch(1);
    Object realStorage = ReflectionTestUtils.getField(newsletterScheduleWriter, "newsletterCampaignStorage");
    NewsletterCampaignStorage held = spy((NewsletterCampaignStorage) realStorage);
    doAnswer(call -> {
      // Reached by the claim that moved the next run, in its transaction
      firstClaimed.countDown();
      assertTrue(secondStarted.await(30, TimeUnit.SECONDS));
      // The second one's statement runs, or waits for this transaction's end
      Thread.sleep(500);
      return call.callRealMethod();
    }).when(held).createScheduledCampaign(anyLong(), any(), any(), anyLong(), any(), any(), org.mockito.ArgumentMatchers.anyInt(), any());
    ReflectionTestUtils.setField(newsletterScheduleWriter, "newsletterCampaignStorage", held);
    try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
      Future<Long> first = executor.submit(claim(id, 1, new CountDownLatch(0)));
      Future<Long> second = executor.submit(() -> {
        assertTrue(firstClaimed.await(30, TimeUnit.SECONDS));
        secondStarted.countDown();
        return claim(id, 2, new CountDownLatch(0)).call();
      });
      assertTrue(first.get(60, TimeUnit.SECONDS) > 0);
      assertEquals(Long.valueOf(0), second.get(60, TimeUnit.SECONDS));
    } finally {
      ReflectionTestUtils.setField(newsletterScheduleWriter, "newsletterCampaignStorage", realStorage);
    }
    restartTransaction();

    assertEquals(1, countCampaigns(id));
    assertEquals(NEXT_FRIDAY, newsletterDAO.findById(id).orElseThrow().getNextRun());
  }

  @Test
  public void testTheManagersAreRecordedAsToldOfARunOnce() {
    long id = createScheduledNewsletter("schedule-writer-5");

    assertTrue(newsletterScheduleWriter.markNoticed(id, FRIDAY));
    restartTransaction();
    assertEquals(FRIDAY, newsletterDAO.findById(id).orElseThrow().getNoticedRun());
    assertTrue(!newsletterScheduleWriter.markNoticed(id, FRIDAY));
  }

  /** Sent now, a scheduled newsletter is a draft again with no rule; one that had no schedule stays as it was */
  @Test
  public void testANewsletterSentNowLosesItsScheduleAsItsCampaignIsStored() {
    long scheduled = createScheduledNewsletter("schedule-writer-6");
    long draft = createNewsletter("schedule-writer-6-draft");
    restartTransaction();

    long campaignId = newsletterCampaignWriter.createCampaign(scheduled, "request-1", 7, "secret", DATE, 1);
    newsletterCampaignWriter.createCampaign(draft, "request-1", 7, "secret", DATE, 1);
    restartTransaction();

    NewsletterEntity stored = newsletterDAO.findById(scheduled).orElseThrow();
    assertEquals(NewsletterStatus.DRAFT, stored.getStatus());
    assertNull(stored.getScheduleFrequency());
    assertNull(stored.getNextRun());
    assertNull(newsletterCampaignDAO.findById(campaignId).orElseThrow().getScheduledRun());
    assertEquals(NewsletterStatus.DRAFT, newsletterDAO.findById(draft).orElseThrow().getStatus());

    // A campaign the database refuses ends no schedule
    long kept = createScheduledNewsletter("schedule-writer-6-kept");
    newsletterCampaignDAO.save(new NewsletterCampaignEntity(null, kept, CampaignKind.CAMPAIGN, DATE, 1, "request-0", CampaignStatus.SENT, FRIDAY, FRIDAY));
    restartTransaction();
    assertThrows(RuntimeException.class, () -> newsletterCampaignWriter.createCampaign(kept, "request-1", 7, "secret", DATE, 1));
    restartTransaction();
    assertEquals(NewsletterStatus.SCHEDULED, newsletterDAO.findById(kept).orElseThrow().getStatus());
  }

  /**
   * Frozen as a campaign that is sent, but for its status: nothing leaves
   * before a manager approves it. Each keeps what its managers are warned of,
   * and a campaign with nothing to warn of keeps none.
   */
  @Test
  public void testAScheduledCampaignPreparedToValidateWaitsWithItsFrozenEmailItsRowsAndItsWarning() {
    long id = createScheduledNewsletter("schedule-writer-7");
    long campaignId = newsletterScheduleWriter.claimRun(id, FRIDAY, FRIDAY, NEXT_FRIDAY, 9, "secret", DATE, 1);
    assertEquals(1, newsletterCampaignWriter.claim(campaignId, 3, STALE));
    restartTransaction();
    NewsletterCampaignItem item = new NewsletterCampaignItem(0, "news", "7", CampaignItemAccess.ALL_USERS, 0, false);

    assertTrue(newsletterCampaignWriter.holdCampaign(campaignId, 1, 0, EMAIL, List.of(), List.of(item), List.of(), NewsletterContentWarning.NOTHING_NEW).written());
    restartTransaction();

    NewsletterCampaignEntity campaign = newsletterCampaignDAO.findById(campaignId).orElseThrow();
    assertEquals(CampaignStatus.WAITING, campaign.getStatus());
    assertEquals(NewsletterContentWarning.NOTHING_NEW, campaign.getContentWarning());
    assertEquals("This week", campaign.getEmailSubject());
    assertEquals("<p>Hello</p>", campaign.getEmailHtml());
    assertNull(campaign.getClaimDate());
    assertEquals(0, campaign.getAttempts());
    assertNull(campaign.getSentDate());
    assertEquals(1, newsletterCampaignItemDAO.findAll().stream().filter(row -> row.getCampaignId() == campaignId).count());
    // Frozen once: a second attempt of the same claim writes nothing
    assertTrue(!newsletterCampaignWriter.holdCampaign(campaignId, 1, 0, EMAIL, List.of(), List.of(item), List.of(), null).written());
    restartTransaction();
    assertEquals(1, newsletterCampaignItemDAO.findAll().stream().filter(row -> row.getCampaignId() == campaignId).count());

    // A campaign that is sent leaves the same preparation as Sending
    long sentId = newsletterScheduleWriter.claimRun(id, NEXT_FRIDAY, NEXT_FRIDAY, NEXT_FRIDAY.plusSeconds(7 * 86400L), 9, "secret", DATE, 2);
    newsletterCampaignWriter.claim(sentId, 3, STALE);
    restartTransaction();
    assertTrue(newsletterCampaignWriter.startCampaign(sentId, 1, 0, EMAIL, List.of(), List.of(item), List.of(), NewsletterContentWarning.NO_SELECTION).written());
    restartTransaction();
    assertEquals(CampaignStatus.SENDING, newsletterCampaignDAO.findById(sentId).orElseThrow().getStatus());
    assertEquals(NewsletterContentWarning.NO_SELECTION, newsletterCampaignDAO.findById(sentId).orElseThrow().getContentWarning());

    long plainId = newsletterScheduleWriter.claimRun(id, NEXT_FRIDAY.plusSeconds(7 * 86400L), NEXT_FRIDAY.plusSeconds(7 * 86400L), NEXT_FRIDAY.plusSeconds(14 * 86400L), 9, "secret", DATE, 3);
    newsletterCampaignWriter.claim(plainId, 3, STALE);
    restartTransaction();
    assertTrue(newsletterCampaignWriter.startCampaign(plainId, 1, 0, EMAIL, List.of(), List.of(item), List.of(), null).written());
    restartTransaction();
    assertNull(newsletterCampaignDAO.findById(plainId).orElseThrow().getContentWarning());
  }

  /**
   * The freezing statement writes the warning it is given over the one an
   * earlier composition left, none included. The rows a composition writes
   * beside it are not written twice here: a campaign composed again replaces
   * them with EXO-94776, which composes one again.
   */
  @Test
  public void testACampaignFrozenAgainKeepsTheWarningOfItsLastFreezingAlone() {
    long id = createScheduledNewsletter("schedule-writer-warning");
    long campaignId = newsletterScheduleWriter.claimRun(id, FRIDAY, FRIDAY, NEXT_FRIDAY, 9, "secret", DATE, 1);
    assertEquals(1, newsletterCampaignWriter.claim(campaignId, 3, STALE));
    restartTransaction();
    assertTrue(newsletterCampaignWriter.holdCampaign(campaignId, 1, 0, EMAIL, List.of(), List.of(), List.of(), NewsletterContentWarning.NOTHING_NEW).written());
    restartTransaction();
    NewsletterCampaignEntity waiting = newsletterCampaignDAO.findById(campaignId).orElseThrow();
    assertEquals(NewsletterContentWarning.NOTHING_NEW, waiting.getContentWarning());
    waiting.setStatus(CampaignStatus.PREPARING);
    newsletterCampaignDAO.save(waiting);
    restartTransaction();
    assertEquals(1, newsletterCampaignWriter.claim(campaignId, 3, STALE));
    restartTransaction();

    // The same statement, with no warning and none of the rows of a campaign
    assertTrue(newsletterCampaignWriter.startSending(campaignId, 1, 0, EMAIL, List.of()).written());
    restartTransaction();

    NewsletterCampaignEntity frozenAgain = newsletterCampaignDAO.findById(campaignId).orElseThrow();
    assertEquals(CampaignStatus.SENDING, frozenAgain.getStatus());
    assertNull(frozenAgain.getContentWarning());
  }

  /**
   * A deleted newsletter sends nothing more: its campaigns being prepared or
   * waiting for an approval are cancelled in the deletion's own write, with
   * the records of their pictures, whose files the deletion names; the one
   * it sent stays
   */
  @Test
  public void testADeletedNewsletterHasItsUnsentCampaignsCancelledWithTheRecordsOfTheirPictures() {
    long id = createScheduledNewsletter("schedule-writer-14");
    long other = createScheduledNewsletter("schedule-writer-14-kept");
    long waiting = newsletterScheduleWriter.claimRun(id, FRIDAY, FRIDAY, NEXT_FRIDAY, 9, "secret", DATE, 1);
    long kept = newsletterScheduleWriter.claimRun(other, FRIDAY, FRIDAY, NEXT_FRIDAY, 9, "secret", DATE, 1);
    newsletterCampaignWriter.claim(waiting, 3, STALE);
    newsletterCampaignWriter.claim(kept, 3, STALE);
    restartTransaction();
    assertTrue(newsletterCampaignWriter.holdCampaign(waiting, 1, 0, EMAIL, List.of(51L), List.of(), List.of(), null).written());
    assertTrue(newsletterCampaignWriter.holdCampaign(kept, 1, 0, EMAIL, List.of(61L), List.of(), List.of(), null).written());
    long preparing = newsletterScheduleWriter.claimRun(id, NEXT_FRIDAY, NEXT_FRIDAY, NEXT_FRIDAY.plusSeconds(7 * 86400L), 9, "secret", DATE, 2);
    long sent = newsletterCampaignDAO.save(new NewsletterCampaignEntity(null, id, CampaignKind.CAMPAIGN, DATE, 3, "request-3", CampaignStatus.SENT, FRIDAY, FRIDAY))
                                     .getId();
    restartTransaction();

    NewsletterCampaignWrite deleted = newsletterWriter.delete(id);
    restartTransaction();

    assertTrue(deleted.written());
    assertEquals(CampaignStatus.CANCELLED, newsletterCampaignDAO.findById(waiting).orElseThrow().getStatus());
    assertEquals(CampaignStatus.CANCELLED, newsletterCampaignDAO.findById(preparing).orElseThrow().getStatus());
    assertEquals(CampaignStatus.SENT, newsletterCampaignDAO.findById(sent).orElseThrow().getStatus());
    // Another newsletter's campaign waits on
    assertEquals(CampaignStatus.WAITING, newsletterCampaignDAO.findById(kept).orElseThrow().getStatus());

    // The records of the cancelled campaign's pictures went with the deletion, which names their files
    assertEquals(List.of(51L), deleted.fileIds());
    assertTrue(!newsletterCampaignStorage.hasPicture(waiting, 51));
    assertTrue(newsletterCampaignStorage.getCancelledWithPictures(10).isEmpty());
    assertTrue(newsletterCampaignStorage.hasPicture(kept, 61));
  }

  /**
   * One write: a deletion whose campaigns can't be cancelled deletes nothing.
   * The deletion's own statement runs for real, then the cancellation fails,
   * and the newsletter is read not deleted, its campaign still waiting. A
   * deletion committed apart from its cancellation would leave the newsletter
   * deleted with a campaign that waits, which no second deletion could reach.
   */
  @Test
  public void testADeletionWhoseCampaignsCantBeCancelledDeletesNothing() {
    long id = createScheduledNewsletter("schedule-writer-15");
    long waiting = newsletterScheduleWriter.claimRun(id, FRIDAY, FRIDAY, NEXT_FRIDAY, 9, "secret", DATE, 1);
    newsletterCampaignWriter.claim(waiting, 3, STALE);
    restartTransaction();
    assertTrue(newsletterCampaignWriter.holdCampaign(waiting, 1, 0, EMAIL, List.of(), List.of(), List.of(), null).written());
    restartTransaction();
    Object realStorage = ReflectionTestUtils.getField(newsletterWriter, "newsletterCampaignStorage");
    NewsletterCampaignStorage failing = spy((NewsletterCampaignStorage) realStorage);
    doThrow(new IllegalStateException("the campaigns can't be cancelled")).when(failing).cancelUnsent(id);
    ReflectionTestUtils.setField(newsletterWriter, "newsletterCampaignStorage", failing);
    try {
      assertThrows(IllegalStateException.class, () -> newsletterWriter.delete(id));
    } finally {
      ReflectionTestUtils.setField(newsletterWriter, "newsletterCampaignStorage", realStorage);
    }
    restartTransaction();

    assertTrue(!newsletterDAO.findById(id).orElseThrow().isDeleted());
    assertEquals(CampaignStatus.WAITING, newsletterCampaignDAO.findById(waiting).orElseThrow().getStatus());
    // Deleted for good once its campaigns can be cancelled
    assertTrue(newsletterWriter.delete(id).written());
    restartTransaction();
    assertEquals(CampaignStatus.CANCELLED, newsletterCampaignDAO.findById(waiting).orElseThrow().getStatus());
  }

  private Callable<Long> claim(long newsletterId, int suffix, CountDownLatch start) {
    return () -> {
      ExoContainerContext.setCurrentContainer(getContainer());
      start.await();
      return newsletterRequestRunner.call(() -> newsletterScheduleWriter.claimRun(newsletterId,
                                                                                  FRIDAY,
                                                                                  FRIDAY,
                                                                                  NEXT_FRIDAY,
                                                                                  9,
                                                                                  "secret",
                                                                                  DATE,
                                                                                  suffix));
    };
  }

  private long countCampaigns(long newsletterId) {
    return newsletterCampaignDAO.findAll().stream().filter(campaign -> campaign.getNewsletterId() == newsletterId).count();
  }

  private long createScheduledNewsletter(String address) {
    long id = createNewsletter(address);
    restartTransaction();
    newsletterWriter.updateAndSchedule(id, write(address), WEEKLY, FRIDAY, saved -> true);
    restartTransaction();
    return id;
  }

  private static NewsletterWrite write(String name) {
    return new NewsletterWrite(name, "Weekly", NewsletterAudienceType.ALL_USERS, List.of(new NewsletterAudience(NewsletterAudienceKind.ALL_USERS, null)),
                               List.of(), List.of(), 1, false);
  }

  private long createNewsletter(String address) {
    NewsletterEntity newsletter = new NewsletterEntity();
    newsletter.setName(address);
    newsletter.setEmailSubject("Weekly");
    newsletter.setAddress(address);
    newsletter.setAudienceType(NewsletterAudienceType.ALL_USERS);
    newsletter.setCreatorId(1L);
    newsletter.setStatus(NewsletterStatus.DRAFT);
    newsletter.setCreatedDate(Instant.now());
    newsletter.setUpdatedDate(Instant.now());
    return newsletterDAO.save(newsletter).getId();
  }

}
