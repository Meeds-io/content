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

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.organization.Group;
import org.exoplatform.services.organization.Membership;
import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.layout.model.RecipientsAccess;

/**
 * Whether every user recipient of a newsletter is a member of a space: what
 * a space alone opens is listed in the newsletter only then.
 */
@Service
public class NewsletterRecipientsService {

  /** How many memberships of a group are read at once */
  static final int            MEMBERSHIPS_PAGE = 100;

  private static final Log    LOG              = ExoLogger.getLogger(NewsletterRecipientsService.class);

  @Autowired
  private SpaceService        spaceService;

  @Autowired
  private OrganizationService organizationService;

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
   * @return true when no enabled user the entry names is outside the space:
   *         each is a member of it or a platform administrator, who opens any
   *         space's content. All users and internal users are never all
   *         inside one space; an entry or a space that cannot be read leaves
   *         the space's content out.
   */
  boolean noRecipientOutside(NewsletterAudience entry, long spaceId) {
    Space space = spaceId > 0 ? spaceService.getSpaceById(spaceId) : null;
    if (space == null || entry == null || entry.kind() == null) {
      return false;
    }
    return switch (entry.kind()) {
    case GUESTS -> noMemberOutside(SpaceUtils.PLATFORM_EXTERNALS_GROUP, space);
    case GROUP -> StringUtils.isNotBlank(entry.reference()) && noMemberOutside(entry.reference(), space);
    case SPACE -> isInside(entry.reference(), space);
    default -> false;
    };
  }

  private boolean isInside(String audienceSpaceId, Space space) {
    if (StringUtils.equals(audienceSpaceId, String.valueOf(space.getSpaceId()))) {
      return true;
    }
    Space audienceSpace = StringUtils.isNumeric(audienceSpaceId) ? spaceService.getSpaceById(Long.parseLong(audienceSpaceId)) : null;
    return audienceSpace != null && noMemberOutside(audienceSpace.getGroupId(), space);
  }

  private boolean noMemberOutside(String groupId, Space space) {
    if (StringUtils.equals(groupId, space.getGroupId())) {
      // Whoever holds a membership in the space's own group is a member of it
      return true;
    }
    try {
      Group group = organizationService.getGroupHandler().findGroupById(groupId);
      if (group == null) {
        return false;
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

}
