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

import org.apache.commons.lang3.StringUtils;

import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;

/**
 * The email addresses a newsletter accepts among its recipients.
 */
public final class NewsletterEmailAddressUtils {

  /** The length of the ADDRESS column, the longest address an email carries. */
  public static final int MAX_LENGTH = 254;

  private NewsletterEmailAddressUtils() {
    // Utility class
  }

  /**
   * One address and nothing else: no display name, no comment, no list, no
   * group, whose parsing gives one address while a sending reaches every
   * member.
   *
   * @param  value an address as typed, already trimmed
   * @return       whether a newsletter accepts it
   */
  public static boolean isValid(String value) {
    if (StringUtils.isBlank(value) || value.length() > MAX_LENGTH || !StandardCharsets.US_ASCII.newEncoder().canEncode(value)) {
      return false;
    }
    try {
      InternetAddress address = new InternetAddress(value, true);
      return !address.isGroup() && address.getPersonal() == null && value.equals(address.getAddress());
    } catch (AddressException e) {
      return false;
    }
  }

}
