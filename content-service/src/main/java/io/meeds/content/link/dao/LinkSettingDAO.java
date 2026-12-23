/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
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
package io.meeds.content.link.dao;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import io.meeds.content.link.entity.LinkSettingEntity;

public interface LinkSettingDAO extends JpaRepository<LinkSettingEntity, Long> {

  @Query("""
      SELECT s FROM SocLinkSetting s
      WHERE s.name = ?1
      """)
  public LinkSettingEntity findByName(String name);

  /**
   * @param  pageReference a page reference
   * @return               the names of the link settings recorded under it
   */
  @Query("""
      SELECT s.name FROM SocLinkSetting s
      WHERE s.pageReference = ?1
      ORDER BY s.id ASC
      """)
  public List<String> findNamesByPageReference(String pageReference);

}
