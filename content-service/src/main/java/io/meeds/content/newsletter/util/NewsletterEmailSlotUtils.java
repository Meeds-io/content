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

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collection;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.web.util.HtmlUtils;

import io.meeds.content.activitylist.model.ActivityListItemNumbers;
import io.meeds.content.activitylist.model.ActivityListSelection;
import io.meeds.content.activitylist.util.ActivityListNumbersUtils;
import io.meeds.content.newsletter.model.NewsletterCampaignItem;
import io.meeds.content.newsletter.model.NewsletterEmailContent;

/**
 * What a composed email leaves to its reading: the numbers of the contents it
 * lists, and the link to the campaign's web page, which its bottom holds the
 * place and the label of.
 */
public final class NewsletterEmailSlotUtils {

  private static final String  PREFIX    = "[[campaign-page:";

  private static final Pattern PAGE_LINK = Pattern.compile("\\[\\[campaign-page:([\\w-]+)]]");

  private NewsletterEmailSlotUtils() {
    // Utility class
  }

  /**
   * @param label the text of the link to the campaign's page
   */
  public static String toPageLinkSlot(String label) {
    return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(label.getBytes(StandardCharsets.UTF_8)) + "]]";
  }

  /**
   * @param  email   a composed email
   * @param  address its campaign's web page, null when its reader gets no link
   *                   to it
   * @return         the email with the link, in its text part too, or without
   *                 its place. A place typed in a block, above the email's
   *                 own, stays the text it is
   */
  public static NewsletterEmailContent withPageLink(NewsletterEmailContent email, String address) {
    int start = email.html().lastIndexOf(PREFIX);
    Matcher slot = PAGE_LINK.matcher(email.html());
    if (start < 0 || !slot.find(start)) {
      return email;
    }
    String before = email.html().substring(0, slot.start());
    String after = email.html().substring(slot.end());
    if (address == null) {
      return new NewsletterEmailContent(email.subject(), before + after, email.text());
    }
    String label = new String(Base64.getUrlDecoder().decode(slot.group(1)), StandardCharsets.UTF_8);
    String link = String.format("<p style=\"margin:16px 0 0;padding:16px 0 0;border-top:1px solid #e0e0e0;text-align:center;font-size:12px\">"
        + "<a href=\"%s\" rel=\"noopener noreferrer\">%s</a></p>", escape(address), escape(label));
    return new NewsletterEmailContent(email.subject(), before + link + after, (email.text() + "\n\n" + label + ": " + address).strip());
  }

  /**
   * @return the email with the numbers its listed contents had as the sending
   *         started
   */
  public static NewsletterEmailContent withNumbers(NewsletterEmailContent email, Collection<NewsletterCampaignItem> items) {
    return withNumbers(email,
                       selection -> items.stream()
                                         .filter(item -> item.toSelection().equals(selection))
                                         .map(NewsletterCampaignItem::numbers)
                                         .findFirst()
                                         .orElse(null));
  }

  /**
   * @param numbers the numbers of a content the campaign lists, null for none
   */
  public static NewsletterEmailContent withNumbers(NewsletterEmailContent email, Function<ActivityListSelection, ActivityListItemNumbers> numbers) {
    return new NewsletterEmailContent(email.subject(),
                                      ActivityListNumbersUtils.fillHtml(email.html(), numbers),
                                      ActivityListNumbersUtils.fillText(email.text(), numbers));
  }

  private static String escape(String text) {
    return HtmlUtils.htmlEscape(text, StandardCharsets.UTF_8.name());
  }

}
