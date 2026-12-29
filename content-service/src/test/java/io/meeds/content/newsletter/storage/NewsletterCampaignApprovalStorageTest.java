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
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.spy;

import java.time.Instant;
import java.time.LocalDate;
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
import io.meeds.content.activitylist.model.ActivityListItemNumbers;
import io.meeds.content.newsletter.constant.CampaignItemAccess;
import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignSkipReason;
import io.meeds.content.newsletter.constant.CampaignStat;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.ContentLinkReaderKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterContentWarning;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.entity.NewsletterCampaignEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignFileEntity;
import io.meeds.content.newsletter.entity.NewsletterEmailEntity;
import io.meeds.content.newsletter.entity.NewsletterEntity;
import io.meeds.content.newsletter.model.NewsletterCampaignItem;
import io.meeds.content.newsletter.model.NewsletterCampaignWrite;
import io.meeds.content.newsletter.model.NewsletterContentLinkReader;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.service.NewsletterCampaignWriter;
import io.meeds.content.newsletter.service.NewsletterRequestRunner;
import io.meeds.content.newsletter.service.NewsletterWriter;

/**
 * What becomes of a campaign that waits for an approval, on the test database
 * the changelog created, each write in the transaction of the module's
 * writers: approved, it is sent; given back to its preparation, it is composed
 * again in place of what it held; cancelled, or ended because nobody can
 * approve it, it leaves the records of its pictures. Each move leaves Waiting
 * only, so that of two callers one is refused, and writes all of what it
 * writes or nothing. The tests named "midway" fail once {@code atomic = true}
 * is removed from the writer's method they call: its first statement then has
 * no transaction to run in.
 */
public class NewsletterCampaignApprovalStorageTest extends AbstractSpringConfigurationTest { // NOSONAR

  private static final Instant                     NOW       = Instant.parse("2026-12-25T17:00:00Z");

  private static final LocalDate                   RUN_DAY   = LocalDate.of(2026, 12, 25);

  private static final LocalDate                   APPROVAL  = LocalDate.of(2026, 12, 28);

  private static final Instant                     STALE     = Instant.now().minusSeconds(720);

  private static final NewsletterEmailContent      EMAIL     = new NewsletterEmailContent("This week", "<p>First</p>", "First");

  private static final NewsletterEmailContent      NEW_EMAIL = new NewsletterEmailContent("This week, again", "<p>Second</p>", "Second");

  private static final NewsletterCampaignItem      ARTICLE   = new NewsletterCampaignItem(0, "news", "7", CampaignItemAccess.ALL_USERS, 0, false);

  private static final NewsletterCampaignItem      POST      = new NewsletterCampaignItem(0, "activity", "12", CampaignItemAccess.SPACE, 4, false);

  private static final NewsletterContentLinkReader MEMBERS   = new NewsletterContentLinkReader("notes", "9", ContentLinkReaderKind.GROUP, "/spaces/a");

  private static final NewsletterContentLinkReader ANYONE    = new NewsletterContentLinkReader("news", "3", ContentLinkReaderKind.ADDRESS, "https://example.com/3");

  @Autowired
  private NewsletterCampaignStorage                newsletterCampaignStorage;

  @Autowired
  private NewsletterDeliveryStorage                newsletterDeliveryStorage;

  @Autowired
  private NewsletterStorage                        newsletterStorage;

  @Autowired
  private NewsletterCampaignWriter                 newsletterCampaignWriter;

  @Autowired
  private NewsletterWriter                         newsletterWriter;

  @Autowired
  private NewsletterRequestRunner                  newsletterRequestRunner;

  /**
   * An approval starts the sending on the day it is given, at the place it is
   * given, with the numbers read for it, and deletes only the readers a
   * content link no longer admits: no item's access is written
   */
  @Test
  public void testAnApprovedCampaignIsSentOnTheDayOfItsApprovalWithItsNumbers() {
    long id = createWaitingCampaign(createNewsletter("approval-1"), 1, List.of(51L));
    List<NewsletterCampaignItem> items = newsletterDeliveryStorage.getItems(id);
    NewsletterCampaignItem numbered = items.getFirst().withNumbers(new ActivityListItemNumbers(24, 8));

    assertTrue(newsletterCampaignWriter.approve(id, APPROVAL, 2, List.of(numbered), List.of(MEMBERS)));
    restartTransaction();

    NewsletterCampaignEntity campaign = newsletterCampaignDAO.findById(id).orElseThrow();
    assertEquals(CampaignStatus.SENDING, campaign.getStatus());
    assertEquals(APPROVAL, campaign.getCampaignDate());
    assertEquals(2, campaign.getDateSuffix());
    assertNull(campaign.getClaimDate());
    assertNull(campaign.getRecipientsCount());
    List<NewsletterCampaignItem> stored = newsletterDeliveryStorage.getItems(id);
    assertEquals(new ActivityListItemNumbers(24, 8), stored.getFirst().numbers());
    assertNull(stored.getLast().numbers());
    assertEquals(List.of(CampaignItemAccess.ALL_USERS, CampaignItemAccess.SPACE), stored.stream().map(NewsletterCampaignItem::access).toList());
    assertFalse(stored.getFirst().narrowed());
    assertEquals(List.of(ANYONE), newsletterDeliveryStorage.getLinkReaders(id));
    // Its pictures are served from now on
    assertEquals("secret", newsletterCampaignStorage.getLinksSecret(id));
    assertTrue(newsletterCampaignStorage.hasPicture(id, 51));
  }

  /** Approved once: a second approval, and one of a campaign in any other status, writes nothing */
  @Test
  public void testOnlyACampaignThatWaitsIsApproved() {
    long newsletterId = createNewsletter("approval-2");
    long id = createWaitingCampaign(newsletterId, 1, List.of());
    NewsletterCampaignItem numbered = newsletterDeliveryStorage.getItems(id).getFirst().withNumbers(new ActivityListItemNumbers(24, 8));
    assertTrue(newsletterCampaignWriter.approve(id, RUN_DAY, 1, List.of(), List.of()));

    assertFalse(newsletterCampaignWriter.approve(id, APPROVAL, 1, List.of(numbered), List.of(ANYONE)));
    restartTransaction();

    assertEquals(RUN_DAY, newsletterCampaignDAO.findById(id).orElseThrow().getCampaignDate());
    assertNull(newsletterDeliveryStorage.getItems(id).getFirst().numbers());
    assertEquals(List.of(MEMBERS, ANYONE), newsletterDeliveryStorage.getLinkReaders(id));
    int suffix = 2;
    for (CampaignStatus status : List.of(CampaignStatus.PREPARING, CampaignStatus.SENT, CampaignStatus.CANCELLED, CampaignStatus.SKIPPED)) {
      long other = createCampaign(newsletterId, suffix++, status);
      assertFalse(status.name(), newsletterCampaignWriter.approve(other, APPROVAL, suffix++, List.of(), List.of()));
      assertFalse(status.name(), newsletterCampaignWriter.prepareAgain(other));
      assertFalse(status.name(), newsletterCampaignWriter.cancel(other).written());
      assertFalse(status.name(), newsletterCampaignWriter.skipWaiting(other).written());
      restartTransaction();
      NewsletterCampaignEntity stored = newsletterCampaignDAO.findById(other).orElseThrow();
      assertEquals(status, stored.getStatus());
      assertEquals(RUN_DAY, stored.getCampaignDate());
    }
    assertFalse(newsletterCampaignWriter.approve(id + 1000, APPROVAL, 1, List.of(), List.of()));
  }

  /**
   * One write: the statement that starts the sending and the numbers run for
   * real, then a reader's deletion fails, and the campaign is read waiting
   * still, on its own day, with no number
   */
  @Test
  public void testAnApprovalThatFailsMidwayLeavesTheCampaignWaiting() {
    long id = createWaitingCampaign(createNewsletter("approval-3"), 1, List.of());
    NewsletterCampaignItem numbered = newsletterDeliveryStorage.getItems(id).getFirst().withNumbers(new ActivityListItemNumbers(24, 8));
    Object realStorage = ReflectionTestUtils.getField(newsletterCampaignStorage, "newsletterDeliveryStorage");
    NewsletterDeliveryStorage failing = spy((NewsletterDeliveryStorage) realStorage);
    doThrow(new IllegalStateException("the reader can't be deleted")).when(failing).deleteLinkReader(anyLong(), any());
    ReflectionTestUtils.setField(newsletterCampaignStorage, "newsletterDeliveryStorage", failing);
    try {
      assertThrows(IllegalStateException.class, () -> newsletterCampaignWriter.approve(id, APPROVAL, 2, List.of(numbered), List.of(MEMBERS)));
    } finally {
      ReflectionTestUtils.setField(newsletterCampaignStorage, "newsletterDeliveryStorage", realStorage);
    }
    restartTransaction();

    NewsletterCampaignEntity campaign = newsletterCampaignDAO.findById(id).orElseThrow();
    assertEquals(CampaignStatus.WAITING, campaign.getStatus());
    assertEquals(RUN_DAY, campaign.getCampaignDate());
    assertEquals(1, campaign.getDateSuffix());
    assertNull(newsletterDeliveryStorage.getItems(id).getFirst().numbers());
    assertEquals(List.of(MEMBERS, ANYONE), newsletterDeliveryStorage.getLinkReaders(id));
    // Approved for good once the reader can be deleted
    assertTrue(newsletterCampaignWriter.approve(id, APPROVAL, 2, List.of(numbered), List.of(MEMBERS)));
  }

  /**
   * The place asked for on the day of the approval was taken in between: the
   * database refuses the write and the campaign waits on, on its own day; it
   * is approved at the next place
   */
  @Test
  public void testAnApprovalAtAPlaceTakenInBetweenWritesNothing() {
    long newsletterId = createNewsletter("approval-4");
    long id = createWaitingCampaign(newsletterId, 1, List.of());
    newsletterCampaignDAO.save(new NewsletterCampaignEntity(null, newsletterId, CampaignKind.CAMPAIGN, APPROVAL, 1, "request-sent", CampaignStatus.SENT, NOW, NOW));
    restartTransaction();
    assertEquals(2, newsletterCampaignStorage.getNextSuffix(newsletterId, APPROVAL));
    assertTrue(newsletterCampaignStorage.isSuffixTaken(newsletterId, APPROVAL, 1));

    assertThrows(RuntimeException.class, () -> newsletterCampaignWriter.approve(id, APPROVAL, 1, List.of(), List.of(MEMBERS)));
    restartTransaction();

    NewsletterCampaignEntity campaign = newsletterCampaignDAO.findById(id).orElseThrow();
    assertEquals(CampaignStatus.WAITING, campaign.getStatus());
    assertEquals(RUN_DAY, campaign.getCampaignDate());
    assertEquals(List.of(MEMBERS, ANYONE), newsletterDeliveryStorage.getLinkReaders(id));

    assertTrue(newsletterCampaignWriter.approve(id, APPROVAL, 2, List.of(), List.of()));
    restartTransaction();
    assertEquals(2, newsletterCampaignDAO.findById(id).orElseThrow().getDateSuffix());
  }

  /**
   * Given back to its preparation, a campaign is taken as one never prepared,
   * with what it held; the result of its new composition replaces its email,
   * its warning, the records of its pictures, what it lists, the readers of
   * its content links and its counters, and names the files of the pictures
   * it replaced
   */
  @Test
  public void testACampaignGivenBackToItsPreparationIsComposedAgainInPlaceOfWhatItHeld() {
    long newsletterId = createNewsletter("approval-5");
    long id = createWaitingCampaign(newsletterId, 1, List.of(51L, 52L));
    long kept = createWaitingCampaign(newsletterId, 2, List.of(71L));
    NewsletterCampaignEntity spent = newsletterCampaignDAO.findById(id).orElseThrow();
    spent.setAttempts(2);
    spent.setClaimDate(NOW);
    newsletterCampaignDAO.save(spent);
    restartTransaction();

    assertTrue(newsletterCampaignWriter.prepareAgain(id));
    assertFalse(newsletterCampaignWriter.prepareAgain(id));
    restartTransaction();

    NewsletterCampaignEntity again = newsletterCampaignDAO.findById(id).orElseThrow();
    assertEquals(CampaignStatus.PREPARING, again.getStatus());
    assertNull(again.getClaimDate());
    assertEquals(0, again.getAttempts());
    assertEquals(RUN_DAY, again.getCampaignDate());
    // What its earlier composition wrote stays until the next one's result
    assertEquals(List.of(51L, 52L), newsletterCampaignFileDAO.findFileIds(id).stream().sorted().toList());
    assertEquals(2, newsletterDeliveryStorage.getItems(id).size());
    assertEquals(List.of(id), newsletterCampaignStorage.getUnprepared(CampaignKind.CAMPAIGN, 3, STALE, 10));

    assertEquals(1, newsletterCampaignWriter.claim(id, 3, STALE));
    restartTransaction();
    NewsletterCampaignWrite result = newsletterCampaignWriter.holdCampaign(id, 1, 0, NEW_EMAIL, List.of(61L), List.of(POST), List.of(ANYONE), null);
    restartTransaction();

    assertTrue(result.written());
    assertEquals(List.of(51L, 52L), result.fileIds().stream().sorted().toList());
    NewsletterCampaignEntity composed = newsletterCampaignDAO.findById(id).orElseThrow();
    assertEquals(CampaignStatus.WAITING, composed.getStatus());
    assertEquals(NEW_EMAIL, new NewsletterEmailContent(composed.getEmailSubject(), composed.getEmailHtml(), composed.getEmailText()));
    assertNull(composed.getContentWarning());
    assertEquals(List.of(61L), newsletterCampaignFileDAO.findFileIds(id));
    assertEquals(List.of("activity"), newsletterDeliveryStorage.getItems(id).stream().map(NewsletterCampaignItem::objectType).toList());
    assertEquals(List.of(ANYONE), newsletterDeliveryStorage.getLinkReaders(id));
    assertEquals(CampaignStat.values().length, newsletterCampaignStatDAO.findByCampaignIdOrderByIdAsc(id).size());
    // Another campaign keeps all it holds
    assertEquals(List.of(71L), newsletterCampaignFileDAO.findFileIds(kept));
    assertEquals(2, newsletterDeliveryStorage.getItems(kept).size());
    assertEquals(List.of(MEMBERS, ANYONE), newsletterDeliveryStorage.getLinkReaders(kept));
    assertEquals(CampaignStat.values().length, newsletterCampaignStatDAO.findByCampaignIdOrderByIdAsc(kept).size());
  }

  /** A campaign composed for the first time replaces nothing: its result names no file */
  @Test
  public void testAFirstCompositionReplacesNothing() {
    long id = createCampaign(createNewsletter("approval-6"), 1, CampaignStatus.PREPARING);
    newsletterCampaignWriter.claim(id, 3, STALE);
    restartTransaction();

    NewsletterCampaignWrite result = newsletterCampaignWriter.startCampaign(id, 1, 0, EMAIL, List.of(51L), List.of(ARTICLE), List.of(MEMBERS), null);

    assertTrue(result.written());
    assertTrue(result.fileIds().isEmpty());
    assertEquals(NewsletterCampaignWrite.REFUSED, newsletterCampaignWriter.startCampaign(id, 1, 0, EMAIL, List.of(52L), List.of(), List.of(), null));
    restartTransaction();
    assertEquals(List.of(51L), newsletterCampaignFileDAO.findFileIds(id));
  }

  /**
   * One write: the result of a new composition whose rows the database
   * refuses leaves the campaign to prepare, with every row of its earlier
   * composition
   */
  @Test
  public void testANewCompositionWhoseRowsAreRefusedKeepsTheEarlierOne() {
    long id = createWaitingCampaign(createNewsletter("approval-7"), 1, List.of(51L));
    assertTrue(newsletterCampaignWriter.prepareAgain(id));
    assertEquals(1, newsletterCampaignWriter.claim(id, 3, STALE));
    restartTransaction();
    List<NewsletterCampaignItem> twice = List.of(POST, POST);

    assertThrows(RuntimeException.class,
                 () -> newsletterCampaignWriter.holdCampaign(id, 1, 0, NEW_EMAIL, List.of(61L), twice, List.of(ANYONE), NewsletterContentWarning.NO_SELECTION));
    restartTransaction();

    NewsletterCampaignEntity campaign = newsletterCampaignDAO.findById(id).orElseThrow();
    assertEquals(CampaignStatus.PREPARING, campaign.getStatus());
    assertEquals(EMAIL.html(), campaign.getEmailHtml());
    assertEquals(NewsletterContentWarning.NOTHING_NEW, campaign.getContentWarning());
    assertEquals(List.of(51L), newsletterCampaignFileDAO.findFileIds(id));
    assertEquals(List.of("news", "activity"), newsletterDeliveryStorage.getItems(id).stream().map(NewsletterCampaignItem::objectType).toList());
    assertEquals(List.of(MEMBERS, ANYONE), newsletterDeliveryStorage.getLinkReaders(id));
    assertEquals(CampaignStat.values().length, newsletterCampaignStatDAO.findByCampaignIdOrderByIdAsc(id).size());
  }

  /**
   * A campaign given back to its preparation whose attempts are spent ends
   * with the records of the pictures its earlier composition left, whose
   * files its end names; one that held none names none
   */
  @Test
  public void testACampaignWhoseNewPreparationIsSpentLeavesThePicturesOfItsEarlierOne() {
    long newsletterId = createNewsletter("approval-8");
    long id = createWaitingCampaign(newsletterId, 1, List.of(51L, 52L));
    long kept = createWaitingCampaign(newsletterId, 2, List.of(71L));
    long plain = createCampaign(newsletterId, 3, CampaignStatus.PREPARING);
    assertTrue(newsletterCampaignWriter.prepareAgain(id));
    for (long campaignId : List.of(id, plain)) {
      assertEquals(1, newsletterCampaignWriter.claim(campaignId, 1, STALE));
      newsletterCampaignWriter.releaseClaim(campaignId, 1);
    }
    restartTransaction();

    // Attempts left: nothing is ended, nothing deleted
    assertEquals(NewsletterCampaignWrite.REFUSED, newsletterCampaignWriter.skipSpent(id, 2, STALE));
    restartTransaction();
    assertEquals(2, newsletterCampaignFileDAO.findFileIds(id).size());

    NewsletterCampaignWrite ended = newsletterCampaignWriter.skipSpent(id, 1, STALE);
    NewsletterCampaignWrite plainEnded = newsletterCampaignWriter.skipSpent(plain, 1, STALE);
    restartTransaction();

    assertTrue(ended.written());
    assertEquals(List.of(51L, 52L), ended.fileIds().stream().sorted().toList());
    assertTrue(plainEnded.written());
    assertTrue(plainEnded.fileIds().isEmpty());
    NewsletterCampaignEntity campaign = newsletterCampaignDAO.findById(id).orElseThrow();
    assertEquals(CampaignStatus.SKIPPED, campaign.getStatus());
    assertEquals(CampaignSkipReason.FAILED, campaign.getSkipReason());
    assertTrue(newsletterCampaignFileDAO.findFileIds(id).isEmpty());
    assertEquals(List.of(71L), newsletterCampaignFileDAO.findFileIds(kept));
  }

  /** One write: an end whose picture records can't be deleted leaves the campaign to prepare, with them */
  @Test
  public void testAnEndOfSpentAttemptsThatFailsMidwayEndsNothing() {
    long id = createWaitingCampaign(createNewsletter("approval-9"), 1, List.of(51L));
    assertTrue(newsletterCampaignWriter.prepareAgain(id));
    assertEquals(1, newsletterCampaignWriter.claim(id, 1, STALE));
    newsletterCampaignWriter.releaseClaim(id, 1);
    restartTransaction();

    failingAtThePictures(id, () -> assertThrows(IllegalStateException.class, () -> newsletterCampaignWriter.skipSpent(id, 1, STALE)));
    restartTransaction();

    assertEquals(CampaignStatus.PREPARING, newsletterCampaignDAO.findById(id).orElseThrow().getStatus());
    assertEquals(List.of(51L), newsletterCampaignFileDAO.findFileIds(id));
  }

  /** Cancelled once, with the records of its pictures, whose files the cancellation names */
  @Test
  public void testACancelledCampaignLeavesThePicturesItHeld() {
    long newsletterId = createNewsletter("approval-10");
    long id = createWaitingCampaign(newsletterId, 1, List.of(51L, 52L));
    long kept = createWaitingCampaign(newsletterId, 2, List.of(71L));

    NewsletterCampaignWrite cancelled = newsletterCampaignWriter.cancel(id);
    NewsletterCampaignWrite again = newsletterCampaignWriter.cancel(id);
    restartTransaction();

    assertTrue(cancelled.written());
    assertEquals(List.of(51L, 52L), cancelled.fileIds().stream().sorted().toList());
    assertEquals(NewsletterCampaignWrite.REFUSED, again);
    NewsletterCampaignEntity campaign = newsletterCampaignDAO.findById(id).orElseThrow();
    assertEquals(CampaignStatus.CANCELLED, campaign.getStatus());
    assertNull(campaign.getSkipReason());
    assertTrue(newsletterCampaignFileDAO.findFileIds(id).isEmpty());
    // Nothing of it is served, nothing of it is approved
    assertNull(newsletterCampaignStorage.getLinksSecret(id));
    assertFalse(newsletterCampaignWriter.approve(id, APPROVAL, 1, List.of(), List.of()));
    assertTrue(newsletterCampaignStorage.getCancelledWithPictures(10).isEmpty());
    assertEquals(CampaignStatus.WAITING, newsletterCampaignDAO.findById(kept).orElseThrow().getStatus());
    assertEquals(List.of(71L), newsletterCampaignFileDAO.findFileIds(kept));
  }

  /** One write: a cancellation whose picture records can't be deleted cancels nothing */
  @Test
  public void testACancellationThatFailsMidwayCancelsNothing() {
    long id = createWaitingCampaign(createNewsletter("approval-11"), 1, List.of(51L));

    failingAtThePictures(id, () -> assertThrows(IllegalStateException.class, () -> newsletterCampaignWriter.cancel(id)));
    restartTransaction();

    assertEquals(CampaignStatus.WAITING, newsletterCampaignDAO.findById(id).orElseThrow().getStatus());
    assertEquals(List.of(51L), newsletterCampaignFileDAO.findFileIds(id));
    // Cancelled for good once they can be
    assertTrue(newsletterCampaignWriter.cancel(id).written());
  }

  /** A campaign nobody can approve ends skipped as failed, once, with the records of its pictures */
  @Test
  public void testACampaignNobodyCanApproveEndsSkippedWithoutItsPictures() {
    long id = createWaitingCampaign(createNewsletter("approval-12"), 1, List.of(51L));

    NewsletterCampaignWrite skipped = newsletterCampaignWriter.skipWaiting(id);
    restartTransaction();

    assertEquals(NewsletterCampaignWrite.of(List.of(51L)), skipped);
    NewsletterCampaignEntity campaign = newsletterCampaignDAO.findById(id).orElseThrow();
    assertEquals(CampaignStatus.SKIPPED, campaign.getStatus());
    assertEquals(CampaignSkipReason.FAILED, campaign.getSkipReason());
    assertTrue(newsletterCampaignFileDAO.findFileIds(id).isEmpty());
    assertEquals(NewsletterCampaignWrite.REFUSED, newsletterCampaignWriter.skipWaiting(id));
    assertEquals(NewsletterCampaignWrite.REFUSED, newsletterCampaignWriter.cancel(id));
  }

  /** One write: an end whose picture records can't be deleted leaves the campaign waiting */
  @Test
  public void testASkipOfAWaitingCampaignThatFailsMidwaySkipsNothing() {
    long id = createWaitingCampaign(createNewsletter("approval-13"), 1, List.of(51L));

    failingAtThePictures(id, () -> assertThrows(IllegalStateException.class, () -> newsletterCampaignWriter.skipWaiting(id)));
    restartTransaction();

    NewsletterCampaignEntity campaign = newsletterCampaignDAO.findById(id).orElseThrow();
    assertEquals(CampaignStatus.WAITING, campaign.getStatus());
    assertNull(campaign.getSkipReason());
    assertEquals(List.of(51L), newsletterCampaignFileDAO.findFileIds(id));
  }

  /**
   * The approval is held once its statement has started the sending and
   * before it commits; the cancellation is started then, in a transaction of
   * its own, and the approval released: the campaign is sent, the
   * cancellation refused, and its pictures stay
   */
  @Test
  public void testACancellationRacingAnApprovalIsRefused() throws Exception {
    long id = createWaitingCampaign(createNewsletter("approval-14"), 1, List.of(51L));
    NewsletterCampaignItem numbered = newsletterDeliveryStorage.getItems(id).getFirst().withNumbers(new ActivityListItemNumbers(24, 8));
    CountDownLatch firstWrote = new CountDownLatch(1);
    CountDownLatch secondStarted = new CountDownLatch(1);
    Object realStorage = ReflectionTestUtils.getField(newsletterCampaignStorage, "newsletterDeliveryStorage");
    NewsletterDeliveryStorage held = spy((NewsletterDeliveryStorage) realStorage);
    doAnswer(call -> {
      // Reached by the approval that started the sending, in its transaction
      firstWrote.countDown();
      assertTrue(secondStarted.await(30, TimeUnit.SECONDS));
      // The cancellation's statement runs, or waits for this transaction's end
      Thread.sleep(500);
      return call.callRealMethod();
    }).when(held).setItemNumbers(any());
    ReflectionTestUtils.setField(newsletterCampaignStorage, "newsletterDeliveryStorage", held);
    try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
      Future<Boolean> approval = executor.submit(onItsOwnThread(() -> newsletterCampaignWriter.approve(id, APPROVAL, 1, List.of(numbered), List.of())));
      Future<NewsletterCampaignWrite> cancellation = executor.submit(onItsOwnThread(() -> {
        assertTrue(firstWrote.await(30, TimeUnit.SECONDS));
        secondStarted.countDown();
        return newsletterCampaignWriter.cancel(id);
      }));
      assertTrue(approval.get(60, TimeUnit.SECONDS));
      assertEquals(NewsletterCampaignWrite.REFUSED, cancellation.get(60, TimeUnit.SECONDS));
    } finally {
      ReflectionTestUtils.setField(newsletterCampaignStorage, "newsletterDeliveryStorage", realStorage);
    }
    restartTransaction();

    assertEquals(CampaignStatus.SENDING, newsletterCampaignDAO.findById(id).orElseThrow().getStatus());
    assertEquals(List.of(51L), newsletterCampaignFileDAO.findFileIds(id));
    assertEquals(new ActivityListItemNumbers(24, 8), newsletterDeliveryStorage.getItems(id).getFirst().numbers());
  }

  /**
   * The reverse: the cancellation is held once its statement has cancelled
   * the campaign and before it commits; the approval started then is
   * refused, and nothing of the campaign is sent
   */
  @Test
  public void testAnApprovalRacingACancellationIsRefused() throws Exception {
    long id = createWaitingCampaign(createNewsletter("approval-15"), 1, List.of(51L));
    NewsletterCampaignItem numbered = newsletterDeliveryStorage.getItems(id).getFirst().withNumbers(new ActivityListItemNumbers(24, 8));
    CountDownLatch firstWrote = new CountDownLatch(1);
    CountDownLatch secondStarted = new CountDownLatch(1);
    Object realStorage = ReflectionTestUtils.getField(newsletterCampaignWriter, "newsletterCampaignStorage");
    NewsletterCampaignStorage held = spy((NewsletterCampaignStorage) realStorage);
    doAnswer(call -> {
      // Reached by the cancellation that left Waiting, in its transaction
      firstWrote.countDown();
      assertTrue(secondStarted.await(30, TimeUnit.SECONDS));
      // The approval's statement runs, or waits for this transaction's end
      Thread.sleep(500);
      return call.callRealMethod();
    }).when(held).deleteFiles(id);
    ReflectionTestUtils.setField(newsletterCampaignWriter, "newsletterCampaignStorage", held);
    try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
      Future<NewsletterCampaignWrite> cancellation = executor.submit(onItsOwnThread(() -> newsletterCampaignWriter.cancel(id)));
      Future<Boolean> approval = executor.submit(onItsOwnThread(() -> {
        assertTrue(firstWrote.await(30, TimeUnit.SECONDS));
        secondStarted.countDown();
        return newsletterCampaignWriter.approve(id, APPROVAL, 1, List.of(numbered), List.of(MEMBERS));
      }));
      assertEquals(NewsletterCampaignWrite.of(List.of(51L)), cancellation.get(60, TimeUnit.SECONDS));
      assertFalse(approval.get(60, TimeUnit.SECONDS));
    } finally {
      ReflectionTestUtils.setField(newsletterCampaignWriter, "newsletterCampaignStorage", realStorage);
    }
    restartTransaction();

    NewsletterCampaignEntity campaign = newsletterCampaignDAO.findById(id).orElseThrow();
    assertEquals(CampaignStatus.CANCELLED, campaign.getStatus());
    assertEquals(RUN_DAY, campaign.getCampaignDate());
    assertNull(newsletterDeliveryStorage.getItems(id).getFirst().numbers());
    assertEquals(List.of(MEMBERS, ANYONE), newsletterDeliveryStorage.getLinkReaders(id));
  }

  /**
   * A deleted newsletter's campaigns that wait or are prepared are cancelled
   * with the records of their pictures, whose files the deletion names; what
   * another newsletter holds and what was sent stay
   */
  @Test
  public void testADeletedNewsletterLeavesThePicturesOfTheCampaignsItCancels() {
    long newsletterId = createNewsletter("approval-16");
    long other = createNewsletter("approval-16-kept");
    long waiting = createWaitingCampaign(newsletterId, 1, List.of(51L));
    long again = createWaitingCampaign(newsletterId, 2, List.of(52L));
    assertTrue(newsletterCampaignWriter.prepareAgain(again));
    long sent = createWaitingCampaign(newsletterId, 3, List.of(53L));
    assertTrue(newsletterCampaignWriter.approve(sent, RUN_DAY, 3, List.of(), List.of()));
    long kept = createWaitingCampaign(other, 1, List.of(71L));
    restartTransaction();

    NewsletterCampaignWrite deleted = newsletterWriter.delete(newsletterId);
    restartTransaction();

    assertTrue(deleted.written());
    assertEquals(List.of(51L, 52L), deleted.fileIds().stream().sorted().toList());
    assertEquals(CampaignStatus.CANCELLED, newsletterCampaignDAO.findById(waiting).orElseThrow().getStatus());
    assertEquals(CampaignStatus.CANCELLED, newsletterCampaignDAO.findById(again).orElseThrow().getStatus());
    assertTrue(newsletterCampaignFileDAO.findFileIds(waiting).isEmpty());
    assertTrue(newsletterCampaignFileDAO.findFileIds(again).isEmpty());
    assertEquals(List.of(53L), newsletterCampaignFileDAO.findFileIds(sent));
    assertEquals(List.of(71L), newsletterCampaignFileDAO.findFileIds(kept));
    assertTrue(newsletterCampaignStorage.getCancelledWithPictures(10).isEmpty());
    // Deleted once
    assertEquals(NewsletterCampaignWrite.REFUSED, newsletterWriter.delete(newsletterId));
  }

  /** The records an earlier build left a cancelled campaign are still found, and deleted by the schedule job's turn */
  @Test
  public void testTheRecordsACancelledCampaignStillHoldsAreFound() {
    long newsletterId = createNewsletter("approval-17");
    long cancelled = createCampaign(newsletterId, 1, CampaignStatus.CANCELLED);
    long waiting = createWaitingCampaign(newsletterId, 2, List.of(71L));
    newsletterCampaignFileDAO.save(new NewsletterCampaignFileEntity(null, cancelled, 0, 51L));
    restartTransaction();

    assertEquals(List.of(cancelled), newsletterCampaignStorage.getCancelledWithPictures(10));
    assertEquals(List.of(51L), newsletterCampaignWriter.deleteFiles(cancelled));
    restartTransaction();

    assertTrue(newsletterCampaignStorage.getCancelledWithPictures(10).isEmpty());
    assertEquals(List.of(71L), newsletterCampaignFileDAO.findFileIds(waiting));
  }

  /**
   * A campaign is for the addresses its newsletter held when it was stored:
   * they are counted up to the last of them, the unsubscribed ones left out
   */
  @Test
  public void testTheAddressesOfACampaignAreCountedUpToTheLastOneItWasStoredWith() {
    long newsletterId = createNewsletter("approval-18");
    long other = createNewsletter("approval-18-other");
    // Another newsletter's address, stored before the last one of this newsletter
    newsletterEmailDAO.save(new NewsletterEmailEntity(null, other, "o@example.com", "o@example.com", false));
    newsletterEmailDAO.save(new NewsletterEmailEntity(null, newsletterId, "a@example.com", "a@example.com", false));
    newsletterEmailDAO.save(new NewsletterEmailEntity(null, newsletterId, "b@example.com", "b@example.com", true));
    long last = newsletterEmailDAO.save(new NewsletterEmailEntity(null, newsletterId, "c@example.com", "c@example.com", false)).getId();
    long id = createCampaign(newsletterId, 1, CampaignStatus.WAITING);
    NewsletterCampaignEntity campaign = newsletterCampaignDAO.findById(id).orElseThrow();
    campaign.setLastEmailId(last);
    newsletterCampaignDAO.save(campaign);
    long before = createCampaign(newsletterId, 2, CampaignStatus.WAITING);
    newsletterEmailDAO.save(new NewsletterEmailEntity(null, newsletterId, "d@example.com", "d@example.com", false));
    restartTransaction();

    // What its approver is warned of is read as its preparation stored it, without its email
    assertNull(newsletterCampaignStorage.getContentWarning(id));
    assertEquals(NewsletterContentWarning.NOTHING_NEW, newsletterCampaignStorage.getContentWarning(createWaitingCampaign(newsletterId, 3, List.of())));
    assertEquals(last, newsletterCampaignStorage.getLastEmailId(id));
    assertEquals(2, newsletterStorage.countEmails(newsletterId, newsletterCampaignStorage.getLastEmailId(id)));
    // Stored before its last address was recorded: every address of now
    assertEquals(Long.MAX_VALUE, newsletterCampaignStorage.getLastEmailId(before));
    assertEquals(3, newsletterStorage.countEmails(newsletterId, Long.MAX_VALUE));
    assertEquals(0, newsletterStorage.countEmails(newsletterId, 0));
  }

  /** Makes the deletion of a campaign's picture records fail, inside the write that calls it */
  private void failingAtThePictures(long campaignId, Runnable write) {
    Object realStorage = ReflectionTestUtils.getField(newsletterCampaignWriter, "newsletterCampaignStorage");
    NewsletterCampaignStorage failing = spy((NewsletterCampaignStorage) realStorage);
    doThrow(new IllegalStateException("the records can't be deleted")).when(failing).deleteFiles(campaignId);
    ReflectionTestUtils.setField(newsletterCampaignWriter, "newsletterCampaignStorage", failing);
    try {
      write.run();
    } finally {
      ReflectionTestUtils.setField(newsletterCampaignWriter, "newsletterCampaignStorage", realStorage);
    }
  }

  private <T> Callable<T> onItsOwnThread(Callable<T> write) {
    return () -> {
      ExoContainerContext.setCurrentContainer(getContainer());
      return newsletterRequestRunner.call(write);
    };
  }

  /** A scheduled campaign as its preparation leaves it to wait: an email, two listed contents, two readers, its counters and its pictures */
  private long createWaitingCampaign(long newsletterId, int suffix, List<Long> fileIds) {
    long id = createCampaign(newsletterId, suffix, CampaignStatus.PREPARING);
    assertEquals(1, newsletterCampaignWriter.claim(id, 3, STALE));
    restartTransaction();
    assertTrue(newsletterCampaignWriter.holdCampaign(id, 1, 0, EMAIL, fileIds, List.of(ARTICLE, POST), List.of(MEMBERS, ANYONE), NewsletterContentWarning.NOTHING_NEW)
                                       .written());
    restartTransaction();
    return id;
  }

  private long createCampaign(long newsletterId, int suffix, CampaignStatus status) {
    NewsletterCampaignEntity campaign = new NewsletterCampaignEntity(null, newsletterId, CampaignKind.CAMPAIGN, RUN_DAY, suffix, null, status, null, NOW);
    campaign.setSecret("secret");
    campaign.setScheduledRun(NOW);
    long id = newsletterCampaignDAO.save(campaign).getId();
    restartTransaction();
    return id;
  }

  private long createNewsletter(String address) {
    NewsletterEntity newsletter = new NewsletterEntity();
    newsletter.setName(address);
    newsletter.setEmailSubject("Weekly");
    newsletter.setAddress(address);
    newsletter.setAudienceType(NewsletterAudienceType.ALL_USERS);
    newsletter.setCreatorId(1L);
    newsletter.setStatus(NewsletterStatus.SCHEDULED);
    newsletter.setCreatedDate(NOW);
    newsletter.setUpdatedDate(NOW);
    long id = newsletterDAO.save(newsletter).getId();
    restartTransaction();
    return id;
  }

}
