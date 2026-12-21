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

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.meeds.content.newsletter.entity.NewsletterLiveSettingEntity;

public interface NewsletterLiveSettingDAO extends JpaRepository<NewsletterLiveSettingEntity, Long> {

  /**
   * Not paged: one row per setting a window of the newsletter's live page
   * names.
   */
  List<NewsletterLiveSettingEntity> findByNewsletterIdOrderByIdAsc(Long newsletterId);

  /**
   * @param  newsletterId a newsletter
   * @param  settingType  a setting's type
   * @param  settingName  a setting's name
   * @return              whether a window of the newsletter's live page names
   *                      that setting
   */
  boolean existsByNewsletterIdAndSettingTypeAndSettingName(Long newsletterId, String settingType, String settingName);

  @Modifying
  @Query("DELETE FROM NewsletterLiveSetting s WHERE s.newsletterId = :newsletterId")
  int deleteOfNewsletter(@Param("newsletterId") Long newsletterId);

}
