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
import static io.meeds.content.block.model.ContentBlockField.list;
import static io.meeds.content.block.model.ContentBlockField.reference;
import static io.meeds.content.block.model.ContentBlockField.text;

import java.util.List;

import org.springframework.stereotype.Component;

import io.meeds.content.block.model.ContentBlockSchema;

/**
 * The Comparison Table: features compared across up to four columns, each
 * value a check, a cross or a short text. The rows are one ordered list of
 * group titles and features, a feature belonging to the group title above
 * it. A cell names its row and its column: one that names a deleted row or
 * column is refused.
 */
@Component
public class ComparisonTableBlockTypePlugin implements ContentBlockTypePlugin {

  public static final String              TYPE                   = "comparison-table";

  public static final int                 MAX_COLUMNS            = 4;

  /** The group titles and the features together */
  public static final int                 MAX_ROWS               = 100;

  public static final int                 MAX_COLUMN_NAME_LENGTH = 100;

  public static final int                 MAX_ROW_LABEL_LENGTH   = 200;

  public static final int                 MAX_CELL_TEXT_LENGTH   = 50;

  private static final ContentBlockSchema SCHEMA                 =
                                                 new ContentBlockSchema(TYPE,
                                                                        List.of(list("columns",
                                                                                     MAX_COLUMNS,
                                                                                     text("name", MAX_COLUMN_NAME_LENGTH),
                                                                                     color("color")),
                                                                                list("rows",
                                                                                     MAX_ROWS,
                                                                                     enumeration("kind", "group", "row"),
                                                                                     text("label", MAX_ROW_LABEL_LENGTH)),
                                                                                list("cells",
                                                                                     MAX_ROWS * MAX_COLUMNS,
                                                                                     reference("row", "rows"),
                                                                                     reference("column", "columns"),
                                                                                     enumeration("type",
                                                                                                 "check",
                                                                                                 "cross",
                                                                                                 "text"),
                                                                                     text("text", MAX_CELL_TEXT_LENGTH)),
                                                                                color("checkColor"),
                                                                                color("crossColor"),
                                                                                bool("stickyHeader")));

  @Override
  public String getType() {
    return TYPE;
  }

  @Override
  public ContentBlockSchema getSchema() {
    return SCHEMA;
  }

}
