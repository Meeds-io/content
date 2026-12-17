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
package io.meeds.content.block.constant;

/**
 * The kinds of values a block type's schema accepts
 */
public enum ContentBlockFieldType {
  /** A plain text per language */
  TEXT,
  /** An HTML text per language, sanitized each time it is read */
  RICH_TEXT,
  ENUM,
  /**
   * An ordered list of distinct language names, each in its hyphenated form:
   * fr, pt-BR
   */
  LANGUAGES,
  BOOLEAN,
  INTEGER,
  /** A CSS hexadecimal color of 3, 4, 6 or 8 digits */
  COLOR,
  /** A link target limited to the accepted schemes */
  URL,
  /** A font icon class */
  ICON,
  OBJECT,
  /** An ordered list of items, each an object with a server-generated id */
  LIST,
  /**
   * An image attached to the block: the file id of a kept one, or the upload
   * id of a new one, with its alternative text
   */
  IMAGE,
  /**
   * A video attached to the block: the file id of a kept one, or the upload
   * id of a new one
   */
  VIDEO,
  /**
   * A file another application of the platform serves under its own access
   * rule: the path it is read from, one of the services the field lists, and
   * the name it is shown under
   */
  FILE_LINK,
  /**
   * An untranslated name a link targets with {@code #name}, unique among the
   * items of its list
   */
  ANCHOR,
  /**
   * The id of an item of another list of the same object, the list named by
   * the field's only value
   */
  REFERENCE;
}
