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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import org.exoplatform.container.ExoContainerContext;

import io.meeds.content.AbstractSpringConfigurationTest;
import io.meeds.content.activitylist.model.ActivityListItemNumbers;
import io.meeds.content.newsletter.constant.CampaignItemAccess;
import io.meeds.content.newsletter.constant.CampaignStat;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.ContentLinkReaderKind;
import io.meeds.content.newsletter.constant.DeliveryFailure;
import io.meeds.content.newsletter.constant.DeliveryRecipientType;
import io.meeds.content.newsletter.constant.DeliveryStatus;
import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.entity.NewsletterAudienceEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignStatEntity;
import io.meeds.content.newsletter.entity.NewsletterDeliveryEntity;
import io.meeds.content.newsletter.entity.NewsletterEmailEntity;
import io.meeds.content.newsletter.entity.NewsletterEntity;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterCampaignItem;
import io.meeds.content.newsletter.model.NewsletterCampaignWrite;
import io.meeds.content.newsletter.model.NewsletterContentLinkReader;
import io.meeds.content.newsletter.model.NewsletterDelivery;
import io.meeds.content.newsletter.model.NewsletterDeliveryBatch;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.model.NewsletterResolution;
import io.meeds.content.newsletter.service.NewsletterCampaignWriter;
import io.meeds.content.newsletter.service.NewsletterDeliveryWriter;
import io.meeds.content.newsletter.service.NewsletterRequestRunner;

/**
 * A campaign's recipients and their deliveries on the test database the
 * changelog created: each recipient is listed once, and each move states the
 * claim that holds the delivery.
 */
public class NewsletterDeliveryStorageTest extends AbstractSpringConfigurationTest {

  private static final NewsletterEmailContent      EMAIL = new NewsletterEmailContent("Weekly", "<p>Hello</p>", "Hello");

  private static final LocalDate                   DATE  = LocalDate.of(2026, 12, 24);

  private static final Instant                     NOW   = Instant.now().truncatedTo(ChronoUnit.SECONDS);

  private static final Instant                     STALE = NOW.minusSeconds(600);

  private static final NewsletterCampaignItem      ITEM  = new NewsletterCampaignItem(0, "news", "7", CampaignItemAccess.ALL_USERS, 0, false, new ActivityListItemNumbers(24, 8), false);

  private static final NewsletterContentLinkReader LINK  = new NewsletterContentLinkReader("notes", "9", ContentLinkReaderKind.GROUP, "/spaces/a");

  @Autowired
  private PlatformTransactionManager transactionManager;

  @Autowired
  private NewsletterCampaignStorage                newsletterCampaignStorage;

  @Autowired
  private NewsletterCampaignWriter                 newsletterCampaignWriter;

  @Autowired
  private NewsletterDeliveryStorage                newsletterDeliveryStorage;

  @Autowired
  private NewsletterDeliveryWriter                 newsletterDeliveryWriter;

  @Autowired
  private NewsletterRequestRunner                  newsletterRequestRunner;

  @Autowired
  private NewsletterStorage                        newsletterStorage;

  @Test
  public void testACampaignKeepsTheAudienceItWasAskedFor() {
    long newsletterId = createNewsletter("delivery-1");
    long id = newsletterCampaignWriter.createCampaign(newsletterId, "request-1", 7, "secret", DATE, 1);
    newsletterAudienceDAO.deleteAll();
    restartTransaction();

    assertEquals(List.of(new NewsletterAudience(NewsletterAudienceKind.SPACE, "5")), newsletterStorage.getCampaignAudience(id));
    assertEquals(DATE, newsletterStorage.getCampaign(id).campaignDate());
    assertTrue(newsletterCampaignStorage.isRequested(newsletterId, "request-1"));
  }

  @Test
  public void testEachCampaignOfADayTakesTheNextSuffix() {
    long newsletterId = createNewsletter("delivery-2");
    assertEquals(1, newsletterCampaignStorage.getNextSuffix(newsletterId, DATE));
    newsletterCampaignWriter.createTest(newsletterId, "test-1", 7, "secret", List.of("a@example.com"));
    newsletterCampaignWriter.createCampaign(newsletterId, "request-1", 7, "secret", DATE, 1);

    assertEquals(2, newsletterCampaignStorage.getNextSuffix(newsletterId, DATE));
    assertEquals(1, newsletterCampaignStorage.getNextSuffix(newsletterId, DATE.plusDays(1)));
    assertTrue(newsletterCampaignStorage.isSuffixTaken(newsletterId, DATE, 1));
    assertFalse(newsletterCampaignStorage.isSuffixTaken(newsletterId, DATE, 2));
  }

  /** Two sendings of one newsletter at once: one takes the suffix, the other is refused and stores nothing */
  @Test
  public void testTwoCampaignsAtOnceNeverShareASuffix() throws Exception {
    long newsletterId = createNewsletter("delivery-3");
    restartTransaction();
    CountDownLatch start = new CountDownLatch(1);
    try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
      Future<Boolean> first = executor.submit(createAtOnce(newsletterId, "request-1", start));
      Future<Boolean> second = executor.submit(createAtOnce(newsletterId, "request-2", start));
      start.countDown();
      assertTrue(first.get(30, TimeUnit.SECONDS) ^ second.get(30, TimeUnit.SECONDS));
    }
    restartTransaction();
    assertEquals(1, newsletterCampaignDAO.count());
    assertEquals(1, newsletterCampaignAudienceDAO.count());
  }

  @Test
  public void testACampaignIsFrozenWithWhatItsDeliveriesCheck() {
    long id = createSending("delivery-4");

    NewsletterCampaignItem item = newsletterDeliveryStorage.getItems(id).getFirst();
    assertEquals(new NewsletterCampaignItem(item.id(), "news", "7", CampaignItemAccess.ALL_USERS, 0, false, new ActivityListItemNumbers(24, 8), false), item);
    assertEquals(List.of(LINK), newsletterDeliveryStorage.getLinkReaders(id));
    assertEquals(Map.of(CampaignStat.RECEIVED, 0L, CampaignStat.FAILED, 0L, CampaignStat.SKIPPED, 0L, CampaignStat.UNSUBSCRIBED, 0L), getStats(id));
    assertEquals(EMAIL, newsletterCampaignStorage.getEmail(id));
  }

  /** A write failing midway leaves nothing: a counter the engine refuses takes the email with it */
  @Test
  public void testACampaignWhoseRowsAreRefusedIsNotFrozen() {
    long id = newsletterCampaignWriter.createCampaign(createNewsletter("delivery-5"), "request-1", 7, "secret", DATE, 1);
    newsletterCampaignWriter.claim(id, 3, STALE);
    restartTransaction();

    List<NewsletterCampaignItem> items = List.of(ITEM, ITEM);
    List<Long> pictures = List.of(51L);
    List<NewsletterContentLinkReader> readers = List.of(LINK);
    assertThrows(RuntimeException.class, () -> newsletterCampaignWriter.startCampaign(id, 1, 0, EMAIL, pictures, items, readers, null));

    restartTransaction();
    assertEquals(CampaignStatus.PREPARING, newsletterStorage.getCampaign(id).status());
    assertEquals(0, newsletterCampaignItemDAO.count());
    assertFalse(newsletterCampaignStorage.hasPicture(id, 51));
  }

  @Test
  public void testRecipientsAreListedPageByPageEachOnce() {
    long id = createSending("delivery-6");
    NewsletterResolution first = newsletterDeliveryWriter.takeResolution(NOW, STALE);
    assertEquals(new NewsletterResolution(id, first.newsletterId(), 0, "", NOW), first);
    assertNull(newsletterDeliveryWriter.takeResolution(NOW.plusSeconds(1), STALE));

    assertTrue(newsletterDeliveryWriter.addRecipients(first, "1:bob", DeliveryRecipientType.USER, List.of(11L, 12L, 11L), false));
    // The page read before that one was stored: refused, nothing is written
    assertFalse(newsletterDeliveryWriter.addRecipients(first, "1:zoe", DeliveryRecipientType.USER, List.of(13L), false));
    NewsletterResolution second = new NewsletterResolution(id, first.newsletterId(), 0, "1:bob", NOW);
    assertTrue(newsletterDeliveryWriter.addRecipients(second, "e:0", DeliveryRecipientType.USER, List.of(12L, 14L), false));
    assertTrue(newsletterDeliveryStorage.getDeliveredCampaigns(10).isEmpty());
    NewsletterResolution third = new NewsletterResolution(id, first.newsletterId(), 0, "e:0", NOW);
    assertTrue(newsletterDeliveryWriter.addRecipients(third, "e:12", DeliveryRecipientType.EMAIL, List.of(12L), true));

    restartTransaction();
    assertEquals(4, newsletterDeliveryDAO.count());
    assertEquals(Integer.valueOf(4), newsletterCampaignDAO.findById(id).orElseThrow().getRecipientsCount());
    assertNull(newsletterDeliveryWriter.takeResolution(NOW, NOW.plusSeconds(60)));
  }

  @Test
  public void testAnAddressAddedAfterTheCampaignIsForTheNextOne() {
    long newsletterId = createNewsletter("delivery-late");
    long otherId = createNewsletter("delivery-late-other");
    long first = addEmail(newsletterId, "first@example.com");
    long second = addEmail(newsletterId, "second@example.com");
    // Another newsletter's address, the last of all, bounds nothing here
    addEmail(otherId, "other@example.com");
    startSending(newsletterId, "request-1", 1);
    long late = addEmail(newsletterId, "late@example.com");

    NewsletterResolution resolution = newsletterDeliveryWriter.takeResolution(NOW, STALE);
    assertEquals(second, resolution.lastEmailId());
    assertEquals(List.of(first, second), newsletterStorage.getSubscribedEmailIds(newsletterId, 0, resolution.lastEmailId(), 10));
    assertEquals(List.of(second), newsletterStorage.getSubscribedEmailIds(newsletterId, first, resolution.lastEmailId(), 10));
    newsletterDeliveryWriter.addRecipients(resolution, "e:" + second, DeliveryRecipientType.EMAIL, List.of(first, second), true);

    startSending(newsletterId, "request-2", 2);
    NewsletterResolution next = newsletterDeliveryWriter.takeResolution(NOW, STALE);
    assertEquals(List.of(first, second, late), newsletterStorage.getSubscribedEmailIds(newsletterId, 0, next.lastEmailId(), 10));
  }

  /** Adding it again is a change of the newsletter as any other */
  @Test
  public void testAnAddressRemovedThenAddedAgainIsForTheNextCampaign() {
    long newsletterId = createNewsletter("delivery-again");
    long kept = addEmail(newsletterId, "kept@example.com");
    long removed = addEmail(newsletterId, "again@example.com");
    startSending(newsletterId, "request-1", 1);
    newsletterEmailDAO.deleteById(removed);
    restartTransaction();
    addEmail(newsletterId, "again@example.com");

    NewsletterResolution resolution = newsletterDeliveryWriter.takeResolution(NOW, STALE);
    assertEquals(List.of(kept), newsletterStorage.getSubscribedEmailIds(newsletterId, 0, resolution.lastEmailId(), 10));
  }

  @Test
  public void testACampaignAskedForWithNoAddressTakesNoneAddedLater() {
    long newsletterId = createNewsletter("delivery-none");
    startSending(newsletterId, "request-1", 1);
    addEmail(newsletterId, "late@example.com");

    NewsletterResolution resolution = newsletterDeliveryWriter.takeResolution(NOW, STALE);
    assertEquals(0, resolution.lastEmailId());
    assertTrue(newsletterStorage.getSubscribedEmailIds(newsletterId, 0, resolution.lastEmailId(), 10).isEmpty());
  }

  /** One stored before the column existed */
  @Test
  public void testACampaignStoredWithoutItsLastAddressTakesThemAll() {
    long newsletterId = createNewsletter("delivery-old");
    long id = startSending(newsletterId, "request-1", 1);
    long email = addEmail(newsletterId, "late@example.com");
    NewsletterCampaignEntity campaign = newsletterCampaignDAO.findById(id).orElseThrow();
    campaign.setLastEmailId(null);
    newsletterCampaignDAO.save(campaign);
    restartTransaction();

    NewsletterResolution resolution = newsletterDeliveryWriter.takeResolution(NOW, STALE);
    assertEquals(List.of(email), newsletterStorage.getSubscribedEmailIds(newsletterId, 0, resolution.lastEmailId(), 10));
  }

  @Test
  public void testAStoppedListingGoesOnFromWhereItWas() {
    long id = createSending("delivery-7");
    NewsletterResolution stopped = newsletterDeliveryWriter.takeResolution(STALE.minusSeconds(1), STALE);
    newsletterDeliveryWriter.addRecipients(stopped, "1:bob", DeliveryRecipientType.USER, List.of(11L), false);
    restartTransaction();

    NewsletterResolution resumed = newsletterDeliveryWriter.takeResolution(NOW, STALE);
    assertEquals("1:bob", resumed.resolvedUntil());
    // The stopped one comes back late, at the right place and under its old claim
    NewsletterResolution late = new NewsletterResolution(id, stopped.newsletterId(), 0, "1:bob", stopped.claim());
    assertFalse(newsletterDeliveryWriter.addRecipients(late, "1:zoe", DeliveryRecipientType.USER, List.of(12L), true));

    newsletterDeliveryWriter.releaseResolution(late);
    assertNull(newsletterDeliveryWriter.takeResolution(NOW, STALE));
    newsletterDeliveryWriter.releaseResolution(resumed);
    assertNotNull(newsletterDeliveryWriter.takeResolution(NOW, STALE));
  }

  /** A write failing midway leaves nothing: a recipient the engine refuses takes the page's place with it */
  @Test
  public void testAPageWhoseRecipientIsRefusedIsNotStored() {
    long id = createSending("delivery-8");
    NewsletterResolution resolution = newsletterDeliveryWriter.takeResolution(NOW, STALE);
    restartTransaction();

    List<Long> recipientIds = Arrays.asList(11L, null);
    assertThrows(RuntimeException.class,
                 () -> newsletterDeliveryWriter.addRecipients(resolution, "1:bob", DeliveryRecipientType.USER, recipientIds, true));

    restartTransaction();
    assertNull(newsletterCampaignDAO.findById(id).orElseThrow().getResolvedUntil());
    assertEquals(0, newsletterDeliveryDAO.count());
  }

  @Test
  public void testACampaignWithNoRecipientIsDelivered() {
    long id = createSending("delivery-9");
    newsletterDeliveryWriter.addRecipients(newsletterDeliveryWriter.takeResolution(NOW, STALE), "e:0", DeliveryRecipientType.EMAIL, List.of(), true);
    restartTransaction();

    assertEquals(List.of(id), newsletterDeliveryStorage.getDeliveredCampaigns(10));
    assertTrue(newsletterCampaignWriter.markSent(id));
    restartTransaction();
    assertTrue(newsletterDeliveryStorage.getDeliveredCampaigns(10).isEmpty());
  }

  @Test
  public void testOneBatchAtATimeIsTakenOldestFirst() {
    createDeliveries("delivery-10", 11, 12, 13);

    NewsletterDeliveryBatch batch = newsletterDeliveryWriter.claimBatch(2, NOW, STALE);
    assertEquals(List.of(11L, 12L), batch.deliveries().stream().map(NewsletterDelivery::recipientId).toList());
    assertTrue(newsletterDeliveryWriter.claimBatch(2, NOW.plusSeconds(1), STALE).deliveries().isEmpty());
    // Read as waiting, then taken by another node: the claim leaves them to it
    List<Long> taken = batch.deliveries().stream().map(NewsletterDelivery::id).toList();
    int claimed = new TransactionTemplate(transactionManager).execute(_ -> newsletterDeliveryDAO.claim(taken,
                                                                                                       DeliveryStatus.PENDING,
                                                                                                       DeliveryStatus.CLAIMED,
                                                                                                       NOW.plusSeconds(1)));
    assertEquals(0, claimed);

    // One being sent holds the next batch back as one claimed does
    newsletterDeliveryWriter.release(batch.deliveries().subList(1, 2), NOW);
    assertTrue(newsletterDeliveryWriter.startSending(batch.deliveries().getFirst().id(), NOW, NOW.plusSeconds(2)));
    assertTrue(newsletterDeliveryWriter.claimBatch(2, NOW.plusSeconds(3), STALE).deliveries().isEmpty());

    newsletterDeliveryWriter.markSent(batch.deliveries().getFirst(), NOW.plusSeconds(2));
    assertEquals(List.of(12L, 13L),
                 newsletterDeliveryWriter.claimBatch(5, NOW.plusSeconds(4), STALE).deliveries().stream().map(NewsletterDelivery::recipientId).toList());
  }

  @Test
  public void testADeliveryIsSentOnceAndCountedOnce() {
    long id = createDeliveries("delivery-11", 11);
    NewsletterDelivery delivery = newsletterDeliveryWriter.claimBatch(5, NOW, STALE).deliveries().getFirst();
    assertFalse(newsletterDeliveryWriter.startSending(delivery.id(), NOW.plusSeconds(1), NOW));
    assertTrue(newsletterDeliveryWriter.startSending(delivery.id(), NOW, NOW));
    assertFalse(newsletterDeliveryWriter.startSending(delivery.id(), NOW, NOW));

    newsletterDeliveryWriter.markSent(delivery, NOW.plusSeconds(9));
    assertEquals(DeliveryStatus.SENDING, getDelivery(delivery.id()).getStatus());
    newsletterDeliveryWriter.markSent(delivery, NOW);
    newsletterDeliveryWriter.markSent(delivery, NOW);

    assertEquals(DeliveryStatus.SENT, getDelivery(delivery.id()).getStatus());
    assertEquals(Long.valueOf(1), getStats(id).get(CampaignStat.RECEIVED));
    assertEquals(List.of(id), newsletterDeliveryStorage.getDeliveredCampaigns(10));
  }

  @Test
  public void testASkippedDeliveryIsCountedOnceUnderItsClaimOnly() {
    long id = createDeliveries("delivery-12", 11);
    NewsletterDelivery delivery = newsletterDeliveryWriter.claimBatch(5, NOW, STALE).deliveries().getFirst();

    newsletterDeliveryWriter.skip(delivery, NOW.plusSeconds(1));
    assertEquals(Long.valueOf(0), getStats(id).get(CampaignStat.SKIPPED));
    newsletterDeliveryWriter.skip(delivery, NOW);
    newsletterDeliveryWriter.skip(delivery, NOW);

    assertEquals(DeliveryStatus.SKIPPED, getDelivery(delivery.id()).getStatus());
    assertEquals(Long.valueOf(1), getStats(id).get(CampaignStat.SKIPPED));
  }

  @Test
  public void testADeliveryFailsOnItsLastAttempt() {
    long id = createDeliveries("delivery-13", 11);
    for (int attempt = 1; attempt <= 3; attempt++) {
      Instant claim = NOW.plusSeconds(attempt);
      NewsletterDelivery delivery = newsletterDeliveryWriter.claimBatch(5, claim, STALE).deliveries().getFirst();
      newsletterDeliveryWriter.failAttempts(List.of(delivery), DeliveryStatus.SENDING, claim, 3);
      assertEquals(DeliveryStatus.CLAIMED, getDelivery(delivery.id()).getStatus());
      newsletterDeliveryWriter.failAttempts(List.of(delivery), DeliveryStatus.CLAIMED, claim, 3);
      NewsletterDeliveryEntity stored = getDelivery(delivery.id());
      assertEquals(attempt, stored.getAttempts());
      assertEquals(attempt < 3 ? DeliveryStatus.PENDING : DeliveryStatus.FAILED, stored.getStatus());
      assertEquals(attempt < 3 ? null : DeliveryFailure.ERROR, stored.getFailure());
    }
    assertEquals(Long.valueOf(1), getStats(id).get(CampaignStat.FAILED));
    assertTrue(newsletterDeliveryWriter.claimBatch(5, NOW, STALE).deliveries().isEmpty());
  }

  @Test
  public void testAStoppedNodeGivesBackWhatItHadNotStartedAndNeverWhatItWasSending() {
    long id = createDeliveries("delivery-14", 11, 12);
    Instant old = STALE.minusSeconds(1);
    List<NewsletterDelivery> deliveries = newsletterDeliveryWriter.claimBatch(5, old, STALE.minusSeconds(600)).deliveries();
    newsletterDeliveryWriter.startSending(deliveries.getFirst().id(), old, old);

    newsletterDeliveryWriter.recover(old, 10);
    assertEquals(DeliveryStatus.SENDING, getDelivery(deliveries.getFirst().id()).getStatus());
    newsletterDeliveryWriter.recover(STALE, 10);

    NewsletterDeliveryEntity interrupted = getDelivery(deliveries.getFirst().id());
    assertEquals(DeliveryStatus.FAILED, interrupted.getStatus());
    assertEquals(DeliveryFailure.INTERRUPTED, interrupted.getFailure());
    assertEquals(DeliveryStatus.PENDING, getDelivery(deliveries.getLast().id()).getStatus());
    assertEquals(Long.valueOf(1), getStats(id).get(CampaignStat.FAILED));
    // The stopped node comes back: the delivery is no longer its own
    assertFalse(newsletterDeliveryWriter.startSending(deliveries.getLast().id(), old, NOW));
  }

  @Test
  public void testAnItemIsNarrowedNeverWidened() {
    long id = createSending("delivery-15");
    long itemId = newsletterDeliveryStorage.getItems(id).getFirst().id();

    narrow(id, new NewsletterCampaignItem(itemId, "news", "7", CampaignItemAccess.SPACE, 5, false));
    narrow(id, new NewsletterCampaignItem(itemId, "news", "7", CampaignItemAccess.ALL_USERS, 0, false));
    narrow(id, new NewsletterCampaignItem(itemId, "news", "7", CampaignItemAccess.SPACE, 6, false));
    assertEquals(new NewsletterCampaignItem(itemId, "news", "7", CampaignItemAccess.SPACE, 5, false, new ActivityListItemNumbers(24, 8), true),
                 newsletterDeliveryStorage.getItems(id).getFirst());

    narrow(id, new NewsletterCampaignItem(itemId, "news", "7", CampaignItemAccess.NO_USER, 0, false));
    newsletterDeliveryWriter.narrow(id, List.of(), List.of(itemId), List.of(LINK));
    restartTransaction();
    assertEquals(new NewsletterCampaignItem(itemId, "news", "7", CampaignItemAccess.NO_USER, 0, true, new ActivityListItemNumbers(24, 8), true),
                 newsletterDeliveryStorage.getItems(id).getFirst());
    assertTrue(newsletterDeliveryStorage.getLinkReaders(id).isEmpty());
  }

  @Test
  public void testDeliveriesAreDeletedOnceTheirCampaignIsSentForLong() {
    long id = createDeliveries("delivery-16", 11);
    Instant future = Instant.now().plusSeconds(60);
    assertTrue(newsletterDeliveryStorage.getCampaignsSentBefore(future, 10).isEmpty());
    newsletterCampaignWriter.markSent(id);
    restartTransaction();
    assertTrue(newsletterDeliveryStorage.getCampaignsSentBefore(STALE, 10).isEmpty());
    assertEquals(List.of(id), newsletterDeliveryStorage.getCampaignsSentBefore(future, 10));

    newsletterDeliveryWriter.deleteDeliveries(id);

    restartTransaction();
    assertEquals(0, newsletterDeliveryDAO.count());
    assertEquals(CampaignStat.values().length, newsletterCampaignStatDAO.count());
    assertTrue(newsletterDeliveryStorage.getCampaignsSentBefore(future, 10).isEmpty());
  }

  private void narrow(long campaignId, NewsletterCampaignItem item) {
    newsletterDeliveryWriter.narrow(campaignId, List.of(item), List.of(), List.of());
    restartTransaction();
  }

  private Callable<Boolean> createAtOnce(long newsletterId, String requestId, CountDownLatch start) {
    return () -> {
      ExoContainerContext.setCurrentContainer(getContainer());
      start.await();
      return newsletterRequestRunner.call(() -> {
        try {
          newsletterCampaignWriter.createCampaign(newsletterId, requestId, 7, "secret", DATE, 1);
          return true;
        } catch (RuntimeException _) {
          assertTrue(newsletterCampaignStorage.isSuffixTaken(newsletterId, DATE, 1));
          return false;
        }
      });
    };
  }

  private long createDeliveries(String address, long... userIds) {
    long id = createSending(address);
    newsletterDeliveryWriter.addRecipients(newsletterDeliveryWriter.takeResolution(NOW, STALE),
                                           "e:0",
                                           DeliveryRecipientType.USER,
                                           Arrays.stream(userIds).boxed().toList(),
                                           true);
    restartTransaction();
    return id;
  }

  private long createSending(String address) {
    return startSending(createNewsletter(address), "request-1", 1);
  }

  private long addEmail(long newsletterId, String address) {
    long id = newsletterEmailDAO.save(new NewsletterEmailEntity(null, newsletterId, address, address, false)).getId();
    restartTransaction();
    return id;
  }

  private long startSending(long newsletterId, String requestId, int suffix) {
    long id = newsletterCampaignWriter.createCampaign(newsletterId, requestId, 7, "secret", DATE, suffix);
    assertEquals(1, newsletterCampaignWriter.claim(id, 3, STALE));
    assertTrue(newsletterCampaignWriter.startCampaign(id, 1, 0, EMAIL, List.of(), List.of(ITEM), List.of(LINK), null).written());
    restartTransaction();
    return id;
  }

  private NewsletterDeliveryEntity getDelivery(long id) {
    restartTransaction();
    return newsletterDeliveryDAO.findById(id).orElseThrow();
  }

  private Map<CampaignStat, Long> getStats(long campaignId) {
    restartTransaction();
    return newsletterCampaignStatDAO.findByCampaignIdOrderByIdAsc(campaignId)
                                    .stream()
                                    .collect(Collectors.toMap(NewsletterCampaignStatEntity::getStatKey, NewsletterCampaignStatEntity::getStatValue));
  }

  private long createNewsletter(String address) {
    NewsletterEntity newsletter = new NewsletterEntity();
    newsletter.setName(address);
    newsletter.setEmailSubject("Weekly");
    newsletter.setAddress(address);
    newsletter.setAudienceType(NewsletterAudienceType.SPACES);
    newsletter.setCreatorId(1L);
    newsletter.setStatus(NewsletterStatus.DRAFT);
    newsletter.setCreatedDate(Instant.now());
    newsletter.setUpdatedDate(Instant.now());
    long id = newsletterDAO.save(newsletter).getId();
    newsletterAudienceDAO.save(new NewsletterAudienceEntity(null, id, NewsletterAudienceKind.SPACE, "5"));
    return id;
  }

}
