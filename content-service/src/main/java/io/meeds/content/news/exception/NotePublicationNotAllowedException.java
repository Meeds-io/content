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
package io.meeds.content.news.exception;

/**
 * An existing note is published in its own space, by a user who can open and
 * edit it. A note that is already an article keeps the calls of an article, and
 * a schedule that names no note is refused. Thrown when this isn't met. The
 * answer is a 403 in this case.
 */
public class NotePublicationNotAllowedException extends IllegalAccessException {

  private static final long serialVersionUID = 4821905377162094813L;

  public NotePublicationNotAllowedException(String message) {
    super(message);
  }

}
