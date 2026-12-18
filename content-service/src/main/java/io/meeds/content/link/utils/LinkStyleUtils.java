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

import io.meeds.content.link.constant.LinkAlignType;
import io.meeds.content.link.constant.LinkDisplayType;
import io.meeds.content.link.constant.LinkHoverEffect;
import io.meeds.content.link.constant.LinkNamePosition;
import io.meeds.content.link.constant.LinkStyle;
import io.meeds.content.link.model.LinkSetting;

/** The looks of the Links application, and the checks of its colors and corners, which its views print as inline styles */
public class LinkStyleUtils {

  /** The corners a card had before they could be set */
  public static final String   DEFAULT_RADIUS    = "4";

  public static final String   NEW_LIST_RADIUS   = "8";

  /** Translated where the header is displayed */
  public static final String   NEW_LIST_HEADER   = "links.label.newListHeader";

  public static final int      MAX_RADIUS        = 120;

  private static final String  TRANSPARENT_ALPHA = "00";

  private static final int     RGBA_LENGTH       = 9;

  private static final Pattern COLOR_VALUE       = Pattern.compile("^#(?:[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$");

  private static final Pattern RADIUS_VALUE      = Pattern.compile("^\\d{1,3}(?:-\\d{1,3}-\\d{1,3}-\\d{1,3})?$");

  private LinkStyleUtils() {
    // Utils class
  }

  /**
   * @return what a list starts with
   */
  public static LinkSetting newLinkSetting() {
    LinkSetting setting = new LinkSetting();
    pickLayout(setting, LinkDisplayType.CARD);
    return setting;
  }

  /**
   * Gives a list the look it takes when its layout is picked, as the drawer
   * does: ItemLook.js#pickLayout in social, with Row and Column links aligned left
   */
  public static void pickLayout(LinkSetting setting, LinkDisplayType type) {
    if (!setting.isCompact()) {
      setting.setCompact(true);
      setting.setRadius(NEW_LIST_RADIUS);
      setting.setBorder(true);
      setting.setLinkColors(true);
      setting.setListInRow(true);
      setting.setHAlign(type == LinkDisplayType.CARD ? LinkAlignType.CENTER : LinkAlignType.START);
      setting.setVAlign(LinkAlignType.CENTER);
      if (isFullyTransparent(setting.getColor())) {
        setting.setColor(null);
      }
    }
    boolean cards = type == LinkDisplayType.CARD;
    setting.setType(type);
    setting.setStyle(cards ? LinkStyle.FILLED : LinkStyle.NONE);
    setting.setHoverEffect(LinkHoverEffect.NONE);
    setting.setShowIcon(true);
    setting.setIconSize(getIconSize(type));
    setting.setShowName(true);
    setting.setShowDescription(false);
    setting.setNamePosition(LinkNamePosition.BELOW);
  }

  /**
   * @return the icon size a layout starts with
   */
  public static int getIconSize(LinkDisplayType type) {
    return switch (type) {
    case CARD -> 26;
    case ROW -> 20;
    case COLUMN -> 32;
    };
  }

  /**
   * Gives a list stored before the styles the one it had, as its upgrade does
   */
  public static void completeStyle(LinkSetting setting) {
    if (setting.getStyle() == null) {
      setting.setStyle(setting.getType() == LinkDisplayType.CARD ? LinkStyle.FILLED : LinkStyle.NONE);
      setting.setLinkColors(setting.isLinkColors() || setting.getType() == LinkDisplayType.ROW);
    }
  }

  /**
   * @return the color of a list or a link, #RRGGBB or #RRGGBBAA, null when it is not one
   */
  public static String getColor(String color) {
    return color != null && COLOR_VALUE.matcher(color).matches() ? color : null;
  }

  public static boolean isFullyTransparent(String color) {
    return getColor(color) != null && color.length() == RGBA_LENGTH && color.endsWith(TRANSPARENT_ALPHA);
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
