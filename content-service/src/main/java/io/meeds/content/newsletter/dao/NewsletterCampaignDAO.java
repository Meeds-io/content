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
package io.meeds.content.newsletter.dao;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignSkipReason;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.NewsletterContentWarning;
import io.meeds.content.newsletter.constant.DeliveryStatus;
import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.entity.NewsletterCampaignEntity;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterWaitingCampaign;

public interface NewsletterCampaignDAO extends JpaRepository<NewsletterCampaignEntity, Long> {

  /** What is read of a campaign alone: its email is a whole page, twice */
  String SUMMARY = """
      new io.meeds.content.newsletter.model.NewsletterCampaign(c.id, c.newsletterId, c.kind, c.campaignDate, c.dateSuffix,
                                                               c.requestId, c.status, c.sentDate, c.createdDate)
      """;

  /**
   * The campaigns one user reads, whatever their status: every one for a
   * platform administrator, the Public ones, those of a newsletter they
   * manage, a deleted one included, and those whose audience admits them while
   * none of its listed items refuses them
   */
  String READER = """
      n.id = c.newsletterId
        AND c.kind = io.meeds.content.newsletter.constant.CampaignKind.CAMPAIGN
        AND (:administrator = true
             OR EXISTS (SELECT p.id FROM NewsletterCampaignAudience p
                        WHERE p.campaignId = c.id
                          AND p.kind = io.meeds.content.newsletter.constant.NewsletterAudienceKind.PUBLIC)
             OR """ + NewsletterDAO.MANAGED + """
             OR (EXISTS (SELECT a.id FROM NewsletterCampaignAudience a
                         WHERE a.campaignId = c.id
                           AND (a.kind IN :kinds
                                OR (a.kind = io.meeds.content.newsletter.constant.NewsletterAudienceKind.GROUP
                                    AND a.reference IN :groupIds)
                                OR (a.kind = io.meeds.content.newsletter.constant.NewsletterAudienceKind.SPACE
                                    AND a.reference IN :spaceReferences)))
                 AND NOT EXISTS (SELECT i.id FROM NewsletterCampaignItem i
                                 WHERE i.campaignId = c.id
                                   AND (i.accessRank > 1
                                        OR (i.accessRank = 1 AND :everySpace = false AND i.spaceId NOT IN :spaceIds)))))
      """;

  /** The sent ones among them */
  String READABLE = READER + " AND c.status = io.meeds.content.newsletter.constant.CampaignStatus.SENT ";

  /**
   * @param  newsletterIds newsletters, one at least
   * @param  kind          a kind of campaign
   * @param  status        a status
   * @return               for each newsletter that has one, its id and the
   *                       count of its campaigns of that kind and status
   */
  @Query("""
      SELECT c.newsletterId, COUNT(c.id) FROM NewsletterCampaign c
      WHERE c.newsletterId IN :newsletterIds AND c.kind = :kind AND c.status = :status
      GROUP BY c.newsletterId
      """)
  List<Object[]> countByNewsletterIds(@Param("newsletterIds") Collection<Long> newsletterIds,
                                      @Param("kind") CampaignKind kind,
                                      @Param("status") CampaignStatus status);

  NewsletterCampaignEntity findByNewsletterIdAndRequestId(Long newsletterId, String requestId);

  /**
   * Takes the preparation of a campaign nobody prepares, or whose preparation
   * stopped: of two callers, one
   *
   * @return 1 when taken, 0 when it is not Preparing, is taken, or has spent
   *         its attempts
   */
  @Modifying
  @Query("""
      UPDATE NewsletterCampaign c SET c.claimDate = :now, c.attempts = c.attempts + 1
      WHERE c.id = :id AND c.status = :preparing AND c.attempts < :maxAttempts
        AND (c.claimDate IS NULL OR c.claimDate < :staleBefore)
      """)
  int claim(@Param("id") long id,
            @Param("preparing") CampaignStatus preparing,
            @Param("now") Instant now,
            @Param("staleBefore") Instant staleBefore,
            @Param("maxAttempts") int maxAttempts);

  /** The number of a campaign's last attempt, which names its claim */
  @Query("SELECT c.attempts FROM NewsletterCampaign c WHERE c.id = :id")
  int findAttempts(@Param("id") long id);

  /** The campaigns nobody prepares, or whose preparation stopped, with attempts left; oldest first */
  @Query("""
      SELECT c.id FROM NewsletterCampaign c
      WHERE c.kind = :kind AND c.status = :preparing AND c.attempts < :maxAttempts
        AND (c.claimDate IS NULL OR c.claimDate < :staleBefore)
      ORDER BY c.id ASC
      """)
  List<Long> findUnprepared(@Param("kind") CampaignKind kind,
                            @Param("preparing") CampaignStatus preparing,
                            @Param("maxAttempts") int maxAttempts,
                            @Param("staleBefore") Instant staleBefore,
                            Pageable pageable);

  /** The campaigns whose attempts are spent and that nobody prepares any more */
  @Query("""
      SELECT c.id FROM NewsletterCampaign c
      WHERE c.kind = :kind AND c.status = :preparing AND c.attempts >= :maxAttempts
        AND (c.claimDate IS NULL OR c.claimDate < :staleBefore)
      ORDER BY c.id ASC
      """)
  List<Long> findSpent(@Param("kind") CampaignKind kind,
                       @Param("preparing") CampaignStatus preparing,
                       @Param("maxAttempts") int maxAttempts,
                       @Param("staleBefore") Instant staleBefore,
                       Pageable pageable);

  /** Ends a campaign whose attempts are spent, unless its last one still runs */
  @Modifying
  @Query("""
      UPDATE NewsletterCampaign c SET c.status = :skipped, c.skipReason = :reason
      WHERE c.id = :id AND c.status = :preparing AND c.attempts >= :maxAttempts
        AND (c.claimDate IS NULL OR c.claimDate < :staleBefore)
      """)
  int skipSpent(@Param("id") long id,
                @Param("preparing") CampaignStatus preparing,
                @Param("skipped") CampaignStatus skipped,
                @Param("reason") CampaignSkipReason reason,
                @Param("maxAttempts") int maxAttempts,
                @Param("staleBefore") Instant staleBefore);

  @Query("SELECT c.id FROM NewsletterCampaign c WHERE c.kind = :kind AND c.createdDate < :before ORDER BY c.id ASC")
  List<Long> findCreatedBefore(@Param("kind") CampaignKind kind, @Param("before") Instant before, Pageable pageable);

  @Modifying
  @Query("DELETE FROM NewsletterCampaign c WHERE c.id = :id")
  int deleteCampaign(@Param("id") long id);

  /**
   * Takes sent campaigns for their deletion, before any of their rows is
   * deleted: it writes only to those that are sent, and holds each until the
   * deletion ends, so a second deletion of one waits and then finds none.
   * The secret it forgets is deleted with the row: who reads the campaign
   * meanwhile still reads it whole.
   *
   * @param  ids campaigns, one at least
   * @return     how many of them are sent campaigns, a test never being one
   */
  @Modifying
  @Query("""
      UPDATE NewsletterCampaign c
      SET c.secret = NULL
      WHERE c.id IN :ids
        AND c.kind = io.meeds.content.newsletter.constant.CampaignKind.CAMPAIGN
        AND c.status = io.meeds.content.newsletter.constant.CampaignStatus.SENT
      """)
  int revokeSent(@Param("ids") Collection<Long> ids);

  /**
   * @param  ids campaigns, one at least
   * @return     how many of them, sent campaigns, were deleted
   */
  @Modifying
  @Query("""
      DELETE FROM NewsletterCampaign c
      WHERE c.id IN :ids
        AND c.kind = io.meeds.content.newsletter.constant.CampaignKind.CAMPAIGN
        AND c.status = io.meeds.content.newsletter.constant.CampaignStatus.SENT
      """)
  int deleteSent(@Param("ids") Collection<Long> ids);

  /** The sent campaigns of a newsletter, the oldest first */
  @Query("""
      SELECT c.id FROM NewsletterCampaign c
      WHERE c.newsletterId = :newsletterId
        AND c.kind = io.meeds.content.newsletter.constant.CampaignKind.CAMPAIGN
        AND c.status = io.meeds.content.newsletter.constant.CampaignStatus.SENT
      ORDER BY c.id ASC
      """)
  List<Long> findSentIds(@Param("newsletterId") long newsletterId);

  /** Leaves a preparation that failed to a next attempt */
  @Modifying
  @Query("UPDATE NewsletterCampaign c SET c.claimDate = NULL WHERE c.id = :id AND c.status = :preparing AND c.attempts = :attempt")
  int releaseClaim(@Param("id") long id, @Param("preparing") CampaignStatus preparing, @Param("attempt") int attempt);

  /**
   * Freezes what a preparation composed, and starts its sending or leaves it
   * to wait for an approval
   *
   * @param  frozen  Sending, or Waiting
   * @param  warning what its managers are warned of, null for nothing: it
   *                   replaces the one an earlier composition left
   * @return         1, or 0 when it is no longer being prepared or the design
   *                 was saved since the version it was composed from: nothing
   *                 is written
   */
  @Modifying
  @Query("""
      UPDATE NewsletterCampaign c
      SET c.status = :frozen, c.emailSubject = :subject, c.emailHtml = :html, c.emailText = :text,
          c.contentWarning = :warning, c.claimDate = NULL, c.attempts = 0
      WHERE c.id = :id AND c.status = :preparing AND c.claimDate IS NOT NULL AND c.attempts = :attempt
        AND (SELECT n.designVersion FROM Newsletter n WHERE n.id = c.newsletterId) = :designVersion
      """)
  int startSending(@Param("id") long id, // NOSONAR what a campaign is frozen with
                   @Param("preparing") CampaignStatus preparing,
                   @Param("frozen") CampaignStatus frozen,
                   @Param("subject") String subject,
                   @Param("html") String html,
                   @Param("text") String text,
                   @Param("warning") NewsletterContentWarning warning,
                   @Param("designVersion") int designVersion,
                   @Param("attempt") int attempt);

  /** What a campaign's managers are warned of, as its preparation found it, null for nothing */
  @Query("SELECT c.contentWarning FROM NewsletterCampaign c WHERE c.id = :id")
  NewsletterContentWarning findContentWarning(@Param("id") long id);

  /** The last email address a campaign is for, null for one stored before it was recorded */
  @Query("SELECT c.lastEmailId FROM NewsletterCampaign c WHERE c.id = :id")
  Long findLastEmailId(@Param("id") long id);

  /** Read by whoever holds the address of a picture or an Unsubscribe link: the secret alone, never the email */
  @Query("SELECT c.secret FROM NewsletterCampaign c WHERE c.id = :id AND c.status IN :statuses")
  String findSecret(@Param("id") long id, @Param("statuses") Collection<CampaignStatus> statuses);

  @Modifying
  @Query("UPDATE NewsletterCampaign c SET c.status = :sent, c.sentDate = :now WHERE c.id = :id AND c.status = :sending")
  int markSent(@Param("id") long id,
               @Param("sending") CampaignStatus sending,
               @Param("sent") CampaignStatus sent,
               @Param("now") Instant now);

  /**
   * Ends a campaign unsent, only from the status it is read in
   *
   * @param  ended  Skipped, or Cancelled
   * @param  reason why it is skipped, null for a cancelled one
   * @return        1, or 0 when it is no longer in that status
   */
  @Modifying
  @Query("UPDATE NewsletterCampaign c SET c.status = :ended, c.skipReason = :reason WHERE c.id = :id AND c.status = :from")
  int end(@Param("id") long id,
          @Param("from") CampaignStatus from,
          @Param("ended") CampaignStatus ended,
          @Param("reason") CampaignSkipReason reason);

  /**
   * Starts the sending of a campaign that waits for an approval: its date is
   * the day it is sent
   *
   * @param  date   the day of the approval
   * @param  suffix its place among the newsletter's campaigns of that day
   * @return        1, or 0 when it no longer waits
   */
  @Modifying
  @Query("""
      UPDATE NewsletterCampaign c SET c.status = :sending, c.campaignDate = :date, c.dateSuffix = :suffix
      WHERE c.id = :id AND c.status = :waiting
      """)
  int approve(@Param("id") long id,
              @Param("waiting") CampaignStatus waiting,
              @Param("sending") CampaignStatus sending,
              @Param("date") LocalDate date,
              @Param("suffix") int suffix);

  /**
   * Gives a campaign that waits for an approval back to its preparation:
   * nobody holds it, and none of its attempts is spent
   *
   * @return 1, or 0 when it no longer waits
   */
  @Modifying
  @Query("""
      UPDATE NewsletterCampaign c SET c.status = :preparing, c.claimDate = NULL, c.attempts = 0
      WHERE c.id = :id AND c.status = :waiting
      """)
  int prepareAgain(@Param("id") long id, @Param("waiting") CampaignStatus waiting, @Param("preparing") CampaignStatus preparing);

  /**
   * A deleted newsletter sends nothing more: its campaigns that are prepared
   * or wait for an approval are cancelled, whoever holds their claim
   *
   * @param  unsent Preparing and Waiting
   * @return        how many were cancelled
   */
  @Modifying
  @Query("""
      UPDATE NewsletterCampaign c
      SET c.status = :cancelled, c.claimDate = NULL
      WHERE c.newsletterId = :newsletterId
        AND c.kind = io.meeds.content.newsletter.constant.CampaignKind.CAMPAIGN
        AND c.status IN :unsent
      """)
  int cancelOfNewsletter(@Param("newsletterId") long newsletterId,
                         @Param("cancelled") CampaignStatus cancelled,
                         @Param("unsent") Collection<CampaignStatus> unsent);

  /** The last suffix a newsletter's campaigns took on a day, null for none */
  @Query("SELECT MAX(c.dateSuffix) FROM NewsletterCampaign c WHERE c.newsletterId = :newsletterId AND c.campaignDate = :date")
  Integer findLastSuffix(@Param("newsletterId") long newsletterId, @Param("date") LocalDate date);

  boolean existsByNewsletterIdAndCampaignDateAndDateSuffix(Long newsletterId, LocalDate campaignDate, int dateSuffix);

  /** The campaigns being sent whose recipients are not all listed and that nobody lists, oldest first */
  @Query("""
      SELECT c.id FROM NewsletterCampaign c
      WHERE c.kind = :kind AND c.status = :sending AND c.recipientsCount IS NULL
        AND (c.claimDate IS NULL OR c.claimDate < :staleBefore)
      ORDER BY c.id ASC
      """)
  List<Long> findUnresolved(@Param("kind") CampaignKind kind,
                            @Param("sending") CampaignStatus sending,
                            @Param("staleBefore") Instant staleBefore,
                            Pageable pageable);

  @Modifying
  @Query("""
      UPDATE NewsletterCampaign c SET c.claimDate = :claim
      WHERE c.id = :id AND c.status = :sending AND c.recipientsCount IS NULL
        AND (c.claimDate IS NULL OR c.claimDate < :staleBefore)
      """)
  int claimResolution(@Param("id") long id,
                      @Param("sending") CampaignStatus sending,
                      @Param("claim") Instant claim,
                      @Param("staleBefore") Instant staleBefore);

  /** Moves the listing of the recipients on, only from where its page was read and under the claim that read it */
  @Modifying
  @Query("""
      UPDATE NewsletterCampaign c SET c.resolvedUntil = :next
      WHERE c.id = :id AND c.status = :sending AND c.recipientsCount IS NULL AND c.claimDate = :claim
        AND COALESCE(c.resolvedUntil, '') = :read
      """)
  int advanceResolution(@Param("id") long id,
                        @Param("sending") CampaignStatus sending,
                        @Param("claim") Instant claim,
                        @Param("read") String read,
                        @Param("next") String next);

  @Modifying
  @Query("UPDATE NewsletterCampaign c SET c.recipientsCount = :count, c.claimDate = NULL WHERE c.id = :id AND c.claimDate = :claim")
  int endResolution(@Param("id") long id, @Param("claim") Instant claim, @Param("count") int count);

  @Modifying
  @Query("UPDATE NewsletterCampaign c SET c.claimDate = NULL WHERE c.id = :id AND c.status = :sending AND c.claimDate = :claim")
  int releaseResolution(@Param("id") long id, @Param("sending") CampaignStatus sending, @Param("claim") Instant claim);

  /** The campaigns whose recipients are all listed and none still waits for its email */
  @Query("""
      SELECT c.id FROM NewsletterCampaign c
      WHERE c.kind = :kind AND c.status = :sending AND c.recipientsCount IS NOT NULL
        AND NOT EXISTS (SELECT d.id FROM NewsletterDelivery d WHERE d.campaignId = c.id AND d.status IN :open)
      ORDER BY c.id ASC
      """)
  List<Long> findDelivered(@Param("kind") CampaignKind kind,
                           @Param("sending") CampaignStatus sending,
                           @Param("open") Collection<DeliveryStatus> open,
                           Pageable pageable);

  /** The campaigns sent before a date whose deliveries are still stored */
  @Query("""
      SELECT c.id FROM NewsletterCampaign c
      WHERE c.kind = :kind AND c.status = :sent AND c.sentDate < :before
        AND EXISTS (SELECT d.id FROM NewsletterDelivery d WHERE d.campaignId = c.id)
      ORDER BY c.id ASC
      """)
  List<Long> findSentBefore(@Param("kind") CampaignKind kind,
                            @Param("sent") CampaignStatus sent,
                            @Param("before") Instant before,
                            Pageable pageable);

  /** A campaign without its email, null when none has that id */
  @Query("SELECT " + SUMMARY + " FROM NewsletterCampaign c WHERE c.id = :id")
  NewsletterCampaign findCampaign(@Param("id") long id);

  /** Newest first. Each list holds one value at least */
  @Query("SELECT " + SUMMARY + " FROM NewsletterCampaign c, Newsletter n WHERE LOWER(n.name) LIKE :name ESCAPE '!' AND " + READABLE
      + " ORDER BY c.campaignDate DESC, c.id DESC")
  List<NewsletterCampaign> findReadable(@Param("name") String name, // NOSONAR
                                            @Param("administrator") boolean administrator,
                                            @Param("managedSpaceIds") Collection<Long> managedSpaceIds,
                                            @Param("publicManagerId") Long publicManagerId,
                                            @Param("kinds") Collection<NewsletterAudienceKind> kinds,
                                            @Param("groupIds") Collection<String> groupIds,
                                            @Param("spaceReferences") Collection<String> spaceReferences,
                                            @Param("spaceIds") Collection<Long> spaceIds,
                                            @Param("everySpace") boolean everySpace,
                                            Pageable pageable);

  /** Those of one newsletter, newest first */
  @Query("SELECT " + SUMMARY + " FROM NewsletterCampaign c, Newsletter n WHERE n.address = :address AND c.status IN :statuses AND " + READER
      + " ORDER BY c.campaignDate DESC, c.dateSuffix DESC")
  List<NewsletterCampaign> findReadableByAddress(@Param("address") String address, // NOSONAR
                                                 @Param("statuses") Collection<CampaignStatus> statuses,
                                                 @Param("administrator") boolean administrator,
                                                 @Param("managedSpaceIds") Collection<Long> managedSpaceIds,
                                                 @Param("publicManagerId") Long publicManagerId,
                                                 @Param("kinds") Collection<NewsletterAudienceKind> kinds,
                                                 @Param("groupIds") Collection<String> groupIds,
                                                 @Param("spaceReferences") Collection<String> spaceReferences,
                                                 @Param("spaceIds") Collection<Long> spaceIds,
                                                 @Param("everySpace") boolean everySpace);

  /** The newsletters' ids, each with how many of its campaigns the user reads */
  @Query("SELECT c.newsletterId, COUNT(c) FROM NewsletterCampaign c, Newsletter n WHERE c.newsletterId IN :newsletterIds AND " + READABLE
      + " GROUP BY c.newsletterId")
  List<Object[]> countReadable(@Param("newsletterIds") Collection<Long> newsletterIds, // NOSONAR
                                            @Param("administrator") boolean administrator,
                                            @Param("managedSpaceIds") Collection<Long> managedSpaceIds,
                                            @Param("publicManagerId") Long publicManagerId,
                                            @Param("kinds") Collection<NewsletterAudienceKind> kinds,
                                            @Param("groupIds") Collection<String> groupIds,
                                            @Param("spaceReferences") Collection<String> spaceReferences,
                                            @Param("spaceIds") Collection<Long> spaceIds,
                                            @Param("everySpace") boolean everySpace);

  /**
   * @param  newsletterIds newsletters, one at least
   * @param  kind          a kind
   * @param  waiting       the status of a campaign that waits for an approval
   * @return               for each of them that has one, the campaign that
   *                       waits; of several, the one stored first. The inner
   *                       query alone decides which: the outer kind and
   *                       status only narrow the rows it is asked for
   */
  @Query("""
      SELECT new io.meeds.content.newsletter.model.NewsletterWaitingCampaign(c.id, c.newsletterId, c.campaignDate, c.scheduledRun, c.contentWarning)
      FROM NewsletterCampaign c
      WHERE c.newsletterId IN :newsletterIds AND c.kind = :kind AND c.status = :waiting
        AND c.id = (SELECT MIN(o.id) FROM NewsletterCampaign o
                    WHERE o.newsletterId = c.newsletterId AND o.kind = :kind AND o.status = :waiting)
      """)
  List<NewsletterWaitingCampaign> findFirstWaiting(@Param("newsletterIds") Collection<Long> newsletterIds,
                                                   @Param("kind") CampaignKind kind,
                                                   @Param("waiting") CampaignStatus waiting);

  /**
   * @param  newsletterIds newsletters, one at least
   * @return               the campaign each one sent last, tests left out;
   *                       several for a newsletter whose last ones were sent
   *                       at the same instant
   */
  @Query("SELECT " + SUMMARY + """
       FROM NewsletterCampaign c
      WHERE c.newsletterId IN :newsletterIds
        AND c.kind = io.meeds.content.newsletter.constant.CampaignKind.CAMPAIGN
        AND c.status = io.meeds.content.newsletter.constant.CampaignStatus.SENT
        AND c.sentDate = (SELECT MAX(o.sentDate) FROM NewsletterCampaign o
                          WHERE o.newsletterId = c.newsletterId
                            AND o.kind = io.meeds.content.newsletter.constant.CampaignKind.CAMPAIGN
                            AND o.status = io.meeds.content.newsletter.constant.CampaignStatus.SENT)
      """)
  List<NewsletterCampaign> findLastSent(@Param("newsletterIds") Collection<Long> newsletterIds);

}
