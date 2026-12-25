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

import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.entity.NewsletterManagingSpaceEntity;

public interface NewsletterManagingSpaceDAO extends JpaRepository<NewsletterManagingSpaceEntity, Long> {

  List<NewsletterManagingSpaceEntity> findByNewsletterIdOrderBySpaceIdAsc(Long newsletterId);

  /**
   * Not paged: it holds one id per space that manages a newsletter of the
   * status, each of which the caller checks once.
   *
   * @param  status a status
   * @return        the spaces that manage a newsletter of that status, none
   *                deleted
   */
  @Query("""
      SELECT DISTINCT m.spaceId FROM NewsletterManagingSpace m, Newsletter n
      WHERE n.id = m.newsletterId AND n.deleted = false AND n.status = :status
      ORDER BY m.spaceId
      """)
  List<Long> findSpaceIdsByNewsletterStatus(@Param("status") NewsletterStatus status);

  @Query("""
      SELECT DISTINCT m.spaceId FROM NewsletterManagingSpace m
      WHERE EXISTS (SELECT c.id FROM NewsletterCampaign c
                    WHERE c.newsletterId = m.newsletterId AND c.kind = :kind AND c.status IN :statuses)
      """)
  List<Long> findSpaceIdsByCampaign(@Param("kind") CampaignKind kind, @Param("statuses") Collection<CampaignStatus> statuses);

  @Modifying
  @Query("DELETE FROM NewsletterManagingSpace m WHERE m.newsletterId = :newsletterId")
  int deleteOfNewsletter(@Param("newsletterId") Long newsletterId);

}
