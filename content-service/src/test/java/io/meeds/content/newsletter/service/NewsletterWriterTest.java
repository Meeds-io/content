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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterWrite;
import io.meeds.content.newsletter.storage.NewsletterStorage;

/**
 * The address a created newsletter takes. The methods called are the ones the
 * transactional methods run: the transaction itself is not a unit test's.
 */
@ExtendWith(MockitoExtension.class)
class NewsletterWriterTest {

  private static final Instant NOW = Instant.parse("2026-12-16T10:15:30.123Z");

  @Mock
  private NewsletterStorage    newsletterStorage;

  @InjectMocks
  private NewsletterWriter     newsletterWriter;

  @Test
  void testNewsletterTakesTheAddressOfItsNameWhenItIsFree() {
    NewsletterWrite write = write("Weekly News");
    Newsletter created = newsletter("weekly-news");
    when(newsletterStorage.isAddressTaken("weekly-news")).thenReturn(false);
    when(newsletterStorage.createNewsletter(write, "weekly-news", NOW)).thenReturn(created);

    assertEquals(created, newsletterWriter.createNewsletter(write, NOW));
  }

  @Test
  void testNewsletterTakesTheFirstSuffixedAddressNoNewsletterHolds() {
    NewsletterWrite write = write("Weekly News");
    Newsletter created = newsletter("weekly-news-3");
    when(newsletterStorage.isAddressTaken("weekly-news")).thenReturn(true);
    when(newsletterStorage.isAddressTaken("weekly-news-2")).thenReturn(true);
    when(newsletterStorage.isAddressTaken("weekly-news-3")).thenReturn(false);
    when(newsletterStorage.createNewsletter(write, "weekly-news-3", NOW)).thenReturn(created);

    assertEquals(created, newsletterWriter.createNewsletter(write, NOW));
  }

  @Test
  void testAReservedAddressIsNeverTakenNorRead() {
    NewsletterWrite write = write("REST");
    Newsletter created = newsletter("rest-2");
    when(newsletterStorage.isAddressTaken("rest-2")).thenReturn(false);
    when(newsletterStorage.createNewsletter(write, "rest-2", NOW)).thenReturn(created);

    assertEquals(created, newsletterWriter.createNewsletter(write, NOW));
    verify(newsletterStorage, never()).isAddressTaken("rest");
  }

  @Test
  void testANameTheRuleLeavesEmptyTakesNewsletterAndItsCreationTime() {
    NewsletterWrite write = write("أخبار");
    Newsletter created = newsletter("newsletter-20261216101530123");
    when(newsletterStorage.isAddressTaken("newsletter-20261216101530123")).thenReturn(false);
    when(newsletterStorage.createNewsletter(write, "newsletter-20261216101530123", NOW)).thenReturn(created);

    assertEquals(created, newsletterWriter.createNewsletter(write, NOW));
  }

  @Test
  void testNoNewsletterIsCreatedWhenEveryAddressReadIsTaken() {
    when(newsletterStorage.isAddressTaken(anyString())).thenReturn(true);

    assertNull(newsletterWriter.createNewsletter(write("Weekly News"), NOW));
    verify(newsletterStorage).isAddressTaken("weekly-news-" + NewsletterWriter.MAX_ADDRESS_RANK);
    verify(newsletterStorage, never()).isAddressTaken("weekly-news-" + (NewsletterWriter.MAX_ADDRESS_RANK + 1));
    verify(newsletterStorage, never()).createNewsletter(any(), anyString(), any());
  }

  private NewsletterWrite write(String name) {
    return new NewsletterWrite(name,
                               "Subject",
                               NewsletterAudienceType.ALL_USERS,
                               List.of(new NewsletterAudience(NewsletterAudienceKind.ALL_USERS, null)),
                               List.of(),
                               List.of(),
                               7,
                               false);
  }

  private Newsletter newsletter(String address) {
    return new Newsletter(3, "Weekly News", "Subject", address, NewsletterAudienceType.ALL_USERS, 7, 0, 0, NewsletterStatus.DRAFT, false, NOW, NOW, null);
  }

}
