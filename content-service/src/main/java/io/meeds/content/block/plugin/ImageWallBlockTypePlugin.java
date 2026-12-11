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
import static io.meeds.content.block.model.ContentBlockField.image;
import static io.meeds.content.block.model.ContentBlockField.integer;
import static io.meeds.content.block.model.ContentBlockField.list;
import static io.meeds.content.block.model.ContentBlockField.text;
import static io.meeds.content.block.model.ContentBlockField.url;

import java.util.List;

import org.springframework.stereotype.Component;

import io.meeds.content.block.model.ContentBlockSchema;

/**
 * The Image Wall: images shown in a grid or a scrolling band, each with an
 * optional title over it and a link
 */
@Component
public class ImageWallBlockTypePlugin implements ContentBlockTypePlugin {

  public static final String              TYPE             = "image-wall";

  public static final int                 MAX_IMAGES       = 48;

  public static final int                 MAX_TITLE_LENGTH = 100;

  private static final ContentBlockSchema SCHEMA           =
                                                 new ContentBlockSchema(TYPE,
                                                                        List.of(enumeration("display", "grid", "band"),
                                                                                integer("imagesPerRow", 3, 8),
                                                                                enumeration("boxSize", "s", "m", "l"),
                                                                                enumeration("imageFit", "contain", "cover"),
                                                                                bool("greyscale"),
                                                                                list("images",
                                                                                     MAX_IMAGES,
                                                                                     image("image"),
                                                                                     text("title", MAX_TITLE_LENGTH),
                                                                                     enumeration("titleVertical",
                                                                                                 "top",
                                                                                                 "middle",
                                                                                                 "bottom"),
                                                                                     enumeration("titleHorizontal",
                                                                                                 "left",
                                                                                                 "center",
                                                                                                 "right"),
                                                                                     color("titleColor"),
                                                                                     color("titleBackground"),
                                                                                     url("url"),
                                                                                     bool("sameTab"))));

  @Override
  public String getType() {
    return TYPE;
  }

  @Override
  public ContentBlockSchema getSchema() {
    return SCHEMA;
  }

}
