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

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.NewsletterMessages;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterCampaignWrite;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;

/**
 * A manager's deletion of a campaign their newsletter has sent. The
 * newsletter may be deleted itself: the campaigns it keeps are deleted one by
 * one this way.
 */
@Service
@Profile("layout")
public class NewsletterCampaignDeletionService {

  private static final Log         LOG = ExoLogger.getLogger(NewsletterCampaignDeletionService.class);

  @Autowired
  private NewsletterService        newsletterService;

  @Autowired
  private NewsletterStorage        newsletterStorage;

  @Autowired
  private NewsletterCampaignStorage newsletterCampaignStorage;

  @Autowired
  private NewsletterCampaignWriter newsletterCampaignWriter;

  @Autowired
  private NewsletterPictureService newsletterPictureService;

  /**
   * Deletes a sent campaign with all it holds: its page, its pictures and the
   * Unsubscribe links of its emails answer nothing any more, and nothing
   * lists or counts it. Its address is not kept: a campaign the newsletter
   * sends later the same day can take it.
   *
   * @param  campaignId                         the campaign
   * @param  username                           the manager
   * @throws ObjectNotFoundException            when no campaign has that id,
   *                                              a test included, or its
   *                                              newsletter is not managed by
   *                                              the user, or another
   *                                              deletion took it meanwhile
   * @throws NewsletterCampaignRefusedException when it is not sent
   */
  public void delete(long campaignId, String username) throws ObjectNotFoundException, NewsletterCampaignRefusedException {
    NewsletterCampaign campaign = newsletterStorage.getCampaign(campaignId);
    // A test is no campaign, and a campaign whose newsletter the user does not manage is none to them
    if (campaign == null || campaign.kind() != CampaignKind.CAMPAIGN || !newsletterService.canManage(campaign.newsletterId(), username)) {
      throw notFound(campaignId);
    } else if (campaign.status() != CampaignStatus.SENT) {
      throw new NewsletterCampaignRefusedException(NewsletterMessages.CAMPAIGN_NOT_SENT);
    }
    NewsletterCampaignWrite deleted = deleteSent(campaignId);
    if (!deleted.written()) {
      // A sent campaign stays sent: only another deletion took it since it was read
      throw notFound(campaignId);
    }
    // Once the deletion is committed: nothing serves its pictures
    newsletterPictureService.deleteCopies(deleted.fileIds());
    try {
      newsletterCampaignStorage.evictPageNumbers(campaignId);
    } catch (RuntimeException e) {
      LOG.warn("The numbers kept for the page of the deleted campaign {} can't be forgotten: nothing reads them, and they stay until the cache drops them", campaignId, e);
    }
  }

  /**
   * A write that throws is made again once. The case it is for is read from
   * PostgreSQL's documented row locks and not run on it: a recipient who
   * unsubscribes from the campaign while it is deleted writes a row the
   * deletion did not see, and the database refuses to orphan it. A write
   * that throws is rolled back, so the second one starts from what the
   * first found; but for a commit that went through and whose answer was
   * lost, where the second one finds no campaign: the deletion then answers
   * not found, and the pictures' files stay.
   */
  private NewsletterCampaignWrite deleteSent(long campaignId) {
    try {
      return newsletterCampaignWriter.deleteSent(campaignId);
    } catch (RuntimeException e) {
      LOG.debug("The deletion of campaign {} was refused, as when a recipient unsubscribes from it meanwhile: it is made again", campaignId, e);
      return newsletterCampaignWriter.deleteSent(campaignId);
    }
  }

  private static ObjectNotFoundException notFound(long campaignId) {
    return new ObjectNotFoundException(String.format("Newsletter campaign %s is not found", campaignId));
  }

}
