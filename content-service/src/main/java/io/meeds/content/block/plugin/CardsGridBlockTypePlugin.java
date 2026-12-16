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
 * The Cards Grid: cards with an image, texts and a link, shown in a grid or a
 * carousel
 */
@Component
public class CardsGridBlockTypePlugin implements ContentBlockTypePlugin {

  public static final String              TYPE      = "cards-grid";

  public static final int                 MAX_CARDS = 24;

  private static final ContentBlockSchema SCHEMA    =
                                                 new ContentBlockSchema(TYPE,
                                                                        List.of(enumeration("display", "grid", "carousel"),
                                                                                integer("cardsPerRow", 2, 4),
                                                                                enumeration("imageFit", "cover", "contain"),
                                                                                // Accepted for the blocks stored with it: no setting offers it and nothing reads it
                                                                                color("labelColor"),
                                                                                enumeration("clickable", "card", "button"),
                                                                                bool("shadow"),
                                                                                object("radius",
                                                                                       integer("topLeft", 0, 100),
                                                                                       integer("topRight", 0, 100),
                                                                                       integer("bottomRight", 0, 100),
                                                                                       integer("bottomLeft", 0, 100)),
                                                                                list("cards",
                                                                                     MAX_CARDS,
                                                                                     image("image"),
                                                                                     icon("imageIcon"),
                                                                                     // An icon of the library, or an uploaded image shown first
                                                                                     icon("badgeIcon"),
                                                                                     image("badgeImage"),
                                                                                     color("accentColor"),
                                                                                     text("topic", 100),
                                                                                     text("name", 150),
                                                                                     text("subtitle", 300),
                                                                                     url("url"),
                                                                                     bool("sameTab"),
                                                                                     text("buttonLabel", 50))));

  @Override
  public String getType() {
    return TYPE;
  }

  @Override
  public ContentBlockSchema getSchema() {
    return SCHEMA;
  }

}
