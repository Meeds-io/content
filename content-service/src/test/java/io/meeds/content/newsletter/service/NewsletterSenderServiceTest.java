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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.container.ExoContainerContext;

import io.meeds.content.AbstractSpringConfigurationTest;
import io.meeds.content.newsletter.constant.CampaignStat;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.DeliveryRecipientType;
import io.meeds.content.newsletter.constant.DeliveryStatus;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.entity.NewsletterCampaignEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignStatEntity;
import io.meeds.content.newsletter.entity.NewsletterDeliveryEntity;
import io.meeds.content.newsletter.entity.NewsletterEntity;
import io.meeds.content.newsletter.model.NewsletterAddressedEmail;
import io.meeds.content.newsletter.model.NewsletterCampaignWrite;
import io.meeds.content.newsletter.model.NewsletterDelivery;
import io.meeds.content.newsletter.model.NewsletterDeliveryBatch;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.model.NewsletterNarrowing;
import io.meeds.content.newsletter.model.NewsletterRecipientCheck;
import io.meeds.content.newsletter.model.NewsletterRecipientPage;
import io.meeds.content.newsletter.model.NewsletterSending;
import io.meeds.content.newsletter.storage.NewsletterDeliveryStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;

/**
 * The sender on the test database, its claims and its moves being the real
 * ones: only the recipients, their checks and the mail server are answered by
 * the test.
 */
public class NewsletterSenderServiceTest extends AbstractSpringConfigurationTest {

  private static final NewsletterEmailContent EMAIL     = new NewsletterEmailContent("Weekly", "<p>Hello</p>", "Hello");

  private static final NewsletterSending      SENDING   = new NewsletterSending(List.of(), EMAIL, List.of(), List.of(), "Weekly news", "https://platform", "/newsletter/weekly/2026-12-24", "s");

  private static final NewsletterNarrowing    UNCHANGED = new NewsletterNarrowing(List.of(), List.of(), List.of());

  @Autowired
  private NewsletterStorage                   newsletterStorage;

  @Autowired
  private NewsletterDeliveryStorage           newsletterDeliveryStorage;

  @Autowired
  private NewsletterDeliveryWriter            newsletterDeliveryWriter;

  @Autowired
  private NewsletterCampaignWriter            newsletterCampaignWriter;

  @Autowired
  private NewsletterRequestRunner             newsletterRequestRunner;

  private final NewsletterRecipientReader     reader      = mock(NewsletterRecipientReader.class);

  private final NewsletterDeliveryChecker     checker     = mock(NewsletterDeliveryChecker.class);

  private final NewsletterMailSender          mailSender  = mock(NewsletterMailSender.class);

  private final NewsletterNotifier            notifier    = mock(NewsletterNotifier.class);

  private final MockEnvironment               environment = new MockEnvironment();

  private NewsletterSenderService             service;

  private long                                minute;

  @Before
  public void setUpSender() {
    service = newNode();
    when(checker.readNarrowing(anyLong())).thenReturn(UNCHANGED);
    when(checker.readSending(anyLong())).thenReturn(SENDING);
    when(checker.check(any(), any())).thenAnswer(call -> {
      long recipient = call.<NewsletterDelivery> getArgument(0).recipientId();
      return new NewsletterRecipientCheck("user" + recipient, new NewsletterAddressedEmail(EMAIL, recipient + "@example.com", null));
    });
  }

  @After
  public void stopSender() throws Exception {
    service.shutdown();
  }

  @Test
  public void testACampaignIsListedThenSentBatchByBatchThenEnded() throws Exception {
    environment.setProperty(NewsletterSenderService.BATCH_SIZE_PROPERTY, "2");
    long id = createSending("sender-1");
    recipients(11, 12, 13);

    run();
    assertEquals(Integer.valueOf(3), newsletterCampaignDAO.findById(id).orElseThrow().getRecipientsCount());
    verify(mailSender, never()).send(any());
    run();
    verify(mailSender, times(2)).send(any());
    assertEquals(CampaignStatus.SENDING, newsletterStorage.getCampaign(id).status());
    run();
    restartTransaction();

    for (int recipient : List.of(11, 12, 13)) {
      verify(mailSender, times(1)).send(new NewsletterAddressedEmail(EMAIL, recipient + "@example.com", null));
    }
    assertEquals(CampaignStatus.SENT, newsletterStorage.getCampaign(id).status());
    assertEquals(Map.of(CampaignStat.RECEIVED, 3L, CampaignStat.FAILED, 0L, CampaignStat.SKIPPED, 0L, CampaignStat.UNSUBSCRIBED, 0L), getStats(id));
    run();
    verify(mailSender, times(3)).send(any());
  }

  @Test
  public void testABatchHoldsUpToAHundredThousandEmails() throws Exception {
    NewsletterDeliveryWriter writer = mock(NewsletterDeliveryWriter.class);
    when(writer.claimBatch(anyInt(), any(), any())).thenReturn(new NewsletterDeliveryBatch(Instant.now(), List.of()));
    ReflectionTestUtils.setField(service, "newsletterDeliveryWriter", writer);

    environment.setProperty(NewsletterSenderService.BATCH_SIZE_PROPERTY, "100000");
    service.runScheduled();
    verify(writer).claimBatch(eq(100000), any(), any());

    environment.setProperty(NewsletterSenderService.BATCH_SIZE_PROPERTY, "100001");
    service.runScheduled();
    verify(writer).claimBatch(eq(300), any(), any());
  }

  @Test
  public void testAnEmailIsTriedUpToAHundredThousandTimes() throws Exception {
    NewsletterDeliveryWriter writer = mock(NewsletterDeliveryWriter.class);
    ReflectionTestUtils.setField(service, "newsletterDeliveryWriter", writer);
    when(checker.readNarrowing(1)).thenThrow(new IllegalStateException("storage"));
    NewsletterDeliveryBatch batch = new NewsletterDeliveryBatch(Instant.now(),
                                                                List.of(new NewsletterDelivery(5, 1, DeliveryRecipientType.USER, 11)));

    environment.setProperty(NewsletterSenderService.MAX_ATTEMPTS_PROPERTY, "100000");
    service.send(batch);
    verify(writer).failAttempts(any(), any(), any(), eq(100000));

    environment.setProperty(NewsletterSenderService.MAX_ATTEMPTS_PROPERTY, "100001");
    service.send(batch);
    verify(writer).failAttempts(any(), any(), any(), eq(3));
  }

  @Test
  public void testEachPageIsReadUpToTheCampaignsLastAddress() throws Exception {
    long id = createSending("sender-last");
    NewsletterCampaignEntity campaign = newsletterCampaignDAO.findById(id).orElseThrow();
    campaign.setLastEmailId(42L);
    newsletterCampaignDAO.save(campaign);
    restartTransaction();
    when(reader.read(anyLong(), any(), eq(42L), eq(""), any())).thenReturn(new NewsletterRecipientPage("e:20", DeliveryRecipientType.EMAIL, List.of(20L), false));
    when(reader.read(anyLong(), any(), eq(42L), eq("e:20"), any())).thenReturn(new NewsletterRecipientPage("e:42", DeliveryRecipientType.EMAIL, List.of(42L), true));

    run();
    restartTransaction();

    assertEquals(Integer.valueOf(2), newsletterCampaignDAO.findById(id).orElseThrow().getRecipientsCount());
  }

  @Test
  public void testASkippedRecipientGetsNothingAndTheCampaignEnds() throws Exception {
    long id = createSending("sender-2");
    recipients(11, 12);
    doReturn(null).when(checker).check(org.mockito.ArgumentMatchers.argThat(delivery -> delivery != null && delivery.recipientId() == 11), any());

    run();
    run();

    verify(mailSender, times(1)).send(any());
    assertEquals(Map.of(CampaignStat.RECEIVED, 1L, CampaignStat.FAILED, 0L, CampaignStat.SKIPPED, 1L, CampaignStat.UNSUBSCRIBED, 0L), getStats(id));
    assertEquals(CampaignStatus.SENT, newsletterStorage.getCampaign(id).status());
  }

  @Test
  public void testAnAddressThatCantBeReachedIsTriedThenFailedAndKeepsTheOthersFromNothing() throws Exception {
    environment.setProperty(NewsletterSenderService.MAX_ATTEMPTS_PROPERTY, "2");
    long id = createSending("sender-3");
    recipients(11, 12);
    doThrow(new IllegalStateException("smtp")).when(mailSender).send(to("11@example.com"));

    run();
    run();
    assertEquals(CampaignStatus.SENDING, newsletterStorage.getCampaign(id).status());
    run();
    run();

    verify(mailSender, times(2)).send(to("11@example.com"));
    verify(mailSender, times(1)).send(to("12@example.com"));
    assertEquals(Map.of(CampaignStat.RECEIVED, 1L, CampaignStat.FAILED, 1L, CampaignStat.SKIPPED, 0L, CampaignStat.UNSUBSCRIBED, 0L), getStats(id));
    assertEquals(CampaignStatus.SENT, newsletterStorage.getCampaign(id).status());
  }

  /** What was stored before the turn is not enough: a read that fails sends nothing */
  @Test
  public void testContentsThatCantBeReadAgainSendNothingAndCountAnAttempt() throws Exception {
    long id = createSending("sender-4");
    recipients(11);
    when(checker.readNarrowing(id)).thenThrow(new IllegalStateException("storage")).thenReturn(UNCHANGED);

    run();
    run();
    verify(mailSender, never()).send(any());
    NewsletterDeliveryEntity delivery = newsletterDeliveryDAO.findAll().getFirst();
    assertEquals(DeliveryStatus.PENDING, delivery.getStatus());
    assertEquals(1, delivery.getAttempts());

    run();
    verify(mailSender).send(any());
  }

  @Test
  public void testACampaignWhoseNewsletterWasDeletedSkipsItsRecipients() throws Exception {
    long id = createSending("sender-5");
    recipients(11);
    when(checker.readSending(id)).thenReturn(null);

    run();
    run();

    verify(mailSender, never()).send(any());
    assertEquals(Long.valueOf(1), getStats(id).get(CampaignStat.SKIPPED));
  }

  /** The job's thread is a shared one: it never waits on the mail server, and this node takes one turn at a time */
  @Test
  public void testTheJobReturnsWhileABatchIsSentAndNoNodeTakesAnother() throws Exception {
    environment.setProperty(NewsletterSenderService.BATCH_SIZE_PROPERTY, "1");
    createSending("sender-6");
    recipients(11, 12);
    run();
    CountDownLatch sending = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    doAnswer(_ -> {
      sending.countDown();
      release.await(20, TimeUnit.SECONDS);
      return null;
    }).when(mailSender).send(to("11@example.com"));

    NewsletterSenderService otherNode = newNode();
    try {
      startRun(service);
      assertTrue(sending.await(20, TimeUnit.SECONDS));
      startRun(service);
      startRun(otherNode);
      awaitIdle(otherNode);
      verify(mailSender, never()).send(to("12@example.com"));
    } finally {
      release.countDown();
      awaitIdle(service);
      otherNode.shutdown();
    }
    run();
    verify(mailSender, times(1)).send(to("11@example.com"));
    verify(mailSender, times(1)).send(to("12@example.com"));
  }

  /** The claim ended while the batch waited: another turn holds the delivery */
  @Test
  public void testADeliveryTakenBackMeanwhileIsNotSentUnderItsOldClaim() throws Exception {
    createSending("sender-7");
    recipients(11);
    run();
    doAnswer(_ -> {
      Thread other = new Thread(() -> {
        ExoContainerContext.setCurrentContainer(getContainer());
        newsletterDeliveryWriter.recover(Instant.now().plusSeconds(3600), 10);
      });
      other.start();
      other.join();
      return new NewsletterRecipientCheck("user11", new NewsletterAddressedEmail(EMAIL, "11@example.com", null));
    }).when(checker).check(any(), any());

    run();

    verify(mailSender, never()).send(any());
    restartTransaction();
    assertEquals(DeliveryStatus.PENDING, newsletterDeliveryDAO.findAll().getFirst().getStatus());
  }

  @Test
  public void testAnEmailThatLeftAndCantBeRecordedIsNeverSentAgain() throws Exception {
    long id = createSending("sender-8");
    recipients(11);
    run();
    NewsletterDeliveryWriter failing = spy(newsletterDeliveryWriter);
    doThrow(new IllegalStateException("database down")).when(failing).markSent(any(), any());
    ReflectionTestUtils.setField(service, "newsletterDeliveryWriter", failing);

    run();
    ReflectionTestUtils.setField(service, "newsletterDeliveryWriter", newsletterDeliveryWriter);
    restartTransaction();
    assertEquals(DeliveryStatus.SENDING, newsletterDeliveryDAO.findAll().getFirst().getStatus());
    minute += 11;
    run();
    run();

    verify(mailSender, times(1)).send(any());
    assertEquals(Long.valueOf(1), getStats(id).get(CampaignStat.FAILED));
  }

  /** One that fails is left for ten minutes: the other campaigns go on */
  @Test
  public void testAListingThatFailsHoldsBackNoOtherCampaign() throws Exception {
    long failing = createSending("sender-9");
    long failingNewsletter = newsletterStorage.getCampaign(failing).newsletterId();
    long other = createSending("sender-10");
    recipients(11);
    when(reader.read(eq(failingNewsletter), any(), anyLong(), anyString(), any())).thenThrow(new IllegalStateException("organization down"));

    run();
    run();
    run();
    restartTransaction();
    assertEquals(CampaignStatus.SENT, newsletterStorage.getCampaign(other).status());
    assertNull(newsletterCampaignDAO.findById(failing).orElseThrow().getRecipientsCount());

    org.mockito.Mockito.reset(reader);
    recipients(12);
    minute += 11;
    run();
    restartTransaction();
    assertEquals(Integer.valueOf(1), newsletterCampaignDAO.findById(failing).orElseThrow().getRecipientsCount());
  }

  @Test
  public void testAListingLongerThanATurnGoesOnFromWhereItWas() throws Exception {
    long id = createSending("sender-11");
    when(reader.read(anyLong(), any(), anyLong(), eq(""), any())).thenAnswer(_ -> {
      minute += 6;
      return new NewsletterRecipientPage("0:a", DeliveryRecipientType.USER, List.of(11L), false);
    });
    when(reader.read(anyLong(), any(), anyLong(), eq("0:a"), any())).thenReturn(new NewsletterRecipientPage("e:", DeliveryRecipientType.USER, List.of(12L), true));

    run();
    restartTransaction();
    assertNull(newsletterCampaignDAO.findById(id).orElseThrow().getRecipientsCount());
    run();
    restartTransaction();
    assertEquals(Integer.valueOf(2), newsletterCampaignDAO.findById(id).orElseThrow().getRecipientsCount());
    verify(reader, times(1)).read(anyLong(), any(), anyLong(), eq(""), any());
  }

  @Test
  public void testAStoppingNodeGivesItsClaimsBackAtOnceWithNoAttemptCounted() throws Exception {
    createSending("sender-12");
    recipients(11);
    NewsletterSenderService stopped = newNode();
    startRun(stopped);
    awaitIdle(stopped);
    stopped.shutdown();

    startRun(stopped);

    assertFalse(isBusy(stopped));
    restartTransaction();
    NewsletterDeliveryEntity delivery = newsletterDeliveryDAO.findAll().getFirst();
    assertEquals(DeliveryStatus.PENDING, delivery.getStatus());
    assertEquals(0, delivery.getAttempts());
    run();
    verify(mailSender, times(1)).send(any());
  }

  /** Tried again, the email is not a second onsite notification */
  @Test
  public void testAUserIsNotifiedOnsiteOnceWhateverTheAttemptsOfTheirEmail() throws Exception {
    createSending("sender-13");
    recipients(11);
    doThrow(new IllegalStateException("smtp")).doNothing().when(mailSender).send(any());

    run();
    run();
    run();

    verify(mailSender, times(2)).send(any());
    verify(notifier, times(1)).notifyCampaign("user11", "Weekly news", "/newsletter/weekly/2026-12-24");
  }

  @Test
  public void testAUserWhoGetsNoEmailIsNotifiedAndSkipped() throws Exception {
    long id = createSending("sender-14");
    recipients(11);
    doReturn(new NewsletterRecipientCheck("user11", null)).when(checker).check(any(), any());

    run();
    run();

    verify(notifier).notifyCampaign(eq("user11"), any(), any());
    verify(mailSender, never()).send(any());
    assertEquals(Long.valueOf(1), getStats(id).get(CampaignStat.SKIPPED));
    assertEquals(CampaignStatus.SENT, newsletterStorage.getCampaign(id).status());
  }

  @Test
  public void testAnEmailAddressAndAFormerRecipientAreNotNotified() throws Exception {
    createSending("sender-15");
    recipients(11, 12);
    doReturn(new NewsletterRecipientCheck(null, new NewsletterAddressedEmail(EMAIL, "11@example.com", null)), (Object) null).when(checker).check(any(), any());

    run();
    run();

    verify(mailSender, times(1)).send(any());
    verify(notifier, never()).notifyCampaign(any(), any(), any());
  }

  @Test
  public void testANotificationThatFailsKeepsNoEmailFromLeaving() throws Exception {
    long id = createSending("sender-16");
    recipients(11);
    doThrow(new NoClassDefFoundError("notification")).when(notifier).notifyCampaign(any(), any(), any());

    run();
    run();

    verify(mailSender).send(to("11@example.com"));
    assertEquals(Long.valueOf(1), getStats(id).get(CampaignStat.RECEIVED));
  }

  private static NewsletterAddressedEmail to(String address) {
    return org.mockito.ArgumentMatchers.argThat(email -> email != null && address.equals(email.address()));
  }

  private NewsletterSenderService newNode() {
    NewsletterSenderService node = spy(new NewsletterSenderService());
    ReflectionTestUtils.setField(node, "newsletterStorage", newsletterStorage);
    ReflectionTestUtils.setField(node, "newsletterDeliveryStorage", newsletterDeliveryStorage);
    ReflectionTestUtils.setField(node, "newsletterDeliveryWriter", newsletterDeliveryWriter);
    ReflectionTestUtils.setField(node, "newsletterCampaignWriter", newsletterCampaignWriter);
    ReflectionTestUtils.setField(node, "newsletterRequestRunner", newsletterRequestRunner);
    ReflectionTestUtils.setField(node, "newsletterRecipientReader", reader);
    ReflectionTestUtils.setField(node, "newsletterDeliveryChecker", checker);
    ReflectionTestUtils.setField(node, "newsletterMailSender", mailSender);
    ReflectionTestUtils.setField(node, "newsletterNotifier", notifier);
    ReflectionTestUtils.setField(node, "environment", environment);
    doAnswer(_ -> Instant.now().truncatedTo(ChronoUnit.SECONDS).plus(minute, ChronoUnit.MINUTES)).when(node).now();
    return node;
  }

  /** One run of the job a minute after the last, on a thread of its own as the scheduler's, then its turn's end */
  private void run() throws Exception {
    startRun(service);
    awaitIdle(service);
    restartTransaction();
  }

  private void startRun(NewsletterSenderService node) throws Exception {
    minute++;
    try (ExecutorService job = Executors.newSingleThreadExecutor()) {
      job.submit(() -> {
        ExoContainerContext.setCurrentContainer(getContainer());
        return newsletterRequestRunner.call(() -> {
          node.runScheduled();
          return null;
        });
      }).get(30, TimeUnit.SECONDS);
    }
  }

  private void awaitIdle(NewsletterSenderService node) throws InterruptedException {
    for (int i = 0; i < 1500 && isBusy(node); i++) {
      Thread.sleep(20); // NOSONAR polls the end of the turn
    }
    assertFalse("The turn did not end", isBusy(node));
  }

  private boolean isBusy(NewsletterSenderService node) {
    return ((AtomicBoolean) ReflectionTestUtils.getField(node, "busy")).get();
  }

  private void recipients(long... ids) {
    when(reader.read(anyLong(), any(), anyLong(), anyString(), any())).thenReturn(new NewsletterRecipientPage("e:",
                                                                                                   DeliveryRecipientType.USER,
                                                                                                   LongStream.of(ids).boxed().toList(),
                                                                                                   true));
  }

  private long createSending(String address) {
    NewsletterEntity newsletter = new NewsletterEntity();
    newsletter.setName(address);
    newsletter.setEmailSubject("Weekly");
    newsletter.setAddress(address);
    newsletter.setAudienceType(NewsletterAudienceType.SPACES);
    newsletter.setCreatorId(1L);
    newsletter.setStatus(NewsletterStatus.DRAFT);
    newsletter.setCreatedDate(Instant.now());
    newsletter.setUpdatedDate(Instant.now());
    long newsletterId = newsletterDAO.save(newsletter).getId();
    long id = newsletterCampaignWriter.createCampaign(newsletterId, "request-1", 7, "secret", LocalDate.of(2026, 12, 24), 1);
    newsletterCampaignWriter.claim(id, 3, Instant.EPOCH);
    assertTrue(newsletterCampaignWriter.startCampaign(id, 1, 0, EMAIL, List.of(), List.of(), List.of(), null).written());
    restartTransaction();
    return id;
  }

  private Map<CampaignStat, Long> getStats(long campaignId) {
    restartTransaction();
    return newsletterCampaignStatDAO.findByCampaignIdOrderByIdAsc(campaignId)
                                    .stream()
                                    .collect(Collectors.toMap(NewsletterCampaignStatEntity::getStatKey, NewsletterCampaignStatEntity::getStatValue));
  }

}
