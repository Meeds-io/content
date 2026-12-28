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
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.apache.commons.lang3.StringUtils;

/**
 * The tokens of the addresses a campaign's email carries, which open with no
 * sign-in: what each one names, signed with the campaign's secret for one
 * purpose alone. A token names its recipient by an id, never by an address.
 */
public final class NewsletterLinkUtils {

  /** Where a recipient unsubscribes, followed by their token */
  public static final String  UNSUBSCRIBE_PATH    = "/content/rest/newsletters/u/"; // NOSONAR the platform's own address

  public static final String  PICTURE_PURPOSE     = "picture";

  public static final String  UNSUBSCRIBE_PURPOSE = "unsubscribe";

  private static final String ALGORITHM           = "HmacSHA256";

  private NewsletterLinkUtils() {
    // Utility class
  }

  public static String toToken(String secret, String payload, String purpose) {
    return encode(payload.getBytes(StandardCharsets.UTF_8)) + "." + encode(sign(secret, payload, purpose));
  }

  /**
   * @return what a token names, not verified yet, null when it is no token
   */
  public static String readPayload(String token) {
    String[] parts = StringUtils.split(StringUtils.defaultString(token), '.');
    if (parts.length != 2) {
      return null;
    }
    try {
      return new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
    } catch (IllegalArgumentException _) {
      return null;
    }
  }

  /**
   * @param  secret the secret of the campaign the token names, blank for none
   * @return        whether that campaign made the token for that purpose
   */
  public static boolean isSigned(String token, String secret, String purpose) {
    String payload = readPayload(token);
    if (payload == null || StringUtils.isBlank(secret)) {
      return false;
    }
    try {
      return MessageDigest.isEqual(sign(secret, payload, purpose), Base64.getUrlDecoder().decode(StringUtils.substringAfter(token, ".")));
    } catch (IllegalArgumentException _) {
      return false;
    }
  }

  public static String encode(byte[] bytes) {
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  private static byte[] sign(String secret, String payload, String purpose) {
    try {
      Mac mac = Mac.getInstance(ALGORITHM);
      mac.init(new SecretKeySpec(Base64.getUrlDecoder().decode(secret), ALGORITHM));
      return mac.doFinal((payload + ":" + purpose).getBytes(StandardCharsets.UTF_8));
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("The address of a newsletter's email can't be signed", e);
    }
  }

}
