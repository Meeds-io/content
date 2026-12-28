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

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * What the stepper sends to create or update a newsletter.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NewsletterSaveRestEntity {

  private String                             name;

  private String                             emailSubject;

  private NewsletterAudienceType             audienceType;

  /** The groups and spaces picked under Groups or Spaces: kind and reference. */
  private List<NewsletterAudienceRestEntity> audience;

  private List<String>                       emailAddresses;

  /**
   * The recurring sending the stepper's Schedule button sets, with the save
   * and in its write; null for a save that schedules nothing, which keeps the
   * schedule the newsletter has. An update reads it, a creation does not.
   */
  private NewsletterScheduleRestEntity       schedule;

}
