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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import org.exoplatform.commons.api.notification.NotificationContext;
import org.exoplatform.commons.api.notification.model.ArgumentLiteral;
import org.exoplatform.commons.api.notification.model.NotificationInfo;
import org.exoplatform.container.xml.InitParams;

class NewsletterCampaignPluginTest {

  private final NewsletterCampaignPlugin plugin = new NewsletterCampaignPlugin(new InitParams());

  @Test
  void testTheNotificationIsForItsUserAloneWithTheNewsletterAndItsPage() {
    NotificationContext context = context("mary", "Weekly", "/newsletter/weekly/2026-12-24");
    assertTrue(plugin.isValid(context));

    NotificationInfo notification = plugin.buildNotification(context);

    assertEquals("NewsletterCampaignPlugin", notification.getKey().getId());
    assertEquals(List.of("mary"), notification.getSendToUserIds());
    assertEquals(Map.of("NEWSLETTER_NAME", "Weekly", "CAMPAIGN_PATH", "/newsletter/weekly/2026-12-24"), notification.getOwnerParameter());
    // Tied to no space: muting one mutes no newsletter
    assertEquals(0, notification.getSpaceId());
  }

  @Test
  void testNothingIsMadeWithNoUserOrNoPage() {
    assertFalse(plugin.isValid(context(null, "Weekly", "/newsletter/weekly/2026-12-24")));
    assertFalse(plugin.isValid(context("mary", "Weekly", null)));
  }

  /** Two literals of one type are equal: only their key tells them apart */
  private NotificationContext context(String username, String name, String path) {
    NotificationContext context = mock(NotificationContext.class);
    lenient().when(context.value(literal("RECIPIENT"))).thenReturn(username);
    lenient().when(context.value(literal("NEWSLETTER_NAME"))).thenReturn(name);
    lenient().when(context.value(literal("CAMPAIGN_PATH"))).thenReturn(path);
    return context;
  }

  private static ArgumentLiteral<String> literal(String key) {
    return argThat(literal -> literal != null && key.equals(literal.getKey()));
  }

}
