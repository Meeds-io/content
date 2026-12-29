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
 * The campaign of a newsletter that waits for an approval, as the row of its
 * managers' list names it: the one their approval or their cancellation acts
 * on.
 *
 * @param id      the campaign
 * @param date    the day of the occurrence it was made for, in the time
 *                  zone schedules are read in, as yyyy-MM-dd
 * @param warning what its managers are warned of before they approve it: an
 *                  Activity List with no space or news target selected, or
 *                  Activity Lists that had nothing new to list; null for
 *                  nothing
 */
public record NewsletterWaitingCampaignRestEntity(long id, String date, NewsletterContentWarning warning) {
}
