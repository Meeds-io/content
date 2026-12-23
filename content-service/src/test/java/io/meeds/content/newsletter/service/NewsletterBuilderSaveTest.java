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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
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
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.content.activitylist.constant.ActivityListConstants;
import io.meeds.content.activitylist.constant.ActivityListPeriod;
import io.meeds.content.activitylist.constant.ActivityListType;
import io.meeds.content.activitylist.model.ActivityListSettings;
import io.meeds.content.activitylist.service.ActivityListSettingsService;
import io.meeds.content.activitylist.util.ActivityListPreferenceUtils;
import io.meeds.content.newsletter.constant.NewsletterMessages;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterDetails;
import io.meeds.content.newsletter.model.NewsletterDraftPage;
import io.meeds.content.newsletter.model.NewsletterDraftWindows;
import io.meeds.content.newsletter.model.NewsletterLiveSetting;
import io.meeds.content.newsletter.model.NewsletterPublication;
import io.meeds.content.newsletter.storage.NewsletterDesignStorage;
import io.meeds.content.newsletter.storage.NewsletterDraftStorage;
import io.meeds.layout.model.ApplicationSettingsContext;
import io.meeds.layout.model.EmailRendererSettingContext;
import io.meeds.layout.plugin.EmailRendererPlugin;
import io.meeds.layout.service.EmailRendererService;
import io.meeds.layout.service.PageLayoutService;

/**
 * A Save from the page builder, through the Service: the checks, the records
 * and layout calls it makes, in their order, for each outcome.
 */
@ExtendWith(MockitoExtension.class)
class NewsletterBuilderSaveTest {

  private static final long       ID         = 3L;

  private static final long       NODE       = 77L;

  private static final String     USER       = "mary";

  private static final long       USER_ID    = 9L;

  private static final String     OPENING    = "opening-a";

  private static final PageKey    LIVE_PAGE  = PageKey.parse("portal::newsletters::nl3_live");

  private static final PageKey    DRAFT_PAGE = PageKey.parse("portal::newsletters::nl3_live_draft_mary");

  private static final String     IMAGE      = "content/Image";

  private static final String     IMAGE_TYPE = "imagePortlet";

  private static final String     LIST       = "content/ActivityList";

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
  private NewsletterDraftStorage  newsletterDraftStorage;

  @Mock
  private ActivityListSettingsService activityListSettingsService;

  @Mock
  private ListenerService         listenerService;

  /** The real component, over the same mocks: the Save is checked through it */
  @Spy
  private NewsletterDesignContent newsletterDesignContent = new NewsletterDesignContent();

  @InjectMocks
  private NewsletterBuilderService newsletterBuilderService;

  private final org.exoplatform.services.security.Identity aclIdentity = new org.exoplatform.services.security.Identity(USER);

  /** What ran inside the module's marker, in order */
  private final List<String>      marked                  = new ArrayList<>();

  private NewsletterDesign        design                  = design(4, 4, USER_ID, Instant.now().minus(10, ChronoUnit.MINUTES), OPENING);

  private List<ApplicationSettingsContext> draftWindows   = new ArrayList<>();

  private List<ApplicationSettingsContext> liveWindows    = new ArrayList<>();

  /** The draft as the Save read it */
  private NewsletterDraftPage     draftRead;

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
    org.exoplatform.social.core.identity.model.Identity socialIdentity =
                                                                       new org.exoplatform.social.core.identity.model.Identity(String.valueOf(USER_ID));
    lenient().when(identityManager.getOrCreateUserIdentity(USER)).thenReturn(socialIdentity);
    lenient().when(imageRenderer.getSettingType()).thenReturn(IMAGE_TYPE);
    lenient().when(imageRenderer.getApplicationKey()).thenReturn(IMAGE);
    lenient().when(imageRenderer.isReady()).thenReturn(true);
    lenient().when(emailRendererService.getRenderer(IMAGE)).thenReturn(imageRenderer);
    lenient().when(imageRenderer.createSetting(any()))
             .thenAnswer(invocation -> invocation.getArgument(0, EmailRendererSettingContext.class).getSettingName());
    lenient().when(imageRenderer.copySetting(anyString(), any()))
             .thenAnswer(invocation -> invocation.getArgument(1, EmailRendererSettingContext.class).getSettingName());
    // The draft's own copy and the page's previous setting are recorded under the live page
    lenient().when(imageRenderer.getSettingPageReference("draft-copy")).thenReturn(LIVE_PAGE.format());
    lenient().when(imageRenderer.getSettingPageReference("previous")).thenReturn(LIVE_PAGE.format());
    lenient().when(imageRenderer.getSettingPageReference("foreign")).thenReturn("portal::intranet::home");

    lenient().when(newsletterDesignStorage.getDesign(ID)).thenAnswer(invocation -> design);
    lenient().when(newsletterLayout.getDraftPage(NODE, LIVE_PAGE, USER)).thenReturn(DRAFT_PAGE);
    // One read of the draft: its tree, and its windows as that read found them
    lenient().when(newsletterLayout.readDraft(LIVE_PAGE, DRAFT_PAGE, USER))
             .thenAnswer(invocation -> draftRead = new NewsletterDraftPage(new Page(), List.of(), draftWindows));
    // The check of an Activity List returns the settings to store
    lenient().when(activityListSettingsService.validateSettings(any(), any(), any()))
             .thenAnswer(invocation -> invocation.getArgument(1) == null ? settings() : invocation.getArgument(1));
    // The live page holds its previous windows, then the draft's once published
    lenient().when(newsletterLayout.getWindows(LIVE_PAGE, USER))
             .thenAnswer(invocation -> marked.contains("publish:true") ? draftWindows : liveWindows);
    lenient().when(newsletterDesignWriter.startPublication(any())).thenReturn(true);
    lenient().when(newsletterDesignWriter.endPublication(any())).thenReturn(true);
    lenient().doAnswer(invocation -> marked.add("publish:" + newsletterPageMarker.isMarked(ID)))
             .when(newsletterLayout)
             .publishDraft(eq(LIVE_PAGE), any(NewsletterDraftPage.class), eq(USER));
    lenient().doAnswer(invocation -> marked.add("deleteDraft:" + newsletterPageMarker.isMarked(ID)))
             .when(newsletterLayout)
             .deleteDraft(LIVE_PAGE, NODE, USER);
    lenient().doAnswer(invocation -> marked.add("deleteSetting:" + invocation.getArgument(0) + ":" + newsletterPageMarker.isMarked(ID)))
             .when(imageRenderer)
             .deleteSetting(anyString(), any());
  }

  /**
   * The six steps, in order: the draft's settings, the publication started
   * (the version odd, the draft's names live), the draft published inside the
   * marker as the saver, the publication ended, then the draft and the
   * content the page no longer uses deleted, and the event
   */
  @Test
  void testASavePublishesTheDraftBetweenItsTwoWritesThenDeletesWhatIsNoLongerUsed() throws Exception {
    ApplicationSettingsContext kept = window(12L, IMAGE, "draft-copy");
    ApplicationSettingsContext added = window(13L, IMAGE, null);
    ApplicationSettingsContext copied = window(14L, IMAGE, "foreign");
    draftWindows = List.of(kept, added, copied);
    liveWindows = List.of(window(5L, IMAGE, "previous"));
    when(newsletterDesignStorage.isLiveSetting(eq(ID), eq(IMAGE_TYPE), anyString()))
                                                                                     .thenAnswer(invocation -> "draft-copy".equals(invocation.getArgument(2)));

    newsletterBuilderService.saveDesign(ID, OPENING, USER);

    ArgumentCaptor<NewsletterPublication> publication = ArgumentCaptor.forClass(NewsletterPublication.class);
    InOrder order = inOrder(newsletterDesignWriter, newsletterLayout, imageRenderer, newsletterDraftStorage, listenerService);
    order.verify(newsletterLayout).markOwner(eq(added), any());
    order.verify(newsletterLayout).markOwner(eq(copied), any());
    order.verify(newsletterDesignWriter).startPublication(publication.capture());
    order.verify(newsletterLayout).publishDraft(eq(LIVE_PAGE), same(draftRead), eq(USER));
    order.verify(newsletterDesignWriter).endPublication(publication.getValue());
    order.verify(newsletterLayout).deleteDraft(LIVE_PAGE, NODE, USER);
    order.verify(imageRenderer).deleteSetting("previous", aclIdentity);
    order.verify(listenerService).broadcast(NewsletterBuilderService.DESIGN_SAVED_EVENT, USER, LIVE_PAGE.format());

    NewsletterPublication started = publication.getValue();
    assertEquals(ID, started.newsletterId());
    assertEquals(USER_ID, started.identityId());
    assertEquals(OPENING, started.opening());
    assertEquals(4, started.version());
    assertEquals(5, started.publishingVersion());
    assertEquals(Duration.ofHours(2), Duration.between(started.staleBefore(), started.now()));
    assertEquals(3, started.liveSettings().size());
    assertEquals(new NewsletterLiveSetting(IMAGE_TYPE, "draft-copy"), started.liveSettings().get(0));
    assertTrue(started.liveSettings().get(1).settingName().startsWith("Untitled-13-"), "a first setting for the window naming none");
    assertTrue(started.liveSettings().get(2).settingName().startsWith("Untitled-14-"), "a copy of the setting another page holds");
    verify(imageRenderer).copySetting(eq("foreign"), any());
    verify(newsletterLayout, never()).markOwner(eq(kept), any());

    assertEquals(List.of("publish:true", "deleteDraft:true", "deleteSetting:previous:true"), marked);
    assertFalse(newsletterPageMarker.isMarked(ID), "the marker is cleared");
    verify(imageRenderer, never()).deleteSetting(eq("draft-copy"), any());
  }

  @Test
  void testASaveByOneWhoDoesNotManageTheNewsletterWritesNothing() throws Exception {
    when(newsletterService.getNewsletter(ID, USER)).thenThrow(new ObjectNotFoundException("not managed"));

    assertThrows(ObjectNotFoundException.class, () -> newsletterBuilderService.saveDesign(ID, OPENING, USER));
    verifyNothingWritten();
  }

  /**
   * The lock must name the saver and the opening sent, and be in force: a
   * manager whose lock was taken over, or left stale, can no longer save
   */
  @Test
  void testASaveIsRefusedOnceTheLockNoLongerNamesItsOpeningInForce() throws Exception {
    Instant inForce = Instant.now().minus(10, ChronoUnit.MINUTES);
    for (NewsletterDesign refused : List.of(design(4, 4, 5L, inForce, OPENING),
                                            design(4, 4, USER_ID, inForce, "opening-b"),
                                            design(4, 4, USER_ID, Instant.now().minus(3, ChronoUnit.HOURS), OPENING),
                                            design(4, 4, 0L, null, null),
                                            new NewsletterDesign(ID, null, 0L, 0L, 0, USER_ID, inForce, OPENING, 0))) {
      design = refused;
      assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.saveDesign(ID, OPENING, USER), refused.toString());
    }
    design = design(4, 4, USER_ID, inForce, OPENING);
    assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.saveDesign(ID, null, USER));
    assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.saveDesign(ID, " ", USER));
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(null);
    assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.saveDesign(ID, OPENING, USER));
    verifyNothingWritten();
  }

  /** A design published or repaired since the draft was made is not written over */
  @Test
  void testASaveIsRefusedWhenTheDesignChangedSinceItsDraftWasMade() throws Exception {
    design = design(6, 4, USER_ID, Instant.now().minus(10, ChronoUnit.MINUTES), OPENING);

    assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.saveDesign(ID, OPENING, USER));
    verifyNothingWritten();
  }

  /**
   * A publication that stopped left the version odd: the next Save of the
   * same opening starts from that version and publishes the draft whole
   */
  @Test
  void testTheNextSaveOfAnOpeningWhosePublicationStoppedPublishesItWhole() throws Exception {
    design = design(5, 4, USER_ID, Instant.now().minus(10, ChronoUnit.MINUTES), OPENING);

    newsletterBuilderService.saveDesign(ID, OPENING, USER);

    ArgumentCaptor<NewsletterPublication> publication = ArgumentCaptor.forClass(NewsletterPublication.class);
    verify(newsletterDesignWriter).startPublication(publication.capture());
    assertEquals(5, publication.getValue().version());
    assertEquals(5, publication.getValue().publishingVersion());
    verify(newsletterLayout).publishDraft(eq(LIVE_PAGE), same(draftRead), eq(USER));
  }

  /** A lock taken over a publication that stopped drafted an odd version: it is the one published under */
  @Test
  void testADraftMadeOnAnOddVersionIsPublishedUnderThatVersion() throws Exception {
    design = design(5, 5, USER_ID, Instant.now().minus(10, ChronoUnit.MINUTES), OPENING);

    newsletterBuilderService.saveDesign(ID, OPENING, USER);

    ArgumentCaptor<NewsletterPublication> publication = ArgumentCaptor.forClass(NewsletterPublication.class);
    verify(newsletterDesignWriter).startPublication(publication.capture());
    assertEquals(5, publication.getValue().version());
    assertEquals(5, publication.getValue().publishingVersion());
  }

  /** The draft is the one the saver's co-editing revision names, never one a request names */
  @Test
  void testASaveIsRefusedWhenTheSaverEditsNoDraft() throws Exception {
    when(newsletterLayout.getDraftPage(NODE, LIVE_PAGE, USER)).thenReturn(null);

    assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.saveDesign(ID, OPENING, USER));
    verifyNothingWritten();
  }

  /**
   * The owner of a draft writes it at any time, during their own Save too:
   * the draft is read once, and that read, which the checks ran on and the
   * settings were given to, is what is published, never a second read
   */
  @Test
  void testTheDraftIsReadOnceAndPublishedAsItWasChecked() throws Exception {
    ApplicationSettingsContext added = window(13L, IMAGE, null);
    draftWindows = List.of(added);

    newsletterBuilderService.saveDesign(ID, OPENING, USER);

    verify(newsletterLayout, times(1)).readDraft(LIVE_PAGE, DRAFT_PAGE, USER);
    verify(newsletterLayout).publishDraft(eq(LIVE_PAGE), same(draftRead), eq(USER));
    assertSame(added, draftRead.windows().get(0), "the window the setting was given to");
  }

  /** The revision names a draft that is no longer stored: nothing is checked, started or published */
  @Test
  void testADraftThatIsGoneRefusesTheSaveBeforeAnyWrite() throws Exception {
    when(newsletterLayout.readDraft(LIVE_PAGE, DRAFT_PAGE, USER)).thenReturn(null);

    assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.saveDesign(ID, OPENING, USER));
    verifyNothingWritten();
  }

  /**
   * An Activity List is published with the settings its check returns, as
   * its own settings form stores them: a value its type does not use is not
   * checked, and is not published; the window's other preferences are kept
   */
  @Test
  void testAnActivityListIsPublishedWithTheSettingsItsCheckReturns() throws Exception {
    ApplicationSettingsContext list = window(20L, LIST, null);
    list.getPreferences().put(ActivityListConstants.SPACE_IDS_PREFERENCE, "66");
    list.getPreferences().put("applicationOwner", "20");
    draftWindows = List.of(list);
    ActivityListSettings submitted = settings(66L);
    ActivityListSettings checked = settings();
    when(activityListSettingsService.readSettings(Map.of())).thenReturn(settings());
    when(activityListSettingsService.readSettings(Map.of(ActivityListConstants.SPACE_IDS_PREFERENCE, "66", "applicationOwner", "20")))
                                                                                                                                     .thenReturn(submitted);
    doReturn(checked).when(activityListSettingsService).validateSettings(any(), same(submitted), eq(USER));

    newsletterBuilderService.saveDesign(ID, OPENING, USER);

    Map<String, String> published = draftRead.windows().get(0).getPreferences();
    assertEquals("", published.get(ActivityListConstants.SPACE_IDS_PREFERENCE), "the space the check did not return");
    assertEquals("20", published.get("applicationOwner"));
    ActivityListPreferenceUtils.write(checked).forEach((name, value) -> assertEquals(value, published.get(name), name));
    verify(newsletterLayout).publishDraft(eq(LIVE_PAGE), same(draftRead), eq(USER));
  }

  @Test
  void testAnApplicationOfTheDraftNotReadyRefusesTheSaveBeforeAnyWrite() throws Exception {
    draftWindows = List.of(window(12L, IMAGE, "draft-copy"));
    when(imageRenderer.isReady()).thenReturn(false);

    assertThrows(NewsletterRendererNotReadyException.class, () -> newsletterBuilderService.saveDesign(ID, OPENING, USER));
    verifyNothingWritten();
  }

  /**
   * A window's preferences are written past its settings form: what an
   * Activity List gained since the opening made the draft is checked against
   * the saver's own rights, window by window, a window the opening did not
   * make being checked whole; no other application's window is
   */
  @Test
  void testEachActivityListIsCheckedAgainstWhatTheOpeningMadeOfIt() throws Exception {
    ApplicationSettingsContext made = window(20L, LIST, null);
    made.getPreferences().put("spaceIds", "3,4");
    ApplicationSettingsContext added = window(21L, LIST, null);
    added.getPreferences().put("spaceIds", "8");
    draftWindows = List.of(made, added, window(12L, IMAGE, "draft-copy"));
    when(newsletterDraftStorage.getDraftWindows(ID)).thenReturn(new NewsletterDraftWindows(OPENING, Map.of("20", Map.of("spaceIds", "3"))));
    ActivityListSettings madeStored = settings(3L);
    ActivityListSettings madeNow = settings(3L, 4L);
    ActivityListSettings none = settings();
    ActivityListSettings addedNow = settings(8L);
    when(activityListSettingsService.readSettings(Map.of("spaceIds", "3"))).thenReturn(madeStored);
    when(activityListSettingsService.readSettings(Map.of("spaceIds", "3,4"))).thenReturn(madeNow);
    when(activityListSettingsService.readSettings(Map.of())).thenReturn(none);
    when(activityListSettingsService.readSettings(Map.of("spaceIds", "8"))).thenReturn(addedNow);

    newsletterBuilderService.saveDesign(ID, OPENING, USER);

    verify(activityListSettingsService).validateSettings(madeStored, madeNow, USER);
    verify(activityListSettingsService).validateSettings(none, addedNow, USER);
    verify(activityListSettingsService, times(2)).validateSettings(any(), any(), any());
    verify(newsletterDesignWriter).startPublication(any());
  }

  /** The record of another opening says nothing of this draft: every window is checked whole */
  @Test
  void testARecordOfAnotherOpeningIsNoBaseline() throws Exception {
    ApplicationSettingsContext list = window(20L, LIST, null);
    list.getPreferences().put("spaceIds", "3");
    draftWindows = List.of(list);
    when(newsletterDraftStorage.getDraftWindows(ID)).thenReturn(new NewsletterDraftWindows("opening-b", Map.of("20", Map.of("spaceIds", "3"))));
    ActivityListSettings none = settings();
    ActivityListSettings now = settings(3L);
    when(activityListSettingsService.readSettings(Map.of())).thenReturn(none);
    when(activityListSettingsService.readSettings(Map.of("spaceIds", "3"))).thenReturn(now);

    newsletterBuilderService.saveDesign(ID, OPENING, USER);

    verify(activityListSettingsService).validateSettings(none, now, USER);
  }

  @Test
  void testAReferenceTheSaverHasNoRightOnRefusesTheSaveBeforeAnyWrite() throws Exception {
    draftWindows = List.of(window(20L, LIST, null), window(13L, IMAGE, null));
    IllegalAccessException notAllowed = new IllegalAccessException("activityList.spaceNotAllowed");
    when(activityListSettingsService.validateSettings(any(), any(), eq(USER))).thenThrow(notAllowed);

    assertSame(notAllowed, assertThrows(IllegalAccessException.class, () -> newsletterBuilderService.saveDesign(ID, OPENING, USER)));
    verifyNothingWritten();
  }

  @Test
  void testAValueItsApplicationDoesNotAcceptRefusesTheSaveWithTheDesignsCode() throws Exception {
    draftWindows = List.of(window(20L, LIST, null));
    when(activityListSettingsService.validateSettings(any(), any(), eq(USER))).thenThrow(new IllegalArgumentException("periodFrom"));

    IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
                                                    () -> newsletterBuilderService.saveDesign(ID, OPENING, USER));
    assertEquals(NewsletterMessages.INVALID_DESIGN, refused.getMessage());
    verifyNothingWritten();
  }

  @Test
  void testACopyTheSaverMayNotReadRefusesTheSaveBeforeItsPublication() throws Exception {
    draftWindows = List.of(window(14L, IMAGE, "foreign"));
    doThrow(new IllegalAccessException("unreadable")).when(imageRenderer).copySetting(eq("foreign"), any());

    assertThrows(IllegalAccessException.class, () -> newsletterBuilderService.saveDesign(ID, OPENING, USER));
    verify(newsletterDesignWriter, never()).startPublication(any());
    verify(newsletterLayout, never()).publishDraft(any(), any(), anyString());
  }

  /** The first write decides: a Save it refuses publishes nothing */
  @Test
  void testASaveItsFirstWriteRefusesPublishesNothing() throws Exception {
    when(newsletterDesignWriter.startPublication(any())).thenReturn(false);

    assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.saveDesign(ID, OPENING, USER));
    verify(newsletterLayout, never()).publishDraft(any(), any(), anyString());
    verify(newsletterDesignWriter, never()).endPublication(any());
    verify(newsletterLayout, never()).deleteDraft(any(), anyLong(), anyString());
  }

  /**
   * A publication that fails leaves the version odd and keeps the draft, so
   * that the next Save publishes it whole: nothing is ended, deleted or
   * announced
   */
  @Test
  void testAPublicationThatFailsKeepsTheDraftAndEndsNothing() throws Exception {
    liveWindows = List.of(window(5L, IMAGE, "previous"));
    doThrow(new IllegalStateException("layout failed")).when(newsletterLayout)
                                                       .publishDraft(eq(LIVE_PAGE), any(NewsletterDraftPage.class), eq(USER));

    assertThrows(IllegalStateException.class, () -> newsletterBuilderService.saveDesign(ID, OPENING, USER));
    verify(newsletterDesignWriter).startPublication(any());
    verify(newsletterDesignWriter, never()).endPublication(any());
    verify(newsletterLayout, never()).deleteDraft(any(), anyLong(), anyString());
    verify(imageRenderer, never()).deleteSetting(anyString(), any());
    verify(listenerService, never()).broadcast(anyString(), any(), any());
    assertFalse(newsletterPageMarker.isMarked(ID), "the marker is cleared");
  }

  /**
   * Layout refuses to publish a draft that no longer holds the windows read,
   * as when another window of the opening stored it again, or saved it,
   * publishing and deleting it, meanwhile: the Save answers the conflict and
   * ends nothing; any other failure of the publication is left as it is
   */
  @Test
  void testAPublicationLayoutFindsOutdatedIsAConflict() throws Exception {
    doThrow(new IllegalStateException(PageLayoutService.PAGE_OUTDATED_ERROR)).when(newsletterLayout)
                                                                         .publishDraft(eq(LIVE_PAGE),
                                                                                       any(NewsletterDraftPage.class),
                                                                                       eq(USER));

    assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.saveDesign(ID, OPENING, USER));
    verify(newsletterDesignWriter, never()).endPublication(any());
    verify(newsletterLayout, never()).deleteDraft(any(), anyLong(), anyString());
    assertFalse(newsletterPageMarker.isMarked(ID), "the marker is cleared");
  }

  /** The last write refused: the version stays odd for the next Save, the draft kept */
  @Test
  void testAPublicationItsLastWriteRefusesKeepsTheDraft() throws Exception {
    liveWindows = List.of(window(5L, IMAGE, "previous"));
    when(newsletterDesignWriter.endPublication(any())).thenReturn(false);

    assertThrows(NewsletterDesignConflictException.class, () -> newsletterBuilderService.saveDesign(ID, OPENING, USER));
    verify(newsletterLayout).publishDraft(eq(LIVE_PAGE), same(draftRead), eq(USER));
    verify(newsletterLayout, never()).deleteDraft(any(), anyLong(), anyString());
    verify(imageRenderer, never()).deleteSetting(anyString(), any());
    verify(listenerService, never()).broadcast(anyString(), any(), any());
  }

  /** The record of the draft goes with it, unless a later opening already made its own */
  @Test
  void testTheRecordOfTheDraftIsDeletedWithItUnlessALaterOpeningReplacedIt() throws Exception {
    when(newsletterDraftStorage.getDraftWindows(ID)).thenReturn(new NewsletterDraftWindows(OPENING, Map.of()));
    newsletterBuilderService.saveDesign(ID, OPENING, USER);
    verify(newsletterDraftStorage).deleteDraftWindows(ID);

    when(newsletterDraftStorage.getDraftWindows(ID)).thenReturn(new NewsletterDraftWindows("opening-b", Map.of()));
    newsletterBuilderService.saveDesign(ID, OPENING, USER);
    verify(newsletterDraftStorage).deleteDraftWindows(ID);
  }

  /** The design is saved once its last write committed: a listener that fails changes nothing of it */
  @Test
  void testAListenerOfTheSavedDesignThatFailsDoesNotFailTheSave() throws Exception {
    doThrow(new IllegalStateException("listener failed")).when(listenerService)
                                                         .broadcast(NewsletterBuilderService.DESIGN_SAVED_EVENT, USER, LIVE_PAGE.format());

    newsletterBuilderService.saveDesign(ID, OPENING, USER);

    verify(newsletterDesignWriter).endPublication(any());
  }

  private void verifyNothingWritten() throws Exception {
    verify(newsletterLayout, never()).markOwner(any(), any());
    verify(imageRenderer, never()).createSetting(any());
    verify(imageRenderer, never()).copySetting(anyString(), any());
    verify(newsletterDesignWriter, never()).startPublication(any());
    verify(newsletterLayout, never()).publishDraft(any(), any(), anyString());
    verify(newsletterDesignWriter, never()).endPublication(any());
    verify(newsletterLayout, never()).deleteDraft(any(), anyLong(), anyString());
    verify(listenerService, never()).broadcast(anyString(), any(), any());
  }

  private static NewsletterDesign design(int version, int draftedVersion, long lockedBy, Instant lockedAt, String opening) {
    return new NewsletterDesign(ID, LIVE_PAGE.getName(), NODE, 1L, version, lockedBy, lockedAt, opening, draftedVersion);
  }

  private static ActivityListSettings settings(Long... spaceIds) {
    return new ActivityListSettings(ActivityListType.POSTS,
                                    List.of(spaceIds),
                                    List.of(),
                                    List.of(),
                                    List.of(),
                                    ActivityListPeriod.WEEK,
                                    null,
                                    null,
                                    List.of(),
                                    5,
                                    null,
                                    false,
                                    null);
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

}
