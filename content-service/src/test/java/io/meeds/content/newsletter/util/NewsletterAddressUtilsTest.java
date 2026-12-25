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
package io.meeds.content.newsletter.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

class NewsletterAddressUtilsTest {

  private static final Instant NOW = Instant.parse("2026-12-16T10:15:30.123Z");

  @Test
  void testBaseAddressIsTheReadableAddressOfTheName() {
    assertEquals("weekly-news", NewsletterAddressUtils.toBaseAddress("Weekly News", NOW));
    assertEquals("lettre-d-ete-2026", NewsletterAddressUtils.toBaseAddress("Lettre d'été 2026", NOW));
  }

  @Test
  void testANameTheRuleLeavesEmptyTakesNewsletterAndItsCreationTime() {
    assertEquals("newsletter-20261216101530123", NewsletterAddressUtils.toBaseAddress("أخبار الأسبوع", NOW));
    assertEquals("newsletter-20261216101530123", NewsletterAddressUtils.toBaseAddress("!!!", NOW));
    assertEquals("newsletter-20261216235959999",
                 NewsletterAddressUtils.toBaseAddress("新闻", Instant.parse("2026-12-17T00:59:59.999+01:00")));
  }

  @Test
  void testBaseAddressFitsTheColumnWithNoHyphenAtItsEnd() {
    assertEquals("a".repeat(200), NewsletterAddressUtils.toBaseAddress("a".repeat(250), NOW));
    assertEquals("a".repeat(199), NewsletterAddressUtils.toBaseAddress("a".repeat(199) + " " + "b".repeat(50), NOW));
  }

  @Test
  void testCandidateOfRankOneIsTheBaseThenASuffixedForm() {
    assertEquals("weekly-news", NewsletterAddressUtils.toCandidate("weekly-news", 1));
    assertEquals("weekly-news-2", NewsletterAddressUtils.toCandidate("weekly-news", 2));
    assertEquals("weekly-news-137", NewsletterAddressUtils.toCandidate("weekly-news", 137));
  }

  @Test
  void testASuffixedCandidateFitsTheColumnWithNoDoubleHyphen() {
    assertEquals("a".repeat(198) + "-2", NewsletterAddressUtils.toCandidate("a".repeat(200), 2));
    assertEquals(200, NewsletterAddressUtils.toCandidate("a".repeat(200), 1000).length());
    assertEquals("a".repeat(197) + "-2", NewsletterAddressUtils.toCandidate("a".repeat(197) + "-bb", 2));
  }

  @Test
  void testTheContentWebApplicationFirstSegmentsAreReserved() {
    for (String segment : new String[] { "rest", "images", "js", "html", "skin", "ckeditor", "vue-app", "i18n" }) {
      assertTrue(NewsletterAddressUtils.isReserved(segment), segment);
    }
    assertFalse(NewsletterAddressUtils.isReserved("rest-2"));
    assertFalse(NewsletterAddressUtils.isReserved("weekly-news"));
  }

  @Test
  void testACampaignsPathTellsApartTwoSendingsOfADay() {
    LocalDate date = LocalDate.of(2026, 1, 5);
    assertEquals("/newsletter/weekly/2026-01-05", NewsletterAddressUtils.toCampaignPath("weekly", date, 1));
    assertEquals("/newsletter/weekly/2026-01-05-2", NewsletterAddressUtils.toCampaignPath("weekly", date, 2));
  }

  @Test
  void testACampaignPathIsReadAsItIsWritten() {
    assertEquals("/newsletter/weekly/2026-12-24", NewsletterAddressUtils.toCampaignPath("weekly", LocalDate.of(2026, 12, 24), 1));
    assertEquals("2026-12-24-2", NewsletterAddressUtils.toCampaignDay(LocalDate.of(2026, 12, 24), 2));
    assertTrue(NewsletterAddressUtils.isCampaignPath("weekly-news-2", null));
    assertTrue(NewsletterAddressUtils.isCampaignPath("weekly", "2026-12-24"));
    assertTrue(NewsletterAddressUtils.isCampaignPath("weekly", "2026-12-24-12"));
    for (String address : List.of("", "Weekly", "a/b", "..", "a%2fb", "a;b", "a b", "a".repeat(201))) {
      assertFalse(NewsletterAddressUtils.isCampaignPath(address, null), address);
    }
    for (String day : List.of("", "latest", "2026-12-24/", "2026-12-24-", "2026-12-24-x", "2026-12-24?x", "26-12-24")) {
      assertFalse(NewsletterAddressUtils.isCampaignPath("weekly", day), day);
    }
  }

}
