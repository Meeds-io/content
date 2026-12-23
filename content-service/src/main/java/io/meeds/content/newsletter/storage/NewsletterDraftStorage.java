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
package io.meeds.content.newsletter.storage;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import org.exoplatform.commons.api.settings.SettingService;
import org.exoplatform.commons.api.settings.SettingValue;
import org.exoplatform.commons.api.settings.data.Context;
import org.exoplatform.commons.api.settings.data.Scope;

import io.meeds.content.newsletter.model.NewsletterDraftWindows;
import io.meeds.social.util.JsonUtils;

/**
 * Keeps, for each newsletter, the draft as its last opening of the page
 * builder made it. One value per newsletter in the platform's settings, as
 * layout keeps a user's co-editing revision: a single draft is in use at a
 * time, the one of the opening the design lock names, and each opening
 * replaces the record.
 */
@Component
public class NewsletterDraftStorage {

  private static final Scope DRAFT_SCOPE = Scope.APPLICATION.id("NewsletterDraft");

  @Autowired
  private SettingService     settingService;

  /**
   * @param newsletterId the newsletter
   * @param draftWindows the draft as its opening made it
   */
  public void saveDraftWindows(long newsletterId, NewsletterDraftWindows draftWindows) {
    settingService.set(Context.GLOBAL, DRAFT_SCOPE, String.valueOf(newsletterId), SettingValue.create(JsonUtils.toJsonString(draftWindows)));
  }

  /**
   * @param  newsletterId the newsletter
   * @return              the draft as its last opening made it, null when
   *                      none is recorded
   */
  public NewsletterDraftWindows getDraftWindows(long newsletterId) {
    SettingValue<?> value = settingService.get(Context.GLOBAL, DRAFT_SCOPE, String.valueOf(newsletterId));
    String json = value == null || value.getValue() == null ? null : value.getValue().toString();
    return StringUtils.isBlank(json) ? null : JsonUtils.fromJsonString(json, NewsletterDraftWindows.class);
  }

  /**
   * @param newsletterId the newsletter
   */
  public void deleteDraftWindows(long newsletterId) {
    settingService.remove(Context.GLOBAL, DRAFT_SCOPE, String.valueOf(newsletterId));
  }

}
