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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Locale;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.services.resources.LocaleConfig;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.services.resources.Orientation;
import org.exoplatform.services.resources.ResourceBundleService;
import org.exoplatform.social.notification.LinkProviderUtils;

import io.meeds.content.newsletter.model.NewsletterUnsubscription;

@ExtendWith(MockitoExtension.class)
class NewsletterUnsubscribePageTest {

  private static final NewsletterUnsubscription MARY    = new NewsletterUnsubscription("A <b>& B", "mary");

  private static final NewsletterUnsubscription ADDRESS = new NewsletterUnsubscription("Weekly", null);

  @Mock
  private LocaleConfigService                   localeConfigService;

  @Mock
  private ResourceBundleService                 resourceBundleService;

  @Mock
  private LocaleConfig                          locale;

  @InjectMocks
  private NewsletterUnsubscribePage             page;

  @BeforeEach
  void setUp() {
    lenient().when(localeConfigService.getDefaultLocaleConfig()).thenReturn(locale);
    lenient().when(locale.getLocale()).thenReturn(Locale.ENGLISH);
    lenient().when(locale.getOrientation()).thenReturn(Orientation.LT);
  }

  @Test
  void testTheQuestionPostsToItsOwnAddressAndSaysWhatStops() {
    Document user = Jsoup.parse(page.toConfirmation(MARY));
    assertEquals("A <b>& B", user.title());
    assertEquals("A <b>& B", user.select("h1").text());
    assertEquals("post", user.select("form").attr("method"));
    assertFalse(user.select("form").hasAttr("action"));
    assertEquals(1, user.select("form button[type=submit]").size());
    assertTrue(user.select("p").text().contains("by email"));
    assertEquals("Stop receiving this newsletter?", Jsoup.parse(page.toConfirmation(ADDRESS)).select("p").text());
  }

  @Test
  void testAUserIsLedToTheirSettingsAndAnAddressNowhere() {
    try (MockedStatic<LinkProviderUtils> links = mockStatic(LinkProviderUtils.class)) {
      links.when(() -> LinkProviderUtils.getRedirectUrl("notification_settings", "me")).thenReturn("https://x.example/settings?a=1&b=2");
      assertEquals("https://x.example/settings?a=1&b=2", Jsoup.parse(page.toDone(MARY)).select("a").attr("href"));
      assertFalse(page.toDone(MARY).contains("mary"));
    }
    Document address = Jsoup.parse(page.toDone(ADDRESS));
    assertTrue(address.select("a, form").isEmpty());
    assertEquals("You no longer receive this newsletter.", address.select("p").text());
  }

  @Test
  void testThePageLoadsNothingAndReadsInThePlatformsLanguage() {
    when(locale.getLocale()).thenReturn(Locale.forLanguageTag("ar"));
    when(locale.getOrientation()).thenReturn(Orientation.RT);

    Document failure = Jsoup.parse(page.toFailure());

    assertEquals("ar", failure.select("html").attr("lang"));
    assertEquals("rtl", failure.select("html").attr("dir"));
    assertTrue(failure.select("script, link, img, [src]").isEmpty());
  }

  /** A default written in the code is only for a bundle that can't be read */
  @Test
  void testEachTextIsTheOneOfTheBundle() throws Exception {
    ResourceBundle bundle;
    try (var stream = getClass().getClassLoader().getResourceAsStream("locale/portlet/content/Content_en.properties")) {
      bundle = new PropertyResourceBundle(stream);
    }
    List<String> defaults = List.of(page.toConfirmation(MARY), page.toConfirmation(ADDRESS), page.toDone(ADDRESS), page.toNotFound(), page.toFailure());
    when(resourceBundleService.getResourceBundle(NewsletterUnsubscribePage.BUNDLE, Locale.ENGLISH)).thenReturn(bundle);

    assertEquals(defaults, List.of(page.toConfirmation(MARY), page.toConfirmation(ADDRESS), page.toDone(ADDRESS), page.toNotFound(), page.toFailure()));
    assertEquals(NewsletterCampaignComposer.UNSUBSCRIBE_LABEL, bundle.getString(NewsletterCampaignComposer.UNSUBSCRIBE_KEY));
    assertEquals(NewsletterCampaignComposer.UNSUBSCRIBE_USER_LABEL, bundle.getString(NewsletterCampaignComposer.UNSUBSCRIBE_USER_KEY));
    assertEquals(NewsletterCampaignComposer.UNSUBSCRIBE_ADDRESS_LABEL, bundle.getString(NewsletterCampaignComposer.UNSUBSCRIBE_ADDRESS_KEY));
  }

}
