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
package io.meeds.content.newsletter.plugin;

import org.exoplatform.commons.api.notification.NotificationContext;
import org.exoplatform.commons.api.notification.channel.template.AbstractTemplateBuilder;
import org.exoplatform.commons.api.notification.channel.template.TemplateProvider;
import org.exoplatform.commons.api.notification.model.MessageInfo;
import org.exoplatform.commons.api.notification.model.PluginKey;
import org.exoplatform.container.xml.InitParams;

/**
 * Makes the mobile channel send nothing for the notifications to a
 * newsletter's managers, which go onsite and by email. A channel with no
 * template for a type sends it all the same, with an empty message.
 */
public class NewsletterManagerNoPushTemplateProvider extends TemplateProvider {

  public NewsletterManagerNoPushTemplateProvider(InitParams initParams) {
    super(initParams);
    for (String pluginId : new String[] { NewsletterNoticePlugin.ID, NewsletterSkippedPlugin.ID }) {
      this.templateBuilders.put(PluginKey.key(pluginId), new AbstractTemplateBuilder() {
        @Override
        protected MessageInfo makeMessage(NotificationContext ctx) {
          return null; // NOSONAR what a channel reads as nothing to send
        }
      });
    }
  }

}
