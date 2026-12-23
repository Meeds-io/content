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
package io.meeds.content.image.plugin;

import java.util.Collections;
import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.portal.pom.spi.portlet.Preference;

import io.meeds.content.image.service.ImageService;
import io.meeds.layout.model.PortletInstanceContext;
import io.meeds.layout.model.PortletInstancePreference;
import io.meeds.layout.plugin.PortletInstancePreferencePlugin;
import io.meeds.layout.service.PortletInstanceService;

import jakarta.annotation.PostConstruct;
import lombok.SneakyThrows;

/**
 * Exports an Image window by value: its copy, whatever the context, carries
 * no setting name, only the {@code data.init} preference the portlet imports
 * at its first render, holding the picture and its display properties (a
 * window not imported yet passes its own {@code data.init} on as it is). The
 * portlet stores nothing else in its preferences.
 */
@Component
@Profile("layout")
public class ImagePortletInstancePreferencePlugin implements PortletInstancePreferencePlugin {

  private static final String    CMS_SETTING_PREFERENCE_NAME = "name";

  private static final String    DATA_INIT_PREFERENCE_NAME   = "data.init";

  @Autowired
  private ImageService           imageService;

  @Autowired(required = false)
  private PortletInstanceService portletInstanceService;

  @PostConstruct
  public void init() {
    if (portletInstanceService == null) {
      portletInstanceService = ExoContainerContext.getService(PortletInstanceService.class);
    }
    portletInstanceService.addPortletInstancePreferencePlugin(this);
  }

  @Override
  public String getPortletName() {
    return "Image";
  }

  @Override
  @SneakyThrows
  public List<PortletInstancePreference> generatePreferences(Application application,
                                                             Portlet preferences,
                                                             PortletInstanceContext portletInstanceContext) {
    String settingName = getPreference(preferences, CMS_SETTING_PREFERENCE_NAME);
    String initData = StringUtils.isBlank(settingName) ? getPreference(preferences, DATA_INIT_PREFERENCE_NAME)
                                                       : imageService.exportImage(settingName);
    return initData == null ? Collections.emptyList()
                            : Collections.singletonList(new PortletInstancePreference(DATA_INIT_PREFERENCE_NAME, initData));
  }

  private String getPreference(Portlet preferences, String name) {
    if (preferences == null) {
      return null;
    }
    Preference preference = preferences.getPreference(name);
    return preference == null ? null : preference.getValue();
  }

}
