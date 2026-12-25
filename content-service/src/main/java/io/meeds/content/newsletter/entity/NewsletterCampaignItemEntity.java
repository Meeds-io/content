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

import io.meeds.common.persistence.PortableSequence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A content a campaign lists, with who may open it: narrowed while the campaign is sent, never widened.
 */
@Entity(name = "NewsletterCampaignItem")
@Table(name = "NEWSLETTER_CAMPAIGN_ITEMS")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NewsletterCampaignItemEntity implements Serializable {

  private static final long serialVersionUID = 1L;

  @Id
  @PortableSequence(name = "SEQ_NEWSLETTER_CAMPAIGN_ITEMS_ID")
  @Column(name = "ID")
  private Long id;

  @Column(name = "CAMPAIGN_ID", nullable = false)
  private Long campaignId;

  @Column(name = "OBJECT_TYPE", nullable = false)
  private String objectType;

  @Column(name = "OBJECT_ID", nullable = false)
  private String objectId;

  @Column(name = "ACCESS_RANK", nullable = false)
  private int accessRank;

  @Column(name = "SPACE_ID", nullable = false)
  private long spaceId;

  @Column(name = "CLOSED_TO_ADDRESSES", nullable = false)
  private boolean closedToAddresses;

  @Column(name = "REACTIONS_COUNT")
  private Integer reactionsCount;

  @Column(name = "COMMENTS_COUNT")
  private Integer commentsCount;

  @Column(name = "NARROWED", nullable = false)
  private boolean narrowed;

}
