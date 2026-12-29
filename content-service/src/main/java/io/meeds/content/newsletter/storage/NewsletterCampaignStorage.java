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
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import io.meeds.content.activitylist.model.ActivityListItemNumbers;
import io.meeds.content.activitylist.model.ActivityListSelection;
import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignSkipReason;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.NewsletterContentWarning;
import io.meeds.content.newsletter.constant.NewsletterSendingMode;
import io.meeds.content.newsletter.dao.NewsletterAudienceDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignAudienceDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignEmailDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignFileDAO;
import io.meeds.content.newsletter.dao.NewsletterEmailDAO;
import io.meeds.content.newsletter.entity.NewsletterCampaignAudienceEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignEmailEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignFileEntity;
import io.meeds.content.newsletter.model.NewsletterCampaignItem;
import io.meeds.content.newsletter.model.NewsletterContentLinkReader;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.model.NewsletterPreparation;
import io.meeds.content.newsletter.model.NewsletterTest;

/**
 * Writes a campaign through its preparation and its sending: each move is one
 * conditional statement on the status it leaves. Only the numbers of a
 * campaign's page are cached. No write opens a transaction: the atomic caller
 * does.
 */
@Component
public class NewsletterCampaignStorage {

  public static final String         NUMBERS_CACHE = "newsletter.campaignNumbers";

  @Autowired
  private NewsletterCampaignDAO      newsletterCampaignDAO;

  @Autowired
  private NewsletterCampaignEmailDAO newsletterCampaignEmailDAO;

  @Autowired
  private NewsletterCampaignFileDAO  newsletterCampaignFileDAO;

  @Autowired
  private NewsletterCampaignAudienceDAO newsletterCampaignAudienceDAO;

  @Autowired
  private NewsletterAudienceDAO      newsletterAudienceDAO;

  @Autowired
  private NewsletterEmailDAO         newsletterEmailDAO;

  @Autowired
  private NewsletterDeliveryStorage  newsletterDeliveryStorage;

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
   * Stores a campaign to prepare with the newsletter's audience and its last
   * email address as saved now: a later change of the audience, or an address
   * added later, is for the next campaign
   *
   * @param  suffix its place among the campaigns of that date
   * @return        its id
   */
  public long createCampaign(long newsletterId, // NOSONAR what a campaign not prepared yet is made of
                             String requestId,
                             long requesterId,
                             String secret,
                             LocalDate date,
                             int suffix,
                             Instant now) {
    NewsletterCampaignEntity campaign = newCampaign(newsletterId, requestId, secret, date, suffix, now);
    campaign.setRequesterId(requesterId);
    return storeCampaign(campaign);
  }

  /**
   * Stores the campaign of an occurrence of the newsletter's schedule, to
   * prepare, with the newsletter's audience and its last email address as
   * saved now. Nobody asked for it: it names no request.
   *
   * @param  run         the occurrence
   * @param  mode        what becomes of it once prepared, as the schedule
   *                       says now
   * @param  requesterId the newsletter's creator, who answers for a design no
   *                       manager saved in the page builder
   * @param  suffix      its place among the campaigns of that date
   * @return             its id
   */
  public long createScheduledCampaign(long newsletterId, // NOSONAR what a campaign not prepared yet is made of
                                      Instant run,
                                      NewsletterSendingMode mode,
                                      long requesterId,
                                      String secret,
                                      LocalDate date,
                                      int suffix,
                                      Instant now) {
    NewsletterCampaignEntity campaign = newCampaign(newsletterId, null, secret, date, suffix, now);
    campaign.setRequesterId(requesterId);
    campaign.setScheduledRun(run);
    campaign.setSendingMode(mode);
    return storeCampaign(campaign);
  }

  private NewsletterCampaignEntity newCampaign(long newsletterId, String requestId, String secret, LocalDate date, int suffix, Instant now) {
    NewsletterCampaignEntity campaign = new NewsletterCampaignEntity(null,
                                                                     newsletterId,
                                                                     CampaignKind.CAMPAIGN,
                                                                     date,
                                                                     suffix,
                                                                     requestId,
                                                                     CampaignStatus.PREPARING,
                                                                     null,
                                                                     now);
    campaign.setSecret(secret);
    campaign.setLastEmailId(newsletterEmailDAO.findLastId(newsletterId));
    return campaign;
  }

  private long storeCampaign(NewsletterCampaignEntity campaign) {
    long newsletterId = campaign.getNewsletterId();
    long id = newsletterCampaignDAO.saveAndFlush(campaign).getId();
    newsletterCampaignAudienceDAO.saveAll(newsletterAudienceDAO.findByNewsletterIdOrderByIdAsc(newsletterId)
                                                               .stream()
                                                               .map(entry -> new NewsletterCampaignAudienceEntity(null,
                                                                                                                  id,
                                                                                                                  entry.getKind(),
                                                                                                                  entry.getReference()))
                                                               .toList());
    return id;
  }

  /**
   * @return the first suffix no campaign of the newsletter took on that date
   */
  public int getNextSuffix(long newsletterId, LocalDate date) {
    Integer last = newsletterCampaignDAO.findLastSuffix(newsletterId, date);
    return last == null ? 1 : last + 1;
  }

  public boolean isSuffixTaken(long newsletterId, LocalDate date, int suffix) {
    return newsletterCampaignDAO.existsByNewsletterIdAndCampaignDateAndDateSuffix(newsletterId, date, suffix);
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
   * @return the campaign or test as its preparation reads it, null when none
   *         has that id
   */
  public NewsletterPreparation getPreparation(long id) {
    NewsletterCampaignEntity campaign = newsletterCampaignDAO.findById(id).orElse(null);
    if (campaign == null) {
      return null;
    }
    long requesterId = campaign.getRequesterId() == null ? 0 : campaign.getRequesterId();
    return new NewsletterPreparation(id,
                                     campaign.getNewsletterId(),
                                     campaign.getKind(),
                                     requesterId,
                                     campaign.getSecret(),
                                     campaign.getScheduledRun(),
                                     campaign.getSendingMode());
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
   * @return the campaigns of a kind to prepare: those nobody prepares, or
   *         whose preparation stopped
   */
  public List<Long> getUnprepared(CampaignKind kind, int maxAttempts, Instant staleBefore, int limit) {
    return newsletterCampaignDAO.findUnprepared(kind, CampaignStatus.PREPARING, maxAttempts, staleBefore, PageRequest.of(0, limit));
  }

  public List<Long> getSpent(CampaignKind kind, int maxAttempts, Instant staleBefore, int limit) {
    return newsletterCampaignDAO.findSpent(kind, CampaignStatus.PREPARING, maxAttempts, staleBefore, PageRequest.of(0, limit));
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
   * Deletes a test with its addresses and its pictures' records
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
    return freeze(id, attempt, designVersion, email, fileIds, null, CampaignStatus.SENDING);
  }

  private boolean freeze(long id, // NOSONAR what a campaign or a test is frozen with
                         int attempt,
                         int designVersion,
                         NewsletterEmailContent email,
                         List<Long> fileIds,
                         NewsletterContentWarning warning,
                         CampaignStatus frozen) {
    if (newsletterCampaignDAO.startSending(id,
                                           CampaignStatus.PREPARING,
                                           frozen,
                                           email.subject(),
                                           email.html(),
                                           email.text(),
                                           warning,
                                           designVersion,
                                           attempt) == 0) {
      return false;
    }
    for (int i = 0; i < fileIds.size(); i++) {
      newsletterCampaignFileDAO.save(new NewsletterCampaignFileEntity(null, id, i, fileIds.get(i)));
    }
    return true;
  }

  /**
   * Freezes a campaign's email with what each delivery checks again: the
   * contents it lists and the readers of its content links
   *
   * @return whether it was still being prepared from the design's current
   *         version: nothing is written otherwise
   */
  public boolean startCampaign(long id, // NOSONAR what a campaign is frozen with
                               int attempt,
                               int designVersion,
                               NewsletterEmailContent email,
                               List<Long> fileIds,
                               List<NewsletterCampaignItem> items,
                               List<NewsletterContentLinkReader> linkReaders,
                               NewsletterContentWarning warning) {
    return freezeCampaign(id, attempt, designVersion, email, fileIds, items, linkReaders, warning, CampaignStatus.SENDING);
  }

  /**
   * Freezes a scheduled campaign that waits for an approval, as
   * {@link #startCampaign} freezes one that is sent: nothing leaves before a
   * manager approves it
   *
   * @return whether it was still being prepared from the design's current
   *         version: nothing is written otherwise
   */
  public boolean holdCampaign(long id, // NOSONAR what a campaign is frozen with
                              int attempt,
                              int designVersion,
                              NewsletterEmailContent email,
                              List<Long> fileIds,
                              List<NewsletterCampaignItem> items,
                              List<NewsletterContentLinkReader> linkReaders,
                              NewsletterContentWarning warning) {
    return freezeCampaign(id, attempt, designVersion, email, fileIds, items, linkReaders, warning, CampaignStatus.WAITING);
  }

  private boolean freezeCampaign(long id, // NOSONAR what a campaign is frozen with
                                 int attempt,
                                 int designVersion,
                                 NewsletterEmailContent email,
                                 List<Long> fileIds,
                                 List<NewsletterCampaignItem> items,
                                 List<NewsletterContentLinkReader> linkReaders,
                                 NewsletterContentWarning warning,
                                 CampaignStatus frozen) {
    if (!freeze(id, attempt, designVersion, email, fileIds, warning, frozen)) {
      return false;
    }
    newsletterDeliveryStorage.createCampaignRows(id, items, linkReaders);
    return true;
  }

  /**
   * @param  newsletterId a newsletter that is deleted
   * @return              how many of its campaigns, being prepared or waiting
   *                      for an approval, were cancelled
   */
  public int cancelUnsent(long newsletterId) {
    return newsletterCampaignDAO.cancelOfNewsletter(newsletterId, CampaignStatus.CANCELLED, List.of(CampaignStatus.PREPARING, CampaignStatus.WAITING));
  }

  /**
   * @param  limit how many to return
   * @return       the cancelled campaigns whose pictures are still recorded
   */
  public List<Long> getCancelledWithPictures(int limit) {
    return newsletterCampaignDAO.findWithFiles(CampaignStatus.CANCELLED, PageRequest.of(0, limit));
  }

  /**
   * Deletes the records of a campaign's pictures
   *
   * @return the pictures' files, for the caller to delete once this is
   *         committed
   */
  public List<Long> deleteFiles(long id) {
    List<Long> fileIds = newsletterCampaignFileDAO.findFileIds(id);
    newsletterCampaignFileDAO.deleteByCampaign(id);
    return fileIds;
  }

  public NewsletterEmailContent getEmail(long id) {
    NewsletterCampaignEntity campaign = newsletterCampaignDAO.findById(id).orElse(null);
    return campaign == null ? null : new NewsletterEmailContent(campaign.getEmailSubject(), campaign.getEmailHtml(), campaign.getEmailText());
  }

  /**
   * The numbers a campaign's page shows, kept a minute by default: a page read
   * by many reads each content once
   *
   * @param reader reads them when they are not kept, never null
   */
  @Cacheable(cacheNames = NUMBERS_CACHE, key = "#p0", sync = true)
  public Map<ActivityListSelection, ActivityListItemNumbers> getPageNumbers(long id,
                                                                            Supplier<Map<ActivityListSelection, ActivityListItemNumbers>> reader) {
    return reader.get();
  }

  public boolean markSent(long id, Instant now) {
    return newsletterCampaignDAO.markSent(id, CampaignStatus.SENDING, CampaignStatus.SENT, now) > 0;
  }

  public boolean skip(long id, CampaignSkipReason reason) {
    return newsletterCampaignDAO.skip(id, CampaignStatus.SENDING, CampaignStatus.SKIPPED, reason) > 0;
  }

  /**
   * @return the secret signing the addresses the email of a campaign being sent
   *         or sent holds, its pictures' and its recipients' to unsubscribe,
   *         null for any other
   */
  public String getLinksSecret(long id) {
    return newsletterCampaignDAO.findSecret(id, List.of(CampaignStatus.SENDING, CampaignStatus.SENT));
  }

  /**
   * @return whether the file is the copy of one of the campaign's pictures
   */
  public boolean hasPicture(long id, long fileId) {
    return newsletterCampaignFileDAO.existsByCampaignIdAndFileId(id, fileId);
  }

}
