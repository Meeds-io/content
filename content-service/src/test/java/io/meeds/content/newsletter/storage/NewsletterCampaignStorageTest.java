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

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import org.exoplatform.container.ExoContainerContext;

import io.meeds.content.AbstractSpringConfigurationTest;
import io.meeds.content.newsletter.constant.CampaignSkipReason;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.entity.NewsletterCampaignEntity;
import io.meeds.content.newsletter.entity.NewsletterEntity;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.model.NewsletterTest;
import io.meeds.content.newsletter.service.NewsletterCampaignWriter;
import io.meeds.content.newsletter.service.NewsletterRequestRunner;

/**
 * Each move of a test runs on the test database the changelog created: it
 * leaves one status only, so that a second caller of the same move gets
 * nothing.
 */
public class NewsletterCampaignStorageTest extends AbstractSpringConfigurationTest {

  private static final NewsletterEmailContent EMAIL = new NewsletterEmailContent("Weekly \uD83D\uDCF0", "<p>" + "x".repeat(70000) + "</p>", "text");

  @Autowired
  private NewsletterCampaignStorage newsletterCampaignStorage;

  @Autowired
  private NewsletterCampaignWriter  newsletterCampaignWriter;

  @Autowired
  private NewsletterRequestRunner   newsletterRequestRunner;

  @Autowired
  private NewsletterStorage         newsletterStorage;

  @Test
  public void testATestIsReadBackWithItsAddressesAndItsRequest() {
    long newsletterId = createNewsletter("campaign-storage-1");
    long id = createTest(newsletterId, "request-1");

    assertEquals(new NewsletterTest(id, newsletterId, 7, "secret", List.of("One@example.com", "two@example.com")),
                 newsletterCampaignStorage.getTest(id));
    assertTrue(newsletterCampaignStorage.isRequested(newsletterId, "request-1"));
    assertFalse(newsletterCampaignStorage.isRequested(newsletterId, "request-2"));
    assertNull(newsletterCampaignStorage.getTest(id + 1000));
    assertNull(newsletterStorage.getCampaign(id).campaignDate());
  }

  @Test
  public void testAPreparationIsTakenOnceAndThreeTimesAtMost() {
    long id = createTest(createNewsletter("campaign-storage-2"), "request-1");

    for (int attempt = 0; attempt < 3; attempt++) {
      assertTrue(newsletterCampaignWriter.claim(id, 3));
      assertFalse(newsletterCampaignWriter.claim(id, 3));
      newsletterCampaignWriter.releaseClaim(id);
    }
    assertFalse(newsletterCampaignWriter.claim(id, 3));
  }

  @Test
  public void testTheEmailIsFrozenWithItsPicturesByTheOneWhoPreparesIt() {
    long id = createTest(createNewsletter("campaign-storage-3"), "request-1");
    assertFalse(newsletterCampaignWriter.startSending(id, 0, EMAIL, List.of(51L)));
    assertFalse(newsletterCampaignStorage.hasPicture(id, 51));

    newsletterCampaignWriter.claim(id, 3);
    assertNull(newsletterCampaignStorage.getPicturesSecret(id));
    restartTransaction();
    assertTrue(newsletterCampaignWriter.startSending(id, 0, EMAIL, List.of(51L, 52L)));

    assertFalse(newsletterCampaignWriter.startSending(id, 0, EMAIL, List.of(53L)));
    restartTransaction();
    assertEquals("secret", newsletterCampaignStorage.getPicturesSecret(id));
    assertTrue(newsletterCampaignStorage.hasPicture(id, 52));
    assertFalse(newsletterCampaignStorage.hasPicture(id, 53));
    restartTransaction();
    NewsletterCampaignEntity stored = newsletterCampaignDAO.findById(id).orElseThrow();
    assertEquals(EMAIL, new NewsletterEmailContent(stored.getEmailSubject(), stored.getEmailHtml(), stored.getEmailText()));
  }

  @Test
  public void testASentTestIsNeverSkippedAndASkippedOneNeverSent() {
    long newsletterId = createNewsletter("campaign-storage-4");
    long sent = createTest(newsletterId, "request-1");
    assertFalse(newsletterCampaignWriter.markSent(sent));
    newsletterCampaignWriter.claim(sent, 3);
    newsletterCampaignWriter.startSending(sent, 0, EMAIL, List.of());
    assertTrue(newsletterCampaignWriter.markSent(sent));
    assertFalse(newsletterCampaignWriter.skip(sent, CampaignSkipReason.FAILED));

    long skipped = createTest(newsletterId, "request-2");
    newsletterCampaignWriter.claim(skipped, 3);
    newsletterCampaignWriter.startSending(skipped, 0, EMAIL, List.of(51L));
    assertTrue(newsletterCampaignWriter.skip(skipped, CampaignSkipReason.FAILED));
    assertFalse(newsletterCampaignWriter.markSent(skipped));
    restartTransaction();
    assertNull(newsletterCampaignStorage.getPicturesSecret(skipped));
    restartTransaction();
    assertEquals(CampaignStatus.SENT, newsletterStorage.getCampaign(sent).status());
    assertEquals(CampaignStatus.SKIPPED, newsletterStorage.getCampaign(skipped).status());
  }

  private long createTest(long newsletterId, String requestId) {
    return newsletterCampaignWriter.createTest(newsletterId, requestId, 7, "secret", List.of("One@example.com", "two@example.com"));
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

  @Test
  public void testAnEmailWhosePictureIsRefusedIsNotFrozen() {
    long id = createTest(createNewsletter("campaign-storage-6"), "request-1");
    newsletterCampaignWriter.claim(id, 3);
    restartTransaction();

    assertThrows(RuntimeException.class, () -> newsletterCampaignWriter.startSending(id, 0, EMAIL, Arrays.asList(51L, null)));

    restartTransaction();
    assertEquals(CampaignStatus.PREPARING, newsletterStorage.getCampaign(id).status());
    assertFalse(newsletterCampaignStorage.hasPicture(id, 51));
  }

  /** A write failing midway leaves nothing: the address the engine refuses takes the test with it */
  @Test
  public void testATestWhoseAddressesAreRefusedIsNotStored() {
    long newsletterId = createNewsletter("campaign-storage-5");
    restartTransaction();

    assertThrows(RuntimeException.class,
                 () -> newsletterCampaignWriter.createTest(newsletterId, "request-1", 7, "secret", List.of("a@example.com", "A@example.com")));

    restartTransaction();
    assertFalse(newsletterCampaignStorage.isRequested(newsletterId, "request-1"));
  }

  @Test
  public void testAnEmailComposedFromAnOlderDesignIsNotFrozen() {
    long id = createTest(createNewsletter("campaign-storage-7"), "request-1");
    newsletterCampaignWriter.claim(id, 3);

    assertFalse(newsletterCampaignWriter.startSending(id, 2, EMAIL, List.of(51L)));
    assertTrue(newsletterCampaignWriter.startSending(id, 0, EMAIL, List.of(51L)));
  }

  /** Two calls of one click at once: one test, whose loser then reads it stored, as the service does */
  @Test
  public void testTwoCallsOfOneRequestStoreOneTest() throws Exception {
    long newsletterId = createNewsletter("campaign-storage-8");
    restartTransaction();
    CountDownLatch start = new CountDownLatch(1);
    try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
      Callable<Boolean> call = () -> {
        ExoContainerContext.setCurrentContainer(getContainer());
        start.await();
        return newsletterRequestRunner.call(() -> {
          try {
            newsletterCampaignWriter.createTest(newsletterId, "request-1", 7, "secret", List.of("a@example.com"));
            return true;
          } catch (RuntimeException e) {
            assertTrue(newsletterCampaignStorage.isRequested(newsletterId, "request-1"));
            return false;
          }
        });
      };
      Future<Boolean> first = executor.submit(call);
      Future<Boolean> second = executor.submit(call);
      start.countDown();
      assertTrue(first.get(30, TimeUnit.SECONDS) ^ second.get(30, TimeUnit.SECONDS));
    }
    restartTransaction();
    assertEquals(1, newsletterCampaignDAO.findAll().stream().filter(c -> c.getNewsletterId() == newsletterId).count());
  }

  /** A step on a bare thread reads what was committed since the step before it, never the row that one loaded */
  @Test
  public void testAStepReadsWhatWasCommittedSinceTheOneBefore() throws Exception {
    long id = createTest(createNewsletter("campaign-storage-9"), "request-1");
    restartTransaction();
    try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
      List<CampaignStatus> statuses = executor.submit(() -> {
        ExoContainerContext.setCurrentContainer(getContainer());
        CampaignStatus before = newsletterRequestRunner.call(() -> newsletterStorage.getCampaign(id).status());
        Thread other = new Thread(() -> {
          ExoContainerContext.setCurrentContainer(getContainer());
          newsletterCampaignWriter.skip(id, CampaignSkipReason.FAILED);
        });
        other.start();
        other.join();
        return List.of(before, newsletterRequestRunner.call(() -> newsletterStorage.getCampaign(id).status()));
      }).get(30, TimeUnit.SECONDS);
      assertEquals(List.of(CampaignStatus.PREPARING, CampaignStatus.SKIPPED), statuses);
    }
  }

}
