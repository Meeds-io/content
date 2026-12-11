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
import static io.meeds.content.block.model.ContentBlockField.enumeration;
import static io.meeds.content.block.model.ContentBlockField.icon;
import static io.meeds.content.block.model.ContentBlockField.image;
import static io.meeds.content.block.model.ContentBlockField.integer;
import static io.meeds.content.block.model.ContentBlockField.list;
import static io.meeds.content.block.model.ContentBlockField.reference;
import static io.meeds.content.block.model.ContentBlockField.text;
import static io.meeds.content.block.model.ContentBlockField.url;

import java.util.List;

import org.springframework.stereotype.Component;

import io.meeds.content.block.model.ContentBlockSchema;

/**
 * The Resource List: links to resources shown as cards, each with an image, a
 * category, a title and a summary, that a visitor searches, filters by
 * category and reads page by page
 */
@Component
public class ResourceListBlockTypePlugin implements ContentBlockTypePlugin {

  public static final String              TYPE                   = "resource-list";

  public static final int                 MAX_CATEGORIES         = 20;

  public static final int                 MAX_RESOURCES          = 100;

  public static final int                 MAX_RESOURCES_PER_PAGE = 24;

  private static final ContentBlockSchema SCHEMA                 =
                                                 new ContentBlockSchema(TYPE,
                                                                        List.of(integer("cardsPerRow", 2, 4),
                                                                                bool("showSearch"),
                                                                                bool("showFilters"),
                                                                                enumeration("filterStyle", "tabs", "pills"),
                                                                                bool("showImage"),
                                                                                bool("showCategory"),
                                                                                bool("showSummary"),
                                                                                integer("resourcesPerPage",
                                                                                        1,
                                                                                        MAX_RESOURCES_PER_PAGE),
                                                                                enumeration("pagination", "pages", "loadMore"),
                                                                                text("loadMoreLabel", 50),
                                                                                list("categories",
                                                                                     MAX_CATEGORIES,
                                                                                     text("name", 100)),
                                                                                list("resources",
                                                                                     MAX_RESOURCES,
                                                                                     image("image"),
                                                                                     icon("imageIcon"),
                                                                                     reference("category", "categories"),
                                                                                     text("title", 150),
                                                                                     text("summary", 300),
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
