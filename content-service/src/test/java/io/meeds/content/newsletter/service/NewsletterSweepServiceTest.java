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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.content.newsletter.constant.NewsletterPageState;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterLiveSetting;
import io.meeds.content.newsletter.model.NewsletterPageRecord;
import io.meeds.content.newsletter.storage.NewsletterDesignStorage;
import io.meeds.content.newsletter.storage.NewsletterDraftStorage;
import io.meeds.layout.model.ApplicationSettingsContext;

@ExtendWith(MockitoExtension.class)
class NewsletterSweepServiceTest {

  private static final long       ID         = 3L;

  private static final long       NODE       = 12L;

  private static final long       SWEEPER    = 99L;

  private static final String     ROOT       = "root";

  private static final String     SITE       = "newsletters";

  private static final PageKey    LIVE_PAGE  = PageKey.parse("portal::newsletters::nl3_live");

  private static final PageKey    OLD_PAGE   = PageKey.parse("portal::newsletters::nl3_old");

  private static final PageKey    DRAFT_PAGE = PageKey.parse("portal::newsletters::nl3_old_draft_john");

  @Mock
  private NewsletterDesignStorage newsletterDesignStorage;

  @Mock
  private NewsletterDesignWriter  newsletterDesignWriter;

  @Mock
  private NewsletterDraftStorage  newsletterDraftStorage;

  @Mock
  private NewsletterSiteService   newsletterSiteService;

  @Mock
  private NewsletterLayout        newsletterLayout;

  @Spy
  private NewsletterPageMarker    newsletterPageMarker;

  @Mock
  private NewsletterDesignContent newsletterDesignContent;

  @Mock
  private IdentityManager         identityManager;

  @Mock
  private UserACL                 userAcl;

  @Spy
  @InjectMocks
  private NewsletterSweepService  sweepService;

  @BeforeEach
  void setUp() {
    lenient().doNothing().when(sweepService).restartTransaction();
    lenient().when(userAcl.getSuperUser()).thenReturn(ROOT);
    lenient().when(newsletterSiteService.getSiteName()).thenReturn(SITE);
    Identity sweeper = mock(Identity.class);
    lenient().when(sweeper.getId()).thenReturn(String.valueOf(SWEEPER));
    lenient().when(identityManager.getOrCreateUserIdentity(ROOT)).thenReturn(sweeper);
  }

  @Test
  void aRunSweepsEachThingInATurnOfItsOwnAndGoesOnPastAFailingOne() {
    Instant now = Instant.now();
    NewsletterPageRecord failing = new NewsletterPageRecord(1L, ID, "nl3_a", NewsletterPageState.RETIRED, now.minus(2, ChronoUnit.DAYS));
    NewsletterPageRecord left = new NewsletterPageRecord(2L, ID, "nl3_b", NewsletterPageState.PENDING, now.minus(2, ChronoUnit.DAYS));
    when(newsletterDesignStorage.getPagesLeftSince(any(), eq(NewsletterSweepService.SWEEP_LIMIT))).thenReturn(List.of(failing, left));
    when(newsletterDesignWriter.deletePageLeftSince(eq(1L), any())).thenThrow(new IllegalStateException("failing turn"));
    when(newsletterDesignWriter.deletePageLeftSince(eq(2L), any())).thenReturn(true);
    when(newsletterLayout.getPages(SITE)).thenReturn(List.of(LIVE_PAGE));
    when(newsletterDesignStorage.isRecordedPage("nl3_live")).thenReturn(true);

    sweepService.sweep();

    verify(newsletterLayout).deletePage(new PageKey(LIVE_PAGE.getSite(), "nl3_b"));
    verify(newsletterLayout, never()).deletePage(new PageKey(LIVE_PAGE.getSite(), "nl3_a"));
    // A restart after each of the three turns, the failing one included,
    // and after the selection of the site's pages
    verify(sweepService, times(4)).restartTransaction();
  }

  @Test
  void aPageLeftForADayGoesWithItsContentOnceItsRecordIsDeletedAsRead() {
    Instant before = Instant.now().minus(1, ChronoUnit.DAYS);
    NewsletterPageRecord record = new NewsletterPageRecord(1L, ID, "nl3_old", NewsletterPageState.RETIRED, before.minusSeconds(1));
    AtomicBoolean marked = new AtomicBoolean();
    doAnswer(invocation -> {
      marked.set(newsletterPageMarker.isMarked(ID));
      return null;
    }).when(newsletterLayout).deletePage(OLD_PAGE);
    when(newsletterDesignWriter.deletePageLeftSince(1L, before)).thenReturn(true);

    sweepService.sweepLeftPage(record, before);

    InOrder inOrder = inOrder(newsletterDesignWriter, newsletterLayout, newsletterDesignContent);
    inOrder.verify(newsletterDesignWriter).deletePageLeftSince(1L, before);
    inOrder.verify(newsletterLayout).deletePage(OLD_PAGE);
    inOrder.verify(newsletterDesignContent).deleteContentRecordedUnder(eq(ID), eq(OLD_PAGE), eq(ROOT), any());
    assertTrue(marked.get(), "the page is deleted inside the module's marker");
  }

  @Test
  void aPageLeftIsKeptWhenItsRecordChangedSinceItWasListed() {
    Instant before = Instant.now().minus(1, ChronoUnit.DAYS);
    NewsletterPageRecord record = new NewsletterPageRecord(1L, ID, "nl3_old", NewsletterPageState.PENDING, before.minusSeconds(1));
    when(newsletterDesignWriter.deletePageLeftSince(1L, before)).thenReturn(false);

    sweepService.sweepLeftPage(record, before);

    verify(newsletterLayout, never()).deletePage(any());
    verify(newsletterDesignContent, never()).deleteContentRecordedUnder(anyLong(), any(), any(), any());
  }

  @Test
  void theContentOfAPageGoesEvenWhenThePageCannotBeDeleted() {
    doThrow(new IllegalStateException("layout refused")).when(newsletterLayout).deletePage(OLD_PAGE);

    sweepService.sweepUnrecordedPage(OLD_PAGE);

    verify(newsletterDesignContent).deleteContentRecordedUnder(eq(ID), eq(OLD_PAGE), eq(ROOT), any());
  }

  @Test
  void aPageOfANewsletterIsDeletedOnlyOnceNoRecordNamesIt() {
    when(newsletterDesignStorage.isRecordedPage("nl3_live")).thenReturn(true);

    sweepService.sweepUnrecordedPage(LIVE_PAGE);
    sweepService.sweepUnrecordedPage(PageKey.parse("portal::newsletters::home"));
    sweepService.sweepUnrecordedPage(PageKey.parse("portal::newsletters::nlx_page"));
    verify(newsletterLayout, never()).deletePage(any());

    sweepService.sweepUnrecordedPage(OLD_PAGE);
    verify(newsletterLayout).deletePage(OLD_PAGE);
    verify(newsletterDesignContent).deleteContentRecordedUnder(eq(ID), eq(OLD_PAGE), eq(ROOT), any());
  }

  @Test
  void aStoppedPublicationEndsWithTheNamesTheLivePageCarriesAsStored() {
    Instant staleBefore = Instant.now().minusSeconds(7200);
    NewsletterDesign design = design(5, 7L, "opening-a", staleBefore.minusSeconds(1));
    List<ApplicationSettingsContext> windows = List.of(new ApplicationSettingsContext());
    List<NewsletterLiveSetting> named = List.of(new NewsletterLiveSetting("imagePortlet", "a"));
    when(newsletterLayout.getWindows(LIVE_PAGE, ROOT)).thenReturn(windows);
    when(newsletterDesignContent.getNamedSettings(windows)).thenReturn(named);

    sweepService.endStoppedPublication(design, staleBefore);

    verify(newsletterDesignWriter).endStoppedPublication(design, staleBefore, named);
  }

  @Test
  void aDraftIsKeptWhileALockIsInForceWhoeverHoldsIt() {
    Instant staleBefore = Instant.now().minusSeconds(7200);
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design(2, 7L, "opening-a", staleBefore),
                                                           design(2, 8L, NewsletterDesign.SWEEP_OPENING_PREFIX + "other", staleBefore));

    sweepService.sweepDraft(DRAFT_PAGE, staleBefore);
    sweepService.sweepDraft(DRAFT_PAGE, staleBefore);

    verify(newsletterDesignWriter, never()).sweepLock(any(), any(), anyLong(), anyString(), any());
    verify(newsletterDesignContent, never()).discardDraft(anyLong(), any(), anyLong(), anyString(), anyString());
  }

  @Test
  void aDraftWhoseOwnerHoldsNoLockInForceGoesUnderTheSweepsOwnLock() {
    Instant staleBefore = Instant.now().minusSeconds(7200);
    NewsletterDesign stale = design(2, 7L, "opening-a", staleBefore.minusSeconds(1));
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(stale);
    ArgumentCaptor<String> opening = ArgumentCaptor.forClass(String.class);
    when(newsletterDesignWriter.sweepLock(eq(stale), eq(staleBefore), eq(SWEEPER), opening.capture(), any())).thenReturn(true);

    sweepService.sweepDraft(DRAFT_PAGE, staleBefore);

    assertTrue(opening.getValue().startsWith(NewsletterDesign.SWEEP_OPENING_PREFIX));
    InOrder inOrder = inOrder(newsletterDesignWriter, newsletterDesignContent, newsletterDraftStorage);
    inOrder.verify(newsletterDesignWriter).sweepLock(eq(stale), eq(staleBefore), eq(SWEEPER), anyString(), any());
    inOrder.verify(newsletterDesignContent).discardDraft(ID, OLD_PAGE, NODE, "john", ROOT);
    inOrder.verify(newsletterDraftStorage).deleteDraftWindows(ID);
    inOrder.verify(newsletterDesignWriter).releaseDesign(ID, SWEEPER, opening.getValue());
  }

  @Test
  void aDraftUnderAFreeLockGoesToo() {
    Instant staleBefore = Instant.now().minusSeconds(7200);
    NewsletterDesign free = design(2, 0L, null, null);
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(free);
    when(newsletterDesignWriter.sweepLock(eq(free), eq(staleBefore), eq(SWEEPER), anyString(), any())).thenReturn(true);

    sweepService.sweepDraft(DRAFT_PAGE, staleBefore);

    verify(newsletterDesignContent).discardDraft(ID, OLD_PAGE, NODE, "john", ROOT);
  }

  @Test
  void aDraftIsKeptWhenTheLockIsNoLongerAsRead() {
    Instant staleBefore = Instant.now().minusSeconds(7200);
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design(2, 7L, "opening-a", staleBefore.minusSeconds(1)));
    when(newsletterDesignWriter.sweepLock(any(), any(), anyLong(), anyString(), any())).thenReturn(false);

    sweepService.sweepDraft(DRAFT_PAGE, staleBefore);

    verify(newsletterDesignContent, never()).discardDraft(anyLong(), any(), anyLong(), anyString(), anyString());
    verify(newsletterDesignWriter, never()).releaseDesign(anyLong(), anyLong(), anyString());
  }

  @Test
  void theSweepReleasesItsLockWhenTheDraftCannotBeDeleted() {
    Instant staleBefore = Instant.now().minusSeconds(7200);
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design(2, 0L, null, null));
    when(newsletterDesignWriter.sweepLock(any(), any(), anyLong(), anyString(), any())).thenReturn(true);
    doThrow(new IllegalStateException("record")).when(newsletterDraftStorage).deleteDraftWindows(ID);

    assertThrows(IllegalStateException.class, () -> sweepService.sweepDraft(DRAFT_PAGE, staleBefore));

    verify(newsletterDesignWriter).releaseDesign(eq(ID), eq(SWEEPER), anyString());
  }

  @Test
  void aDraftOfNoNewsletterOrOfANewsletterWithNoNodeIsLeft() {
    Instant staleBefore = Instant.now().minusSeconds(7200);
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(new NewsletterDesign(ID, "nl3_live", 0L, 5L, 2, 0L, null, null, 0));

    sweepService.sweepDraft(PageKey.parse("portal::newsletters::home_draft_john"), staleBefore);
    sweepService.sweepDraft(DRAFT_PAGE, staleBefore);

    verify(newsletterDesignWriter, never()).sweepLock(any(), any(), anyLong(), anyString(), any());
  }

  @Test
  void theDraftsAndPagesOfTheSiteAreSweptOnlyOnceTheSiteExists() {
    when(newsletterSiteService.getSiteName()).thenReturn(null);

    sweepService.sweep();

    verify(newsletterLayout, never()).getPages(any());
  }

  @Test
  void eachPageOfTheSiteIsSweptAsADraftOrAsAPage() {
    when(newsletterLayout.getPages(SITE)).thenReturn(List.of(DRAFT_PAGE, OLD_PAGE));
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design(2, 7L, "opening-a", Instant.now()));

    sweepService.sweep();

    verify(sweepService).sweepDraft(eq(DRAFT_PAGE), any());
    verify(sweepService, never()).sweepUnrecordedPage(DRAFT_PAGE);
    verify(sweepService).sweepUnrecordedPage(OLD_PAGE);
    assertEquals(3, mockingDetails(sweepService)
                                        .getInvocations()
                                        .stream()
                                        .filter(invocation -> invocation.getMethod().getName().equals("restartTransaction"))
                                        .count());
  }

  /**
   * One turn's action is the next turn's input: two drafts of a newsletter
   * in one run, the second turn reading the lock again after the first
   * released it, each under an opening of its own
   */
  @Test
  void eachTurnReadsTheLockAgainAfterThePreviousTurnReleasedIt() {
    PageKey johns = PageKey.parse("portal::newsletters::nl3_live_draft_john");
    PageKey pauls = PageKey.parse("portal::newsletters::nl3_live_draft_paul");
    when(newsletterLayout.getPages(SITE)).thenReturn(List.of(johns, pauls));
    NewsletterDesign stale = design(2, 7L, "opening-a", Instant.now().minus(3, ChronoUnit.HOURS));
    NewsletterDesign released = design(2, 0L, null, null);
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(stale, released);
    ArgumentCaptor<String> openings = ArgumentCaptor.forClass(String.class);
    when(newsletterDesignWriter.sweepLock(any(), any(), eq(SWEEPER), openings.capture(), any())).thenReturn(true);

    sweepService.sweep();

    InOrder inOrder = inOrder(newsletterDesignWriter, newsletterDesignContent);
    inOrder.verify(newsletterDesignWriter).sweepLock(eq(stale), any(), eq(SWEEPER), anyString(), any());
    inOrder.verify(newsletterDesignContent).discardDraft(ID, LIVE_PAGE, NODE, "john", ROOT);
    inOrder.verify(newsletterDesignWriter).releaseDesign(eq(ID), eq(SWEEPER), anyString());
    inOrder.verify(newsletterDesignWriter).sweepLock(eq(released), any(), eq(SWEEPER), anyString(), any());
    inOrder.verify(newsletterDesignContent).discardDraft(ID, LIVE_PAGE, NODE, "paul", ROOT);
    assertEquals(2, openings.getAllValues().stream().distinct().count());
  }

  /**
   * A read that throws in a turn, whichever turn, leaves that one and the
   * next goes on, each turn's transaction restarted
   */
  @Test
  void aReadThatThrowsLeavesItsTurnAndTheNextGoesOn() {
    NewsletterDesign stopped = design(5, 0L, null, null);
    when(newsletterDesignStorage.getStoppedPublications(any(), eq(NewsletterSweepService.SWEEP_LIMIT))).thenReturn(List.of(stopped));
    when(newsletterLayout.getWindows(LIVE_PAGE, ROOT)).thenThrow(new IllegalStateException("windows"));
    PageKey gone = PageKey.parse("portal::newsletters::nl3_gone");
    when(newsletterLayout.getPages(SITE)).thenReturn(List.of(DRAFT_PAGE, OLD_PAGE, gone));
    when(newsletterDesignStorage.getDesign(ID)).thenThrow(new IllegalStateException("design"));
    when(newsletterDesignStorage.isRecordedPage("nl3_old")).thenThrow(new IllegalStateException("record"));

    sweepService.sweep();

    verify(newsletterDesignWriter, never()).endStoppedPublication(any(), any(), any());
    verify(newsletterLayout).deletePage(gone);
    verify(newsletterLayout, never()).deletePage(OLD_PAGE);
    verify(sweepService, times(5)).restartTransaction();
  }

  /**
   * The pages a record names take no turn, read for all of them at once; the
   * other pages and the drafts take one turn each, up to the run's limit
   */
  @Test
  void aPageItsRecordNamesTakesNoTurnAndEachKindStopsAtTheLimit() {
    List<PageKey> pages = new ArrayList<>(List.of(LIVE_PAGE, PageKey.parse("portal::newsletters::home")));
    for (int i = 0; i < NewsletterSweepService.SWEEP_LIMIT + 5; i++) {
      pages.add(PageKey.parse("portal::newsletters::nl3_gone" + i));
      pages.add(PageKey.parse("portal::newsletters::nl3_gone" + i + "_draft_john"));
    }
    when(newsletterLayout.getPages(SITE)).thenReturn(pages);
    when(newsletterDesignStorage.getRecordedPageNames(any())).thenReturn(Set.of(LIVE_PAGE.getName()));
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design(2, 7L, "opening-a", Instant.now()));

    sweepService.sweep();

    verify(sweepService, never()).sweepUnrecordedPage(LIVE_PAGE);
    verify(sweepService, never()).sweepUnrecordedPage(PageKey.parse("portal::newsletters::home"));
    verify(sweepService, times(NewsletterSweepService.SWEEP_LIMIT)).sweepUnrecordedPage(any());
    verify(sweepService, times(NewsletterSweepService.SWEEP_LIMIT)).sweepDraft(any(), any());
    verify(sweepService, times(2 * NewsletterSweepService.SWEEP_LIMIT + 1)).restartTransaction();
  }

  private NewsletterDesign design(int version, long lockedBy, String opening, Instant lockedAt) {
    return new NewsletterDesign(ID, "nl3_live", NODE, 5L, version, lockedBy, lockedAt, opening, version - version % 2);
  }

}
