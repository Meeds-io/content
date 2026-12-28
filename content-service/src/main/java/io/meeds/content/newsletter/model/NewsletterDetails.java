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

/**
 * A newsletter as its stepper opens it.
 *
 * @param newsletter the newsletter
 * @param audience   its audience rows
 * @param emails     its email addresses
 * @param skipped    after a save, whether its campaigns are skipped until a
 *                     manager saves its design: who answers for their
 *                     content, the last manager who saved it or, for a
 *                     scheduled newsletter with none, its creator, no longer
 *                     manages the newsletter; null on a creation or a read
 */
public record NewsletterDetails(Newsletter newsletter,
                                List<NewsletterAudience> audience,
                                List<NewsletterEmail> emails,
                                Boolean skipped)
    implements Serializable {

  public NewsletterDetails(Newsletter newsletter, List<NewsletterAudience> audience, List<NewsletterEmail> emails) {
    this(newsletter, audience, emails, null);
  }
}
