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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.web.util.HtmlUtils;

import org.exoplatform.commons.api.notification.NotificationContext;
import org.exoplatform.commons.api.notification.model.ChannelKey;
import org.exoplatform.commons.api.notification.model.MessageInfo;
import org.exoplatform.commons.api.notification.model.NotificationInfo;
import org.exoplatform.commons.api.notification.model.PluginKey;
import org.exoplatform.commons.api.notification.plugin.NotificationPluginUtils;
import org.exoplatform.commons.api.notification.service.template.TemplateContext;
import org.exoplatform.commons.notification.template.TemplateUtils;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.notification.LinkProviderUtils;

/**
 * The email of the two notifications to a newsletter's managers, as its
 * builder hands it to the template: the sentence of the type and of the
 * reason, the newsletter's name as text, the occurrence dated in its zone and
 * the stepper's address. The template's own variables are read from its file
 * and checked against what the builder hands: one renamed on one side alone
 * fails here, and no email is rendered by this test.
 */
class NewsletterManagerMailTemplateBuilderTest {

  private static final Path           TEMPLATE        = Path.of("..", "content-webapp", "src", "main", "webapp", "WEB-INF", "notification", "templates",
                                                                "mail", "NewsletterManagerPlugin.gtmpl");

  /** What the template reads besides the platform's own {@code _ctx} and {@code _templateContext} */
  private static final List<String>   TEMPLATE_VALUES = List.of("TITLE_KEY", "NEWSLETTER_NAME", "MESSAGE_KEY", "RUN_DATE", "FIRST_NAME", "LINK", "FOOTER_LINK");

  private final IdentityManager       identityManager = mock(IdentityManager.class);

  @Test
  void theNoticeOfAnOccurrenceToComeIsBuiltWithItsSentenceItsDateAndTheSteppersAddress() {
    TemplateContext handed = build(NewsletterNoticePlugin.ID, "", "Weekly <b>news</b>");

    assertEquals("newsletter.notification.notice", handed.get("MESSAGE_KEY"));
    assertEquals("UINotification.title.NewsletterNoticePlugin", handed.get("TITLE_KEY"));
    // Text, never markup
    assertEquals("Weekly &lt;b&gt;news&lt;&#x2f;b&gt;", handed.get("NEWSLETTER_NAME"));
    // Handed encoded, as every text the template writes into its HTML
    String date = HtmlUtils.htmlUnescape(String.valueOf(handed.get("RUN_DATE")));
    assertTrue(date.contains("December 25, 2026"), date);
    assertTrue(date.endsWith("(Europe/Paris)"), date);
    assertEquals("https://platform.example/portal/dw/newsletters?newsletterId=3&step=content", HtmlUtils.htmlUnescape(String.valueOf(handed.get("LINK"))));
    assertEquals("mary", handed.get(NewsletterManagerMailTemplateBuilder.RECIPIENT_KEY));
    // A manager with no first name is greeted with none, not with "null"
    assertEquals("", handed.get("FIRST_NAME"));
    assertEquals("https://platform.example/settings", handed.get("FOOTER_LINK"));
  }

  @Test
  void theNoticeOfACampaignNotSentIsBuiltWithTheSentenceOfItsReason() {
    TemplateContext handed = build(NewsletterSkippedPlugin.ID, "NOT_MANAGED", "Weekly");

    assertEquals("newsletter.notification.skipped.NOT_MANAGED", handed.get("MESSAGE_KEY"));
    assertEquals("UINotification.title.NewsletterSkippedPlugin", handed.get("TITLE_KEY"));
  }

  /** The sentence that warns says at what time the campaign leaves: it names the time and its zone, with no date */
  @Test
  void theNoticeOfAnOccurrenceThatWarnsIsBuiltWithTheSentenceOfItsWarningAndItsTime() {
    for (String warning : List.of("NOTHING_NEW", "NO_SELECTION")) {
      NotificationInfo notification = notification(NewsletterNoticePlugin.ID, "", "Weekly");
      when(notification.getValueOwnerParameter("WARNING")).thenReturn(warning);

      TemplateContext handed = build(notification);

      assertEquals("newsletter.notification.notice." + warning, handed.get("MESSAGE_KEY"));
      assertEquals("UINotification.title.NewsletterNoticePlugin", handed.get("TITLE_KEY"));
      String time = HtmlUtils.htmlUnescape(String.valueOf(handed.get("RUN_DATE")));
      assertTrue(time.startsWith("6:00"), time);
      assertTrue(time.endsWith("(Europe/Paris)"), time);
      assertFalse(time.contains("2026"), time);
    }
  }

  @Test
  void everyValueTheTemplateReadsIsHandedByTheBuilder() throws Exception {
    String template = Files.readString(TEMPLATE);
    TemplateContext handed = build(NewsletterNoticePlugin.ID, "", "Weekly");

    for (String value : TEMPLATE_VALUES) {
      assertTrue(template.contains(value), value + " is no longer read by the template");
      assertTrue(handed.containsKey(value), value + " is not handed to the template");
    }
    // Every upper-case name the template reads is one of those: a new one is added to both sides
    java.util.regex.Matcher names = java.util.regex.Pattern.compile("\\b[A-Z][A-Z_]{3,}\\b").matcher(template);
    while (names.find()) {
      assertTrue(TEMPLATE_VALUES.contains(names.group()), names.group() + " is read by the template and unknown to this test");
    }
  }

  @Test
  void aManagerWhoNoLongerExistsGetsNoEmail() {
    NotificationContext ctx = mock(NotificationContext.class);
    NotificationInfo notification = notification(NewsletterNoticePlugin.ID, "", "Weekly");
    when(ctx.getNotificationInfo()).thenReturn(notification);
    try (MockedStatic<NotificationPluginUtils> languages = mockStatic(NotificationPluginUtils.class)) {
      languages.when(() -> NotificationPluginUtils.getLanguage("mary")).thenReturn("en");

      assertNull(new NewsletterManagerMailTemplateBuilder(identityManager, ChannelKey.key("MAIL_CHANNEL")).makeMessage(ctx));
    }
  }

  private TemplateContext build(String pluginId, String reason, String name) {
    return build(notification(pluginId, reason, name));
  }

  private TemplateContext build(NotificationInfo notification) {
    Identity mary = new Identity("7");
    mary.setRemoteId("mary");
    when(identityManager.getOrCreateUserIdentity("mary")).thenReturn(mary);
    NotificationContext ctx = mock(NotificationContext.class);
    when(ctx.getNotificationInfo()).thenReturn(notification);
    AtomicReference<TemplateContext> handed = new AtomicReference<>();
    try (MockedStatic<NotificationPluginUtils> languages = mockStatic(NotificationPluginUtils.class);
        MockedStatic<TemplateUtils> templates = mockStatic(TemplateUtils.class);
        MockedStatic<CommonsUtils> commons = mockStatic(CommonsUtils.class);
        MockedStatic<PortalContainer> portal = mockStatic(PortalContainer.class);
        MockedStatic<LinkProviderUtils> links = mockStatic(LinkProviderUtils.class)) {
      languages.when(() -> NotificationPluginUtils.getLanguage("mary")).thenReturn("en");
      commons.when(CommonsUtils::getCurrentDomain).thenReturn("https://platform.example");
      commons.when(CommonsUtils::getCurrentPortalOwner).thenReturn("dw");
      portal.when(PortalContainer::getCurrentPortalContainerName).thenReturn("portal");
      links.when(() -> LinkProviderUtils.getRedirectUrl("notification_settings", "mary")).thenReturn("https://platform.example/settings");
      templates.when(() -> TemplateUtils.processSubject(any())).thenAnswer(call -> {
        handed.set(call.getArgument(0));
        return "subject";
      });
      templates.when(() -> TemplateUtils.processGroovy(any())).thenReturn("body");

      MessageInfo message = new NewsletterManagerMailTemplateBuilder(identityManager, ChannelKey.key("MAIL_CHANNEL")).makeMessage(ctx);

      assertEquals("subject", message.getSubject());
      assertEquals("body", message.getBody());
    }
    return handed.get();
  }

  private static NotificationInfo notification(String pluginId, String reason, String name) {
    NotificationInfo notification = mock(NotificationInfo.class);
    when(notification.getKey()).thenReturn(PluginKey.key(pluginId));
    when(notification.getTo()).thenReturn("mary");
    org.mockito.Mockito.lenient().when(notification.getValueOwnerParameter("NEWSLETTER_ID")).thenReturn("3");
    org.mockito.Mockito.lenient().when(notification.getValueOwnerParameter("NEWSLETTER_NAME")).thenReturn(name);
    org.mockito.Mockito.lenient().when(notification.getValueOwnerParameter("RUN")).thenReturn("1798218000000");
    org.mockito.Mockito.lenient().when(notification.getValueOwnerParameter("ZONE")).thenReturn("Europe/Paris");
    org.mockito.Mockito.lenient().when(notification.getValueOwnerParameter("REASON")).thenReturn(reason);
    return notification;
  }

}
