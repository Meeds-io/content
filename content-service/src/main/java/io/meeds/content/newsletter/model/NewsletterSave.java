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
package io.meeds.content.newsletter.model;

import java.io.Serializable;
import java.util.List;

import io.meeds.content.newsletter.constant.NewsletterAudienceType;

/**
 * What the stepper sends to create or update a newsletter, as typed.
 *
 * @param name           the newsletter's name
 * @param emailSubject   the subject of its emails
 * @param audienceType   the one choice of the Recipients step
 * @param audience       the groups and spaces picked under Groups or Spaces,
 *                         ignored under any other choice
 * @param emailAddresses the email addresses added on top of that choice
 */
public record NewsletterSave(String name,
                             String emailSubject,
                             NewsletterAudienceType audienceType,
                             List<NewsletterAudience> audience,
                             List<String> emailAddresses)
    implements Serializable {
}
