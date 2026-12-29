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
import io.meeds.content.newsletter.constant.CampaignSkipReason;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.NewsletterContentWarning;
import io.meeds.content.newsletter.constant.NewsletterSendingMode;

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

  /** Why a Skipped one was not sent */
  @Enumerated(EnumType.STRING)
  @Column(name = "SKIP_REASON")
  private CampaignSkipReason skipReason;

  /** When its preparation, then the listing of its recipients, was taken, null while nobody runs it */
  @Column(name = "CLAIM_DATE")
  private Instant claimDate;

  @Column(name = "ATTEMPTS", nullable = false)
  private int attempts;

  /** The social identity id of the manager who asked for it */
  @Column(name = "REQUESTER_ID")
  private Long requesterId;

  @Column(name = "EMAIL_SUBJECT")
  private String emailSubject;

  @Column(name = "EMAIL_HTML")
  private String emailHtml;

  @Column(name = "EMAIL_TEXT")
  private String emailText;

  /** Signs the addresses of its pictures and of its Unsubscribe links: deleting it ends them all */
  @Column(name = "SECRET")
  private String secret;

  /** The last recipient whose delivery is stored, null before the first */
  @Column(name = "RESOLVED_UNTIL")
  private String resolvedUntil;

  /** How many deliveries it has, null until each recipient has one */
  @Column(name = "RECIPIENTS_COUNT")
  private Integer recipientsCount;

  /**
   * The newsletter's last email address when the campaign was asked for, 0 for
   * none: one added later is for the next campaign. Null for a test, and for a
   * campaign stored without it, which is for every address
   */
  @Column(name = "LAST_EMAIL_ID")
  private Long lastEmailId;

  /** The occurrence of the newsletter's schedule it was made for, null for a campaign sent on request and for a test */
  @Column(name = "SCHEDULED_RUN")
  private Instant scheduledRun;

  /** What becomes of it once prepared, as its newsletter's schedule said when it was made; null with no occurrence */
  @Enumerated(EnumType.STRING)
  @Column(name = "SENDING_MODE")
  private NewsletterSendingMode sendingMode;

  /** What its managers are warned of before it leaves, as its Activity Lists were read when it was composed; null for nothing */
  @Enumerated(EnumType.STRING)
  @Column(name = "CONTENT_WARNING")
  private NewsletterContentWarning contentWarning;

  public NewsletterCampaignEntity(Long id, // NOSONAR the columns of a campaign not prepared yet
                                  Long newsletterId,
                                  CampaignKind kind,
                                  LocalDate campaignDate,
                                  int dateSuffix,
                                  String requestId,
                                  CampaignStatus status,
                                  Instant sentDate,
                                  Instant createdDate) {
    this(id, newsletterId, kind, campaignDate, dateSuffix, requestId, status, sentDate, createdDate, null, null, 0, null, null, null, null, null, null, null, null, null, null, null);
  }

}
