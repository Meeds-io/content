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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.IdentityConstants;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.storage.NewsletterStorage;
import io.meeds.social.space.template.service.SpaceTemplateService;

@ExtendWith(MockitoExtension.class)
class NewsletterServiceTest {

  private static final String  USERNAME      = "mary";

  private static final long    USER_ID       = 7;

  private static final long    NEWSLETTER_ID = 3;

  private static final long    CAMPAIGN_ID   = 11;

  @Mock
  private NewsletterStorage    newsletterStorage;

  @Mock
  private UserACL              userAcl;

  @Mock
  private SpaceService         spaceService;

  @Mock
  private SpaceTemplateService spaceTemplateService;

  @Mock
  private IdentityManager      identityManager;

  @Mock
  private Identity             aclIdentity;

  @InjectMocks
  private NewsletterService    newsletterService;

  @BeforeEach
  void setUp() {
    lenient().when(userAcl.isAnonymousUser(anyString())).thenReturn(false);
    lenient().when(userAcl.isAnonymousUser(IdentityConstants.ANONIM)).thenReturn(true);
    lenient().when(userAcl.isAnonymousUser((String) null)).thenReturn(true);
    lenient().when(userAcl.getUserIdentity(USERNAME)).thenReturn(aclIdentity);
  }

  @Test
  void testPlatformAdministratorManagesEveryNewsletter() {
    when(userAcl.isAdministrator(aclIdentity)).thenReturn(true);

    assertTrue(newsletterService.canManage(newsletter(NewsletterAudienceType.ALL_USERS, 0), USERNAME));
    verify(newsletterStorage, never()).getManagingSpaceIds(anyLong());
  }

  @Test
  void testNoManagingSpaceLeavesTheNewsletterToPlatformAdministrators() {
    when(newsletterStorage.getManagingSpaceIds(NEWSLETTER_ID)).thenReturn(List.of());

    assertFalse(newsletterService.canManage(newsletter(NewsletterAudienceType.GROUPS, 0), USERNAME));
    verify(spaceService, never()).canManageSpace(any(), anyString());
  }

  @Test
  void testSpaceAdministratorManagesANewsletterOfSpacesTheyAllManage() {
    when(newsletterStorage.getManagingSpaceIds(NEWSLETTER_ID)).thenReturn(List.of(1L, 2L));
    Space firstSpace = space(1L);
    Space secondSpace = space(2L);
    when(spaceService.canManageSpace(firstSpace, USERNAME)).thenReturn(true);
    when(spaceService.canManageSpace(secondSpace, USERNAME)).thenReturn(true);

    assertTrue(newsletterService.canManage(newsletter(NewsletterAudienceType.SPACES, 0), USERNAME));
  }

  @Test
  void testSpaceAdministratorOfOneManagingSpaceOnlyDoesNotManage() {
    when(newsletterStorage.getManagingSpaceIds(NEWSLETTER_ID)).thenReturn(List.of(1L, 2L));
    Space firstSpace = space(1L);
    Space secondSpace = space(2L);
    lenient().when(spaceService.canManageSpace(firstSpace, USERNAME)).thenReturn(true);
    lenient().when(spaceService.canManageSpace(secondSpace, USERNAME)).thenReturn(false);

    assertFalse(newsletterService.canManage(newsletter(NewsletterAudienceType.SPACES, 0), USERNAME));
  }

  @Test
  void testAManagingSpaceThatIsGoneIsNotManaged() {
    when(newsletterStorage.getManagingSpaceIds(NEWSLETTER_ID)).thenReturn(List.of(1L));
    when(spaceService.getSpaceById(1L)).thenReturn(null);

    assertFalse(newsletterService.canManage(newsletter(NewsletterAudienceType.SPACES, 0), USERNAME));
  }

  @Test
  void testPublicManagerWhoManagesASpaceManagesThePublicNewsletter() {
    when(newsletterStorage.getManagingSpaceIds(NEWSLETTER_ID)).thenReturn(List.of());
    mockUserIdentity(true, false);
    when(spaceService.getManagerSpacesCount(USERNAME)).thenReturn(1);

    assertTrue(newsletterService.canManage(newsletter(NewsletterAudienceType.PUBLIC, USER_ID), USERNAME));
  }

  @Test
  void testPublicManagerLeftWithNoSpaceNoLongerManages() {
    when(newsletterStorage.getManagingSpaceIds(NEWSLETTER_ID)).thenReturn(List.of());
    mockUserIdentity(true, false);
    when(spaceService.getManagerSpacesCount(USERNAME)).thenReturn(0);
    when(spaceService.isSuperManager(USERNAME)).thenReturn(false);
    when(spaceTemplateService.getManagingSpaceTemplates(USERNAME)).thenReturn(List.of());

    assertFalse(newsletterService.canManage(newsletter(NewsletterAudienceType.PUBLIC, USER_ID), USERNAME));
  }

  @Test
  void testPublicManagerWhoAdministersATemplateWithSpacesManages() {
    when(newsletterStorage.getManagingSpaceIds(NEWSLETTER_ID)).thenReturn(List.of());
    mockUserIdentity(true, false);
    when(spaceService.getManagerSpacesCount(USERNAME)).thenReturn(0);
    when(spaceService.isSuperManager(USERNAME)).thenReturn(false);
    when(spaceTemplateService.getManagingSpaceTemplates(USERNAME)).thenReturn(List.of(4L, 5L));
    when(spaceService.countSpacesByTemplate()).thenReturn(Map.of(4L, 0L, 5L, 2L));

    assertTrue(newsletterService.canManage(newsletter(NewsletterAudienceType.PUBLIC, USER_ID), USERNAME));
  }

  @Test
  void testPublicManagerWhoAdministersOnlyTemplatesWithoutSpacesDoesNotManage() {
    when(newsletterStorage.getManagingSpaceIds(NEWSLETTER_ID)).thenReturn(List.of());
    mockUserIdentity(true, false);
    when(spaceService.getManagerSpacesCount(USERNAME)).thenReturn(0);
    when(spaceService.isSuperManager(USERNAME)).thenReturn(false);
    when(spaceTemplateService.getManagingSpaceTemplates(USERNAME)).thenReturn(List.of(0L, 4L));
    when(spaceService.countSpacesByTemplate()).thenReturn(Map.of(0L, 9L, 4L, 0L));

    assertFalse(newsletterService.canManage(newsletter(NewsletterAudienceType.PUBLIC, USER_ID), USERNAME));
  }

  @Test
  void testAnotherUserThanThePublicManagerDoesNotManage() {
    when(newsletterStorage.getManagingSpaceIds(NEWSLETTER_ID)).thenReturn(List.of());
    mockUserIdentity(true, false);
    lenient().when(spaceService.getManagerSpacesCount(USERNAME)).thenReturn(1);

    assertFalse(newsletterService.canManage(newsletter(NewsletterAudienceType.PUBLIC, USER_ID + 1), USERNAME));
    verify(spaceService, never()).getManagerSpacesCount(anyString());
  }

  @Test
  void testPublicManagerCountsOnlyWhileTheAudienceIsPublic() {
    when(newsletterStorage.getManagingSpaceIds(NEWSLETTER_ID)).thenReturn(List.of());
    lenient().when(identityManager.getOrCreateUserIdentity(USERNAME))
             .thenReturn(new org.exoplatform.social.core.identity.model.Identity(String.valueOf(USER_ID)));
    lenient().when(spaceService.getManagerSpacesCount(USERNAME)).thenReturn(1);

    assertFalse(newsletterService.canManage(newsletter(NewsletterAudienceType.ALL_USERS, USER_ID), USERNAME));
    verify(identityManager, never()).getOrCreateUserIdentity(anyString());
  }

  @Test
  void testAnonymousOrUnknownNewsletterIsNeverManaged() {
    assertFalse(newsletterService.canManage(newsletter(NewsletterAudienceType.PUBLIC, USER_ID), IdentityConstants.ANONIM));
    assertFalse(newsletterService.canManage(newsletter(NewsletterAudienceType.PUBLIC, USER_ID), null));
    assertFalse(newsletterService.canManage((Newsletter) null, USERNAME));
    verify(userAcl, never()).isAdministrator(any());
  }

  @Test
  void testPublicCampaignIsReadByAnyoneAnonymousIncluded() {
    mockCampaign(new NewsletterAudience(NewsletterAudienceKind.PUBLIC, null));

    assertTrue(newsletterService.canViewCampaign(CAMPAIGN_ID, IdentityConstants.ANONIM));
    assertTrue(newsletterService.canViewCampaign(CAMPAIGN_ID, null));
    assertTrue(newsletterService.canViewCampaign(CAMPAIGN_ID, USERNAME));
  }

  @Test
  void testAnonymousReadsNoCampaignToUsers() {
    mockCampaign(new NewsletterAudience(NewsletterAudienceKind.ALL_USERS, null));

    assertFalse(newsletterService.canViewCampaign(CAMPAIGN_ID, IdentityConstants.ANONIM));
    assertFalse(newsletterService.canViewCampaign(CAMPAIGN_ID, null));
  }

  @Test
  void testManagerReadsACampaignTheAudienceDoesNotAdmit() {
    mockCampaign(new NewsletterAudience(NewsletterAudienceKind.GROUP, "/platform/finance"));
    when(newsletterStorage.getNewsletter(NEWSLETTER_ID)).thenReturn(newsletter(NewsletterAudienceType.GROUPS, 0));
    when(userAcl.isAdministrator(aclIdentity)).thenReturn(true);

    assertTrue(newsletterService.canViewCampaign(CAMPAIGN_ID, USERNAME));
    verify(aclIdentity, never()).isMemberOf(anyString());
  }

  @Test
  void testAllUsersAdmitsAnEnabledUserOnly() {
    mockNotManager(new NewsletterAudience(NewsletterAudienceKind.ALL_USERS, null));
    mockUserIdentity(true, false);
    assertTrue(newsletterService.canViewCampaign(CAMPAIGN_ID, USERNAME));

    mockUserIdentity(false, false);
    assertFalse(newsletterService.canViewCampaign(CAMPAIGN_ID, USERNAME));

    mockUserIdentity(true, true);
    assertFalse(newsletterService.canViewCampaign(CAMPAIGN_ID, USERNAME));
  }

  @Test
  void testInternalUsersAdmitsEveryoneButGuests() {
    mockNotManager(new NewsletterAudience(NewsletterAudienceKind.INTERNAL, null));
    when(userAcl.isUserInGroup(aclIdentity, SpaceUtils.PLATFORM_EXTERNALS_GROUP)).thenReturn(false);
    assertTrue(newsletterService.canViewCampaign(CAMPAIGN_ID, USERNAME));

    when(userAcl.isUserInGroup(aclIdentity, SpaceUtils.PLATFORM_EXTERNALS_GROUP)).thenReturn(true);
    assertFalse(newsletterService.canViewCampaign(CAMPAIGN_ID, USERNAME));
  }

  @Test
  void testGuestsAdmitsGuestsOnly() {
    mockNotManager(new NewsletterAudience(NewsletterAudienceKind.GUESTS, null));
    when(userAcl.isUserInGroup(aclIdentity, SpaceUtils.PLATFORM_EXTERNALS_GROUP)).thenReturn(true);
    assertTrue(newsletterService.canViewCampaign(CAMPAIGN_ID, USERNAME));

    when(userAcl.isUserInGroup(aclIdentity, SpaceUtils.PLATFORM_EXTERNALS_GROUP)).thenReturn(false);
    assertFalse(newsletterService.canViewCampaign(CAMPAIGN_ID, USERNAME));
  }

  @Test
  void testGroupAdmitsItsMembersAsTheyAreNow() {
    mockNotManager(new NewsletterAudience(NewsletterAudienceKind.GROUP, "/platform/finance"));
    when(aclIdentity.isMemberOf("/platform/finance")).thenReturn(true);
    assertTrue(newsletterService.canViewCampaign(CAMPAIGN_ID, USERNAME));

    when(aclIdentity.isMemberOf("/platform/finance")).thenReturn(false);
    assertFalse(newsletterService.canViewCampaign(CAMPAIGN_ID, USERNAME));
  }

  @Test
  void testSpaceAdmitsItsMembersAsTheyAreNow() {
    mockNotManager(new NewsletterAudience(NewsletterAudienceKind.SPACE, "8"));
    Space space = new Space();
    space.setId(8L);
    when(spaceService.getSpaceById(8L)).thenReturn(space);
    when(spaceService.isMember(space, USERNAME)).thenReturn(true);
    assertTrue(newsletterService.canViewCampaign(CAMPAIGN_ID, USERNAME));

    when(spaceService.isMember(space, USERNAME)).thenReturn(false);
    assertFalse(newsletterService.canViewCampaign(CAMPAIGN_ID, USERNAME));
  }

  @Test
  void testASpaceThatIsGoneAdmitsNoOne() {
    mockNotManager(new NewsletterAudience(NewsletterAudienceKind.SPACE, "8"));
    when(spaceService.getSpaceById(8L)).thenReturn(null);

    assertFalse(newsletterService.canViewCampaign(CAMPAIGN_ID, USERNAME));
  }

  @Test
  void testOneAdmittingEntryIsEnough() {
    mockNotManager(new NewsletterAudience(NewsletterAudienceKind.GROUP, "/platform/finance"),
                   new NewsletterAudience(NewsletterAudienceKind.GROUP, "/platform/sales"));
    when(aclIdentity.isMemberOf("/platform/finance")).thenReturn(false);
    when(aclIdentity.isMemberOf("/platform/sales")).thenReturn(true);

    assertTrue(newsletterService.canViewCampaign(CAMPAIGN_ID, USERNAME));
  }

  @Test
  void testEmptyAudienceOrUnknownCampaignAdmitsNoOne() {
    mockNotManager();
    assertFalse(newsletterService.canViewCampaign(CAMPAIGN_ID, USERNAME));

    when(newsletterStorage.getCampaign(CAMPAIGN_ID)).thenReturn(null);
    assertFalse(newsletterService.canViewCampaign(CAMPAIGN_ID, USERNAME));
  }

  private void mockCampaign(NewsletterAudience... audience) {
    when(newsletterStorage.getCampaign(CAMPAIGN_ID)).thenReturn(new NewsletterCampaign(CAMPAIGN_ID,
                                                                                       NEWSLETTER_ID,
                                                                                       CampaignKind.CAMPAIGN,
                                                                                       LocalDate.of(2026, 12, 14),
                                                                                       1,
                                                                                       "request",
                                                                                       CampaignStatus.SENT,
                                                                                       Instant.now(),
                                                                                       Instant.now()));
    lenient().when(newsletterStorage.getCampaignAudience(CAMPAIGN_ID)).thenReturn(List.of(audience));
  }

  private void mockNotManager(NewsletterAudience... audience) {
    mockCampaign(audience);
    when(newsletterStorage.getNewsletter(NEWSLETTER_ID)).thenReturn(newsletter(NewsletterAudienceType.GROUPS, 0));
    when(userAcl.isAdministrator(aclIdentity)).thenReturn(false);
    when(newsletterStorage.getManagingSpaceIds(NEWSLETTER_ID)).thenReturn(List.of());
  }

  private void mockUserIdentity(boolean enabled, boolean deleted) {
    org.exoplatform.social.core.identity.model.Identity userIdentity = new org.exoplatform.social.core.identity.model.Identity(String.valueOf(USER_ID));
    userIdentity.setEnable(enabled);
    userIdentity.setDeleted(deleted);
    when(identityManager.getOrCreateUserIdentity(USERNAME)).thenReturn(userIdentity);
  }

  private Space space(long id) {
    Space space = new Space();
    space.setId(id);
    when(spaceService.getSpaceById(id)).thenReturn(space);
    return space;
  }

  private Newsletter newsletter(NewsletterAudienceType audienceType, long publicManagerId) {
    return new Newsletter(NEWSLETTER_ID,
                          "Weekly news",
                          "This week",
                          "weekly-news",
                          audienceType,
                          1,
                          publicManagerId,
                          1,
                          NewsletterStatus.DRAFT,
                          false,
                          Instant.now(),
                          Instant.now());
  }

}
