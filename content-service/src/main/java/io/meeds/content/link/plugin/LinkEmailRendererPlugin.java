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
package io.meeds.content.link.plugin;

import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.services.security.Identity;

import io.meeds.content.link.model.Link;
import io.meeds.content.link.model.LinkData;
import io.meeds.content.link.model.LinkSetting;
import io.meeds.content.link.service.LinkService;
import io.meeds.layout.model.EmailRendererSettingContext;
import io.meeds.layout.plugin.EmailRendererPlugin;
import io.meeds.social.util.JsonUtils;

/**
 * Links' answers to the newsletter module: Links keeps its settings in its own
 * storage, under {@link LinkSettingTranslationPlugin#LINK_SETTINGS_OBJECT_TYPE},
 * not as CMS settings.
 */
@Service
@Profile("layout")
public class LinkEmailRendererPlugin implements EmailRendererPlugin {

  public static final String  APPLICATION_KEY      = "content/Links";

  public static final String  DATA_INIT_PREFERENCE = "data.init";

  @Autowired
  private LinkService         linkService;

  @Override
  public String getApplicationKey() {
    return APPLICATION_KEY;
  }

  @Override
  public String getSettingType() {
    return LinkSettingTranslationPlugin.LINK_SETTINGS_OBJECT_TYPE;
  }

  @Override
  public String getSettingPageReference(String settingName) {
    LinkSetting setting = linkService.getLinkSettingByName(settingName);
    return setting == null ? null : setting.getPageReference();
  }

  @Override
  public List<String> getSettingNames(String pageReference) {
    return linkService.getLinkSettingNames(pageReference);
  }

  /**
   * Creates the setting, then imports the window's {@code data.init} links, as
   * {@code LinkPortlet} does at a first render
   */
  @Override
  public String createSetting(EmailRendererSettingContext context) throws ObjectNotFoundException {
    String name = getFreeSettingName(context);
    linkService.initLinkSetting(name, context.getPageReference(), context.getSpaceId());
    String data = context.getPreferences() == null ? null : context.getPreferences().get(DATA_INIT_PREFERENCE);
    if (StringUtils.isNotBlank(data)) {
      linkService.saveLinkData(name, JsonUtils.fromJsonString(data, LinkData.class), context.getIdentity());
    }
    return name;
  }

  /**
   * Copies the setting with its links and their icons, re-created, and its
   * hidden choices, for one who may read the source
   */
  @Override
  public String copySetting(String sourceSettingName,
                            EmailRendererSettingContext context) throws IllegalAccessException, ObjectNotFoundException {
    if (!linkService.hasLinkSetting(sourceSettingName)) {
      throw new ObjectNotFoundException(String.format("Links %s don't exist", sourceSettingName));
    } else if (!linkService.hasAccessPermission(sourceSettingName, context.getIdentity())) {
      throw new IllegalAccessException(String.format("Links %s aren't readable", sourceSettingName));
    }
    LinkSetting setting = linkService.getLinkSettingByName(sourceSettingName, null, true).clone();
    List<Link> links = linkService.getLinkCopies(sourceSettingName);
    String name = getFreeSettingName(context);
    linkService.copyLinkSetting(name, context.getPageReference(), context.getSpaceId(), setting, links, context.getIdentity());
    return name;
  }

  @Override
  public void deleteSetting(String settingName, Identity identity) throws IllegalAccessException, ObjectNotFoundException {
    linkService.deleteLinkSetting(settingName, identity);
  }

  private String getFreeSettingName(EmailRendererSettingContext context) {
    String name = context.getSettingName();
    if (linkService.hasLinkSetting(name)) {
      throw new IllegalStateException(String.format("Links setting %s already exists", name));
    }
    return name;
  }

}
