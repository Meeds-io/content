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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import io.meeds.content.AbstractSpringConfigurationTest;
import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.entity.NewsletterAudienceEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignAudienceEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignEntity;
import io.meeds.content.newsletter.entity.NewsletterEntity;
import io.meeds.content.newsletter.entity.NewsletterManagingSpaceEntity;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterCampaign;

/**
 * Reads what the newsletter tables hold through the Storage, on the test
 * database the changelog created: every mapped column comes back, and each
 * list holds only its own newsletter's or campaign's rows, in a stable order.
 */
public class NewsletterStorageTest extends AbstractSpringConfigurationTest { // NOSONAR

  @Autowired
  private NewsletterStorage newsletterStorage;

  @Test
  public void testNewsletterComesBackWithEveryColumn() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    NewsletterEntity entity = newsletterDAO.save(new NewsletterEntity(null,
                                                                      "Weekly news",
                                                                      "This week",
                                                                      "weekly-news",
                                                                      NewsletterAudienceType.PUBLIC,
                                                                      1L,
                                                                      2L,
                                                                      3L,
                                                                      NewsletterStatus.SCHEDULED,
                                                                      true,
                                                                      now,
                                                                      now,
                                                                      null,
                                                                      null,
                                                                      null,
                                                                      0,
                                                                      null,
                                                                      null,
                                                                      null,
                                                                      null));
    restartTransaction();

    Newsletter newsletter = newsletterStorage.getNewsletter(entity.getId());
    assertEquals(new Newsletter(entity.getId(),
                                "Weekly news",
                                "This week",
                                "weekly-news",
                                NewsletterAudienceType.PUBLIC,
                                1L,
                                2L,
                                3L,
                                NewsletterStatus.SCHEDULED,
                                true,
                                now,
                                now, null),
                 newsletter);
    assertNull(newsletterStorage.getNewsletter(entity.getId() + 1000));
  }

  @Test
  public void testAudienceAndManagingSpacesAreTheNewsletterOwnOnly() {
    long newsletterId = saveNewsletter("weekly-news");
    long otherNewsletterId = saveNewsletter("monthly-news");
    newsletterAudienceDAO.save(new NewsletterAudienceEntity(null, newsletterId, NewsletterAudienceKind.SPACE, "5"));
    newsletterAudienceDAO.save(new NewsletterAudienceEntity(null, newsletterId, NewsletterAudienceKind.SPACE, "4"));
    newsletterAudienceDAO.save(new NewsletterAudienceEntity(null, otherNewsletterId, NewsletterAudienceKind.ALL_USERS, null));
    newsletterManagingSpaceDAO.save(new NewsletterManagingSpaceEntity(null, newsletterId, 5L));
    newsletterManagingSpaceDAO.save(new NewsletterManagingSpaceEntity(null, newsletterId, 4L));
    newsletterManagingSpaceDAO.save(new NewsletterManagingSpaceEntity(null, otherNewsletterId, 9L));
    restartTransaction();

    assertEquals(List.of(new NewsletterAudience(NewsletterAudienceKind.SPACE, "5"),
                         new NewsletterAudience(NewsletterAudienceKind.SPACE, "4")),
                 newsletterStorage.getAudience(newsletterId));
    assertEquals(List.of(4L, 5L), newsletterStorage.getManagingSpaceIds(newsletterId));
    assertEquals(List.of(9L), newsletterStorage.getManagingSpaceIds(otherNewsletterId));
    assertTrue(newsletterStorage.getManagingSpaceIds(otherNewsletterId + 1000).isEmpty());
  }

  @Test
  public void testCampaignAndItsFrozenAudienceComeBack() {
    long newsletterId = saveNewsletter("weekly-news");
    Instant sent = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    NewsletterCampaignEntity campaign = newsletterCampaignDAO.save(new NewsletterCampaignEntity(null,
                                                                                                newsletterId,
                                                                                                CampaignKind.CAMPAIGN,
                                                                                                LocalDate.of(2026, 12, 14),
                                                                                                2,
                                                                                                "request-1",
                                                                                                CampaignStatus.SENT,
                                                                                                sent,
                                                                                                sent));
    NewsletterCampaignEntity otherCampaign = newsletterCampaignDAO.save(new NewsletterCampaignEntity(null,
                                                                                                     newsletterId,
                                                                                                     CampaignKind.TEST,
                                                                                                     null,
                                                                                                     1,
                                                                                                     "request-2",
                                                                                                     CampaignStatus.PREPARING,
                                                                                                     null,
                                                                                                     sent));
    newsletterCampaignAudienceDAO.save(new NewsletterCampaignAudienceEntity(null,
                                                                            campaign.getId(),
                                                                            NewsletterAudienceKind.GROUP,
                                                                            "/platform/finance"));
    newsletterCampaignAudienceDAO.save(new NewsletterCampaignAudienceEntity(null,
                                                                            otherCampaign.getId(),
                                                                            NewsletterAudienceKind.PUBLIC,
                                                                            null));
    restartTransaction();

    assertEquals(new NewsletterCampaign(campaign.getId(),
                                        newsletterId,
                                        CampaignKind.CAMPAIGN,
                                        LocalDate.of(2026, 12, 14),
                                        2,
                                        "request-1",
                                        CampaignStatus.SENT,
                                        sent,
                                        sent),
                 newsletterStorage.getCampaign(campaign.getId()));
    assertEquals(List.of(new NewsletterAudience(NewsletterAudienceKind.GROUP, "/platform/finance")),
                 newsletterStorage.getCampaignAudience(campaign.getId()));
    assertNull(newsletterStorage.getCampaign(otherCampaign.getId() + 1000));
  }

  private long saveNewsletter(String address) {
    Instant now = Instant.now();
    return newsletterDAO.save(new NewsletterEntity(null,
                                                   address,
                                                   null,
                                                   address,
                                                   NewsletterAudienceType.SPACES,
                                                   1L,
                                                   null,
                                                   null,
                                                   NewsletterStatus.DRAFT,
                                                   false,
                                                   now,
                                                   now,
                                                   null,
                                                   null,
                                                   null,
                                                   0,
                                                   null,
                                                   null,
                                                   null,
                                                   null))
                        .getId();
  }

}
