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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.sql.SQLIntegrityConstraintViolationException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataIntegrityViolationException;

import org.exoplatform.commons.ObjectAlreadyExistsException;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.organization.Group;
import org.exoplatform.services.organization.GroupHandler;
import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.IdentityConstants;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterMessages;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterCampaignWrite;
import io.meeds.content.newsletter.model.NewsletterReader;
import io.meeds.content.newsletter.model.NewsletterCampaignSummary;
import io.meeds.content.newsletter.model.NewsletterCampaignPage;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterEmail;
import io.meeds.content.newsletter.model.NewsletterPage;
import io.meeds.content.newsletter.model.NewsletterSave;
import io.meeds.content.newsletter.model.NewsletterWrite;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;
import io.meeds.social.space.template.service.SpaceTemplateService;

/**
 * Who may save which newsletter, what a save writes, and which newsletters a
 * manager is listed.
 */
@ExtendWith(MockitoExtension.class)
class NewsletterServiceSaveTest {

  private static final String  USERNAME      = "mary";

  private static final long    USER_ID       = 7;

  private static final long    NEWSLETTER_ID = 3;

  private static final Instant NOW           = Instant.parse("2026-12-16T10:15:30Z");

  /** A deletion that was written, and that cancelled no campaign holding pictures */
  private static final NewsletterCampaignWrite WRITTEN = NewsletterCampaignWrite.of(List.of());

  @Mock
  private NewsletterStorage    newsletterStorage;

  @Mock
  private NewsletterCampaignStorage newsletterCampaignStorage;

  @Mock
  private NewsletterWriter     newsletterWriter;

  @Mock
  private UserACL              userAcl;

  @Mock
  private SpaceService         spaceService;

  @Mock
  private SpaceTemplateService spaceTemplateService;

  @Mock
  private IdentityManager      identityManager;

  @Mock
  private OrganizationService  organizationService;

  @Mock
  private GroupHandler         groupHandler;

  @Mock
  private Identity             aclIdentity;

  @Mock
  private ObjectProvider<NewsletterPictureService> newsletterPictureService;

  @InjectMocks
  private NewsletterService    newsletterService;

  @BeforeEach
  void setUp() {
    lenient().when(userAcl.isAnonymousUser(anyString())).thenReturn(false);
    lenient().when(userAcl.isAnonymousUser(IdentityConstants.ANONIM)).thenReturn(true);
    lenient().when(userAcl.isAnonymousUser((String) null)).thenReturn(true);
    lenient().when(userAcl.getUserIdentity(USERNAME)).thenReturn(aclIdentity);
    lenient().when(identityManager.getOrCreateUserIdentity(USERNAME))
             .thenReturn(new org.exoplatform.social.core.identity.model.Identity(String.valueOf(USER_ID)));
    lenient().when(organizationService.getGroupHandler()).thenReturn(groupHandler);
    lenient().when(newsletterWriter.create(any())).thenAnswer(invocation -> stored(invocation.getArgument(0), 0));
    lenient().when(newsletterWriter.update(anyLong(), any())).thenAnswer(invocation -> stored(invocation.getArgument(1), 0));
  }

  // Who is offered + Add

  @Test
  void testPlatformAdministratorAndSpaceAdministratorMayCreate() {
    assertFalse(newsletterService.canCreate(USERNAME));
    assertFalse(newsletterService.canCreate(IdentityConstants.ANONIM));

    when(spaceService.getManagerSpacesCount(USERNAME)).thenReturn(1);
    assertTrue(newsletterService.canCreate(USERNAME));

    lenient().when(spaceService.getManagerSpacesCount(USERNAME)).thenReturn(0);
    when(userAcl.isAdministrator(aclIdentity)).thenReturn(true);
    assertTrue(newsletterService.canCreate(USERNAME));
  }

  // A platform administrator's save

  @Test
  void testPlatformAdministratorSavesEachAudienceThatNamesNothingAsOneRowOfItsKind() throws Exception {
    mockPlatformAdministrator();
    assertEquals(List.of(new NewsletterAudience(NewsletterAudienceKind.ALL_USERS, null)),
                 create(save(NewsletterAudienceType.ALL_USERS, new NewsletterAudience(NewsletterAudienceKind.SPACE, "5"))).audience());
    assertEquals(List.of(new NewsletterAudience(NewsletterAudienceKind.INTERNAL, null)),
                 create(save(NewsletterAudienceType.INTERNAL)).audience());
    assertEquals(List.of(new NewsletterAudience(NewsletterAudienceKind.GUESTS, null)),
                 create(save(NewsletterAudienceType.GUESTS)).audience());
    NewsletterWrite publicWrite = create(save(NewsletterAudienceType.PUBLIC));
    assertEquals(List.of(new NewsletterAudience(NewsletterAudienceKind.PUBLIC, null)), publicWrite.audience());
    assertTrue(publicWrite.managingSpaceIds().isEmpty());
    assertFalse(publicWrite.publicManagerIsSaver());
    assertEquals(USER_ID, publicWrite.saverId());
  }

  @Test
  void testGroupsOfSpacesOnlyAreManagedByThoseSpaces() throws Exception {
    mockPlatformAdministrator();
    mockSpace(5);
    mockSpace(4);

    NewsletterWrite write = create(save(NewsletterAudienceType.GROUPS,
                                        new NewsletterAudience(NewsletterAudienceKind.SPACE, "5"),
                                        new NewsletterAudience(NewsletterAudienceKind.SPACE, "4"),
                                        new NewsletterAudience(NewsletterAudienceKind.SPACE, "5")));

    assertEquals(List.of(new NewsletterAudience(NewsletterAudienceKind.SPACE, "5"),
                         new NewsletterAudience(NewsletterAudienceKind.SPACE, "4")),
                 write.audience());
    assertEquals(List.of(5L, 4L), write.managingSpaceIds());
  }

  @Test
  void testAnEntryThatIsNoSpaceLeavesNoManagingSpace() throws Exception {
    mockPlatformAdministrator();
    mockSpace(5);
    Group finance = mock(Group.class);
    when(groupHandler.findGroupById("/platform/finance")).thenReturn(finance);

    NewsletterWrite write = create(save(NewsletterAudienceType.GROUPS,
                                        new NewsletterAudience(NewsletterAudienceKind.SPACE, "5"),
                                        new NewsletterAudience(NewsletterAudienceKind.GROUP, "/platform/finance")));

    assertEquals(2, write.audience().size());
    assertTrue(write.managingSpaceIds().isEmpty());
  }

  @Test
  void testAnAudienceThatIsNotAcceptedIsRefusedWithItsCode() {
    mockPlatformAdministrator();
    mockSpace(5);
    assertInvalid(NewsletterMessages.INVALID_AUDIENCE, new NewsletterSave("Name", "Subject", null, List.of(), List.of()));
    assertInvalid(NewsletterMessages.INVALID_AUDIENCE, save(NewsletterAudienceType.GROUPS));
    assertInvalid(NewsletterMessages.INVALID_AUDIENCE, save(NewsletterAudienceType.SPACES));
    // A space or a group that does not exist
    assertInvalid(NewsletterMessages.INVALID_AUDIENCE, save(NewsletterAudienceType.SPACES, new NewsletterAudience(NewsletterAudienceKind.SPACE, "9")));
    assertInvalid(NewsletterMessages.INVALID_AUDIENCE, save(NewsletterAudienceType.SPACES, new NewsletterAudience(NewsletterAudienceKind.SPACE, "five")));
    assertInvalid(NewsletterMessages.INVALID_AUDIENCE, save(NewsletterAudienceType.GROUPS, new NewsletterAudience(NewsletterAudienceKind.GROUP, "/gone")));
    // Spaces holds spaces only, and no entry is of a kind that names nothing
    assertInvalid(NewsletterMessages.INVALID_AUDIENCE, save(NewsletterAudienceType.SPACES, new NewsletterAudience(NewsletterAudienceKind.GROUP, "/platform/finance")));
    assertInvalid(NewsletterMessages.INVALID_AUDIENCE, save(NewsletterAudienceType.GROUPS, new NewsletterAudience(NewsletterAudienceKind.ALL_USERS, null)));
    assertInvalid(NewsletterMessages.INVALID_AUDIENCE, save(NewsletterAudienceType.GROUPS, new NewsletterAudience(null, "5")));
    verifyNoInteractions(newsletterWriter);
  }

  /**
   * Both groups exist: only its length refuses the second one, whose audience
   * row the database would refuse.
   */
  @Test
  void testAGroupIsAnAudienceUpToTheLengthOfItsColumn() throws Exception {
    mockPlatformAdministrator();
    String longest = "/" + "g".repeat(NewsletterService.MAX_REFERENCE_LENGTH - 1);
    String tooLong = longest + "g";
    Group longestGroup = mock(Group.class);
    Group tooLongGroup = mock(Group.class);
    when(groupHandler.findGroupById(longest)).thenReturn(longestGroup);
    lenient().when(groupHandler.findGroupById(tooLong)).thenReturn(tooLongGroup);

    NewsletterWrite write = create(save(NewsletterAudienceType.GROUPS, new NewsletterAudience(NewsletterAudienceKind.GROUP, longest)));
    assertEquals(List.of(new NewsletterAudience(NewsletterAudienceKind.GROUP, longest)), write.audience());

    assertInvalid(NewsletterMessages.INVALID_AUDIENCE,
                  save(NewsletterAudienceType.GROUPS, new NewsletterAudience(NewsletterAudienceKind.GROUP, tooLong)));
  }

  @Test
  void testNameAndEmailSubjectAreTrimmedAndBoundedByTheirColumns() throws Exception {
    mockPlatformAdministrator();
    NewsletterWrite write = create(new NewsletterSave("  Weekly news ", " This week  ", NewsletterAudienceType.ALL_USERS, null, null));
    assertEquals("Weekly news", write.name());
    assertEquals("This week", write.emailSubject());
    assertTrue(write.emailAddresses().isEmpty());

    create(new NewsletterSave("n".repeat(200), "s".repeat(250), NewsletterAudienceType.ALL_USERS, null, null));
    assertInvalid(NewsletterMessages.INVALID_NAME, new NewsletterSave(" ", "Subject", NewsletterAudienceType.ALL_USERS, null, null));
    assertInvalid(NewsletterMessages.INVALID_NAME, new NewsletterSave(null, "Subject", NewsletterAudienceType.ALL_USERS, null, null));
    assertInvalid(NewsletterMessages.INVALID_NAME, new NewsletterSave("n".repeat(201), "Subject", NewsletterAudienceType.ALL_USERS, null, null));
    assertInvalid(NewsletterMessages.INVALID_EMAIL_SUBJECT, new NewsletterSave("Name", " ", NewsletterAudienceType.ALL_USERS, null, null));
    assertInvalid(NewsletterMessages.INVALID_EMAIL_SUBJECT, new NewsletterSave("Name", "s".repeat(251), NewsletterAudienceType.ALL_USERS, null, null));
  }

  @Test
  void testEmailAddressesAreTrimmedKeptOncePerLowerCaseFormAndRefusedWhenNotOneAddress() throws Exception {
    mockPlatformAdministrator();
    NewsletterWrite write = create(new NewsletterSave("Name",
                                                      "Subject",
                                                      NewsletterAudienceType.PUBLIC,
                                                      null,
                                                      Arrays.asList(" John@Example.com ", "mary@example.com", "john@example.COM")));
    assertEquals(List.of("John@Example.com", "mary@example.com"), write.emailAddresses());

    assertInvalid(NewsletterMessages.INVALID_EMAIL_ADDRESS,
                  new NewsletterSave("Name", "Subject", NewsletterAudienceType.PUBLIC, null, List.of("team: john@example.com, mary@example.com;")));
    assertInvalid(NewsletterMessages.INVALID_EMAIL_ADDRESS,
                  new NewsletterSave("Name", "Subject", NewsletterAudienceType.PUBLIC, null, Arrays.asList("john@example.com", null)));
  }

  // A space administrator's save

  @Test
  void testSpaceAdministratorSavesTheSpacesTheyAllManage() throws Exception {
    mockSpaceAdministrator();
    when(spaceService.canManageSpace(mockSpace(5), USERNAME)).thenReturn(true);
    when(spaceService.canManageSpace(mockSpace(4), USERNAME)).thenReturn(true);

    NewsletterWrite write = create(save(NewsletterAudienceType.SPACES,
                                        new NewsletterAudience(NewsletterAudienceKind.SPACE, "5"),
                                        new NewsletterAudience(NewsletterAudienceKind.SPACE, "4")));

    assertEquals(List.of(5L, 4L), write.managingSpaceIds());
    assertFalse(write.publicManagerIsSaver());
  }

  @Test
  void testSpaceAdministratorIsRefusedASpaceTheyDoNotManageOrThatIsGone() {
    mockSpaceAdministrator();
    when(spaceService.canManageSpace(mockSpace(5), USERNAME)).thenReturn(true);
    when(spaceService.canManageSpace(mockSpace(4), USERNAME)).thenReturn(false);

    assertThrows(IllegalAccessException.class,
                 () -> newsletterService.createNewsletter(save(NewsletterAudienceType.SPACES,
                                                               new NewsletterAudience(NewsletterAudienceKind.SPACE, "5"),
                                                               new NewsletterAudience(NewsletterAudienceKind.SPACE, "4")),
                                                          USERNAME));
    assertThrows(IllegalAccessException.class,
                 () -> newsletterService.createNewsletter(save(NewsletterAudienceType.SPACES,
                                                               new NewsletterAudience(NewsletterAudienceKind.SPACE, "9")),
                                                          USERNAME));
    verifyNoInteractions(newsletterWriter);
  }

  @Test
  void testSpaceAdministratorIsRefusedEveryAudienceButSpacesAndPublic() {
    mockSpaceAdministrator();
    for (NewsletterAudienceType audienceType : List.of(NewsletterAudienceType.ALL_USERS,
                                                       NewsletterAudienceType.INTERNAL,
                                                       NewsletterAudienceType.GUESTS,
                                                       NewsletterAudienceType.GROUPS)) {
      assertThrows(IllegalAccessException.class, () -> newsletterService.createNewsletter(save(audienceType), USERNAME), audienceType.name());
    }
    verifyNoInteractions(newsletterWriter);
  }

  @Test
  void testSpaceAdministratorWhoSavesPublicBecomesItsManager() throws Exception {
    mockSpaceAdministrator();

    NewsletterWrite write = create(save(NewsletterAudienceType.PUBLIC));

    assertTrue(write.publicManagerIsSaver());
    assertEquals(USER_ID, write.saverId());
    assertTrue(write.managingSpaceIds().isEmpty());
  }

  @Test
  void testAUserWhoAdministersNoSpaceCreatesNothing() {
    assertThrows(IllegalAccessException.class, () -> newsletterService.createNewsletter(save(NewsletterAudienceType.PUBLIC), USERNAME));
    assertThrows(IllegalAccessException.class,
                 () -> newsletterService.createNewsletter(save(NewsletterAudienceType.PUBLIC), IdentityConstants.ANONIM));
    verifyNoInteractions(newsletterWriter);
  }

  /**
   * A refusal for the audience comes before one for a value: who may not save
   * an audience learns nothing of what else the save holds.
   */
  @Test
  void testARefusedAudienceIsAnsweredBeforeAnInvalidName() {
    mockSpaceAdministrator();

    assertThrows(IllegalAccessException.class,
                 () -> newsletterService.createNewsletter(new NewsletterSave(" ", " ", NewsletterAudienceType.ALL_USERS, null, null), USERNAME));
  }

  // A creation whose address is taken meanwhile

  @Test
  void testACreationRefusedByItsInsertRunsAgain() throws Exception {
    mockPlatformAdministrator();
    when(newsletterWriter.create(any())).thenThrow(new DataIntegrityViolationException("address taken"))
                                        .thenAnswer(invocation -> stored(invocation.getArgument(0), 0));

    assertEquals("Name", newsletterService.createNewsletter(save(NewsletterAudienceType.ALL_USERS), USERNAME).newsletter().name());
    verify(newsletterWriter, times(2)).create(any());
  }

  @Test
  void testACreationRefusedByHibernateConstraintRunsAgainAndAnotherFailureDoesNot() throws Exception {
    mockPlatformAdministrator();
    when(newsletterWriter.create(any())).thenThrow(new IllegalStateException("flush",
                                                                             new ConstraintViolationException("address taken",
                                                                                                              new SQLIntegrityConstraintViolationException(),
                                                                                                              "UK_NEWSLETTER_NEWSLETTERS_ADDRESS")))
                                        .thenAnswer(invocation -> stored(invocation.getArgument(0), 0));
    assertEquals("Name", newsletterService.createNewsletter(save(NewsletterAudienceType.ALL_USERS), USERNAME).newsletter().name());
    verify(newsletterWriter, times(2)).create(any());

    org.mockito.Mockito.reset(newsletterWriter);
    when(newsletterWriter.create(any())).thenThrow(new IllegalStateException("database down"));
    NewsletterSave toSave = save(NewsletterAudienceType.ALL_USERS);
    assertThrows(IllegalStateException.class, () -> newsletterService.createNewsletter(toSave, USERNAME));
    verify(newsletterWriter, times(1)).create(any());
  }

  @Test
  void testACreationRefusedThreeTimesOrLeftWithNoAddressAnswersAConflict() {
    mockPlatformAdministrator();
    when(newsletterWriter.create(any())).thenThrow(new DataIntegrityViolationException("address taken"));

    assertThrows(ObjectAlreadyExistsException.class, () -> newsletterService.createNewsletter(save(NewsletterAudienceType.ALL_USERS), USERNAME));
    verify(newsletterWriter, times(NewsletterService.MAX_CREATION_ATTEMPTS)).create(any());

    org.mockito.Mockito.reset(newsletterWriter);
    when(newsletterWriter.create(any())).thenReturn(null);
    assertThrows(ObjectAlreadyExistsException.class, () -> newsletterService.createNewsletter(save(NewsletterAudienceType.ALL_USERS), USERNAME));
    verify(newsletterWriter, times(1)).create(any());
  }

  // A save, a read and a deletion of a stored newsletter

  @Test
  void testAManagerUpdatesTheNewsletterAndAnyoneElseDoesNotFindIt() throws Exception {
    mockPlatformAdministrator();
    when(newsletterStorage.getNewsletter(NEWSLETTER_ID)).thenReturn(stored(NewsletterAudienceType.ALL_USERS, false));

    newsletterService.updateNewsletter(NEWSLETTER_ID, save(NewsletterAudienceType.INTERNAL), USERNAME);
    ArgumentCaptor<NewsletterWrite> write = ArgumentCaptor.forClass(NewsletterWrite.class);
    verify(newsletterWriter).update(eq(NEWSLETTER_ID), write.capture());
    assertEquals(NewsletterAudienceType.INTERNAL, write.getValue().audienceType());

    when(userAcl.isAdministrator(aclIdentity)).thenReturn(false);
    when(newsletterStorage.getManagingSpaceIds(NEWSLETTER_ID)).thenReturn(List.of());
    assertThrows(ObjectNotFoundException.class,
                 () -> newsletterService.updateNewsletter(NEWSLETTER_ID, save(NewsletterAudienceType.PUBLIC), USERNAME));
    assertThrows(ObjectNotFoundException.class, () -> newsletterService.getNewsletter(NEWSLETTER_ID, USERNAME));
    assertThrows(ObjectNotFoundException.class, () -> newsletterService.deleteNewsletter(NEWSLETTER_ID, false, USERNAME));
    verify(newsletterWriter, times(1)).update(anyLong(), any());
    verify(newsletterWriter, never()).delete(anyLong(), anyBoolean());
  }

  @Test
  void testAPlatformAdministratorSaveOfAPublicNewsletterKeepsItsManager() throws Exception {
    mockPlatformAdministrator();
    when(newsletterStorage.getNewsletter(NEWSLETTER_ID)).thenReturn(stored(NewsletterAudienceType.PUBLIC, false));

    newsletterService.updateNewsletter(NEWSLETTER_ID, save(NewsletterAudienceType.PUBLIC), USERNAME);

    ArgumentCaptor<NewsletterWrite> write = ArgumentCaptor.forClass(NewsletterWrite.class);
    verify(newsletterWriter).update(eq(NEWSLETTER_ID), write.capture());
    assertFalse(write.getValue().publicManagerIsSaver());
  }

  /**
   * A save that ends the management of the last person who saved the design
   * says its campaigns are skipped: a space they do not administer added, an
   * entry that is no space, the audience made Public. One that leaves them
   * managing it, or a newsletter whose design no one saved yet, says nothing.
   */
  @Test
  void testASaveTellsWhenTheLastEditorNoLongerManagesTheNewsletter() throws Exception {
    mockPlatformAdministrator();
    Space marketing = mockSpace(5);
    Space sales = mockSpace(6);
    org.exoplatform.social.core.identity.model.Identity john = new org.exoplatform.social.core.identity.model.Identity("8");
    john.setRemoteId("john");
    lenient().when(identityManager.getIdentity(8L)).thenReturn(john);
    lenient().when(identityManager.getOrCreateUserIdentity("john")).thenReturn(john);
    lenient().when(spaceService.canManageSpace(marketing, "john")).thenReturn(true);
    lenient().when(spaceService.canManageSpace(sales, "john")).thenReturn(false);
    lenient().when(spaceService.getManagerSpacesCount("john")).thenReturn(1);
    when(newsletterStorage.getNewsletter(NEWSLETTER_ID)).thenReturn(stored(NewsletterAudienceType.GROUPS, false));

    assertFalse(isSkippedAfterSave(8, 0, NewsletterAudienceType.SPACES, 5L));
    assertTrue(isSkippedAfterSave(8, 0, NewsletterAudienceType.SPACES, 5L, 6L));
    assertTrue(isSkippedAfterSave(8, 0, NewsletterAudienceType.ALL_USERS));
    assertTrue(isSkippedAfterSave(8, 9, NewsletterAudienceType.PUBLIC));
    assertFalse(isSkippedAfterSave(8, 8, NewsletterAudienceType.PUBLIC));
    assertFalse(isSkippedAfterSave(0, 0, NewsletterAudienceType.ALL_USERS));
    assertNull(newsletterService.getNewsletter(NEWSLETTER_ID, USERNAME).skipped());
  }

  @Test
  void testADeletedOrUnknownNewsletterIsNotFound() {
    mockPlatformAdministrator();
    when(newsletterStorage.getNewsletter(NEWSLETTER_ID)).thenReturn(stored(NewsletterAudienceType.ALL_USERS, true));
    assertThrows(ObjectNotFoundException.class, () -> newsletterService.getNewsletter(NEWSLETTER_ID, USERNAME));
    assertThrows(ObjectNotFoundException.class,
                 () -> newsletterService.updateNewsletter(NEWSLETTER_ID, save(NewsletterAudienceType.ALL_USERS), USERNAME));
    assertThrows(ObjectNotFoundException.class, () -> newsletterService.deleteNewsletter(NEWSLETTER_ID, false, USERNAME));

    when(newsletterStorage.getNewsletter(NEWSLETTER_ID)).thenReturn(null);
    assertThrows(ObjectNotFoundException.class, () -> newsletterService.getNewsletter(NEWSLETTER_ID, USERNAME));
    verifyNoInteractions(newsletterWriter);
  }

  @Test
  void testASaveOrADeletionThatFindsTheNewsletterDeletedMeanwhileIsNotFound() throws Exception {
    mockPlatformAdministrator();
    when(newsletterStorage.getNewsletter(NEWSLETTER_ID)).thenReturn(stored(NewsletterAudienceType.ALL_USERS, false));
    when(newsletterWriter.update(anyLong(), any())).thenReturn(null);
    when(newsletterWriter.delete(NEWSLETTER_ID, false)).thenReturn(NewsletterCampaignWrite.REFUSED);

    assertThrows(ObjectNotFoundException.class,
                 () -> newsletterService.updateNewsletter(NEWSLETTER_ID, save(NewsletterAudienceType.ALL_USERS), USERNAME));
    assertThrows(ObjectNotFoundException.class, () -> newsletterService.deleteNewsletter(NEWSLETTER_ID, false, USERNAME));

    when(newsletterWriter.delete(NEWSLETTER_ID, false)).thenReturn(WRITTEN);
    newsletterService.deleteNewsletter(NEWSLETTER_ID, false, USERNAME);
  }

  /**
   * The deletion cancels the campaigns that wait or are prepared and deletes
   * the records of their pictures in one write: their files go once it is
   * written, and none goes for a deletion that was not
   */
  @Test
  void testADeletionDeletesThePicturesOfTheCampaignsItCancelledOnceItIsWritten() throws Exception {
    mockPlatformAdministrator();
    when(newsletterStorage.getNewsletter(NEWSLETTER_ID)).thenReturn(stored(NewsletterAudienceType.ALL_USERS, false));
    NewsletterPictureService pictures = mock(NewsletterPictureService.class);
    lenient().doAnswer(call -> {
      call.<Consumer<NewsletterPictureService>> getArgument(0).accept(pictures);
      return null;
    }).when(newsletterPictureService).ifAvailable(any());
    when(newsletterWriter.delete(NEWSLETTER_ID, false)).thenReturn(NewsletterCampaignWrite.REFUSED);

    assertThrows(ObjectNotFoundException.class, () -> newsletterService.deleteNewsletter(NEWSLETTER_ID, false, USERNAME));
    verifyNoInteractions(pictures);

    when(newsletterWriter.delete(NEWSLETTER_ID, false)).thenReturn(NewsletterCampaignWrite.of(List.of(51L, 52L)));
    newsletterService.deleteNewsletter(NEWSLETTER_ID, false, USERNAME);

    InOrder order = inOrder(newsletterWriter, pictures);
    order.verify(newsletterWriter, times(2)).delete(NEWSLETTER_ID, false);
    order.verify(pictures).deleteCopies(List.of(51L, 52L));
    // Its sent campaigns are kept: so are their pages' numbers
    verifyNoInteractions(newsletterCampaignStorage);
  }

  /**
   * A deletion with its campaigns that the database refuses, as when a
   * recipient unsubscribes from one meanwhile, left nothing: it is made again
   * once. A deletion alone that fails is not made again
   */
  @Test
  void testARefusedDeletionWithItsCampaignsIsMadeAgainOnce() throws Exception {
    mockPlatformAdministrator();
    when(newsletterStorage.getNewsletter(NEWSLETTER_ID)).thenReturn(stored(NewsletterAudienceType.ALL_USERS, false));
    when(newsletterWriter.delete(NEWSLETTER_ID, true)).thenThrow(new IllegalStateException("foreign key")).thenReturn(NewsletterCampaignWrite.of(List.of(51L)));
    when(newsletterWriter.delete(NEWSLETTER_ID, false)).thenThrow(new IllegalStateException("alone"));

    newsletterService.deleteNewsletter(NEWSLETTER_ID, true, USERNAME);
    verify(newsletterWriter, times(2)).delete(NEWSLETTER_ID, true);

    IllegalStateException refusal = assertThrows(IllegalStateException.class, () -> newsletterService.deleteNewsletter(NEWSLETTER_ID, false, USERNAME));
    assertEquals("alone", refusal.getMessage());
    verify(newsletterWriter).delete(NEWSLETTER_ID, false);
  }

  /** The campaigns a newsletter has sent are deleted with it only when that is asked, and their pictures with those of the cancelled ones */
  @Test
  void testADeletionDeletesTheSentCampaignsOnlyWhenAsked() throws Exception {
    mockPlatformAdministrator();
    when(newsletterStorage.getNewsletter(NEWSLETTER_ID)).thenReturn(stored(NewsletterAudienceType.ALL_USERS, false));
    NewsletterPictureService pictures = mock(NewsletterPictureService.class);
    lenient().doAnswer(call -> {
      call.<Consumer<NewsletterPictureService>> getArgument(0).accept(pictures);
      return null;
    }).when(newsletterPictureService).ifAvailable(any());
    when(newsletterWriter.delete(NEWSLETTER_ID, true)).thenReturn(NewsletterCampaignWrite.of(List.of(54L, 51L)));

    // The numbers kept for their pages are forgotten last, and a cache that fails stops nothing
    doThrow(new IllegalStateException("no cache")).when(newsletterCampaignStorage).evictPageNumbers();

    newsletterService.deleteNewsletter(NEWSLETTER_ID, true, USERNAME);

    verify(newsletterWriter).delete(NEWSLETTER_ID, true);
    verify(newsletterWriter, never()).delete(NEWSLETTER_ID, false);
    InOrder order = inOrder(pictures, newsletterCampaignStorage);
    order.verify(pictures).deleteCopies(List.of(54L, 51L));
    order.verify(newsletterCampaignStorage).evictPageNumbers();
  }

  @Test
  void testNewsletterComesBackWithItsAudienceAndEmailAddresses() throws Exception {
    mockPlatformAdministrator();
    Newsletter newsletter = stored(NewsletterAudienceType.PUBLIC, false);
    List<NewsletterAudience> audience = List.of(new NewsletterAudience(NewsletterAudienceKind.PUBLIC, null));
    List<NewsletterEmail> emails = List.of(new NewsletterEmail(1, "john@example.com", false));
    when(newsletterStorage.getNewsletter(NEWSLETTER_ID)).thenReturn(newsletter);
    when(newsletterStorage.getAudience(NEWSLETTER_ID)).thenReturn(audience);
    when(newsletterStorage.getEmails(NEWSLETTER_ID)).thenReturn(emails);

    assertEquals(newsletter, newsletterService.getNewsletter(NEWSLETTER_ID, USERNAME).newsletter());
    assertEquals(audience, newsletterService.getNewsletter(NEWSLETTER_ID, USERNAME).audience());
    assertEquals(emails, newsletterService.getNewsletter(NEWSLETTER_ID, USERNAME).emails());
  }

  // The managers' list

  @Test
  void testPlatformAdministratorIsListedEveryNewsletterWithItsCounts() {
    mockPlatformAdministrator();
    Newsletter newsletter = stored(NewsletterAudienceType.ALL_USERS, false);
    List<NewsletterAudience> audience = List.of(new NewsletterAudience(NewsletterAudienceKind.ALL_USERS, null));
    when(newsletterStorage.getNewsletters(NewsletterStatus.DRAFT, null, 0, 21)).thenReturn(List.of(newsletter));
    when(newsletterStorage.getAudiences(List.of(NEWSLETTER_ID))).thenReturn(Map.of(NEWSLETTER_ID, audience));
    when(newsletterStorage.countEmails(List.of(NEWSLETTER_ID))).thenReturn(Map.of(NEWSLETTER_ID, 4L));
    when(newsletterStorage.countSentCampaigns(List.of(NEWSLETTER_ID))).thenReturn(Map.of());

    NewsletterPage page = newsletterService.getManagedNewsletters(NewsletterStatus.DRAFT, null, 0, 20, USERNAME);

    assertFalse(page.hasMore());
    assertEquals(1, page.newsletters().size());
    assertEquals(newsletter, page.newsletters().get(0).newsletter());
    assertEquals(audience, page.newsletters().get(0).audience());
    assertEquals(4, page.newsletters().get(0).emailsCount());
    assertEquals(0, page.newsletters().get(0).campaignsCount());
    verify(newsletterStorage, never()).getManagedNewsletters(any(), any(), anyCollection(), anyLong(), anyInt(), anyInt());
  }

  @Test
  void testAPageSaysWhetherANewsletterFollowsItAndIsBounded() {
    mockPlatformAdministrator();
    Newsletter newsletter = stored(NewsletterAudienceType.ALL_USERS, false);
    when(newsletterStorage.getNewsletters(NewsletterStatus.DRAFT, null, 4, 3)).thenReturn(List.of(newsletter, newsletter, newsletter));

    NewsletterPage page = newsletterService.getManagedNewsletters(NewsletterStatus.DRAFT, null, 4, 2, USERNAME);
    assertTrue(page.hasMore());
    assertEquals(2, page.newsletters().size());

    newsletterService.getManagedNewsletters(NewsletterStatus.DRAFT, null, -5, 1000, USERNAME);
    verify(newsletterStorage).getNewsletters(NewsletterStatus.DRAFT, null, 0, NewsletterService.MAX_LIST_LIMIT + 1);
    newsletterService.getManagedNewsletters(NewsletterStatus.DRAFT, null, 0, 0, USERNAME);
    verify(newsletterStorage).getNewsletters(NewsletterStatus.DRAFT, null, 0, 2);
  }

  @Test
  void testSpaceAdministratorIsListedByTheSpacesTheyManageAndAsPublicManager() {
    mockSpaceAdministrator();
    when(newsletterStorage.getManagingSpaceIds(NewsletterStatus.DRAFT)).thenReturn(List.of(4L, 5L, 6L));
    when(spaceService.canManageSpace(mockSpace(4), USERNAME)).thenReturn(true);
    when(spaceService.canManageSpace(mockSpace(5), USERNAME)).thenReturn(false);
    when(spaceService.getSpaceById(6L)).thenReturn(null);
    when(spaceService.canManageSpace(null, USERNAME)).thenReturn(false);
    when(newsletterStorage.getManagedNewsletters(NewsletterStatus.DRAFT, null, List.of(4L), USER_ID, 0, 21)).thenReturn(List.of());

    assertTrue(newsletterService.getManagedNewsletters(NewsletterStatus.DRAFT, null, 0, 20, USERNAME).newsletters().isEmpty());

    verify(newsletterStorage).getManagedNewsletters(NewsletterStatus.DRAFT, null, List.of(4L), USER_ID, 0, 21);
    verify(newsletterStorage, never()).getNewsletters(any(), any(), anyInt(), anyInt());
  }

  /**
   * A user who administers no space can manage none of the spaces of a
   * newsletter and is no Public manager: the list answers empty without
   * reading a managing space.
   */
  @Test
  void testAUserWhoAdministersNoSpaceAndAnAnonymousUserAreListedNothing() {
    assertTrue(newsletterService.getManagedNewsletters(NewsletterStatus.DRAFT, null, 0, 20, USERNAME).newsletters().isEmpty());
    assertTrue(newsletterService.getManagedNewsletters(NewsletterStatus.DRAFT, null, 0, 20, IdentityConstants.ANONIM).newsletters().isEmpty());
    assertTrue(newsletterService.getManagedNewsletters(null, null, 0, 20, USERNAME).newsletters().isEmpty());
    verify(newsletterStorage, never()).getManagingSpaceIds(any(NewsletterStatus.class));
    verify(newsletterStorage, never()).getManagedNewsletters(any(), any(), anyCollection(), anyLong(), anyInt(), anyInt());
    verify(newsletterStorage, never()).getNewsletters(any(), any(), anyInt(), anyInt());
  }

  // The sent campaigns

  @Test
  void testAnAnonymousVisitorIsListedNoCampaign() {
    assertTrue(newsletterService.getSentCampaigns(null, 0, 20, IdentityConstants.ANONIM).campaigns().isEmpty());
    when(userAcl.getUserIdentity(USERNAME)).thenReturn(null);
    assertTrue(newsletterService.getSentCampaigns(null, 0, 20, USERNAME).campaigns().isEmpty());
    verify(newsletterStorage, never()).getReadableCampaigns(any(), any(), anyInt(), anyInt());
  }

  @Test
  void testACampaignIsListedWithItsOwnAudienceAndItsReadersCount() {
    mockPlatformAdministrator();
    Newsletter newsletter = stored(NewsletterAudienceType.ALL_USERS, false);
    NewsletterCampaign first = campaign(90);
    NewsletterCampaign second = campaign(91);
    List<NewsletterAudience> audience = List.of(new NewsletterAudience(NewsletterAudienceKind.GUESTS, null));
    NewsletterReader administrator = new NewsletterReader(true, List.of(), 0, List.of(NewsletterAudienceKind.PUBLIC), List.of(), List.of(), true);
    when(newsletterStorage.getReadableCampaigns(administrator, "week", 3, 2)).thenReturn(List.of(first, second));
    when(newsletterStorage.getNewslettersById(Set.of(NEWSLETTER_ID))).thenReturn(Map.of(NEWSLETTER_ID, newsletter));
    when(newsletterStorage.getCampaignAudiences(List.of(90L))).thenReturn(Map.of(90L, audience));
    when(newsletterStorage.countEmails(Set.of(NEWSLETTER_ID))).thenReturn(Map.of(NEWSLETTER_ID, 2L));
    when(newsletterStorage.countReadableCampaigns(administrator, Set.of(NEWSLETTER_ID))).thenReturn(Map.of(NEWSLETTER_ID, 5L));

    assertEquals(new NewsletterCampaignPage(List.of(new NewsletterCampaignSummary(first, newsletter, audience, 2, 5, true, true)), true),
                 newsletterService.getSentCampaigns("week", 3, 1, USERNAME));

    // A deleted newsletter is no longer edited, and the campaigns it keeps are still deleted by who manages it
    when(newsletterStorage.getNewslettersById(Set.of(NEWSLETTER_ID))).thenReturn(Map.of(NEWSLETTER_ID, stored(NewsletterAudienceType.ALL_USERS, true)));
    assertFalse(newsletterService.getSentCampaigns("week", 3, 1, USERNAME).campaigns().getFirst().manager());
    assertTrue(newsletterService.getSentCampaigns("week", 3, 1, USERNAME).campaigns().getFirst().deletable());
    when(newsletterStorage.getReadableCampaigns(administrator, "full", 0, 2)).thenReturn(List.of(first));
    assertFalse(newsletterService.getSentCampaigns("full", 0, 1, USERNAME).hasMore());
    newsletterService.getSentCampaigns(null, -1, 1000, USERNAME);
    verify(newsletterStorage).getReadableCampaigns(administrator, null, 0, NewsletterService.MAX_LIST_LIMIT + 1);
  }

  @Test
  void testAReaderIsKnownByTheirGroupsTheirSpacesAndWhatTheyManage() {
    org.exoplatform.social.core.identity.model.Identity identity = new org.exoplatform.social.core.identity.model.Identity(String.valueOf(USER_ID));
    identity.setEnable(true);
    when(identityManager.getOrCreateUserIdentity(USERNAME)).thenReturn(identity);
    when(aclIdentity.getGroups()).thenReturn(Set.of("/platform/users"));
    when(spaceService.getMemberSpacesIds(USERNAME, 0, -1)).thenReturn(List.of("4", "5"));
    newsletterService.getSentCampaigns(null, 0, 20, USERNAME);
    assertReader(new NewsletterReader(false,
                                      List.of(),
                                      0,
                                      List.of(NewsletterAudienceKind.INTERNAL, NewsletterAudienceKind.ALL_USERS),
                                      Set.of("/platform/users"),
                                      List.of(4L, 5L),
                                      false));
    verify(newsletterStorage, never()).getManagingSpaceIdsOfCampaigns();
    verify(newsletterStorage, never()).getManagedNewsletterIds(any(), any(), anyLong());

    identity.setEnable(false);
    when(userAcl.isUserInGroup(aclIdentity, "/platform/externals")).thenReturn(true);
    when(spaceService.isSuperManager(USERNAME)).thenReturn(true);
    when(newsletterStorage.getManagingSpaceIdsOfCampaigns()).thenReturn(List.of(4L, 6L));
    when(spaceService.canManageSpace(mockSpace(4), USERNAME)).thenReturn(true);
    newsletterService.getSentCampaigns(null, 0, 20, USERNAME);
    assertReader(new NewsletterReader(false,
                                      List.of(4L),
                                      USER_ID,
                                      List.of(NewsletterAudienceKind.GUESTS),
                                      Set.of("/platform/users"),
                                      List.of(4L, 5L),
                                      true));
  }

  @Test
  void testOnlyAManagerOfTheNewsletterIsToldToManageIt() {
    mockSpaceAdministrator();
    when(newsletterStorage.getReadableCampaigns(any(), any(), anyInt(), anyInt())).thenReturn(List.of(campaign(90)));
    when(newsletterStorage.getNewslettersById(any())).thenReturn(Map.of(NEWSLETTER_ID, stored(NewsletterAudienceType.PUBLIC, false)));
    when(newsletterStorage.getManagedNewsletterIds(Set.of(NEWSLETTER_ID), List.of(), USER_ID)).thenReturn(List.of(NEWSLETTER_ID), List.of());
    NewsletterCampaignSummary managed = newsletterService.getSentCampaigns(null, 0, 20, USERNAME).campaigns().getFirst();
    assertTrue(managed.manager());
    assertTrue(managed.deletable());
    NewsletterCampaignSummary read = newsletterService.getSentCampaigns(null, 0, 20, USERNAME).campaigns().getFirst();
    assertFalse(read.manager());
    assertFalse(read.deletable());
  }

  /** The campaigns a deleted newsletter keeps are deleted by the space administrator who managed it, who edits it no more */
  @Test
  void testAManagerOfADeletedNewsletterDeletesItsCampaignsAndEditsNothing() {
    mockSpaceAdministrator();
    when(newsletterStorage.getReadableCampaigns(any(), any(), anyInt(), anyInt())).thenReturn(List.of(campaign(90)));
    when(newsletterStorage.getNewslettersById(any())).thenReturn(Map.of(NEWSLETTER_ID, stored(NewsletterAudienceType.PUBLIC, true)));
    when(newsletterStorage.getManagedNewsletterIds(Set.of(NEWSLETTER_ID), List.of(), USER_ID)).thenReturn(List.of(NEWSLETTER_ID));

    NewsletterCampaignSummary kept = newsletterService.getSentCampaigns(null, 0, 20, USERNAME).campaigns().getFirst();

    assertFalse(kept.manager());
    assertTrue(kept.deletable());
  }

  private void assertReader(NewsletterReader reader) {
    verify(newsletterStorage).getReadableCampaigns(reader, null, 0, 21);
  }

  private static NewsletterCampaign campaign(long id) {
    return new NewsletterCampaign(id, NEWSLETTER_ID, CampaignKind.CAMPAIGN, LocalDate.of(2026, 12, 24), 1, "click", CampaignStatus.SENT, NOW, NOW);
  }

  private void mockPlatformAdministrator() {
    lenient().when(userAcl.isAdministrator(aclIdentity)).thenReturn(true);
  }

  private void mockSpaceAdministrator() {
    lenient().when(userAcl.isAdministrator(aclIdentity)).thenReturn(false);
    lenient().when(spaceService.getManagerSpacesCount(USERNAME)).thenReturn(1);
  }

  private Space mockSpace(long id) {
    Space space = new Space();
    space.setId(id);
    lenient().when(spaceService.getSpaceById(id)).thenReturn(space);
    return space;
  }

  private NewsletterSave save(NewsletterAudienceType audienceType, NewsletterAudience... audience) {
    return new NewsletterSave("Name", "Subject", audienceType, List.of(audience), List.of());
  }

  /**
   * @return what the writer received for a creation the service accepted
   */
  private NewsletterWrite create(NewsletterSave save) throws Exception {
    org.mockito.Mockito.clearInvocations(newsletterWriter);
    newsletterService.createNewsletter(save, USERNAME);
    ArgumentCaptor<NewsletterWrite> write = ArgumentCaptor.forClass(NewsletterWrite.class);
    verify(newsletterWriter).create(write.capture());
    return write.getValue();
  }

  /** A platform administrator's save, the audience and its managing spaces stored as given */
  private boolean isSkippedAfterSave(long lastEditorId,
                                     long publicManagerId,
                                     NewsletterAudienceType audienceType,
                                     Long... spaceIds) throws Exception {
    lenient().when(newsletterStorage.getManagingSpaceIds(NEWSLETTER_ID)).thenReturn(List.of(spaceIds));
    when(newsletterWriter.update(anyLong(), any())).thenReturn(new Newsletter(NEWSLETTER_ID, "Name", "Subject", "address", audienceType, USER_ID,
                                                                             publicManagerId, lastEditorId, NewsletterStatus.DRAFT, false, NOW, NOW, null));
    NewsletterAudience[] audience = java.util.Arrays.stream(spaceIds)
                                                    .map(id -> new NewsletterAudience(NewsletterAudienceKind.SPACE, String.valueOf(id)))
                                                    .toArray(NewsletterAudience[]::new);
    return newsletterService.updateNewsletter(NEWSLETTER_ID, save(audienceType, audience), USERNAME).skipped();
  }

  private void assertInvalid(String messageCode, NewsletterSave save) {
    IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
                                                    () -> newsletterService.createNewsletter(save, USERNAME));
    assertEquals(messageCode, refusal.getMessage());
  }

  private Newsletter stored(NewsletterWrite write, long publicManagerId) {
    if (write == null) {
      // The writer is being stubbed again: no save is under way
      return null;
    }
    return new Newsletter(NEWSLETTER_ID,
                          write.name(),
                          write.emailSubject(),
                          "address",
                          write.audienceType(),
                          USER_ID,
                          publicManagerId,
                          0,
                          NewsletterStatus.DRAFT,
                          false,
                          NOW,
                          NOW, null);
  }

  private Newsletter stored(NewsletterAudienceType audienceType, boolean deleted) {
    return new Newsletter(NEWSLETTER_ID, "Name", "Subject", "address", audienceType, USER_ID, 0, 0, NewsletterStatus.DRAFT, deleted, NOW, NOW, null);
  }

}
