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
package io.meeds.content.newsletter.util;

import io.meeds.content.newsletter.entity.NewsletterAudienceEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignAudienceEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignEntity;
import io.meeds.content.newsletter.entity.NewsletterEmailEntity;
import io.meeds.content.newsletter.entity.NewsletterEntity;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterEmail;

public class NewsletterEntityMapper {

  private NewsletterEntityMapper() {
    // Utility class
  }

  public static Newsletter fromEntity(NewsletterEntity entity) {
    return entity == null ? null :
                          new Newsletter(entity.getId(),
                                         entity.getName(),
                                         entity.getEmailSubject(),
                                         entity.getAddress(),
                                         entity.getAudienceType(),
                                         entity.getCreatorId(),
                                         toId(entity.getPublicManagerId()),
                                         toId(entity.getLastEditorId()),
                                         entity.getStatus(),
                                         entity.isDeleted(),
                                         entity.getCreatedDate(),
                                         entity.getUpdatedDate());
  }

  public static NewsletterAudience fromEntity(NewsletterAudienceEntity entity) {
    return new NewsletterAudience(entity.getKind(), entity.getReference());
  }

  public static NewsletterAudience fromEntity(NewsletterCampaignAudienceEntity entity) {
    return new NewsletterAudience(entity.getKind(), entity.getReference());
  }

  public static NewsletterEmail fromEntity(NewsletterEmailEntity entity) {
    return new NewsletterEmail(entity.getId(), entity.getAddress(), entity.isUnsubscribed());
  }

  public static NewsletterAudienceEntity toEntity(long newsletterId, NewsletterAudience audience) {
    return new NewsletterAudienceEntity(null, newsletterId, audience.kind(), audience.reference());
  }

  public static NewsletterCampaign fromEntity(NewsletterCampaignEntity entity) {
    return entity == null ? null :
                          new NewsletterCampaign(entity.getId(),
                                                 entity.getNewsletterId(),
                                                 entity.getKind(),
                                                 entity.getCampaignDate(),
                                                 entity.getDateSuffix(),
                                                 entity.getRequestId(),
                                                 entity.getStatus(),
                                                 entity.getSentDate(),
                                                 entity.getCreatedDate());
  }

  private static long toId(Long id) {
    return id == null ? 0 : id;
  }

}
