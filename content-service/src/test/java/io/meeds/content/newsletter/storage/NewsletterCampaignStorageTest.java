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

import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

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
    assertFalse(newsletterCampaignWriter.startSending(id, EMAIL, List.of(51L)));
    assertFalse(newsletterCampaignStorage.hasPicture(id, 51));

    newsletterCampaignWriter.claim(id, 3);
    assertNull(newsletterCampaignStorage.getPicturesSecret(id));
    restartTransaction();
    assertTrue(newsletterCampaignWriter.startSending(id, EMAIL, List.of(51L, 52L)));

    assertFalse(newsletterCampaignWriter.startSending(id, EMAIL, List.of(53L)));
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
    newsletterCampaignWriter.startSending(sent, EMAIL, List.of());
    assertTrue(newsletterCampaignWriter.markSent(sent));
    assertFalse(newsletterCampaignWriter.skip(sent, CampaignSkipReason.FAILED));

    long skipped = createTest(newsletterId, "request-2");
    newsletterCampaignWriter.claim(skipped, 3);
    newsletterCampaignWriter.startSending(skipped, EMAIL, List.of(51L));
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

    assertThrows(RuntimeException.class, () -> newsletterCampaignWriter.startSending(id, EMAIL, Arrays.asList(51L, null)));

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

}
