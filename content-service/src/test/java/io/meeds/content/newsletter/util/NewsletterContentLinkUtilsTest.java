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

import java.util.List;

import org.junit.jupiter.api.Test;

import io.meeds.content.newsletter.model.NewsletterComposedLink;
import io.meeds.content.newsletter.model.NewsletterContentLinkVersions;
import io.meeds.content.newsletter.model.NewsletterEmailContent;

class NewsletterContentLinkUtilsTest {

  private static final String                       USERS    = "https://platform.example/portal/x?a=1&b=2";

  private static final String                       OPEN     = "https://platform.example/open";

  private static final NewsletterContentLinkVersions VERSIONS = new NewsletterContentLinkVersions("notes", "5", "(mark)", "Été <b> $1", USERS, OPEN);

  private static final NewsletterEmailContent       EMAIL    = new NewsletterEmailContent("Subject", "<p>ref-1 and ref-1</p>", "ref-1 and ref-1");

  private static final List<NewsletterComposedLink> LINKS    = List.of(new NewsletterComposedLink("ref-1", VERSIONS, List.of()));

  @Test
  void testAnAddressGetsThePublicVersionOrTheMark() {
    NewsletterEmailContent email = NewsletterContentLinkUtils.toPublicEmail(EMAIL, LINKS);
    String link = "<a href=\"" + OPEN + "\" rel=\"noopener noreferrer\">Été &lt;b&gt; $1</a>";
    assertEquals("<p>" + link + " and " + link + "</p>", email.html());
    assertEquals("Été <b> $1 (" + OPEN + ") and Été <b> $1 (" + OPEN + ")", email.text());

    NewsletterContentLinkVersions users = new NewsletterContentLinkVersions("notes", "5", "(mark)", "Secret", USERS, null);
    assertEquals("<p>(mark) and (mark)</p>",
                 NewsletterContentLinkUtils.toPublicEmail(EMAIL, List.of(new NewsletterComposedLink("ref-1", users, List.of()))).html());
  }

  @Test
  void testAStoredEmailShowsNoVersionUntilItsReaderIsKnown() {
    NewsletterEmailContent stored = NewsletterContentLinkUtils.toStoredEmail(EMAIL, LINKS);
    for (String hidden : List.of("Été", "(mark)", "platform.example", "ref-1")) {
      assertFalse(stored.html().contains(hidden) || stored.text().contains(hidden), stored.html());
    }

    assertEquals("Été <b> $1 (" + USERS + ") and Été <b> $1 (" + USERS + ")",
                 NewsletterContentLinkUtils.toReaderEmail(stored, NewsletterContentLinkVersions::toUsersLink).text());
    assertEquals("<p>(mark) and (mark)</p>", NewsletterContentLinkUtils.toReaderEmail(stored, NewsletterContentLinkVersions::toMark).html());
    NewsletterEmailContent open = NewsletterContentLinkUtils.toReaderEmail(stored, versions -> {
      assertEquals(VERSIONS, versions);
      return versions.toPublicLink();
    });
    assertEquals(NewsletterContentLinkUtils.toPublicEmail(EMAIL, LINKS), open);
  }

  @Test
  void testATitleWithNoTextShowsTheAddress() {
    NewsletterContentLinkVersions blank = new NewsletterContentLinkVersions("activity", "5", "(mark)", " ", USERS, null);
    NewsletterEmailContent stored = NewsletterContentLinkUtils.toStoredEmail(EMAIL, List.of(new NewsletterComposedLink("ref-1", blank, List.of())));
    NewsletterEmailContent email = NewsletterContentLinkUtils.toReaderEmail(stored, NewsletterContentLinkVersions::toUsersLink);
    assertEquals(USERS + " and " + USERS, email.text());
    assertEquals(2, email.html().split(">https://platform.example/portal/x\\?a=1&amp;b=2</a>", -1).length - 1, email.html());
  }

  /** What a manager types is never read as the module's own placeholder */
  @Test
  void testAPlaceholderTypedInABlockStaysText() {
    String placeholder = NewsletterContentLinkUtils.toStoredEmail(new NewsletterEmailContent("s", "ref-1", "ref-1"), LINKS).html();
    NewsletterEmailContent typed = new NewsletterEmailContent("s", "<p>" + placeholder + "[" + placeholder + "</p>", placeholder);
    NewsletterEmailContent stored = NewsletterContentLinkUtils.toStoredEmail(typed, LINKS);
    assertEquals(stored, NewsletterContentLinkUtils.toReaderEmail(stored, NewsletterContentLinkVersions::toUsersLink));
  }

}
