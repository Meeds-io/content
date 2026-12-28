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

import org.exoplatform.commons.api.notification.annotation.TemplateConfig;
import org.exoplatform.commons.api.notification.annotation.TemplateConfigs;
import org.exoplatform.commons.api.notification.channel.template.TemplateProvider;
import org.exoplatform.commons.api.notification.model.PluginKey;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.social.core.manager.IdentityManager;

/**
 * The emails that tell a scheduled newsletter's managers of an occurrence: the
 * one to come, and the one whose campaign is not sent. Both name the
 * newsletter and the occurrence, dated in the module's time zone and written
 * in the manager's language, and open the newsletter's stepper.
 */
@TemplateConfigs(templates = {
    @TemplateConfig(pluginId = NewsletterNoticePlugin.ID, template = "war:/notification/templates/mail/NewsletterManagerPlugin.gtmpl"),
    @TemplateConfig(pluginId = NewsletterSkippedPlugin.ID, template = "war:/notification/templates/mail/NewsletterManagerPlugin.gtmpl") })
public class NewsletterManagerMailTemplateProvider extends TemplateProvider {

  public NewsletterManagerMailTemplateProvider(InitParams initParams, IdentityManager identityManager) {
    super(initParams);
    this.templateBuilders.put(PluginKey.key(NewsletterNoticePlugin.ID), new NewsletterManagerMailTemplateBuilder(identityManager, getChannelKey()));
    this.templateBuilders.put(PluginKey.key(NewsletterSkippedPlugin.ID), new NewsletterManagerMailTemplateBuilder(identityManager, getChannelKey()));
  }

}
