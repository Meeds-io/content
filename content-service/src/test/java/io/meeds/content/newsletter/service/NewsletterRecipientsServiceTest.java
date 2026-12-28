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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.services.organization.Group;
import org.exoplatform.services.organization.GroupHandler;
import org.exoplatform.services.organization.Membership;
import org.exoplatform.services.organization.MembershipHandler;
import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.organization.User;
import org.exoplatform.services.organization.UserHandler;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.layout.model.AudienceAccess;
import io.meeds.layout.model.RecipientsAccess;

@ExtendWith(MockitoExtension.class)
class NewsletterRecipientsServiceTest {

  private static final long           SALES_ID  = 4L;

  private static final String         GROUP     = "/platform/sales-team";

  @Mock
  private SpaceService                spaceService;

  @Mock
  private OrganizationService         organizationService;

  @Mock
  private GroupHandler                groupHandler;

  @Mock
  private MembershipHandler           membershipHandler;

  @Mock
  private UserHandler                 userHandler;

  @Mock
  private IdentityManager             identityManager;

  @InjectMocks
  private NewsletterRecipientsService service;

  private final Space                 sales     = space(SALES_ID, "/spaces/sales", "mary", "john");

  @BeforeEach
  void setUp() throws Exception {
    lenient().when(organizationService.getGroupHandler()).thenReturn(groupHandler);
    lenient().when(organizationService.getMembershipHandler()).thenReturn(membershipHandler);
    lenient().when(organizationService.getUserHandler()).thenReturn(userHandler);
    lenient().when(spaceService.getSpaceById(SALES_ID)).thenReturn(sales);
    lenient().when(userHandler.findUserByName(anyString())).thenReturn(mock(User.class));
  }

  @Test
  void aGroupWhoseEnabledUsersAreAllInsideTheSpaceKeepsItsContent() throws Exception {
    group(GROUP, "mary", "john", "mary");

    assertTrue(service.noRecipientOutside(entry(NewsletterAudienceKind.GROUP, GROUP), SALES_ID));
  }

  @Test
  void anEnabledUserOutsideTheSpaceLeavesItsContentOut() throws Exception {
    group(GROUP, "mary", "paul");

    assertFalse(service.noRecipientOutside(entry(NewsletterAudienceKind.GROUP, GROUP), SALES_ID));
  }

  @Test
  void aDisabledUserOrAPlatformAdministratorOutsideTheSpaceGetsNothingOrOpensAll() throws Exception {
    group(GROUP, "mary", "disabled", "root");
    // Lenient: the service asks every user outside the space, each stub
    // answering only its own
    lenient().when(userHandler.findUserByName("disabled")).thenReturn(null);
    lenient().when(spaceService.isSuperManager("root")).thenReturn(true);

    assertTrue(service.noRecipientOutside(entry(NewsletterAudienceKind.GROUP, GROUP), SALES_ID));
  }

  @Test
  void theGuestsAreTheExternalUsers() throws Exception {
    group(SpaceUtils.PLATFORM_EXTERNALS_GROUP, "john");
    assertTrue(service.noRecipientOutside(entry(NewsletterAudienceKind.GUESTS, null), SALES_ID));

    group(SpaceUtils.PLATFORM_EXTERNALS_GROUP, "john", "paul");
    assertFalse(service.noRecipientOutside(entry(NewsletterAudienceKind.GUESTS, null), SALES_ID));
  }

  @Test
  void theMembersOfTheSpaceItselfAreInsideItWithoutReadingThem() {
    assertTrue(service.noRecipientOutside(entry(NewsletterAudienceKind.SPACE, String.valueOf(SALES_ID)), SALES_ID));
    assertTrue(service.noRecipientOutside(entry(NewsletterAudienceKind.GROUP, "/spaces/sales"), SALES_ID));
    verifyNoInteractions(groupHandler);
  }

  @Test
  void anotherSpacesMembersMustAllBeInsideTheSpace() throws Exception {
    when(spaceService.getSpaceById(5L)).thenReturn(space(5L, "/spaces/marketing", "mary"));
    group("/spaces/marketing", "mary");
    assertTrue(service.noRecipientOutside(entry(NewsletterAudienceKind.SPACE, "5"), SALES_ID));

    group("/spaces/marketing", "mary", "paul");
    assertFalse(service.noRecipientOutside(entry(NewsletterAudienceKind.SPACE, "5"), SALES_ID));
  }

  @Test
  void allUsersInternalUsersAndPublicAreNeverAllInsideASpace() {
    assertFalse(service.noRecipientOutside(entry(NewsletterAudienceKind.ALL_USERS, null), SALES_ID));
    assertFalse(service.noRecipientOutside(entry(NewsletterAudienceKind.INTERNAL, null), SALES_ID));
    assertFalse(service.noRecipientOutside(entry(NewsletterAudienceKind.PUBLIC, null), SALES_ID));
  }

  @Test
  void anEntryOrASpaceThatCannotBeReadLeavesTheContentOut() throws Exception {
    assertFalse(service.noRecipientOutside(entry(NewsletterAudienceKind.GROUP, GROUP), 9L), "unknown space");
    assertFalse(service.noRecipientOutside(entry(NewsletterAudienceKind.GROUP, " "), SALES_ID), "blank group");
    assertFalse(service.noRecipientOutside(entry(NewsletterAudienceKind.SPACE, "sales"), SALES_ID), "audience space with no id");
    when(spaceService.getSpaceById(6L)).thenReturn(space(6L, null, "paul"));
    assertFalse(service.noRecipientOutside(entry(NewsletterAudienceKind.SPACE, "6"), SALES_ID), "audience space with no group");
    when(groupHandler.findGroupById(GROUP)).thenThrow(new IllegalStateException("organization down"));
    assertFalse(service.noRecipientOutside(entry(NewsletterAudienceKind.GROUP, GROUP), SALES_ID), "unreadable group");
  }

  /**
   * The check is asked item by item once the page's answer is returned, where
   * nothing handles a failure: a space that cannot be read, the item's or one
   * of the audience, leaves the content out and throws nothing
   */
  @Test
  void aSpaceWhoseReadFailsLeavesTheContentOutAndThrowsNothing() throws Exception {
    group(GROUP, "mary");
    when(spaceService.getSpaceById(9L)).thenThrow(new IllegalStateException("space storage down"));

    assertFalse(service.noRecipientOutside(entry(NewsletterAudienceKind.GROUP, GROUP), 9L), "unreadable space");
    assertFalse(service.noRecipientOutside(entry(NewsletterAudienceKind.SPACE, "9"), SALES_ID), "unreadable audience space");
    RecipientsAccess access = service.getRecipientsAccess(List.of(entry(NewsletterAudienceKind.SPACE, "9")));
    assertFalse(access.noUserRecipientOutside(SALES_ID), "through the answer");
    assertFalse(access.noUserRecipientOutside(9L), "through the answer, the unreadable space itself");
  }

  /**
   * A group or a space that no longer exists names no one, here as when the
   * audience is asked whether it names a user: it keeps no space's content
   * out of a newsletter whose other entries are all inside that space
   */
  @Test
  void anEntryWhoseGroupOrSpaceNoLongerExistsHasNoUserOutside() throws Exception {
    assertTrue(service.noRecipientOutside(entry(NewsletterAudienceKind.GROUP, "/gone"), SALES_ID), "group that no longer exists");
    assertTrue(service.noRecipientOutside(entry(NewsletterAudienceKind.SPACE, "8"), SALES_ID), "audience space that no longer exists");

    RecipientsAccess access = service.getRecipientsAccess(List.of(entry(NewsletterAudienceKind.GROUP, "/gone"),
                                                                  entry(NewsletterAudienceKind.SPACE, String.valueOf(SALES_ID))));
    assertTrue(access.noUserRecipientOutside(SALES_ID));

    group(GROUP, "mary", "paul");
    assertFalse(service.getRecipientsAccess(List.of(entry(NewsletterAudienceKind.GROUP, "/gone"), entry(NewsletterAudienceKind.GROUP, GROUP)))
                       .noUserRecipientOutside(SALES_ID),
                "another entry's user outside still leaves the content out");
  }

  @Test
  void theMembershipsOfALargeGroupAreReadByPages() throws Exception {
    List<String> users = new ArrayList<>();
    for (int i = 0; i < NewsletterRecipientsService.MEMBERSHIPS_PAGE + 20; i++) {
      users.add("mary");
    }
    users.add("paul");
    ListAccess<Membership> memberships = group(GROUP, users.toArray(String[]::new));

    assertFalse(service.noRecipientOutside(entry(NewsletterAudienceKind.GROUP, GROUP), SALES_ID));
    verify(memberships, times(2)).load(anyInt(), anyInt());
  }

  @Test
  void everyEntryOfTheAudienceMustKeepTheContentAndEachSpaceIsReadOncePerAnswer() throws Exception {
    group(GROUP, "mary");
    RecipientsAccess access = service.getRecipientsAccess(List.of(entry(NewsletterAudienceKind.GROUP, GROUP),
                                                                  entry(NewsletterAudienceKind.SPACE, String.valueOf(SALES_ID))));
    assertTrue(access.noUserRecipientOutside(SALES_ID));
    assertTrue(access.noUserRecipientOutside(SALES_ID));
    verify(spaceService, times(2)).getSpaceById(SALES_ID);

    assertFalse(service.getRecipientsAccess(List.of(entry(NewsletterAudienceKind.GROUP, GROUP),
                                                    entry(NewsletterAudienceKind.ALL_USERS, null)))
                       .noUserRecipientOutside(SALES_ID));
    assertFalse(service.getRecipientsAccess(List.of()).noUserRecipientOutside(SALES_ID), "no recipient entry");
  }

  /**
   * An audience names a user when one of its entries holds an enabled user:
   * All users and Internal users always do; a Guests group with no external
   * user, a group of disabled users and a space with none do not; an entry
   * that cannot be read is taken as naming one
   */
  @Test
  void anAudienceNamesAUserOnlyWhenAnEntryHoldsAnEnabledOne() throws Exception {
    group(SpaceUtils.PLATFORM_EXTERNALS_GROUP);
    group(GROUP, "disabled");
    lenient().when(userHandler.findUserByName("disabled")).thenReturn(null);
    assertFalse(service.hasUserRecipient(List.of(entry(NewsletterAudienceKind.GUESTS, null), entry(NewsletterAudienceKind.GROUP, GROUP))));
    assertFalse(service.hasUserRecipient(List.of(entry(NewsletterAudienceKind.GROUP, "/gone"))), "a group that does not exist");

    group("/spaces/sales", "mary");
    assertTrue(service.hasUserRecipient(List.of(entry(NewsletterAudienceKind.GROUP, GROUP), entry(NewsletterAudienceKind.SPACE, String.valueOf(SALES_ID)))));
    assertTrue(service.hasUserRecipient(List.of(entry(NewsletterAudienceKind.ALL_USERS, null))));
    assertTrue(service.hasUserRecipient(List.of(entry(NewsletterAudienceKind.INTERNAL, null))));
    assertFalse(service.hasUserRecipient(List.of(entry(NewsletterAudienceKind.SPACE, "8"))), "a space that does not exist");
    when(spaceService.getSpaceById(9L)).thenThrow(new IllegalStateException("space storage down"));
    assertTrue(service.hasUserRecipient(List.of(entry(NewsletterAudienceKind.SPACE, "9"))), "a space that cannot be read");
    when(groupHandler.findGroupById("/platform/broken")).thenThrow(new IllegalStateException("organization down"));
    assertTrue(service.hasUserRecipient(List.of(entry(NewsletterAudienceKind.GROUP, "/platform/broken"))), "a group that cannot be read");
  }

  @SuppressWarnings("unchecked")
  private ListAccess<Membership> group(String groupId, String... usernames) throws Exception {
    Group group = mock(Group.class);
    lenient().when(groupHandler.findGroupById(groupId)).thenReturn(group);
    List<Membership> memberships = new ArrayList<>();
    for (String username : usernames) {
      Membership membership = mock(Membership.class);
      lenient().when(membership.getUserName()).thenReturn(username);
      memberships.add(membership);
    }
    ListAccess<Membership> access = mock(ListAccess.class);
    lenient().when(access.getSize()).thenReturn(memberships.size());
    lenient().when(access.load(anyInt(), anyInt())).thenAnswer(invocation -> {
      int offset = invocation.getArgument(0);
      int limit = invocation.getArgument(1);
      return memberships.subList(offset, Math.min(memberships.size(), offset + limit)).toArray(Membership[]::new);
    });
    lenient().when(membershipHandler.findAllMembershipsByGroup(group)).thenReturn(access);
    return access;
  }

  private static NewsletterAudience entry(NewsletterAudienceKind kind, String reference) {
    return new NewsletterAudience(kind, reference);
  }

  private static Space space(long id, String groupId, String... members) {
    Space space = new Space();
    space.setId(String.valueOf(id));
    space.setGroupId(groupId);
    space.setMembers(members);
    return space;
  }

  /** A content link's title is for users only when each of them is in one of the groups that open it */
  @Test
  void everyUserOfTheAudienceMustBeInOneOfTheGroups() throws Exception {
    users(GROUP, "mary", "john", "root");
    users("/spaces/a", "mary");
    users("/spaces/b", "john");
    users("/spaces/sales", "mary", "paul");
    lenient().when(spaceService.isSuperManager("root")).thenReturn(true);

    Predicate<List<String>> access = service.getGroupsAccess(List.of(entry(NewsletterAudienceKind.GROUP, GROUP)));
    assertTrue(access.test(List.of("/spaces/a", "/spaces/b")));
    assertFalse(access.test(List.of("/spaces/a")));
    assertFalse(access.test(List.of("/gone")));
    assertTrue(service.getGroupsAccess(List.of(entry(NewsletterAudienceKind.SPACE, String.valueOf(SALES_ID)))).test(List.of("/spaces/sales")));
    assertFalse(service.getGroupsAccess(List.of(entry(NewsletterAudienceKind.GROUP, GROUP), entry(NewsletterAudienceKind.SPACE, String.valueOf(SALES_ID))))
                       .test(List.of(GROUP)));
  }

  @Test
  void anAudienceOfAllUsersOrOfNoneOrUnreadableIsInsideNoGroup() throws Exception {
    for (NewsletterAudienceKind kind : List.of(NewsletterAudienceKind.ALL_USERS, NewsletterAudienceKind.INTERNAL, NewsletterAudienceKind.PUBLIC)) {
      assertFalse(service.getGroupsAccess(List.of(entry(kind, null))).test(List.of(GROUP)), kind.name());
    }
    assertFalse(service.getGroupsAccess(List.of()).test(List.of(GROUP)));
    when(groupHandler.findGroupById("/spaces/a")).thenThrow(new IllegalStateException("organization down"));
    assertFalse(service.getGroupsAccess(List.of(entry(NewsletterAudienceKind.GUESTS, null))).test(List.of("/spaces/a")));
  }

  @Test
  void aCampaignIsReadForItsOwnAudience() throws Exception {
    assertEquals(AudienceAccess.editor("editor"), service.getCampaignAccess(List.of(entry(NewsletterAudienceKind.PUBLIC, null)), "editor"));
    assertEquals(AudienceAccess.editor("editor"), service.getCampaignAccess(List.of(entry(NewsletterAudienceKind.GROUP, "/gone")), "editor"));
    group(GROUP, "mary");
    AudienceAccess access = service.getCampaignAccess(List.of(entry(NewsletterAudienceKind.GROUP, GROUP)), "editor");
    assertTrue(access.isEveryUserRecipient());
    assertTrue(access.recipientsAccess().noUserRecipientOutside(SALES_ID));
  }

  /** A design picked from a template and never saved has no editor: who asked for the campaign answers for it */
  @Test
  void aCampaignIsReadAsWhoAskedForItUntilItsDesignIsSaved() {
    when(identityManager.getIdentity(7L)).thenReturn(new Identity("organization", "requester"));
    when(identityManager.getIdentity(8L)).thenReturn(new Identity("organization", "editor"));
    assertEquals("requester", service.getCampaignEditor(newsletter(0), 7));
    assertEquals("editor", service.getCampaignEditor(newsletter(8), 7));
    assertNull(service.getCampaignEditor(newsletter(0), 9));
  }

  private static Newsletter newsletter(long lastEditorId) {
    return new Newsletter(3, "weekly", "weekly", "weekly", NewsletterAudienceType.PUBLIC, 0, 0, lastEditorId, NewsletterStatus.DRAFT, false, null, null, null);
  }

  @SuppressWarnings("unchecked")
  private void users(String groupId, String... usernames) throws Exception {
    Group group = mock(Group.class);
    lenient().when(groupHandler.findGroupById(groupId)).thenReturn(group);
    User[] users = Stream.of(usernames).map(username -> {
      User user = mock(User.class);
      lenient().when(user.getUserName()).thenReturn(username);
      return user;
    }).toArray(User[]::new);
    ListAccess<User> access = mock(ListAccess.class);
    lenient().when(access.getSize()).thenReturn(users.length);
    lenient().when(access.load(0, users.length)).thenReturn(users);
    lenient().when(userHandler.findUsersByGroupId(groupId)).thenReturn(access);
  }

}
