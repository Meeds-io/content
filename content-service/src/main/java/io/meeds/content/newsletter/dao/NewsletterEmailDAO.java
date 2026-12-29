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

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.meeds.content.newsletter.entity.NewsletterEmailEntity;

public interface NewsletterEmailDAO extends JpaRepository<NewsletterEmailEntity, Long> {

  List<NewsletterEmailEntity> findByNewsletterIdOrderByIdAsc(Long newsletterId);

  @Query("""
      SELECT e.id FROM NewsletterEmail e
      WHERE e.newsletterId = :newsletterId AND e.unsubscribed = false AND e.id > :afterId AND e.id <= :lastId
      ORDER BY e.id ASC
      """)
  List<Long> findSubscribedIds(@Param("newsletterId") long newsletterId,
                               @Param("afterId") long afterId,
                               @Param("lastId") long lastId,
                               Pageable pageable);

  /** Marks an address, never deleted: added again, it stays unsubscribed */
  @Modifying
  @Query("UPDATE NewsletterEmail e SET e.unsubscribed = true WHERE e.id = :id")
  int unsubscribe(@Param("id") long id);

  /**
   * @return the id of the last address added to the newsletter, 0 when it has
   *         none
   */
  @Query("SELECT COALESCE(MAX(e.id), 0) FROM NewsletterEmail e WHERE e.newsletterId = :newsletterId")
  long findLastId(@Param("newsletterId") long newsletterId);

  /**
   * @param  newsletterIds newsletters, one at least
   * @return               for each newsletter that has one, its id and the
   *                       count of its addresses that did not unsubscribe
   */
  @Query("""
      SELECT e.newsletterId, COUNT(e.id) FROM NewsletterEmail e
      WHERE e.newsletterId IN :newsletterIds AND e.unsubscribed = false
      GROUP BY e.newsletterId
      """)
  List<Object[]> countSubscribedByNewsletterIds(@Param("newsletterIds") Collection<Long> newsletterIds);

  /**
   * @param  lastId the id the count never goes past
   * @return        how many addresses of the newsletter, up to that one, did
   *                not unsubscribe
   */
  @Query("SELECT COUNT(e.id) FROM NewsletterEmail e WHERE e.newsletterId = :newsletterId AND e.unsubscribed = false AND e.id <= :lastId")
  long countSubscribedUpTo(@Param("newsletterId") long newsletterId, @Param("lastId") long lastId);

}
