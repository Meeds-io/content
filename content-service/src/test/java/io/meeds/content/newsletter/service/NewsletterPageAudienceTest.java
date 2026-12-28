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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterDetails;
import io.meeds.layout.model.AudienceAccess;
import io.meeds.layout.model.RecipientsAccess;

@ExtendWith(MockitoExtension.class)
class NewsletterPageAudienceTest {

  private static final long               ID         = 3L;

  private static final String             MARY       = "mary";

  private static final long               MARY_ID    = 9L;

  private static final PageKey            LIVE_PAGE  = PageKey.parse("portal::newsletters::nl3_live");

  private static final PageKey            MARYS      = PageKey.parse("portal::newsletters::nl3_live_draft_mary");

  private static final List<NewsletterAudience> AUDIENCE = List.of(new NewsletterAudience(NewsletterAudienceKind.SPACE, "4"));

  @Mock
  private NewsletterSiteService           newsletterSiteService;

  @Mock
  private NewsletterDesignService         newsletterDesignService;

  @Mock
  private NewsletterService               newsletterService;

  @Mock
  private IdentityManager                 identityManager;

  @Mock
  private org.exoplatform.social.core.space.spi.SpaceService spaceService;

  @Mock
  private org.exoplatform.services.organization.OrganizationService organizationService;

  @Spy
  @InjectMocks
  private NewsletterRecipientsService     plugin;

  private final RecipientsAccess          recipients = spaceId -> true;

  @BeforeEach
  void setUp() throws Exception {
    lenient().when(newsletterSiteService.getSiteName()).thenReturn("newsletters");
    lenient().doReturn(recipients).when(plugin).getRecipientsAccess(AUDIENCE);
    // The audience names users, but where a case says it names none
    lenient().doReturn(true).when(plugin).hasUserRecipient(AUDIENCE);
    Identity mary = mock(Identity.class);
    lenient().when(mary.getId()).thenReturn(String.valueOf(MARY_ID));
    lenient().when(identityManager.getOrCreateUserIdentity(MARY)).thenReturn(mary);
  }

  @Test
  void aManagerOfTheLivePageGetsWhatEveryUserRecipientCanOpen() throws Exception {
    design(0L, null);
    details(NewsletterAudienceType.SPACES, 0L);

    AudienceAccess access = plugin.getPageAudienceAccess(LIVE_PAGE, MARY);
    assertTrue(access.isEveryUserRecipient());
    assertSame(recipients, access.recipientsAccess());
  }

  @Test
  void aPublicNewslettersLivePageShowsWhatItsLastEditorCanOpenTheRequesterBeforeTheFirstSave() throws Exception {
    design(0L, null);
    details(NewsletterAudienceType.PUBLIC, 12L);
    Identity john = mock(Identity.class);
    when(john.getRemoteId()).thenReturn("john");
    when(identityManager.getIdentity(12L)).thenReturn(john);
    assertEquals(AudienceAccess.editor("john"), plugin.getPageAudienceAccess(LIVE_PAGE, MARY));

    details(NewsletterAudienceType.PUBLIC, 0L);
    assertEquals(AudienceAccess.editor(MARY), plugin.getPageAudienceAccess(LIVE_PAGE, MARY));
  }

  @Test
  void theRequestersDraftUnderTheirLockInForceShowsTheRecipientsViewOrTheirOwn() throws Exception {
    design(MARY_ID, Instant.now());
    details(NewsletterAudienceType.GROUPS, 12L);
    assertSame(recipients, plugin.getPageAudienceAccess(MARYS, MARY).recipientsAccess());

    details(NewsletterAudienceType.PUBLIC, 12L);
    Identity john = mock(Identity.class);
    lenient().when(john.getRemoteId()).thenReturn("john");
    lenient().when(identityManager.getIdentity(12L)).thenReturn(john);
    assertEquals(AudienceAccess.editor(MARY), plugin.getPageAudienceAccess(MARYS, MARY), "the editing manager, not the last editor");
  }

  /**
   * A newsletter whose audience entries hold no enabled user is sent to email
   * addresses only: it answers like a Public one
   */
  @Test
  void aNewsletterSentToNoUserShowsWhatTheOneWhoAnswersForItCanOpen() throws Exception {
    design(MARY_ID, Instant.now());
    details(NewsletterAudienceType.GROUPS, 12L);
    Identity john = mock(Identity.class);
    lenient().when(john.getRemoteId()).thenReturn("john");
    lenient().when(identityManager.getIdentity(12L)).thenReturn(john);
    doReturn(false).when(plugin).hasUserRecipient(AUDIENCE);

    assertEquals(AudienceAccess.editor(MARY), plugin.getPageAudienceAccess(MARYS, MARY), "the editing manager");
    assertEquals(AudienceAccess.editor("john"), plugin.getPageAudienceAccess(LIVE_PAGE, MARY), "the last editor");
  }

  @Test
  void aDraftWhoseLockIsStaleOrAnothersOrAnotherManagersDraftGetsNoAnswer() throws Exception {
    lenientDetails();
    design(MARY_ID, Instant.now().minus(3, ChronoUnit.HOURS));
    assertNull(plugin.getPageAudienceAccess(MARYS, MARY), "a stale lock");

    design(10L, Instant.now());
    assertNull(plugin.getPageAudienceAccess(MARYS, MARY), "another manager's lock");

    design(MARY_ID, Instant.now());
    assertNull(plugin.getPageAudienceAccess(PageKey.parse("portal::newsletters::nl3_live_draft_john"), MARY), "john's draft");
  }

  @Test
  void aPageThatIsNotTheNewslettersLiveOneGetsNoAnswer() throws Exception {
    design(0L, null);
    lenientDetails();

    assertNull(plugin.getPageAudienceAccess(PageKey.parse("portal::newsletters::nl3_retired"), MARY), "a retired page");
    assertNull(plugin.getPageAudienceAccess(PageKey.parse("portal::dw::nl3_live"), MARY), "another site");
    assertNull(plugin.getPageAudienceAccess(PageKey.parse("portal::newsletters::home"), MARY), "a page of no newsletter");
    assertNull(plugin.getPageAudienceAccess(LIVE_PAGE, null), "no requester");
  }

  /** A page whose name is no newsletter's is answered before any read */
  @Test
  void aPageOfNoNewsletterIsAnsweredWithoutAnyRead() {
    assertNull(plugin.getPageAudienceAccess(PageKey.parse("portal::dw::highlights"), MARY));
    assertNull(plugin.getPageAudienceAccess(null, MARY));
    verifyNoInteractions(newsletterSiteService, newsletterDesignService, newsletterService);
  }

  /**
   * One who no longer manages the newsletter, as the AI introduction written
   * as a former manager asks, gets on the live page only what all users open,
   * never the page's own permissions; on a draft, nothing
   */
  @Test
  void aRequesterWhoDoesNotManageTheNewsletterGetsOnlyWhatAllUsersOpen() throws Exception {
    design(MARY_ID, Instant.now());
    when(newsletterService.getNewsletter(ID, MARY)).thenThrow(new ObjectNotFoundException("not managed"));

    AudienceAccess access = plugin.getPageAudienceAccess(LIVE_PAGE, MARY);
    assertNotNull(access, "never the page's own permissions");
    assertTrue(access.isEveryUserRecipient());
    assertFalse(access.recipientsAccess().noUserRecipientOutside(4L));
    assertNull(plugin.getPageAudienceAccess(MARYS, MARY), "a draft");
  }

  @Test
  void aNewsletterWithNoPageOrNoSiteGetsNoAnswer() {
    when(newsletterDesignService.getDesign(ID)).thenReturn(new NewsletterDesign(ID, null, 0L, 0L, 0, 0L, null, null, 0));
    assertNull(plugin.getPageAudienceAccess(LIVE_PAGE, MARY));

    when(newsletterSiteService.getSiteName()).thenReturn(null);
    assertNull(plugin.getPageAudienceAccess(LIVE_PAGE, MARY));
  }

  /**
   * The newsletter, readable by the requester: a page or draft that must get
   * no answer would get one, not fail, if its check were gone
   */
  private void lenientDetails() throws Exception {
    lenient().when(newsletterService.getNewsletter(ID, MARY))
             .thenReturn(new NewsletterDetails(new Newsletter(ID, "Weekly", null, "weekly", NewsletterAudienceType.SPACES, 1L, 0L, 0L,
                                                              NewsletterStatus.DRAFT, false, Instant.now(), Instant.now(), null),
                                               AUDIENCE,
                                               List.of()));
  }

  private void design(long lockedBy, Instant lockedAt) {
    when(newsletterDesignService.getDesign(ID)).thenReturn(new NewsletterDesign(ID,
                                                                                LIVE_PAGE.getName(),
                                                                                77L,
                                                                                1L,
                                                                                2,
                                                                                lockedBy,
                                                                                lockedAt,
                                                                                lockedBy == 0 ? null : "opening",
                                                                                2));
  }

  private void details(NewsletterAudienceType audienceType, long lastEditorId) throws Exception {
    Newsletter newsletter = new Newsletter(ID,
                                           "Weekly",
                                           null,
                                           "weekly",
                                           audienceType,
                                           1L,
                                           0L,
                                           lastEditorId,
                                           NewsletterStatus.DRAFT,
                                           false,
                                           Instant.now(),
                                           Instant.now(), null);
    when(newsletterService.getNewsletter(ID, MARY)).thenReturn(new NewsletterDetails(newsletter,
                                                                                    audienceType == NewsletterAudienceType.PUBLIC ? List.of() :
                                                                                                                                  AUDIENCE,
                                                                                    List.of()));
  }

}
