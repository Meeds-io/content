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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.util.Locale;
import java.util.Properties;

import org.junit.jupiter.api.Test;

import io.meeds.content.newsletter.constant.NewsletterContentWarning;
import io.meeds.content.newsletter.constant.NewsletterSkipNotice;

/**
 * What the managers' email says of an occurrence: the sentence of its type
 * and of its reason, the occurrence dated in the module's zone, and the
 * address of the newsletter's stepper.
 */
class NewsletterManagerMailTemplateProviderTest {

  @Test
  void theSentenceIsTheNoticesTheOneOfItsWarningOrTheOneOfTheReasonACampaignIsNotSentFor() {
    assertEquals("newsletter.notification.notice", NewsletterManagerMailTemplateBuilder.getMessageKey("NewsletterNoticePlugin", "", ""));
    assertEquals("newsletter.notification.notice", NewsletterManagerMailTemplateBuilder.getMessageKey("NewsletterNoticePlugin", "FAILED", null));
    assertEquals("newsletter.notification.notice.NO_SELECTION",
                 NewsletterManagerMailTemplateBuilder.getMessageKey("NewsletterNoticePlugin", "", "NO_SELECTION"));
    assertEquals("newsletter.notification.skipped.NOT_MANAGED",
                 NewsletterManagerMailTemplateBuilder.getMessageKey("NewsletterSkippedPlugin", "NOT_MANAGED", ""));
    // A campaign that is not sent warns of nothing, whatever its notification holds
    assertEquals("newsletter.notification.skipped.FAILED",
                 NewsletterManagerMailTemplateBuilder.getMessageKey("NewsletterSkippedPlugin", "FAILED", "NOTHING_NEW"));
  }

  /** Each reason a campaign is skipped for, and each type, has its sentence, its subject and its label in the bundle the types name */
  @Test
  void everySentenceSubjectAndLabelIsInTheBundle() throws Exception {
    Properties labels = new Properties();
    try (InputStream bundle = getClass().getResourceAsStream("/locale/portlet/content/Content_en.properties")) {
      labels.load(bundle);
    }
    for (NewsletterSkipNotice notice : NewsletterSkipNotice.values()) {
      String sentence = labels.getProperty(NewsletterManagerMailTemplateBuilder.getMessageKey(NewsletterSkippedPlugin.ID, notice.name(), null));
      assertTrue(sentence != null && sentence.contains("{0}") && sentence.contains("{1}"), notice.name());
    }
    for (NewsletterContentWarning warning : NewsletterContentWarning.values()) {
      String sentence = labels.getProperty(NewsletterManagerMailTemplateBuilder.getMessageKey(NewsletterNoticePlugin.ID, null, warning.name()));
      assertTrue(sentence != null && sentence.contains("{0}") && sentence.contains("{1}"), warning.name());
    }
    assertTrue(labels.getProperty("newsletter.notification.notice").contains("{1}"));
    for (String id : new String[] { NewsletterNoticePlugin.ID, NewsletterSkippedPlugin.ID }) {
      for (String prefix : new String[] { "Notification.subject.", "UINotification.label.", "UINotification.title." }) {
        assertTrue(labels.containsKey(prefix + id), prefix + id);
      }
    }
    for (String key : new String[] { "newsletter.notification.hello", "newsletter.notification.open", "newsletter.notification.footer" }) {
      assertTrue(labels.containsKey(key), key);
    }
  }

  /** 2026-12-25T17:00Z is 6 pm in Paris: the email names the zone its time is read in */
  @Test
  void theOccurrenceIsDatedInTheModulesZoneWhichItNames() {
    String date = NewsletterManagerMailTemplateBuilder.formatRun("1798218000000", "Europe/Paris", Locale.ENGLISH);

    assertTrue(date.contains("December 25, 2026"), date);
    assertTrue(date.contains("6:00"), date);
    assertTrue(date.endsWith("(Europe/Paris)"), date);
    assertTrue(NewsletterManagerMailTemplateBuilder.formatRun("1798218000000", "Europe/Paris", Locale.FRENCH).contains("25 d\u00e9cembre 2026"));
    // A notification made before the zone was recorded is dated in the server's
    assertTrue(NewsletterManagerMailTemplateBuilder.formatRun("1798218000000", "", Locale.ENGLISH).contains("2026"));
  }

  @Test
  void theEmailOpensTheNewslettersStepperOnItsContent() {
    assertEquals("https://platform.example/portal/dw/newsletters?newsletterId=3&step=content",
                 NewsletterManagerMailTemplateBuilder.getStepperUrl("https://platform.example/portal/", "dw", "3"));
  }

}
