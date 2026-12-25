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

import io.meeds.common.persistence.PortableSequence;
import io.meeds.content.newsletter.constant.DeliveryRecipientType;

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
 * A recipient who unsubscribed from a campaign's email, unique per campaign:
 * it outlives the campaign's deliveries, which are purged.
 */
@Entity(name = "NewsletterUnsubscription")
@Table(name = "NEWSLETTER_UNSUBSCRIPTIONS")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NewsletterUnsubscriptionEntity implements Serializable {

  private static final long serialVersionUID = 1L;

  @Id
  @PortableSequence(name = "SEQ_NEWSLETTER_UNSUBSCRIPTIONS_ID")
  @Column(name = "ID")
  private Long id;

  @Column(name = "CAMPAIGN_ID", nullable = false)
  private Long campaignId;

  @Enumerated(EnumType.STRING)
  @Column(name = "RECIPIENT_TYPE", nullable = false)
  private DeliveryRecipientType recipientType;

  @Column(name = "RECIPIENT_ID", nullable = false)
  private Long recipientId;

  @Column(name = "CREATED_DATE", nullable = false)
  private Instant createdDate;

}
