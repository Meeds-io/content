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
package io.meeds.content.newsletter.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.storage.NewsletterDesignStorage;

/**
 * A newsletter's design: its pages in the module's site and the settings they
 * name.
 */
@Service
public class NewsletterDesignService {

  @Autowired
  private NewsletterDesignStorage newsletterDesignStorage;

  /**
   * @param  newsletterId the newsletter
   * @return              its design, null when it does not exist
   */
  public NewsletterDesign getDesign(long newsletterId) {
    return newsletterDesignStorage.getDesign(newsletterId);
  }

  /**
   * @param  newsletterId a newsletter
   * @param  settingType  a setting's type
   * @param  settingName  a setting's name
   * @return              whether a window of the newsletter's live page names
   *                      that setting
   */
  public boolean isLiveSetting(long newsletterId, String settingType, String settingName) {
    return newsletterDesignStorage.isLiveSetting(newsletterId, settingType, settingName);
  }

}
