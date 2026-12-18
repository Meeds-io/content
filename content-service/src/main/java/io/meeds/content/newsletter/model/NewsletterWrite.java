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
 * A save once checked: what one transaction writes.
 *
 * @param name                 the name, trimmed
 * @param emailSubject         the email subject, trimmed
 * @param audienceType         the audience type
 * @param audience             the audience rows to store, one at least
 * @param managingSpaceIds     the audience's spaces when every entry is a
 *                               space, else none
 * @param emailAddresses       the email addresses, one per lower-case form
 * @param saverId              the saver's social identity id
 * @param publicManagerIsSaver whether the saver becomes the Public manager;
 *                               when false, an update keeps the stored one
 */
public record NewsletterWrite(String name,
                              String emailSubject,
                              NewsletterAudienceType audienceType,
                              List<NewsletterAudience> audience,
                              List<Long> managingSpaceIds,
                              List<String> emailAddresses,
                              long saverId,
                              boolean publicManagerIsSaver)
    implements Serializable {
}
