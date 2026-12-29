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
import static io.meeds.content.block.model.ContentBlockField.object;
import static io.meeds.content.block.model.ContentBlockField.text;
import static io.meeds.content.block.model.ContentBlockField.url;

import java.util.List;

import org.springframework.stereotype.Component;

import io.meeds.content.block.model.ContentBlockSchema;

/**
 * The Feature List: rows with an icon, a title, a description and a link,
 * shown as a list, or as a stack of rows labelled by their title with chips
 * on a background of their own
 */
@Component
public class FeatureListBlockTypePlugin implements ContentBlockTypePlugin {

  public static final String              TYPE                   = "feature-list";

  public static final int                 MAX_ITEMS              = 20;

  public static final int                 MAX_CHIPS              = 6;

  public static final int                 MAX_TITLE_LENGTH       = 100;

  public static final int                 MAX_DESCRIPTION_LENGTH = 300;

  public static final int                 MAX_LINK_LABEL_LENGTH  = 50;

  public static final int                 MAX_CHIP_LENGTH        = 40;

  private static final ContentBlockSchema SCHEMA                 =
                                                 new ContentBlockSchema(TYPE,
                                                                        List.of(enumeration("display", "list", "stack"),
                                                                                bool("dividers"),
                                                                                color("iconBackground"),
                                                                                color("hoverColor"),
                                                                                list("items",
                                                                                     MAX_ITEMS,
                                                                                     enumeration("icon", "none", "icon"),
                                                                                     // An icon of the library, or an uploaded image shown first
                                                                                     icon("iconName"),
                                                                                     image("iconImage"),
                                                                                     text("title", MAX_TITLE_LENGTH),
                                                                                     text("description", MAX_DESCRIPTION_LENGTH),
                                                                                     text("linkLabel", MAX_LINK_LABEL_LENGTH),
                                                                                     url("url"),
                                                                                     bool("sameTab"),
                                                                                     // Shown by the stack display only
                                                                                     list("chips", MAX_CHIPS, text("label", MAX_CHIP_LENGTH)),
                                                                                     object("background",
                                                                                            enumeration("type",
                                                                                                        "color",
                                                                                                        "linear",
                                                                                                        "radial",
                                                                                                        "angular"),
                                                                                            color("color"),
                                                                                            color("from"),
                                                                                            color("to"),
                                                                                            integer("angle", 0, 360),
                                                                                            enumeration("center",
                                                                                                        "center",
                                                                                                        "top",
                                                                                                        "bottom"),
                                                                                            integer("startAngle", 0, 360)))));

  @Override
  public String getType() {
    return TYPE;
  }

  @Override
  public ContentBlockSchema getSchema() {
    return SCHEMA;
  }

}
