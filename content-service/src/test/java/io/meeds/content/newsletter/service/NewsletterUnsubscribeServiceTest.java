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
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.apache.commons.lang3.StringUtils;
import org.junit.Before;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.commons.api.notification.service.setting.UserSettingService;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.notification.channel.MailChannel;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.content.AbstractSpringConfigurationTest;
import io.meeds.content.newsletter.constant.CampaignStat;
import io.meeds.content.newsletter.constant.DeliveryRecipientType;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.dao.NewsletterUnsubscriptionDAO;
import io.meeds.content.newsletter.entity.NewsletterCampaignStatEntity;
import io.meeds.content.newsletter.entity.NewsletterEmailEntity;
import io.meeds.content.newsletter.entity.NewsletterEntity;
import io.meeds.content.newsletter.model.NewsletterDelivery;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.model.NewsletterUnsubscription;
import io.meeds.content.newsletter.plugin.NewsletterCampaignPlugin;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterDeliveryStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;
import io.meeds.content.newsletter.util.NewsletterLinkUtils;

/**
 * The Unsubscribe links on the test database: only the platform's users and
 * their settings are answered by the test.
 */
public class NewsletterUnsubscribeServiceTest extends AbstractSpringConfigurationTest {

  private static final String       SECRET             = "c2VjcmV0LW9mLWEtY2FtcGFpZ24";

  @Autowired
  private NewsletterStorage         newsletterStorage;

  @Autowired
  private NewsletterCampaignStorage newsletterCampaignStorage;

  @Autowired
  private NewsletterCampaignWriter  newsletterCampaignWriter;

  @Autowired
  private NewsletterDeliveryWriter  newsletterDeliveryWriter;

  @Autowired
  private NewsletterDeliveryStorage newsletterDeliveryStorage;

  @Autowired
  private NewsletterRequestRunner   newsletterRequestRunner;

  @Autowired
  private NewsletterWriter          newsletterWriter;

  private final UserSettingService  userSettingService = mock(UserSettingService.class);

  private final IdentityManager     identityManager    = mock(IdentityManager.class);

  private final Identity            mary               = new Identity("organization", "mary");

  private NewsletterUnsubscribeService service;

  private long                      newsletterId;

  private long                      campaignId;

  @Before
  public void setUpService() {
    service = new NewsletterUnsubscribeService();
    ReflectionTestUtils.setField(service, "newsletterStorage", newsletterStorage);
    ReflectionTestUtils.setField(service, "newsletterCampaignStorage", newsletterCampaignStorage);
    ReflectionTestUtils.setField(service, "newsletterDeliveryWriter", newsletterDeliveryWriter);
    ReflectionTestUtils.setField(service, "userSettingService", userSettingService);
    ReflectionTestUtils.setField(service, "identityManager", identityManager);
    when(identityManager.getIdentity(11L)).thenReturn(mary);
    newsletterId = createNewsletter();
    campaignId = createSending("request-1", 1);
  }

  @Test
  public void testAUserStopsTheEmailsOfEveryNewsletterAndIsCountedOnceForTheCampaign() throws Exception {
    String token = token(DeliveryRecipientType.USER, 11);

    assertEquals(new NewsletterUnsubscription("Weekly", "mary"), service.unsubscribe(token));
    assertEquals(new NewsletterUnsubscription("Weekly", "mary"), service.unsubscribe(token));

    // Turned on again in between, the setting is turned off again
    verify(userSettingService, times(2)).disableChannelPlugin("mary", MailChannel.ID, NewsletterCampaignPlugin.ID);
    assertEquals(1, getUnsubscribed(campaignId));
    long other = createSending("request-2", 2);
    service.unsubscribe(token(other, DeliveryRecipientType.USER, 11));
    assertEquals(1, getUnsubscribed(campaignId));
    assertEquals(1, getUnsubscribed(other));
  }

  @Test
  public void testAnAddressLeavesItsNewsletterAloneAndKeepsItsRow() throws Exception {
    long emailId = createEmail("ext@example.com");
    long otherId = createEmail("other@example.com");

    assertEquals(new NewsletterUnsubscription("Weekly", null), service.unsubscribe(token(DeliveryRecipientType.EMAIL, emailId)));
    restartTransaction();

    assertTrue(newsletterEmailDAO.findById(emailId).orElseThrow().isUnsubscribed());
    assertNull(newsletterStorage.getSubscribedAddress(emailId));
    assertEquals("other@example.com", newsletterStorage.getSubscribedAddress(otherId));
    assertEquals(1, getUnsubscribed(campaignId));
    verify(userSettingService, never()).disableChannelPlugin(any(), any(), any());
  }

  /** Added again, the address has another id: telling it is unsubscribed would be wrong */
  @Test
  public void testAnAddressTakenOutSinceIsNotToldItIsUnsubscribed() {
    long emailId = createEmail("ext@example.com");
    String token = token(DeliveryRecipientType.EMAIL, emailId);
    newsletterEmailDAO.deleteById(emailId);
    restartTransaction();
    long addedAgain = createEmail("ext@example.com");

    assertThrows(ObjectNotFoundException.class, () -> service.getUnsubscription(token));
    assertThrows(ObjectNotFoundException.class, () -> service.unsubscribe(token));
    // Taken out between the page's check and the write
    assertFalse(newsletterDeliveryWriter.unsubscribe(campaignId, DeliveryRecipientType.EMAIL, emailId));

    assertEquals(0, getUnsubscribed(campaignId));
    assertEquals(0, newsletterUnsubscriptionDAO.count());
    assertFalse(newsletterEmailDAO.findById(addedAgain).orElseThrow().isUnsubscribed());
  }

  /** What a mail scanner does with the links of an email */
  @Test
  public void testOpeningTheLinkChangesNothing() throws Exception {
    long emailId = createEmail("ext@example.com");

    service.getUnsubscription(token(DeliveryRecipientType.EMAIL, emailId));
    service.getUnsubscription(token(DeliveryRecipientType.USER, 11));
    restartTransaction();

    assertFalse(newsletterEmailDAO.findById(emailId).orElseThrow().isUnsubscribed());
    assertEquals(0, getUnsubscribed(campaignId));
    verify(userSettingService, never()).disableChannelPlugin(any(), any(), any());
  }

  @Test
  public void testTheLinkOutlivesThePurgeOfTheDeliveriesAndTheDeletionOfTheNewsletter() throws Exception {
    newsletterDeliveryWriter.deleteDeliveries(campaignId);
    newsletterWriter.delete(newsletterId, false);
    restartTransaction();

    service.unsubscribe(token(DeliveryRecipientType.USER, 11));

    assertEquals(1, getUnsubscribed(campaignId));
  }

  @Test
  public void testOnlyALinkTheCampaignMadeForThatIsAccepted() {
    long emailId = createEmail("ext@example.com");
    long other = createSending("request-2", 2);
    String token = token(DeliveryRecipientType.EMAIL, emailId);
    String signature = StringUtils.substringAfter(token, ".");
    String payload = campaignId + ":e:" + emailId;

    for (String refused : new String[] { null, "", "x", token + "a", "." + signature, token.replace(".", ""),
        encode(campaignId + ":u:11") + "." + signature,
        encode(other + ":e:" + emailId) + "." + signature,
        NewsletterLinkUtils.toToken("b3RoZXI", payload, NewsletterLinkUtils.UNSUBSCRIBE_PURPOSE),
        NewsletterLinkUtils.toToken(SECRET, payload, NewsletterLinkUtils.PICTURE_PURPOSE),
        NewsletterLinkUtils.toToken(SECRET, "999999:e:" + emailId, NewsletterLinkUtils.UNSUBSCRIBE_PURPOSE) }) {
      assertThrows(refused, ObjectNotFoundException.class, () -> service.unsubscribe(refused));
      assertThrows(refused, ObjectNotFoundException.class, () -> service.getUnsubscription(refused));
    }
    restartTransaction();
    assertFalse(newsletterEmailDAO.findById(emailId).orElseThrow().isUnsubscribed());

    mary.setDeleted(true);
    assertThrows(ObjectNotFoundException.class, () -> service.unsubscribe(token(DeliveryRecipientType.USER, 11)));
  }

  @Test
  public void testASettingThatCantBeStoredCountsNothingAndTheLinkWorksAgain() throws Exception {
    String token = token(DeliveryRecipientType.USER, 11);
    doThrow(new IllegalStateException("lock")).doNothing().when(userSettingService).disableChannelPlugin(any(), any(), any());

    assertThrows(IllegalStateException.class, () -> service.unsubscribe(token));
    assertEquals(0, getUnsubscribed(campaignId));

    service.unsubscribe(token);
    assertEquals(1, getUnsubscribed(campaignId));
  }

  /** The row, its count and the address's mark are written together or not at all */
  @Test
  public void testAnUnsubscriptionThatFailsMidwayWritesNothing() {
    long emailId = createEmail("ext@example.com");
    NewsletterDeliveryWriter failing = new NewsletterDeliveryWriter();
    NewsletterDeliveryStorage storage = spy(newsletterDeliveryStorage);
    doAnswer(call -> {
      call.callRealMethod();
      throw new IllegalStateException("database down");
    }).when(storage).unsubscribe(anyLong(), any(), anyLong(), any());
    ReflectionTestUtils.setField(failing, "newsletterDeliveryStorage", storage);

    assertThrows(IllegalStateException.class, () -> failing.unsubscribe(campaignId, DeliveryRecipientType.EMAIL, emailId));
    restartTransaction();

    assertEquals(0, newsletterUnsubscriptionDAO.count());
    assertEquals(0, getUnsubscribed(campaignId));
    assertFalse(newsletterEmailDAO.findById(emailId).orElseThrow().isUnsubscribed());
  }

  @Test
  public void testARefusedRecordIsMadeAgainOnce() throws Exception {
    NewsletterDeliveryWriter refusing = spy(newsletterDeliveryWriter);
    ReflectionTestUtils.setField(service, "newsletterDeliveryWriter", refusing);
    doThrow(new IllegalStateException("unique key")).doCallRealMethod().when(refusing).unsubscribe(anyLong(), any(), anyLong());

    service.unsubscribe(token(DeliveryRecipientType.USER, 11));

    verify(refusing, times(2)).unsubscribe(campaignId, DeliveryRecipientType.USER, 11);
    assertEquals(1, getUnsubscribed(campaignId));
  }

  /**
   * Its campaign is deleted between the reading of the token and the record:
   * the record is refused once and not made again, and the link answers as
   * any link of a deleted campaign
   */
  @Test
  public void testAnUnsubscriptionWhoseCampaignIsDeletedMeanwhileIsNotFound() {
    assertTrue(newsletterCampaignWriter.markSent(campaignId));
    restartTransaction();
    NewsletterDeliveryWriter crossed = spy(newsletterDeliveryWriter);
    ReflectionTestUtils.setField(service, "newsletterDeliveryWriter", crossed);
    doAnswer(call -> {
      assertTrue(newsletterCampaignWriter.deleteSent(campaignId).written());
      return call.callRealMethod();
    }).when(crossed).unsubscribe(anyLong(), any(), anyLong());

    assertThrows(ObjectNotFoundException.class, () -> service.unsubscribe(token(DeliveryRecipientType.USER, 11)));

    verify(crossed).unsubscribe(campaignId, DeliveryRecipientType.USER, 11);
  }

  /** Both calls read that nothing is recorded before either writes: the unique key refuses one, which is made again */
  @Test
  public void testAskedForTwiceAtOnceItIsCountedOnce() throws Exception {
    String token = token(DeliveryRecipientType.USER, 11);
    CyclicBarrier read = new CyclicBarrier(2);
    AtomicInteger reads = new AtomicInteger();
    NewsletterUnsubscriptionDAO racingDao = mock(NewsletterUnsubscriptionDAO.class, delegatesTo(newsletterUnsubscriptionDAO));
    doAnswer(call -> {
      boolean recorded = newsletterUnsubscriptionDAO.existsByCampaignIdAndRecipientTypeAndRecipientId(call.getArgument(0), call.getArgument(1), call.getArgument(2));
      if (reads.incrementAndGet() <= 2) {
        read.await(20, TimeUnit.SECONDS);
      }
      return recorded;
    }).when(racingDao).existsByCampaignIdAndRecipientTypeAndRecipientId(anyLong(), any(), anyLong());
    NewsletterDeliveryStorage target = AopTestUtils.getUltimateTargetObject(newsletterDeliveryStorage);
    ReflectionTestUtils.setField(target, "newsletterUnsubscriptionDAO", racingDao);
    try (ExecutorService clicks = Executors.newFixedThreadPool(2)) {
      List<Future<Object>> results = new ArrayList<>();
      for (int i = 0; i < 2; i++) {
        results.add(clicks.submit(() -> {
          ExoContainerContext.setCurrentContainer(getContainer());
          newsletterRequestRunner.call(() -> service.unsubscribe(token));
          return null;
        }));
      }
      for (Future<Object> result : results) {
        result.get(30, TimeUnit.SECONDS);
      }
    } finally {
      ReflectionTestUtils.setField(target, "newsletterUnsubscriptionDAO", newsletterUnsubscriptionDAO);
    }

    assertEquals("One of the two is made again", 3, reads.get());
    assertEquals(1, getUnsubscribed(campaignId));
    assertEquals(1, newsletterUnsubscriptionDAO.count());
  }

  /** Sent before its counter existed */
  @Test
  public void testACampaignWithNoCounterGetsOne() throws Exception {
    newsletterCampaignStatDAO.deleteAll(newsletterCampaignStatDAO.findByCampaignIdOrderByIdAsc(campaignId)
                                                                 .stream()
                                                                 .filter(stat -> stat.getStatKey() == CampaignStat.UNSUBSCRIBED)
                                                                 .toList());
    restartTransaction();

    service.unsubscribe(token(DeliveryRecipientType.USER, 11));

    assertEquals(1, getUnsubscribed(campaignId));
  }

  private String token(DeliveryRecipientType type, long recipientId) {
    return token(campaignId, type, recipientId);
  }

  private static String token(long campaignId, DeliveryRecipientType type, long recipientId) {
    return StringUtils.removeStart(NewsletterUnsubscribeService.getPath(new NewsletterDelivery(5, campaignId, type, recipientId), SECRET),
                                   NewsletterLinkUtils.UNSUBSCRIBE_PATH);
  }

  private static String encode(String payload) {
    return NewsletterLinkUtils.encode(payload.getBytes());
  }

  private long getUnsubscribed(long id) {
    restartTransaction();
    return newsletterCampaignStatDAO.findByCampaignIdOrderByIdAsc(id)
                                    .stream()
                                    .filter(stat -> stat.getStatKey() == CampaignStat.UNSUBSCRIBED)
                                    .mapToLong(NewsletterCampaignStatEntity::getStatValue)
                                    .sum();
  }

  private long createEmail(String address) {
    long id = newsletterEmailDAO.save(new NewsletterEmailEntity(null, newsletterId, address, address, false)).getId();
    restartTransaction();
    return id;
  }

  private long createNewsletter() {
    NewsletterEntity newsletter = new NewsletterEntity();
    newsletter.setName("Weekly");
    newsletter.setEmailSubject("Weekly");
    newsletter.setAddress("unsubscribe-weekly");
    newsletter.setAudienceType(NewsletterAudienceType.SPACES);
    newsletter.setCreatorId(1L);
    newsletter.setStatus(NewsletterStatus.DRAFT);
    newsletter.setCreatedDate(Instant.now());
    newsletter.setUpdatedDate(Instant.now());
    return newsletterDAO.save(newsletter).getId();
  }

  private long createSending(String request, int suffix) {
    long id = newsletterCampaignWriter.createCampaign(newsletterId, request, 7, SECRET, LocalDate.of(2026, 12, 24), suffix);
    newsletterCampaignWriter.claim(id, 3, Instant.EPOCH);
    assertTrue(newsletterCampaignWriter.startCampaign(id, 1, 0, new NewsletterEmailContent("s", "<p>x</p>", "x"), List.of(), List.of(), List.of(), null).written());
    restartTransaction();
    return id;
  }

}
