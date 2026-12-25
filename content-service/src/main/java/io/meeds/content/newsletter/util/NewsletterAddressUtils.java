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

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.social.common.Utils;

/**
 * The address of a newsletter, as its links show it:
 * /newsletter/{address}/{date}. It is made from the name once, at creation.
 */
public final class NewsletterAddressUtils {

  /** The length of the ADDRESS column. */
  public static final int                MAX_LENGTH        = 200;

  /** What the path of every campaign's web page starts with */
  public static final String             CAMPAIGNS_PATH    = "/newsletter/";

  private static final Pattern           ADDRESS           = Pattern.compile("[a-z0-9-]{1," + MAX_LENGTH + "}");

  private static final Pattern           DAY               = Pattern.compile("\\d{4}-\\d{2}-\\d{2}(-\\d{1,9})?");

  private static final String            DEFAULT_ADDRESS   = "newsletter";

  private static final String            SEPARATOR         = "-";

  /** A creation date to the millisecond, in UTC, as a note's name carries one. */
  private static final DateTimeFormatter CREATION_TIME     = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS")
                                                                              .withZone(ZoneOffset.UTC);

  /**
   * The first path segments of the content web application: a link is
   * forwarded into it, so an address equal to one of them would be served by
   * something else.
   */
  private static final Set<String>       RESERVED_SEGMENTS = Set.of("rest",
                                                                    "images",
                                                                    "js",
                                                                    "html",
                                                                    "skin",
                                                                    "ckeditor",
                                                                    "vue-app",
                                                                    "i18n");

  private NewsletterAddressUtils() {
    // Utility class
  }

  /**
   * @param  name a newsletter's name
   * @param  now  the newsletter's creation date
   * @return      the address the name gives, within the column's length. A
   *              name that holds no letter or digit the rule keeps (one in
   *              another script, or punctuation alone) gives "newsletter-"
   *              and the creation date to the millisecond
   */
  public static String toBaseAddress(String name, Instant now) {
    String address = cut(Utils.toReadableAddress(name), MAX_LENGTH);
    return address.isEmpty() ? DEFAULT_ADDRESS + SEPARATOR + CREATION_TIME.format(now) : address;
  }

  /**
   * @param  baseAddress the address a name gives
   * @param  rank        1 for the address itself, 2 for its first suffixed
   *                       form, and so on
   * @return             the address of that rank, within the column's length:
   *                     the base, then the base cut to leave room for -2, -3…
   */
  public static String toCandidate(String baseAddress, int rank) {
    if (rank <= 1) {
      return baseAddress;
    }
    String suffix = SEPARATOR + rank;
    return cut(baseAddress, MAX_LENGTH - suffix.length()) + suffix;
  }

  /**
   * @param  address an address
   * @return         whether a newsletter may not take it, whatever the stored
   *                 ones
   */
  public static boolean isReserved(String address) {
    return RESERVED_SEGMENTS.contains(address);
  }

  private static String cut(String address, int length) {
    return StringUtils.stripEnd(StringUtils.left(address, length), SEPARATOR);
  }

  /**
   * @param  address the newsletter's address
   * @param  date    the day the campaign is sent on
   * @param  suffix  its rank among that day's campaigns, from 1
   * @return         the path of the campaign's web page
   */
  public static String toCampaignPath(String address, LocalDate date, int suffix) {
    return CAMPAIGNS_PATH + address + "/" + toCampaignDay(date, suffix);
  }

  /**
   * @param  address what may be a newsletter's address
   * @param  day     what may name one of its campaigns, null for none
   * @return         whether they are written as a campaign's path is, whatever
   *                 the stored ones: neither then holds a character an address
   *                 of the platform gives a meaning to
   */
  public static boolean isCampaignPath(String address, String day) {
    return ADDRESS.matcher(address).matches() && (day == null || DAY.matcher(day).matches());
  }

  /**
   * @param  date   the day the campaign is sent on
   * @param  suffix its rank among that day's campaigns, from 1
   * @return        what names the campaign among its newsletter's
   */
  public static String toCampaignDay(LocalDate date, int suffix) {
    return date + (suffix > 1 ? "-" + suffix : "");
  }

}
