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

import org.hibernate.annotations.DynamicUpdate;

import io.meeds.common.persistence.PortableSequence;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterFrequency;
import io.meeds.content.newsletter.constant.NewsletterSendingMode;
import io.meeds.content.newsletter.constant.NewsletterStatus;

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
 * A newsletter: the publication set up once, whose campaigns are its sendings. A deleted one keeps its row, so its address is never reused.
 * The row has several writers (the stepper's save, the deletion, the design
 * lock and the schedule job): an update writes only the columns it changed,
 * so that it never writes back what another writer committed since its read.
 */
@Entity(name = "Newsletter")
@Table(name = "NEWSLETTER_NEWSLETTERS")
@DynamicUpdate
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NewsletterEntity implements Serializable {

  private static final long serialVersionUID = 1L;

  @Id
  @PortableSequence(name = "SEQ_NEWSLETTER_NEWSLETTERS_ID")
  @Column(name = "ID")
  private Long id;

  @Column(name = "NAME", nullable = false)
  private String name;

  @Column(name = "EMAIL_SUBJECT")
  private String emailSubject;

  @Column(name = "ADDRESS", nullable = false)
  private String address;

  @Enumerated(EnumType.STRING)
  @Column(name = "AUDIENCE_TYPE", nullable = false)
  private NewsletterAudienceType audienceType;

  @Column(name = "CREATOR_ID", nullable = false)
  private Long creatorId;

  @Column(name = "PUBLIC_MANAGER_ID")
  private Long publicManagerId;

  @Column(name = "LAST_EDITOR_ID")
  private Long lastEditorId;

  @Enumerated(EnumType.STRING)
  @Column(name = "STATUS", nullable = false)
  private NewsletterStatus status;

  @Column(name = "DELETED", nullable = false)
  private boolean deleted;

  @Column(name = "CREATED_DATE", nullable = false)
  private Instant createdDate;

  @Column(name = "UPDATED_DATE", nullable = false)
  private Instant updatedDate;

  /** The name of its current page, null before its first template pick */
  @Column(name = "PAGE_NAME")
  private String  pageName;

  /** Its hidden node in the module's site, null before its first template pick */
  @Column(name = "NODE_ID")
  private Long    nodeId;

  /** The template its design was last picked from, for display only */
  @Column(name = "TEMPLATE_ID")
  private Long    templateId;

  /** Raised by each publication of its design, odd while one runs */
  @Column(name = "DESIGN_VERSION", nullable = false)
  private int     designVersion;

  /** The identity holding its design lock, null when free */
  @Column(name = "DESIGN_LOCKED_BY")
  private Long    designLockedBy;

  /** When its design lock was taken or last renewed */
  @Column(name = "DESIGN_LOCKED_AT")
  private Instant designLockedAt;

  /** The opening of the page builder its design lock names, null when free */
  @Column(name = "DESIGN_OPENING")
  private String  designOpening;

  /** The design version that opening's draft was made from */
  @Column(name = "DESIGN_DRAFTED_VERSION")
  private Integer designDraftedVersion;

  /** How often it is sent on a schedule, null without one */
  @Enumerated(EnumType.STRING)
  @Column(name = "SCHEDULE_FREQUENCY")
  private NewsletterFrequency scheduleFrequency;

  /** The day its schedule names: of the week when weekly, 1 for Monday to 7 for Sunday; of the month when monthly, 1 to 31 */
  @Column(name = "SCHEDULE_DAY")
  private Integer scheduleDay;

  /** The minute of the day its schedule names, read in the module's time zone */
  @Column(name = "SCHEDULE_TIME")
  private Integer scheduleTime;

  /** What becomes of a scheduled campaign once it is prepared */
  @Enumerated(EnumType.STRING)
  @Column(name = "SCHEDULE_MODE")
  private NewsletterSendingMode scheduleMode;

  /** The occurrence its next campaign is made for, null without a schedule */
  @Column(name = "NEXT_RUN")
  private Instant nextRun;

  /** The occurrence its managers were told of beforehand, null when none was */
  @Column(name = "NOTICED_RUN")
  private Instant noticedRun;

  public NewsletterEntity(Long id, // NOSONAR the columns of a newsletter that has no schedule
                          String name,
                          String emailSubject,
                          String address,
                          NewsletterAudienceType audienceType,
                          Long creatorId,
                          Long publicManagerId,
                          Long lastEditorId,
                          NewsletterStatus status,
                          boolean deleted,
                          Instant createdDate,
                          Instant updatedDate,
                          String pageName,
                          Long nodeId,
                          Long templateId,
                          int designVersion,
                          Long designLockedBy,
                          Instant designLockedAt,
                          String designOpening,
                          Integer designDraftedVersion) {
    this(id,
         name,
         emailSubject,
         address,
         audienceType,
         creatorId,
         publicManagerId,
         lastEditorId,
         status,
         deleted,
         createdDate,
         updatedDate,
         pageName,
         nodeId,
         templateId,
         designVersion,
         designLockedBy,
         designLockedAt,
         designOpening,
         designDraftedVersion,
         null,
         null,
         null,
         null,
         null,
         null);
  }

}
