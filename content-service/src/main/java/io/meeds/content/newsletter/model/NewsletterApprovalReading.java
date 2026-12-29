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
 * What is read again of a campaign that waits, for its approval
 *
 * @param changed       whether a content it lists no longer exists, is a
 *                        post hidden since, is no longer open to its
 *                        audience or, for user recipients, is open to
 *                        fewer people than the campaign stores: it is then
 *                        composed again, and nothing else is read
 * @param numbered      the contents its emails show numbers of, with those
 *                        numbers as read now
 * @param closedReaders the readers a content link's title is no longer for
 */
public record NewsletterApprovalReading(boolean changed, List<NewsletterCampaignItem> numbered, List<NewsletterContentLinkReader> closedReaders) {

  /** A content the campaign lists fails what its approval asks of it */
  public static final NewsletterApprovalReading CONTENT_CHANGED = new NewsletterApprovalReading(true, List.of(), List.of());

}
