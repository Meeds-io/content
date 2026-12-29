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
 * What a newsletter's managers are warned of before a campaign leaves: it is
 * sent whatever its Activity Lists list. One warning at a time, the missing
 * selection first.
 */
public enum NewsletterContentWarning {
  /** An Activity List that lists a period has no space selected, nor, for one of articles, a news target */
  NO_SELECTION,
  /** An Activity List lists a period, and no Activity List lists a content */
  NOTHING_NEW;

  /**
   * The one rule the preparation, the notice before an occurrence and the
   * sending's confirmation read
   *
   * @param  noSelection whether an Activity List that lists a period names
   *                       nothing to read
   * @param  emptyPeriod whether an Activity List lists nothing of its period
   * @param  listed      whether an Activity List lists a content, one of
   *                       selected contents included
   * @return             what to warn of, null for nothing: a newsletter with
   *                     no Activity List of a period never warns
   */
  public static NewsletterContentWarning of(boolean noSelection, boolean emptyPeriod, boolean listed) {
    if (noSelection) {
      return NO_SELECTION;
    }
    return emptyPeriod && !listed ? NOTHING_NEW : null;
  }

}
