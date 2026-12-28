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

/**
 * What a newsletter's managers are told when a scheduled campaign is not sent
 */
public enum NewsletterSkipNotice {
  /** Nothing its Activity Lists admit was published in their period */
  NOTHING_PUBLISHED,
  /** Contents were published in the period, and its Activity Lists could show none of them to those it is read for */
  NOTHING_OPEN,
  /** An Activity List stopped at its bound before finding a content */
  LIST_CUT,
  /** Who answers for its content no longer manages the newsletter: a manager saves its design */
  NOT_MANAGED,
  /** It could not be prepared */
  FAILED;

  /**
   * @param  reason  why the campaign was skipped
   * @param  managed whether who answers for the newsletter's content still
   *                   manages it
   * @return         what to tell
   */
  public static NewsletterSkipNotice of(CampaignSkipReason reason, boolean managed) {
    return switch (reason) {
    case NOTHING_PUBLISHED -> NOTHING_PUBLISHED;
    case NOTHING_OPEN -> NOTHING_OPEN;
    case LIST_CUT -> LIST_CUT;
    case FAILED -> managed ? FAILED : NOT_MANAGED;
    };
  }

}
