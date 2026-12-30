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

import org.apache.commons.lang3.StringUtils;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterSendingMode;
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
import io.meeds.content.newsletter.model.NewsletterReader;
import io.meeds.content.newsletter.model.NewsletterSchedule;
import io.meeds.content.newsletter.model.NewsletterScheduledRun;
import io.meeds.content.newsletter.model.NewsletterWaitingCampaign;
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

  private static final int              SECONDS_PER_MINUTE = 60;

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
   * @param  query  what their name holds, whatever its case, blank for any
   * @param  offset how many newsletters to skip
   * @param  limit  how many to return at most
   * @return        the newsletters of that status, none deleted and no draft
   *                that was sent or is being sent, the one changed last first
   */
  public List<Newsletter> getNewsletters(NewsletterStatus status, String query, int offset, int limit) {
    return toNewsletters(newsletterDAO.findListed(status, toNamePattern(query), rows(offset, limit)));
  }

  /**
   * @param  status          the status
   * @param  query           what their name holds, whatever its case, blank for
   *                           any
   * @param  spaceIds        the spaces the user can manage, possibly none
   * @param  publicManagerId the identity id of a user who administers a
   *                           space, 0 when that user has no identity
   * @param  offset          how many newsletters to skip
   * @param  limit           how many to return at most
   * @return                 among the newsletters {@link #getNewsletters}
   *                         reads, those whose every managing space is among
   *                         the given ones, never one with no managing space,
   *                         and the Public ones whose Public manager is the
   *                         given identity
   */
  public List<Newsletter> getManagedNewsletters(NewsletterStatus status,
                                                String query,
                                                Collection<Long> spaceIds,
                                                long publicManagerId,
                                                int offset,
                                                int limit) {
    return toNewsletters(newsletterDAO.findManaged(status, toNamePattern(query), orNoId(spaceIds), publicManagerId, rows(offset, limit)));
  }

  /**
   * @return the ids of those newsletters the user manages, the deleted ones
   *         included
   */
  public List<Long> getManagedNewsletterIds(Collection<Long> newsletterIds, Collection<Long> spaceIds, long publicManagerId) {
    return newsletterIds.isEmpty() ? List.of() : newsletterDAO.findManagedIds(newsletterIds, orNoId(spaceIds), publicManagerId);
  }

  /**
   * @param  reader what decides the campaigns the user reads
   * @param  query  what the newsletter's name holds, whatever its case, blank
   *                  for any
   * @param  offset how many campaigns to skip
   * @param  limit  how many to return at most
   * @return        the sent campaigns the user reads, newest first
   */
  public List<NewsletterCampaign> getReadableCampaigns(NewsletterReader reader, String query, int offset, int limit) {
    return newsletterCampaignDAO.findReadable(toNamePattern(query),
                                              reader.administrator(),
                                              orNoId(reader.managedSpaceIds()),
                                              reader.publicManagerId(),
                                              reader.kinds(),
                                              orNoReference(reader.groupIds()),
                                              toReferences(reader.spaceIds()),
                                              orNoId(reader.spaceIds()),
                                              reader.everySpace(),
                                              new OffsetPageRequest(offset, limit, Sort.unsorted()));
  }

  /**
   * All of them, since a page counts and lists them: a row each, no email
   *
   * @param  reader  what decides the campaigns the user reads
   * @param  address a newsletter's address
   * @return         its campaigns the user reads, sent or being sent, newest
   *                 first
   */
  public List<NewsletterCampaign> getReadableCampaigns(NewsletterReader reader, String address) {
    return newsletterCampaignDAO.findReadableByAddress(address,
                                                       List.of(CampaignStatus.SENDING, CampaignStatus.SENT),
                                                       reader.administrator(),
                                                       orNoId(reader.managedSpaceIds()),
                                                       reader.publicManagerId(),
                                                       reader.kinds(),
                                                       orNoReference(reader.groupIds()),
                                                       toReferences(reader.spaceIds()),
                                                       orNoId(reader.spaceIds()),
                                                       reader.everySpace());
  }

  /**
   * @return how many sent campaigns the user reads of each newsletter that has
   *         some, by newsletter id
   */
  public Map<Long, Long> countReadableCampaigns(NewsletterReader reader, Collection<Long> newsletterIds) {
    return newsletterIds.isEmpty() ? Map.of() :
                                   toCounts(newsletterCampaignDAO.countReadable(newsletterIds,
                                                                                reader.administrator(),
                                                                                orNoId(reader.managedSpaceIds()),
                                                                                reader.publicManagerId(),
                                                                                reader.kinds(),
                                                                                orNoReference(reader.groupIds()),
                                                                                toReferences(reader.spaceIds()),
                                                                                orNoId(reader.spaceIds()),
                                                                                reader.everySpace()));
  }

  /**
   * @return the newsletters by id, the deleted ones included
   */
  public Map<Long, Newsletter> getNewslettersById(Collection<Long> newsletterIds) {
    return newsletterDAO.findAllById(newsletterIds)
                        .stream()
                        .map(NewsletterEntityMapper::fromEntity)
                        .collect(Collectors.toMap(Newsletter::id, Function.identity()));
  }

  /**
   * @return the audience rows of each campaign that has some, by campaign id
   */
  public Map<Long, List<NewsletterAudience>> getCampaignAudiences(Collection<Long> campaignIds) {
    if (campaignIds.isEmpty()) {
      return Map.of();
    }
    return newsletterCampaignAudienceDAO.findByCampaignIdInOrderByIdAsc(campaignIds)
                                        .stream()
                                        .collect(Collectors.groupingBy(entity -> entity.getCampaignId(),
                                                                       Collectors.mapping(NewsletterEntityMapper::fromEntity,
                                                                                          Collectors.toList())));
  }

  /**
   * @return the spaces that manage a newsletter with a campaign sent or being
   *         sent, a deleted one included, each once
   */
  public List<Long> getManagingSpaceIdsOfCampaigns() {
    return newsletterManagingSpaceDAO.findSpaceIdsByCampaign(CampaignKind.CAMPAIGN, List.of(CampaignStatus.SENDING, CampaignStatus.SENT));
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
    List<Long> spaceIds = newsletterManagingSpaceDAO.findSpaceIdsByNewsletterStatus(status);
    if (status != NewsletterStatus.SCHEDULED) {
      return spaceIds;
    }
    // A newsletter whose campaign waits for an approval is listed with the scheduled ones, whatever its status
    return Stream.concat(spaceIds.stream(),
                         newsletterManagingSpaceDAO.findSpaceIdsByCampaign(CampaignKind.CAMPAIGN, List.of(CampaignStatus.WAITING)).stream())
                 .distinct()
                 .toList();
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
   * @param  newsletterIds newsletters
   * @return               for each of them that has one, its campaign that
   *                       waits for an approval: of several, the one
   *                       prepared first
   */
  public Map<Long, NewsletterWaitingCampaign> getWaitingCampaigns(Collection<Long> newsletterIds) {
    return newsletterIds.isEmpty() ? Map.of() :
                                   newsletterCampaignDAO.findFirstWaiting(newsletterIds, CampaignKind.CAMPAIGN, CampaignStatus.WAITING)
                                                        .stream()
                                                        .collect(Collectors.toMap(NewsletterWaitingCampaign::newsletterId, Function.identity()));
  }

  /**
   * @param  lastEmailId the id the count never goes past
   * @return             how many email addresses of the newsletter, up to
   *                     that one, did not unsubscribe
   */
  public long countEmails(long newsletterId, long lastEmailId) {
    return newsletterEmailDAO.countSubscribedUpTo(newsletterId, lastEmailId);
  }

  /**
   * @param  newsletterIds newsletters
   * @return               for each newsletter that sent one, the campaign it
   *                       sent last, tests left out
   */
  public Map<Long, NewsletterCampaign> getLastSentCampaigns(Collection<Long> newsletterIds) {
    return newsletterIds.isEmpty() ? Map.of() :
                                   newsletterCampaignDAO.findLastSent(newsletterIds)
                                                        .stream()
                                                        .collect(Collectors.toMap(NewsletterCampaign::newsletterId,
                                                                                  Function.identity(),
                                                                                  (first, second) -> first.id() > second.id() ? first : second));
  }

  /**
   * Schedules a newsletter, or changes its schedule. Its next run is computed
   * anew, and the run its managers were told of forgotten, only when it had
   * no schedule or when the rule changes: a change of the mode alone keeps
   * the occurrence that is planned.
   *
   * @param  newsletterId the newsletter
   * @param  schedule     the schedule, its time to the minute
   * @param  firstRun     the first occurrence of that schedule saved now
   * @param  now          the date of the save
   * @return              the newsletter, null when it does not exist or is
   *                      deleted
   */
  public Newsletter schedule(long newsletterId, NewsletterSchedule schedule, Instant firstRun, Instant now) {
    int day = schedule.day();
    int time = schedule.time().toSecondOfDay() / SECONDS_PER_MINUTE;
    // Each statement decides for itself: neither reads the row before it writes it
    if (newsletterDAO.setScheduleMode(newsletterId, schedule.frequency(), day, time, schedule.mode(), now) == 0
        && newsletterDAO.schedule(newsletterId, schedule.frequency(), day, time, schedule.mode(), firstRun, now) == 0) {
      return null;
    }
    return getNewsletter(newsletterId);
  }

  /**
   * @param  newsletterId the newsletter
   * @return              what becomes of a campaign once prepared, as its
   *                      schedule says now, read from the database; null when
   *                      it has no schedule
   */
  public NewsletterSendingMode getScheduleMode(long newsletterId) {
    return newsletterDAO.findScheduleMode(newsletterId);
  }

  /**
   * @param  newsletterId the newsletter
   * @return              whether its schedule ended: false when it had none
   */
  public boolean unschedule(long newsletterId) {
    return newsletterDAO.unschedule(newsletterId) > 0;
  }

  /**
   * @param  now   the current time
   * @param  limit how many to return
   * @return       the scheduled newsletters whose next run is due, each with
   *               that run, the one due first first
   */
  public List<NewsletterScheduledRun> getDueRuns(Instant now, int limit) {
    return toRuns(newsletterDAO.findDue(now, PageRequest.of(0, limit)));
  }

  /**
   * @param  newsletterId the newsletter
   * @param  dueRun       its next run as read
   * @param  nextRun      the run that follows the one a campaign is made for
   * @return              whether this call moved its next run on: false when
   *                      another one did, or the schedule changed or ended
   */
  public boolean claimRun(long newsletterId, Instant dueRun, Instant nextRun) {
    return newsletterDAO.claimRun(newsletterId, dueRun, nextRun) > 0;
  }

  /**
   * @param  now         the current time
   * @param  noticeUntil the latest run whose notice is due
   * @param  limit       how many to return
   * @return             the scheduled newsletters whose managers are to be
   *                     told of their next run, each with that run
   */
  public List<NewsletterScheduledRun> getRunsToNotice(Instant now, Instant noticeUntil, int limit) {
    return toRuns(newsletterDAO.findToNotice(now, noticeUntil, PageRequest.of(0, limit)));
  }

  /**
   * @param  newsletterId the newsletter
   * @param  run          its next run as read
   * @return              whether this call recorded that its managers are
   *                      told of that run
   */
  public boolean markNoticed(long newsletterId, Instant run) {
    return newsletterDAO.markNoticed(newsletterId, run) > 0;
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
   * @param  lastId  the id the list never goes past
   * @return         the ids of the newsletter's addresses that did not
   *                 unsubscribe, in ascending order
   */
  public List<Long> getSubscribedEmailIds(long newsletterId, long afterId, long lastId, int limit) {
    return newsletterEmailDAO.findSubscribedIds(newsletterId, afterId, lastId, PageRequest.of(0, limit));
  }

  /**
   * @return the address, null when its row no longer exists or it unsubscribed
   */
  public String getSubscribedAddress(long emailId) {
    return newsletterEmailDAO.findById(emailId).filter(email -> !email.isUnsubscribed()).map(NewsletterEmailEntity::getAddress).orElse(null);
  }

  /**
   * @return whether a newsletter still holds the address, unsubscribed or not
   */
  public boolean hasEmail(long emailId) {
    return newsletterEmailDAO.existsById(emailId);
  }

  public NewsletterCampaign getCampaign(long campaignId) {
    return newsletterCampaignDAO.findCampaign(campaignId);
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

  /** A name that holds the query as typed: neither % nor _ stands for anything else */
  private static String toNamePattern(String query) {
    String name = StringUtils.trimToEmpty(query).toLowerCase(Locale.ROOT);
    return "%" + name.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
  }

  /** No row has the id 0: a list of a query is never empty */
  private static Collection<Long> orNoId(Collection<Long> ids) {
    return ids.isEmpty() ? List.of(0L) : ids;
  }

  private static Collection<String> orNoReference(Collection<String> references) {
    return references.isEmpty() ? List.of("-") : references;
  }

  private static Collection<String> toReferences(Collection<Long> ids) {
    return orNoId(ids).stream().map(String::valueOf).toList();
  }

  private static Pageable rows(int offset, int limit) {
    return new OffsetPageRequest(offset, limit, LAST_UPDATED_FIRST);
  }

  private static List<Newsletter> toNewsletters(List<NewsletterEntity> entities) {
    return entities.stream().map(NewsletterEntityMapper::fromEntity).toList();
  }

  /** A row whose schedule is not whole names no occurrence */
  private static List<NewsletterScheduledRun> toRuns(List<NewsletterEntity> entities) {
    return entities.stream()
                   .filter(entity -> NewsletterEntityMapper.toSchedule(entity) != null)
                   .map(entity -> new NewsletterScheduledRun(entity.getId(), NewsletterEntityMapper.toSchedule(entity), entity.getNextRun()))
                   .toList();
  }

  private static Map<Long, Long> toCounts(List<Object[]> rows) {
    return rows.stream().collect(Collectors.toMap(row -> (Long) row[0], row -> (Long) row[1]));
  }

}
