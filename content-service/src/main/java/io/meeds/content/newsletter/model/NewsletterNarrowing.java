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
package io.meeds.content.newsletter.model;

import java.util.List;

/**
 * What a turn read again of a campaign's contents, where it is narrower than
 * stored
 *
 * @param items   the items with their narrower access
 * @param closed  the ids of the items its email addresses no longer receive
 * @param readers the readers a content link's title is no longer for
 */
public record NewsletterNarrowing(List<NewsletterCampaignItem> items, List<Long> closed, List<NewsletterContentLinkReader> readers) {

  public boolean isEmpty() {
    return items.isEmpty() && closed.isEmpty() && readers.isEmpty();
  }

}
