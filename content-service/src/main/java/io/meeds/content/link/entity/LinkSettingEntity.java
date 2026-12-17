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
package io.meeds.content.link.entity;

import java.io.Serializable;
import java.time.Instant;
import java.util.Set;

import io.meeds.content.link.constant.LinkAlignType;
import io.meeds.content.link.constant.LinkDisplayType;
import io.meeds.content.link.constant.LinkHoverEffect;
import io.meeds.content.link.constant.LinkNamePosition;
import io.meeds.content.link.utils.LinkStyleUtils;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import io.meeds.common.persistence.PortableSequence;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity(name = "SocLinkSetting")
@Table(name = "SOC_LINK_SETTINGS")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LinkSettingEntity implements Serializable {

  private static final long serialVersionUID = -3658613044697163309L;

  @Id
  @PortableSequence(name = "SEQ_SOC_LINK_SETTINGS_ID")
  @Column(name = "LINK_SETTING_ID")
  private Long              id;

  @Column(name = "NAME", unique = true, nullable = false)
  private String            name;

  @Column(name = "PAGE_REFERENCE")
  private String            pageReference;

  @Column(name = "SPACE_ID")
  private long              spaceId;

  @Enumerated(EnumType.ORDINAL)
  @Column(name = "TYPE", nullable = false)
  private LinkDisplayType   type;

  @Enumerated(EnumType.ORDINAL)
  @Column(name = "V_ALIGN")
  private LinkAlignType     vAlign;

  @Enumerated(EnumType.ORDINAL)
  @Column(name = "H_ALIGN")
  private LinkAlignType     hAlign;

  /**
   * @deprecated use iconSize instead
   */
  @Deprecated(since = "7.0")
  @Column(name = "LARGE_ICON")
  private boolean           largeIcon;

  @Column(name = "ICON_SIZE")
  private int               iconSize;

  @Column(name = "SHOW_NAME")
  private boolean           showName;

  @Column(name = "SHOW_ICON")
  private boolean           showIcon;

  @Column(name = "SHOW_DESCRIPTION")
  private boolean           showDescription;

  @Column(name = "SEE_MORE_URL")
  private String            seeMore;

  @Column(name = "LAST_MODIFIED")
  private Instant           lastModified;

  @Column(name = "ALLOW_HIDE")
  private boolean           allowHide;

  @Column(name = "COMPACT_CARDS")
  private boolean           compact      = false;

  @Column(name = "RADIUS")
  private String            radius       = LinkStyleUtils.DEFAULT_RADIUS;

  @Column(name = "TRANSPARENT_ITEMS")
  private boolean           transparent  = false;

  @Column(name = "ITEM_BORDER")
  private boolean           border       = false;

  @Column(name = "HOVER_ANIMATION")
  private boolean           hoverAnimation = false;

  @Enumerated(EnumType.ORDINAL)
  @Column(name = "HOVER_EFFECT")
  private LinkHoverEffect   hoverEffect  = LinkHoverEffect.LIFT;

  @Column(name = "OUTLINED")
  private boolean           outlined     = true;

  @Column(name = "LINK_COLORS")
  private boolean           linkColors   = false;

  @Column(name = "COLOR")
  private String            color;

  @Enumerated(EnumType.ORDINAL)
  @Column(name = "NAME_POSITION")
  private LinkNamePosition  namePosition = LinkNamePosition.INSIDE;

  @lombok.EqualsAndHashCode.Exclude
  @lombok.ToString.Exclude
  @OneToMany(mappedBy = "setting", fetch = FetchType.LAZY)
  private Set<LinkEntity>   links;

}
