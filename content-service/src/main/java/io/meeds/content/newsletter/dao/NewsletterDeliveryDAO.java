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

import io.meeds.content.newsletter.constant.DeliveryFailure;
import io.meeds.content.newsletter.constant.DeliveryRecipientType;
import io.meeds.content.newsletter.constant.DeliveryStatus;
import io.meeds.content.newsletter.entity.NewsletterDeliveryEntity;

/**
 * Each move of a delivery states the status it leaves and the claim that
 * holds it: a node whose claim went stale moves nothing.
 */
public interface NewsletterDeliveryDAO extends JpaRepository<NewsletterDeliveryEntity, Long> {

  @Query("""
      SELECT d.recipientId FROM NewsletterDelivery d
      WHERE d.campaignId = :campaignId AND d.recipientType = :type AND d.recipientId IN :recipientIds
      """)
  List<Long> findRecipientIds(@Param("campaignId") long campaignId,
                              @Param("type") DeliveryRecipientType type,
                              @Param("recipientIds") Collection<Long> recipientIds);

  int countByCampaignId(Long campaignId);

  boolean existsByStatusInAndClaimDateGreaterThanEqual(Collection<DeliveryStatus> statuses, Instant claimDate);

  @Query("SELECT d.id FROM NewsletterDelivery d WHERE d.status = :pending ORDER BY d.id ASC")
  List<Long> findPending(@Param("pending") DeliveryStatus pending, Pageable pageable);

  @Modifying
  @Query("UPDATE NewsletterDelivery d SET d.status = :claimed, d.claimDate = :claim WHERE d.id IN :ids AND d.status = :pending")
  int claim(@Param("ids") Collection<Long> ids,
            @Param("pending") DeliveryStatus pending,
            @Param("claimed") DeliveryStatus claimed,
            @Param("claim") Instant claim);

  List<NewsletterDeliveryEntity> findByIdInAndStatusAndClaimDateOrderByIdAsc(Collection<Long> ids, DeliveryStatus status, Instant claimDate);

  /** Leaves a claim without counting an attempt; a null date ends the claim */
  @Modifying
  @Query("UPDATE NewsletterDelivery d SET d.status = :to, d.claimDate = :newClaim WHERE d.id = :id AND d.status = :from AND d.claimDate = :claim")
  int move(@Param("id") long id,
           @Param("from") DeliveryStatus from,
           @Param("claim") Instant claim,
           @Param("to") DeliveryStatus to,
           @Param("newClaim") Instant newClaim);

  /** @return 1 the first time, 0 once notified or when the claim no longer holds the delivery */
  @Modifying
  @Query("""
      UPDATE NewsletterDelivery d SET d.notified = true
      WHERE d.id = :id AND d.notified = false AND d.status = :claimed AND d.claimDate = :claim
      """)
  int markNotified(@Param("id") long id, @Param("claimed") DeliveryStatus claimed, @Param("claim") Instant claim);

  /** Counts a failed attempt that leaves another one */
  @Modifying
  @Query("""
      UPDATE NewsletterDelivery d SET d.status = :pending, d.claimDate = NULL, d.attempts = d.attempts + 1
      WHERE d.id = :id AND d.status = :from AND d.claimDate = :claim AND d.attempts + 1 < :maxAttempts
      """)
  int retry(@Param("id") long id,
            @Param("from") DeliveryStatus from,
            @Param("claim") Instant claim,
            @Param("pending") DeliveryStatus pending,
            @Param("maxAttempts") int maxAttempts);

  @Modifying
  @Query("""
      UPDATE NewsletterDelivery d SET d.status = :failed, d.failure = :failure, d.claimDate = NULL, d.attempts = d.attempts + 1
      WHERE d.id = :id AND d.status = :from AND d.claimDate = :claim
      """)
  int fail(@Param("id") long id,
           @Param("from") DeliveryStatus from,
           @Param("claim") Instant claim,
           @Param("failed") DeliveryStatus failed,
           @Param("failure") DeliveryFailure failure);

  /** Gives back the deliveries whose node stopped before sending them */
  @Modifying
  @Query("UPDATE NewsletterDelivery d SET d.status = :pending, d.claimDate = NULL WHERE d.status = :claimed AND d.claimDate < :staleBefore")
  int releaseStale(@Param("claimed") DeliveryStatus claimed, @Param("pending") DeliveryStatus pending, @Param("staleBefore") Instant staleBefore);

  List<NewsletterDeliveryEntity> findByStatusAndClaimDateBeforeOrderByIdAsc(DeliveryStatus status, Instant claimDate, Pageable pageable);

  @Modifying
  @Query("DELETE FROM NewsletterDelivery e WHERE e.campaignId = :campaignId")
  int deleteByCampaign(@Param("campaignId") long campaignId);

  /** The deliveries of deleted campaigns that no purge has deleted yet */
  @Modifying
  @Query("DELETE FROM NewsletterDelivery e WHERE e.campaignId IN :campaignIds")
  int deleteByCampaigns(@Param("campaignIds") Collection<Long> campaignIds);

}
