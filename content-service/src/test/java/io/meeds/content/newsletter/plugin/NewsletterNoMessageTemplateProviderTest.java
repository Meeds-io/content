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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import org.exoplatform.commons.api.notification.NotificationContext;
import org.exoplatform.commons.api.notification.model.NotificationInfo;
import org.exoplatform.commons.api.notification.model.PluginKey;
import org.exoplatform.commons.api.notification.plugin.NotificationPluginUtils;
import org.exoplatform.commons.api.notification.service.QueueMessage;
import org.exoplatform.commons.api.notification.service.setting.PluginContainer;
import org.exoplatform.commons.notification.channel.MailChannel;
import org.exoplatform.commons.notification.NotificationContextFactory;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.container.ExoContainer;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.container.xml.ValueParam;

/**
 * The platform's own email channel, handed a campaign's notification
 */
class NewsletterNoMessageTemplateProviderTest {

  private final QueueMessage queue = mock(QueueMessage.class);

  @Test
  void testTheEmailChannelSendsNoEmailOfItsOwnForACampaign() throws Exception {
    send(true);

    verify(queue, never()).sendMessage(any());
  }

  /** Why the provider exists: with none, the channel sends an empty email */
  @Test
  void testTheEmailChannelSendsAnEmptyEmailForATypeWithNoTemplate() throws Exception {
    send(false);

    verify(queue).sendMessage(any());
  }

  private void send(boolean registered) {
    ExoContainer container = mock(ExoContainer.class);
    PluginContainer plugins = mock(PluginContainer.class);
    when(container.getComponentInstanceOfType(PluginContainer.class)).thenReturn(plugins);
    NotificationContextFactory contextFactory = mock(NotificationContextFactory.class, RETURNS_DEEP_STUBS);
    NotificationContext context = mock(NotificationContext.class);
    when(context.getNotificationInfo()).thenReturn(NotificationInfo.instance().key(PluginKey.key(NewsletterCampaignPlugin.ID)).to("mary"));
    try (MockedStatic<CommonsUtils> services = mockStatic(CommonsUtils.class);
        MockedStatic<ExoContainerContext> containers = mockStatic(ExoContainerContext.class);
        MockedStatic<NotificationPluginUtils> users = mockStatic(NotificationPluginUtils.class)) {
      services.when(() -> CommonsUtils.getService(NotificationContextFactory.class)).thenReturn(contextFactory);
      services.when(() -> CommonsUtils.getService(QueueMessage.class)).thenReturn(queue);
      containers.when(ExoContainerContext::getCurrentContainer).thenReturn(container);
      users.when(() -> NotificationPluginUtils.getTo("mary")).thenReturn("mary@example.com");
      MailChannel channel = new MailChannel();
      if (registered) {
        channel.registerTemplateProvider(new NewsletterNoMessageTemplateProvider(toParams(MailChannel.ID)));
      }
      channel.getLifecycle().send(context);
    }
  }

  private static InitParams toParams(String channelId) {
    ValueParam channel = new ValueParam();
    channel.setName("channel-id");
    channel.setValue(channelId);
    InitParams params = new InitParams();
    params.addParameter(channel);
    return params;
  }

}
