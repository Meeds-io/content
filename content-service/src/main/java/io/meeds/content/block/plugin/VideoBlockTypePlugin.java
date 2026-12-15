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

import static io.meeds.content.block.model.ContentBlockField.enumeration;
import static io.meeds.content.block.model.ContentBlockField.fileLink;
import static io.meeds.content.block.model.ContentBlockField.image;
import static io.meeds.content.block.model.ContentBlockField.url;
import static io.meeds.content.block.model.ContentBlockField.video;

import java.util.List;

import org.springframework.stereotype.Component;

import io.meeds.content.block.model.ContentBlockSchema;

/**
 * The Video: a video read from an address, chosen in the documents or
 * uploaded, shown under an optional cover image in one of four formats
 */
@Component
public class VideoBlockTypePlugin implements ContentBlockTypePlugin {

  public static final String              TYPE   = "video";

  /**
   * The service a video of the documents is read from, under the REST
   * context: it serves a document to those who may read it
   */
  public static final String              DOCUMENT_SERVICE = "v1/documents/content";

  private static final ContentBlockSchema SCHEMA =
                                                 new ContentBlockSchema(TYPE,
                                                                        List.of(enumeration("source", "url", "documents", "upload"),
                                                                                // A video of another site: a path of
                                                                                // this one is no video
                                                                                url("url", "http", "https"),
                                                                                // The uploaded video is kept under the name of the type
                                                                                video(TYPE),
                                                                                // The video of the documents: the
                                                                                // application that holds them serves
                                                                                // it to those who may read it
                                                                                fileLink("document", DOCUMENT_SERVICE),
                                                                                image("cover"),
                                                                                enumeration("format",
                                                                                            "16:9",
                                                                                            "4:3",
                                                                                            "1:1",
                                                                                            "9:16")));

  @Override
  public String getType() {
    return TYPE;
  }

  @Override
  public ContentBlockSchema getSchema() {
    return SCHEMA;
  }

}
