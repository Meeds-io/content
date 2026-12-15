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
package io.meeds.content.block.plugin;

import java.util.Collections;
import java.util.List;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.portal.pom.spi.portlet.Preference;
import org.exoplatform.services.security.ConversationState;

import io.meeds.content.block.service.ContentBlockCopyService;
import io.meeds.layout.model.PortletInstanceContext;
import io.meeds.layout.model.PortletInstancePreference;
import io.meeds.layout.plugin.PortletInstancePreferencePlugin;

/**
 * What the copy of a block application's window starts with: the content of
 * its block in {@code data.init}, and never its name, so that the copy gets
 * a block of its own at its first render. One is registered for each block
 * application.
 * <p>
 * The window of a site draft is the exception: the draft is published back
 * over the site it was made from, so its windows keep the name of their
 * block.
 */
public class ContentBlockPortletInstancePreferencePlugin implements PortletInstancePreferencePlugin {

  public static final String            NAME_PREFERENCE      = "name";

  public static final String            DATA_INIT_PREFERENCE = "data.init";

  private final String                  portletName;

  private final ContentBlockCopyService contentBlockCopyService;

  public ContentBlockPortletInstancePreferencePlugin(String portletName, ContentBlockCopyService contentBlockCopyService) {
    this.portletName = portletName;
    this.contentBlockCopyService = contentBlockCopyService;
  }

  @Override
  public String getPortletName() {
    return portletName;
  }

  @Override
  public List<PortletInstancePreference> generatePreferences(Application application,
                                                             Portlet preferences,
                                                             PortletInstanceContext portletInstanceContext) {
    String name = getValue(preferences, NAME_PREFERENCE);
    String data = getValue(preferences, DATA_INIT_PREFERENCE);
    boolean exported = portletInstanceContext != null && portletInstanceContext.isExport();
    if (StringUtils.isBlank(name)) {
      // A window never rendered since its own copy still holds the content
      // it was copied with
      return StringUtils.isBlank(data) ? Collections.emptyList()
                                       : List.of(new PortletInstancePreference(DATA_INIT_PREFERENCE,
                                                                               exported ? contentBlockCopyService.toExported(data)
                                                                                        : data));
    } else if (!exported && isDraft(portletInstanceContext)) {
      return List.of(new PortletInstancePreference(NAME_PREFERENCE, name));
    }
    // The name is a preference any editor of the page writes: the block is
    // given to who copies the window only when they may read it
    ConversationState conversationState = ConversationState.getCurrent();
    String content = contentBlockCopyService.exportBlock(name,
                                                         exported,
                                                         conversationState == null ? null : conversationState.getIdentity());
    return content == null ? Collections.emptyList() : List.of(new PortletInstancePreference(DATA_INIT_PREFERENCE, content));
  }

  private boolean isDraft(PortletInstanceContext portletInstanceContext) {
    return portletInstanceContext != null && portletInstanceContext.getProperties() != null
           && Boolean.parseBoolean(portletInstanceContext.getProperties().get(PortletInstanceContext.DRAFT_PROPERTY));
  }

  private String getValue(Portlet preferences, String name) {
    Preference preference = preferences == null ? null : preferences.getPreference(name);
    return preference == null ? null : preference.getValue();
  }

}
