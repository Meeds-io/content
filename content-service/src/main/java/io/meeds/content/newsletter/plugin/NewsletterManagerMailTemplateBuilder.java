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

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.api.notification.NotificationContext;
import org.exoplatform.commons.api.notification.channel.template.AbstractTemplateBuilder;
import org.exoplatform.commons.api.notification.model.ChannelKey;
import org.exoplatform.commons.api.notification.model.MessageInfo;
import org.exoplatform.commons.api.notification.model.NotificationInfo;
import org.exoplatform.commons.api.notification.service.template.TemplateContext;
import org.exoplatform.commons.notification.template.TemplateUtils;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.commons.utils.HTMLEntityEncoder;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.notification.LinkProviderUtils;

/**
 * Builds the email that tells a scheduled newsletter's manager of an
 * occurrence, from the template the two types share: what it hands the
 * template is what the template reads.
 */
public class NewsletterManagerMailTemplateBuilder extends AbstractTemplateBuilder {

  /** The key a template context names its recipient under: a context that names none is read as the system's */
  static final String           RECIPIENT_KEY = "RECIPIENT";

  static final String           NOTICE_KEY    = "newsletter.notification.notice";

  private final IdentityManager identityManager;

  private final ChannelKey      channelKey;

  public NewsletterManagerMailTemplateBuilder(IdentityManager identityManager, ChannelKey channelKey) {
    this.identityManager = identityManager;
    this.channelKey = channelKey;
  }

  /**
   * @param  pluginId the notification's type
   * @param  reason   why a campaign is not sent, blank for an occurrence to
   *                    come
   * @param  warning  what the managers are warned of for an occurrence to
   *                    come, blank for nothing
   * @return          the key of the sentence the email and the onsite
   *                  notification say
   */
  static String getMessageKey(String pluginId, String reason, String warning) {
    if (NewsletterSkippedPlugin.ID.equals(pluginId)) {
      return StringUtils.isNotBlank(reason) ? "newsletter.notification.skipped." + reason : NOTICE_KEY;
    }
    return StringUtils.isNotBlank(warning) ? NOTICE_KEY + "." + warning : NOTICE_KEY;
  }

  /**
   * @param  run    the occurrence, in milliseconds
   * @param  zone   the module's time zone when the notification was made
   * @param  locale the reader's language
   * @return        the occurrence's date and time in that zone, which it
   *                names: an email is read wherever its reader is
   */
  static String formatRun(String run, String zone, Locale locale) {
    return format(run, zone, DateTimeFormatter.ofLocalizedDateTime(FormatStyle.FULL, FormatStyle.SHORT).withLocale(locale));
  }

  /**
   * @param  run    the occurrence, in milliseconds
   * @param  zone   the module's time zone when the notification was made
   * @param  locale the reader's language
   * @return        the occurrence's time in that zone, which it names: the
   *                sentence that warns of an occurrence says at what time its
   *                campaign leaves
   */
  static String formatRunTime(String run, String zone, Locale locale) {
    return format(run, zone, DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale));
  }

  /**
   * @param  baseUrl      the platform's address and its portal's name
   * @param  site         a site of the platform: the Newsletters application
   *                        opens under any
   * @param  newsletterId the newsletter
   * @return              the address that opens its stepper on its content
   */
  static String getStepperUrl(String baseUrl, String site, String newsletterId) {
    return StringUtils.removeEnd(baseUrl, "/") + "/" + site + "/newsletters?newsletterId=" + newsletterId + "&step=content";
  }

  private static String format(String run, String zone, DateTimeFormatter formatter) {
    ZoneId zoneId = StringUtils.isBlank(zone) ? ZoneId.systemDefault() : ZoneId.of(zone);
    return formatter.format(Instant.ofEpochMilli(Long.parseLong(run)).atZone(zoneId)) + " (" + zoneId.getId() + ")";
  }

  @Override
  protected MessageInfo makeMessage(NotificationContext ctx) {
    NotificationInfo notification = ctx.getNotificationInfo();
    String pluginId = notification.getKey().getId();
    String language = getLanguage(notification);
    Identity receiver = identityManager.getOrCreateUserIdentity(notification.getTo());
    if (receiver == null) {
      return null; // NOSONAR what a channel reads as nothing to send
    }
    HTMLEntityEncoder encoder = HTMLEntityEncoder.getInstance();
    TemplateContext templateContext = TemplateContext.newChannelInstance(channelKey, pluginId, language);
    templateContext.put(RECIPIENT_KEY, notification.getTo());
    templateContext.put("NEWSLETTER_NAME", encoder.encode(notification.getValueOwnerParameter(NewsletterManagerPlugin.NEWSLETTER_NAME.getKey())));
    String run = notification.getValueOwnerParameter(NewsletterManagerPlugin.RUN.getKey());
    String zone = notification.getValueOwnerParameter(NewsletterManagerPlugin.ZONE.getKey());
    Locale locale = Locale.forLanguageTag(language.replace('_', '-'));
    String warning = NewsletterNoticePlugin.ID.equals(pluginId) ? notification.getValueOwnerParameter(NewsletterManagerPlugin.WARNING.getKey()) : null;
    // The sentence that warns names the time alone
    templateContext.put("RUN_DATE", encoder.encode(StringUtils.isBlank(warning) ? formatRun(run, zone, locale) : formatRunTime(run, zone, locale)));
    templateContext.put("MESSAGE_KEY", getMessageKey(pluginId, notification.getValueOwnerParameter(NewsletterManagerPlugin.REASON.getKey()), warning));
    templateContext.put("TITLE_KEY", "UINotification.title." + pluginId);
    String baseUrl = StringUtils.removeEnd(CommonsUtils.getCurrentDomain(), "/") + "/" + PortalContainer.getCurrentPortalContainerName();
    templateContext.put("LINK",
                        encoder.encode(getStepperUrl(baseUrl,
                                                     CommonsUtils.getCurrentPortalOwner(),
                                                     notification.getValueOwnerParameter(NewsletterManagerPlugin.NEWSLETTER_ID.getKey()))));
    Object firstName = receiver.getProfile() == null ? null : receiver.getProfile().getProperty(Profile.FIRST_NAME);
    templateContext.put("FIRST_NAME", encoder.encode(firstName == null ? "" : firstName.toString()));
    templateContext.put("FOOTER_LINK", LinkProviderUtils.getRedirectUrl("notification_settings", receiver.getRemoteId()));
    String subject = TemplateUtils.processSubject(templateContext);
    String body = TemplateUtils.processGroovy(templateContext);
    // The exception a template raises is the context's: the channel reads it there
    ctx.setException(templateContext.getException());
    return new MessageInfo().subject(subject).body(body).end();
  }

}
