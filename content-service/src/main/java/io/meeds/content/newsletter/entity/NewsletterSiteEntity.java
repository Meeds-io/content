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
package io.meeds.content.newsletter.entity;

import java.io.Serializable;

import org.springframework.data.domain.Persistable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * The one row naming the module's site, under a fixed key: inserting it is how
 * racing creations of the site are ordered. A row built here is new, so its
 * save is an insert, which the key refuses to a racer, and never a merge,
 * which an assigned id would otherwise make of it, turning a racer's insert
 * into an update of the row the first creation wrote.
 */
@Entity(name = "NewsletterSite")
@Table(name = "NEWSLETTER_SITE")
@Data
@NoArgsConstructor
public class NewsletterSiteEntity implements Serializable, Persistable<Long> {

  public static final long  SITE_ROW_ID      = 1L;

  private static final long serialVersionUID = 1L;

  @Id
  @Column(name = "ID")
  private Long              id;

  @Column(name = "NAME", nullable = false)
  private String            name;

  @Transient
  @EqualsAndHashCode.Exclude
  private boolean           newRow           = true;

  public NewsletterSiteEntity(Long id, String name) {
    this.id = id;
    this.name = name;
  }

  @Override
  public boolean isNew() {
    return newRow;
  }

  @PostLoad
  @PostPersist
  void markStored() {
    newRow = false;
  }

}
