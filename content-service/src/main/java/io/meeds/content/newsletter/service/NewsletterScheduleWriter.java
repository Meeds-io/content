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
package io.meeds.content.newsletter.service;

import java.time.Instant;
import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import io.meeds.common.ContainerTransactional;
import io.meeds.content.newsletter.constant.NewsletterSendingMode;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;

/**
 * The writes of a newsletter's schedule, each in a transaction of its own
 * that commits or leaves nothing. Its public methods only open the
 * transaction: what they write is in the methods the tests call.
 */
@Component
public class NewsletterScheduleWriter {

  @Autowired
  private NewsletterStorage         newsletterStorage;

  @Autowired
  private NewsletterCampaignStorage newsletterCampaignStorage;

  /**
   * Claims an occurrence and stores its campaign, or writes nothing
   *
   * @return the campaign's id, 0 when the occurrence was not this call's to
   *         claim
   */
  @ContainerTransactional(atomic = true)
  public long claimRun(long newsletterId, // NOSONAR an occurrence and what its campaign is made of
                       Instant dueRun,
                       Instant run,
                       Instant nextRun,
                       long requesterId,
                       String secret,
                       LocalDate date,
                       int suffix) {
    return claim(newsletterId, dueRun, run, nextRun, requesterId, secret, date, suffix, Instant.now());
  }

  /**
   * @param  newsletterId the newsletter
   * @param  run          its next run as read
   * @return              whether this call recorded that its managers are
   *                      told of that run
   */
  @ContainerTransactional(atomic = true)
  public boolean markNoticed(long newsletterId, Instant run) {
    return newsletterStorage.markNoticed(newsletterId, run);
  }

  /**
   * The deciding statement comes first: the newsletter's next run moves from
   * the one read as due to the one that follows the occurrence claimed. Only
   * the call it answers stores the campaign, and a campaign the database
   * refuses, its place of the day taken in between, takes the claim back with
   * it. What becomes of the campaign once prepared is read after that
   * statement, from the row it wrote: a mode a manager saved since the
   * occurrence was read as due is the one the campaign takes.
   */
  long claim(long newsletterId, // NOSONAR an occurrence and what its campaign is made of
             Instant dueRun,
             Instant run,
             Instant nextRun,
             long requesterId,
             String secret,
             LocalDate date,
             int suffix,
             Instant now) {
    if (!newsletterStorage.claimRun(newsletterId, dueRun, nextRun)) {
      return 0;
    }
    NewsletterSendingMode mode = newsletterStorage.getScheduleMode(newsletterId);
    if (mode == null) {
      throw new IllegalStateException(String.format("Newsletter %s is scheduled with no sending mode", newsletterId));
    }
    return newsletterCampaignStorage.createScheduledCampaign(newsletterId, run, mode, requesterId, secret, date, suffix, now);
  }

}
