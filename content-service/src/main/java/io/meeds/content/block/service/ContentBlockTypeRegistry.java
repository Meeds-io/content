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
package io.meeds.content.block.service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import io.meeds.content.block.model.ContentBlockSchema;
import io.meeds.content.block.plugin.ContentBlockTypePlugin;

/**
 * The block types of the platform, each with the schema its settings are
 * validated against
 */
@Service
public class ContentBlockTypeRegistry {

  private final Map<String, ContentBlockTypePlugin> plugins;

  @Autowired
  public ContentBlockTypeRegistry(List<ContentBlockTypePlugin> plugins) {
    this.plugins = plugins.stream().collect(Collectors.toMap(ContentBlockTypePlugin::getType, Function.identity()));
  }

  /**
   * @return the schema of a type, null when no application declares it
   */
  public ContentBlockSchema getSchema(String type) {
    ContentBlockTypePlugin plugin = type == null ? null : plugins.get(type);
    return plugin == null ? null : plugin.getSchema();
  }

}
