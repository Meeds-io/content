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
 * A sent campaign as a row of its readers' list.
 *
 * @param campaign       the campaign
 * @param newsletter     its newsletter, possibly deleted since
 * @param audience       the audience it was sent to
 * @param emailsCount    how many of the newsletter's email addresses are
 *                       subscribed now, not when it was sent
 * @param campaignsCount how many campaigns of the newsletter the reader reads
 * @param manager        whether the reader manages the newsletter, which is not
 *                         deleted
 * @param deletable      whether the reader may delete the campaign: they
 *                         manage its newsletter, deleted or not
 */
public record NewsletterCampaignSummary(NewsletterCampaign campaign,
                                        Newsletter newsletter,
                                        List<NewsletterAudience> audience,
                                        long emailsCount,
                                        long campaignsCount,
                                        boolean manager,
                                        boolean deletable) {
}
