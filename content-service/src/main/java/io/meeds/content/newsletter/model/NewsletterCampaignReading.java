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
 * What one reader gets on a campaign's web page
 *
 * @param newsletterName the newsletter's name
 * @param campaign       the campaign read
 * @param html           its HTML, for that reader
 * @param campaigns      the newsletter's campaigns they read, newest first, the
 *                         one read among them
 */
public record NewsletterCampaignReading(String newsletterName, NewsletterCampaign campaign, String html, List<NewsletterCampaign> campaigns) {
}
