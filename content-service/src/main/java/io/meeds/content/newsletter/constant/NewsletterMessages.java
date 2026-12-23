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
package io.meeds.content.newsletter.constant;

/**
 * The message codes a refused save answers: the client shows each through its
 * label.
 */
public final class NewsletterMessages {

  public static final String INVALID_NAME          = "newsletter.invalidName";

  public static final String INVALID_EMAIL_SUBJECT = "newsletter.invalidEmailSubject";

  public static final String INVALID_AUDIENCE      = "newsletter.invalidAudience";

  public static final String INVALID_EMAIL_ADDRESS = "newsletter.invalidEmailAddress";

  /** The template is unknown, disabled or not offered for newsletters. */
  public static final String INVALID_TEMPLATE      = "newsletter.invalidTemplate";

  /** A window of the design holds a value its application does not accept. */
  public static final String INVALID_DESIGN        = "newsletter.invalidDesign";

  /** No address made from the name could be given to the newsletter. */
  public static final String ADDRESS_NOT_AVAILABLE = "newsletter.addressNotAvailable";

  private NewsletterMessages() {
    // Constants class
  }

}
