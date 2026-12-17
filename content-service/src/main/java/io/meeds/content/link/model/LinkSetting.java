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

  /** Whether the cards follow the size of their icon: false for a list that keeps the larger cards it was made with */
  private boolean             compact          = false;

  /**
   * The corners of the cards in pixels: one radius, or the four joined by
   * '-', top left first then clockwise
   */
  private String              radius           = LinkStyleUtils.DEFAULT_RADIUS;

  /** Cards with no fill and no border */
  private boolean             transparent      = false;

  /** A light ring around each card */
  private boolean             border           = false;

  /** Whether a card or a link of a row moves under the mouse or the keyboard focus */
  private boolean             hoverAnimation   = false;

  /** How it moves, while hoverAnimation is on */
  private LinkHoverEffect     hoverEffect      = LinkHoverEffect.LIFT;

  /** A border around each link of a row */
  private boolean             outlined         = true;

  /** Whether the links' own colors are used */
  private boolean             linkColors       = false;

  /** The color of the cards, or of a Row not outlined, #RRGGBB or #RRGGBBAA, null for the default one */
  private String              color;

  private LinkNamePosition    namePosition     = LinkNamePosition.INSIDE;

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
                           transparent,
                           border,
                           hoverAnimation,
                           hoverEffect,
                           outlined,
                           linkColors,
                           color,
                           namePosition);
  }

}
