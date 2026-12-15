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

import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.storage.NewsletterStorage;
import io.meeds.social.space.template.service.SpaceTemplateService;

/**
 * Newsletters and the checks every other part of the module asks: who
 * manages a newsletter, who reads a campaign.
 */
@Service
public class NewsletterService {

  @Autowired
  private NewsletterStorage    newsletterStorage;

  @Autowired
  private UserACL              userAcl;

  @Autowired
  private SpaceService         spaceService;

  @Autowired
  private SpaceTemplateService spaceTemplateService;

  @Autowired
  private IdentityManager      identityManager;

  /**
   * @param  newsletterId the newsletter
   * @param  username     the user
   * @return              whether the user manages the newsletter, false for
   *                      an unknown newsletter or an anonymous user
   */
  public boolean canManage(long newsletterId, String username) {
    return canManage(newsletterStorage.getNewsletter(newsletterId), username);
  }

  /**
   * A platform administrator manages every newsletter. Otherwise the user
   * manages it when they can manage every one of its managing spaces (never on
   * an empty set), or, while its audience is Public, when they are its Public
   * manager and still administer at least one space.
   *
   * @param  newsletter the newsletter as {@link NewsletterStorage} read it,
   *                      never one built from a request: its audience type
   *                      and Public manager decide
   * @param  username   the user
   * @return            whether the user manages the newsletter
   */
  boolean canManage(Newsletter newsletter, String username) {
    if (newsletter == null || userAcl.isAnonymousUser(username)) {
      return false;
    } else if (userAcl.isAdministrator(userAcl.getUserIdentity(username))) {
      return true;
    } else if (canManageEveryManagingSpace(newsletter.id(), username)) {
      return true;
    } else {
      return isPublicManager(newsletter, username);
    }
  }

  /**
   * A campaign whose frozen audience is Public is read by anyone, an
   * anonymous visitor included. Otherwise its newsletter's managers read it,
   * then a signed-in user whom one entry of the campaign's frozen audience
   * admits, against their memberships read now.
   *
   * @param  campaignId the campaign
   * @param  username   the user, or null or the anonymous user name for an
   *                      anonymous visitor
   * @return            whether the user may read the campaign, false for an
   *                    unknown campaign
   */
  public boolean canViewCampaign(long campaignId, String username) {
    NewsletterCampaign campaign = newsletterStorage.getCampaign(campaignId);
    if (campaign == null) {
      return false;
    }
    List<NewsletterAudience> audience = newsletterStorage.getCampaignAudience(campaignId);
    if (audience.stream().anyMatch(entry -> entry.kind() == NewsletterAudienceKind.PUBLIC)) {
      return true;
    } else if (userAcl.isAnonymousUser(username)) {
      return false;
    } else if (canManage(campaign.newsletterId(), username)) {
      return true;
    }
    Identity aclIdentity = userAcl.getUserIdentity(username);
    return aclIdentity != null && audience.stream().anyMatch(entry -> isAdmitted(entry, aclIdentity, username));
  }

  private boolean canManageEveryManagingSpace(long newsletterId, String username) {
    List<Long> managingSpaceIds = newsletterStorage.getManagingSpaceIds(newsletterId);
    return !managingSpaceIds.isEmpty()
           && managingSpaceIds.stream().allMatch(spaceId -> spaceService.canManageSpace(spaceService.getSpaceById(spaceId), username));
  }

  private boolean isPublicManager(Newsletter newsletter, String username) {
    if (newsletter.audienceType() != NewsletterAudienceType.PUBLIC || newsletter.publicManagerId() == 0) {
      return false;
    }
    org.exoplatform.social.core.identity.model.Identity userIdentity = identityManager.getOrCreateUserIdentity(username);
    return userIdentity != null
           && StringUtils.equals(userIdentity.getId(), String.valueOf(newsletter.publicManagerId()))
           && administersASpace(username);
  }

  private boolean administersASpace(String username) {
    if (spaceService.getManagerSpacesCount(username) > 0 || spaceService.isSuperManager(username)) {
      return true;
    }
    List<Long> managedTemplateIds = spaceTemplateService.getManagingSpaceTemplates(username)
                                                        .stream()
                                                        .filter(templateId -> templateId != null && templateId > 0)
                                                        .toList();
    if (managedTemplateIds.isEmpty()) {
      return false;
    }
    Map<Long, Long> spacesByTemplate = spaceService.countSpacesByTemplate();
    return managedTemplateIds.stream()
                             .map(spacesByTemplate::get)
                             .anyMatch(count -> count != null && count > 0);
  }

  private boolean isAdmitted(NewsletterAudience entry, Identity aclIdentity, String username) {
    return switch (entry.kind()) {
    case ALL_USERS -> isEnabledUser(username);
    case INTERNAL -> !userAcl.isUserInGroup(aclIdentity, SpaceUtils.PLATFORM_EXTERNALS_GROUP);
    case GUESTS -> userAcl.isUserInGroup(aclIdentity, SpaceUtils.PLATFORM_EXTERNALS_GROUP);
    case GROUP -> StringUtils.isNotBlank(entry.reference()) && aclIdentity.isMemberOf(entry.reference());
    case SPACE -> isSpaceMember(entry.reference(), username);
    case PUBLIC -> true;
    };
  }

  private boolean isEnabledUser(String username) {
    org.exoplatform.social.core.identity.model.Identity userIdentity = identityManager.getOrCreateUserIdentity(username);
    return userIdentity != null && userIdentity.isEnable() && !userIdentity.isDeleted();
  }

  private boolean isSpaceMember(String spaceId, String username) {
    if (!StringUtils.isNumeric(spaceId)) {
      return false;
    }
    Space space = spaceService.getSpaceById(Long.parseLong(spaceId));
    return space != null && spaceService.isMember(space, username);
  }

}
