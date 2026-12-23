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
import java.util.List;

/**
 * The publication of a manager's draft by a Save
 *
 * @param newsletterId      the newsletter
 * @param identityId        the identity saving, which holds the design lock
 * @param opening           the opening whose draft is published, which the
 *                            lock names
 * @param version           the design version as the Save read it
 * @param publishingVersion the odd version the design takes while the draft
 *                            is published; the next one is the version
 *                            published
 * @param liveSettings      the settings the draft's windows name, which the
 *                            live windows name once published
 * @param staleBefore       a lock taken or renewed before this date is no
 *                            longer in force
 * @param now               the Save's date
 */
public record NewsletterPublication(long newsletterId,
                                    long identityId,
                                    String opening,
                                    int version,
                                    int publishingVersion,
                                    List<NewsletterLiveSetting> liveSettings,
                                    Instant staleBefore,
                                    Instant now)
    implements Serializable {
}
