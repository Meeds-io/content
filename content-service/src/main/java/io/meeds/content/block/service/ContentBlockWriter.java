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

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import io.meeds.common.ContainerTransactional;
import io.meeds.content.block.model.ContentBlock;
import io.meeds.content.block.storage.ContentBlockStorage;

/**
 * Writes a block in one transaction. It is a bean of its own so that
 * {@link ContentBlockService#saveBlock} evicts the cache and tells the
 * listeners once the transaction has been committed.
 */
@Service
public class ContentBlockWriter {

  @Autowired
  private ContentBlockStorage contentBlockStorage;

  /**
   * @param  name     the block name
   * @param  settings the validated settings, as a JSON text
   * @return          the saved block, null when no block has this name
   */
  @ContainerTransactional(atomic = true)
  public ContentBlock write(String name, String settings) {
    return writeBlock(name, settings);
  }

  ContentBlock writeBlock(String name, String settings) {
    return contentBlockStorage.saveSettings(name, settings);
  }

}
