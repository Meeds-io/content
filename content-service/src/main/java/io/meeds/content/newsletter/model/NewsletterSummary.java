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

import java.io.Serializable;
import java.util.List;

/**
 * A newsletter as a row of the managers' list.
 *
 * @param newsletter     the newsletter
 * @param audience       its audience rows
 * @param emailsCount    how many of its email addresses did not unsubscribe
 * @param campaignsCount how many campaigns it has sent
 * @param waiting        its campaign that waits for an approval, the one
 *                         prepared first of several; null when none waits
 * @param lastCampaign   the campaign it sent last, null when it sent none
 */
public record NewsletterSummary(Newsletter newsletter,
                                List<NewsletterAudience> audience,
                                long emailsCount,
                                long campaignsCount,
                                NewsletterWaitingCampaign waiting,
                                NewsletterCampaign lastCampaign)
    implements Serializable {
}
