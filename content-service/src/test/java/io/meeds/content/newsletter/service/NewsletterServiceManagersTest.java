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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.function.Predicate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.organization.User;
import org.exoplatform.services.organization.UserHandler;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterFrequency;
import io.meeds.content.newsletter.constant.NewsletterSendingMode;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterSave;
import io.meeds.content.newsletter.model.NewsletterSchedule;
import io.meeds.content.newsletter.storage.NewsletterStorage;
import io.meeds.social.space.template.service.SpaceTemplateService;

/**
 * Who manages a newsletter now, as its managers are told of what its schedule
 * does: the candidates are its spaces' managers, its Public manager and the
 * platform's administrators, and the management rule decides for each.
 */
@ExtendWith(MockitoExtension.class)
class NewsletterServiceManagersTest {

  private static final long    ID = 3;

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
  private OrganizationService  organizationService;

  @Mock
  private NewsletterWriter     newsletterWriter;

  @Mock
  private UserHandler          userHandler;

  @Mock
  private ListAccess<User>     administrators;

  @InjectMocks
  private NewsletterService    service;

  private Space                space;

  @BeforeEach
  void setUp() throws Exception {
    space = new Space();
    space.setId("4");
    space.setManagers(new String[] { "paul", "anna" });
    lenient().when(spaceService.getSpaceById(4L)).thenReturn(space);
    lenient().when(userAcl.getSuperUser()).thenReturn("root");
    lenient().when(userAcl.getAdminGroups()).thenReturn("/platform/administrators");
    lenient().when(organizationService.getUserHandler()).thenReturn(userHandler);
    lenient().when(userHandler.findUsersByGroupId("/platform/administrators")).thenReturn(administrators);
    lenient().when(administrators.getSize()).thenReturn(2);
    User adam = user("adam");
    User member = user("member");
    lenient().when(administrators.load(0, 2)).thenReturn(new User[] { adam, member });
    administrator("root", true);
    administrator("adam", true);
    // In the administrators' group with another membership than the one that administers
    administrator("member", false);
    administrator("paul", false);
    administrator("anna", false);
  }

  @Test
  void theManagersOfEveryManagingSpaceAndThePlatformAdministratorsManageIt() {
    when(newsletterStorage.getNewsletter(ID)).thenReturn(newsletter());
    when(newsletterStorage.getManagingSpaceIds(ID)).thenReturn(List.of(4L));
    when(spaceService.canManageSpace(space, "paul")).thenReturn(true);
    // Listed as a manager of the space, which no longer admits her
    when(spaceService.canManageSpace(space, "anna")).thenReturn(false);

    assertEquals(List.of("paul", "root", "adam"), service.getManagers(ID, 100));
    assertEquals(List.of("paul", "root"), service.getManagers(ID, 2));
  }

  @Test
  void aNewsletterWithNoManagingSpaceIsManagedByThePlatformAdministratorsAlone() {
    when(newsletterStorage.getNewsletter(ID)).thenReturn(newsletter());
    when(newsletterStorage.getManagingSpaceIds(ID)).thenReturn(List.of());

    assertEquals(List.of("root", "adam"), service.getManagers(ID, 100));
  }

  @Test
  void theAdministratorsThatCantBeListedLeaveTheOtherManagers() throws Exception {
    when(newsletterStorage.getNewsletter(ID)).thenReturn(newsletter());
    when(newsletterStorage.getManagingSpaceIds(ID)).thenReturn(List.of(4L));
    when(spaceService.canManageSpace(space, "paul")).thenReturn(true);
    when(administrators.load(0, 2)).thenThrow(new IllegalStateException("the organization is not reachable"));

    assertEquals(List.of("paul", "root"), service.getManagers(ID, 100));
  }

  /** The group's first members administer nothing: the rule is applied to each page, never to the first hundred alone */
  @Test
  void theAdministratorsPastTheFirstMembersOfTheirGroupAreFound() throws Exception {
    when(newsletterStorage.getNewsletter(ID)).thenReturn(newsletter());
    when(newsletterStorage.getManagingSpaceIds(ID)).thenReturn(List.of());
    User[] firstPage = new User[100];
    for (int i = 0; i < firstPage.length; i++) {
      firstPage[i] = user("member" + i);
      administrator("member" + i, false);
    }
    when(administrators.getSize()).thenReturn(101);
    when(administrators.load(0, 100)).thenReturn(firstPage);
    User adam = user("adam");
    when(administrators.load(100, 1)).thenReturn(new User[] { adam });

    assertEquals(List.of("root", "adam"), service.getManagers(ID, 100));
  }

  /**
   * A scheduled campaign is read as the last manager who saved the design and,
   * before a first Save, as the creator: the write is handed that question,
   * and its refusal says that nothing was saved
   */
  @Test
  @SuppressWarnings("unchecked")
  void aNewsletterIsScheduledOnlyWhileWhoAnswersForItsContentManagesItAsItsSaveLeavesIt() throws Exception {
    when(newsletterStorage.getNewsletter(ID)).thenReturn(newsletter());
    when(newsletterStorage.getManagingSpaceIds(ID)).thenReturn(List.of(4L));
    identity(5, "paul");
    identity(1, "anna");
    org.exoplatform.social.core.identity.model.Identity saver = new org.exoplatform.social.core.identity.model.Identity("9");
    saver.setRemoteId("root");
    when(identityManager.getOrCreateUserIdentity("root")).thenReturn(saver);
    NewsletterSave save = new NewsletterSave("Weekly", "This week", NewsletterAudienceType.ALL_USERS, List.of(), List.of());
    NewsletterSchedule schedule = new NewsletterSchedule(NewsletterFrequency.WEEKLY, DayOfWeek.FRIDAY.getValue(), LocalTime.of(18, 0), NewsletterSendingMode.AUTOMATIC);
    ArgumentCaptor<Predicate<Newsletter>> schedulable = ArgumentCaptor.forClass(Predicate.class);
    when(newsletterWriter.updateAndSchedule(eq(ID), any(), eq(schedule), eq(Instant.EPOCH), schedulable.capture())).thenReturn(newsletter());

    assertEquals(newsletter(), service.scheduleNewsletter(ID, save, schedule, Instant.EPOCH, "root").newsletter());

    // Its last editor, paul, while he manages its space
    when(spaceService.canManageSpace(space, "paul")).thenReturn(true);
    assertTrue(schedulable.getValue().test(newsletter()));
    when(spaceService.canManageSpace(space, "paul")).thenReturn(false);
    assertFalse(schedulable.getValue().test(newsletter()));
    // No manager saved its design: its creator, anna
    Newsletter neverSaved = new Newsletter(ID, "Weekly", "This week", "weekly", NewsletterAudienceType.SPACES, 1, 0, 0, NewsletterStatus.DRAFT, false,
                                           Instant.EPOCH, Instant.EPOCH, null);
    assertFalse(schedulable.getValue().test(neverSaved));
    when(spaceService.canManageSpace(space, "anna")).thenReturn(true);
    assertTrue(schedulable.getValue().test(neverSaved));
    // Its last editor can no longer be read: its creator, as its preparation falls back
    Newsletter editorGone = new Newsletter(ID, "Weekly", "This week", "weekly", NewsletterAudienceType.SPACES, 1, 0, 77, NewsletterStatus.DRAFT, false,
                                           Instant.EPOCH, Instant.EPOCH, null);
    assertTrue(schedulable.getValue().test(editorGone));
    when(spaceService.canManageSpace(space, "anna")).thenReturn(false);
    assertFalse(schedulable.getValue().test(editorGone));

    when(newsletterWriter.updateAndSchedule(eq(ID), any(), any(), any(), any())).thenThrow(new NewsletterNotSchedulableException("its editor no longer manages it"));
    assertEquals("newsletter.schedule.notManaged",
                 assertThrows(NewsletterSendRefusedException.class, () -> service.scheduleNewsletter(ID, save, schedule, Instant.EPOCH, "root")).getMessage());
  }

  /**
   * Saved without its schedule, a scheduled newsletter tells its saver when
   * its campaigns are skipped: its creator answers for a design no manager
   * saved. A draft, sent by whoever asks, tells nothing for that.
   */
  @Test
  void aSaveOfAScheduledNewsletterWhoseCreatorNoLongerManagesItTellsThatItsCampaignsAreSkipped() throws Exception {
    identity(1, "anna");
    org.exoplatform.social.core.identity.model.Identity saver = new org.exoplatform.social.core.identity.model.Identity("9");
    saver.setRemoteId("root");
    when(identityManager.getOrCreateUserIdentity("root")).thenReturn(saver);
    when(newsletterStorage.getManagingSpaceIds(ID)).thenReturn(List.of(4L));
    NewsletterSave save = new NewsletterSave("Weekly", "This week", NewsletterAudienceType.ALL_USERS, List.of(), List.of());
    Newsletter scheduled = new Newsletter(ID, "Weekly", "This week", "weekly", NewsletterAudienceType.SPACES, 1, 0, 0, NewsletterStatus.SCHEDULED, false,
                                          Instant.EPOCH, Instant.EPOCH, null);
    Newsletter draft = new Newsletter(ID, "Weekly", "This week", "weekly", NewsletterAudienceType.SPACES, 1, 0, 0, NewsletterStatus.DRAFT, false,
                                      Instant.EPOCH, Instant.EPOCH, null);
    when(newsletterStorage.getNewsletter(ID)).thenReturn(scheduled);

    when(newsletterWriter.update(eq(ID), any())).thenReturn(scheduled);
    assertTrue(service.updateNewsletter(ID, save, "root").skipped());
    when(spaceService.canManageSpace(space, "anna")).thenReturn(true);
    assertFalse(service.updateNewsletter(ID, save, "root").skipped());

    // Nobody is asked about a draft's creator: whoever sends it answers for it
    lenient().when(spaceService.canManageSpace(space, "anna")).thenReturn(false);
    when(newsletterWriter.update(eq(ID), any())).thenReturn(draft);
    assertFalse(service.updateNewsletter(ID, save, "root").skipped());
  }

  private void identity(long id, String username) {
    org.exoplatform.social.core.identity.model.Identity identity = new org.exoplatform.social.core.identity.model.Identity(String.valueOf(id));
    identity.setRemoteId(username);
    lenient().when(identityManager.getIdentity(id)).thenReturn(identity);
  }

  @Test
  void anUnknownNewsletterHasNoManager() {
    when(newsletterStorage.getNewsletter(ID)).thenReturn(null);

    assertEquals(List.of(), service.getManagers(ID, 100));
  }

  private void administrator(String username, boolean administrator) {
    Identity identity = new Identity(username);
    lenient().when(userAcl.getUserIdentity(username)).thenReturn(identity);
    lenient().when(userAcl.isAdministrator(identity)).thenReturn(administrator);
  }

  private static User user(String username) {
    User user = mock(User.class);
    lenient().when(user.getUserName()).thenReturn(username);
    return user;
  }

  private static Newsletter newsletter() {
    return new Newsletter(ID, "Weekly", "This week", "weekly", NewsletterAudienceType.SPACES, 1, 0, 5, NewsletterStatus.SCHEDULED, false, Instant.EPOCH,
                          Instant.EPOCH, null);
  }

}
