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
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.dao.NewsletterAudienceDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignAudienceDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignDAO;
import io.meeds.content.newsletter.dao.NewsletterDAO;
import io.meeds.content.newsletter.dao.NewsletterEmailDAO;
import io.meeds.content.newsletter.dao.NewsletterManagingSpaceDAO;
import io.meeds.content.newsletter.entity.NewsletterEmailEntity;
import io.meeds.content.newsletter.entity.NewsletterEntity;
import io.meeds.content.newsletter.entity.NewsletterManagingSpaceEntity;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterEmail;
import io.meeds.content.newsletter.model.NewsletterWrite;
import io.meeds.content.newsletter.util.NewsletterEntityMapper;
import io.meeds.content.newsletter.util.OffsetPageRequest;

/**
 * Reads and writes newsletters, their audience, managing spaces and email
 * addresses, and reads campaigns and their frozen audience. Nothing here is
 * cached: campaigns and lists carry no cache in the module. A write opens no
 * transaction: its caller holds the one its rows are written in.
 */
@Component
public class NewsletterStorage {

  /** The managers' list: the newsletter changed last comes first. */
  private static final Sort             LAST_UPDATED_FIRST = Sort.by(Sort.Order.desc("updatedDate"), Sort.Order.desc("id"));

  @Autowired
  private NewsletterDAO                 newsletterDAO;

  @Autowired
  private NewsletterAudienceDAO         newsletterAudienceDAO;

  @Autowired
  private NewsletterManagingSpaceDAO    newsletterManagingSpaceDAO;

  @Autowired
  private NewsletterEmailDAO            newsletterEmailDAO;

  @Autowired
  private NewsletterCampaignDAO         newsletterCampaignDAO;

  @Autowired
  private NewsletterCampaignAudienceDAO newsletterCampaignAudienceDAO;

  public Newsletter getNewsletter(long newsletterId) {
    return NewsletterEntityMapper.fromEntity(newsletterDAO.findById(newsletterId).orElse(null));
  }

  /**
   * @param  status the status
   * @param  offset how many newsletters to skip
   * @param  limit  how many to return at most
   * @return        the newsletters of that status, none deleted, the one
   *                changed last first
   */
  public List<Newsletter> getNewsletters(NewsletterStatus status, int offset, int limit) {
    return toNewsletters(newsletterDAO.findByStatusAndDeletedFalse(status, rows(offset, limit)));
  }

  /**
   * @param  status          the status
   * @param  spaceIds        the spaces the user can manage, possibly none
   * @param  publicManagerId the identity id of a user who administers a
   *                           space, 0 when that user has no identity
   * @param  offset          how many newsletters to skip
   * @param  limit           how many to return at most
   * @return                 the newsletters of that status whose every
   *                         managing space is among the given ones, never one
   *                         with no managing space, and the Public ones whose
   *                         Public manager is the given identity; none
   *                         deleted, the one changed last first
   */
  public List<Newsletter> getManagedNewsletters(NewsletterStatus status,
                                                Collection<Long> spaceIds,
                                                long publicManagerId,
                                                int offset,
                                                int limit) {
    Pageable rows = rows(offset, limit);
    List<NewsletterEntity> entities;
    if (spaceIds.isEmpty()) {
      entities = publicManagerId > 0 ?
                                     newsletterDAO.findByStatusAndDeletedFalseAndAudienceTypeAndPublicManagerId(status,
                                                                                                                NewsletterAudienceType.PUBLIC,
                                                                                                                publicManagerId,
                                                                                                                rows) :
                                     List.of();
    } else {
      entities = newsletterDAO.findManaged(status, spaceIds, NewsletterAudienceType.PUBLIC, publicManagerId, rows);
    }
    return toNewsletters(entities);
  }

  public List<NewsletterAudience> getAudience(long newsletterId) {
    return newsletterAudienceDAO.findByNewsletterIdOrderByIdAsc(newsletterId)
                                .stream()
                                .map(NewsletterEntityMapper::fromEntity)
                                .toList();
  }

  /**
   * @param  newsletterIds newsletters
   * @return               the audience rows of each newsletter that has some,
   *                       by newsletter id
   */
  public Map<Long, List<NewsletterAudience>> getAudiences(Collection<Long> newsletterIds) {
    if (newsletterIds.isEmpty()) {
      return Map.of();
    }
    return newsletterAudienceDAO.findByNewsletterIdInOrderByIdAsc(newsletterIds)
                                .stream()
                                .collect(Collectors.groupingBy(entity -> entity.getNewsletterId(),
                                                               Collectors.mapping(NewsletterEntityMapper::fromEntity,
                                                                                  Collectors.toList())));
  }

  public List<Long> getManagingSpaceIds(long newsletterId) {
    return newsletterManagingSpaceDAO.findByNewsletterIdOrderBySpaceIdAsc(newsletterId)
                                     .stream()
                                     .map(NewsletterManagingSpaceEntity::getSpaceId)
                                     .toList();
  }

  /**
   * @param  status a status
   * @return        the spaces that manage a newsletter of that status, none
   *                deleted, each once
   */
  public List<Long> getManagingSpaceIds(NewsletterStatus status) {
    return newsletterManagingSpaceDAO.findSpaceIdsByNewsletterStatus(status);
  }

  public List<NewsletterEmail> getEmails(long newsletterId) {
    return newsletterEmailDAO.findByNewsletterIdOrderByIdAsc(newsletterId)
                             .stream()
                             .map(NewsletterEntityMapper::fromEntity)
                             .toList();
  }

  /**
   * @param  newsletterIds newsletters
   * @return               for each newsletter that has one, the count of its
   *                       email addresses that did not unsubscribe
   */
  public Map<Long, Long> countEmails(Collection<Long> newsletterIds) {
    return newsletterIds.isEmpty() ? Map.of() : toCounts(newsletterEmailDAO.countSubscribedByNewsletterIds(newsletterIds));
  }

  /**
   * @param  newsletterIds newsletters
   * @return               for each newsletter that has one, the count of the
   *                       campaigns it has sent, tests left out
   */
  public Map<Long, Long> countSentCampaigns(Collection<Long> newsletterIds) {
    return newsletterIds.isEmpty() ? Map.of() :
                                   toCounts(newsletterCampaignDAO.countByNewsletterIds(newsletterIds,
                                                                                       CampaignKind.CAMPAIGN,
                                                                                       CampaignStatus.SENT));
  }

  /**
   * @param  address an address
   * @return         whether a newsletter holds it, a deleted one included
   */
  public boolean isAddressTaken(String address) {
    return newsletterDAO.existsByAddress(address);
  }

  /**
   * Inserts a newsletter as a draft with its audience, managing spaces and
   * email addresses. The insert reaches the database before the method
   * returns: an address another newsletter took meanwhile is refused here.
   *
   * @param  write   the checked save
   * @param  address the newsletter's address, read as free
   * @param  now     the creation date
   * @return         the newsletter
   */
  public Newsletter createNewsletter(NewsletterWrite write, String address, Instant now) {
    NewsletterEntity entity = new NewsletterEntity(null,
                                                   write.name(),
                                                   write.emailSubject(),
                                                   address,
                                                   write.audienceType(),
                                                   write.saverId(),
                                                   write.publicManagerIsSaver() ? write.saverId() : null,
                                                   null,
                                                   NewsletterStatus.DRAFT,
                                                   false,
                                                   now,
                                                   now,
                                                   null,
                                                   null,
                                                   null,
                                                   0,
                                                   null,
                                                   null,
                                                   null,
                                                   null);
    entity = newsletterDAO.saveAndFlush(entity);
    long newsletterId = entity.getId();
    saveAudience(newsletterId, write);
    saveEmails(newsletterId, write.emailAddresses(), List.of());
    return NewsletterEntityMapper.fromEntity(entity);
  }

  /**
   * Writes a save on a stored newsletter: its name, email subject and
   * audience type, its Public manager when the save sets one, and its
   * audience and managing spaces anew. An email address the save keeps keeps
   * its row, a new one gets a row, and one the save no longer holds loses its
   * row unless it unsubscribed.
   *
   * @param  newsletterId the newsletter
   * @param  write        the checked save
   * @param  now          the date of the save
   * @return              the newsletter, null when it does not exist or is
   *                      deleted
   */
  public Newsletter updateNewsletter(long newsletterId, NewsletterWrite write, Instant now) {
    NewsletterEntity entity = newsletterDAO.findById(newsletterId).orElse(null);
    if (entity == null || entity.isDeleted()) {
      return null;
    }
    entity.setName(write.name());
    entity.setEmailSubject(write.emailSubject());
    entity.setAudienceType(write.audienceType());
    if (write.publicManagerIsSaver()) {
      entity.setPublicManagerId(write.saverId());
    }
    entity.setUpdatedDate(now);
    entity = newsletterDAO.save(entity);
    List<NewsletterEmailEntity> storedEmails = newsletterEmailDAO.findByNewsletterIdOrderByIdAsc(newsletterId);
    newsletterAudienceDAO.deleteOfNewsletter(newsletterId);
    newsletterManagingSpaceDAO.deleteOfNewsletter(newsletterId);
    saveAudience(newsletterId, write);
    saveEmails(newsletterId, write.emailAddresses(), storedEmails);
    return NewsletterEntityMapper.fromEntity(entity);
  }

  /**
   * @param  newsletterId the newsletter
   * @param  now          the date of the deletion
   * @return              whether the newsletter was marked deleted: false
   *                      when it does not exist or was deleted already
   */
  public boolean markDeleted(long newsletterId, Instant now) {
    return newsletterDAO.markDeleted(newsletterId, now) > 0;
  }

  /**
   * @param  afterId the id after which the list starts, 0 from the first one
   * @return         the ids of the newsletter's addresses that did not
   *                 unsubscribe, in ascending order
   */
  public List<Long> getSubscribedEmailIds(long newsletterId, long afterId, int limit) {
    return newsletterEmailDAO.findSubscribedIds(newsletterId, afterId, PageRequest.of(0, limit));
  }

  /**
   * @return the address, null when its row no longer exists or it unsubscribed
   */
  public String getSubscribedAddress(long emailId) {
    return newsletterEmailDAO.findById(emailId).filter(email -> !email.isUnsubscribed()).map(NewsletterEmailEntity::getAddress).orElse(null);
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

  private void saveAudience(long newsletterId, NewsletterWrite write) {
    newsletterAudienceDAO.saveAll(write.audience()
                                       .stream()
                                       .map(audience -> NewsletterEntityMapper.toEntity(newsletterId, audience))
                                       .toList());
    newsletterManagingSpaceDAO.saveAll(write.managingSpaceIds()
                                            .stream()
                                            .map(spaceId -> new NewsletterManagingSpaceEntity(null, newsletterId, spaceId))
                                            .toList());
  }

  private void saveEmails(long newsletterId, List<String> emailAddresses, List<NewsletterEmailEntity> storedEmails) {
    Map<String, String> addressesByLowerCase = new LinkedHashMap<>();
    emailAddresses.forEach(address -> addressesByLowerCase.putIfAbsent(address.toLowerCase(Locale.ROOT), address));
    Set<String> storedLowerCases = storedEmails.stream().map(NewsletterEmailEntity::getAddressLower).collect(Collectors.toSet());
    List<Long> removedIds = storedEmails.stream()
                                        .filter(email -> !email.isUnsubscribed()
                                                         && !addressesByLowerCase.containsKey(email.getAddressLower()))
                                        .map(NewsletterEmailEntity::getId)
                                        .toList();
    if (!removedIds.isEmpty()) {
      newsletterEmailDAO.deleteAllByIdInBatch(removedIds);
    }
    newsletterEmailDAO.saveAll(addressesByLowerCase.entrySet()
                                                   .stream()
                                                   .filter(address -> !storedLowerCases.contains(address.getKey()))
                                                   .map(address -> new NewsletterEmailEntity(null,
                                                                                             newsletterId,
                                                                                             address.getValue(),
                                                                                             address.getKey(),
                                                                                             false))
                                                   .toList());
  }

  private static Pageable rows(int offset, int limit) {
    return new OffsetPageRequest(offset, limit, LAST_UPDATED_FIRST);
  }

  private static List<Newsletter> toNewsletters(List<NewsletterEntity> entities) {
    return entities.stream().map(NewsletterEntityMapper::fromEntity).toList();
  }

  private static Map<Long, Long> toCounts(List<Object[]> rows) {
    return rows.stream().collect(Collectors.toMap(row -> (Long) row[0], row -> (Long) row[1]));
  }

}
