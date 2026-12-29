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
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.spy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import io.meeds.content.newsletter.constant.ContentLinkReaderKind;
import io.meeds.content.newsletter.constant.DeliveryRecipientType;
import io.meeds.content.newsletter.constant.DeliveryStatus;
import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterContentWarning;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.entity.NewsletterCampaignAudienceEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignEntity;
import io.meeds.content.newsletter.entity.NewsletterDeliveryEntity;
import io.meeds.content.newsletter.entity.NewsletterEntity;
import io.meeds.content.newsletter.entity.NewsletterUnsubscriptionEntity;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterCampaignItem;
import io.meeds.content.newsletter.model.NewsletterCampaignWrite;
import io.meeds.content.newsletter.model.NewsletterContentLinkReader;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.service.NewsletterCampaignWriter;
import io.meeds.content.newsletter.service.NewsletterRequestRunner;
import io.meeds.content.newsletter.service.NewsletterWriter;

/**
 * The deletion of a sent campaign, alone or with its newsletter, on a real
 * database: each statement runs, a campaign in any other state loses nothing,
 * a write that fails midway deletes nothing, and two deletions of one
 * campaign delete it once
 */
public class NewsletterCampaignDeletionStorageTest extends AbstractSpringConfigurationTest { // NOSONAR

  private static final Instant                     NOW     = Instant.parse("2026-12-25T17:00:00Z");

  private static final LocalDate                   RUN_DAY = LocalDate.of(2026, 12, 25);

  private static final Instant                     STALE   = Instant.now().minusSeconds(720);

  private static final NewsletterEmailContent      EMAIL   = new NewsletterEmailContent("This week", "<p>First</p>", "First");

  private static final NewsletterCampaignItem      ARTICLE = new NewsletterCampaignItem(0, "news", "7", CampaignItemAccess.ALL_USERS, 0, false);

  private static final NewsletterCampaignItem      POST    = new NewsletterCampaignItem(0, "activity", "12", CampaignItemAccess.SPACE, 4, false);

  private static final NewsletterContentLinkReader MEMBERS = new NewsletterContentLinkReader("notes", "9", ContentLinkReaderKind.GROUP, "/spaces/a");

  private static final NewsletterContentLinkReader ANYONE  = new NewsletterContentLinkReader("news", "3", ContentLinkReaderKind.ADDRESS, "https://example.com/3");

  @Autowired
  private NewsletterCampaignStorage                newsletterCampaignStorage;

  @Autowired
  private NewsletterStorage                        newsletterStorage;

  @Autowired
  private NewsletterCampaignWriter                 newsletterCampaignWriter;

  @Autowired
  private NewsletterWriter                         newsletterWriter;

  @Autowired
  private NewsletterRequestRunner                  newsletterRequestRunner;

  /**
   * A sent campaign is deleted with its row and every row it owns, and its
   * pictures' files are named for the caller; another campaign of the
   * newsletter keeps all of its own. Nothing keeps its address: the next
   * campaign of that day takes it
   */
  @Test
  public void testASentCampaignIsDeletedWithAllItHolds() {
    long newsletterId = createNewsletter("deletion-1", NewsletterStatus.SCHEDULED);
    long kept = createSentCampaign(newsletterId, 1, List.of(41L));
    long id = createSentCampaign(newsletterId, 2, List.of(51L, 52L));
    Map<String, Long> keptRows = rows(kept);
    assertTrue(rows(id).toString(), rows(id).values().stream().allMatch(count -> count > 0));
    assertEquals(3, newsletterCampaignStorage.getNextSuffix(newsletterId, RUN_DAY));

    NewsletterCampaignWrite deleted = newsletterCampaignWriter.deleteSent(id);
    restartTransaction();

    assertTrue(deleted.written());
    assertEquals(List.of(51L, 52L), deleted.fileIds());
    assertFalse(newsletterCampaignDAO.existsById(id));
    assertTrue(rows(id).toString(), rows(id).values().stream().allMatch(count -> count == 0));
    assertNull(newsletterCampaignStorage.getLinksSecret(id));
    assertFalse(newsletterCampaignStorage.hasPicture(id, 51));
    assertEquals(Map.of(newsletterId, 1L), newsletterStorage.countSentCampaigns(List.of(newsletterId)));
    assertEquals(kept, newsletterStorage.getLastSentCampaigns(List.of(newsletterId)).get(newsletterId).id());
    assertEquals(2, newsletterCampaignStorage.getNextSuffix(newsletterId, RUN_DAY));

    assertEquals(CampaignStatus.SENT, newsletterCampaignDAO.findById(kept).orElseThrow().getStatus());
    assertEquals(keptRows, rows(kept));
    assertEquals("secret", newsletterCampaignStorage.getLinksSecret(kept));

    // Deleted once
    assertEquals(NewsletterCampaignWrite.REFUSED, newsletterCampaignWriter.deleteSent(id));
  }

  /** A campaign that is not sent, a test and an unknown one lose nothing: not a row, nor the secret its links are signed with */
  @Test
  public void testOnlyASentCampaignIsDeleted() {
    long newsletterId = createNewsletter("deletion-2", NewsletterStatus.SCHEDULED);
    long waiting = createWaitingCampaign(newsletterId, 1, List.of(51L));
    long sending = createSendingCampaign(newsletterId, 2, List.of(52L));
    Map<Long, CampaignStatus> others = new LinkedHashMap<>();
    others.put(waiting, CampaignStatus.WAITING);
    others.put(sending, CampaignStatus.SENDING);
    int suffix = 3;
    for (CampaignStatus status : List.of(CampaignStatus.PREPARING, CampaignStatus.CANCELLED, CampaignStatus.SKIPPED)) {
      others.put(createCampaign(newsletterId, CampaignKind.CAMPAIGN, suffix++, status), status);
    }
    long test = createCampaign(newsletterId, CampaignKind.TEST, suffix, CampaignStatus.SENT);
    others.put(test, CampaignStatus.SENT);
    Map<String, Long> waitingRows = rows(waiting);
    Map<String, Long> sendingRows = rows(sending);

    for (long other : others.keySet()) {
      assertEquals(others.get(other).name(), NewsletterCampaignWrite.REFUSED, newsletterCampaignWriter.deleteSent(other));
    }
    assertEquals(NewsletterCampaignWrite.REFUSED, newsletterCampaignWriter.deleteSent(test + 1000));
    restartTransaction();

    for (Map.Entry<Long, CampaignStatus> other : others.entrySet()) {
      NewsletterCampaignEntity stored = newsletterCampaignDAO.findById(other.getKey()).orElseThrow();
      assertEquals(other.getValue(), stored.getStatus());
      assertEquals(other.getValue().name(), "secret", stored.getSecret());
    }
    assertEquals(waitingRows, rows(waiting));
    assertEquals(sendingRows, rows(sending));
  }

  /**
   * One write: the campaign is taken and the records of its pictures are
   * deleted for real, then a later deletion fails, and the campaign is read
   * sent still, with its secret and all its rows
   */
  @Test
  public void testADeletionThatFailsMidwayDeletesNothing() {
    long id = createSentCampaign(createNewsletter("deletion-3", NewsletterStatus.SCHEDULED), 1, List.of(51L));
    Map<String, Long> rows = rows(id);

    failingAtTheCampaignRows(List.of(id), () -> assertThrows(IllegalStateException.class, () -> newsletterCampaignWriter.deleteSent(id)));
    restartTransaction();

    NewsletterCampaignEntity campaign = newsletterCampaignDAO.findById(id).orElseThrow();
    assertEquals(CampaignStatus.SENT, campaign.getStatus());
    assertEquals("secret", campaign.getSecret());
    assertEquals(rows, rows(id));
    assertEquals(List.of(51L), newsletterCampaignFileDAO.findFileIds(id));
  }

  /**
   * A newsletter deleted with the campaigns it has sent: those are deleted
   * with their rows, the one that waits is cancelled, and the one still being
   * sent is kept with all it holds, as another newsletter's are. The files
   * named are those of the cancelled and of the deleted campaigns
   */
  @Test
  public void testANewsletterDeletedWithItsSentCampaignsKeepsTheOneBeingSent() {
    long newsletterId = createNewsletter("deletion-4", NewsletterStatus.SCHEDULED);
    long first = createSentCampaign(newsletterId, 1, List.of(51L));
    long second = createSentCampaign(newsletterId, 2, List.of(52L));
    long sending = createSendingCampaign(newsletterId, 3, List.of(53L));
    long waiting = createWaitingCampaign(newsletterId, 4, List.of(54L));
    long other = createSentCampaign(createNewsletter("deletion-4-other", NewsletterStatus.SCHEDULED), 1, List.of(61L));
    Map<String, Long> sendingRows = rows(sending);
    Map<String, Long> otherRows = rows(other);

    NewsletterCampaignWrite deleted = newsletterWriter.delete(newsletterId, true);
    restartTransaction();

    assertTrue(deleted.written());
    assertEquals(List.of(54L, 51L, 52L), deleted.fileIds());
    assertTrue(newsletterDAO.findById(newsletterId).orElseThrow().isDeleted());
    assertFalse(newsletterCampaignDAO.existsById(first));
    assertFalse(newsletterCampaignDAO.existsById(second));
    assertTrue(rows(first).values().stream().allMatch(count -> count == 0));
    assertTrue(rows(second).values().stream().allMatch(count -> count == 0));
    assertEquals(CampaignStatus.CANCELLED, newsletterCampaignDAO.findById(waiting).orElseThrow().getStatus());
    assertEquals(CampaignStatus.SENDING, newsletterCampaignDAO.findById(sending).orElseThrow().getStatus());
    assertEquals(sendingRows, rows(sending));
    assertEquals("secret", newsletterCampaignStorage.getLinksSecret(sending));
    assertEquals(CampaignStatus.SENT, newsletterCampaignDAO.findById(other).orElseThrow().getStatus());
    assertEquals(otherRows, rows(other));
  }

  /** Without that request, a deleted newsletter keeps the campaigns it has sent, with all they hold */
  @Test
  public void testANewsletterDeletedAloneKeepsItsSentCampaigns() {
    long newsletterId = createNewsletter("deletion-5", NewsletterStatus.SCHEDULED);
    long sent = createSentCampaign(newsletterId, 1, List.of(51L));
    long waiting = createWaitingCampaign(newsletterId, 2, List.of(54L));
    Map<String, Long> rows = rows(sent);

    NewsletterCampaignWrite deleted = newsletterWriter.delete(newsletterId, false);
    restartTransaction();

    assertEquals(NewsletterCampaignWrite.of(List.of(54L)), deleted);
    assertEquals(CampaignStatus.SENT, newsletterCampaignDAO.findById(sent).orElseThrow().getStatus());
    assertEquals(rows, rows(sent));
    assertEquals("secret", newsletterCampaignStorage.getLinksSecret(sent));
    assertEquals(CampaignStatus.CANCELLED, newsletterCampaignDAO.findById(waiting).orElseThrow().getStatus());
  }

  /**
   * One write: the newsletter is marked, its waiting campaign cancelled, its
   * sent campaigns taken and the records of their pictures deleted for real,
   * then a later deletion fails, and the newsletter is read as it was, with
   * every campaign
   */
  @Test
  public void testANewsletterDeletionThatFailsAtACampaignDeletesNothing() {
    long newsletterId = createNewsletter("deletion-6", NewsletterStatus.SCHEDULED);
    long first = createSentCampaign(newsletterId, 1, List.of(51L));
    long second = createSentCampaign(newsletterId, 2, List.of(52L));
    long waiting = createWaitingCampaign(newsletterId, 3, List.of(54L));
    Map<String, Long> firstRows = rows(first);

    failingAtTheCampaignRows(List.of(first, second), () -> assertThrows(IllegalStateException.class, () -> newsletterWriter.delete(newsletterId, true)));
    restartTransaction();

    assertFalse(newsletterDAO.findById(newsletterId).orElseThrow().isDeleted());
    assertEquals(CampaignStatus.SENT, newsletterCampaignDAO.findById(first).orElseThrow().getStatus());
    assertEquals(firstRows, rows(first));
    assertEquals("secret", newsletterCampaignStorage.getLinksSecret(first));
    assertEquals(CampaignStatus.SENT, newsletterCampaignDAO.findById(second).orElseThrow().getStatus());
    assertEquals(List.of(52L), newsletterCampaignFileDAO.findFileIds(second));
    assertEquals(CampaignStatus.WAITING, newsletterCampaignDAO.findById(waiting).orElseThrow().getStatus());
    assertEquals(List.of(54L), newsletterCampaignFileDAO.findFileIds(waiting));
  }

  /** A draft sent once is not listed under Drafts while its campaign exists, and is again once that campaign is deleted */
  @Test
  public void testADraftWhoseOnlyCampaignIsDeletedIsListedAgain() {
    long newsletterId = createNewsletter("deletion-7", NewsletterStatus.DRAFT);
    long id = createSentCampaign(newsletterId, 1, List.of());
    assertFalse(drafts().contains(newsletterId));

    assertTrue(newsletterCampaignWriter.deleteSent(id).written());
    restartTransaction();

    assertTrue(drafts().contains(newsletterId));
    assertEquals(Map.of(), newsletterStorage.countSentCampaigns(List.of(newsletterId)));
  }

  /**
   * A deletion is held once it has taken the campaign and before it commits;
   * a second one is started then, in a transaction of its own, and the first
   * released: the campaign is deleted once, and its files named once
   */
  @Test
  public void testTwoDeletionsOfOneCampaignDeleteItOnce() throws Exception {
    long id = createSentCampaign(createNewsletter("deletion-8", NewsletterStatus.SCHEDULED), 1, List.of(51L));
    CountDownLatch firstWrote = new CountDownLatch(1);
    CountDownLatch secondStarted = new CountDownLatch(1);

    heldAtTheCampaignRows(id, firstWrote, secondStarted, () -> {
      try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
        Future<NewsletterCampaignWrite> first = executor.submit(onItsOwnThread(() -> newsletterCampaignWriter.deleteSent(id)));
        Future<NewsletterCampaignWrite> second = executor.submit(onItsOwnThread(() -> {
          assertTrue(firstWrote.await(30, TimeUnit.SECONDS));
          secondStarted.countDown();
          return newsletterCampaignWriter.deleteSent(id);
        }));
        assertEquals(NewsletterCampaignWrite.of(List.of(51L)), first.get(60, TimeUnit.SECONDS));
        assertEquals(NewsletterCampaignWrite.REFUSED, second.get(60, TimeUnit.SECONDS));
      }
      return null;
    });
    restartTransaction();

    assertFalse(newsletterCampaignDAO.existsById(id));
    assertTrue(rows(id).values().stream().allMatch(count -> count == 0));
  }

  /**
   * A campaign's deletion is held the same way while its newsletter is
   * deleted with the campaigns it has sent: the newsletter is deleted with
   * its other campaign, and the held campaign's files are named by its own
   * deletion only
   */
  @Test
  public void testACampaignDeletedWhileItsNewsletterIsDeletedIsDeletedOnce() throws Exception {
    long newsletterId = createNewsletter("deletion-9", NewsletterStatus.SCHEDULED);
    long id = createSentCampaign(newsletterId, 1, List.of(51L));
    long other = createSentCampaign(newsletterId, 2, List.of(52L));
    CountDownLatch firstWrote = new CountDownLatch(1);
    CountDownLatch secondStarted = new CountDownLatch(1);

    heldAtTheCampaignRows(id, firstWrote, secondStarted, () -> {
      try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
        Future<NewsletterCampaignWrite> campaign = executor.submit(onItsOwnThread(() -> newsletterCampaignWriter.deleteSent(id)));
        Future<NewsletterCampaignWrite> newsletter = executor.submit(onItsOwnThread(() -> {
          assertTrue(firstWrote.await(30, TimeUnit.SECONDS));
          secondStarted.countDown();
          return newsletterWriter.delete(newsletterId, true);
        }));
        assertEquals(NewsletterCampaignWrite.of(List.of(51L)), campaign.get(60, TimeUnit.SECONDS));
        assertEquals(NewsletterCampaignWrite.of(List.of(52L)), newsletter.get(60, TimeUnit.SECONDS));
      }
      return null;
    });
    restartTransaction();

    assertTrue(newsletterDAO.findById(newsletterId).orElseThrow().isDeleted());
    assertFalse(newsletterCampaignDAO.existsById(id));
    assertFalse(newsletterCampaignDAO.existsById(other));
  }

  /** How many rows of each table a campaign owns */
  private Map<String, Long> rows(long campaignId) {
    restartTransaction();
    Map<String, Long> rows = new LinkedHashMap<>();
    rows.put("files", newsletterCampaignFileDAO.findAll().stream().filter(row -> row.getCampaignId() == campaignId).count());
    rows.put("audience", newsletterCampaignAudienceDAO.findAll().stream().filter(row -> row.getCampaignId() == campaignId).count());
    rows.put("items", newsletterCampaignItemDAO.findAll().stream().filter(row -> row.getCampaignId() == campaignId).count());
    rows.put("link readers", newsletterCampaignLinkReaderDAO.findAll().stream().filter(row -> row.getCampaignId() == campaignId).count());
    rows.put("counters", newsletterCampaignStatDAO.findAll().stream().filter(row -> row.getCampaignId() == campaignId).count());
    rows.put("unsubscriptions", newsletterUnsubscriptionDAO.findAll().stream().filter(row -> row.getCampaignId() == campaignId).count());
    rows.put("deliveries", newsletterDeliveryDAO.findAll().stream().filter(row -> row.getCampaignId() == campaignId).count());
    return rows;
  }

  private List<Long> drafts() {
    restartTransaction();
    return newsletterStorage.getNewsletters(NewsletterStatus.DRAFT, null, 0, 100).stream().map(Newsletter::id).toList();
  }

  /** Makes the deletion of what a campaign's deliveries wrote fail, inside the write that calls it */
  private void failingAtTheCampaignRows(List<Long> campaignIds, Runnable write) {
    Object realStorage = ReflectionTestUtils.getField(newsletterCampaignStorage, "newsletterDeliveryStorage");
    NewsletterDeliveryStorage failing = spy((NewsletterDeliveryStorage) realStorage);
    doThrow(new IllegalStateException("the rows can't be deleted")).when(failing).deleteCampaignRows(campaignIds);
    ReflectionTestUtils.setField(newsletterCampaignStorage, "newsletterDeliveryStorage", failing);
    try {
      write.run();
    } finally {
      ReflectionTestUtils.setField(newsletterCampaignStorage, "newsletterDeliveryStorage", realStorage);
    }
  }

  /** Holds a campaign's deletion once its first statement has taken the campaign, until a second write has started */
  private void heldAtTheCampaignRows(long campaignId, CountDownLatch firstWrote, CountDownLatch secondStarted, Callable<Void> race) throws Exception {
    Object realStorage = ReflectionTestUtils.getField(newsletterCampaignStorage, "newsletterDeliveryStorage");
    NewsletterDeliveryStorage held = spy((NewsletterDeliveryStorage) realStorage);
    doAnswer(call -> {
      firstWrote.countDown();
      assertTrue(secondStarted.await(30, TimeUnit.SECONDS));
      // The second write's statement runs, or waits for this transaction's end
      Thread.sleep(500); // NOSONAR no signal tells a statement that waits for a row from one not sent yet
      return call.callRealMethod();
    }).when(held).deleteCampaignRows(List.of(campaignId));
    ReflectionTestUtils.setField(newsletterCampaignStorage, "newsletterDeliveryStorage", held);
    try {
      race.call();
    } finally {
      ReflectionTestUtils.setField(newsletterCampaignStorage, "newsletterDeliveryStorage", realStorage);
    }
  }

  private <T> Callable<T> onItsOwnThread(Callable<T> write) {
    return () -> {
      ExoContainerContext.setCurrentContainer(getContainer());
      return newsletterRequestRunner.call(write);
    };
  }

  /** A campaign as its sending leaves it: its email, whom it was for, what it listed and counted, a delivery, an unsubscription and its pictures */
  private long createSentCampaign(long newsletterId, int suffix, List<Long> fileIds) {
    long id = createSendingCampaign(newsletterId, suffix, fileIds);
    assertTrue(newsletterCampaignWriter.markSent(id));
    restartTransaction();
    return id;
  }

  private long createSendingCampaign(long newsletterId, int suffix, List<Long> fileIds) {
    long id = createWaitingCampaign(newsletterId, suffix, fileIds);
    assertTrue(newsletterCampaignWriter.approve(id, RUN_DAY, suffix, List.of(), List.of()));
    newsletterDeliveryDAO.save(new NewsletterDeliveryEntity(null, id, DeliveryRecipientType.USER, 7L, DeliveryStatus.SENT, 1, null, null, true));
    newsletterUnsubscriptionDAO.save(new NewsletterUnsubscriptionEntity(null, id, DeliveryRecipientType.USER, 7L, NOW));
    restartTransaction();
    return id;
  }

  private long createWaitingCampaign(long newsletterId, int suffix, List<Long> fileIds) {
    long id = createCampaign(newsletterId, CampaignKind.CAMPAIGN, suffix, CampaignStatus.PREPARING);
    newsletterCampaignAudienceDAO.save(new NewsletterCampaignAudienceEntity(null, id, NewsletterAudienceKind.ALL_USERS, null));
    restartTransaction();
    assertEquals(1, newsletterCampaignWriter.claim(id, 3, STALE));
    restartTransaction();
    assertTrue(newsletterCampaignWriter.holdCampaign(id, 1, 0, EMAIL, fileIds, List.of(ARTICLE, POST), List.of(MEMBERS, ANYONE), NewsletterContentWarning.NOTHING_NEW)
                                       .written());
    restartTransaction();
    return id;
  }

  private long createCampaign(long newsletterId, CampaignKind kind, int suffix, CampaignStatus status) {
    NewsletterCampaignEntity campaign = new NewsletterCampaignEntity(null, newsletterId, kind, RUN_DAY, suffix, null, status, null, NOW);
    campaign.setSecret("secret");
    campaign.setScheduledRun(NOW);
    long id = newsletterCampaignDAO.save(campaign).getId();
    restartTransaction();
    return id;
  }

  private long createNewsletter(String address, NewsletterStatus status) {
    NewsletterEntity newsletter = new NewsletterEntity();
    newsletter.setName(address);
    newsletter.setEmailSubject("Weekly");
    newsletter.setAddress(address);
    newsletter.setAudienceType(NewsletterAudienceType.ALL_USERS);
    newsletter.setCreatorId(1L);
    newsletter.setStatus(status);
    newsletter.setCreatedDate(NOW);
    newsletter.setUpdatedDate(NOW);
    long id = newsletterDAO.save(newsletter).getId();
    restartTransaction();
    return id;
  }

}
