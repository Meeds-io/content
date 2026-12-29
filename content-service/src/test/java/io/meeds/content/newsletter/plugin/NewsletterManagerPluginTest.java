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

class NewsletterManagerPluginTest {

  @Test
  void theNoticeOfAnOccurrenceGoesToTheManagersWithTheNewsletterAndTheRun() {
    NewsletterNoticePlugin plugin = new NewsletterNoticePlugin(new InitParams());
    NotificationContext context = context(List.of("mary", "john"), "3", "Weekly", "1798218000000", null);
    assertTrue(plugin.isValid(context));

    NotificationInfo notification = plugin.buildNotification(context);

    assertEquals("NewsletterNoticePlugin", notification.getKey().getId());
    assertEquals(List.of("mary", "john"), notification.getSendToUserIds());
    assertEquals(Map.of("NEWSLETTER_ID", "3", "NEWSLETTER_NAME", "Weekly", "RUN", "1798218000000", "ZONE", "Europe/Paris", "REASON", "", "WARNING", ""),
                 notification.getOwnerParameter());
  }

  @Test
  void theNoticeOfAnOccurrenceThatWarnsNamesWhatItWarnsOf() {
    NewsletterNoticePlugin plugin = new NewsletterNoticePlugin(new InitParams());
    NotificationContext context = context(List.of("mary"), "3", "Weekly", "1798218000000", null);
    lenient().when(context.value(literal("WARNING"))).thenReturn("NO_SELECTION");

    assertEquals("NO_SELECTION", plugin.buildNotification(context).getOwnerParameter().get("WARNING"));
  }

  @Test
  void theNoticeOfASkippedCampaignNamesWhyItIsNotSent() {
    NewsletterSkippedPlugin plugin = new NewsletterSkippedPlugin(new InitParams());

    NotificationInfo notification = plugin.buildNotification(context(List.of("mary"), "3", "Weekly", "1798218000000", "FAILED"));

    assertEquals("NewsletterSkippedPlugin", notification.getKey().getId());
    assertEquals("FAILED", notification.getOwnerParameter().get("REASON"));
  }

  @Test
  void nothingIsMadeWithNoManagerNoNewsletterOrNoRun() {
    NewsletterNoticePlugin plugin = new NewsletterNoticePlugin(new InitParams());

    assertFalse(plugin.isValid(context(List.of(), "3", "Weekly", "1798218000000", null)));
    assertFalse(plugin.isValid(context(null, "3", "Weekly", "1798218000000", null)));
    assertFalse(plugin.isValid(context(List.of("mary"), null, "Weekly", "1798218000000", null)));
    assertFalse(plugin.isValid(context(List.of("mary"), "3", " ", "1798218000000", null)));
    assertFalse(plugin.isValid(context(List.of("mary"), "3", "Weekly", null, null)));
  }

  /** The platform tells the notification types apart by their id: none may hold another's */
  @Test
  void noIdOfANewsletterNotificationHoldsAnother() {
    List<String> ids = List.of(NewsletterCampaignPlugin.ID, NewsletterNoticePlugin.ID, NewsletterSkippedPlugin.ID);
    for (String id : ids) {
      assertEquals(1, ids.stream().filter(other -> other.contains(id)).count(), id);
    }
  }

  /** Two literals of one type are equal: only their key tells them apart */
  private NotificationContext context(List<String> recipients, String id, String name, String run, String reason) {
    NotificationContext context = mock(NotificationContext.class);
    lenient().when(context.value(literal("RECIPIENTS"))).thenReturn(recipients);
    lenient().when(context.value(literal("NEWSLETTER_ID"))).thenReturn(id);
    lenient().when(context.value(literal("NEWSLETTER_NAME"))).thenReturn(name);
    lenient().when(context.value(literal("RUN"))).thenReturn(run);
    lenient().when(context.value(literal("REASON"))).thenReturn(reason);
    lenient().when(context.value(literal("WARNING"))).thenReturn(null);
    lenient().when(context.value(literal("ZONE"))).thenReturn("Europe/Paris");
    return context;
  }

  private static <T> ArgumentLiteral<T> literal(String key) {
    return argThat(literal -> literal != null && key.equals(literal.getKey()));
  }

}
