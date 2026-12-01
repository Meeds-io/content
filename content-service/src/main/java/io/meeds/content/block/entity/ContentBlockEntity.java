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
package io.meeds.content.block.entity;

import java.io.Serializable;
import java.time.Instant;

import io.meeds.common.persistence.PortableSequence;
import io.meeds.content.block.constant.ContentBlockScope;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity(name = "ContentBlock")
@Table(name = "CONTENT_BLOCKS")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ContentBlockEntity implements Serializable {

  private static final long serialVersionUID = -4183917540528194706L;

  @Id
  @PortableSequence(name = "SEQ_CONTENT_BLOCKS_ID")
  @Column(name = "ID")
  private Long              id;

  @Column(name = "NAME", unique = true, nullable = false)
  private String            name;

  @Column(name = "TYPE", nullable = false)
  private String            type;

  @Enumerated(EnumType.STRING)
  @Column(name = "SCOPE", nullable = false)
  private ContentBlockScope scope;

  @Column(name = "SITE_TYPE")
  private String            siteType;

  @Column(name = "SITE_NAME")
  private String            siteName;

  @Column(name = "SETTINGS")
  private String            settings;

  @Column(name = "LAST_MODIFIED", nullable = false)
  private Instant           lastModified;

}
