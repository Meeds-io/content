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
package io.meeds.content.block.model;

import java.util.List;

import io.meeds.content.block.constant.ContentBlockFieldType;

/**
 * One key a block type accepts in its settings. {@code min} and
 * {@code max} bound an integer, {@code max} alone bounds a text length or the
 * number of items of a list.
 */
public record ContentBlockField(String name,
                                ContentBlockFieldType type,
                                List<String> values,
                                int min,
                                int max,
                                List<ContentBlockField> fields) {

  public static ContentBlockField text(String name, int maxLength) {
    return new ContentBlockField(name, ContentBlockFieldType.TEXT, List.of(), 0, maxLength, List.of());
  }

  public static ContentBlockField richText(String name, int maxLength) {
    return new ContentBlockField(name, ContentBlockFieldType.RICH_TEXT, List.of(), 0, maxLength, List.of());
  }

  public static ContentBlockField enumeration(String name, String... values) {
    return new ContentBlockField(name, ContentBlockFieldType.ENUM, List.of(values), 0, 0, List.of());
  }

  /**
   * @param  name     the key
   * @param  maxItems the most languages the list holds
   * @return          the field of an ordered list of distinct language names
   */
  public static ContentBlockField languages(String name, int maxItems) {
    return new ContentBlockField(name, ContentBlockFieldType.LANGUAGES, List.of(), 0, maxItems, List.of());
  }

  public static ContentBlockField bool(String name) {
    return new ContentBlockField(name, ContentBlockFieldType.BOOLEAN, List.of(), 0, 0, List.of());
  }

  public static ContentBlockField integer(String name, int min, int max) {
    return new ContentBlockField(name, ContentBlockFieldType.INTEGER, List.of(), min, max, List.of());
  }

  public static ContentBlockField color(String name) {
    return new ContentBlockField(name, ContentBlockFieldType.COLOR, List.of(), 0, 0, List.of());
  }

  public static ContentBlockField url(String name) {
    return new ContentBlockField(name, ContentBlockFieldType.URL, List.of(), 0, 0, List.of());
  }

  /**
   * @param  name    the key
   * @param  schemes the only schemes the address may have: an address
   *                   without one of them, a path of the site and an anchor
   *                   included, is refused
   * @return         the field
   */
  public static ContentBlockField url(String name, String... schemes) {
    return new ContentBlockField(name, ContentBlockFieldType.URL, List.of(schemes), 0, 0, List.of());
  }

  public static ContentBlockField icon(String name) {
    return new ContentBlockField(name, ContentBlockFieldType.ICON, List.of(), 0, 0, List.of());
  }

  public static ContentBlockField object(String name, ContentBlockField... fields) {
    return new ContentBlockField(name, ContentBlockFieldType.OBJECT, List.of(), 0, 0, List.of(fields));
  }

  public static ContentBlockField list(String name, int maxItems, ContentBlockField... fields) {
    return new ContentBlockField(name, ContentBlockFieldType.LIST, List.of(), 0, maxItems, List.of(fields));
  }

  public static ContentBlockField image(String name) {
    return new ContentBlockField(name, ContentBlockFieldType.IMAGE, List.of(), 0, 0, List.of());
  }

  public static ContentBlockField video(String name) {
    return new ContentBlockField(name, ContentBlockFieldType.VIDEO, List.of(), 0, 0, List.of());
  }

  /**
   * @param  name     the key
   * @param  services the only REST services the file may be read from, each
   *                    by its path under the REST context, such as
   *                    "v1/documents/content": the file is one identifier
   *                    under one of them
   * @return          the field of a file another application of the platform
   *                  serves under its own access rule: the path it is read
   *                  from and the name it is shown under
   */
  public static ContentBlockField fileLink(String name, String... services) {
    return new ContentBlockField(name, ContentBlockFieldType.FILE_LINK, List.of(services), 0, 0, List.of());
  }

  public static ContentBlockField anchor(String name) {
    return new ContentBlockField(name, ContentBlockFieldType.ANCHOR, List.of(), 0, 0, List.of());
  }

  /**
   * @param  name     the key, in the items of a list
   * @param  listName the list, beside the one holding the key, whose item ids
   *                    the value names
   * @return          the field
   */
  public static ContentBlockField reference(String name, String listName) {
    return new ContentBlockField(name, ContentBlockFieldType.REFERENCE, List.of(listName), 0, 0, List.of());
  }

}
