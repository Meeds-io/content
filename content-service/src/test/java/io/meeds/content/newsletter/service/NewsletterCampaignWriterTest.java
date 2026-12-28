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
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;

/**
 * The order of a sending's two statements. What they write is checked on the
 * database by
 * {@code NewsletterScheduleWriterTest#testANewsletterSentNowLosesItsScheduleAsItsCampaignIsStored};
 * the order is checked here. What it prevents was seen on MySQL: two sendings
 * of one newsletter, each holding the read of the newsletter's row that its
 * campaign's foreign key takes and asking for the write, wait on each other
 * until one is refused. The suite's database is not MySQL.
 */
@ExtendWith(MockitoExtension.class)
class NewsletterCampaignWriterTest {

  private static final LocalDate    DATE = LocalDate.of(2027, 1, 8);

  private static final Instant      NOW  = Instant.parse("2027-01-08T17:00:00Z");

  @Mock
  private NewsletterCampaignStorage newsletterCampaignStorage;

  @Mock
  private NewsletterStorage         newsletterStorage;

  @InjectMocks
  private NewsletterCampaignWriter  writer;

  @Test
  void testASendingWritesTheNewsletterRowBeforeItStoresTheCampaign() {
    when(newsletterCampaignStorage.createCampaign(7, "request", 9, "secret", DATE, 1, NOW)).thenReturn(95L);

    assertEquals(95L, writer.createRequestedCampaign(7, "request", 9, "secret", DATE, 1, NOW));

    InOrder order = inOrder(newsletterStorage, newsletterCampaignStorage);
    order.verify(newsletterStorage).unschedule(7);
    order.verify(newsletterCampaignStorage).createCampaign(7, "request", 9, "secret", DATE, 1, NOW);
  }

}
