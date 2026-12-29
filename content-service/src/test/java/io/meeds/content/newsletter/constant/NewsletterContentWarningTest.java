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
package io.meeds.content.newsletter.constant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class NewsletterContentWarningTest {

  /** A list that names nothing to read never lists anything: it is told whatever the other lists list */
  @Test
  void testAMissingSelectionIsToldFirst() {
    for (boolean emptyPeriod : new boolean[] { false, true }) {
      for (boolean listed : new boolean[] { false, true }) {
        assertEquals(NewsletterContentWarning.NO_SELECTION, NewsletterContentWarning.of(true, emptyPeriod, listed), emptyPeriod + " " + listed);
      }
    }
  }

  @Test
  void testNothingNewIsToldWhenAPeriodListsNothingAndNoListListsAContent() {
    assertEquals(NewsletterContentWarning.NOTHING_NEW, NewsletterContentWarning.of(false, true, false));
    // A list lists a content, one of selected contents included
    assertNull(NewsletterContentWarning.of(false, true, true));
  }

  /** No list of a period lists nothing: with selected contents alone, or with no list, there is nothing new to miss */
  @Test
  void testNoListOfAPeriodNeverWarns() {
    assertNull(NewsletterContentWarning.of(false, false, false));
    assertNull(NewsletterContentWarning.of(false, false, true));
  }

}
