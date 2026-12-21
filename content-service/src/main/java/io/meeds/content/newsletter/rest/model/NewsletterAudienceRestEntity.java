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

import io.meeds.content.newsletter.constant.NewsletterAudienceKind;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One row of a newsletter's audience. A save states its kind and reference;
 * a read adds what shows the group or space.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NewsletterAudienceRestEntity {

  private NewsletterAudienceKind kind;

  /** A space's id or a group's id; null for a kind that names nothing. */
  private String                 reference;

  /** The space's or group's display name; null when it no longer exists. */
  private String                 name;

  /** The space's pretty name, for a space. */
  private String                 prettyName;

  /** The space's avatar, for a space. */
  private String                 avatarUrl;

}
