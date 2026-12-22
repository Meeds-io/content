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

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;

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

  public static final int      MIN_ICON_SIZE     = 12;

  public static final int      MAX_ICON_SIZE     = 80;

  /** A color that draws no fill, and leaves an icon the page's color */
  public static final String   NO_FILL_COLOR     = "#00000000";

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
    setNewLook(setting);
    return setting;
  }

  /**
   * Gives a list the look of a new list of Cards, keeping its links
   */
  public static void setNewLook(LinkSetting setting) {
    setting.setRadius(NEW_LIST_RADIUS);
    setting.setBorder(true);
    setting.setLinkColors(true);
    setting.setListInRow(true);
    setting.setColor(null);
    setting.setHAlign(LinkAlignType.START);
    setting.setVAlign(LinkAlignType.CENTER);
    pickLayout(setting, LinkDisplayType.CARD);
  }

  /**
   * Gives a list the look it takes when its layout is picked, as the drawer
   * does: ItemLook.js#pickLayout in social
   */
  public static void pickLayout(LinkSetting setting, LinkDisplayType type) {
    boolean cards = type == LinkDisplayType.CARD;
    setting.setType(type);
    if (NO_FILL_COLOR.equalsIgnoreCase(setting.getColor())) {
      // The no-fill of a list saved before the looks would draw new Cards as former ones
      setting.setColor(null);
    }
    if (type == LinkDisplayType.COLUMN) {
      // The drawer offers no alignment for a column
      setting.setHAlign(LinkAlignType.START);
      setting.setVAlign(LinkAlignType.CENTER);
    }
    setting.setStyle(cards ? LinkStyle.FILLED : LinkStyle.NONE);
    setting.setHoverEffect(cards ? LinkHoverEffect.SHINE : LinkHoverEffect.NONE);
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
   * A list saved before the looks keeps its older cards until a write changes
   * its style, its color or its display: an edit of any other look value is
   * stored beside them, with no style and no color
   *
   * @param stored the list as stored
   * @param savedBefore whether it was saved before the looks: no style, and
   *          links
   * @param written the list a write sends
   * @return whether the write keeps the style and the color unstored
   */
  public static boolean keepsFormerLook(LinkSetting stored, boolean savedBefore, LinkSetting written) {
    if (!savedBefore) {
      return false;
    }
    LinkSetting read = stored.clone();
    resolveLook(read, true);
    return ObjectUtils.defaultIfNull(written.getType(), LinkDisplayType.ROW) == ObjectUtils.defaultIfNull(read.getType(),
                                                                                                         LinkDisplayType.ROW)
           && written.getStyle() == read.getStyle()
           && StringUtils.equalsIgnoreCase(StringUtils.defaultIfBlank(written.getColor(), null), read.getColor());
  }

  /**
   * Leaves the style and the color of a list to write unstored, the marker of a
   * list saved before the looks
   */
  public static void keepFormerLook(LinkSetting setting) {
    setting.setStyle(null);
    setting.setColor(null);
  }

  /**
   * Gives each look value a list does not store, or stores invalid, the one
   * that draws the list as it was before the looks, per display. A list saved
   * before them with no link yet opens as a new list of Cards.
   *
   * @param setting a list as stored
   * @param hasLinks whether the list has links
   */
  public static void resolveLook(LinkSetting setting, boolean hasLinks) {
    sanitizeLook(setting);
    if (setting.getStyle() == null && !hasLinks) {
      setNewLook(setting);
      return;
    }
    LinkDisplayType type = setting.getType() == null ? LinkDisplayType.ROW : setting.getType();
    boolean savedBefore = setting.getStyle() == null;
    if (savedBefore) {
      setting.setStyle(type == LinkDisplayType.ROW ? LinkStyle.NONE : LinkStyle.FILLED);
      // The cards and lines had no fill: a null color is the branding's only on a list saved since
      setting.setColor(StringUtils.defaultIfBlank(setting.getColor(), NO_FILL_COLOR));
    }
    setting.setLinkColors(setting.getLinkColors() == null ? type == LinkDisplayType.ROW : setting.getLinkColors());
    // The cards of then had a faint outline
    setting.setBorder(setting.getBorder() == null ? savedBefore && type == LinkDisplayType.CARD : setting.getBorder());
    setting.setRadius(StringUtils.defaultIfBlank(setting.getRadius(), DEFAULT_RADIUS));
    setting.setNamePosition(setting.getNamePosition() == null ? LinkNamePosition.INSIDE : setting.getNamePosition());
    if (setting.getHoverEffect() == null) {
      // The cards of then rose on hover
      setting.setHoverEffect(type == LinkDisplayType.CARD ? LinkHoverEffect.LIFT : LinkHoverEffect.NONE);
    }
    setting.setListInRow(setting.getListInRow() == null || setting.getListInRow());
  }

  /**
   * Unsets a color or corners a list stores that are not accepted, and an icon
   * size out of range: the import of a page's data stores them so rather than
   * refusing it
   */
  public static void sanitizeLook(LinkSetting setting) {
    setting.setColor(getColor(setting.getColor()));
    setting.setRadius(getRadius(setting.getRadius()));
    if (!isIconSize(setting.getIconSize())) {
      setting.setIconSize(0);
    }
  }

  /**
   * @return whether an icon size is accepted: 0 is the size of a list saved
   *         before it could be set
   */
  public static boolean isIconSize(int iconSize) {
    return iconSize == 0 || (iconSize >= MIN_ICON_SIZE && iconSize <= MAX_ICON_SIZE);
  }

  /**
   * @return the color of a list or a link, #RRGGBB or #RRGGBBAA, null when it is not one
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
