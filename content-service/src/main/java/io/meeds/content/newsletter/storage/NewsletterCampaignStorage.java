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
import org.springframework.data.domain.PageRequest;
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

  /**
   * @param  staleBefore a preparation taken before that date has stopped
   * @return             the attempt taken, which names its claim, 0 for none
   */
  public int claim(long id, int maxAttempts, Instant now, Instant staleBefore) {
    return newsletterCampaignDAO.claim(id, CampaignStatus.PREPARING, now, staleBefore, maxAttempts) > 0 ? newsletterCampaignDAO.findAttempts(id) : 0;
  }

  public void releaseClaim(long id, int attempt) {
    newsletterCampaignDAO.releaseClaim(id, CampaignStatus.PREPARING, attempt);
  }

  /**
   * @return the tests to prepare: those nobody prepares, or whose preparation
   *         stopped
   */
  public List<Long> getUnpreparedTests(int maxAttempts, Instant staleBefore, int limit) {
    return newsletterCampaignDAO.findUnprepared(CampaignKind.TEST, CampaignStatus.PREPARING, maxAttempts, staleBefore, PageRequest.of(0, limit));
  }

  public List<Long> getSpentTests(int maxAttempts, Instant staleBefore, int limit) {
    return newsletterCampaignDAO.findSpent(CampaignKind.TEST, CampaignStatus.PREPARING, maxAttempts, staleBefore, PageRequest.of(0, limit));
  }

  public boolean skipSpent(long id, int maxAttempts, Instant staleBefore) {
    return newsletterCampaignDAO.skipSpent(id,
                                           CampaignStatus.PREPARING,
                                           CampaignStatus.SKIPPED,
                                           CampaignSkipReason.FAILED,
                                           maxAttempts,
                                           staleBefore) > 0;
  }

  public List<Long> getTestsCreatedBefore(Instant before, int limit) {
    return newsletterCampaignDAO.findCreatedBefore(CampaignKind.TEST, before, PageRequest.of(0, limit));
  }

  /**
   * Deletes a campaign with its addresses and its pictures' records
   *
   * @return the pictures' files, for the caller to delete once this is
   *         committed
   */
  public List<Long> delete(long id) {
    List<Long> fileIds = newsletterCampaignFileDAO.findFileIds(id);
    newsletterCampaignFileDAO.deleteByCampaign(id);
    newsletterCampaignEmailDAO.deleteByCampaign(id);
    newsletterCampaignDAO.deleteCampaign(id);
    return fileIds;
  }

  /**
   * @param  attempt       the attempt that composed it
   * @param  designVersion the design's version the email was composed from
   * @param  fileIds       the copies of its pictures, in the order of their
   *                         index
   * @return               whether it was still being prepared from the
   *                       design's current version: nothing is written
   *                       otherwise
   */
  public boolean startSending(long id, int attempt, int designVersion, NewsletterEmailContent email, List<Long> fileIds) {
    if (newsletterCampaignDAO.startSending(id,
                                           CampaignStatus.PREPARING,
                                           CampaignStatus.SENDING,
                                           email.subject(),
                                           email.html(),
                                           email.text(),
                                           designVersion,
                                           attempt) == 0) {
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
    return newsletterCampaignDAO.skip(id, CampaignStatus.SENDING, CampaignStatus.SKIPPED, reason) > 0;
  }

  /**
   * @return the secret signing the addresses of the pictures of a campaign
   *         being sent or sent, null for any other
   */
  public String getPicturesSecret(long id) {
    return newsletterCampaignDAO.findSecret(id, List.of(CampaignStatus.SENDING, CampaignStatus.SENT));
  }

  /**
   * @return whether the file is the copy of one of the campaign's pictures
   */
  public boolean hasPicture(long id, long fileId) {
    return newsletterCampaignFileDAO.existsByCampaignIdAndFileId(id, fileId);
  }

}
