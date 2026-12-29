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
package io.meeds.content.newsletter.rest.model;

import java.util.List;

import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterStatus;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A newsletter as its managers read it: a row of their list, or the stepper's
 * content.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NewsletterRestEntity {

  private long                               id;

  private String                             name;

  private String                             emailSubject;

  private String                             address;

  private NewsletterAudienceType             audienceType;

  private List<NewsletterAudienceRestEntity> audience;

  /** The email addresses, for the stepper; null in a row of the list. */
  private List<NewsletterEmailRestEntity>    emails;

  /** How many email addresses did not unsubscribe. */
  private long                               emailsCount;

  /** How many campaigns the newsletter has sent, for a row of the list; null in the stepper's content. */
  private Long                               campaignsCount;

  private NewsletterStatus                   status;

  private long                               updatedDate;

  /** The template its design was last picked from, for the stepper; null in a row of the list. */
  private Long                               templateId;

  /** Whether a template was picked, for the stepper; null in a row of the list. */
  private Boolean                            hasDesign;

  /** The Newsletter template content ships, preselected by the stepper; null in a row of the list. */
  private Long                               defaultTemplateId;

  /**
   * After a save, whether the campaigns are skipped until a manager saves the
   * design, the last one who saved it no longer managing the newsletter; null
   * on a creation or a read.
   */
  private Boolean                            campaignsSkipped;

  /** Its recurring sending, null when it has none. */
  private NewsletterScheduleRestEntity       schedule;

  /** The time zone a schedule's time is read in, for the stepper; null in a row of the list. */
  private String                             timeZone;

  /** How many minutes before an occurrence its managers are told of it, for the stepper; null in a row of the list. */
  private Integer                            noticeMinutes;

  /** Whether one of its campaigns waits for an approval, for a row of the list; null in the stepper's content. */
  private Boolean                            waiting;

  /**
   * Its campaign that waits for an approval, for a row of the list: of
   * several, the one prepared first; null when none waits.
   */
  private NewsletterWaitingCampaignRestEntity waitingCampaign;

  /**
   * The path of the web page of the campaign it sent last, for a row of the
   * list; null when it sent none. Not named as a campaign row's path is: a
   * newsletter's row has none of its own.
   */
  private String                             lastCampaignPath;

}
