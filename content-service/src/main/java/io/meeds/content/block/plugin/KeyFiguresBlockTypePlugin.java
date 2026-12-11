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

import static io.meeds.content.block.model.ContentBlockField.bool;
import static io.meeds.content.block.model.ContentBlockField.color;
import static io.meeds.content.block.model.ContentBlockField.enumeration;
import static io.meeds.content.block.model.ContentBlockField.icon;
import static io.meeds.content.block.model.ContentBlockField.image;
import static io.meeds.content.block.model.ContentBlockField.integer;
import static io.meeds.content.block.model.ContentBlockField.list;
import static io.meeds.content.block.model.ContentBlockField.text;

import java.util.List;

import org.springframework.stereotype.Component;

import io.meeds.content.block.model.ContentBlockSchema;

/**
 * The Key Figures: numbers that can count up when they enter the screen, each
 * with a unit, a label and an optional icon
 */
@Component
public class KeyFiguresBlockTypePlugin implements ContentBlockTypePlugin {

  public static final String              TYPE             = "key-figures";

  public static final int                 MAX_FIGURES      = 12;

  /** The largest number a figure shows: nine digits */
  public static final int                 MAX_NUMBER       = 999_999_999;

  public static final int                 MAX_UNIT_LENGTH  = 20;

  public static final int                 MAX_LABEL_LENGTH = 100;

  private static final ContentBlockSchema SCHEMA           =
                                                 new ContentBlockSchema(TYPE,
                                                                        List.of(integer("figuresPerRow", 2, 4),
                                                                                color("numberColor"),
                                                                                bool("countUp"),
                                                                                list("figures",
                                                                                     MAX_FIGURES,
                                                                                     // Digits only, so that it can count up
                                                                                     integer("number", 0, MAX_NUMBER),
                                                                                     text("unit", MAX_UNIT_LENGTH),
                                                                                     text("label", MAX_LABEL_LENGTH),
                                                                                     enumeration("icon", "none", "icon"),
                                                                                     // An icon of the library, or an uploaded image shown first
                                                                                     icon("iconName"),
                                                                                     image("iconImage"))));

  @Override
  public String getType() {
    return TYPE;
  }

  @Override
  public ContentBlockSchema getSchema() {
    return SCHEMA;
  }

}
