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

import org.junit.jupiter.api.Test;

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

}
