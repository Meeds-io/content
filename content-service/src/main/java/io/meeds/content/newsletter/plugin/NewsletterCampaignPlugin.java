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

import java.util.List;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.api.notification.NotificationContext;
import org.exoplatform.commons.api.notification.model.ArgumentLiteral;
import org.exoplatform.commons.api.notification.model.NotificationInfo;
import org.exoplatform.commons.api.notification.plugin.BaseNotificationPlugin;
import org.exoplatform.container.xml.InitParams;

/**
 * The notification of a campaign to one of its user recipients. It is the one
 * setting of all newsletters, onsite and by email, but it is handed for the
 * onsite notification alone: the newsletters' own sender sends the campaign's
 * email under that same setting, and
 * {@link NewsletterNoMessageTemplateProvider} keeps the other channels from
 * sending one.
 */
public class NewsletterCampaignPlugin extends BaseNotificationPlugin {

  public static final String                  ID              = "NewsletterCampaignPlugin";

  public static final ArgumentLiteral<String> RECIPIENT       = new ArgumentLiteral<>(String.class, "RECIPIENT");

  public static final ArgumentLiteral<String> NEWSLETTER_NAME = new ArgumentLiteral<>(String.class, "NEWSLETTER_NAME");

  public static final ArgumentLiteral<String> CAMPAIGN_PATH   = new ArgumentLiteral<>(String.class, "CAMPAIGN_PATH");

  public NewsletterCampaignPlugin(InitParams initParams) {
    super(initParams);
  }

  @Override
  public String getId() {
    return ID;
  }

  @Override
  public boolean isValid(NotificationContext ctx) {
    return StringUtils.isNoneBlank(ctx.value(RECIPIENT), ctx.value(NEWSLETTER_NAME), ctx.value(CAMPAIGN_PATH));
  }

  @Override
  protected NotificationInfo makeNotification(NotificationContext ctx) {
    return NotificationInfo.instance()
                           .key(getKey())
                           .to(List.of(ctx.value(RECIPIENT)))
                           .with(NEWSLETTER_NAME.getKey(), ctx.value(NEWSLETTER_NAME))
                           .with(CAMPAIGN_PATH.getKey(), ctx.value(CAMPAIGN_PATH))
                           .end();
  }

}
