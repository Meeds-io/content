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
package io.meeds.content.block.plugin;

import static io.meeds.content.block.model.ContentBlockField.color;
import static io.meeds.content.block.model.ContentBlockField.enumeration;
import static io.meeds.content.block.model.ContentBlockField.languages;

import java.util.List;

import org.springframework.stereotype.Component;

import io.meeds.content.block.model.ContentBlockSchema;

/**
 * The Language Switcher of a site's top bar: the languages the site offers, in
 * the order they are listed, and how the switcher shows them. Its languages
 * become the site's own while its window is in the published site layout.
 */
@Component
public class LanguageSwitcherBlockTypePlugin implements ContentBlockTypePlugin {

  public static final String              TYPE          = "language-switcher";

  public static final String              LANGUAGES     = "languages";

  /** The most languages a switcher lists */
  public static final int                 MAX_LANGUAGES = 50;

  private static final ContentBlockSchema SCHEMA        = new ContentBlockSchema(TYPE,
                                                                                 List.of(languages(LANGUAGES, MAX_LANGUAGES),
                                                                                         enumeration("display", "dropdown", "inline"),
                                                                                         enumeration("label", "code", "name"),
                                                                                         enumeration("shape", "text", "circle"),
                                                                                         color("backgroundColor"),
                                                                                         color("selectedColor")));

  @Override
  public String getType() {
    return TYPE;
  }

  @Override
  public ContentBlockSchema getSchema() {
    return SCHEMA;
  }

}
