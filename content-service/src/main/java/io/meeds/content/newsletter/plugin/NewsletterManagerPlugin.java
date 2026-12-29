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
 * What the notifications to a newsletter's managers have in common: they name
 * the newsletter and one occurrence of its schedule, and go onsite and by
 * email to the managers the module resolved, following each one's settings.
 */
public abstract class NewsletterManagerPlugin extends BaseNotificationPlugin {

  @SuppressWarnings("rawtypes")
  public static final ArgumentLiteral<List>   RECIPIENTS      = new ArgumentLiteral<>(List.class, "RECIPIENTS");

  public static final ArgumentLiteral<String> NEWSLETTER_ID   = new ArgumentLiteral<>(String.class, "NEWSLETTER_ID");

  public static final ArgumentLiteral<String> NEWSLETTER_NAME = new ArgumentLiteral<>(String.class, "NEWSLETTER_NAME");

  /** The occurrence, in milliseconds */
  public static final ArgumentLiteral<String> RUN             = new ArgumentLiteral<>(String.class, "RUN");

  /** The module's time zone as the notification is made: an email dates the occurrence in it */
  public static final ArgumentLiteral<String> ZONE            = new ArgumentLiteral<>(String.class, "ZONE");

  /** Why a campaign is not sent; the notice of a campaign to come names none */
  public static final ArgumentLiteral<String> REASON          = new ArgumentLiteral<>(String.class, "REASON");

  /** What the managers are warned of for a campaign to come; none when there is nothing to warn of */
  public static final ArgumentLiteral<String> WARNING         = new ArgumentLiteral<>(String.class, "WARNING");

  protected NewsletterManagerPlugin(InitParams initParams) {
    super(initParams);
  }

  @Override
  public boolean isValid(NotificationContext ctx) {
    List<?> recipients = ctx.value(RECIPIENTS);
    return recipients != null && !recipients.isEmpty() && StringUtils.isNoneBlank(ctx.value(NEWSLETTER_ID), ctx.value(NEWSLETTER_NAME), ctx.value(RUN));
  }

  @Override
  @SuppressWarnings("unchecked")
  protected NotificationInfo makeNotification(NotificationContext ctx) {
    return NotificationInfo.instance()
                           .key(getKey())
                           .to((List<String>) ctx.value(RECIPIENTS))
                           .with(NEWSLETTER_ID.getKey(), ctx.value(NEWSLETTER_ID))
                           .with(NEWSLETTER_NAME.getKey(), ctx.value(NEWSLETTER_NAME))
                           .with(RUN.getKey(), ctx.value(RUN))
                           .with(ZONE.getKey(), StringUtils.defaultString(ctx.value(ZONE)))
                           .with(REASON.getKey(), StringUtils.defaultString(ctx.value(REASON)))
                           .with(WARNING.getKey(), StringUtils.defaultString(ctx.value(WARNING)))
                           .end();
  }

}
