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

import java.util.Map;

import io.meeds.content.block.model.ContentBlock;

/**
 * A block type that rules the site whose layout holds it: its settings are also
 * written in a property of the site, while its window is in the published
 * layout. Of two blocks of the type in a layout, the first one rules.
 */
public interface SiteBlockTypePlugin extends ContentBlockTypePlugin {

  /**
   * @return the name of the site property, one that
   *         LayoutService#updateSiteProperty accepts
   */
  String getSiteProperty();

  /**
   * @return the content id of the application, such as content/LanguageSwitcher,
   *         which tells its window before its first render created its block
   */
  String getContentId();

  /**
   * @param  block    the block, null for a window whose block isn't created yet
   * @param  settings its settings, null without any
   * @return          the value of the site property, null when the block gives
   *                  the site none
   */
  String toSiteProperty(ContentBlock block, Map<String, Object> settings);

  /**
   * @return true when a block whose settings were never saved keeps the
   *         property its site already has, false when it replaces it by what
   *         a block without settings gives
   */
  default boolean isSitePropertyKept() {
    return false;
  }

}
