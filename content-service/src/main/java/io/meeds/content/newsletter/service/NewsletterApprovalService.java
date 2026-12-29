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

import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import io.meeds.content.activitylist.service.ActivityListService;
import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterContentWarning;
import io.meeds.content.newsletter.constant.NewsletterMessages;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterApprovalReading;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterCampaignWrite;
import io.meeds.content.newsletter.model.NewsletterPreparation;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;

/**
 * What a manager decides of a scheduled campaign that waits for an approval:
 * it is sent, or cancelled. Nothing is read inside a transaction: what the
 * campaign lists is read again first, then one write moves it, refused when
 * the campaign no longer waits. The files of pictures, the notifications and
 * the hand-over to the preparation come once that write is committed.
 */
@Service
@Profile("layout")
public class NewsletterApprovalService {

  /** How many times a campaign's place among those of the day it is approved is asked for */
  static final int                    MAX_SUFFIX_ATTEMPTS = 3;

  private static final Log            LOG                 = ExoLogger.getLogger(NewsletterApprovalService.class);

  @Autowired
  private NewsletterService           newsletterService;

  @Autowired
  private NewsletterRecipientsService newsletterRecipientsService;

  @Autowired
  private NewsletterRecipientReader   newsletterRecipientReader;

  @Autowired
  private NewsletterStorage           newsletterStorage;

  @Autowired
  private NewsletterCampaignStorage   newsletterCampaignStorage;

  @Autowired
  private NewsletterCampaignWriter    newsletterCampaignWriter;

  @Autowired
  private NewsletterCampaignService   newsletterCampaignService;

  @Autowired
  private NewsletterDeliveryChecker   newsletterDeliveryChecker;

  @Autowired
  private NewsletterManagerNotifier   newsletterManagerNotifier;

  @Autowired
  private NewsletterPictureService    newsletterPictureService;

  @Autowired
  private ActivityListService         activityListService;

  /**
   * Approves a campaign that waits: it is sent as it was prepared, on the day
   * of its approval, when every content it lists still exists, is no post
   * hidden since, is still open to its audience and, for user recipients, is
   * as open as the campaign stores it. Otherwise it is not sent: prepared
   * again when a content fails that, to wait for a new
   * approval, and ended when who answers for its content no longer manages
   * the newsletter. Its managers are told of both.
   * <p>
   * The reading and the write are two steps, and the write states only that
   * the campaign still waits. A content that changes between them is sent
   * as read. The sender reads again, at each of its turns, who may open each
   * content, and nothing else of it: a content deleted, or a post hidden,
   * after the reading is sent. A campaign another approval gave back to its
   * preparation, and that was composed again between them, is sent as that
   * composition left it, which listed its contents as it was composed; the
   * numbers read of the earlier one find no content to be written on, and
   * its emails show none.
   *
   * @param  campaignId                         the campaign
   * @param  username                           the manager
   * @throws ObjectNotFoundException            when no campaign has that id,
   *                                              or its newsletter is
   *                                              deleted or not managed by
   *                                              the user
   * @throws NewsletterCampaignRefusedException when it is not sent, with the
   *                                              message code of the reason
   */
  public void approve(long campaignId, String username) throws ObjectNotFoundException, NewsletterCampaignRefusedException {
    NewsletterCampaign campaign = getWaitingCampaign(campaignId, username);
    Newsletter newsletter = newsletterStorage.getNewsletter(campaign.newsletterId());
    NewsletterPreparation preparation = newsletterCampaignStorage.getPreparation(campaignId);
    if (newsletter == null || preparation == null) {
      throw notFound(campaignId);
    }
    String editor = newsletterRecipientsService.getCampaignEditor(newsletter, preparation.requesterId());
    if (!newsletterService.canManage(newsletter.id(), editor)) {
      skip(preparation);
      throw new NewsletterCampaignRefusedException(NewsletterMessages.CAMPAIGN_LAST_EDITOR_NO_LONGER_MANAGES);
    }
    NewsletterApprovalReading reading = newsletterDeliveryChecker.readApproval(campaignId, editor);
    if (reading.changed()) {
      prepareAgain(preparation);
      throw new NewsletterCampaignRefusedException(NewsletterMessages.CONTENT_CHANGED);
    }
    send(campaign, reading);
  }

  /**
   * Cancels a campaign that waits: it is never sent, and its pictures are
   * deleted. Its newsletter keeps its schedule.
   *
   * @param  campaignId                         the campaign
   * @param  username                           the manager
   * @throws ObjectNotFoundException            when no campaign has that id,
   *                                              or its newsletter is
   *                                              deleted or not managed by
   *                                              the user
   * @throws NewsletterCampaignRefusedException when it no longer waits
   */
  public void cancel(long campaignId, String username) throws ObjectNotFoundException, NewsletterCampaignRefusedException {
    getWaitingCampaign(campaignId, username);
    NewsletterCampaignWrite cancelled = newsletterCampaignWriter.cancel(campaignId);
    if (!cancelled.written()) {
      throw notWaiting();
    }
    newsletterPictureService.deleteCopies(cancelled.fileIds());
  }

  /**
   * @param  campaignId                         a campaign that waits
   * @param  username                           the manager
   * @return                                    how many users and email
   *                                            addresses its approval
   *                                            reaches now: those of the
   *                                            audience it was prepared for,
   *                                            as its sending lists them
   * @throws ObjectNotFoundException            when no campaign has that id,
   *                                              or its newsletter is
   *                                              deleted or not managed by
   *                                              the user
   * @throws NewsletterCampaignRefusedException when it no longer waits
   */
  public long countRecipients(long campaignId, String username) throws ObjectNotFoundException, NewsletterCampaignRefusedException {
    NewsletterCampaign campaign = getWaitingCampaign(campaignId, username);
    return newsletterRecipientReader.count(campaign.newsletterId(),
                                           newsletterStorage.getCampaignAudience(campaignId),
                                           newsletterCampaignStorage.getLastEmailId(campaignId));
  }

  /**
   * @param  campaignId                         a campaign that waits
   * @param  username                           the manager
   * @return                                    whether the audience it was
   *                                            prepared for is Public
   * @throws ObjectNotFoundException            when no campaign has that id,
   *                                              or its newsletter is
   *                                              deleted or not managed by
   *                                              the user
   * @throws NewsletterCampaignRefusedException when it no longer waits
   */
  public boolean isPublic(long campaignId, String username) throws ObjectNotFoundException, NewsletterCampaignRefusedException {
    getWaitingCampaign(campaignId, username);
    return newsletterStorage.getCampaignAudience(campaignId).stream().anyMatch(entry -> entry.kind() == NewsletterAudienceKind.PUBLIC);
  }

  /**
   * @param  campaignId                         a campaign that waits
   * @param  username                           the manager
   * @return                                    what they are warned of as
   *                                            they approve it, as its
   *                                            preparation found it: null
   *                                            for nothing
   * @throws ObjectNotFoundException            when no campaign has that id,
   *                                              or its newsletter is
   *                                              deleted or not managed by
   *                                              the user
   * @throws NewsletterCampaignRefusedException when it no longer waits
   */
  public NewsletterContentWarning getContentWarning(long campaignId, String username) throws ObjectNotFoundException, NewsletterCampaignRefusedException {
    getWaitingCampaign(campaignId, username);
    return newsletterCampaignStorage.getContentWarning(campaignId);
  }

  /**
   * A test is no campaign, and a campaign whose newsletter the user does not
   * manage is none to them: neither tells whether it exists
   */
  private NewsletterCampaign getWaitingCampaign(long campaignId, String username) throws ObjectNotFoundException, NewsletterCampaignRefusedException {
    NewsletterCampaign campaign = newsletterStorage.getCampaign(campaignId);
    Newsletter newsletter = campaign == null || campaign.kind() != CampaignKind.CAMPAIGN ? null : newsletterStorage.getNewsletter(campaign.newsletterId());
    if (newsletter == null || newsletter.deleted() || !newsletterService.canManage(newsletter.id(), username)) {
      throw notFound(campaignId);
    } else if (campaign.status() != CampaignStatus.WAITING) {
      throw notWaiting();
    }
    return campaign;
  }

  /**
   * The campaign's date is the day it is sent: approved on another day than
   * the one it was prepared for, it takes the first free place of that day.
   * The place is read before the write: taken in between, the database
   * refuses the write, which is made again at the next place.
   */
  private void send(NewsletterCampaign campaign, NewsletterApprovalReading reading) throws NewsletterCampaignRefusedException {
    LocalDate today = LocalDate.now(activityListService.getZone());
    boolean sameDay = today.equals(campaign.campaignDate());
    for (int attempt = 0; attempt < MAX_SUFFIX_ATTEMPTS; attempt++) {
      int suffix = sameDay ? campaign.dateSuffix() : newsletterCampaignStorage.getNextSuffix(campaign.newsletterId(), today);
      try {
        if (!newsletterCampaignWriter.approve(campaign.id(), today, suffix, reading.numbered(), reading.closedReaders())) {
          throw notWaiting();
        }
        return;
      } catch (RuntimeException e) {
        if (sameDay || !newsletterCampaignStorage.isSuffixTaken(campaign.newsletterId(), today, suffix)) {
          throw e;
        }
        LOG.debug("The place {} of newsletter {} on {} was taken in between", suffix, campaign.newsletterId(), today, e);
      }
    }
    throw new NewsletterCampaignRefusedException(NewsletterMessages.SEND_TRY_AGAIN);
  }

  /** Who answers for the content no longer manages the newsletter: nobody can approve the campaign, as nobody could prepare it */
  private void skip(NewsletterPreparation preparation) throws NewsletterCampaignRefusedException {
    NewsletterCampaignWrite skipped = newsletterCampaignWriter.skipWaiting(preparation.id());
    if (!skipped.written()) {
      throw notWaiting();
    }
    newsletterPictureService.deleteCopies(skipped.fileIds());
    tell(() -> newsletterManagerNotifier.notifySkipped(preparation.newsletterId(), preparation.scheduledRun()), preparation);
  }

  /**
   * The campaign is prepared again on this node at once; when it can't be
   * handed over here, the schedule job of any node takes it at its next run
   */
  private void prepareAgain(NewsletterPreparation preparation) throws NewsletterCampaignRefusedException {
    if (!newsletterCampaignWriter.prepareAgain(preparation.id())) {
      throw notWaiting();
    }
    try {
      newsletterCampaignService.queue(preparation.id());
    } catch (RuntimeException e) {
      LOG.warn("The newsletter campaign {} can't be prepared again now, the schedule job will take it", preparation.id(), e);
    }
    tell(() -> newsletterManagerNotifier.notifyChanged(preparation.newsletterId(), preparation.scheduledRun()), preparation);
  }

  /** The campaign's move is committed: a notification that fails changes nothing of it, nor of what its approver is answered */
  private void tell(Runnable notification, NewsletterPreparation preparation) {
    try {
      notification.run();
    } catch (RuntimeException e) {
      LOG.warn("The managers of newsletter {} can't be told that its campaign {} is not sent", preparation.newsletterId(), preparation.id(), e);
    }
  }

  private static ObjectNotFoundException notFound(long campaignId) {
    return new ObjectNotFoundException(String.format("Newsletter campaign %s is not found", campaignId));
  }

  private static NewsletterCampaignRefusedException notWaiting() {
    return new NewsletterCampaignRefusedException(NewsletterMessages.CAMPAIGN_NOT_WAITING);
  }

}
