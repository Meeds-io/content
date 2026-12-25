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

import org.springframework.stereotype.Component;

import org.exoplatform.commons.api.notification.NotificationContext;
import org.exoplatform.commons.api.notification.model.PluginKey;
import org.exoplatform.commons.notification.impl.NotificationContextImpl;

import io.meeds.content.newsletter.plugin.NewsletterCampaignPlugin;

/**
 * Hands the newsletters' notifications to the platform, whose own rules and
 * the user's settings decide where each one shows.
 */
@Component
public class NewsletterNotificationService {

  /**
   * @param username       the user
   * @param newsletterName the newsletter's name
   * @param pagePath       the path of the campaign's web page
   */
  public void notifyCampaign(String username, String newsletterName, String pagePath) {
    NotificationContext context = NotificationContextImpl.cloneInstance()
                                                         .append(NewsletterCampaignPlugin.RECIPIENT, username)
                                                         .append(NewsletterCampaignPlugin.NEWSLETTER_NAME, newsletterName)
                                                         .append(NewsletterCampaignPlugin.CAMPAIGN_PATH, pagePath);
    context.getNotificationExecutor().with(context.makeCommand(PluginKey.key(NewsletterCampaignPlugin.ID))).execute(context);
  }

}
