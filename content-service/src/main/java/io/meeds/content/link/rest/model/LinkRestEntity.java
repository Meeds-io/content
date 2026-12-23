/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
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
package io.meeds.content.link.rest.model;

import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Data
public class LinkRestEntity {

  private long                id;

  private Map<String, String> name;

  private Map<String, String> description;

  private String              url;

  private String              icon;

  private boolean             sameTab;

  private int                 order;

  private String              iconUrl;

  private long                iconFileId;

  private String              iconUploadId;

  /**
   * True when the link leads to a page that doesn't exist on this instance,
   * typically a page of an add-on that isn't installed. Computed on read,
   * never stored.
   */
  private boolean             unavailable;

  private String              color;

  public LinkRestEntity(long id, // NOSONAR
                        Map<String, String> name,
                        Map<String, String> description,
                        String url,
                        String icon,
                        boolean sameTab,
                        int order,
                        String iconUrl,
                        long iconFileId,
                        String iconUploadId) {
    this(id, name, description, url, icon, sameTab, order, iconUrl, iconFileId, iconUploadId, false, null);
  }

}
