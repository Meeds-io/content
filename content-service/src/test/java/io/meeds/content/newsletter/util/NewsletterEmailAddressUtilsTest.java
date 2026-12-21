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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class NewsletterEmailAddressUtilsTest {

  @Test
  void testOneAddressIsAccepted() {
    assertTrue(NewsletterEmailAddressUtils.isValid("john.smith@example.com"));
    assertTrue(NewsletterEmailAddressUtils.isValid("John.Smith+news@Example.COM"));
  }

  /**
   * A group parses as one address and is sent to every one of its members.
   */
  @Test
  void testAGroupIsRefused() {
    assertFalse(NewsletterEmailAddressUtils.isValid("team: john@example.com, mary@example.com;"));
    assertFalse(NewsletterEmailAddressUtils.isValid("undisclosed-recipients:;"));
  }

  @Test
  void testADisplayNameACommentOrBracketsAreRefused() {
    assertFalse(NewsletterEmailAddressUtils.isValid("John Smith <john@example.com>"));
    assertFalse(NewsletterEmailAddressUtils.isValid("<john@example.com>"));
    assertFalse(NewsletterEmailAddressUtils.isValid("john@example.com (John)"));
  }

  @Test
  void testSeveralAddressesInOneValueAreRefused() {
    assertFalse(NewsletterEmailAddressUtils.isValid("john@example.com, mary@example.com"));
    assertFalse(NewsletterEmailAddressUtils.isValid("john@example.com mary@example.com"));
  }

  @Test
  void testAnAddressWithNoDomainOrNoNameIsRefused() {
    assertFalse(NewsletterEmailAddressUtils.isValid("john"));
    assertFalse(NewsletterEmailAddressUtils.isValid("@example.com"));
    assertFalse(NewsletterEmailAddressUtils.isValid(""));
    assertFalse(NewsletterEmailAddressUtils.isValid(null));
  }

  @Test
  void testAnAddressOfMoreThan254CharactersIsRefused() {
    String domain = "@example.com";
    assertTrue(NewsletterEmailAddressUtils.isValid("a".repeat(254 - domain.length()) + domain));
    assertFalse(NewsletterEmailAddressUtils.isValid("a".repeat(255 - domain.length()) + domain));
  }

  @Test
  void testAnAddressOutsideAsciiIsRefused() {
    assertFalse(NewsletterEmailAddressUtils.isValid("jérôme@example.com"));
    assertFalse(NewsletterEmailAddressUtils.isValid("john@exämple.com"));
  }

}
