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
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.lang3.StringUtils;
import org.springframework.web.util.HtmlUtils;

import org.exoplatform.services.security.Identity;

import io.meeds.content.newsletter.constant.ContentLinkReaderKind;
import io.meeds.content.newsletter.model.NewsletterComposedLink;
import io.meeds.content.newsletter.model.NewsletterContentLink;
import io.meeds.content.newsletter.model.NewsletterContentLinkReader;
import io.meeds.content.newsletter.model.NewsletterContentLinkVersions;
import io.meeds.content.newsletter.model.NewsletterEmailContent;

/**
 * Writes the links to contents of the platform in an email: for one reader,
 * or as a placeholder that holds what each reader may get.
 */
public final class NewsletterContentLinkUtils {

  private static final String  PREFIX      = "[[content-link:";

  /** What a prefix typed in a block is written as: a placeholder is only ever the module's */
  private static final String  TYPED       = "[ [content-link:";

  private static final Pattern PLACEHOLDER = Pattern.compile("\\[\\[content-link:([\\w.-]+)]]");

  private static final int     FIELDS      = 6;

  private NewsletterContentLinkUtils() {
    // Utility class
  }

  /**
   * @param  email a composed email
   * @param  links the links it holds
   * @return       the email for an address: a test's
   */
  public static NewsletterEmailContent toPublicEmail(NewsletterEmailContent email, List<NewsletterComposedLink> links) {
    String html = email.html();
    String text = email.text();
    for (NewsletterComposedLink link : links) {
      NewsletterContentLink shown = link.versions().toPublicLink();
      html = html.replace(link.reference(), toHtml(shown));
      text = text.replace(link.reference(), toText(shown));
    }
    return new NewsletterEmailContent(email.subject(), html, text);
  }

  /**
   * @param  email a composed email
   * @param  links the links it holds
   * @return       the email as a campaign stores it, each link a placeholder
   */
  public static NewsletterEmailContent toStoredEmail(NewsletterEmailContent email, List<NewsletterComposedLink> links) {
    String html = email.html().replace(PREFIX, TYPED);
    String text = email.text().replace(PREFIX, TYPED);
    for (NewsletterComposedLink link : links) {
      String placeholder = toPlaceholder(link.versions());
      html = html.replace(link.reference(), placeholder);
      text = text.replace(link.reference(), placeholder);
    }
    return new NewsletterEmailContent(email.subject(), html, text);
  }

  /**
   * @param  email   an email as a campaign stores it
   * @param  version what one reader gets of a link
   * @return         the email for that reader
   */
  public static NewsletterEmailContent toReaderEmail(NewsletterEmailContent email,
                                                     Function<NewsletterContentLinkVersions, NewsletterContentLink> version) {
    return new NewsletterEmailContent(email.subject(),
                                      replace(email.html(), version.andThen(NewsletterContentLinkUtils::toHtml)),
                                      replace(email.text(), version.andThen(NewsletterContentLinkUtils::toText)));
  }

  /**
   * @param  email    an email as a campaign stores it
   * @param  readers  who the title of each link is for
   * @param  identity a user's memberships, read now
   * @return          the email for that user: each link its title when a
   *                  reader admits them, else its mark
   */
  public static NewsletterEmailContent toUserEmail(NewsletterEmailContent email, List<NewsletterContentLinkReader> readers, Identity identity) {
    return toAdmittedEmail(email,
                           readers.stream()
                                  .filter(reader -> reader.kind() == ContentLinkReaderKind.ALL_USERS
                                                    || reader.kind() == ContentLinkReaderKind.GROUP && identity.isMemberOf(reader.reader()))
                                  .toList(),
                           NewsletterContentLinkVersions::toUsersLink);
  }

  /**
   * @param  email   an email as a campaign stores it
   * @param  readers who the title of each link is for
   * @return         the email for anyone: each link its title when it opens
   *                 without signing in, else its mark
   */
  public static NewsletterEmailContent toAnyoneEmail(NewsletterEmailContent email, List<NewsletterContentLinkReader> readers) {
    return toAdmittedEmail(email,
                           readers.stream().filter(reader -> reader.kind() == ContentLinkReaderKind.ADDRESS).toList(),
                           NewsletterContentLinkVersions::toPublicLink);
  }

  private static NewsletterEmailContent toAdmittedEmail(NewsletterEmailContent email,
                                                        List<NewsletterContentLinkReader> admitting,
                                                        Function<NewsletterContentLinkVersions, NewsletterContentLink> title) {
    return toReaderEmail(email, link -> admitting.stream().anyMatch(reader -> isOf(reader, link)) ? title.apply(link) : link.toMark());
  }

  private static boolean isOf(NewsletterContentLinkReader reader, NewsletterContentLinkVersions link) {
    return reader.objectType().equals(link.objectType()) && reader.objectId().equals(link.objectId());
  }

  private static String replace(String value, Function<NewsletterContentLinkVersions, String> shown) {
    return PLACEHOLDER.matcher(StringUtils.defaultString(value))
                      .replaceAll(match -> Matcher.quoteReplacement(shown.apply(toVersions(match.group(1)))));
  }

  private static String toPlaceholder(NewsletterContentLinkVersions versions) {
    return Stream.of(versions.objectType(),
                     versions.objectId(),
                     versions.mark(),
                     versions.title(),
                     versions.usersAddress(),
                     versions.publicAddress())
                 .map(field -> Base64.getUrlEncoder()
                                     .withoutPadding()
                                     .encodeToString(StringUtils.defaultString(field).getBytes(StandardCharsets.UTF_8)))
                 .collect(Collectors.joining(".", PREFIX, "]]"));
  }

  private static NewsletterContentLinkVersions toVersions(String placeholder) {
    String[] fields = placeholder.split("\\.", -1);
    if (fields.length != FIELDS) {
      throw new IllegalStateException("A content link of the campaign can't be read");
    }
    String[] values = Stream.of(fields).map(field -> new String(Base64.getUrlDecoder().decode(field), StandardCharsets.UTF_8)).toArray(String[]::new);
    return new NewsletterContentLinkVersions(values[0],
                                             values[1],
                                             values[2],
                                             values[3],
                                             StringUtils.trimToNull(values[4]),
                                             StringUtils.trimToNull(values[5]));
  }

  private static String toHtml(NewsletterContentLink link) {
    String text = escape(StringUtils.defaultIfBlank(link.text(), link.address()));
    return link.address() == null ? text
                                  : String.format("<a href=\"%s\" rel=\"noopener noreferrer\">%s</a>", escape(link.address()), text);
  }

  private static String toText(NewsletterContentLink link) {
    if (link.address() == null) {
      return link.text();
    }
    return StringUtils.isBlank(link.text()) ? link.address() : link.text() + " (" + link.address() + ")";
  }

  private static String escape(String text) {
    return HtmlUtils.htmlEscape(StringUtils.defaultString(text), StandardCharsets.UTF_8.name());
  }

}
