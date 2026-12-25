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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.function.Function;

import org.junit.jupiter.api.Test;

import io.meeds.content.activitylist.model.ActivityListItemNumbers;
import io.meeds.content.activitylist.model.ActivityListSelection;

class ActivityListNumbersUtilsTest {

  private static final Function<ActivityListSelection, ActivityListItemNumbers> NUMBERS =
                                                                                        item -> "7".equals(item.objectId()) ? new ActivityListItemNumbers(24, 8) : null;

  @Test
  void testTheNumbersAreWrittenInTheLabelEscapedInHtmlOnly() {
    String slot = ActivityListNumbersUtils.toSlot("news", "7", "{0} <b>r\u00e9actions</b> $1, {1}");
    assertEquals("a 24 &lt;b&gt;r\u00e9actions&lt;/b&gt; $1, 8 b", ActivityListNumbersUtils.fillHtml("a " + slot + " b", NUMBERS));
    assertEquals("a 24 <b>r\u00e9actions</b> $1, 8 b", ActivityListNumbersUtils.fillText("a " + slot + " b", NUMBERS));
  }

  /** Someone may type one in a title: it names nothing the email lists, or is not one */
  @Test
  void testAPlaceThatCantBeReadOrWhoseItemHasNoNumbersShowsNothing() {
    assertEquals("ab", ActivityListNumbersUtils.fillText("a" + ActivityListNumbersUtils.toSlot("news", "8", "{0}") + "b", NUMBERS));
    assertEquals("ab", ActivityListNumbersUtils.fillHtml("a[[activity-numbers:x.x.x]]b", NUMBERS));
    assertEquals("", ActivityListNumbersUtils.fillText(null, NUMBERS));
  }

}
