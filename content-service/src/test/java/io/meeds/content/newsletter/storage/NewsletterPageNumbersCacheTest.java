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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import io.meeds.content.activitylist.model.ActivityListItemNumbers;
import io.meeds.content.activitylist.model.ActivityListSelection;
import io.meeds.content.newsletter.dao.NewsletterAudienceDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignAudienceDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignEmailDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignFileDAO;
import io.meeds.content.newsletter.dao.NewsletterEmailDAO;

/**
 * Behind a real cache manager: a key that would mix two campaigns shows with
 * no mock
 */
@SpringBootTest(classes = { NewsletterCampaignStorage.class, NewsletterPageNumbersCacheTest.CacheTestConfiguration.class })
class NewsletterPageNumbersCacheTest {

  private static final ActivityListSelection ITEM  = new ActivityListSelection("news", "7");

  @MockitoBean
  private NewsletterCampaignDAO              newsletterCampaignDAO;

  @MockitoBean
  private NewsletterCampaignEmailDAO         newsletterCampaignEmailDAO;

  @MockitoBean
  private NewsletterCampaignFileDAO          newsletterCampaignFileDAO;

  @MockitoBean
  private NewsletterCampaignAudienceDAO      newsletterCampaignAudienceDAO;

  @MockitoBean
  private NewsletterAudienceDAO              newsletterAudienceDAO;

  @MockitoBean
  private NewsletterEmailDAO                 newsletterEmailDAO;

  @MockitoBean
  private NewsletterDeliveryStorage          newsletterDeliveryStorage;

  @Autowired
  private NewsletterCampaignStorage          newsletterCampaignStorage;

  private final AtomicInteger                reads = new AtomicInteger();

  /** Named by this test alone: a scan of the package takes no configuration of it */
  @EnableCaching
  static class CacheTestConfiguration {
    @Bean
    ConcurrentMapCacheManager cacheManager() {
      return new ConcurrentMapCacheManager(NewsletterCampaignStorage.NUMBERS_CACHE);
    }
  }

  @Test
  void testTheNumbersAreReadOnceForEachCampaign() {
    assertEquals(1, read(90));
    assertEquals(1, read(90));
    assertEquals(2, read(91));
    assertEquals(1, read(90));
  }

  /** A deleted campaign's numbers are forgotten alone, and those of a newsletter's campaigns deleted together all at once */
  @Test
  void testTheNumbersOfADeletedCampaignAreForgotten() {
    assertEquals(1, read(92));
    assertEquals(2, read(93));

    newsletterCampaignStorage.evictPageNumbers(92);
    assertEquals(3, read(92));
    assertEquals(2, read(93));

    newsletterCampaignStorage.evictPageNumbers();
    assertEquals(4, read(92));
    assertEquals(5, read(93));
  }

  private int read(long campaignId) {
    return newsletterCampaignStorage.getPageNumbers(campaignId, () -> Map.of(ITEM, new ActivityListItemNumbers(reads.incrementAndGet(), 0))).get(ITEM).reactions();
  }

}
