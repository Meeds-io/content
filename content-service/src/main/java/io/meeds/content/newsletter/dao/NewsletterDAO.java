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
import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterFrequency;
import io.meeds.content.newsletter.constant.NewsletterSendingMode;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.entity.NewsletterEntity;

public interface NewsletterDAO extends JpaRepository<NewsletterEntity, Long> {

  /**
   * Read by a preparation while a Save may publish: a query, never the entity
   * its thread has already loaded
   *
   * @return the design's version, null when no newsletter has that id
   */
  @Query("SELECT n.designVersion FROM Newsletter n WHERE n.id = :id")
  Integer findDesignVersion(@Param("id") long id);

  /**
   * @param  address an address
   * @return         whether a newsletter holds it, a deleted one included: an
   *                 address is never reused
   */
  boolean existsByAddress(String address);

  /**
   * What the managers' lists have in common: not deleted, by its name, of a
   * status, and no draft that was sent or is being sent. A newsletter with a
   * campaign that waits for an approval is listed with the scheduled ones,
   * whatever its status: its schedule may have ended since that campaign was
   * prepared
   */
  String LISTED = """
      n.deleted = false
        AND LOWER(n.name) LIKE :name ESCAPE '!'
        AND ((n.status = :status
              AND (n.status <> io.meeds.content.newsletter.constant.NewsletterStatus.DRAFT
                   OR NOT EXISTS (SELECT c.id FROM NewsletterCampaign c
                                  WHERE c.newsletterId = n.id
                                    AND c.kind = io.meeds.content.newsletter.constant.CampaignKind.CAMPAIGN
                                    AND c.status NOT IN (io.meeds.content.newsletter.constant.CampaignStatus.SKIPPED,
                                                     io.meeds.content.newsletter.constant.CampaignStatus.CANCELLED))))
             OR (:status = io.meeds.content.newsletter.constant.NewsletterStatus.SCHEDULED
                 AND EXISTS (SELECT w.id FROM NewsletterCampaign w
                             WHERE w.newsletterId = n.id
                               AND w.kind = io.meeds.content.newsletter.constant.CampaignKind.CAMPAIGN
                               AND w.status = io.meeds.content.newsletter.constant.CampaignStatus.WAITING)))
      """;

  /**
   * The newsletters whose every managing space is among the given ones, never
   * one with no managing space, and those of the given audience type whose
   * Public manager is the given identity
   */
  String MANAGED = """
      ((EXISTS (SELECT m.id FROM NewsletterManagingSpace m WHERE m.newsletterId = n.id)
        AND NOT EXISTS (SELECT o.id FROM NewsletterManagingSpace o
                        WHERE o.newsletterId = n.id AND o.spaceId NOT IN :managedSpaceIds))
       OR (n.audienceType = io.meeds.content.newsletter.constant.NewsletterAudienceType.PUBLIC
           AND n.publicManagerId = :publicManagerId))
      """;

  @Query("SELECT n FROM Newsletter n WHERE " + LISTED)
  List<NewsletterEntity> findListed(@Param("status") NewsletterStatus status, @Param("name") String name, Pageable pageable);

  /**
   * The newsletters of a status one user manages without being a platform
   * administrator
   *
   * @param  status          the status
   * @param  name            the pattern their lower-case name follows
   * @param  managedSpaceIds the spaces the user can manage, one at least
   * @param  publicManagerId the identity id of a user who administers a
   *                           space, 0 when that user has no identity
   * @param  pageable        the page and its order
   * @return                 the newsletters, none deleted
   */
  @Query("SELECT n FROM Newsletter n WHERE " + LISTED + " AND " + MANAGED)
  List<NewsletterEntity> findManaged(@Param("status") NewsletterStatus status,
                                     @Param("name") String name,
                                     @Param("managedSpaceIds") Collection<Long> managedSpaceIds,
                                     @Param("publicManagerId") Long publicManagerId,
                                     Pageable pageable);

  /**
   * @param  ids             newsletters, one at least
   * @param  managedSpaceIds the spaces the user can manage, one at least
   * @param  publicManagerId the identity id of a user who administers a
   *                           space, 0 when that user has no identity
   * @return                 those of them the user manages and that are not
   *                         deleted
   */
  @Query("SELECT n.id FROM Newsletter n WHERE n.deleted = false AND n.id IN :ids AND " + MANAGED)
  List<Long> findManagedIds(@Param("ids") Collection<Long> ids,
                            @Param("managedSpaceIds") Collection<Long> managedSpaceIds,
                            @Param("publicManagerId") Long publicManagerId);

  /**
   * @param  newsletterId the newsletter
   * @param  now          the date of the deletion
   * @return              1 when the newsletter was marked deleted, 0 when it
   *                      does not exist or was deleted already
   */
  @Modifying
  @Query("UPDATE Newsletter n SET n.deleted = true, n.updatedDate = :now WHERE n.id = :newsletterId AND n.deleted = false")
  int markDeleted(@Param("newsletterId") Long newsletterId, @Param("now") Instant now);

  /**
   * A template pick's swap, its deciding statement: the newsletter takes the
   * page only if it is not deleted, its design version and current page are
   * those the pick read, and no design lock is in force
   *
   * @param  newsletterId the newsletter
   * @param  pageName     the page the pick made
   * @param  templateId   the template it was made from
   * @param  version      the design version the pick read
   * @param  readPageName the current page the pick read, empty for none
   * @param  staleBefore  a lock taken before this date is no longer in force
   * @param  now          the swap's date
   * @return              1 when swapped, else 0
   */
  @Modifying
  @Query("""
      UPDATE Newsletter n SET n.pageName = :pageName, n.templateId = :templateId, n.updatedDate = :now
      WHERE n.id = :newsletterId
        AND n.deleted = false
        AND n.designVersion = :version
        AND COALESCE(n.pageName, '') = :readPageName
        AND (n.designLockedBy IS NULL OR n.designLockedAt < :staleBefore)
      """)
  int swapPage(@Param("newsletterId") Long newsletterId, // NOSONAR
               @Param("pageName") String pageName,
               @Param("templateId") Long templateId,
               @Param("version") int version,
               @Param("readPageName") String readPageName,
               @Param("staleBefore") Instant staleBefore,
               @Param("now") Instant now);

  @Modifying
  @Query("UPDATE Newsletter n SET n.nodeId = :nodeId WHERE n.id = :newsletterId")
  int setNodeId(@Param("newsletterId") Long newsletterId, @Param("nodeId") Long nodeId);

  /**
   * An opening's deciding statement: the identity takes the design lock of a
   * newsletter whose design is still the page it read, under a new opening
   * that records the design version its draft is made from. On an even design
   * version the lock is taken when it is free or the identity's own, but for
   * the Sweep's, whatever identity the Sweep holds it as, and another's only
   * once the take-over of that very opening is confirmed; a stale lock is
   * taken whoever holds it, whatever the version.
   *
   * @param  newsletterId    the newsletter
   * @param  pageName        the design's page as the opening read it
   * @param  identityId      the identity opening the page builder
   * @param  opening         the opening's id
   * @param  takeOverOpening the opening of the lock whose take-over is
   *                           confirmed, null for none
   * @param  staleBefore  a lock taken or renewed before this date is no longer
   *                        in force
   * @param  now          the opening's date
   * @return              1 when the lock was taken, else 0
   */
  @Modifying
  @Query("""
      UPDATE Newsletter n
      SET n.designLockedBy = :identityId, n.designLockedAt = :now, n.designOpening = :opening,
          n.designDraftedVersion = n.designVersion
      WHERE n.id = :newsletterId
        AND n.deleted = false
        AND n.pageName = :pageName
        AND (n.designLockedAt < :staleBefore
             OR (MOD(n.designVersion, 2) = 0
                 AND (n.designLockedBy IS NULL
                      OR (n.designLockedBy = :identityId AND (n.designOpening IS NULL OR n.designOpening NOT LIKE 'sweep-%'))
                      OR n.designOpening = :takeOverOpening)))
      """)
  int openDesign(@Param("newsletterId") Long newsletterId,
                 @Param("pageName") String pageName,
                 @Param("identityId") Long identityId,
                 @Param("opening") String opening,
                 @Param("takeOverOpening") String takeOverOpening,
                 @Param("staleBefore") Instant staleBefore,
                 @Param("now") Instant now);

  /**
   * Releases the design lock an opening took, while the lock still names that
   * identity and that opening
   *
   * @param  newsletterId the newsletter
   * @param  identityId   the identity that opened the page builder
   * @param  opening      the opening's id
   * @return              1 when the lock was released, else 0
   */
  @Modifying
  @Query("""
      UPDATE Newsletter n
      SET n.designLockedBy = NULL, n.designLockedAt = NULL, n.designOpening = NULL, n.designDraftedVersion = NULL
      WHERE n.id = :newsletterId AND n.designLockedBy = :identityId AND n.designOpening = :opening
      """)
  int releaseDesign(@Param("newsletterId") Long newsletterId,
                    @Param("identityId") Long identityId,
                    @Param("opening") String opening);


  /**
   * A Save's first deciding statement: the design version becomes odd and the
   * lock's date is renewed, only while the version is the one the Save read
   * and the lock, in force, names that identity and that opening
   *
   * @param  newsletterId      the newsletter
   * @param  identityId        the identity saving
   * @param  opening           the opening whose draft is published
   * @param  version           the design version the Save read
   * @param  publishingVersion the odd version the publication runs under
   * @param  staleBefore       a lock taken or renewed before this date is no
   *                             longer in force
   * @param  now               the Save's date
   * @return                   1 when the publication started, else 0
   */
  @Modifying
  @Query("""
      UPDATE Newsletter n SET n.designVersion = :publishingVersion, n.designLockedAt = :now
      WHERE n.id = :newsletterId
        AND n.deleted = false
        AND n.designVersion = :version
        AND n.designLockedBy = :identityId
        AND n.designOpening = :opening
        AND n.designLockedAt >= :staleBefore
      """)
  int startPublication(@Param("newsletterId") Long newsletterId, // NOSONAR
                       @Param("identityId") Long identityId,
                       @Param("opening") String opening,
                       @Param("version") int version,
                       @Param("publishingVersion") int publishingVersion,
                       @Param("staleBefore") Instant staleBefore,
                       @Param("now") Instant now);

  /**
   * A Save's last deciding statement: the design version becomes even, the
   * identity its last editor, and the lock is released, only on the odd
   * version the publication ran under and while the lock names that identity
   * and that opening
   *
   * @param  newsletterId      the newsletter
   * @param  identityId        the identity saving
   * @param  opening           the opening whose draft was published
   * @param  publishingVersion the odd version the publication ran under
   * @param  publishedVersion  the even version published
   * @param  now               the Save's date
   * @return                   1 when the publication ended, else 0
   */
  @Modifying
  @Query("""
      UPDATE Newsletter n
      SET n.designVersion = :publishedVersion, n.lastEditorId = :identityId, n.updatedDate = :now,
          n.designLockedBy = NULL, n.designLockedAt = NULL, n.designOpening = NULL, n.designDraftedVersion = NULL
      WHERE n.id = :newsletterId
        AND n.designVersion = :publishingVersion
        AND n.designLockedBy = :identityId
        AND n.designOpening = :opening
      """)
  int endPublication(@Param("newsletterId") Long newsletterId,
                     @Param("identityId") Long identityId,
                     @Param("opening") String opening,
                     @Param("publishingVersion") int publishingVersion,
                     @Param("publishedVersion") int publishedVersion,
                     @Param("now") Instant now);

  /**
   * @param  staleBefore a lock taken or renewed before this date is no longer
   *                       in force
   * @param  pageable    the page of results
   * @return             the newsletters whose design version is odd while no
   *                     lock is in force: a publication that stopped
   */
  @Query("""
      SELECT n FROM Newsletter n
      WHERE MOD(n.designVersion, 2) = 1 AND (n.designLockedAt IS NULL OR n.designLockedAt < :staleBefore)
      ORDER BY n.id ASC
      """)
  List<NewsletterEntity> findStoppedPublications(@Param("staleBefore") Instant staleBefore, Pageable pageable);

  /**
   * The Sweep ends a publication that stopped: the design version becomes
   * even, only while it is still the odd one read on the page read and no
   * lock is in force
   *
   * @return 1 when the version was made even, else 0
   */
  @Modifying
  @Query("""
      UPDATE Newsletter n
      SET n.designVersion = :evenVersion
      WHERE n.id = :newsletterId
        AND n.pageName = :pageName
        AND n.designVersion = :oddVersion
        AND MOD(n.designVersion, 2) = 1
        AND (n.designLockedAt IS NULL OR n.designLockedAt < :staleBefore)
      """)
  int endStoppedPublication(@Param("newsletterId") Long newsletterId,
                            @Param("pageName") String pageName,
                            @Param("oddVersion") int oddVersion,
                            @Param("evenVersion") int evenVersion,
                            @Param("staleBefore") Instant staleBefore);

  /**
   * The Sweep takes a design lock no longer in force for itself, under an
   * opening of its own, only while the lock still names the holder, the
   * opening and the date read
   *
   * @return 1 when the Sweep took the lock, else 0
   */
  @Modifying
  @Query("""
      UPDATE Newsletter n
      SET n.designLockedBy = :sweeperId, n.designLockedAt = :now, n.designOpening = :opening
      WHERE n.id = :newsletterId
        AND n.designLockedBy = :holderId
        AND n.designOpening = :holderOpening
        AND n.designLockedAt = :lockedAt
        AND n.designLockedAt < :staleBefore
      """)
  int sweepStaleLock(@Param("newsletterId") Long newsletterId,
                     @Param("holderId") Long holderId,
                     @Param("holderOpening") String holderOpening,
                     @Param("lockedAt") Instant lockedAt,
                     @Param("staleBefore") Instant staleBefore,
                     @Param("sweeperId") Long sweeperId,
                     @Param("opening") String opening,
                     @Param("now") Instant now);

  /**
   * The Sweep takes a free design lock for itself, under an opening of its
   * own, only while it is still free
   *
   * @return 1 when the Sweep took the lock, else 0
   */
  @Modifying
  @Query("""
      UPDATE Newsletter n
      SET n.designLockedBy = :sweeperId, n.designLockedAt = :now, n.designOpening = :opening
      WHERE n.id = :newsletterId
        AND n.designLockedBy IS NULL
        AND n.designLockedAt IS NULL
        AND n.designOpening IS NULL
      """)
  int sweepFreeLock(@Param("newsletterId") Long newsletterId,
                    @Param("sweeperId") Long sweeperId,
                    @Param("opening") String opening,
                    @Param("now") Instant now);

  /**
   * Read by a claim once it has moved the next run: a query, never the
   * entity its thread has already loaded
   *
   * @return what becomes of a campaign once prepared, as the schedule says
   *         now; null when the newsletter has no schedule
   */
  @Query("SELECT n.scheduleMode FROM Newsletter n WHERE n.id = :id")
  NewsletterSendingMode findScheduleMode(@Param("id") long id);

  /**
   * A save of the schedule that changes no occurrence: the mode alone is
   * written, only while the newsletter is scheduled under that very rule, so
   * that the run planned and the run its managers were told of stay
   *
   * @return 1 when the newsletter was scheduled under that rule, else 0
   */
  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query("""
      UPDATE Newsletter n
      SET n.scheduleMode = :mode, n.updatedDate = :now
      WHERE n.id = :newsletterId
        AND n.deleted = false
        AND n.status = io.meeds.content.newsletter.constant.NewsletterStatus.SCHEDULED
        AND n.scheduleFrequency = :frequency
        AND n.scheduleDay = :day
        AND n.scheduleTime = :time
        AND n.nextRun IS NOT NULL
      """)
  int setScheduleMode(@Param("newsletterId") Long newsletterId,
                      @Param("frequency") NewsletterFrequency frequency,
                      @Param("day") Integer day,
                      @Param("time") Integer time,
                      @Param("mode") NewsletterSendingMode mode,
                      @Param("now") Instant now);

  /**
   * Schedules a newsletter from its first run, whatever it held: the status,
   * the whole rule and the runs are written by this one statement, so that no
   * other writer of the row leaves it with a part of them
   *
   * @return 1, or 0 when the newsletter does not exist or is deleted
   */
  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query("""
      UPDATE Newsletter n
      SET n.status = io.meeds.content.newsletter.constant.NewsletterStatus.SCHEDULED,
          n.scheduleFrequency = :frequency,
          n.scheduleDay = :day,
          n.scheduleTime = :time,
          n.scheduleMode = :mode,
          n.nextRun = :nextRun,
          n.noticedRun = NULL,
          n.updatedDate = :now
      WHERE n.id = :newsletterId
        AND n.deleted = false
      """)
  int schedule(@Param("newsletterId") Long newsletterId,
               @Param("frequency") NewsletterFrequency frequency,
               @Param("day") Integer day,
               @Param("time") Integer time,
               @Param("mode") NewsletterSendingMode mode,
               @Param("nextRun") Instant nextRun,
               @Param("now") Instant now);

  /**
   * A scheduled newsletter becomes a draft again and holds no rule and no run
   *
   * @return 1 when the newsletter was scheduled, else 0
   */
  @Modifying
  @Query("""
      UPDATE Newsletter n
      SET n.status = io.meeds.content.newsletter.constant.NewsletterStatus.DRAFT,
          n.scheduleFrequency = NULL,
          n.scheduleDay = NULL,
          n.scheduleTime = NULL,
          n.scheduleMode = NULL,
          n.nextRun = NULL,
          n.noticedRun = NULL
      WHERE n.id = :newsletterId
        AND n.status = io.meeds.content.newsletter.constant.NewsletterStatus.SCHEDULED
      """)
  int unschedule(@Param("newsletterId") Long newsletterId);

  /**
   * @param  now      the current time
   * @param  pageable how many to return
   * @return          the scheduled newsletters whose next run is due, none
   *                  deleted, the one due first first
   */
  @Query("""
      SELECT n FROM Newsletter n
      WHERE n.deleted = false
        AND n.status = io.meeds.content.newsletter.constant.NewsletterStatus.SCHEDULED
        AND n.nextRun <= :now
      ORDER BY n.nextRun ASC, n.id ASC
      """)
  List<NewsletterEntity> findDue(@Param("now") Instant now, Pageable pageable);

  /**
   * The schedule claim, its deciding statement: the next run moves on only
   * while it is the one that was read as due, on a newsletter still scheduled
   * and not deleted
   *
   * @return 1 when the run was claimed, 0 when another claim took it, the
   *         schedule changed or ended, or the newsletter was deleted
   */
  @Modifying
  @Query("""
      UPDATE Newsletter n
      SET n.nextRun = :nextRun
      WHERE n.id = :newsletterId
        AND n.deleted = false
        AND n.status = io.meeds.content.newsletter.constant.NewsletterStatus.SCHEDULED
        AND n.nextRun = :dueRun
      """)
  int claimRun(@Param("newsletterId") Long newsletterId, @Param("dueRun") Instant dueRun, @Param("nextRun") Instant nextRun);

  /**
   * @param  now         the current time
   * @param  noticeUntil the latest run whose notice is due
   * @param  pageable    how many to return
   * @return             the scheduled newsletters whose next run is still
   *                     ahead, within the notice's delay, and of which their
   *                     managers were not told yet
   */
  @Query("""
      SELECT n FROM Newsletter n
      WHERE n.deleted = false
        AND n.status = io.meeds.content.newsletter.constant.NewsletterStatus.SCHEDULED
        AND n.nextRun > :now
        AND n.nextRun <= :noticeUntil
        AND (n.noticedRun IS NULL OR n.noticedRun <> n.nextRun)
      ORDER BY n.nextRun ASC, n.id ASC
      """)
  List<NewsletterEntity> findToNotice(@Param("now") Instant now, @Param("noticeUntil") Instant noticeUntil, Pageable pageable);

  /**
   * The notice's deciding statement: a run is recorded as told only while it
   * is the newsletter's next run and was not recorded yet
   *
   * @return 1 when this call recorded it, else 0
   */
  @Modifying
  @Query("""
      UPDATE Newsletter n
      SET n.noticedRun = :run
      WHERE n.id = :newsletterId
        AND n.deleted = false
        AND n.status = io.meeds.content.newsletter.constant.NewsletterStatus.SCHEDULED
        AND n.nextRun = :run
        AND (n.noticedRun IS NULL OR n.noticedRun <> :run)
      """)
  int markNoticed(@Param("newsletterId") Long newsletterId, @Param("run") Instant run);

}
