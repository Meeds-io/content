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
import io.meeds.content.newsletter.constant.DeliveryFailure;
import io.meeds.content.newsletter.constant.DeliveryRecipientType;
import io.meeds.content.newsletter.constant.DeliveryStatus;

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
 * The email of a campaign to one recipient.
 */
@Entity(name = "NewsletterDelivery")
@Table(name = "NEWSLETTER_DELIVERIES")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NewsletterDeliveryEntity implements Serializable {

  private static final long serialVersionUID = 1L;

  @Id
  @PortableSequence(name = "SEQ_NEWSLETTER_DELIVERIES_ID")
  @Column(name = "ID")
  private Long id;

  @Column(name = "CAMPAIGN_ID", nullable = false)
  private Long campaignId;

  @Enumerated(EnumType.STRING)
  @Column(name = "RECIPIENT_TYPE", nullable = false)
  private DeliveryRecipientType recipientType;

  @Column(name = "RECIPIENT_ID", nullable = false)
  private Long recipientId;

  @Enumerated(EnumType.STRING)
  @Column(name = "STATUS", nullable = false)
  private DeliveryStatus status;

  @Column(name = "ATTEMPTS", nullable = false)
  private int attempts;

  @Column(name = "CLAIM_DATE")
  private Instant claimDate;

  @Enumerated(EnumType.STRING)
  @Column(name = "FAILURE")
  private DeliveryFailure failure;

  /** Whether the user was handed its onsite notification, once whatever the attempts of its email */
  @Column(name = "NOTIFIED", nullable = false)
  private boolean notified;

}
