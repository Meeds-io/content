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
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import io.meeds.common.ContainerTransactional;
import io.meeds.content.newsletter.constant.CampaignSkipReason;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;

/**
 * Moves a campaign through its preparation and its sending, each move one
 * transaction. No composition and no mail runs in one.
 */
@Component
public class NewsletterCampaignWriter {

  @Autowired
  private NewsletterCampaignStorage newsletterCampaignStorage;

  /**
   * Stores a test with every one of its addresses, or nothing
   *
   * @return its id
   */
  @ContainerTransactional(atomic = true)
  public long createTest(long newsletterId, String requestId, long requesterId, String secret, List<String> addresses) {
    return newsletterCampaignStorage.createTest(newsletterId, requestId, requesterId, secret, addresses, Instant.now());
  }

  @ContainerTransactional(atomic = true)
  public boolean claim(long id, int maxAttempts) {
    return newsletterCampaignStorage.claim(id, maxAttempts, Instant.now());
  }

  @ContainerTransactional(atomic = true)
  public void releaseClaim(long id) {
    newsletterCampaignStorage.releaseClaim(id);
  }

  /**
   * Freezes the composed email with its pictures and starts the sending, or
   * writes nothing
   */
  @ContainerTransactional(atomic = true)
  public boolean startSending(long id, int designVersion, NewsletterEmailContent email, List<Long> fileIds) {
    return newsletterCampaignStorage.startSending(id, designVersion, email, fileIds);
  }

  @ContainerTransactional(atomic = true)
  public boolean markSent(long id) {
    return newsletterCampaignStorage.markSent(id, Instant.now());
  }

  @ContainerTransactional(atomic = true)
  public boolean skip(long id, CampaignSkipReason reason) {
    return newsletterCampaignStorage.skip(id, reason);
  }

}
