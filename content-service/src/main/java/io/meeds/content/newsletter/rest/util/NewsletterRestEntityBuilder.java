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
package io.meeds.content.newsletter.rest.util;

import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.organization.Group;
import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterCampaignPage;
import io.meeds.content.newsletter.model.NewsletterCampaignSummary;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterDetails;
import io.meeds.content.newsletter.model.NewsletterEmail;
import io.meeds.content.newsletter.model.NewsletterPage;
import io.meeds.content.newsletter.model.NewsletterSave;
import io.meeds.content.newsletter.model.NewsletterSummary;
import io.meeds.content.newsletter.rest.model.NewsletterAudienceRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterCampaignListRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterCampaignRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterEmailRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterListRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterSaveRestEntity;
import io.meeds.content.newsletter.service.NewsletterDesignService;
import io.meeds.content.newsletter.service.NewsletterTemplateService;
import io.meeds.content.newsletter.util.NewsletterAddressUtils;

/**
 * Builds what the newsletters' REST answers, and reads what it receives. It
 * asks the spaces and the groups only for what shows an audience row: its
 * name and, for a space, its avatar.
 */
@Component
public class NewsletterRestEntityBuilder {

  private static final Log                          LOG = ExoLogger.getLogger(NewsletterRestEntityBuilder.class);

  @Autowired
  private SpaceService                              spaceService;

  @Autowired
  private OrganizationService                       organizationService;

  @Autowired
  private NewsletterDesignService                   newsletterDesignService;

  @Autowired
  private ObjectProvider<NewsletterTemplateService> newsletterTemplateService;

  public NewsletterListRestEntity toRestEntity(NewsletterPage page) {
    return new NewsletterListRestEntity(page.newsletters().stream().map(this::toRestEntity).toList(), page.hasMore());
  }

  /**
   * @param  page     the campaigns the user reads
   * @param  username the user: a hidden space they can't view is left out of
   *                    what a campaign was sent to
   * @return          the page
   */
  public NewsletterCampaignListRestEntity toRestEntity(NewsletterCampaignPage page, String username) {
    return new NewsletterCampaignListRestEntity(page.campaigns().stream().map(summary -> toRestEntity(summary, username)).toList(),
                                                page.hasMore());
  }

  public NewsletterRestEntity toRestEntity(NewsletterSummary summary) {
    return toRestEntity(summary.newsletter(), summary.audience(), null, summary.emailsCount(), summary.campaignsCount());
  }

  public NewsletterRestEntity toRestEntity(NewsletterDetails details) {
    List<NewsletterEmail> emails = details.emails();
    NewsletterRestEntity entity = toRestEntity(details.newsletter(),
                                               details.audience(),
                                               emails.stream()
                                                     .map(email -> new NewsletterEmailRestEntity(email.address(), email.unsubscribed()))
                                                     .toList(),
                                               emails.stream().filter(email -> !email.unsubscribed()).count(),
                                               null);
    NewsletterDesign design = newsletterDesignService.getDesign(details.newsletter().id());
    boolean hasDesign = design != null && StringUtils.isNotBlank(design.pageName());
    entity.setHasDesign(hasDesign);
    entity.setCampaignsSkipped(details.skipped());
    entity.setTemplateId(hasDesign ? design.templateId() : null);
    // The template pick exists only where the layout add-on runs
    NewsletterTemplateService templateService = newsletterTemplateService.getIfAvailable();
    long defaultTemplateId = templateService == null ? 0 : templateService.getDefaultTemplateId();
    entity.setDefaultTemplateId(defaultTemplateId > 0 ? defaultTemplateId : null);
    return entity;
  }

  public NewsletterSave toSave(NewsletterSaveRestEntity entity) {
    List<NewsletterAudience> audience = entity.getAudience() == null ? List.of() :
                                                                     entity.getAudience()
                                                                           .stream()
                                                                           .map(NewsletterRestEntityBuilder::toAudience)
                                                                           .toList();
    return new NewsletterSave(entity.getName(),
                              entity.getEmailSubject(),
                              entity.getAudienceType(),
                              audience,
                              entity.getEmailAddresses());
  }

  private NewsletterRestEntity toRestEntity(Newsletter newsletter,
                                            List<NewsletterAudience> audience,
                                            List<NewsletterEmailRestEntity> emails,
                                            long emailsCount,
                                            Long campaignsCount) {
    return new NewsletterRestEntity(newsletter.id(),
                                    newsletter.name(),
                                    newsletter.emailSubject(),
                                    newsletter.address(),
                                    newsletter.audienceType(),
                                    audience.stream().map(this::toRestEntity).toList(),
                                    emails,
                                    emailsCount,
                                    campaignsCount,
                                    newsletter.status(),
                                    newsletter.updatedDate().toEpochMilli(),
                                    null,
                                    null,
                                    null,
                                    null);
  }

  private NewsletterCampaignRestEntity toRestEntity(NewsletterCampaignSummary summary, String username) {
    NewsletterCampaign campaign = summary.campaign();
    return new NewsletterCampaignRestEntity(campaign.id(),
                                            campaign.newsletterId(),
                                            summary.newsletter().name(),
                                            campaign.campaignDate().toString(),
                                            NewsletterAddressUtils.toCampaignPath(summary.newsletter().address(),
                                                                                  campaign.campaignDate(),
                                                                                  campaign.dateSuffix()),
                                            toAudienceType(summary.audience()),
                                            summary.audience()
                                                   .stream()
                                                   .filter(entry -> summary.manager() || !isHidden(entry, username))
                                                   .map(this::toRestEntity)
                                                   .toList(),
                                            summary.emailsCount(),
                                            summary.campaignsCount(),
                                            summary.manager());
  }

  /** The audience the campaign was sent to, which its newsletter may no longer have */
  private static NewsletterAudienceType toAudienceType(List<NewsletterAudience> audience) {
    if (audience.isEmpty()) {
      return null;
    }
    return switch (audience.getFirst().kind()) {
    case ALL_USERS -> NewsletterAudienceType.ALL_USERS;
    case INTERNAL -> NewsletterAudienceType.INTERNAL;
    case GUESTS -> NewsletterAudienceType.GUESTS;
    case PUBLIC -> NewsletterAudienceType.PUBLIC;
    case GROUP, SPACE -> audience.stream().allMatch(entry -> entry.kind() == NewsletterAudienceKind.SPACE) ? NewsletterAudienceType.SPACES
                                                                                                          : NewsletterAudienceType.GROUPS;
    };
  }

  private boolean isHidden(NewsletterAudience entry, String username) {
    boolean spaceGroup = entry.kind() == NewsletterAudienceKind.GROUP && StringUtils.startsWith(entry.reference(), SpaceUtils.SPACE_GROUP + "/");
    if (entry.kind() != NewsletterAudienceKind.SPACE && !spaceGroup) {
      return false;
    }
    Space space = spaceGroup ? spaceService.getSpaceByGroupId(entry.reference()) : spaceService.getSpaceById(entry.reference());
    return space == null || Space.HIDDEN.equals(space.getVisibility()) && !spaceService.canViewSpace(space, username);
  }

  private NewsletterAudienceRestEntity toRestEntity(NewsletterAudience audience) {
    NewsletterAudienceRestEntity entity = new NewsletterAudienceRestEntity(audience.kind(), audience.reference(), null, null, null);
    if (audience.kind() == NewsletterAudienceKind.SPACE && StringUtils.isNumeric(audience.reference())) {
      Space space = spaceService.getSpaceById(audience.reference());
      if (space != null) {
        entity.setName(space.getDisplayName());
        entity.setPrettyName(space.getPrettyName());
        entity.setAvatarUrl(space.getAvatarUrl());
      }
    } else if (audience.kind() == NewsletterAudienceKind.GROUP) {
      entity.setName(getGroupLabel(audience.reference()));
    }
    return entity;
  }

  private String getGroupLabel(String groupId) {
    try {
      Group group = organizationService.getGroupHandler().findGroupById(groupId);
      return group == null ? null : StringUtils.firstNonBlank(group.getLabel(), group.getGroupName());
    } catch (Exception e) {
      LOG.debug("Group '{}' could not be read", groupId, e);
      return null;
    }
  }

  private static NewsletterAudience toAudience(NewsletterAudienceRestEntity row) {
    return row == null ? null : new NewsletterAudience(row.getKind(), row.getReference());
  }

}
