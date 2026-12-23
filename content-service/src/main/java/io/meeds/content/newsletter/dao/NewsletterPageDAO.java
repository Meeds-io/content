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

import io.meeds.content.newsletter.constant.NewsletterPageState;
import io.meeds.content.newsletter.entity.NewsletterPageEntity;

public interface NewsletterPageDAO extends JpaRepository<NewsletterPageEntity, Long> {

  /**
   * Not paged: a newsletter holds one page per state but for its retired
   * pages, which a template pick deletes after its swap and the Sweep within
   * a day.
   */
  List<NewsletterPageEntity> findByNewsletterIdAndStateOrderByIdAsc(Long newsletterId, NewsletterPageState state);

  @Modifying
  @Query("UPDATE NewsletterPage p SET p.state = :to, p.since = :now WHERE p.newsletterId = :newsletterId AND p.state = :from")
  int changeStateOfNewsletter(@Param("newsletterId") Long newsletterId,
                              @Param("from") NewsletterPageState from,
                              @Param("to") NewsletterPageState to,
                              @Param("now") Instant now);

  @Modifying
  @Query("UPDATE NewsletterPage p SET p.state = :to, p.since = :now WHERE p.pageName = :pageName AND p.state = :from")
  int changeStateOfPage(@Param("pageName") String pageName,
                        @Param("from") NewsletterPageState from,
                        @Param("to") NewsletterPageState to,
                        @Param("now") Instant now);

  @Modifying
  @Query("DELETE FROM NewsletterPage p WHERE p.pageName = :pageName AND p.state = :state")
  int deleteInState(@Param("pageName") String pageName, @Param("state") NewsletterPageState state);

  /**
   * @param  states   page states
   * @param  before   a date
   * @param  pageable the page of results
   * @return          the records in one of those states since before that
   *                  date, oldest record first
   */
  @Query("SELECT p FROM NewsletterPage p WHERE p.state IN :states AND p.since < :before ORDER BY p.id ASC")
  List<NewsletterPageEntity> findInStatesSince(@Param("states") Collection<NewsletterPageState> states,
                                               @Param("before") Instant before,
                                               Pageable pageable);

  /**
   * Deletes a page's record while it is still in one of those states since
   * before that date
   *
   * @return 1 when the record was deleted, else 0
   */
  @Modifying
  @Query("DELETE FROM NewsletterPage p WHERE p.id = :id AND p.state IN :states AND p.since < :before")
  int deleteInStatesSince(@Param("id") Long id,
                          @Param("states") Collection<NewsletterPageState> states,
                          @Param("before") Instant before);

  boolean existsByPageName(String pageName);

  /**
   * @param  pageNames pages of the module's site
   * @return           those a newsletter records, in any state
   */
  @Query("SELECT DISTINCT p.pageName FROM NewsletterPage p WHERE p.pageName IN :pageNames")
  List<String> findRecordedPageNames(@Param("pageNames") Collection<String> pageNames);

}
