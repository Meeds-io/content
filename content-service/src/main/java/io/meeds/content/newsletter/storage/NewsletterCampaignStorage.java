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
package io.meeds.content.newsletter.storage;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignSkipReason;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.dao.NewsletterCampaignDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignEmailDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignFileDAO;
import io.meeds.content.newsletter.entity.NewsletterCampaignEmailEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignFileEntity;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.model.NewsletterTest;

/**
 * Writes a campaign through its preparation and its sending: each move is one
 * conditional statement on the status it leaves. Nothing here is cached and no
 * write opens a transaction: the atomic caller does.
 */
@Component
public class NewsletterCampaignStorage {

  @Autowired
  private NewsletterCampaignDAO      newsletterCampaignDAO;

  @Autowired
  private NewsletterCampaignEmailDAO newsletterCampaignEmailDAO;

  @Autowired
  private NewsletterCampaignFileDAO  newsletterCampaignFileDAO;

  /**
   * @return whether the newsletter has a campaign or a test of that request
   */
  public boolean isRequested(long newsletterId, String requestId) {
    return newsletterCampaignDAO.findByNewsletterIdAndRequestId(newsletterId, requestId) != null;
  }

  /**
   * Stores a test to prepare, with no date, so that it takes no campaign's
   * address
   *
   * @return its id
   */
  public long createTest(long newsletterId, String requestId, long requesterId, String secret, List<String> addresses, Instant now) {
    NewsletterCampaignEntity test = new NewsletterCampaignEntity(null,
                                                                 newsletterId,
                                                                 CampaignKind.TEST,
                                                                 null,
                                                                 1,
                                                                 requestId,
                                                                 CampaignStatus.PREPARING,
                                                                 null,
                                                                 now);
    test.setRequesterId(requesterId);
    test.setSecret(secret);
    long id = newsletterCampaignDAO.save(test).getId();
    newsletterCampaignEmailDAO.saveAll(addresses.stream()
                                                .map(address -> new NewsletterCampaignEmailEntity(null,
                                                                                                  id,
                                                                                                  address,
                                                                                                  address.toLowerCase(Locale.ROOT)))
                                                .toList());
    return id;
  }

  /**
   * @return the test, null when no test has that id
   */
  public NewsletterTest getTest(long id) {
    NewsletterCampaignEntity test = newsletterCampaignDAO.findById(id).orElse(null);
    if (test == null || test.getKind() != CampaignKind.TEST) {
      return null;
    }
    List<String> addresses = newsletterCampaignEmailDAO.findByCampaignIdOrderByIdAsc(id)
                                                       .stream()
                                                       .map(NewsletterCampaignEmailEntity::getAddress)
                                                       .toList();
    return new NewsletterTest(id, test.getNewsletterId(), test.getRequesterId() == null ? 0 : test.getRequesterId(), test.getSecret(), addresses);
  }

  public boolean claim(long id, int maxAttempts, Instant now) {
    return newsletterCampaignDAO.claim(id, CampaignStatus.PREPARING, now, maxAttempts) > 0;
  }

  public void releaseClaim(long id) {
    newsletterCampaignDAO.releaseClaim(id, CampaignStatus.PREPARING);
  }

  /**
   * @param  fileIds the copies of its pictures, in the order of their index
   * @return         whether it was still being prepared: nothing is written
   *                 otherwise
   */
  public boolean startSending(long id, NewsletterEmailContent email, List<Long> fileIds) {
    if (newsletterCampaignDAO.startSending(id,
                                           CampaignStatus.PREPARING,
                                           CampaignStatus.SENDING,
                                           email.subject(),
                                           email.html(),
                                           email.text()) == 0) {
      return false;
    }
    for (int i = 0; i < fileIds.size(); i++) {
      newsletterCampaignFileDAO.save(new NewsletterCampaignFileEntity(null, id, i, fileIds.get(i)));
    }
    return true;
  }

  public boolean markSent(long id, Instant now) {
    return newsletterCampaignDAO.markSent(id, CampaignStatus.SENDING, CampaignStatus.SENT, now) > 0;
  }

  public boolean skip(long id, CampaignSkipReason reason) {
    return newsletterCampaignDAO.skip(id, List.of(CampaignStatus.PREPARING, CampaignStatus.SENDING), CampaignStatus.SKIPPED, reason) > 0;
  }

  /**
   * @return the secret signing the addresses of the pictures of a campaign
   *         being sent or sent, null for any other
   */
  public String getPicturesSecret(long id) {
    return newsletterCampaignDAO.findById(id)
                                .filter(campaign -> campaign.getStatus() == CampaignStatus.SENDING
                                                    || campaign.getStatus() == CampaignStatus.SENT)
                                .map(NewsletterCampaignEntity::getSecret)
                                .orElse(null);
  }

  /**
   * @return the file of a campaign's picture, 0 when it has none of that index
   */
  public long getPictureFileId(long id, int index) {
    NewsletterCampaignFileEntity file = newsletterCampaignFileDAO.findByCampaignIdAndFileIndex(id, index);
    return file == null ? 0 : file.getFileId();
  }

}
