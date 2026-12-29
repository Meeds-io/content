/*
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

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class UrlComponentUtilsTest {

  // the second column is what encodeURIComponent answers for the first
  @ParameterizedTest
  @CsvSource(quoteCharacter = '"', value = {
    "news_1767000000000, news_1767000000000",
    "Untitled-42.a, Untitled-42.a",
    "a b, a%20b",
    "a+b, a%2Bb",
    "a%b, a%25b",
    "a%2Bb, a%252Bb",
    "a[b]|c, a%5Bb%5D%7Cc",
    "a?b#c, a%3Fb%23c",
    "a/b\\c, a%2Fb%5Cc",
    "a&b=c;d:e@f$g, a%26b%3Dc%3Bd%3Ae%40f%24g",
    "a<b>c^d`e{f}, a%3Cb%3Ec%5Ed%60e%7Bf%7D",
    "-_.!~*'(), -_.!~*'()",
    "\u00e9t\u00e9, %C3%A9t%C3%A9",
    "\u65e5\u672c, %E6%97%A5%E6%9C%AC",
    "\ud83d\ude00, %F0%9F%98%80",
  })
  void aNameIsEncodedAsTheBrowserEncodesIt(String name, String encoded) {
    assertEquals(encoded, UrlComponentUtils.encodeUrlComponent(name));
  }

}
