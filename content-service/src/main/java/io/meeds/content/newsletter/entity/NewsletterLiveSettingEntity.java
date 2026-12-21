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
package io.meeds.content.newsletter.entity;

import java.io.Serializable;

import io.meeds.common.persistence.PortableSequence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A setting a window of a newsletter's live page names: such a setting
 * changes only inside the module's own writes.
 */
@Entity(name = "NewsletterLiveSetting")
@Table(name = "NEWSLETTER_LIVE_SETTINGS")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NewsletterLiveSettingEntity implements Serializable {

  private static final long serialVersionUID = 1L;

  @Id
  @PortableSequence(name = "SEQ_NEWSLETTER_LIVE_SETTINGS_ID")
  @Column(name = "ID")
  private Long              id;

  @Column(name = "NEWSLETTER_ID", nullable = false)
  private Long              newsletterId;

  @Column(name = "SETTING_TYPE", nullable = false)
  private String            settingType;

  @Column(name = "SETTING_NAME", nullable = false)
  private String            settingName;

}
