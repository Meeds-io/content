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

import static io.meeds.content.block.model.ContentBlockField.anchor;
import static io.meeds.content.block.model.ContentBlockField.bool;
import static io.meeds.content.block.model.ContentBlockField.color;
import static io.meeds.content.block.model.ContentBlockField.list;
import static io.meeds.content.block.model.ContentBlockField.reference;
import static io.meeds.content.block.model.ContentBlockField.richText;
import static io.meeds.content.block.model.ContentBlockField.text;

import java.util.List;

import org.springframework.stereotype.Component;

import io.meeds.content.block.model.ContentBlockSchema;

/**
 * The Accordion: headings that open to show their answer, optionally grouped,
 * each one reachable by its anchor
 */
@Component
public class AccordionBlockTypePlugin implements ContentBlockTypePlugin {

  public static final String              TYPE              = "accordion";

  public static final int                 MAX_GROUPS        = 20;

  public static final int                 MAX_ITEMS         = 100;

  public static final int                 MAX_ANSWER_LENGTH = 20000;

  private static final ContentBlockSchema SCHEMA            =
                                                 new ContentBlockSchema(TYPE,
                                                                        List.of(bool("firstItemOpen"),
                                                                                bool("oneOpenAtATime"),
                                                                                color("openItemColor"),
                                                                                list("groups", MAX_GROUPS, text("name", 150)),
                                                                                list("items",
                                                                                     MAX_ITEMS,
                                                                                     reference("group", "groups"),
                                                                                     text("heading", 300),
                                                                                     richText("answer", MAX_ANSWER_LENGTH),
                                                                                     anchor("anchor"))));

  @Override
  public String getType() {
    return TYPE;
  }

  @Override
  public ContentBlockSchema getSchema() {
    return SCHEMA;
  }

}
