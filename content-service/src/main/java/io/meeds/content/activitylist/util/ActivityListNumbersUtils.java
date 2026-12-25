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
package io.meeds.content.activitylist.util;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;
import org.springframework.web.util.HtmlUtils;

import io.meeds.content.activitylist.model.ActivityListItemNumbers;
import io.meeds.content.activitylist.model.ActivityListSelection;

/**
 * The place of an item's numbers in a text rendered once and read later: it
 * names the item and holds the label the numbers are written in. One that
 * can't be read, or whose item has no numbers, shows nothing: someone may type
 * one in a title, so its reader answers for the items it listed only.
 */
public final class ActivityListNumbersUtils {

  private static final String  PREFIX = "[[activity-numbers:";

  private static final Pattern SLOT   = Pattern.compile("\\[\\[activity-numbers:([\\w-]+)\\.([\\w-]+)\\.([\\w-]+)]]");

  private ActivityListNumbersUtils() {
    // Utility class
  }

  /**
   * @param label the text the numbers are written in, {0} for the reactions
   *                and {1} for the comments
   */
  public static String toSlot(String objectType, String objectId, String label) {
    return toSlotStart(objectType, objectId) + encode(label) + "]]";
  }

  /**
   * @return whether the text holds a place for the item's numbers
   */
  public static boolean hasSlot(String text, ActivityListSelection item) {
    return StringUtils.contains(text, toSlotStart(item.objectType(), item.objectId()));
  }

  /**
   * @param  html    an HTML text
   * @param  numbers an item's numbers, null for none
   * @return         the HTML with the numbers written
   */
  public static String fillHtml(String html, Function<ActivityListSelection, ActivityListItemNumbers> numbers) {
    return fill(html, slot -> HtmlUtils.htmlEscape(toText(slot, numbers), StandardCharsets.UTF_8.name()));
  }

  /**
   * @param  text    a plain text
   * @param  numbers an item's numbers, null for none
   * @return         the text with the numbers written
   */
  public static String fillText(String text, Function<ActivityListSelection, ActivityListItemNumbers> numbers) {
    return fill(text, slot -> toText(slot, numbers));
  }

  private static String fill(String value, Function<MatchResult, String> shown) {
    return SLOT.matcher(StringUtils.defaultString(value)).replaceAll(slot -> Matcher.quoteReplacement(shown.apply(slot)));
  }

  private static String toText(MatchResult slot, Function<ActivityListSelection, ActivityListItemNumbers> numbers) {
    try {
      ActivityListItemNumbers shown = numbers.apply(new ActivityListSelection(decode(slot.group(1)), decode(slot.group(2))));
      return shown == null ? ""
                           : decode(slot.group(3)).replace("{0}", String.valueOf(shown.reactions())).replace("{1}", String.valueOf(shown.comments()));
    } catch (IllegalArgumentException _) {
      return "";
    }
  }

  private static String toSlotStart(String objectType, String objectId) {
    return PREFIX + encode(objectType) + "." + encode(objectId) + ".";
  }

  private static String encode(String value) {
    return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
  }

  private static String decode(String value) {
    return new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
  }

}
