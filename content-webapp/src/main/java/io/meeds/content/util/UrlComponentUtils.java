/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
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
package io.meeds.content.util;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * The address that a page announces to the browser and the one that its script
 * asks are compared character by character: both encode a name the same way.
 */
public final class UrlComponentUtils {

  private UrlComponentUtils() {
    // Utility class
  }

  /**
   * @param  value a name to put in an address
   * @return       the name as encodeURIComponent of the browser encodes it
   */
  public static String encodeUrlComponent(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8)
                     .replace("+", "%20")
                     .replace("%21", "!")
                     .replace("%27", "'")
                     .replace("%28", "(")
                     .replace("%29", ")")
                     .replace("%7E", "~");
  }

}
