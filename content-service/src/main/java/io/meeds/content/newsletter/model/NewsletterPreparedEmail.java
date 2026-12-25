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

/**
 * A campaign or a test composed and not frozen yet
 *
 * @param preparation   the campaign or test
 * @param attempt       the attempt that composed it
 * @param designVersion the design's version it was composed from
 * @param editor        the user its contents were read as
 * @param composition   the email, its pictures not copied yet
 */
public record NewsletterPreparedEmail(NewsletterPreparation preparation,
                                      int attempt,
                                      int designVersion,
                                      String editor,
                                      NewsletterComposition composition) {
}
