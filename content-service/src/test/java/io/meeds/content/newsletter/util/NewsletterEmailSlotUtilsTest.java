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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.meeds.content.activitylist.model.ActivityListItemNumbers;
import io.meeds.content.activitylist.util.ActivityListNumbersUtils;
import io.meeds.content.newsletter.constant.CampaignItemAccess;
import io.meeds.content.newsletter.model.NewsletterCampaignItem;
import io.meeds.content.newsletter.model.NewsletterEmailContent;

class NewsletterEmailSlotUtilsTest {

  private static final String SLOT = NewsletterEmailSlotUtils.toPageLinkSlot("Read <online>");

  @Test
  void testOnlyTheLastPlaceIsTheEmailsOwn() {
    NewsletterEmailContent email = new NewsletterEmailContent("s", "<p>" + SLOT + "</p>" + SLOT + "</td>", "text");

    assertEquals(new NewsletterEmailContent("s", "<p>" + SLOT + "</p></td>", "text"), NewsletterEmailSlotUtils.withPageLink(email, null));
    NewsletterEmailContent linked = NewsletterEmailSlotUtils.withPageLink(email, "https://x.example/newsletter/a/2026-12-24");
    assertTrue(linked.html().startsWith("<p>" + SLOT + "</p><p style="), linked.html());
    assertTrue(linked.html().endsWith("<a href=\"https://x.example/newsletter/a/2026-12-24\" rel=\"noopener noreferrer\">Read &lt;online&gt;</a></p></td>"), linked.html());
    assertEquals("text\n\nRead <online>: https://x.example/newsletter/a/2026-12-24", linked.text());
  }

  /** A campaign composed before its emails had a place for the link */
  @Test
  void testAnEmailWithNoPlaceStaysAsItIs() {
    NewsletterEmailContent email = new NewsletterEmailContent("s", "<p>x</p>", "x");
    assertSame(email, NewsletterEmailSlotUtils.withPageLink(email, "https://x.example"));
  }

  @Test
  void testTheUnsubscribeLinkSaysWhatItDoesForItsRecipient() {
    String slot = NewsletterEmailSlotUtils.toUnsubscribeSlot("Se <désabonner>", "{0} & tout", "{0} & ceci");
    NewsletterEmailContent email = new NewsletterEmailContent("s", "<p>" + slot + "</p>" + slot + "</td>", "text");

    assertEquals(new NewsletterEmailContent("s", "<p>" + slot + "</p></td>", "text"), NewsletterEmailSlotUtils.withUnsubscribeLink(email, null, true));
    NewsletterEmailContent user = NewsletterEmailSlotUtils.withUnsubscribeLink(email, "https://x.example/u/a.b", true);
    assertTrue(user.html().startsWith("<p>" + slot + "</p><p style="), user.html());
    assertTrue(user.html().contains("<a href=\"https://x.example/u/a.b\""), user.html());
    assertTrue(user.html().endsWith("Se &lt;désabonner&gt;</a> &amp; tout</p></td>"), user.html());
    assertEquals("text\n\nSe <désabonner> & tout\nhttps://x.example/u/a.b", user.text());
    assertTrue(NewsletterEmailSlotUtils.withUnsubscribeLink(email, "https://x.example/u/a.b", false).text().contains("& ceci"));

    NewsletterEmailContent former = new NewsletterEmailContent("s", "<p>x</p>", "x");
    assertSame(former, NewsletterEmailSlotUtils.withUnsubscribeLink(former, "https://x.example", true));
  }

  /**
   * A content whose numbers could not be read as its sending started, its
   * activity being gone, shows none in the place the email holds for them,
   * and keeps the email from no one; the other contents show theirs
   */
  @Test
  void testAContentStoredWithoutNumbersShowsNoneAndTheOthersTheirs() {
    String html = ActivityListNumbersUtils.toSlot("news", "7", "{0} & {1}") + "|"
        + ActivityListNumbersUtils.toSlot("news", "8", "{0} & {1}");
    NewsletterEmailContent email = new NewsletterEmailContent("s", html, html);
    NewsletterCampaignItem without = new NewsletterCampaignItem(1, "news", "7", CampaignItemAccess.ALL_USERS, 0, false);
    NewsletterCampaignItem with = new NewsletterCampaignItem(2, "news", "8", CampaignItemAccess.ALL_USERS, 0, false).withNumbers(new ActivityListItemNumbers(24, 8));

    NewsletterEmailContent filled = NewsletterEmailSlotUtils.withNumbers(email, List.of(without, with));

    assertEquals(new NewsletterEmailContent("s", "|24 &amp; 8", "|24 & 8"), filled);
  }

}
