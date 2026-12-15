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

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import io.meeds.content.newsletter.dao.NewsletterAudienceDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignAudienceDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignDAO;
import io.meeds.content.newsletter.dao.NewsletterDAO;
import io.meeds.content.newsletter.dao.NewsletterManagingSpaceDAO;
import io.meeds.content.newsletter.entity.NewsletterManagingSpaceEntity;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.util.NewsletterEntityMapper;

/**
 * Reads newsletters, their audience and managing spaces, campaigns and their
 * frozen audience. Nothing here is cached: campaigns and lists carry no cache
 * in the module.
 */
@Component
public class NewsletterStorage {

  @Autowired
  private NewsletterDAO                 newsletterDAO;

  @Autowired
  private NewsletterAudienceDAO         newsletterAudienceDAO;

  @Autowired
  private NewsletterManagingSpaceDAO    newsletterManagingSpaceDAO;

  @Autowired
  private NewsletterCampaignDAO         newsletterCampaignDAO;

  @Autowired
  private NewsletterCampaignAudienceDAO newsletterCampaignAudienceDAO;

  public Newsletter getNewsletter(long newsletterId) {
    return NewsletterEntityMapper.fromEntity(newsletterDAO.findById(newsletterId).orElse(null));
  }

  public List<NewsletterAudience> getAudience(long newsletterId) {
    return newsletterAudienceDAO.findByNewsletterIdOrderByIdAsc(newsletterId)
                                .stream()
                                .map(NewsletterEntityMapper::fromEntity)
                                .toList();
  }

  public List<Long> getManagingSpaceIds(long newsletterId) {
    return newsletterManagingSpaceDAO.findByNewsletterIdOrderBySpaceIdAsc(newsletterId)
                                     .stream()
                                     .map(NewsletterManagingSpaceEntity::getSpaceId)
                                     .toList();
  }

  public NewsletterCampaign getCampaign(long campaignId) {
    return NewsletterEntityMapper.fromEntity(newsletterCampaignDAO.findById(campaignId).orElse(null));
  }

  public List<NewsletterAudience> getCampaignAudience(long campaignId) {
    return newsletterCampaignAudienceDAO.findByCampaignIdOrderByIdAsc(campaignId)
                                        .stream()
                                        .map(NewsletterEntityMapper::fromEntity)
                                        .toList();
  }

}
