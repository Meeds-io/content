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

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.meeds.content.newsletter.entity.NewsletterCampaignItemEntity;

public interface NewsletterCampaignItemDAO extends JpaRepository<NewsletterCampaignItemEntity, Long> {

  List<NewsletterCampaignItemEntity> findByCampaignIdOrderByIdAsc(Long campaignId);

  /** Narrows who may open an item: an older read, from another node, never widens it again */
  @Modifying
  @Query("""
      UPDATE NewsletterCampaignItem i SET i.narrowed = true, i.accessRank = :rank, i.spaceId = :spaceId
      WHERE i.id = :id AND i.accessRank < :rank
      """)
  int narrow(@Param("id") long id, @Param("rank") int rank, @Param("spaceId") long spaceId);

  @Modifying
  @Query("UPDATE NewsletterCampaignItem i SET i.closedToAddresses = true WHERE i.id = :id")
  int closeToAddresses(@Param("id") long id);

  /** The numbers the emails of a campaign show of an item: those read as its sending starts */
  @Modifying
  @Query("UPDATE NewsletterCampaignItem i SET i.reactionsCount = :reactions, i.commentsCount = :comments WHERE i.id = :id")
  int setNumbers(@Param("id") long id, @Param("reactions") int reactions, @Param("comments") int comments);

  /** What an earlier composition of the campaign listed */
  @Modifying
  @Query("DELETE FROM NewsletterCampaignItem i WHERE i.campaignId = :campaignId")
  int deleteByCampaign(@Param("campaignId") long campaignId);

  /** What deleted campaigns listed */
  @Modifying
  @Query("DELETE FROM NewsletterCampaignItem i WHERE i.campaignId IN :campaignIds")
  int deleteByCampaigns(@Param("campaignIds") Collection<Long> campaignIds);

}
