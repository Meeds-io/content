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

import java.time.Instant;

import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.NewsletterSendingMode;

/**
 * A campaign or a test to prepare
 *
 * @param id           the campaign or test
 * @param newsletterId the newsletter it shows
 * @param kind         whether it is a campaign or a test
 * @param requesterId  the social identity id of the manager who asked for it;
 *                       for a campaign its newsletter's schedule made, the
 *                       newsletter's creator
 * @param secret       signs the addresses its email holds
 * @param scheduledRun the occurrence of the schedule it was made for, null
 *                       for a campaign asked for and for a test
 * @param mode         what becomes of a scheduled campaign once prepared,
 *                       null with no occurrence
 */
public record NewsletterPreparation(long id,
                                    long newsletterId,
                                    CampaignKind kind,
                                    long requesterId,
                                    String secret,
                                    Instant scheduledRun,
                                    NewsletterSendingMode mode) {

  /**
   * @return whether its newsletter's schedule made it
   */
  public boolean isScheduled() {
    return scheduledRun != null;
  }

}
