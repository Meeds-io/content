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
import static io.meeds.content.block.model.ContentBlockField.fileLink;
import static io.meeds.content.block.model.ContentBlockField.icon;
import static io.meeds.content.block.model.ContentBlockField.image;
import static io.meeds.content.block.model.ContentBlockField.integer;
import static io.meeds.content.block.model.ContentBlockField.object;
import static io.meeds.content.block.model.ContentBlockField.text;
import static io.meeds.content.block.model.ContentBlockField.url;
import static io.meeds.content.block.model.ContentBlockField.video;

import java.util.List;

import org.springframework.stereotype.Component;

import io.meeds.content.block.model.ContentBlockSchema;
import io.meeds.content.block.util.ContentBlockSettingsUtils;

@Component
public class ButtonBlockTypePlugin implements ContentBlockTypePlugin {

  public static final String              TYPE   = "button";

  private static final ContentBlockSchema SCHEMA =
                                                 new ContentBlockSchema(TYPE,
                                                                        List.of(text("label", 100),
                                                                                enumeration("action", "link", "video"),
                                                                                url("url"),
                                                                                bool("sameTab"),
                                                                                // The video a press plays in a popup:
                                                                                // the sources of the Video app, under
                                                                                // its rules
                                                                                object("video",
                                                                                       enumeration("source",
                                                                                                   "url",
                                                                                                   "documents",
                                                                                                   "upload"),
                                                                                       url("url", "http", "https"),
                                                                                       video("video"),
                                                                                       fileLink("document",
                                                                                                VideoBlockTypePlugin.DOCUMENT_SERVICE)),
                                                                                enumeration("style",
                                                                                            "primary",
                                                                                            "secondary",
                                                                                            "outline",
                                                                                            "text"),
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
                                                                                       integer("startAngle", 0, 360)),
                                                                                color("textColor"),
                                                                                object("radius",
                                                                                       integer("topLeft", 0, 100),
                                                                                       integer("topRight", 0, 100),
                                                                                       integer("bottomRight", 0, 100),
                                                                                       integer("bottomLeft", 0, 100)),
                                                                                object("icon",
                                                                                       enumeration("position",
                                                                                                   "none",
                                                                                                   "before",
                                                                                                   "after"),
                                                                                       icon("name"),
                                                                                       // An uploaded image, shown instead of the
                                                                                       // icon of the library
                                                                                       image("image"),
                                                                                       text("imageAltText",
                                                                                            ContentBlockSettingsUtils.MAX_ALT_TEXT_LENGTH),
                                                                                       integer("size", 8, 96)),
                                                                                enumeration("alignment",
                                                                                            "left",
                                                                                            "center",
                                                                                            "right")));

  @Override
  public String getType() {
    return TYPE;
  }

  @Override
  public ContentBlockSchema getSchema() {
    return SCHEMA;
  }

}
