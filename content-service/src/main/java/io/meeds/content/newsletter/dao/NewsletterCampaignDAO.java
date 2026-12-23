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

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignSkipReason;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.entity.NewsletterCampaignEntity;

public interface NewsletterCampaignDAO extends JpaRepository<NewsletterCampaignEntity, Long> {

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
   * Takes the preparation of a campaign nobody prepares: of two callers, one
   *
   * @return 1 when taken, 0 when it is not Preparing, is taken, or has spent
   *         its attempts
   */
  @Modifying
  @Query("""
      UPDATE NewsletterCampaign c SET c.claimDate = :now, c.attempts = c.attempts + 1
      WHERE c.id = :id AND c.status = :preparing AND c.claimDate IS NULL AND c.attempts < :maxAttempts
      """)
  int claim(@Param("id") long id,
            @Param("preparing") CampaignStatus preparing,
            @Param("now") Instant now,
            @Param("maxAttempts") int maxAttempts);

  /** Leaves a preparation that failed to a next attempt */
  @Modifying
  @Query("UPDATE NewsletterCampaign c SET c.claimDate = NULL WHERE c.id = :id AND c.status = :preparing")
  int releaseClaim(@Param("id") long id, @Param("preparing") CampaignStatus preparing);

  /**
   * Freezes what a preparation composed and starts its sending
   *
   * @return 1, or 0 when it is no longer being prepared or the design was
   *         saved since the version it was composed from: nothing is written
   */
  @Modifying
  @Query("""
      UPDATE NewsletterCampaign c
      SET c.status = :sending, c.emailSubject = :subject, c.emailHtml = :html, c.emailText = :text
      WHERE c.id = :id AND c.status = :preparing AND c.claimDate IS NOT NULL
        AND (SELECT n.designVersion FROM Newsletter n WHERE n.id = c.newsletterId) = :designVersion
      """)
  int startSending(@Param("id") long id,
                   @Param("preparing") CampaignStatus preparing,
                   @Param("sending") CampaignStatus sending,
                   @Param("subject") String subject,
                   @Param("html") String html,
                   @Param("text") String text,
                   @Param("designVersion") int designVersion);

  /** Read by whoever holds a picture's address: the secret alone, never the email */
  @Query("SELECT c.secret FROM NewsletterCampaign c WHERE c.id = :id AND c.status IN :statuses")
  String findSecret(@Param("id") long id, @Param("statuses") Collection<CampaignStatus> statuses);

  @Modifying
  @Query("UPDATE NewsletterCampaign c SET c.status = :sent, c.sentDate = :now WHERE c.id = :id AND c.status = :sending")
  int markSent(@Param("id") long id,
               @Param("sending") CampaignStatus sending,
               @Param("sent") CampaignStatus sent,
               @Param("now") Instant now);

  @Modifying
  @Query("UPDATE NewsletterCampaign c SET c.status = :skipped, c.skipReason = :reason WHERE c.id = :id AND c.status IN :unfinished")
  int skip(@Param("id") long id,
           @Param("unfinished") Collection<CampaignStatus> unfinished,
           @Param("skipped") CampaignStatus skipped,
           @Param("reason") CampaignSkipReason reason);

}
