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

import java.util.Collection;

import io.meeds.content.newsletter.constant.NewsletterAudienceKind;

/**
 * What decides the sent campaigns one user reads, read now
 *
 * @param administrator   whether they are a platform administrator
 * @param managedSpaceIds the spaces they manage, among those that manage a
 *                          newsletter
 * @param publicManagerId their identity id when they administer a space, else 0
 * @param kinds           the audiences that admit them whatever their groups
 * @param groupIds        their groups
 * @param spaceIds        the spaces they are a member of
 * @param everySpace      whether they open the contents of every space
 */
public record NewsletterReader(boolean administrator,
                               Collection<Long> managedSpaceIds,
                               long publicManagerId,
                               Collection<NewsletterAudienceKind> kinds,
                               Collection<String> groupIds,
                               Collection<Long> spaceIds,
                               boolean everySpace) {
}
