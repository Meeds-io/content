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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.meeds.content.activitylist.constant.ActivityListAudienceKind;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.exoplatform.commons.utils.CommonsUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.api.notification.model.UserSetting;
import org.exoplatform.commons.api.notification.service.setting.PluginSettingService;
import org.exoplatform.commons.api.notification.service.setting.UserSettingService;
import org.exoplatform.commons.notification.channel.MailChannel;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.resources.LocaleConfig;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.content.activitylist.model.ActivityListAudience;
import io.meeds.content.activitylist.model.ActivityListItemAccess;
import io.meeds.content.activitylist.model.ActivityListItemNumbers;
import io.meeds.content.activitylist.model.ActivityListSelection;
import io.meeds.content.activitylist.service.ActivityListService;
import io.meeds.content.activitylist.util.ActivityListNumbersUtils;
import io.meeds.content.newsletter.constant.CampaignItemAccess;
import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.ContentLinkReaderKind;
import io.meeds.content.newsletter.constant.DeliveryRecipientType;
import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAddressedEmail;
import io.meeds.content.newsletter.model.NewsletterApprovalReading;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterCampaignItem;
import io.meeds.content.newsletter.model.NewsletterComposedLink;
import io.meeds.content.newsletter.model.NewsletterContentLinkReader;
import io.meeds.content.newsletter.model.NewsletterContentLinkVersions;
import io.meeds.content.newsletter.model.NewsletterDelivery;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.model.NewsletterNarrowing;
import io.meeds.content.newsletter.model.NewsletterPreparation;
import io.meeds.content.newsletter.model.NewsletterRecipientCheck;
import io.meeds.content.newsletter.model.NewsletterSending;
import io.meeds.content.newsletter.plugin.NewsletterCampaignPlugin;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterDeliveryStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;
import io.meeds.content.newsletter.util.NewsletterContentLinkUtils;
import io.meeds.content.newsletter.util.NewsletterEmailSlotUtils;
import io.meeds.layout.model.AudienceAccess;
import io.meeds.social.cms.model.ContentLinkReaders;
import io.meeds.social.cms.plugin.ContentLinkPlugin;
import io.meeds.social.cms.service.ContentLinkPluginService;

@ExtendWith(MockitoExtension.class)
class NewsletterDeliveryCheckerTest {

  private static final long                        ID       = 3;

  private static final long                        CAMPAIGN = 90;

  private static final long                        REQUESTER = 7;

  private static final NewsletterDelivery          TO_USER  = new NewsletterDelivery(1, CAMPAIGN, DeliveryRecipientType.USER, 11);

  private static final NewsletterDelivery          TO_EMAIL = new NewsletterDelivery(2, CAMPAIGN, DeliveryRecipientType.EMAIL, 11);

  private static final List<NewsletterAudience>    AUDIENCE = List.of(new NewsletterAudience(NewsletterAudienceKind.SPACE, "5"));

  private static final NewsletterEmailContent      EMAIL    =
                                                         NewsletterContentLinkUtils.toStoredEmail(new NewsletterEmailContent("s", "ref-1", "ref-1"),
                                                                                                  List.of(new NewsletterComposedLink("ref-1",
                                                                                                                                     new NewsletterContentLinkVersions("notes",
                                                                                                                                                                       "9",
                                                                                                                                                                       "(mark)",
                                                                                                                                                                       "Title",
                                                                                                                                                                       "https://users",
                                                                                                                                                                       "https://open"),
                                                                                                                                     List.of())));

  private static final NewsletterContentLinkReader GROUP    = new NewsletterContentLinkReader("notes", "9", ContentLinkReaderKind.GROUP, "/spaces/a");

  private static final NewsletterContentLinkReader EVERYONE = new NewsletterContentLinkReader("notes", "9", ContentLinkReaderKind.ALL_USERS, "");

  private static final NewsletterContentLinkReader ADDRESS  = new NewsletterContentLinkReader("notes", "9", ContentLinkReaderKind.ADDRESS, "");

  private static final String                      NAME     = "Weekly";

  private static final String                      DOMAIN   = StringUtils.removeEnd(CommonsUtils.getCurrentDomain(), "/");

  private static final String                      PATH     = "/newsletter/weekly/2026-12-24";

  private static final String                      PAGE     = DOMAIN + PATH;

  private static final String                      SECRET   = "c2VjcmV0";

  private static final ActivityListSelection       ARTICLE  = new ActivityListSelection("news", "7");

  @Mock
  private NewsletterService                        newsletterService;

  @Mock
  private NewsletterRecipientsService              newsletterRecipientsService;

  @Mock
  private NewsletterStorage                        newsletterStorage;

  @Mock
  private NewsletterCampaignStorage                newsletterCampaignStorage;

  @Mock
  private NewsletterDeliveryStorage                newsletterDeliveryStorage;

  @Mock
  private ActivityListService                      activityListService;

  @Mock
  private ContentLinkPluginService                 contentLinkPluginService;

  @Mock
  private LocaleConfigService                      localeConfigService;

  @Mock
  private PluginSettingService                     pluginSettingService;

  @Mock
  private UserSettingService                       userSettingService;

  @Mock
  private IdentityManager                          identityManager;

  @Mock
  private SpaceService                             spaceService;

  @Mock
  private UserACL                                  userAcl;

  @Mock
  private ContentLinkPlugin                        contentLinkPlugin;

  @Mock
  private org.exoplatform.services.security.Identity aclIdentity;

  @Mock
  private UserSetting                              setting;

  @InjectMocks
  private NewsletterDeliveryChecker                checker;

  private final Identity                           mary     = new Identity("organization", "mary");

  private final Space                              space    = new Space();

  @BeforeEach
  void setUp() {
    mary.setId("11");
    mary.setProfile(new Profile(mary));
    mary.getProfile().setProperty(Profile.EMAIL, "mary@example.com");
    lenient().when(identityManager.getIdentity(11L)).thenReturn(mary);
    lenient().when(userAcl.getUserIdentity("mary")).thenReturn(aclIdentity);
    lenient().when(newsletterService.isInAudience(AUDIENCE, aclIdentity, "mary")).thenReturn(true);
    lenient().when(pluginSettingService.isChannelActive(MailChannel.ID)).thenReturn(true);
    lenient().when(userSettingService.get("mary")).thenReturn(setting);
    lenient().when(setting.isEnabled()).thenReturn(true);
    lenient().when(setting.isChannelGloballyActive(MailChannel.ID)).thenReturn(true);
    lenient().when(pluginSettingService.isActive(MailChannel.ID, NewsletterCampaignPlugin.ID)).thenReturn(true);
    lenient().when(userSettingService.isChannelPluginStoredActive("mary", MailChannel.ID, NewsletterCampaignPlugin.ID)).thenReturn(true);
    lenient().when(newsletterCampaignStorage.getLinksSecret(CAMPAIGN)).thenReturn(SECRET);
    lenient().when(spaceService.getSpaceById(5L)).thenReturn(space);
    lenient().when(newsletterStorage.getSubscribedAddress(11)).thenReturn("ext@example.com");
    LocaleConfig locale = mock(LocaleConfig.class);
    lenient().when(locale.getLocale()).thenReturn(Locale.FRENCH);
    lenient().when(localeConfigService.getDefaultLocaleConfig()).thenReturn(locale);
    lenient().when(contentLinkPluginService.getPlugin("notes")).thenReturn(contentLinkPlugin);
    lenient().when(newsletterStorage.getCampaign(CAMPAIGN)).thenReturn(campaign(CampaignStatus.SENDING));
    lenient().when(newsletterStorage.getNewsletter(ID)).thenReturn(newsletter(false));
    lenient().when(newsletterStorage.getCampaignAudience(CAMPAIGN)).thenReturn(AUDIENCE);
    lenient().when(newsletterRecipientsService.getCampaignEditor(any(), eq(REQUESTER))).thenReturn("editor");
    lenient().when(newsletterCampaignStorage.getPreparation(CAMPAIGN)).thenReturn(new NewsletterPreparation(CAMPAIGN, ID, CampaignKind.CAMPAIGN, REQUESTER, "s", null, null));
    lenient().when(newsletterRecipientsService.getCampaignAccess(AUDIENCE, "editor")).thenReturn(AudienceAccess.everyUserRecipient(_ -> true));
  }

  @Test
  void testAUserGetsTheTitleOfALinkOnlyWhileAStoredReaderAdmitsThem() {
    assertEquals("mary@example.com", email(TO_USER, sending(List.of(EVERYONE))).address());
    assertEquals("Title (https://users)", text(TO_USER, EVERYONE));
    assertEquals("(mark)", text(TO_USER, GROUP));
    when(aclIdentity.isMemberOf("/spaces/a")).thenReturn(true);
    assertEquals("Title (https://users)", text(TO_USER, GROUP));
    assertEquals("(mark)", text(TO_USER, ADDRESS));
    assertEquals("(mark)", text(TO_USER));
    assertEquals("(mark)", text(TO_USER, new NewsletterContentLinkReader("notes", "8", ContentLinkReaderKind.ALL_USERS, "")));
  }

  @Test
  void testAnAddressGetsTheTitleOfALinkOnlyWhenItOpensWithNoSignIn() {
    assertEquals("ext@example.com", email(TO_EMAIL, sending(List.of())).address());
    assertEquals("Title (https://open)", text(TO_EMAIL, ADDRESS));
    assertEquals("(mark)", text(TO_EMAIL, GROUP, EVERYONE));
  }

  @Test
  void testAUserWhoNoLongerReceivesItIsSkipped() {
    NewsletterSending sending = sending(List.of());
    assertNotNull(email(TO_USER, sending));

    mary.setEnable(false);
    assertNull(email(TO_USER, sending));
    mary.setEnable(true);
    mary.setDeleted(true);
    assertNull(email(TO_USER, sending));
    mary.setDeleted(false);

    when(newsletterService.isInAudience(AUDIENCE, aclIdentity, "mary")).thenReturn(false, true);
    assertNull(email(TO_USER, sending));
    when(pluginSettingService.isChannelActive(MailChannel.ID)).thenReturn(false, true);
    assertNull(email(TO_USER, sending));
    when(setting.isEnabled()).thenReturn(false, true);
    assertNull(email(TO_USER, sending));
    when(setting.isChannelGloballyActive(MailChannel.ID)).thenReturn(false, true);
    assertNull(email(TO_USER, sending));
    // A failed read is no refusal: the delivery is tried again, with its onsite notification
    when(userSettingService.get("mary")).thenReturn(null, setting);
    assertThrows(IllegalStateException.class, () -> checker.check(TO_USER, sending));
    mary.getProfile().setProperty(Profile.EMAIL, "not an address");
    assertNull(email(TO_USER, sending));
    mary.getProfile().setProperty(Profile.EMAIL, "mary@example.com");
    assertNotNull(email(TO_USER, sending));

    when(userAcl.getUserIdentity("mary")).thenReturn(null);
    assertNull(email(TO_USER, sending));
    when(identityManager.getIdentity(11L)).thenReturn(null);
    assertNull(email(TO_USER, sending));
  }

  @Test
  void testAUserWhoCantOpenAListedItemIsSkipped() {
    assertNotNull(email(TO_USER, sending(List.of(), item(CampaignItemAccess.ALL_USERS, 0, true))));
    assertNull(email(TO_USER, sending(List.of(), item(CampaignItemAccess.ALL_USERS, 0, false), item(CampaignItemAccess.NO_USER, 0, false))));

    NewsletterSending toSpace = sending(List.of(), item(CampaignItemAccess.SPACE, 5, false));
    assertNull(email(TO_USER, toSpace));
    when(spaceService.isMember(space, "mary")).thenReturn(true);
    assertNotNull(email(TO_USER, toSpace));
    when(spaceService.isMember(space, "mary")).thenReturn(false);
    when(spaceService.isSuperManager("mary")).thenReturn(true);
    assertNotNull(email(TO_USER, toSpace));
    assertNull(email(TO_USER, sending(List.of(), item(CampaignItemAccess.SPACE, 6, false))));
  }

  @Test
  void testAnAddressThatUnsubscribedOrWhoseItemsAreClosedIsSkipped() {
    assertNotNull(email(TO_EMAIL, sending(List.of(), item(CampaignItemAccess.SPACE, 5, false))));
    assertNull(email(TO_EMAIL, sending(List.of(), item(CampaignItemAccess.ALL_USERS, 0, true))));
    when(newsletterStorage.getSubscribedAddress(11)).thenReturn(null);
    assertNull(email(TO_EMAIL, sending(List.of())));
  }

  @Test
  void testAnItemIsOnlyEverNarrowed() {
    NewsletterCampaignItem open = item(CampaignItemAccess.ALL_USERS, 0, false);
    NewsletterCampaignItem inSpace = item(CampaignItemAccess.SPACE, 5, false);
    NewsletterCampaignItem closed = item(CampaignItemAccess.NO_USER, 0, true);

    assertNarrowed(open, ActivityListItemAccess.ALL_USERS, null);
    assertNarrowed(open, null, null);
    assertNarrowed(open, ActivityListItemAccess.ofSpace(5), open.narrowedTo(CampaignItemAccess.SPACE, 5));
    assertNarrowed(open, ActivityListItemAccess.NO_USER, open.narrowedTo(CampaignItemAccess.NO_USER, 0));
    assertNarrowed(inSpace, ActivityListItemAccess.ALL_USERS, null);
    assertNarrowed(inSpace, ActivityListItemAccess.ofSpace(5), null);
    assertNarrowed(inSpace, ActivityListItemAccess.ofSpace(6), inSpace.narrowedTo(CampaignItemAccess.NO_USER, 0));
    assertNarrowed(closed, ActivityListItemAccess.ofSpace(5), null);

    when(activityListService.getItemAccess(any())).thenThrow(new IllegalStateException("database down"));
    assertThrows(IllegalStateException.class, () -> checker.readNarrowing(CAMPAIGN));
  }

  /** With no user recipient, the addresses get what the last editor can open, whatever the platform's users can */
  @Test
  void testAnItemItsLastEditorCantOpenAnyMoreIsClosedToAddresses() {
    ActivityListSelection selection = new ActivityListSelection("news", "7");
    when(newsletterRecipientsService.getCampaignAccess(AUDIENCE, "editor")).thenReturn(AudienceAccess.editor("editor"));
    when(newsletterDeliveryStorage.getItems(CAMPAIGN)).thenReturn(List.of(item(CampaignItemAccess.ALL_USERS, 0, false)));
    when(activityListService.getItemAccess(selection)).thenReturn(ActivityListItemAccess.ofSpace(5));
    when(activityListService.isItemOpen(selection, ActivityListAudience.lastEditor("editor"))).thenReturn(true, false);

    assertEquals(new NewsletterNarrowing(List.of(item(CampaignItemAccess.ALL_USERS, 0, false).narrowedTo(CampaignItemAccess.SPACE, 5)), List.of(), List.of()), checker.readNarrowing(CAMPAIGN));
    assertEquals(List.of(1L), checker.readNarrowing(CAMPAIGN).closed());
  }

  /** Deleted during a turn, a campaign or its newsletter leaves nothing to narrow: the turn then finds it is no longer sent */
  @Test
  void testACampaignThatIsGoneOrWhoseNewsletterIsNarrowsNothing() {
    when(newsletterDeliveryStorage.getItems(CAMPAIGN)).thenReturn(List.of(item(CampaignItemAccess.ALL_USERS, 0, false)));
    when(newsletterStorage.getNewsletter(ID)).thenReturn(null);
    assertTrue(checker.readNarrowing(CAMPAIGN).isEmpty());
    assertNull(checker.readSending(CAMPAIGN));

    when(newsletterCampaignStorage.getPreparation(CAMPAIGN)).thenReturn(null);
    when(newsletterStorage.getCampaign(CAMPAIGN)).thenReturn(null);
    assertTrue(checker.readNarrowing(CAMPAIGN).isEmpty());
    assertNull(checker.readSending(CAMPAIGN));
  }

  @Test
  void testAReaderTheContentNoLongerNamesIsRemoved() {
    when(newsletterDeliveryStorage.getLinkReaders(CAMPAIGN)).thenReturn(List.of(EVERYONE, GROUP, ADDRESS));

    assertClosed(new ContentLinkReaders(true, null, "Title", "/open"));
    assertClosed(new ContentLinkReaders(true, null, "Title", null), ADDRESS);
    assertClosed(new ContentLinkReaders(false, List.of("/spaces/a"), "Title", null), EVERYONE, ADDRESS);
    assertClosed(new ContentLinkReaders(false, List.of("/spaces/b"), "Title", "/open"), EVERYONE, GROUP);
    verify(contentLinkPlugin, times(4)).getReaders("9", Locale.FRENCH);

    when(contentLinkPlugin.getReaders("9", Locale.FRENCH)).thenThrow(new IllegalStateException("storage"));
    assertEquals(List.of(EVERYONE, GROUP, ADDRESS), checker.readNarrowing(CAMPAIGN).readers());
    when(contentLinkPluginService.getPlugin("notes")).thenThrow(new IllegalStateException("no plugin"));
    assertEquals(List.of(EVERYONE, GROUP, ADDRESS), checker.readNarrowing(CAMPAIGN).readers());
  }

  @Test
  void testNothingIsSentOfACampaignThatEndedOrWhoseNewsletterWasDeleted() {
    when(newsletterCampaignStorage.getEmail(CAMPAIGN)).thenReturn(EMAIL);
    assertEquals(sending(List.of()), checker.readSending(CAMPAIGN));

    when(newsletterStorage.getNewsletter(ID)).thenReturn(newsletter(true));
    assertNull(checker.readSending(CAMPAIGN));
    when(newsletterStorage.getNewsletter(ID)).thenReturn(newsletter(false));
    when(newsletterStorage.getCampaign(CAMPAIGN)).thenReturn(campaign(CampaignStatus.SENT));
    assertNull(checker.readSending(CAMPAIGN));
    when(newsletterStorage.getCampaign(CAMPAIGN)).thenReturn(null);
    assertNull(checker.readSending(CAMPAIGN));
  }

  /** Deleted between two emails of a batch, the newsletter reaches nobody more */
  @Test
  void testAnEmailOfABatchDoesNotLeaveOnceItsCampaignEndedOrItsNewsletterWasDeleted() {
    NewsletterSending sending = sending(List.of());
    assertNotNull(email(TO_USER, sending));

    when(newsletterStorage.getNewsletter(ID)).thenReturn(newsletter(true));
    assertNull(email(TO_USER, sending));
    when(newsletterStorage.getNewsletter(ID)).thenReturn(newsletter(false));
    assertNotNull(email(TO_USER, sending));
    when(newsletterStorage.getCampaign(CAMPAIGN)).thenReturn(campaign(CampaignStatus.CANCELLED));
    assertNull(email(TO_USER, sending));
  }

  @Test
  void testAUserAndAnyoneOnAPublicNewsletterGetTheLinkToThePageAndOtherAddressesNone() {
    NewsletterEmailContent email = new NewsletterEmailContent("s", "<p>x</p>" + NewsletterEmailSlotUtils.toPageLinkSlot("Read"), "x");
    NewsletterSending toUsers = new NewsletterSending(AUDIENCE, email, List.of(), List.of(), NAME, DOMAIN, PATH, SECRET);
    assertTrue(email(TO_USER, toUsers).email().html().contains("<a href=\"" + PAGE + "\" rel=\"noopener noreferrer\">Read</a>"));
    assertEquals("x\n\nRead: " + PAGE, email(TO_USER, toUsers).email().text());
    assertEquals(new NewsletterEmailContent("s", "<p>x</p>", "x"), email(TO_EMAIL, toUsers).email());

    NewsletterSending toAnyone = new NewsletterSending(List.of(new NewsletterAudience(NewsletterAudienceKind.PUBLIC, null)), email, List.of(), List.of(), NAME, DOMAIN, PATH, SECRET);
    assertEquals("x\n\nRead: " + PAGE, email(TO_EMAIL, toAnyone).email().text());
  }

  @Test
  void testAnEmailShowsTheNumbersOfItsSending() {
    String slot = ActivityListNumbersUtils.toSlot("news", "7", "{0} & {1}");
    NewsletterEmailContent email = new NewsletterEmailContent("s", slot, slot);
    NewsletterCampaignItem item = item(CampaignItemAccess.ALL_USERS, 0, false).withNumbers(new ActivityListItemNumbers(24, 8));
    NewsletterSending sending = new NewsletterSending(AUDIENCE, email, List.of(item), List.of(), NAME, DOMAIN, PATH, SECRET);

    assertEquals(new NewsletterEmailContent("s", "24 &amp; 8", "24 & 8"), email(TO_USER, sending).email());
    assertEquals(new NewsletterEmailContent("s", "24 &amp; 8", "24 & 8"), email(TO_EMAIL, sending).email());
    verify(activityListService, never()).getItemNumbers(any());
  }

  @Test
  void testThePageShowsTheCurrentNumbersOfAnItemWhileItIsAsOpenAsStored() {
    when(activityListService.getItemNumbers(ARTICLE)).thenReturn(new ActivityListItemNumbers(30, 9));

    assertPageNumbers(30, CampaignItemAccess.ALL_USERS, 0, false, ActivityListItemAccess.ALL_USERS);
    assertPageNumbers(24, CampaignItemAccess.ALL_USERS, 0, false, ActivityListItemAccess.ofSpace(5));
    assertPageNumbers(24, CampaignItemAccess.ALL_USERS, 0, false, ActivityListItemAccess.NO_USER);
    assertPageNumbers(30, CampaignItemAccess.SPACE, 5, false, ActivityListItemAccess.ofSpace(5));
    assertPageNumbers(24, CampaignItemAccess.SPACE, 5, false, ActivityListItemAccess.ofSpace(6));
    assertPageNumbers(24, CampaignItemAccess.SPACE, 5, true, ActivityListItemAccess.ofSpace(5));
  }

  /** What a Public campaign lists is what its last editor may open */
  @Test
  void testThePageOfAPublicCampaignShowsCurrentNumbersWhileItsLastEditorOpensTheItem() {
    when(newsletterRecipientsService.getCampaignAccess(AUDIENCE, "editor")).thenReturn(AudienceAccess.editor("editor"));
    when(activityListService.getItemNumbers(ARTICLE)).thenReturn(new ActivityListItemNumbers(30, 9));
    when(activityListService.isItemOpen(ARTICLE, ActivityListAudience.lastEditor("editor"))).thenReturn(true, false);

    assertPageNumbers(30, CampaignItemAccess.NO_USER, 0, false, ActivityListItemAccess.NO_USER);
    assertPageNumbers(24, CampaignItemAccess.NO_USER, 0, false, ActivityListItemAccess.NO_USER);
  }

  @Test
  void testThePageShowsNoNumbersOfAnItemThatIsGoneAndTheStoredOnesWhenItCantBeRead() {
    NewsletterCampaignItem item = item(CampaignItemAccess.ALL_USERS, 0, true).withNumbers(new ActivityListItemNumbers(24, 8));
    when(newsletterDeliveryStorage.getItems(CAMPAIGN)).thenReturn(List.of(item));
    assertTrue(checker.readPageNumbers(CAMPAIGN).isEmpty());

    when(activityListService.getItemNumbers(ARTICLE)).thenThrow(new IllegalStateException("storage"));
    assertEquals(Map.of(ARTICLE, new ActivityListItemNumbers(24, 8)), checker.readPageNumbers(CAMPAIGN));

    when(newsletterDeliveryStorage.getItems(CAMPAIGN)).thenReturn(List.of(item.withNumbers(null)));
    assertTrue(checker.readPageNumbers(CAMPAIGN).isEmpty());
  }

  /** Read again, an item restricted during the sending is as open as it is stored: its page still keeps to the numbers of the sending */
  @Test
  void testThePageOfAPublicCampaignKeepsTheNumbersOfAnItemRestrictedDuringItsSending() {
    NewsletterCampaignItem item = item(CampaignItemAccess.ALL_USERS, 0, false).withNumbers(new ActivityListItemNumbers(24, 8));
    when(newsletterRecipientsService.getCampaignAccess(AUDIENCE, "editor")).thenReturn(AudienceAccess.editor("editor"));
    when(newsletterDeliveryStorage.getItems(CAMPAIGN)).thenReturn(List.of(item));
    when(activityListService.getItemAccess(ARTICLE)).thenReturn(ActivityListItemAccess.ofSpace(5));
    when(activityListService.isItemOpen(ARTICLE, ActivityListAudience.lastEditor("editor"))).thenReturn(true);
    when(activityListService.getItemNumbers(ARTICLE)).thenReturn(new ActivityListItemNumbers(30, 9));
    NewsletterNarrowing narrowing = checker.readNarrowing(CAMPAIGN);
    assertTrue(narrowing.closed().isEmpty());

    when(newsletterDeliveryStorage.getItems(CAMPAIGN)).thenReturn(narrowing.items());
    assertEquals(Map.of(ARTICLE, new ActivityListItemNumbers(24, 8)), checker.readPageNumbers(CAMPAIGN));
  }

  /**
   * Before its approval each content a campaign that waits lists is asked of
   * the Activity List's rule for a content already listed, for every user
   * recipient of its own audience, whose memberships are those of now. When
   * all pass, the numbers are read of the contents its email shows some of,
   * and the readers its content links no longer admit are named.
   */
  @Test
  void testAWaitingCampaignWhoseContentsAllPassIsReadWithItsNumbersAndItsClosedReaders() {
    NewsletterCampaignItem article = item(CampaignItemAccess.ALL_USERS, 0, false);
    NewsletterCampaignItem post = new NewsletterCampaignItem(2, "activity", "12", CampaignItemAccess.SPACE, 5, false);
    NewsletterCampaignItem orphan = new NewsletterCampaignItem(3, "news", "8", CampaignItemAccess.ALL_USERS, 0, false);
    when(newsletterDeliveryStorage.getItems(CAMPAIGN)).thenReturn(List.of(article, post, orphan));
    when(newsletterRecipientsService.getCampaignAccess(AUDIENCE, "editor")).thenReturn(AudienceAccess.everyUserRecipient(spaceId -> spaceId == 5));
    ArgumentCaptor<ActivityListAudience> audience = ArgumentCaptor.forClass(ActivityListAudience.class);
    when(activityListService.isItemListed(any(), audience.capture())).thenReturn(true);
    String email = ActivityListNumbersUtils.toSlot("news", "7", "{0} & {1}") + ActivityListNumbersUtils.toSlot("news", "8", "{0} & {1}");
    when(newsletterCampaignStorage.getEmail(CAMPAIGN)).thenReturn(new NewsletterEmailContent("s", email, email));
    // The numbers of the post exist: its email shows none, so they are not read
    lenient().when(activityListService.getItemNumbers(post.toSelection())).thenReturn(new ActivityListItemNumbers(3, 1));
    when(activityListService.getItemNumbers(ARTICLE)).thenReturn(new ActivityListItemNumbers(24, 8));
    // Its article is there, the activity that counts its reactions no longer is
    when(activityListService.getItemNumbers(orphan.toSelection())).thenReturn(null);
    when(newsletterDeliveryStorage.getLinkReaders(CAMPAIGN)).thenReturn(List.of(EVERYONE, GROUP));
    when(contentLinkPlugin.getReaders("9", Locale.FRENCH)).thenReturn(new ContentLinkReaders(false, List.of("/spaces/a"), "Title", null));

    NewsletterApprovalReading reading = checker.readApproval(CAMPAIGN, "editor");

    assertEquals(new NewsletterApprovalReading(false, List.of(article.withNumbers(new ActivityListItemNumbers(24, 8))), List.of(EVERYONE)), reading);
    // Each content is asked of the Activity List's rule for a content already listed, for every user recipient of the campaign's own audience
    verify(activityListService).isItemListed(eq(ARTICLE), any());
    verify(activityListService).isItemListed(eq(post.toSelection()), any());
    verify(activityListService).isItemListed(eq(orphan.toSelection()), any());
    for (ActivityListAudience asked : audience.getAllValues()) {
      assertEquals(ActivityListAudienceKind.EVERY_USER_RECIPIENT, asked.kind());
      assertTrue(asked.recipientsAccess().noUserRecipientOutside(5));
      assertFalse(asked.recipientsAccess().noUserRecipientOutside(6));
    }
    // The email shows no number of the post
    verify(activityListService, never()).getItemNumbers(post.toSelection());
    verify(newsletterService, never()).canManage(anyLong(), anyString());
  }

  /**
   * A content that fails the Activity List's rule for a content already
   * listed, one of several being enough, is a campaign to compose again:
   * nothing else is read of it. The rule that only says whether a content is
   * open, which answers yes of one that no longer exists, is not the one
   * asked.
   */
  @Test
  void testAWaitingCampaignThatListsAContentNoLongerListedIsReadAsChanged() {
    NewsletterCampaignItem article = item(CampaignItemAccess.ALL_USERS, 0, false);
    NewsletterCampaignItem post = new NewsletterCampaignItem(2, "activity", "12", CampaignItemAccess.SPACE, 5, false);
    when(newsletterDeliveryStorage.getItems(CAMPAIGN)).thenReturn(List.of(article, post));
    lenient().when(activityListService.isItemListed(eq(ARTICLE), any())).thenReturn(true);
    lenient().when(activityListService.isItemOpen(any(), any())).thenReturn(true);
    lenient().when(activityListService.getItemAccess(any())).thenReturn(ActivityListItemAccess.ALL_USERS);

    when(activityListService.isItemListed(eq(post.toSelection()), any())).thenReturn(false);
    assertSame(NewsletterApprovalReading.CONTENT_CHANGED, checker.readApproval(CAMPAIGN, "editor"));
    verify(activityListService, never()).getItemNumbers(any());
    verify(newsletterDeliveryStorage, never()).getLinkReaders(CAMPAIGN);

    // Listed again: the campaign is read whole
    when(activityListService.isItemListed(eq(post.toSelection()), any())).thenReturn(true);
    assertFalse(checker.readApproval(CAMPAIGN, "editor").changed());
    verify(newsletterDeliveryStorage, times(1)).getLinkReaders(CAMPAIGN);
  }

  /**
   * To user recipients, a content fewer people may open than the campaign
   * stores is a campaign to compose again, though the Activity List still
   * lists it to every one of them: sent as stored, its first turn would
   * narrow it and skip the campaign's email addresses, or everyone for a
   * content moved to another space. One as open as stored, or more, passes.
   */
  @Test
  void testAWaitingCampaignToUsersWhoseContentNarrowedIsReadAsChanged() {
    lenient().when(activityListService.isItemListed(any(), any())).thenReturn(true);
    NewsletterCampaignItem toAll = item(CampaignItemAccess.ALL_USERS, 0, false);
    NewsletterCampaignItem toSpace = item(CampaignItemAccess.SPACE, 5, false);

    assertApproval(true, toAll, ActivityListItemAccess.ofSpace(5));
    assertApproval(true, toAll, ActivityListItemAccess.NO_USER);
    assertApproval(true, toSpace, ActivityListItemAccess.ofSpace(6));
    assertApproval(true, toSpace, ActivityListItemAccess.NO_USER);
    assertApproval(false, toAll, ActivityListItemAccess.ALL_USERS);
    assertApproval(false, toSpace, ActivityListItemAccess.ofSpace(5));
    assertApproval(false, toSpace, ActivityListItemAccess.ALL_USERS);

    // A Public or address-only campaign stores no access its recipients are checked against: only its last editor's right is asked
    when(newsletterRecipientsService.getCampaignAccess(AUDIENCE, "editor")).thenReturn(AudienceAccess.editor("editor"));
    assertApproval(false, toAll, ActivityListItemAccess.NO_USER);
  }

  private void assertApproval(boolean changed, NewsletterCampaignItem stored, ActivityListItemAccess current) {
    when(newsletterDeliveryStorage.getItems(CAMPAIGN)).thenReturn(List.of(stored));
    lenient().when(activityListService.getItemAccess(ARTICLE)).thenReturn(current);
    assertEquals(changed, checker.readApproval(CAMPAIGN, "editor").changed(), stored.access() + " -> " + current);
  }

  /** What a Public or address-only campaign lists is what who answers for its content may open */
  @Test
  void testAWaitingPublicCampaignIsReadAsItsLastEditor() {
    when(newsletterDeliveryStorage.getItems(CAMPAIGN)).thenReturn(List.of(item(CampaignItemAccess.NO_USER, 0, false)));
    when(newsletterRecipientsService.getCampaignAccess(AUDIENCE, "editor")).thenReturn(AudienceAccess.editor("editor"));
    when(activityListService.isItemListed(ARTICLE, ActivityListAudience.lastEditor("editor"))).thenReturn(true, false);

    assertEquals(new NewsletterApprovalReading(false, List.of(), List.of()), checker.readApproval(CAMPAIGN, "editor"));
    assertSame(NewsletterApprovalReading.CONTENT_CHANGED, checker.readApproval(CAMPAIGN, "editor"));
  }

  /** A campaign that lists no content has none that changed: only its content links are read again */
  @Test
  void testAWaitingCampaignThatListsNothingIsReadForItsContentLinksAlone() {
    when(newsletterDeliveryStorage.getItems(CAMPAIGN)).thenReturn(List.of());
    when(newsletterDeliveryStorage.getLinkReaders(CAMPAIGN)).thenReturn(List.of(EVERYONE, ADDRESS));
    when(contentLinkPlugin.getReaders("9", Locale.FRENCH)).thenReturn(new ContentLinkReaders(true, null, "Title", null));

    assertEquals(new NewsletterApprovalReading(false, List.of(), List.of(ADDRESS)), checker.readApproval(CAMPAIGN, "editor"));

    verify(newsletterRecipientsService, never()).getCampaignAccess(any(), anyString());
    verifyNoInteractions(activityListService);
  }

  /** A content that can't be read is the request's failure, never a content that changed: the campaign waits on */
  @Test
  void testAContentThatCantBeReadFailsTheReadingOfAWaitingCampaign() {
    when(newsletterDeliveryStorage.getItems(CAMPAIGN)).thenReturn(List.of(item(CampaignItemAccess.ALL_USERS, 0, false)));
    when(activityListService.isItemListed(eq(ARTICLE), any())).thenThrow(new IllegalStateException("storage"));

    assertThrows(IllegalStateException.class, () -> checker.readApproval(CAMPAIGN, "editor"));
  }

  private void assertPageNumbers(int reactions, CampaignItemAccess stored, long spaceId, boolean closedToAddresses, ActivityListItemAccess current) {
    when(newsletterDeliveryStorage.getItems(CAMPAIGN)).thenReturn(List.of(item(stored, spaceId, closedToAddresses).withNumbers(new ActivityListItemNumbers(24, 8))));
    lenient().when(activityListService.getItemAccess(ARTICLE)).thenReturn(current);
    assertEquals(reactions, checker.readPageNumbers(CAMPAIGN).get(ARTICLE).reactions());
  }

  private void assertNarrowed(NewsletterCampaignItem item, ActivityListItemAccess access, NewsletterCampaignItem narrowed) {
    when(newsletterDeliveryStorage.getItems(CAMPAIGN)).thenReturn(List.of(item));
    when(activityListService.getItemAccess(new ActivityListSelection("news", "7"))).thenReturn(access);
    NewsletterNarrowing narrowing = checker.readNarrowing(CAMPAIGN);
    assertEquals(narrowed == null ? List.of() : List.of(narrowed), narrowing.items());
    assertEquals(narrowed == null ? List.of() : List.of(1L), narrowing.closed());
    assertEquals(narrowed == null, narrowing.isEmpty());
  }

  private void assertClosed(ContentLinkReaders readers, NewsletterContentLinkReader... closed) {
    when(contentLinkPlugin.getReaders("9", Locale.FRENCH)).thenReturn(readers);
    assertEquals(List.of(closed), checker.readNarrowing(CAMPAIGN).readers());
  }

  /** The settings of the email channel stop the email alone: the onsite one follows its own */
  @Test
  void testAUserWhoGetsNoEmailIsStillNotified() {
    NewsletterSending sending = sending(List.of());
    assertEquals("mary", checker.check(TO_USER, sending).username());

    when(userSettingService.isChannelPluginStoredActive("mary", MailChannel.ID, NewsletterCampaignPlugin.ID)).thenReturn(false, true);
    assertEquals(new NewsletterRecipientCheck("mary", null), checker.check(TO_USER, sending));
    when(pluginSettingService.isActive(MailChannel.ID, NewsletterCampaignPlugin.ID)).thenReturn(false, true);
    assertEquals(new NewsletterRecipientCheck("mary", null), checker.check(TO_USER, sending));
    when(pluginSettingService.isChannelActive(MailChannel.ID)).thenReturn(false, true);
    assertEquals(new NewsletterRecipientCheck("mary", null), checker.check(TO_USER, sending));
    mary.getProfile().setProperty(Profile.EMAIL, null);
    assertEquals(new NewsletterRecipientCheck("mary", null), checker.check(TO_USER, sending));

    when(newsletterService.isInAudience(AUDIENCE, aclIdentity, "mary")).thenReturn(false);
    assertNull(checker.check(TO_USER, sending));
    assertNull(checker.check(TO_EMAIL, sending).username());
  }

  @Test
  void testEachRecipientHasTheirOwnUnsubscribeLinkSayingWhatItDoesForThem() {
    String slot = NewsletterEmailSlotUtils.toUnsubscribeSlot("Unsubscribe", "{0} by email.", "{0} this newsletter.");
    NewsletterSending sending = new NewsletterSending(AUDIENCE, new NewsletterEmailContent("s", slot, "x"), List.of(), List.of(), NAME, DOMAIN, PATH, SECRET);

    NewsletterAddressedEmail user = checker.check(TO_USER, sending).email();
    NewsletterAddressedEmail address = checker.check(TO_EMAIL, sending).email();

    assertEquals(DOMAIN + NewsletterUnsubscribeService.getPath(TO_USER, SECRET), user.unsubscribeAddress());
    assertEquals(DOMAIN + NewsletterUnsubscribeService.getPath(TO_EMAIL, SECRET), address.unsubscribeAddress());
    assertNotEquals(user.unsubscribeAddress(), address.unsubscribeAddress());
    assertEquals("x\n\nUnsubscribe by email.\n" + user.unsubscribeAddress(), user.email().text());
    assertEquals("x\n\nUnsubscribe this newsletter.\n" + address.unsubscribeAddress(), address.email().text());
    assertTrue(user.email().html().contains("href=\"" + user.unsubscribeAddress() + "\""), user.email().html());
  }

  private NewsletterAddressedEmail email(NewsletterDelivery delivery, NewsletterSending sending) {
    NewsletterRecipientCheck check = checker.check(delivery, sending);
    return check == null ? null : check.email();
  }

  private String text(NewsletterDelivery delivery, NewsletterContentLinkReader... readers) {
    NewsletterEmailContent email = email(delivery, sending(List.of(readers))).email();
    assertEquals(email.html().contains("Title"), email.text().contains("Title"), email.html());
    return email.text();
  }

  private static NewsletterSending sending(List<NewsletterContentLinkReader> readers, NewsletterCampaignItem... items) {
    return new NewsletterSending(AUDIENCE, EMAIL, List.of(items), readers, NAME, DOMAIN, PATH, SECRET);
  }

  private static NewsletterCampaignItem item(CampaignItemAccess access, long spaceId, boolean closedToAddresses) {
    return new NewsletterCampaignItem(1, "news", "7", access, spaceId, closedToAddresses);
  }

  private static NewsletterCampaign campaign(CampaignStatus status) {
    return new NewsletterCampaign(CAMPAIGN, ID, CampaignKind.CAMPAIGN, LocalDate.of(2026, 12, 24), 1, "click", status, null, Instant.EPOCH);
  }

  private static Newsletter newsletter(boolean deleted) {
    return new Newsletter(ID, "Weekly", "This week", "weekly", NewsletterAudienceType.SPACES, 1, 0, 5, NewsletterStatus.DRAFT, deleted, Instant.EPOCH, Instant.EPOCH, null);
  }

}
