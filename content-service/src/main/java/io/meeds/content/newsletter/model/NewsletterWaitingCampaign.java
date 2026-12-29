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
import java.time.Instant;
import java.time.LocalDate;

import io.meeds.content.newsletter.constant.NewsletterContentWarning;

/**
 * The campaign of a newsletter that waits for an approval: of several, the
 * one prepared first
 *
 * @param id           the campaign
 * @param newsletterId its newsletter
 * @param campaignDate the day it was made, which its approval replaces by
 *                       the day it is sent
 * @param scheduledRun the occurrence of its newsletter's schedule it was
 *                       made for: made late, after the platform was
 *                       stopped, it is dated a later day than that one
 * @param warning      what its managers are warned of before they approve
 *                       it, null for nothing
 */
public record NewsletterWaitingCampaign(long id,
                                        long newsletterId,
                                        LocalDate campaignDate,
                                        Instant scheduledRun,
                                        NewsletterContentWarning warning)
    implements Serializable {
}
