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
 * What an email may show for one link to a content of the platform: its title
 * at one address or the other, or the mark
 *
 * @param objectType    the content's type
 * @param objectId      its id
 * @param mark          the mark of a restricted content
 * @param title         the content's title, null when no version shows it
 * @param usersAddress  where it opens for a user, null when they get the mark
 * @param publicAddress where it opens with no sign-in, null when an address
 *                        gets the mark
 */
public record NewsletterContentLinkVersions(String objectType,
                                            String objectId,
                                            String mark,
                                            String title,
                                            String usersAddress,
                                            String publicAddress) {

  public NewsletterContentLink toUsersLink() {
    return usersAddress == null ? toMark() : new NewsletterContentLink(title, usersAddress);
  }

  public NewsletterContentLink toPublicLink() {
    return publicAddress == null ? toMark() : new NewsletterContentLink(title, publicAddress);
  }

  public NewsletterContentLink toMark() {
    return new NewsletterContentLink(mark, null);
  }

}
