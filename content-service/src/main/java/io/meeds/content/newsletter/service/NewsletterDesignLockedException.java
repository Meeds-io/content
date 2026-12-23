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
package io.meeds.content.newsletter.service;

import lombok.Getter;

/**
 * Another manager is editing the newsletter's design: their design lock is in
 * force, and the request did not confirm taking it over.
 */
public class NewsletterDesignLockedException extends NewsletterDesignConflictException {

  private static final long serialVersionUID = 1L;

  /** The full name of the manager holding the lock, null when unknown */
  @Getter
  private final String      holderName;

  /** The opening the lock names: a take-over is confirmed for it alone */
  @Getter
  private final String      holderOpening;

  public NewsletterDesignLockedException(String message, String holderName, String holderOpening) {
    super(message);
    this.holderName = holderName;
    this.holderOpening = holderOpening;
  }

}
