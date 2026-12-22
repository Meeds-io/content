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
import java.time.Instant;

/**
 * The design lock an opening of the page builder asks for
 *
 * @param newsletterId the newsletter
 * @param identityId   the identity opening the page builder
 * @param opening      the opening's id, which the lock names once taken
 * @param takeOver     whether the requester confirmed taking the lock over
 *                       from another manager
 * @param staleBefore  a lock taken or renewed before this date is no longer in
 *                       force
 * @param now          the opening's date
 */
public record NewsletterDesignLock(long newsletterId,
                                   String pageName,
                                   long identityId,
                                   String opening,
                                   String takeOverOpening,
                                   Instant staleBefore,
                                   Instant now)
    implements Serializable {
}
