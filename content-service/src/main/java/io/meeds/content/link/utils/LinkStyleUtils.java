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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
package io.meeds.content.link.utils;

import java.util.Arrays;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Checks the colors and corners of the Links application, which its views print as inline styles */
public class LinkStyleUtils {

  /** The corners a card had before they could be set */
  public static final String   DEFAULT_RADIUS    = "4";

  public static final String   NEW_LIST_RADIUS   = "8";

  public static final int      MAX_RADIUS        = 120;

  private static final Pattern LINK_COLOR_VALUE  = Pattern.compile("^#[0-9A-Fa-f]{6}$");

  private static final Pattern COLOR_VALUE       = Pattern.compile("^#(?:[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$");

  private static final Pattern RADIUS_VALUE      = Pattern.compile("^\\d{1,3}(?:-\\d{1,3}-\\d{1,3}-\\d{1,3})?$");

  private LinkStyleUtils() {
    // Utils class
  }

  /**
   * @return the color of a link, #RRGGBB, null when it is not one
   */
  public static String getLinkColor(String color) {
    return color != null && LINK_COLOR_VALUE.matcher(color).matches() ? color : null;
  }

  /**
   * @return the color of a list, #RRGGBB or #RRGGBBAA, null when it is not one
   */
  public static String getColor(String color) {
    return color != null && COLOR_VALUE.matcher(color).matches() ? color : null;
  }

  /**
   * @return one radius in pixels, or the four corners joined by '-', top left
   *         first then clockwise, null when it is neither or one is over
   *         {@link #MAX_RADIUS}
   */
  public static String getRadius(String radius) {
    if (radius == null || !RADIUS_VALUE.matcher(radius).matches()) {
      return null;
    }
    int[] corners = Arrays.stream(radius.split("-")).mapToInt(Integer::parseInt).toArray();
    return Arrays.stream(corners).allMatch(corner -> corner <= MAX_RADIUS) ?
                                                                           Arrays.stream(corners)
                                                                                 .mapToObj(String::valueOf)
                                                                                 .collect(Collectors.joining("-")) :
                                                                           null;
  }

}
