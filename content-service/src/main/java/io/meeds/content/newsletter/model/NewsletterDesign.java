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
import java.util.UUID;

/**
 * A newsletter's design: its current page and node, the template it was last
 * picked from, its design version and its design lock.
 *
 * @param newsletterId         the newsletter
 * @param pageName             its current page, null before its first
 *                               template pick
 * @param nodeId               its hidden node, 0 for none
 * @param templateId           the template it was last picked from, 0 for
 *                               none
 * @param designVersion        its design version, odd while a publication
 *                               runs
 * @param designLockedBy       the identity holding its design lock, 0 when
 *                               free
 * @param designLockedAt       when the lock was taken or last renewed
 * @param designOpening        the opening of the page builder the lock names,
 *                               null when free
 * @param designDraftedVersion the design version that opening's draft was
 *                               made from
 */
public record NewsletterDesign(long newsletterId,
                               String pageName,
                               long nodeId,
                               long templateId,
                               int designVersion,
                               long designLockedBy,
                               Instant designLockedAt,
                               String designOpening,
                               int designDraftedVersion)
    implements Serializable {

  /**
   * The prefix of the openings under which the Sweep takes a design lock;
   * the opening's statement states it, as {@code 'sweep-%'}
   */
  public static final String SWEEP_OPENING_PREFIX = "sweep-";

  /** The length of an opening, the lock's column's: a UUID's */
  public static final int    OPENING_LENGTH       = 36;

  /**
   * @param  staleBefore a lock taken or renewed before this date is no longer
   *                       in force
   * @return             whether a design lock is in force
   */
  public boolean isLocked(Instant staleBefore) {
    return designLockedBy > 0 && designLockedAt != null && !designLockedAt.isBefore(staleBefore);
  }

  /**
   * @param  staleBefore a lock taken or renewed before this date is no longer
   *                       in force
   * @return             whether the lock in force is the Sweep's, which no
   *                     opening takes over: it is released within the run
   */
  public boolean isLockedBySweep(Instant staleBefore) {
    return isLocked(staleBefore) && designOpening != null && designOpening.startsWith(SWEEP_OPENING_PREFIX);
  }

  /**
   * @return a new opening of the Sweep: its prefix, then 30 hexadecimal
   *         digits of a random UUID, {@value #OPENING_LENGTH} characters as
   *         every opening the lock's column holds
   */
  public static String newSweepOpening() {
    String random = UUID.randomUUID().toString().replace("-", "");
    return SWEEP_OPENING_PREFIX + random.substring(0, OPENING_LENGTH - SWEEP_OPENING_PREFIX.length());
  }

}
