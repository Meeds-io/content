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
 * A template pick's swap: the page it made replaces the current one only if
 * the design is as the pick read it, and no design lock is in force
 *
 * @param newsletterId      the newsletter
 * @param readPageName      its current page as the pick read it, null for
 *                            none
 * @param readDesignVersion its design version as the pick read it
 * @param lockStaleBefore   a lock taken before this date is no longer in force
 * @param pageName          the page the pick made
 * @param templateId        the template it was made from
 * @param liveSettings      the settings its windows name
 * @param now               the swap's date
 */
public record NewsletterPageSwap(long newsletterId,
                                 String readPageName,
                                 int readDesignVersion,
                                 Instant lockStaleBefore,
                                 String pageName,
                                 long templateId,
                                 List<NewsletterLiveSetting> liveSettings,
                                 Instant now)
    implements Serializable {
}
