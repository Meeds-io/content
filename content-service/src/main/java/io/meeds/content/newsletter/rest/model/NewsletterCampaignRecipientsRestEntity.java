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
package io.meeds.content.newsletter.rest.model;

import io.meeds.content.newsletter.constant.NewsletterContentWarning;

/**
 * What a manager is told as they confirm the approval of a campaign that
 * waits
 *
 * @param count          how many users and email addresses it reaches
 * @param warning        what its preparation found that they are warned
 *                         of, null for nothing
 * @param publicAudience whether the audience it was prepared for is Public:
 *                         with no address, it is then published for anyone
 *                         who has its link, and sent to no one
 */
public record NewsletterCampaignRecipientsRestEntity(long count, NewsletterContentWarning warning, boolean publicAudience) {
}
