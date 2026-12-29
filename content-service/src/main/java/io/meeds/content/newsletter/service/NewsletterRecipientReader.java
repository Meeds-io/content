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

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SortedSet;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.content.newsletter.constant.DeliveryRecipientType;
import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterRecipientPage;
import io.meeds.content.newsletter.storage.NewsletterStorage;

/**
 * Lists who receives a newsletter: the enabled users each audience entry
 * names, entry after entry, then the email addresses that did not
 * unsubscribe. A user two entries name is listed twice.
 */
@Component
@Profile("layout")
public class NewsletterRecipientReader {

  static final int                    PAGE_SIZE       = 500;

  private static final int            COUNT_PAGE_SIZE = 5000;

  /** Starts the place of an email address, a user's being the place of the audience entry */
  private static final String         EMAILS          = "e";

  @Autowired
  private NewsletterRecipientsService newsletterRecipientsService;

  @Autowired
  private NewsletterStorage           newsletterStorage;

  @Autowired
  private IdentityManager             identityManager;

  /**
   * @param  newsletterId the newsletter, whose email addresses are read as they
   *                        are now, up to the last one
   * @param  audience     the campaign's audience entries, always in one order
   * @param  lastEmailId  the last email address the campaign is for: one added
   *                        later is for the next campaign
   * @param  from         where the page starts, empty for the first one
   * @param  members      the members already read, kept by the caller for one
   *                        turn
   * @return              the page
   */
  public NewsletterRecipientPage read(long newsletterId,
                                      List<NewsletterAudience> audience,
                                      long lastEmailId,
                                      String from,
                                      Map<String, SortedSet<String>> members) {
    String place = StringUtils.substringBefore(from, ":");
    String after = StringUtils.trimToNull(StringUtils.substringAfter(from, ":"));
    int index = place.isEmpty() ? 0 : getIndex(place, audience.size());
    if (index >= audience.size()) {
      long afterId = EMAILS.equals(place) && after != null ? Long.parseLong(after) : 0;
      List<Long> ids = newsletterStorage.getSubscribedEmailIds(newsletterId, afterId, lastEmailId, PAGE_SIZE);
      return new NewsletterRecipientPage(toPlace(EMAILS, ids.isEmpty() ? StringUtils.defaultString(after) : String.valueOf(ids.getLast())),
                                         DeliveryRecipientType.EMAIL,
                                         ids,
                                         ids.size() < PAGE_SIZE);
    }
    List<String> usernames = getUsernames(audience.get(index), after, PAGE_SIZE, members);
    String nextEntry = index + 1 < audience.size() ? String.valueOf(index + 1) : EMAILS;
    String next = usernames.size() < PAGE_SIZE ? toPlace(nextEntry, "") : toPlace(String.valueOf(index), usernames.getLast());
    return new NewsletterRecipientPage(next,
                                       DeliveryRecipientType.USER,
                                       usernames.stream().map(this::getEnabledUserId).filter(Objects::nonNull).distinct().toList(),
                                       false);
  }

  /**
   * @return how many recipients a newsletter has, a user counted once
   */
  public long count(long newsletterId, List<NewsletterAudience> audience) {
    return countUsers(audience) + newsletterStorage.countEmails(List.of(newsletterId)).getOrDefault(newsletterId, 0L);
  }

  /**
   * @param  newsletterId the newsletter
   * @param  audience     a campaign's audience entries
   * @param  lastEmailId  the last email address the campaign is for
   * @return              how many recipients the campaign has now, as its
   *                      sending lists them: a user counted once, and the
   *                      addresses up to that one that did not unsubscribe
   */
  public long count(long newsletterId, List<NewsletterAudience> audience, long lastEmailId) {
    return countUsers(audience) + newsletterStorage.countEmails(newsletterId, lastEmailId);
  }

  private int countUsers(List<NewsletterAudience> audience) {
    Set<String> usernames = new HashSet<>();
    for (NewsletterAudience entry : audience) {
      Map<String, SortedSet<String>> members = new HashMap<>();
      List<String> page;
      String after = null;
      do {
        page = getUsernames(entry, after, COUNT_PAGE_SIZE, members);
        usernames.addAll(page);
        after = page.isEmpty() ? null : page.getLast();
      } while (page.size() == COUNT_PAGE_SIZE);
    }
    return usernames.size();
  }

  private List<String> getUsernames(NewsletterAudience entry, String after, int limit, Map<String, SortedSet<String>> members) {
    if (entry.kind() == NewsletterAudienceKind.PUBLIC) {
      return List.of();
    } else if (entry.kind() == NewsletterAudienceKind.ALL_USERS || entry.kind() == NewsletterAudienceKind.INTERNAL) {
      return identityManager.getEnabledUsernames(entry.kind() == NewsletterAudienceKind.INTERNAL, after, limit);
    }
    SortedSet<String> usernames = members.computeIfAbsent(entry.kind() + ":" + entry.reference(),
                                                          _ -> newsletterRecipientsService.getEnabledMembers(entry));
    // The set's tail starts at its argument: the first name past it is the same with a character more
    return (after == null ? usernames : usernames.tailSet(after + '\0')).stream().limit(limit).toList();
  }

  private Long getEnabledUserId(String username) {
    Identity identity = identityManager.getOrCreateUserIdentity(username);
    return identity == null || !identity.isEnable() || identity.isDeleted() ? null : Long.valueOf(identity.getId());
  }

  private static int getIndex(String place, int entries) {
    return EMAILS.equals(place) ? entries : Integer.parseInt(place);
  }

  private static String toPlace(String entry, String after) {
    return entry + ":" + after;
  }

}
