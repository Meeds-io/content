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
package io.meeds.content.newsletter.rest.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterCampaignPage;
import io.meeds.content.newsletter.model.NewsletterCampaignSummary;
import io.meeds.content.newsletter.model.NewsletterDetails;
import io.meeds.content.newsletter.model.NewsletterSummary;
import io.meeds.content.newsletter.rest.model.NewsletterAudienceRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterCampaignRestEntity;
import io.meeds.content.newsletter.service.NewsletterDesignService;
import io.meeds.content.newsletter.service.NewsletterTemplateService;

@ExtendWith(MockitoExtension.class)
class NewsletterRestEntityBuilderTest {

  @Mock
  private SpaceService                spaceService;

  @Mock
  private NewsletterDesignService     newsletterDesignService;

  @Mock
  private ObjectProvider<NewsletterTemplateService> newsletterTemplateService;

  @InjectMocks
  private NewsletterRestEntityBuilder builder;

  @Test
  void testACampaignShowsItsDateItsPathAndItsOwnAudience() {
    NewsletterCampaignRestEntity entity = toRestEntity(false, new NewsletterAudience(NewsletterAudienceKind.GUESTS, null));
    assertEquals("Weekly", entity.name());
    assertEquals("2026-01-05", entity.date());
    assertEquals("/newsletter/weekly/2026-01-05-2", entity.path());
    assertEquals(NewsletterAudienceType.GUESTS, entity.audienceType());
    assertEquals(2, entity.emailsCount());
    assertEquals(5, entity.campaignsCount());
    for (NewsletterAudienceKind kind : List.of(NewsletterAudienceKind.ALL_USERS, NewsletterAudienceKind.INTERNAL, NewsletterAudienceKind.PUBLIC)) {
      assertEquals(kind.name(), toRestEntity(false, new NewsletterAudience(kind, null)).audienceType().name());
    }
    assertNull(toRestEntity(false).audienceType());
  }

  /** The campaign went to a hidden space: a reader outside it learns neither its name nor its id */
  @Test
  void testAHiddenSpaceIsLeftOutForWhoCantViewIt() {
    space(4, Space.PRIVATE);
    Space hidden = space(5, Space.HIDDEN);
    NewsletterAudience[] audience = { new NewsletterAudience(NewsletterAudienceKind.SPACE, "4"),
                                      new NewsletterAudience(NewsletterAudienceKind.SPACE, "5"),
                                      new NewsletterAudience(NewsletterAudienceKind.SPACE, "6") };

    NewsletterCampaignRestEntity entity = toRestEntity(false, audience);
    assertEquals(NewsletterAudienceType.SPACES, entity.audienceType());
    assertEquals(List.of("4"), entity.audience().stream().map(NewsletterAudienceRestEntity::getReference).toList());
    assertEquals("Space 4", entity.audience().getFirst().getName());
    assertEquals(3, toRestEntity(true, audience).audience().size());
    when(spaceService.canViewSpace(hidden, "mary")).thenReturn(true);
    assertEquals(2, toRestEntity(false, audience).audience().size());
  }

  @Test
  void testAHiddenSpaceNamedByItsGroupIsLeftOutToo() {
    Space hidden = space(5, Space.HIDDEN);
    when(spaceService.getSpaceByGroupId("/spaces/secret")).thenReturn(hidden);
    NewsletterAudience[] audience = { new NewsletterAudience(NewsletterAudienceKind.GROUP, "/platform/finance"),
                                      new NewsletterAudience(NewsletterAudienceKind.GROUP, "/spaces/secret") };
    assertEquals(List.of("/platform/finance"),
                 toRestEntity(false, audience).audience().stream().map(NewsletterAudienceRestEntity::getReference).toList());
    assertEquals(2, toRestEntity(true, audience).audience().size());
  }

  /** The stepper warns its saver from this answer: a read says nothing */
  @Test
  void testASaveTellsWhetherTheCampaignsAreSkipped() {
    Newsletter newsletter = new Newsletter(3, "Weekly", "This week", "weekly", NewsletterAudienceType.PUBLIC, 1, 0, 8,
                                           NewsletterStatus.DRAFT, false, Instant.EPOCH, Instant.EPOCH);
    assertTrue(builder.toRestEntity(new NewsletterDetails(newsletter, List.of(), List.of(), true)).getCampaignsSkipped());
    assertFalse(builder.toRestEntity(new NewsletterDetails(newsletter, List.of(), List.of(), false)).getCampaignsSkipped());
    assertNull(builder.toRestEntity(new NewsletterDetails(newsletter, List.of(), List.of())).getCampaignsSkipped());
    assertNull(builder.toRestEntity(new NewsletterSummary(newsletter, List.of(), 0, 0)).getCampaignsSkipped());
  }

  private NewsletterCampaignRestEntity toRestEntity(boolean manager, NewsletterAudience... audience) {
    NewsletterCampaign campaign = new NewsletterCampaign(90,
                                                         3,
                                                         CampaignKind.CAMPAIGN,
                                                         LocalDate.of(2026, 1, 5),
                                                         2,
                                                         "click",
                                                         CampaignStatus.SENT,
                                                         Instant.EPOCH,
                                                         Instant.EPOCH);
    Newsletter newsletter = new Newsletter(3,
                                           "Weekly",
                                           "This week",
                                           "weekly",
                                           NewsletterAudienceType.PUBLIC,
                                           1,
                                           0,
                                           0,
                                           NewsletterStatus.DRAFT,
                                           false,
                                           Instant.EPOCH,
                                           Instant.EPOCH);
    return builder.toRestEntity(new NewsletterCampaignPage(List.of(new NewsletterCampaignSummary(campaign, newsletter, List.of(audience), 2, 5, manager)), false),
                                "mary")
                  .campaigns()
                  .getFirst();
  }

  private Space space(long id, String visibility) {
    Space space = new Space();
    space.setId(id);
    space.setDisplayName("Space " + id);
    space.setVisibility(visibility);
    lenient().when(spaceService.getSpaceById(String.valueOf(id))).thenReturn(space);
    return space;
  }

}
