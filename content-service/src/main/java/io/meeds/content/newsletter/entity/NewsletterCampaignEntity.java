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
import java.time.Instant;
import java.time.LocalDate;

import io.meeds.common.persistence.PortableSequence;
import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStatus;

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
 * One sending of a newsletter, or a test. A campaign's date and its suffix within that day make its page address; a test has no date.
 */
@Entity(name = "NewsletterCampaign")
@Table(name = "NEWSLETTER_CAMPAIGNS")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NewsletterCampaignEntity implements Serializable {

  private static final long serialVersionUID = 1L;

  @Id
  @PortableSequence(name = "SEQ_NEWSLETTER_CAMPAIGNS_ID")
  @Column(name = "ID")
  private Long id;

  @Column(name = "NEWSLETTER_ID", nullable = false)
  private Long newsletterId;

  @Enumerated(EnumType.STRING)
  @Column(name = "KIND", nullable = false)
  private CampaignKind kind;

  @Column(name = "CAMPAIGN_DATE")
  private LocalDate campaignDate;

  @Column(name = "DATE_SUFFIX", nullable = false)
  private int dateSuffix;

  @Column(name = "REQUEST_ID")
  private String requestId;

  @Enumerated(EnumType.STRING)
  @Column(name = "STATUS", nullable = false)
  private CampaignStatus status;

  @Column(name = "SENT_DATE")
  private Instant sentDate;

  @Column(name = "CREATED_DATE", nullable = false)
  private Instant createdDate;

}
