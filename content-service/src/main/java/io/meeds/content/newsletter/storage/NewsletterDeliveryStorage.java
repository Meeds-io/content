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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.apache.commons.collections4.ListUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import io.meeds.content.activitylist.model.ActivityListItemNumbers;
import io.meeds.content.newsletter.constant.CampaignItemAccess;
import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStat;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.DeliveryFailure;
import io.meeds.content.newsletter.constant.DeliveryRecipientType;
import io.meeds.content.newsletter.constant.DeliveryStatus;
import io.meeds.content.newsletter.dao.NewsletterCampaignDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignItemDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignLinkReaderDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignStatDAO;
import io.meeds.content.newsletter.dao.NewsletterDeliveryDAO;
import io.meeds.content.newsletter.dao.NewsletterEmailDAO;
import io.meeds.content.newsletter.dao.NewsletterUnsubscriptionDAO;
import io.meeds.content.newsletter.entity.NewsletterCampaignEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignItemEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignLinkReaderEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignStatEntity;
import io.meeds.content.newsletter.entity.NewsletterDeliveryEntity;
import io.meeds.content.newsletter.entity.NewsletterUnsubscriptionEntity;
import io.meeds.content.newsletter.model.NewsletterCampaignItem;
import io.meeds.content.newsletter.model.NewsletterContentLinkReader;
import io.meeds.content.newsletter.model.NewsletterDelivery;
import io.meeds.content.newsletter.model.NewsletterDeliveryBatch;
import io.meeds.content.newsletter.model.NewsletterResolution;

/**
 * The recipients of a campaign being sent, one delivery each, and what is
 * checked again before each email leaves. A claim is named by its date, cut to
 * the second by the caller: a database may keep no more. Nothing here is
 * cached and no write opens a transaction: the atomic caller does.
 */
@Component
public class NewsletterDeliveryStorage {

  private static final Log                LOG        = ExoLogger.getLogger(NewsletterDeliveryStorage.class);

  /** The most values one statement names: a database bounds them */
  static final int                        CHUNK_SIZE = 1000;

  @Autowired
  private NewsletterCampaignDAO           newsletterCampaignDAO;

  @Autowired
  private NewsletterDeliveryDAO           newsletterDeliveryDAO;

  @Autowired
  private NewsletterCampaignItemDAO       newsletterCampaignItemDAO;

  @Autowired
  private NewsletterCampaignLinkReaderDAO newsletterCampaignLinkReaderDAO;

  @Autowired
  private NewsletterCampaignStatDAO       newsletterCampaignStatDAO;

  @Autowired
  private NewsletterUnsubscriptionDAO     newsletterUnsubscriptionDAO;

  @Autowired
  private NewsletterEmailDAO              newsletterEmailDAO;

  /**
   * What a campaign's deliveries check and count, written with its email, in
   * place of what an earlier composition of it wrote
   */
  void replaceCampaignRows(long campaignId, List<NewsletterCampaignItem> items, List<NewsletterContentLinkReader> linkReaders) {
    newsletterCampaignItemDAO.deleteByCampaign(campaignId);
    newsletterCampaignLinkReaderDAO.deleteByCampaign(campaignId);
    newsletterCampaignStatDAO.deleteByCampaign(campaignId);
    newsletterCampaignItemDAO.saveAll(items.stream()
                                           .map(item -> new NewsletterCampaignItemEntity(null,
                                                                                         campaignId,
                                                                                         item.objectType(),
                                                                                         item.objectId(),
                                                                                         item.access().ordinal(),
                                                                                         item.spaceId(),
                                                                                         item.closedToAddresses(),
                                                                                         item.numbers() == null ? null : item.numbers().reactions(),
                                                                                         item.numbers() == null ? null : item.numbers().comments(),
                                                                                         item.narrowed()))
                                           .toList());
    newsletterCampaignLinkReaderDAO.saveAll(linkReaders.stream()
                                                       .map(reader -> new NewsletterCampaignLinkReaderEntity(null,
                                                                                                             campaignId,
                                                                                                             reader.objectType(),
                                                                                                             reader.objectId(),
                                                                                                             reader.kind(),
                                                                                                             reader.reader()))
                                                       .toList());
    newsletterCampaignStatDAO.saveAll(Arrays.stream(CampaignStat.values())
                                            .map(key -> new NewsletterCampaignStatEntity(null, campaignId, key, 0))
                                            .toList());
  }

  /**
   * Takes the listing of the recipients of the oldest campaign that has some
   * left to list
   *
   * @param  claim       names the claim
   * @param  staleBefore a listing taken before that date has stopped
   * @return             the listing, null when there is none to take
   */
  public NewsletterResolution takeResolution(Instant claim, Instant staleBefore) {
    List<Long> ids = newsletterCampaignDAO.findUnresolved(CampaignKind.CAMPAIGN, CampaignStatus.SENDING, staleBefore, PageRequest.of(0, 1));
    if (ids.isEmpty() || newsletterCampaignDAO.claimResolution(ids.getFirst(), CampaignStatus.SENDING, claim, staleBefore) == 0) {
      return null;
    }
    NewsletterCampaignEntity campaign = newsletterCampaignDAO.findById(ids.getFirst()).orElseThrow();
    return new NewsletterResolution(campaign.getId(),
                                    campaign.getNewsletterId(),
                                    campaign.getLastEmailId() == null ? Long.MAX_VALUE : campaign.getLastEmailId(),
                                    campaign.getResolvedUntil() == null ? "" : campaign.getResolvedUntil(),
                                    claim);
  }

  public void releaseResolution(NewsletterResolution resolution) {
    newsletterCampaignDAO.releaseResolution(resolution.campaignId(), CampaignStatus.SENDING, resolution.claim());
  }

  /**
   * Stores one page of a campaign's recipients, each once whatever entry of
   * the audience names it
   *
   * @param  next the last recipient of the page
   * @return      whether the listing was still where the page was read, under
   *              the same claim: nothing is written otherwise
   */
  public boolean addRecipients(NewsletterResolution resolution, String next, DeliveryRecipientType type, List<Long> recipientIds) {
    if (newsletterCampaignDAO.advanceResolution(resolution.campaignId(),
                                                CampaignStatus.SENDING,
                                                resolution.claim(),
                                                resolution.resolvedUntil(),
                                                next) == 0) {
      return false;
    }
    Set<Long> known = new HashSet<>();
    ListUtils.partition(recipientIds, CHUNK_SIZE)
             .forEach(ids -> known.addAll(newsletterDeliveryDAO.findRecipientIds(resolution.campaignId(), type, ids)));
    newsletterDeliveryDAO.saveAll(recipientIds.stream()
                                              .filter(known::add)
                                              .map(id -> new NewsletterDeliveryEntity(null,
                                                                                      resolution.campaignId(),
                                                                                      type,
                                                                                      id,
                                                                                      DeliveryStatus.PENDING,
                                                                                      0,
                                                                                      null,
                                                                                      null,
                                                                                      false))
                                              .toList());
    return true;
  }

  /**
   * Ends the listing with the count of the campaign's recipients
   */
  public void endResolution(NewsletterResolution resolution) {
    newsletterCampaignDAO.endResolution(resolution.campaignId(),
                                        resolution.claim(),
                                        newsletterDeliveryDAO.countByCampaignId(resolution.campaignId()));
  }

  /**
   * Takes the oldest deliveries to send, none while a node of the cluster
   * holds some: a read, then an update, since MySQL refuses an update that
   * reads its own table. One caller at a time runs it.
   *
   * @param limit       how many to take at most
   * @param claim       names the claim
   * @param staleBefore a claim older than that date no longer holds anything
   */
  public NewsletterDeliveryBatch claimBatch(int limit, Instant claim, Instant staleBefore) {
    if (newsletterDeliveryDAO.existsByStatusInAndClaimDateGreaterThanEqual(DeliveryStatus.IN_FLIGHT, staleBefore)) {
      return new NewsletterDeliveryBatch(claim, List.of());
    }
    List<NewsletterDelivery> deliveries = new ArrayList<>();
    for (List<Long> ids : ListUtils.partition(newsletterDeliveryDAO.findPending(DeliveryStatus.PENDING, PageRequest.of(0, limit)), CHUNK_SIZE)) {
      newsletterDeliveryDAO.claim(ids, DeliveryStatus.PENDING, DeliveryStatus.CLAIMED, claim);
      newsletterDeliveryDAO.findByIdInAndStatusAndClaimDateOrderByIdAsc(ids, DeliveryStatus.CLAIMED, claim)
                           .forEach(delivery -> deliveries.add(toDelivery(delivery)));
    }
    return new NewsletterDeliveryBatch(claim, deliveries);
  }

  /** Gives a claimed delivery back, no attempt counted */
  public void release(long id, Instant claim) {
    newsletterDeliveryDAO.move(id, DeliveryStatus.CLAIMED, claim, DeliveryStatus.PENDING, null);
  }

  /**
   * @return whether the delivery's onsite notification is to be handed now:
   *         once, while the claim holds it
   */
  public boolean markNotified(long id, Instant claim) {
    return newsletterDeliveryDAO.markNotified(id, DeliveryStatus.CLAIMED, claim) > 0;
  }

  /**
   * @param  sending names the sending, from then on
   * @return         whether the claim still held it: the email leaves only then
   */
  public boolean startSending(long id, Instant claim, Instant sending) {
    return newsletterDeliveryDAO.move(id, DeliveryStatus.CLAIMED, claim, DeliveryStatus.SENDING, sending) > 0;
  }

  public void markSent(NewsletterDelivery delivery, Instant sending) {
    if (newsletterDeliveryDAO.move(delivery.id(), DeliveryStatus.SENDING, sending, DeliveryStatus.SENT, null) > 0) {
      count(delivery.campaignId(), CampaignStat.RECEIVED);
    }
  }

  public void skip(NewsletterDelivery delivery, Instant claim) {
    if (newsletterDeliveryDAO.move(delivery.id(), DeliveryStatus.CLAIMED, claim, DeliveryStatus.SKIPPED, null) > 0) {
      count(delivery.campaignId(), CampaignStat.SKIPPED);
    }
  }

  /**
   * Counts a failed attempt: the delivery waits for another one, or fails when
   * it was the last
   *
   * @param from the status it is in
   */
  public void failAttempt(NewsletterDelivery delivery, DeliveryStatus from, Instant claim, int maxAttempts) {
    if (newsletterDeliveryDAO.retry(delivery.id(), from, claim, DeliveryStatus.PENDING, maxAttempts) == 0) {
      fail(delivery, from, claim, DeliveryFailure.ERROR);
    }
  }

  /**
   * Takes back what a stopped node held: a delivery it had not started to send
   * waits again, one it was sending may have left and is never sent again
   *
   * @param staleBefore a claim older than that date is a stopped node's
   * @param limit       how many interrupted ones to end at most
   */
  public void recover(Instant staleBefore, int limit) {
    newsletterDeliveryDAO.releaseStale(DeliveryStatus.CLAIMED, DeliveryStatus.PENDING, staleBefore);
    for (NewsletterDeliveryEntity delivery : newsletterDeliveryDAO.findByStatusAndClaimDateBeforeOrderByIdAsc(DeliveryStatus.SENDING,
                                                                                                             staleBefore,
                                                                                                             PageRequest.of(0, limit))) {
      fail(toDelivery(delivery), DeliveryStatus.SENDING, delivery.getClaimDate(), DeliveryFailure.INTERRUPTED);
    }
  }

  /**
   * @return the campaigns being sent whose every recipient is done with
   */
  public List<Long> getDeliveredCampaigns(int limit) {
    return newsletterCampaignDAO.findDelivered(CampaignKind.CAMPAIGN, CampaignStatus.SENDING, DeliveryStatus.OPEN, PageRequest.of(0, limit));
  }

  /**
   * @return the campaigns sent before a date whose deliveries are still stored
   */
  public List<Long> getCampaignsSentBefore(Instant before, int limit) {
    return newsletterCampaignDAO.findSentBefore(CampaignKind.CAMPAIGN, CampaignStatus.SENT, before, PageRequest.of(0, limit));
  }

  /**
   * Records that a recipient unsubscribed from a campaign and counts it, the
   * first time alone, and marks the address when the recipient is one
   *
   * @return false when that address is no longer stored: removed from the
   *         newsletter, it may have been added again under another id, which
   *         this one can't unsubscribe. Nothing is written then
   */
  public boolean unsubscribe(long campaignId, DeliveryRecipientType type, long recipientId, Instant now) {
    if (type == DeliveryRecipientType.EMAIL && newsletterEmailDAO.unsubscribe(recipientId) == 0) {
      return false;
    }
    if (!newsletterUnsubscriptionDAO.existsByCampaignIdAndRecipientTypeAndRecipientId(campaignId, type, recipientId)) {
      newsletterUnsubscriptionDAO.saveAndFlush(new NewsletterUnsubscriptionEntity(null, campaignId, type, recipientId, now));
      if (newsletterCampaignStatDAO.increment(campaignId, CampaignStat.UNSUBSCRIBED) == 0) {
        // Sent before that counter existed
        newsletterCampaignStatDAO.save(new NewsletterCampaignStatEntity(null, campaignId, CampaignStat.UNSUBSCRIBED, 1));
      }
    }
    return true;
  }

  public void deleteDeliveries(long campaignId) {
    newsletterDeliveryDAO.deleteByCampaign(campaignId);
  }

  /**
   * What the deliveries of deleted campaigns checked, counted and recorded,
   * with the deliveries a purge has not deleted yet
   *
   * @param campaignIds campaigns, one at least and {@value #CHUNK_SIZE} at
   *                      most
   */
  void deleteCampaignRows(List<Long> campaignIds) {
    newsletterCampaignItemDAO.deleteByCampaigns(campaignIds);
    newsletterCampaignLinkReaderDAO.deleteByCampaigns(campaignIds);
    newsletterCampaignStatDAO.deleteByCampaigns(campaignIds);
    newsletterUnsubscriptionDAO.deleteByCampaigns(campaignIds);
    newsletterDeliveryDAO.deleteByCampaigns(campaignIds);
  }

  public List<NewsletterCampaignItem> getItems(long campaignId) {
    return newsletterCampaignItemDAO.findByCampaignIdOrderByIdAsc(campaignId)
                                    .stream()
                                    .map(item -> new NewsletterCampaignItem(item.getId(),
                                                                            item.getObjectType(),
                                                                            item.getObjectId(),
                                                                            CampaignItemAccess.values()[item.getAccessRank()],
                                                                            item.getSpaceId(),
                                                                            item.isClosedToAddresses(),
                                                                            toNumbers(item),
                                                                            item.isNarrowed()))
                                    .toList();
  }

  /**
   * @param  access a narrower access than the stored one: any other writes
   *                  nothing
   */
  public void narrowItem(long itemId, CampaignItemAccess access, long spaceId) {
    newsletterCampaignItemDAO.narrow(itemId, access.ordinal(), spaceId);
  }

  public void closeItemToAddresses(long itemId) {
    newsletterCampaignItemDAO.closeToAddresses(itemId);
  }

  /**
   * @param item a stored item with the numbers its campaign's emails show of
   *               it
   */
  public void setItemNumbers(NewsletterCampaignItem item) {
    newsletterCampaignItemDAO.setNumbers(item.id(), item.numbers().reactions(), item.numbers().comments());
  }

  public List<NewsletterContentLinkReader> getLinkReaders(long campaignId) {
    return newsletterCampaignLinkReaderDAO.findByCampaignIdOrderByIdAsc(campaignId)
                                          .stream()
                                          .map(reader -> new NewsletterContentLinkReader(reader.getObjectType(),
                                                                                         reader.getObjectId(),
                                                                                         reader.getReaderKind(),
                                                                                         reader.getReader()))
                                          .toList();
  }

  public void deleteLinkReader(long campaignId, NewsletterContentLinkReader reader) {
    newsletterCampaignLinkReaderDAO.deleteReader(campaignId, reader.objectType(), reader.objectId(), reader.kind(), reader.reader());
  }

  private void fail(NewsletterDelivery delivery, DeliveryStatus from, Instant claim, DeliveryFailure failure) {
    if (newsletterDeliveryDAO.fail(delivery.id(), from, claim, DeliveryStatus.FAILED, failure) > 0) {
      count(delivery.campaignId(), CampaignStat.FAILED);
    }
  }

  private void count(long campaignId, CampaignStat key) {
    if (newsletterCampaignStatDAO.increment(campaignId, key) == 0) {
      LOG.warn("Newsletter campaign {} has no counter {}", campaignId, key);
    }
  }

  private static NewsletterDelivery toDelivery(NewsletterDeliveryEntity delivery) {
    return new NewsletterDelivery(delivery.getId(), delivery.getCampaignId(), delivery.getRecipientType(), delivery.getRecipientId());
  }

  private static ActivityListItemNumbers toNumbers(NewsletterCampaignItemEntity item) {
    return item.getReactionsCount() == null || item.getCommentsCount() == null ? null
                                                                               : new ActivityListItemNumbers(item.getReactionsCount(),
                                                                                                             item.getCommentsCount());
  }

}
