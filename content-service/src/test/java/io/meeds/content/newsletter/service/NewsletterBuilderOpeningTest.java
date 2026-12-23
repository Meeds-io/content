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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.navigation.NodeData;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.content.activitylist.service.ActivityListSettingsService;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterDesignLock;
import io.meeds.content.newsletter.model.NewsletterDesignOpening;
import io.meeds.content.newsletter.model.NewsletterDetails;
import io.meeds.content.newsletter.model.NewsletterDraftWindows;
import io.meeds.content.newsletter.storage.NewsletterDesignStorage;
import io.meeds.content.newsletter.storage.NewsletterDraftStorage;
import io.meeds.layout.model.ApplicationSettingsContext;
import io.meeds.layout.model.EmailRendererSettingContext;
import io.meeds.layout.plugin.EmailRendererPlugin;
import io.meeds.layout.service.EmailRendererService;

/**
 * The opening of the page builder, through the Service: the lock, the layout
 * and the content calls it makes, in their order, for each outcome.
 */
@ExtendWith(MockitoExtension.class)
class NewsletterBuilderOpeningTest {

  private static final long       ID         = 3L;

  private static final long       NODE       = 77L;

  private static final String     USER       = "mary";

  private static final long       USER_ID    = 9L;

  private static final String     HOLDER     = "john";

  private static final long       HOLDER_ID  = 5L;

  private static final PageKey    LIVE_PAGE  = PageKey.parse("portal::newsletters::nl3_live");

  private static final PageKey    DRAFT_PAGE = PageKey.parse("portal::newsletters::nl3_live_draft_mary");

  private static final String     IMAGE      = "content/Image";

  private static final String     IMAGE_TYPE = "imagePortlet";

  @Mock
  private NewsletterDesignStorage newsletterDesignStorage;

  @Mock
  private NewsletterDesignWriter  newsletterDesignWriter;

  @Mock
  private NewsletterService       newsletterService;

  @Mock
  private NewsletterSiteService   newsletterSiteService;

  @Mock
  private NewsletterLayout        newsletterLayout;

  @Spy
  private NewsletterPageMarker    newsletterPageMarker    = new NewsletterPageMarker();

  @Mock
  private EmailRendererService    emailRendererService;

  @Mock
  private UserACL                 userAcl;

  @Mock
  private IdentityManager         identityManager;

  @Mock
  private EmailRendererPlugin     imageRenderer;

  @Mock
  private NodeData                draftNode;

  @Mock
  private NewsletterDraftStorage  newsletterDraftStorage;

  @Mock
  private ActivityListSettingsService activityListSettingsService;

  @Mock
  private ListenerService         listenerService;

  /** The real component, over the same mocks: the opening is checked through it */
  @Spy
  private NewsletterDesignContent newsletterDesignContent = new NewsletterDesignContent();

  @InjectMocks
  private NewsletterBuilderService newsletterBuilderService;

  private final org.exoplatform.services.security.Identity aclIdentity = new org.exoplatform.services.security.Identity(USER);

  /** The lock the opening asked for, once it was taken */
  private final AtomicReference<NewsletterDesignLock> lockTaken = new AtomicReference<>();

  /** Whether the draft was made: its windows are read only then */
  private final AtomicBoolean     draftMade               = new AtomicBoolean();

  /** Whether the draft was made inside the module's marker */
  private final AtomicBoolean     madeInsideMarker        = new AtomicBoolean();

  /** For each draft deleted, whether it was deleted inside the module's marker */
  private final List<Boolean>     deletedInsideMarker     = new ArrayList<>();

  private NewsletterDesign        designRead              = design(4, 0L, null, null);

  private List<ApplicationSettingsContext> draftWindows   = new ArrayList<>();

  @BeforeEach
  void setUp() throws Exception {
    ReflectionTestUtils.setField(newsletterDesignContent, "newsletterDesignStorage", newsletterDesignStorage);
    ReflectionTestUtils.setField(newsletterDesignContent, "newsletterLayout", newsletterLayout);
    ReflectionTestUtils.setField(newsletterDesignContent, "newsletterPageMarker", newsletterPageMarker);
    ReflectionTestUtils.setField(newsletterDesignContent, "emailRendererService", emailRendererService);
    ReflectionTestUtils.setField(newsletterDesignContent, "userAcl", userAcl);
    ReflectionTestUtils.setField(newsletterDesignContent, "identityManager", identityManager);

    lenient().when(newsletterService.getNewsletter(ID, USER)).thenReturn(new NewsletterDetails(null, List.of(), List.of()));
    lenient().when(newsletterSiteService.getSiteName()).thenReturn("newsletters");
    lenient().when(userAcl.getUserIdentity(USER)).thenReturn(aclIdentity);
    lenient().when(identityManager.getOrCreateUserIdentity(USER)).thenReturn(socialIdentity(USER_ID, USER, "Mary Major"));
    lenient().when(identityManager.getIdentity(String.valueOf(HOLDER_ID))).thenReturn(socialIdentity(HOLDER_ID, HOLDER, "John Doe"));
    lenient().when(imageRenderer.getSettingType()).thenReturn(IMAGE_TYPE);
    lenient().when(imageRenderer.getApplicationKey()).thenReturn(IMAGE);
    lenient().when(imageRenderer.isReady()).thenReturn(true);
    lenient().when(emailRendererService.getRenderer(IMAGE)).thenReturn(imageRenderer);
    // A copy takes the name the module chose, and is recorded under the page asked
    lenient().when(imageRenderer.copySetting(nullable(String.class), any()))
             .thenAnswer(invocation -> invocation.getArgument(1, EmailRendererSettingContext.class).getSettingName());
    lenient().when(imageRenderer.getSettingPageReference(startsWith("Untitled-"))).thenReturn(LIVE_PAGE.format());
    lenient().when(imageRenderer.getSettingPageReference("live-image")).thenReturn(LIVE_PAGE.format());
    lenient().when(newsletterDesignStorage.isLiveSetting(ID, IMAGE_TYPE, "live-image")).thenReturn(true);

    // The design as read before the lock, then as the lock names the opening
    lenient().when(newsletterDesignStorage.getDesign(ID)).thenAnswer(invocation -> {
      NewsletterDesignLock lock = lockTaken.get();
      return lock == null ? designRead : design(4, lock.identityId(), lock.now(), lock.opening());
    });
    lenient().when(newsletterDesignWriter.openDesign(any())).thenAnswer(invocation -> {
      lockTaken.set(invocation.getArgument(0));
      return true;
    });
    lenient().when(newsletterLayout.getWindows(LIVE_PAGE, USER)).thenReturn(List.of(window(11L, IMAGE, "live-image")));
    lenient().when(newsletterLayout.getDraftWindows(LIVE_PAGE, USER)).thenAnswer(invocation -> draftMade.get() ? draftWindows : List.of());
    lenient().doAnswer(invocation -> deletedInsideMarker.add(newsletterPageMarker.isMarked(ID)))
             .when(newsletterLayout)
             .deleteDraft(any(), anyLong(), anyString());
    lenient().when(draftNode.getId()).thenReturn("88");
    lenient().when(newsletterLayout.isNodeOf(NODE, LIVE_PAGE)).thenReturn(true);
    lenient().when(newsletterLayout.createDraft(NODE, USER)).thenAnswer(invocation -> {
      madeInsideMarker.set(newsletterPageMarker.isMarked(ID));
      draftMade.set(true);
      return draftNode;
    });
  }

  @Test
  void testAnOpeningTakesTheLockThenMakesTheDraftAndCopiesEachSettingItsWindowsName() throws Exception {
    ApplicationSettingsContext image = window(12L, IMAGE, "live-image");
    ApplicationSettingsContext unnamed = window(13L, IMAGE, null);
    ApplicationSettingsContext other = window(14L, "social/Other", "its-own");
    draftWindows = List.of(image, unnamed, other);

    NewsletterDesignOpening opening = newsletterBuilderService.openDesign(ID, null, USER);

    NewsletterDesignLock lock = lockTaken.get();
    assertEquals(lock.opening(), opening.opening());
    assertEquals(NODE, opening.nodeId());
    assertEquals(88L, opening.draftNodeId());
    assertEquals(ID, lock.newsletterId());
    assertEquals(USER_ID, lock.identityId());
    assertNull(lock.takeOverOpening());
    assertEquals(LIVE_PAGE.getName(), lock.pageName(), "the page the opening read");
    assertEquals(Duration.ofHours(2), Duration.between(lock.staleBefore(), lock.now()));
    assertTrue(madeInsideMarker.get(), "the draft is made inside the module's marker");
    assertEquals(List.of(true), deletedInsideMarker, "the draft left is deleted inside the module's marker");
    assertFalse(newsletterPageMarker.isMarked(ID), "the marker is cleared");

    InOrder order = inOrder(newsletterDesignWriter, newsletterLayout, imageRenderer);
    order.verify(newsletterDesignWriter).openDesign(lock);
    order.verify(newsletterLayout).deleteDraft(LIVE_PAGE, NODE, USER);
    order.verify(newsletterLayout).createDraft(NODE, USER);
    ArgumentCaptor<EmailRendererSettingContext> context = ArgumentCaptor.forClass(EmailRendererSettingContext.class);
    order.verify(imageRenderer).copySetting(eq("live-image"), context.capture());
    String copy = context.getValue().getSettingName();
    order.verify(newsletterLayout).markOwner(image, Map.of("name", copy));
    assertTrue(copy.startsWith("Untitled-12-"), copy);
    assertNotEquals("live-image", copy);
    assertEquals(LIVE_PAGE.format(), context.getValue().getPageReference(), "the copy is recorded under the live page");
    assertSame(aclIdentity, context.getValue().getIdentity(), "the copy is made as the requester");
    assertEquals(USER_ID, context.getValue().getIdentityId());

    verify(imageRenderer, times(1)).copySetting(anyString(), any());
    verify(imageRenderer, never()).copySetting(isNull(), any());
    verify(imageRenderer, never()).createSetting(any());
    verify(newsletterLayout, never()).markOwner(eq(unnamed), any());
    verify(newsletterLayout, never()).markOwner(eq(other), any());
    verify(imageRenderer, never()).deleteSetting(anyString(), any());
    verify(newsletterDesignWriter, never()).releaseDesign(anyLong(), anyLong(), anyString());
  }

  @Test
  void testAnOpeningByOneWhoDoesNotManageTheNewsletterTakesNoLock() throws Exception {
    when(newsletterService.getNewsletter(ID, USER)).thenThrow(new ObjectNotFoundException("not managed"));

    assertThrows(ObjectNotFoundException.class, () -> newsletterBuilderService.openDesign(ID, null, USER));
    verifyNothingOpened();
  }

  @Test
  void testANewsletterWithoutDesignIsNotOpened() throws Exception {
    designRead = new NewsletterDesign(ID, null, 0L, 0L, 0, 0L, null, null, 0);
    assertSame(NewsletterDesignConflictException.class,
               assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.openDesign(ID, null, USER)).getClass());

    when(newsletterDesignStorage.getDesign(ID)).thenReturn(null);
    assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.openDesign(ID, null, USER));
    verifyNothingOpened();
  }

  /**
   * Another manager's lock in force refuses the opening before any write,
   * naming that manager, until the take-over is confirmed
   */
  @Test
  void testAnotherManagersLockInForceRefusesTheOpeningAndNamesThem() throws Exception {
    designRead = design(4, HOLDER_ID, Instant.now().minus(1, ChronoUnit.HOURS), "theirs");

    NewsletterDesignLockedException refused = assertThrows(NewsletterDesignLockedException.class,
                                                           () -> newsletterBuilderService.openDesign(ID, null, USER));
    assertEquals("John Doe", refused.getHolderName());
    assertEquals("theirs", refused.getHolderOpening());
    verifyNothingOpened();
  }

  /**
   * The Sweep's lock in force refuses the opening as a conflict to try again,
   * never as another manager's lock to take over, before any write; once the
   * statement meets it, the same refusal
   */
  @Test
  void testTheSweepsLockInForceRefusesTheOpeningWithNoTakeOver() throws Exception {
    String sweepOpening = NewsletterDesign.SWEEP_OPENING_PREFIX + "run";
    designRead = design(4, HOLDER_ID, Instant.now(), sweepOpening);

    assertSame(NewsletterDesignConflictException.class,
               assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.openDesign(ID, null, USER)).getClass());
    verifyNothingOpened();

    designRead = design(4, 0L, null, null);
    when(newsletterDesignWriter.openDesign(any())).thenReturn(false);
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(designRead, design(4, HOLDER_ID, Instant.now(), sweepOpening));
    assertSame(NewsletterDesignConflictException.class,
               assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.openDesign(ID, null, USER)).getClass());
    verify(newsletterLayout, never()).createDraft(anyLong(), anyString());
  }

  /**
   * An opening confirming the take-over of an opening of the Sweep's sends
   * no take-over to the lock's statement: the Sweep's lock is never taken
   * over, even once it is stale
   */
  @Test
  void testATakeOverOfTheSweepsOpeningIsNeverSent() throws Exception {
    String sweepOpening = NewsletterDesign.SWEEP_OPENING_PREFIX + "run";
    designRead = design(4, HOLDER_ID, Instant.now().minus(3, ChronoUnit.HOURS), sweepOpening);
    when(newsletterDesignWriter.openDesign(any())).thenReturn(false);

    assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.openDesign(ID, sweepOpening, USER));

    ArgumentCaptor<NewsletterDesignLock> lock = ArgumentCaptor.forClass(NewsletterDesignLock.class);
    verify(newsletterDesignWriter).openDesign(lock.capture());
    assertNull(lock.getValue().takeOverOpening());
  }

  /**
   * A take-over is confirmed for the opening the refusal named: once the lock
   * changed hands, the confirmation takes nothing, and the refusal names the
   * new holder and their opening, before any write
   */
  @Test
  void testATakeOverConfirmedForAnotherOpeningIsRefusedAgain() throws Exception {
    designRead = design(4, HOLDER_ID, Instant.now().minus(1, ChronoUnit.HOURS), "theirs-now");

    NewsletterDesignLockedException refused = assertThrows(NewsletterDesignLockedException.class,
                                                           () -> newsletterBuilderService.openDesign(ID, "theirs-before", USER));
    assertEquals("John Doe", refused.getHolderName());
    assertEquals("theirs-now", refused.getHolderOpening());
    verifyNothingOpened();

    // The lock changed hands between the read and the statement
    designRead = design(4, HOLDER_ID, Instant.now().minus(1, ChronoUnit.HOURS), "theirs-before");
    when(newsletterDesignWriter.openDesign(any())).thenReturn(false);
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(designRead, design(4, HOLDER_ID, Instant.now(), "theirs-now"));
    refused = assertThrows(NewsletterDesignLockedException.class, () -> newsletterBuilderService.openDesign(ID, "theirs-before", USER));
    assertEquals("theirs-now", refused.getHolderOpening());
    verify(newsletterLayout, never()).createDraft(anyLong(), anyString());
  }

  /**
   * On a confirmed take-over, the previous holder's draft goes with the
   * content it alone held, deleted inside the marker as the requester; the
   * live content its windows still named stays
   */
  @Test
  void testAConfirmedTakeOverDeletesThePreviousHoldersDraftAndItsOwnContent() throws Exception {
    designRead = design(4, HOLDER_ID, Instant.now().minus(1, ChronoUnit.HOURS), "theirs");
    when(newsletterLayout.getDraftWindows(LIVE_PAGE, HOLDER)).thenReturn(List.of(window(21L, IMAGE, "Untitled-21-their-copy"),
                                                                                 window(22L, IMAGE, "live-image")));
    AtomicBoolean deletedInsideMarker = new AtomicBoolean();
    lenient().doAnswer(invocation -> {
      deletedInsideMarker.set(newsletterPageMarker.isMarked(ID));
      return null;
    }).when(imageRenderer).deleteSetting("Untitled-21-their-copy", aclIdentity);

    newsletterBuilderService.openDesign(ID, "theirs", USER);

    assertEquals("theirs", lockTaken.get().takeOverOpening());
    InOrder order = inOrder(newsletterDesignWriter, newsletterLayout, imageRenderer);
    order.verify(newsletterDesignWriter).openDesign(any());
    order.verify(newsletterLayout).deleteDraft(LIVE_PAGE, NODE, HOLDER);
    order.verify(imageRenderer).deleteSetting("Untitled-21-their-copy", aclIdentity);
    order.verify(newsletterLayout).createDraft(NODE, USER);
    assertTrue(deletedInsideMarker.get());
    verify(imageRenderer, never()).deleteSetting(eq("live-image"), any());
  }

  /** A holder who no longer exists has no draft the page builder could have named */
  @Test
  void testATakeOverFromAHolderWhoNoLongerExistsDeletesNoDraftOfTheirs() throws Exception {
    designRead = design(4, HOLDER_ID, Instant.now().minus(3, ChronoUnit.HOURS), "theirs");
    when(identityManager.getIdentity(String.valueOf(HOLDER_ID))).thenReturn(null);

    newsletterBuilderService.openDesign(ID, null, USER);

    verify(newsletterLayout, times(1)).deleteDraft(any(), anyLong(), anyString());
    verify(newsletterLayout).deleteDraft(LIVE_PAGE, NODE, USER);
    verify(newsletterLayout).createDraft(NODE, USER);
  }

  /**
   * Once the lock is taken and the drafts left are deleted, no draft of the
   * page is in use: every content recorded under the live page that no live
   * window names goes before the new draft is made, the copy of a window its
   * manager removed included, which no window names any more
   */
  @Test
  void testAnOpeningDeletesWhatEarlierDraftsLeftUnderTheLivePageBeforeMakingItsDraft() throws Exception {
    EmailRendererPlugin notReady = mock(EmailRendererPlugin.class);
    when(notReady.getSettingType()).thenReturn("notePage");
    when(emailRendererService.getRenderers()).thenReturn(List.of(notReady, imageRenderer));
    when(imageRenderer.getSettingNames(LIVE_PAGE.format())).thenReturn(List.of("live-image", "Untitled-7-removed-window"));

    newsletterBuilderService.openDesign(ID, null, USER);

    // Nothing is asked of an application that cannot be called yet
    verify(notReady, never()).getSettingNames(anyString());

    InOrder order = inOrder(newsletterDesignWriter, newsletterLayout, imageRenderer);
    order.verify(newsletterDesignWriter).openDesign(any());
    order.verify(newsletterLayout).deleteDraft(LIVE_PAGE, NODE, USER);
    order.verify(imageRenderer).deleteSetting("Untitled-7-removed-window", aclIdentity);
    order.verify(newsletterLayout).createDraft(NODE, USER);
    verify(imageRenderer, never()).deleteSetting(eq("live-image"), any());
  }

  /**
   * The content under the live page is the draft's of whichever opening the
   * lock names: an opening another one replaced before its deletions deletes
   * nothing of it, that one's fresh copies included
   */
  @Test
  void testAnOpeningAnotherOneReplacedDeletesNothingRecordedUnderTheLivePage() throws Exception {
    when(emailRendererService.getRenderers()).thenReturn(List.of(imageRenderer));
    when(imageRenderer.getSettingNames(LIVE_PAGE.format())).thenReturn(List.of("Untitled-30-their-fresh-copy"));
    when(newsletterDesignStorage.getDesign(ID)).thenAnswer(invocation -> lockTaken.get() == null ? designRead :
                                                                                               design(4, HOLDER_ID, Instant.now(), "theirs"));

    assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.openDesign(ID, null, USER));

    verify(imageRenderer).getSettingNames(LIVE_PAGE.format());
    verify(imageRenderer, never()).deleteSetting(anyString(), any());
  }

  /**
   * The opening records the draft as it made it, for the windows whose
   * references a Save checks, under its own id: an Activity List's
   * preferences by draft window storage id, no other application's. The
   * owner writes the draft as soon as it exists: the preferences recorded
   * are the live window's at the same place, never what a read of the draft
   * finds, a value written on the draft before that read included
   */
  @Test
  void testAnOpeningRecordsTheActivityListWindowsAsTheLivePageMadeThem() throws Exception {
    ApplicationSettingsContext liveList = window(14L, "content/ActivityList", null);
    liveList.getPreferences().put("spaceIds", "3,4");
    when(newsletterLayout.getWindows(LIVE_PAGE, USER)).thenReturn(List.of(window(11L, IMAGE, "live-image"), liveList));
    ApplicationSettingsContext draftList = window(15L, "content/ActivityList", null);
    draftList.getPreferences().put("spaceIds", "3,4,99");
    draftWindows = List.of(window(12L, IMAGE, "live-image"), draftList);

    NewsletterDesignOpening opening = newsletterBuilderService.openDesign(ID, null, USER);

    ArgumentCaptor<NewsletterDraftWindows> made = ArgumentCaptor.forClass(NewsletterDraftWindows.class);
    verify(newsletterDraftStorage).saveDraftWindows(eq(ID), made.capture());
    assertEquals(opening.opening(), made.getValue().getOpening());
    assertEquals(Map.of("15", Map.of("spaceIds", "3,4")), made.getValue().getWindows());
  }

  /**
   * A draft whose tree no longer matches the live page's, or a window whose
   * place holds another application on the live page, is recorded with
   * nothing: a Save checks such a window whole
   */
  @Test
  void testAnOpeningRecordsNothingForAWindowTheLivePageDoesNotHoldAtItsPlace() throws Exception {
    ApplicationSettingsContext liveList = window(14L, "content/ActivityList", null);
    liveList.getPreferences().put("spaceIds", "3");
    when(newsletterLayout.getWindows(LIVE_PAGE, USER)).thenReturn(List.of(liveList, window(11L, IMAGE, "live-image")));
    ApplicationSettingsContext movedList = window(15L, "content/ActivityList", null);
    draftWindows = List.of(window(12L, IMAGE, "live-image"), movedList);

    newsletterBuilderService.openDesign(ID, null, USER);

    draftWindows = List.of(window(16L, "content/ActivityList", null), window(17L, IMAGE, "live-image"), window(18L, IMAGE, null));
    draftMade.set(false);
    newsletterBuilderService.openDesign(ID, null, USER);

    ArgumentCaptor<NewsletterDraftWindows> made = ArgumentCaptor.forClass(NewsletterDraftWindows.class);
    verify(newsletterDraftStorage, times(2)).saveDraftWindows(eq(ID), made.capture());
    assertEquals(Map.of(), made.getAllValues().get(0).getWindows(), "another application at its place");
    assertEquals(Map.of(), made.getAllValues().get(1).getWindows(), "a tree that no longer matches");
  }

  /**
   * The lock is read again right before each deletion: a read that fails
   * there leaves that content in place, and the opening goes on
   */
  @Test
  void testAnOpeningWhoseLockCannotBeReadAgainDeletesNothing() throws Exception {
    when(emailRendererService.getRenderers()).thenReturn(List.of(imageRenderer));
    when(imageRenderer.getSettingNames(LIVE_PAGE.format())).thenReturn(List.of("Untitled-7-removed-window"));
    AtomicBoolean failed = new AtomicBoolean();
    when(newsletterDesignStorage.getDesign(ID)).thenAnswer(invocation -> {
      NewsletterDesignLock lock = lockTaken.get();
      if (lock == null) {
        return designRead;
      } else if (isReadAgainBeforeADeletion() && !failed.getAndSet(true)) {
        throw new IllegalStateException("the design can't be read");
      }
      return design(4, lock.identityId(), lock.now(), lock.opening());
    });

    newsletterBuilderService.openDesign(ID, null, USER);

    assertTrue(failed.get(), "the lock was read again before the deletion");
    verify(imageRenderer, never()).deleteSetting(anyString(), any());
    verify(newsletterLayout).createDraft(NODE, USER);
  }

  /** The holder's own lock, and another's once stale, need no confirmation */
  @Test
  void testTheHoldersOwnLockAndAStaleOneAreOpenedWithoutConfirmation() throws Exception {
    designRead = design(4, USER_ID, Instant.now().minus(1, ChronoUnit.HOURS), "mine");
    // Lenient: read only by a mutant taking the requester for the previous holder
    lenient().when(identityManager.getIdentity(String.valueOf(USER_ID))).thenReturn(socialIdentity(USER_ID, USER, "Mary Major"));
    newsletterBuilderService.openDesign(ID, null, USER);
    verify(newsletterLayout, never()).deleteDraft(LIVE_PAGE, NODE, HOLDER);
    // The requester's own lock replaced: their draft is deleted once, as the one they left
    verify(newsletterLayout, times(1)).deleteDraft(LIVE_PAGE, NODE, USER);

    lockTaken.set(null);
    draftMade.set(false);
    designRead = design(4, HOLDER_ID, Instant.now().minus(3, ChronoUnit.HOURS), "theirs");
    newsletterBuilderService.openDesign(ID, null, USER);
    verify(newsletterLayout).deleteDraft(LIVE_PAGE, NODE, HOLDER);
    verify(newsletterDesignWriter, times(2)).openDesign(any());
  }

  /** Nothing else is asked of an application that cannot be called yet */
  @Test
  void testAnApplicationOfThePageNotReadyRefusesTheOpeningBeforeTheLock() throws Exception {
    when(imageRenderer.isReady()).thenReturn(false);

    assertThrows(NewsletterRendererNotReadyException.class, () -> newsletterBuilderService.openDesign(ID, null, USER));
    verifyNothingOpened();
    verify(imageRenderer, never()).copySetting(anyString(), any());
  }

  /**
   * The lock's statement decides: an opening it refuses names the manager
   * whose lock came first, or answers a plain conflict while a publication
   * runs
   */
  @Test
  void testAnOpeningTheLockRefusesMakesNoDraft() throws Exception {
    when(newsletterDesignWriter.openDesign(any())).thenReturn(false);
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(designRead, design(4, HOLDER_ID, Instant.now(), "theirs"));
    NewsletterDesignLockedException locked = assertThrows(NewsletterDesignLockedException.class,
                                                          () -> newsletterBuilderService.openDesign(ID, null, USER));
    assertEquals("John Doe", locked.getHolderName());

    when(newsletterDesignStorage.getDesign(ID)).thenReturn(designRead, design(5, USER_ID, Instant.now(), "mine"));
    assertSame(NewsletterDesignConflictException.class,
               assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.openDesign(ID, null, USER)).getClass());

    when(newsletterDesignStorage.getDesign(ID)).thenReturn(designRead, design(5, HOLDER_ID, Instant.now(), "theirs"));
    assertSame(NewsletterDesignConflictException.class,
               assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.openDesign(ID, "theirs", USER)).getClass());

    verify(newsletterLayout, never()).createDraft(anyLong(), anyString());
    verify(newsletterLayout, never()).deleteDraft(any(), anyLong(), anyString());
    verify(newsletterDesignWriter, never()).releaseDesign(anyLong(), anyLong(), anyString());
  }

  /**
   * A copy that fails leaves nothing behind: the copies made before it are
   * deleted, then the draft, and the lock is released on this opening; the
   * live content is never deleted
   */
  @Test
  void testACopyThatFailsDeletesTheDraftAndItsCopiesAndReleasesTheLock() throws Exception {
    ApplicationSettingsContext first = window(12L, IMAGE, "live-image");
    ApplicationSettingsContext second = window(13L, IMAGE, "live-image");
    draftWindows = List.of(first, second);
    IllegalAccessException unreadable = new IllegalAccessException("unreadable");
    doAnswer(invocation -> {
      EmailRendererSettingContext context = invocation.getArgument(1);
      if (context.getSettingName().startsWith("Untitled-13-")) {
        throw unreadable;
      }
      return context.getSettingName();
    }).when(imageRenderer).copySetting(eq("live-image"), any());

    assertSame(unreadable, assertThrows(IllegalAccessException.class, () -> newsletterBuilderService.openDesign(ID, null, USER)));

    ArgumentCaptor<String> deleted = ArgumentCaptor.forClass(String.class);
    verify(imageRenderer, times(2)).deleteSetting(deleted.capture(), eq(aclIdentity));
    assertTrue(deleted.getAllValues().get(0).startsWith("Untitled-12-"), "the copy made");
    assertTrue(deleted.getAllValues().get(1).startsWith("Untitled-13-"), "the copy that failed midway");
    verify(newsletterLayout, never()).markOwner(eq(second), any());
    // Once as the leftover, once as the failed opening's draft
    verify(newsletterLayout, times(2)).deleteDraft(LIVE_PAGE, NODE, USER);
    verify(newsletterDesignWriter).releaseDesign(ID, USER_ID, lockTaken.get().opening());
    verify(imageRenderer, never()).deleteSetting(eq("live-image"), any());
  }

  @Test
  void testADraftThatCannotBeMadeReleasesTheLock() throws Exception {
    doThrow(new IllegalStateException("layout failed")).when(newsletterLayout).createDraft(NODE, USER);

    assertThrows(IllegalStateException.class, () -> newsletterBuilderService.openDesign(ID, null, USER));
    verify(newsletterDesignWriter).releaseDesign(ID, USER_ID, lockTaken.get().opening());
    verify(imageRenderer, never()).copySetting(anyString(), any());
  }

  /**
   * The final read: an opening another manager replaced deletes its draft
   * and answers a conflict; the lock, which no longer names it, is not its
   * own to release
   */
  @Test
  void testAnOpeningAnotherManagerReplacedDeletesItsDraft() throws Exception {
    draftWindows = List.of(window(12L, IMAGE, "live-image"));
    when(newsletterDesignStorage.getDesign(ID)).thenAnswer(invocation -> draftMade.get() ? design(4,
                                                                                                  HOLDER_ID,
                                                                                                  Instant.now(),
                                                                                                  "theirs") :
                                                                                         designRead);

    assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.openDesign(ID, null, USER));

    verify(newsletterLayout, times(2)).deleteDraft(LIVE_PAGE, NODE, USER);
    // Conditional on this opening: the statement releases nothing of theirs
    verify(newsletterDesignWriter).releaseDesign(ID, USER_ID, lockTaken.get().opening());
  }

  /**
   * The requester's own later opening made the draft its own: the earlier
   * one, replaced, leaves that draft alone
   */
  @Test
  void testAnOpeningTheRequestersOwnLaterOneReplacedLeavesTheDraft() throws Exception {
    draftWindows = List.of();
    when(newsletterDesignStorage.getDesign(ID)).thenAnswer(invocation -> draftMade.get() ? design(4, USER_ID, Instant.now(), "later") :
                                                                                         designRead);

    assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.openDesign(ID, null, USER));

    // The leftover's deletion alone, before the draft was made
    verify(newsletterLayout, times(1)).deleteDraft(LIVE_PAGE, NODE, USER);
  }

  /** An application that stopped answering after the lock fails the opening as before it */
  @Test
  void testAnApplicationOfTheDraftNotReadyAbandonsTheOpening() throws Exception {
    draftWindows = List.of(window(12L, IMAGE, "live-image"));
    when(imageRenderer.isReady()).thenReturn(true, false);

    assertThrows(NewsletterRendererNotReadyException.class, () -> newsletterBuilderService.openDesign(ID, null, USER));

    verify(imageRenderer, never()).copySetting(anyString(), any());
    verify(newsletterLayout, times(2)).deleteDraft(LIVE_PAGE, NODE, USER);
    verify(newsletterDesignWriter).releaseDesign(ID, USER_ID, lockTaken.get().opening());
  }

  /**
   * A pick points the newsletter's node at its page once its swap committed:
   * an opening in between, whose node still names the replaced page, makes no
   * draft of it and deletes nothing, and its lock is released
   */
  @Test
  void testAnOpeningWhoseNodeDoesNotPointAtThePageItReadMakesNoDraft() throws Exception {
    when(newsletterLayout.isNodeOf(NODE, LIVE_PAGE)).thenReturn(false);
    // A previous holder whose draft, and content left under the live page,
    // an opening that went on would delete
    designRead = design(4, HOLDER_ID, Instant.now().minus(3, ChronoUnit.HOURS), "theirs");
    lenient().when(emailRendererService.getRenderers()).thenReturn(List.of(imageRenderer));
    lenient().when(imageRenderer.getSettingNames(LIVE_PAGE.format())).thenReturn(List.of("Untitled-7-removed-window"));

    assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.openDesign(ID, null, USER));

    verify(newsletterLayout, never()).createDraft(anyLong(), anyString());
    verify(newsletterLayout, never()).deleteDraft(eq(LIVE_PAGE), anyLong(), eq(HOLDER));
    verify(imageRenderer, never()).deleteSetting(anyString(), any());
    verify(newsletterDesignWriter).releaseDesign(ID, USER_ID, lockTaken.get().opening());
  }

  private void verifyNothingOpened() throws Exception {
    verify(newsletterDesignWriter, never()).openDesign(any());
    verify(newsletterLayout, never()).createDraft(anyLong(), anyString());
    verify(newsletterLayout, never()).deleteDraft(any(), anyLong(), anyString());
  }

  private static NewsletterDesign design(int version, long lockedBy, Instant lockedAt, String opening) {
    return new NewsletterDesign(ID, LIVE_PAGE.getName(), NODE, 1L, version, lockedBy, lockedAt, opening, version);
  }

  /** Whether the design is read by the check that the lock still names the opening */
  private static boolean isReadAgainBeforeADeletion() {
    return StackWalker.getInstance().walk(frames -> frames.anyMatch(frame -> "isNamedByTheLock".equals(frame.getMethodName())));
  }

  private static ApplicationSettingsContext window(long applicationId, String contentId, String settingName) {
    Map<String, String> preferences = new HashMap<>();
    if (settingName != null) {
      preferences.put("name", settingName);
    }
    return new ApplicationSettingsContext(applicationId,
                                          contentId,
                                          preferences,
                                          false,
                                          true,
                                          DRAFT_PAGE,
                                          SiteKey.portal("newsletters"),
                                          LIVE_PAGE.format(),
                                          0L,
                                          USER);
  }

  private static org.exoplatform.social.core.identity.model.Identity socialIdentity(long id, String username, String fullName) {
    org.exoplatform.social.core.identity.model.Identity identity =
                                                                 new org.exoplatform.social.core.identity.model.Identity(String.valueOf(id));
    identity.setRemoteId(username);
    Profile profile = new Profile(identity);
    profile.setProperty(Profile.FULL_NAME, fullName);
    identity.setProfile(profile);
    return identity;
  }

}
