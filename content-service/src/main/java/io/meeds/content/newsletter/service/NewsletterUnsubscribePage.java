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

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.ResourceBundle;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import org.exoplatform.services.resources.LocaleConfig;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.services.resources.Orientation;
import org.exoplatform.services.resources.ResourceBundleService;
import org.exoplatform.social.notification.LinkProviderUtils;

import io.meeds.content.newsletter.model.NewsletterUnsubscription;

/**
 * The page an Unsubscribe link opens, for a reader who may have no account: it
 * loads nothing, and is in the platform's language, as the email is.
 */
@Component
public class NewsletterUnsubscribePage {

  static final String           BUNDLE = "locale.portlet.content.Content";

  @Autowired
  private LocaleConfigService   localeConfigService;

  @Autowired
  private ResourceBundleService resourceBundleService;

  /** Asks to confirm, with the button that unsubscribes */
  public String toConfirmation(NewsletterUnsubscription unsubscription) {
    boolean user = unsubscription.username() != null;
    return toPage(unsubscription.newsletterName(),
                  user ? "newsletter.unsubscribe.user" : "newsletter.unsubscribe.address",
                  user ? "Stop receiving all newsletters by email? Your notifications on the platform do not change."
                       : "Stop receiving this newsletter?",
                  "<form method=\"post\"><button id=\"newsletterUnsubscribeButton\" type=\"submit\">"
                      + escape(getLabel("newsletter.unsubscribe.button", "Unsubscribe")) + "</button></form>");
  }

  /** Its link names no user: the page is open to whoever holds the email */
  public String toDone(NewsletterUnsubscription unsubscription) {
    boolean user = unsubscription.username() != null;
    return toPage(unsubscription.newsletterName(),
                  user ? "newsletter.unsubscribe.user.done" : "newsletter.unsubscribe.address.done",
                  user ? "You no longer receive newsletters by email. Your notifications on the platform do not change."
                       : "You no longer receive this newsletter.",
                  user ? "<p><a id=\"newsletterNotificationSettings\" href=\""
                      + escape(LinkProviderUtils.getRedirectUrl("notification_settings", "me")) + "\">"
                      + escape(getLabel("newsletter.unsubscribe.settings", "Change your notification settings")) + "</a></p>"
                       : "");
  }

  public String toNotFound() {
    return toPage(getLabel("newsletter.unsubscribe.button", "Unsubscribe"), "newsletter.unsubscribe.notFound", "This link is not valid.", "");
  }

  public String toFailure() {
    return toPage(getLabel("newsletter.unsubscribe.button", "Unsubscribe"),
                  "newsletter.unsubscribe.error",
                  "You could not be unsubscribed. Open the link again in a few minutes.",
                  "");
  }

  private String toPage(String title, String messageKey, String defaultMessage, String action) {
    LocaleConfig locale = localeConfigService.getDefaultLocaleConfig();
    return "<!DOCTYPE html><html lang=\"" + locale.getLocale().toLanguageTag() + "\" dir=\""
        + (locale.getOrientation() == Orientation.RT ? "rtl" : "ltr") + "\"><head><meta charset=\"UTF-8\">"
        + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><meta name=\"robots\" content=\"noindex\"><title>"
        + escape(title) + "</title><style>body{margin:0;padding:48px 16px;background:#f5f5f5;color:#20282c;"
        + "font:16px/1.5 Helvetica,Arial,sans-serif;text-align:center}main{max-width:480px;margin:auto;padding:32px;background:#fff;"
        + "border-radius:8px}h1{margin:0 0 16px;font-size:20px;overflow-wrap:anywhere}button{padding:10px 20px;border:0;border-radius:4px;"
        + "background:#476a9c;color:#fff;font:inherit;cursor:pointer}a{color:#476a9c}</style></head><body><main><h1>" + escape(title)
        + "</h1><p>" + escape(getLabel(messageKey, defaultMessage)) + "</p>" + action + "</main></body></html>";
  }

  private String getLabel(String key, String defaultLabel) {
    Locale locale = localeConfigService.getDefaultLocaleConfig().getLocale();
    ResourceBundle bundle = resourceBundleService.getResourceBundle(BUNDLE, locale);
    return bundle == null || !bundle.containsKey(key) ? defaultLabel : bundle.getString(key);
  }

  private static String escape(String text) {
    return HtmlUtils.htmlEscape(text, StandardCharsets.UTF_8.name());
  }

}
