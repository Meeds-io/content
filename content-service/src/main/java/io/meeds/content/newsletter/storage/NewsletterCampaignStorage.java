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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

import org.apache.commons.collections4.ListUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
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
import io.meeds.content.newsletter.model.NewsletterCampaignWrite;
import io.meeds.content.newsletter.model.NewsletterContentLinkReader;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.model.NewsletterPreparation;
import io.meeds.content.newsletter.model.NewsletterTest;

/**
 * Writes a campaign through its preparation, its approval and its sending:
 * each move starts with one conditional statement on the status it leaves,
 * and writes nothing more when that statement changes no row. Only the
 * numbers of a campaign's page are cached. No write opens a transaction: the
 * atomic caller does.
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

  /**
   * Ends a campaign whose attempts are spent and that nobody prepares any
   * more. One a manager's approval gave back to its preparation still
   * records the pictures of its earlier email: those records go with it.
   *
   * @return whether it was ended, with the pictures' files, for the caller to
   *         delete once this is committed
   */
  public NewsletterCampaignWrite skipSpent(long id, int maxAttempts, Instant staleBefore) {
    if (newsletterCampaignDAO.skipSpent(id,
                                        CampaignStatus.PREPARING,
                                        CampaignStatus.SKIPPED,
                                        CampaignSkipReason.FAILED,
                                        maxAttempts,
                                        staleBefore) == 0) {
      return NewsletterCampaignWrite.REFUSED;
    }
    return NewsletterCampaignWrite.of(deleteFiles(id));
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
  public NewsletterCampaignWrite startSending(long id, int attempt, int designVersion, NewsletterEmailContent email, List<Long> fileIds) {
    return freeze(id, attempt, designVersion, email, fileIds, null, CampaignStatus.SENDING);
  }

  /**
   * The email replaces the one an earlier composition froze, and the records
   * of its pictures those of that composition, whose files the caller
   * deletes once this is committed
   */
  private NewsletterCampaignWrite freeze(long id, // NOSONAR what a campaign or a test is frozen with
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
      return NewsletterCampaignWrite.REFUSED;
    }
    List<Long> replaced = deleteFiles(id);
    for (int i = 0; i < fileIds.size(); i++) {
      newsletterCampaignFileDAO.save(new NewsletterCampaignFileEntity(null, id, i, fileIds.get(i)));
    }
    return NewsletterCampaignWrite.of(replaced);
  }

  /**
   * Freezes a campaign's email with what each delivery checks again: the
   * contents it lists and the readers of its content links
   *
   * @return whether it was still being prepared from the design's current
   *         version: nothing is written otherwise
   */
  public NewsletterCampaignWrite startCampaign(long id, // NOSONAR what a campaign is frozen with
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
  public NewsletterCampaignWrite holdCampaign(long id, // NOSONAR what a campaign is frozen with
                              int attempt,
                              int designVersion,
                              NewsletterEmailContent email,
                              List<Long> fileIds,
                              List<NewsletterCampaignItem> items,
                              List<NewsletterContentLinkReader> linkReaders,
                              NewsletterContentWarning warning) {
    return freezeCampaign(id, attempt, designVersion, email, fileIds, items, linkReaders, warning, CampaignStatus.WAITING);
  }

  private NewsletterCampaignWrite freezeCampaign(long id, // NOSONAR what a campaign is frozen with
                                                 int attempt,
                                                 int designVersion,
                                                 NewsletterEmailContent email,
                                                 List<Long> fileIds,
                                                 List<NewsletterCampaignItem> items,
                                                 List<NewsletterContentLinkReader> linkReaders,
                                                 NewsletterContentWarning warning,
                                                 CampaignStatus frozen) {
    NewsletterCampaignWrite write = freeze(id, attempt, designVersion, email, fileIds, warning, frozen);
    if (write.written()) {
      newsletterDeliveryStorage.replaceCampaignRows(id, items, linkReaders);
    }
    return write;
  }

  /**
   * Starts the sending of a campaign that waits for an approval, with what
   * was read again for it: its date is the day it is sent
   *
   * @param  date          the day of the approval
   * @param  suffix        its place among the newsletter's campaigns of that
   *                         day
   * @param  numbered      the contents its emails show numbers of, with
   *                         those numbers
   * @param  closedReaders the readers a content link's title is no longer
   *                         for
   * @return               whether it was waiting: nothing is written
   *                       otherwise
   */
  public boolean approve(long id, LocalDate date, int suffix, List<NewsletterCampaignItem> numbered, List<NewsletterContentLinkReader> closedReaders) {
    if (newsletterCampaignDAO.approve(id, CampaignStatus.WAITING, CampaignStatus.SENDING, date, suffix) == 0) {
      return false;
    }
    numbered.forEach(newsletterDeliveryStorage::setItemNumbers);
    closedReaders.forEach(reader -> newsletterDeliveryStorage.deleteLinkReader(id, reader));
    return true;
  }

  /**
   * Gives a campaign that waits for an approval back to its preparation,
   * with its audience and what its earlier composition wrote, which the
   * result of the next one replaces
   *
   * @return whether it was waiting
   */
  public boolean prepareAgain(long id) {
    return newsletterCampaignDAO.prepareAgain(id, CampaignStatus.WAITING, CampaignStatus.PREPARING) > 0;
  }

  /**
   * Cancels a campaign that waits for an approval
   *
   * @return whether it was waiting, with its pictures' files, for the caller
   *         to delete once this is committed
   */
  public NewsletterCampaignWrite cancel(long id) {
    return endWaiting(id, CampaignStatus.CANCELLED, null);
  }

  /**
   * Ends unsent a campaign that waits for an approval nobody can give it
   *
   * @return whether it was waiting, with its pictures' files, for the caller
   *         to delete once this is committed
   */
  public NewsletterCampaignWrite skipWaiting(long id) {
    return endWaiting(id, CampaignStatus.SKIPPED, CampaignSkipReason.FAILED);
  }

  private NewsletterCampaignWrite endWaiting(long id, CampaignStatus ended, CampaignSkipReason reason) {
    if (newsletterCampaignDAO.end(id, CampaignStatus.WAITING, ended, reason) == 0) {
      return NewsletterCampaignWrite.REFUSED;
    }
    return NewsletterCampaignWrite.of(deleteFiles(id));
  }

  /**
   * Cancels the campaigns of a newsletter that is deleted, those being
   * prepared and those waiting for an approval, with the records of their
   * pictures
   *
   * @param  newsletterId the newsletter
   * @return              the pictures' files, for the caller to delete once
   *                      this is committed
   */
  public List<Long> cancelUnsent(long newsletterId) {
    if (newsletterCampaignDAO.cancelOfNewsletter(newsletterId, CampaignStatus.CANCELLED, List.of(CampaignStatus.PREPARING, CampaignStatus.WAITING)) == 0) {
      return List.of();
    }
    List<Long> fileIds = newsletterCampaignFileDAO.findFileIdsOfNewsletter(newsletterId, CampaignStatus.CANCELLED);
    newsletterCampaignFileDAO.deleteOfNewsletter(newsletterId, CampaignStatus.CANCELLED);
    return fileIds;
  }

  /**
   * Deletes a sent campaign with all it holds: its email, whom it was for,
   * what it listed and counted, who unsubscribed from it and the records of
   * its pictures. The statement that takes it comes first, so a campaign
   * that is not sent, or that another deletion took, loses nothing. Nothing
   * reserves its address: a campaign its newsletter sends later the same day
   * can take it
   *
   * @return whether it was a sent campaign, with its pictures' files, for
   *         the caller to delete once this is committed
   */
  public NewsletterCampaignWrite deleteSent(long id) {
    List<Long> ids = List.of(id);
    if (newsletterCampaignDAO.revokeSent(ids) == 0) {
      return NewsletterCampaignWrite.REFUSED;
    }
    return NewsletterCampaignWrite.of(deleteTaken(ids));
  }

  /**
   * Deletes the campaigns a newsletter has sent, as {@link #deleteSent(long)}
   * does one, a few statements for all of them: those sent when this reads
   * them, so one still being sent is kept and ends as a sent campaign
   *
   * @param  newsletterId the newsletter
   * @return              the pictures' files, for the caller to delete once
   *                      this is committed
   */
  public List<Long> deleteSentOfNewsletter(long newsletterId) {
    List<Long> fileIds = new ArrayList<>();
    for (List<Long> ids : ListUtils.partition(newsletterCampaignDAO.findSentIds(newsletterId), NewsletterDeliveryStorage.CHUNK_SIZE)) {
      if (newsletterCampaignDAO.revokeSent(ids) > 0) {
        fileIds.addAll(deleteTaken(ids));
      }
    }
    return fileIds;
  }

  /**
   * Deletes the rows of sent campaigns the first statement took, then theirs.
   * A campaign read as sent and not taken was deleted meanwhile: a sent
   * campaign changes no more, and that deletion left none of its rows
   */
  private List<Long> deleteTaken(List<Long> ids) {
    List<Long> fileIds = newsletterCampaignFileDAO.findFileIdsOfCampaigns(ids);
    newsletterCampaignFileDAO.deleteByCampaigns(ids);
    newsletterCampaignAudienceDAO.deleteByCampaigns(ids);
    newsletterDeliveryStorage.deleteCampaignRows(ids);
    newsletterCampaignDAO.deleteSent(ids);
    return fileIds;
  }

  /**
   * Deletes the records of a campaign's pictures
   *
   * @return the pictures' files, for the caller to delete once this is
   *         committed
   */
  List<Long> deleteFiles(long id) {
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

  /** Forgets the numbers kept for the page of a campaign that is deleted, on every node */
  @CacheEvict(cacheNames = NUMBERS_CACHE, key = "#p0")
  public void evictPageNumbers(long id) {
    // The annotation evicts
  }

  /** Forgets the numbers kept for every campaign's page: those of a newsletter's campaigns deleted together are not named one by one */
  @CacheEvict(cacheNames = NUMBERS_CACHE, allEntries = true)
  public void evictPageNumbers() {
    // The annotation evicts
  }

  public boolean markSent(long id, Instant now) {
    return newsletterCampaignDAO.markSent(id, CampaignStatus.SENDING, CampaignStatus.SENT, now) > 0;
  }

  public boolean skip(long id, CampaignSkipReason reason) {
    return newsletterCampaignDAO.end(id, CampaignStatus.SENDING, CampaignStatus.SKIPPED, reason) > 0;
  }

  /**
   * @return what the campaign's managers are warned of, as its preparation
   *         found it, null for nothing
   */
  public NewsletterContentWarning getContentWarning(long id) {
    return newsletterCampaignDAO.findContentWarning(id);
  }

  /**
   * @return the last email address the campaign is for, as its newsletter
   *         held them when it was stored: one added later is for the next
   *         campaign
   */
  public long getLastEmailId(long id) {
    Long lastEmailId = newsletterCampaignDAO.findLastEmailId(id);
    return lastEmailId == null ? Long.MAX_VALUE : lastEmailId;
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
