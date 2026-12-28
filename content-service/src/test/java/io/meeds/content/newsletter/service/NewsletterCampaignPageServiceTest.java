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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.UserPortalConfigService;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.services.security.Identity;
import org.exoplatform.web.security.sso.SSOHelper;

import io.meeds.content.activitylist.model.ActivityListItemNumbers;
import io.meeds.content.activitylist.model.ActivityListSelection;
import io.meeds.content.activitylist.util.ActivityListNumbersUtils;
import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.ContentLinkReaderKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterCampaignReading;
import io.meeds.content.newsletter.model.NewsletterComposedLink;
import io.meeds.content.newsletter.model.NewsletterContentLinkReader;
import io.meeds.content.newsletter.model.NewsletterContentLinkVersions;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterDeliveryStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;
import io.meeds.content.newsletter.util.NewsletterContentLinkUtils;
import io.meeds.content.newsletter.util.NewsletterEmailSlotUtils;

@ExtendWith(MockitoExtension.class)
class NewsletterCampaignPageServiceTest {

  private static final String             USERNAME = "mary";

  private static final long               ID       = 3;

  private static final NewsletterCampaign SENDING  = campaign(94, 25, 1, CampaignStatus.SENDING);

  private static final NewsletterCampaign SECOND   = campaign(92, 24, 2, CampaignStatus.SENT);

  private static final NewsletterCampaign FIRST    = campaign(91, 24, 1, CampaignStatus.SENT);

  @Mock
  private NewsletterService               newsletterService;

  @Mock
  private NewsletterStorage               newsletterStorage;

  @Mock
  private NewsletterCampaignStorage       newsletterCampaignStorage;

  @Mock
  private NewsletterDeliveryStorage       newsletterDeliveryStorage;

  @Mock
  private NewsletterDeliveryChecker       newsletterDeliveryChecker;

  @Mock
  private UserPortalConfigService         userPortalConfigService;

  @Mock
  private UserACL                         userAcl;

  @Mock
  private SSOHelper                       ssoHelper;

  @Mock
  private Identity                        identity;

  @InjectMocks
  private NewsletterCampaignPageService   service;

  @BeforeEach
  void setUp() {
    lenient().when(userAcl.isAnonymousUser((String) null)).thenReturn(true);
    lenient().when(userAcl.getUserIdentity(USERNAME)).thenReturn(identity);
    lenient().when(userPortalConfigService.getMetaPortal()).thenReturn("dw");
    lenient().when(newsletterService.getReadableCampaigns("weekly", USERNAME)).thenReturn(List.of(SENDING, SECOND, FIRST));
    lenient().when(newsletterStorage.getNewsletter(ID)).thenReturn(newsletter());
    lenient().when(newsletterCampaignStorage.getEmail(anyLong())).thenReturn(new NewsletterEmailContent("s", "<p>x</p>", "x"));
    lenient().when(newsletterStorage.getCampaignAudience(anyLong())).thenReturn(List.of(new NewsletterAudience(NewsletterAudienceKind.ALL_USERS, null)));
    lenient().when(newsletterCampaignStorage.getPageNumbers(anyLong(), any())).thenAnswer(call -> call.<Supplier<?>> getArgument(1).get());
  }

  @Test
  void testACampaignIsNamedByItsDayAndItsRankWrittenOneWayOnly() throws Exception {
    assertEquals(FIRST, read("2026-12-24").campaign());
    assertEquals(SECOND, read("2026-12-24-2").campaign());
    assertEquals(SENDING, read(null).campaign());
    assertEquals("Weekly", read(null).newsletterName());
    for (String day : List.of("2026-12-24-1", "2026-12-24-02", "2026-12-24-3", "2026-12-23", "2026-12", "")) {
      assertThrows(ObjectNotFoundException.class, () -> read(day), day);
    }
  }

  /** The bar counts what the Newsletters app does, with the one that is read */
  @Test
  void testACampaignStillBeingSentIsListedOnItsOwnPageOnly() throws Exception {
    assertEquals(List.of(SECOND, FIRST), read("2026-12-24").campaigns());
    assertEquals(List.of(SENDING, SECOND, FIRST), read("2026-12-25").campaigns());
  }

  @Test
  void testWhatTheReaderMayNotReadOrThatIsDeletedMeanwhileIsNotFound() {
    assertThrows(ObjectNotFoundException.class, () -> service.getCampaign("other", null, USERNAME));
    assertThrows(ObjectNotFoundException.class, () -> service.getCampaign("weekly", "2026-12-24", null));
    when(newsletterCampaignStorage.getEmail(91)).thenReturn(null);
    assertThrows(ObjectNotFoundException.class, () -> read("2026-12-24"));
    when(newsletterStorage.getNewsletter(ID)).thenReturn(null);
    assertThrows(ObjectNotFoundException.class, () -> read("2026-12-24-2"));
  }

  @Test
  void testAUserGetsTheTitleOfAContentTheyMayOpenAndAPublicPageTheOneAnyoneOpens() throws Exception {
    when(newsletterCampaignStorage.getEmail(91)).thenReturn(emailWithLink());
    when(newsletterDeliveryStorage.getLinkReaders(91)).thenReturn(List.of(new NewsletterContentLinkReader("notes", "9", ContentLinkReaderKind.GROUP, "/spaces/a"),
                                                                          new NewsletterContentLinkReader("notes", "9", ContentLinkReaderKind.ADDRESS, "")));
    assertEquals("(mark)", read("2026-12-24").html());
    when(identity.isMemberOf("/spaces/a")).thenReturn(true);
    assertEquals("<a href=\"https://users\" rel=\"noopener noreferrer\">Title</a>", read("2026-12-24").html());

    when(newsletterStorage.getCampaignAudience(91)).thenReturn(List.of(new NewsletterAudience(NewsletterAudienceKind.PUBLIC, null)));
    assertEquals("<a href=\"https://open\" rel=\"noopener noreferrer\">Title</a>", read("2026-12-24").html());
    when(newsletterService.getReadableCampaigns("weekly", null)).thenReturn(List.of(FIRST));
    assertEquals("<a href=\"https://open\" rel=\"noopener noreferrer\">Title</a>", service.getCampaign("weekly", null, null).html());
  }

  @Test
  void testThePageShowsTheNumbersOfNowAndNoLinkToItselfNorToUnsubscribe() throws Exception {
    String html = ActivityListNumbersUtils.toSlot("news", "7", "{0} reactions") + NewsletterEmailSlotUtils.toPageLinkSlot("Read")
        + NewsletterEmailSlotUtils.toUnsubscribeSlot("Unsubscribe", "{0} by email", "{0} this one");
    when(newsletterCampaignStorage.getEmail(91)).thenReturn(new NewsletterEmailContent("s", html, ""));
    when(newsletterDeliveryChecker.readPageNumbers(91)).thenReturn(Map.of(new ActivityListSelection("news", "7"), new ActivityListItemNumbers(30, 9)));

    assertEquals("30 reactions", read("2026-12-24").html());
  }

  @Test
  void testAUserOpensItInTheirDefaultSiteWhetherTheyMayReadItOrNot() {
    PortalConfig site = site(PortalConfig.PORTAL_TYPE, "intranet");
    when(userPortalConfigService.getDefaultSite(USERNAME)).thenReturn(site);
    assertEquals("/portal/intranet/newsletter/weekly/2026-12-24", service.getPageAddress("weekly", "2026-12-24", USERNAME));
    assertEquals("/portal/intranet/newsletter/other", service.getPageAddress("other", null, USERNAME));

    PortalConfig space = site(PortalConfig.GROUP_TYPE, "/spaces/a");
    when(userPortalConfigService.getDefaultSite(USERNAME)).thenReturn(space);
    assertEquals("/portal/dw/newsletter/weekly", service.getPageAddress("weekly", null, USERNAME));
    when(userPortalConfigService.getDefaultSite(USERNAME)).thenReturn(null);
    assertEquals("/portal/dw/newsletter/weekly", service.getPageAddress("weekly", null, USERNAME));
  }

  /** Nothing tells a visitor a campaign they may not read from one that does not exist */
  @Test
  void testAVisitorOpensAPublicCampaignInThePublicSiteAndSignsInForAnyOther() {
    String login = "/portal/login?initialURI=%2Fportal%2Fdw%2Fnewsletter%2Fweekly%2F2026-12-24";
    when(newsletterService.getReadableCampaigns(nullable(String.class), nullable(String.class))).thenReturn(List.of(FIRST));
    assertEquals(login, service.getPageAddress("weekly", "2026-12-24", null));

    PortalConfig site = site(PortalConfig.PORTAL_TYPE, "public");
    when(userPortalConfigService.getDefaultSite(null)).thenReturn(site);
    assertEquals("/portal/public/newsletter/weekly/2026-12-24", service.getPageAddress("weekly", "2026-12-24", null));
    assertEquals("/portal/public/newsletter/weekly", service.getPageAddress("weekly", null, null));

    when(newsletterService.getReadableCampaigns(nullable(String.class), nullable(String.class))).thenReturn(List.of());
    assertEquals(login, service.getPageAddress("weekly", "2026-12-24", null));
  }

  @Test
  void testAPlatformWithItsOwnSignInIsGivenThePageToo() {
    when(ssoHelper.isSSOEnabled()).thenReturn(true);
    when(ssoHelper.skipJSPRedirection()).thenReturn(true, false);
    when(ssoHelper.getSSORedirectURLSuffix()).thenReturn("/sso");
    assertEquals("/portal/sso?initialURI=%2Fportal%2Fdw%2Fnewsletter%2Fweekly", service.getPageAddress("weekly", null, null));
    assertEquals("/portal/login?initialURI=%2Fportal%2Fdw%2Fnewsletter%2Fweekly", service.getPageAddress("weekly", null, null));
  }

  private NewsletterCampaignReading read(String day) throws ObjectNotFoundException {
    return service.getCampaign("weekly", day, USERNAME);
  }

  private static NewsletterEmailContent emailWithLink() {
    NewsletterContentLinkVersions versions = new NewsletterContentLinkVersions("notes", "9", "(mark)", "Title", "https://users", "https://open");
    return NewsletterContentLinkUtils.toStoredEmail(new NewsletterEmailContent("s", "ref-1", "ref-1"),
                                                    List.of(new NewsletterComposedLink("ref-1", versions, List.of())));
  }

  private static PortalConfig site(String type, String name) {
    return new PortalConfig(type, name);
  }

  private static NewsletterCampaign campaign(long id, int day, int suffix, CampaignStatus status) {
    return new NewsletterCampaign(id, ID, CampaignKind.CAMPAIGN, LocalDate.of(2026, 12, day), suffix, "r" + id, status, null, Instant.EPOCH);
  }

  private static Newsletter newsletter() {
    return new Newsletter(ID, "Weekly", "This week", "weekly", NewsletterAudienceType.ALL_USERS, 1, 0, 5, NewsletterStatus.DRAFT, false, Instant.EPOCH, Instant.EPOCH, null);
  }

}
