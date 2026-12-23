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

import org.apache.commons.lang3.StringUtils;

/**
 * The names of the pages of the module's site: a newsletter's pages, and the
 * managers' drafts of them, start with {@code nl<id>}, then layout's suffix.
 */
public final class NewsletterPageUtils {

  /** The prefix of a newsletter's page names */
  public static final String PAGE_PREFIX    = "nl";

  /** The most digits a newsletter's id is read with */
  private static final int   MAX_ID_DIGITS  = 18;

  private NewsletterPageUtils() {
    // Utility class
  }

  /**
   * @param  pageName a page of the module's site, a manager's draft of one
   *                    included
   * @return          the id the name carries ({@code nl<id>} up to its first
   *                  {@code _}), 0 for a name carrying none
   */
  public static long getNewsletterId(String pageName) {
    if (pageName == null || !pageName.startsWith(PAGE_PREFIX)) {
      return 0;
    }
    int end = pageName.indexOf('_');
    String id = end < 0 ? pageName.substring(PAGE_PREFIX.length()) : pageName.substring(PAGE_PREFIX.length(), end);
    if (id.isEmpty() || id.length() > MAX_ID_DIGITS || !StringUtils.isNumeric(id)) {
      return 0;
    }
    return Long.parseLong(id);
  }

}
