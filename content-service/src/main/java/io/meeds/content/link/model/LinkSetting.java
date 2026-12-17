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
package io.meeds.content.link.model;

import java.io.Serializable;
import java.util.Map;

import io.meeds.content.link.constant.LinkAlignType;
import io.meeds.content.link.constant.LinkDisplayType;
import io.meeds.content.link.constant.LinkHoverEffect;
import io.meeds.content.link.constant.LinkNamePosition;
import io.meeds.content.link.constant.LinkStyle;
import io.meeds.content.link.utils.LinkStyleUtils;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Data
public class LinkSetting implements Serializable, Cloneable {

  private static final long   serialVersionUID = 179594883916426378L;

  private long                id;

  private String              name;

  private String              pageReference;

  private long                spaceId;

  private Map<String, String> header;

  private LinkDisplayType     type;

  private LinkAlignType       vAlign;

  private LinkAlignType       hAlign;

  /**
   * @deprecated use iconSize instead
   */
  @Deprecated(since = "7.0")
  private boolean             largeIcon        = false;

  private int                 iconSize         = 0;

  private boolean             showName         = false;

  private boolean             showIcon         = true;

  private boolean             showDescription  = false;

  private String              seeMore;

  private long                lastModified;

  /**
   * Whether each user may hide the links application from the page for
   * themselves
   */
  private boolean             allowHide        = false;

  /** False for a list made before the looks: its cards keep their size, and its links with no color the page's own */
  private boolean             compact          = false;

  /**
   * The corners of the cards in pixels: one radius, or the four joined by
   * '-', top left first then clockwise
   */
  private String              radius           = LinkStyleUtils.DEFAULT_RADIUS;

  /** How each card, each link of a row or each icon of a column is drawn, null in data stored before the styles */
  private LinkStyle           style;

  /** A light ring around each filled card */
  private boolean             border           = false;

  /** How a card or a link of a row moves under the mouse or the keyboard focus */
  private LinkHoverEffect     hoverEffect      = LinkHoverEffect.NONE;

  /** Whether the links' own colors are used */
  private boolean             linkColors       = false;

  /** The color of the links, or of those without their own, #RRGGBB or #RRGGBBAA, null for the branding's primary one */
  private String              color;

  private LinkNamePosition    namePosition     = LinkNamePosition.INSIDE;

  /** Whether the cards or the links of a row stay on one line, which scrolls */
  private boolean             listInRow        = true;

  @Override
  public LinkSetting clone() { // NOSONAR
    return new LinkSetting(id,
                           name,
                           pageReference,
                           spaceId,
                           header,
                           type,
                           vAlign,
                           hAlign,
                           largeIcon,
                           iconSize,
                           showName,
                           showIcon,
                           showDescription,
                           seeMore,
                           lastModified,
                           allowHide,
                           compact,
                           radius,
                           style,
                           border,
                           hoverEffect,
                           linkColors,
                           color,
                           namePosition,
                           listInRow);
  }

}
