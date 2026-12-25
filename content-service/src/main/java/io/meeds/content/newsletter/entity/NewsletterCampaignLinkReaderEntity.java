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
import io.meeds.content.newsletter.constant.ContentLinkReaderKind;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One reader the title of a campaign's content link is shown to: written with the email, then only deleted.
 */
@Entity(name = "NewsletterCampaignLinkReader")
@Table(name = "NEWSLETTER_CAMPAIGN_LINK_READERS")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NewsletterCampaignLinkReaderEntity implements Serializable {

  private static final long serialVersionUID = 1L;

  @Id
  @PortableSequence(name = "SEQ_NEWSLETTER_CAMPAIGN_LINK_READERS_ID")
  @Column(name = "ID")
  private Long id;

  @Column(name = "CAMPAIGN_ID", nullable = false)
  private Long campaignId;

  @Column(name = "OBJECT_TYPE", nullable = false)
  private String objectType;

  @Column(name = "OBJECT_ID", nullable = false)
  private String objectId;

  @Enumerated(EnumType.STRING)
  @Column(name = "READER_KIND", nullable = false)
  private ContentLinkReaderKind readerKind;

  @Column(name = "READER", nullable = false)
  private String reader;

}
