/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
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
package io.meeds.content.activitylist.model;

/**
 * Answers, for the user recipients of a newsletter, whether all of them are
 * members of a space: an item of that space is listed in the newsletter only
 * then. The newsletter module supplies it from its audience entries.
 */
@FunctionalInterface
public interface RecipientsAccess {

  /**
   * @param  spaceId the technical id of a space
   * @return         true when no user recipient is outside that space
   */
  boolean noUserRecipientOutside(long spaceId);

}
