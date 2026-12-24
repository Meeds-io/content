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

import java.time.Instant;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.organization.Group;
import org.exoplatform.services.organization.Membership;
import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.organization.User;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterDetails;
import io.meeds.content.newsletter.util.NewsletterPageUtils;
import io.meeds.layout.model.AudienceAccess;
import io.meeds.layout.model.RecipientsAccess;
import io.meeds.layout.service.LayoutDraftService;

/**
 * For whom a newsletter's page is shown to a requester, and whether every
 * user recipient of a newsletter is a member of a space: what a space alone
 * opens is listed in the newsletter only then. It answers layout's page
 * audience, so it exists only where the layout add-on runs.
 */
@Service
@Profile("layout")
public class NewsletterRecipientsService {

  /** How many memberships of a group are read at once */
  static final int                      MEMBERSHIPS_PAGE = 100;

  /** Every user recipient inside no space: only what is open to all users is listed */
  private static final RecipientsAccess NO_SPACE         = spaceId -> false;

  private static final Log              LOG              = ExoLogger.getLogger(NewsletterRecipientsService.class);

  @Autowired
  private SpaceService                  spaceService;

  @Autowired
  private OrganizationService           organizationService;

  @Autowired
  private NewsletterSiteService         newsletterSiteService;

  @Autowired
  private NewsletterDesignService       newsletterDesignService;

  @Autowired
  private NewsletterService             newsletterService;

  @Autowired
  private IdentityManager               identityManager;

  /**
   * @param  audience the newsletter's audience entries
   * @return          the answer for its user recipients, read per space when
   *                  first asked for this answer and kept for it alone: a
   *                  user who joins or leaves is seen at the next answer
   */
  public RecipientsAccess getRecipientsAccess(List<NewsletterAudience> audience) {
    List<NewsletterAudience> entries = List.copyOf(audience);
    Map<Long, Boolean> answers = new ConcurrentHashMap<>();
    return spaceId -> answers.computeIfAbsent(spaceId,
                                              id -> !entries.isEmpty() && entries.stream().allMatch(entry -> noRecipientOutside(entry, id)));
  }

  /**
   * For whom a page of the module's site is shown: a newsletter's live page,
   * and the requester's draft of it while the design lock in force names the
   * requester. A requester who manages the newsletter gets what its
   * recipients get: the items every user recipient can open, or, for a
   * Public newsletter, what the one who answers for its content can open
   * (the editing manager in the builder, the last one who saved it on the
   * live page, whether or not they still manage it, until the next Save).
   * One who no longer manages it gets on the live page only what is open to
   * all users, never the page's own permissions, which open every space to
   * its administrators. Any other page or requester gets no answer.
   *
   * @param  pageKey  a page, or a draft of one
   * @param  username the requester
   * @return          the answer, null for none
   */
  public AudienceAccess getPageAudienceAccess(PageKey pageKey, String username) {
    // A page whose name is no newsletter's is answered before any read: it is
    // asked for every page that shows a list
    long newsletterId = pageKey == null ? 0 : NewsletterPageUtils.getNewsletterId(pageKey.getName());
    if (newsletterId <= 0 || StringUtils.isBlank(username)) {
      return null;
    }
    String siteName = newsletterSiteService.getSiteName();
    if (StringUtils.isBlank(siteName) || !SiteKey.portal(siteName).equals(pageKey.getSite())) {
      return null;
    }
    NewsletterDesign design = newsletterDesignService.getDesign(newsletterId);
    if (design == null || StringUtils.isBlank(design.pageName())) {
      return null;
    }
    PageKey livePage = new PageKey(pageKey.getSite(), design.pageName());
    boolean draft = LayoutDraftService.draftPageKey(livePage, username).equals(pageKey);
    if (!draft && !livePage.equals(pageKey)) {
      return null;
    } else if (draft && !isLockedBy(design, username)) {
      return null;
    }
    NewsletterDetails details;
    try {
      details = newsletterService.getNewsletter(newsletterId, username);
    } catch (ObjectNotFoundException e) {
      // No recipient's view to one who does not manage it: what all users open
      return draft ? null : AudienceAccess.everyUserRecipient(NO_SPACE);
    }
    Newsletter newsletter = details.newsletter();
    if (newsletter.audienceType() == NewsletterAudienceType.PUBLIC || !hasUserRecipient(details.audience())) {
      // Public, or sent to email addresses only: what the one who answers for
      // its content can open, the editing manager in the builder, the last
      // one who saved it on the live page
      return AudienceAccess.editor(draft ? username : getLastEditor(newsletter, username));
    }
    return AudienceAccess.everyUserRecipient(getRecipientsAccess(details.audience()));
  }

  /**
   * For whom a campaign's contents are read: the audience it was asked for,
   * not the newsletter's of the moment
   *
   * @param  audience the campaign's audience entries
   * @param  editor   the one who answers for its content
   */
  public AudienceAccess getCampaignAccess(List<NewsletterAudience> audience, String editor) {
    boolean isPublic = audience.stream().anyMatch(entry -> entry.kind() == NewsletterAudienceKind.PUBLIC);
    return isPublic || !hasUserRecipient(audience) ? AudienceAccess.editor(editor)
                                                   : AudienceAccess.everyUserRecipient(getRecipientsAccess(audience));
  }

  /**
   * @param  audience a campaign's audience entries
   * @return          whether every user it names is a member of one of the
   *                  groups given, or a platform administrator, answered once
   *                  per list of groups; false when a group can't be read
   */
  public Predicate<List<String>> getGroupsAccess(List<NewsletterAudience> audience) {
    List<NewsletterAudience> entries = List.copyOf(audience);
    Map<List<String>, Boolean> answers = new ConcurrentHashMap<>();
    return groupIds -> answers.computeIfAbsent(List.copyOf(groupIds), groups -> isEveryUserInside(entries, groups));
  }

  /**
   * @param  audience the newsletter's audience entries
   * @return          whether one of them names an enabled user: All users and
   *                  Internal users always do; an entry whose group or space
   *                  no longer exists names no one; one whose users cannot be
   *                  read is taken as naming one, the recipients' check then
   *                  leaving out the content of each space it cannot read
   */
  boolean hasUserRecipient(List<NewsletterAudience> audience) {
    for (NewsletterAudience entry : audience) {
      if (entry == null || entry.kind() == null) {
        continue;
      }
      boolean named = switch (entry.kind()) {
      case ALL_USERS, INTERNAL -> true;
      case GUESTS -> hasEnabledMember(SpaceUtils.PLATFORM_EXTERNALS_GROUP);
      case GROUP -> StringUtils.isNotBlank(entry.reference()) && hasEnabledMember(entry.reference());
      case SPACE -> spaceHasEnabledMember(entry.reference());
      default -> false;
      };
      if (named) {
        return true;
      }
    }
    return false;
  }

  /**
   * @return true when no enabled user the entry names is outside the space:
   *         each is a member of it or a platform administrator, who opens any
   *         space's content. All users and internal users are never all
   *         inside one space; an entry whose group or space no longer exists
   *         names no one, so none is outside; an entry or a space that cannot
   *         be read leaves the space's content out.
   */
  boolean noRecipientOutside(NewsletterAudience entry, long spaceId) {
    if (spaceId <= 0 || entry == null || entry.kind() == null) {
      return false;
    }
    try {
      Space space = spaceService.getSpaceById(spaceId);
      if (space == null) {
        return false;
      }
      return switch (entry.kind()) {
      case GUESTS -> noMemberOutside(SpaceUtils.PLATFORM_EXTERNALS_GROUP, space);
      case GROUP -> StringUtils.isNotBlank(entry.reference()) && noMemberOutside(entry.reference(), space);
      case SPACE -> isInside(entry.reference(), space);
      default -> false;
      };
    } catch (RuntimeException e) {
      // Asked item by item once the page's answer is returned: a failure
      // here would fail the list it is asked for
      LOG.warn("Space {} or a space of the newsletter's audience can't be read: its content is left out of the newsletter", spaceId, e);
      return false;
    }
  }

  /**
   * @param  entry an audience entry that names guests, a group or a space
   * @return       the enabled users it names, in ascending order, none when the
   *               group or space no longer exists
   */
  SortedSet<String> getEnabledMembers(NewsletterAudience entry) {
    String groupId = entry.kind() == NewsletterAudienceKind.GUESTS ? SpaceUtils.PLATFORM_EXTERNALS_GROUP : entry.reference();
    if (entry.kind() == NewsletterAudienceKind.SPACE) {
      groupId = getSpaceGroupId(entry.reference());
    }
    try {
      return StringUtils.isBlank(groupId) ? new TreeSet<>() : getUsernames(groupId);
    } catch (Exception e) { // NOSONAR the organization's handlers declare Exception
      throw new IllegalStateException(String.format("The users of group '%s' can't be read", groupId), e);
    }
  }

  private boolean isEveryUserInside(List<NewsletterAudience> audience, List<String> groupIds) {
    try {
      Set<String> members = new HashSet<>();
      for (NewsletterAudience entry : audience) {
        String groupId = switch (entry.kind()) {
        case GUESTS -> SpaceUtils.PLATFORM_EXTERNALS_GROUP;
        case GROUP -> entry.reference();
        case SPACE -> getSpaceGroupId(entry.reference());
        default -> null;
        };
        if (groupId == null) {
          return false;
        } else if (groupId.isEmpty() || groupIds.contains(groupId)) {
          continue;
        } else if (members.isEmpty()) {
          for (String id : groupIds) {
            members.addAll(getUsernames(id));
          }
        }
        if (!getUsernames(groupId).stream().allMatch(username -> members.contains(username) || spaceService.isSuperManager(username))) {
          return false;
        }
      }
      return !audience.isEmpty();
    } catch (Exception e) { // NOSONAR the organization's handlers declare Exception
      LOG.warn("The users of the newsletter's audience or of groups {} can't be read: the content they open is shown as restricted", groupIds, e);
      return false;
    }
  }

  /** @return the space's group, empty for a space that no longer exists: it has no member */
  private String getSpaceGroupId(String spaceId) {
    Space space = StringUtils.isNumeric(spaceId) ? spaceService.getSpaceById(Long.parseLong(spaceId)) : null;
    return space == null ? "" : space.getGroupId();
  }

  /** @return the enabled users of a group, in ascending order, none for one that no longer exists */
  private SortedSet<String> getUsernames(String groupId) throws Exception { // NOSONAR the organization's handlers declare it
    SortedSet<String> usernames = new TreeSet<>();
    if (organizationService.getGroupHandler().findGroupById(groupId) != null) {
      ListAccess<User> users = organizationService.getUserHandler().findUsersByGroupId(groupId);
      int size = users.getSize();
      for (int offset = 0; offset < size; offset += MEMBERSHIPS_PAGE) {
        for (User user : users.load(offset, Math.min(MEMBERSHIPS_PAGE, size - offset))) {
          usernames.add(user.getUserName());
        }
      }
    }
    return usernames;
  }

  private boolean isInside(String audienceSpaceId, Space space) {
    if (StringUtils.equals(audienceSpaceId, String.valueOf(space.getSpaceId()))) {
      return true;
    } else if (!StringUtils.isNumeric(audienceSpaceId)) {
      return false;
    }
    Space audienceSpace = spaceService.getSpaceById(Long.parseLong(audienceSpaceId));
    // A space that no longer exists has no member
    return audienceSpace == null || noMemberOutside(audienceSpace.getGroupId(), space);
  }

  /**
   * @return whether the group holds an enabled user, read by pages up to the
   *         first; a group that cannot be read is taken as holding one
   */
  private boolean hasEnabledMember(String groupId) {
    if (StringUtils.isBlank(groupId)) {
      return true;
    }
    try {
      Group group = organizationService.getGroupHandler().findGroupById(groupId);
      if (group == null) {
        return false;
      }
      ListAccess<Membership> memberships = organizationService.getMembershipHandler().findAllMembershipsByGroup(group);
      int size = memberships.getSize();
      for (int offset = 0; offset < size; offset += MEMBERSHIPS_PAGE) {
        for (Membership membership : memberships.load(offset, Math.min(MEMBERSHIPS_PAGE, size - offset))) {
          if (organizationService.getUserHandler().findUserByName(membership.getUserName()) != null) {
            return true;
          }
        }
      }
      return false;
    } catch (Exception e) { // NOSONAR the organization's handlers declare Exception
      LOG.warn("The users of group '{}' can't be read: the newsletter is taken as sent to users", groupId, e);
      return true;
    }
  }

  /**
   * @return whether the space of that id holds an enabled user: a space that
   *         no longer exists holds none; one that cannot be read is taken as
   *         holding one
   */
  private boolean spaceHasEnabledMember(String spaceId) {
    try {
      Space space = StringUtils.isNumeric(spaceId) ? spaceService.getSpaceById(Long.parseLong(spaceId)) : null;
      return space != null && hasEnabledMember(space.getGroupId());
    } catch (RuntimeException e) {
      LOG.warn("Space {} can't be read: the newsletter is taken as sent to users", spaceId, e);
      return true;
    }
  }

  private boolean noMemberOutside(String groupId, Space space) {
    if (StringUtils.isBlank(groupId)) {
      return false;
    } else if (StringUtils.equals(groupId, space.getGroupId())) {
      // Whoever holds a membership in the space's own group is a member of it
      return true;
    }
    try {
      Group group = organizationService.getGroupHandler().findGroupById(groupId);
      if (group == null) {
        // Nobody holds a membership in a group that no longer exists
        return true;
      }
      String[] spaceMembers = space.getMembers();
      Set<String> members = spaceMembers == null ? Set.of() : new HashSet<>(Arrays.asList(spaceMembers));
      Set<String> insiders = new HashSet<>();
      ListAccess<Membership> memberships = organizationService.getMembershipHandler().findAllMembershipsByGroup(group);
      int size = memberships.getSize();
      for (int offset = 0; offset < size; offset += MEMBERSHIPS_PAGE) {
        for (Membership membership : memberships.load(offset, Math.min(MEMBERSHIPS_PAGE, size - offset))) {
          String username = membership.getUserName();
          if (insiders.contains(username)) {
            continue;
          } else if (members.contains(username) || spaceService.isSuperManager(username)) {
            insiders.add(username);
          } else if (organizationService.getUserHandler().findUserByName(username) != null) {
            // An enabled user outside the space: a disabled one gets nothing
            return false;
          }
        }
      }
      return true;
    } catch (Exception e) { // NOSONAR the organization's handlers declare Exception
      LOG.warn("The users of group '{}' can't be read: the content of space {} is left out of the newsletter", groupId, space.getId(), e);
      return false;
    }
  }

  private boolean isLockedBy(NewsletterDesign design, String username) {
    Identity identity = identityManager.getOrCreateUserIdentity(username);
    return identity != null
           && design.isLocked(Instant.now().minus(NewsletterTemplateService.LOCK_STALE_AFTER))
           && StringUtils.equals(identity.getId(), String.valueOf(design.designLockedBy()));
  }

  /**
   * @param  newsletter a newsletter
   * @param  username   the requester
   * @return            the last manager who saved the design, the requester
   *                    before the first Save
   */
  public String getLastEditor(Newsletter newsletter, String username) {
    Identity lastEditor = newsletter.lastEditorId() > 0 ? identityManager.getIdentity(String.valueOf(newsletter.lastEditorId())) : null;
    return lastEditor == null || StringUtils.isBlank(lastEditor.getRemoteId()) ? username : lastEditor.getRemoteId();
  }

  /**
   * As whom a campaign's contents are read, when it is composed as at each
   * check before its emails leave
   *
   * @param  newsletter  the campaign's newsletter
   * @param  requesterId the social identity id of the manager who asked for it
   * @return             the last manager who saved the design, who asked for
   *                     the campaign before the first Save
   */
  public String getCampaignEditor(Newsletter newsletter, long requesterId) {
    Identity requester = identityManager.getIdentity(requesterId);
    return getLastEditor(newsletter, requester == null ? null : requester.getRemoteId());
  }

}
