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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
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
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.common.ContainerTransactional;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterMessages;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterDetails;
import io.meeds.content.newsletter.model.NewsletterLiveSetting;
import io.meeds.content.newsletter.model.NewsletterPageSwap;
import io.meeds.content.newsletter.storage.NewsletterDesignStorage;
import io.meeds.layout.model.ApplicationSettingsContext;
import io.meeds.layout.model.EmailRendererSettingContext;
import io.meeds.layout.model.PageTemplate;
import io.meeds.layout.plugin.EmailRendererPlugin;
import io.meeds.layout.service.EmailRendererService;

/**
 * The template pick, through the Service: the layout and records calls it
 * makes, in their order, for each outcome.
 */
@ExtendWith(MockitoExtension.class)
class NewsletterTemplateServiceTest {

  private static final long       ID       = 3L;

  private static final String     USER     = "mary";

  private static final String     SITE     = "newsletters";

  private static final PageKey    NEW_PAGE = PageKey.parse("portal::newsletters::nl3_new");

  private static final PageKey    OLD_PAGE = PageKey.parse("portal::newsletters::nl3_old");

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
  private NewsletterPageMarker    newsletterPageMarker = new NewsletterPageMarker();

  @Mock
  private EmailRendererService    emailRendererService;

  @Mock
  private UserACL                 userAcl;

  @Mock
  private IdentityManager         identityManager;

  @Mock
  private EmailRendererPlugin     imageRenderer;

  /** The real component, over the same mocks: the pick is checked through it */
  @Spy
  private NewsletterDesignContent newsletterDesignContent = new NewsletterDesignContent();

  @InjectMocks
  private NewsletterTemplateService newsletterTemplateService;

  private final org.exoplatform.services.security.Identity aclIdentity = new org.exoplatform.services.security.Identity(USER);

  @BeforeEach
  void setUp() throws Exception {
    ReflectionTestUtils.setField(newsletterDesignContent, "newsletterDesignStorage", newsletterDesignStorage);
    ReflectionTestUtils.setField(newsletterDesignContent, "newsletterLayout", newsletterLayout);
    ReflectionTestUtils.setField(newsletterDesignContent, "newsletterPageMarker", newsletterPageMarker);
    ReflectionTestUtils.setField(newsletterDesignContent, "emailRendererService", emailRendererService);
    ReflectionTestUtils.setField(newsletterDesignContent, "userAcl", userAcl);
    ReflectionTestUtils.setField(newsletterDesignContent, "identityManager", identityManager);
    lenient().when(newsletterService.getNewsletter(ID, USER)).thenReturn(details());
    lenient().when(newsletterLayout.getTemplate(1L)).thenReturn(template(false, true));
    lenient().when(newsletterSiteService.getOrCreateSite()).thenReturn(SITE);
    lenient().when(newsletterLayout.createPage(SITE, ID, "Weekly", 1L)).thenReturn(NEW_PAGE);
    // A page to delete is stored, unless a test says it is already gone
    lenient().when(newsletterLayout.deletePage(any())).thenReturn(true);
    lenient().when(userAcl.getUserIdentity(USER)).thenReturn(aclIdentity);
    org.exoplatform.social.core.identity.model.Identity socialIdentity = new org.exoplatform.social.core.identity.model.Identity("9");
    lenient().when(identityManager.getOrCreateUserIdentity(USER)).thenReturn(socialIdentity);
    lenient().when(imageRenderer.getSettingType()).thenReturn("imagePortlet");
    lenient().when(imageRenderer.isReady()).thenReturn(true);
    lenient().when(emailRendererService.getRenderer("content/Image")).thenReturn(imageRenderer);
  }

  @Test
  void testAPickByOneWhoDoesNotManageTheNewsletterCreatesNothing() throws Exception {
    when(newsletterService.getNewsletter(ID, USER)).thenThrow(new ObjectNotFoundException("not managed"));

    assertThrows(ObjectNotFoundException.class, () -> newsletterTemplateService.pickTemplate(ID, 1L, true, USER));
    verify(newsletterLayout, never()).createPage(anyString(), anyLong(), anyString(), anyLong());
  }

  @Test
  void testATemplateNotOfferedForNewslettersIsRefusedBeforeAnyWrite() throws Exception {
    when(newsletterLayout.getTemplate(2L)).thenReturn(template(true, true));
    when(newsletterLayout.getTemplate(4L)).thenReturn(template(false, false));

    for (long templateId : new long[] { 2L, 4L, 5L }) {
      IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
                                                      () -> newsletterTemplateService.pickTemplate(ID, templateId, true, USER));
      assertEquals(NewsletterMessages.INVALID_TEMPLATE, refused.getMessage());
    }
    verify(newsletterSiteService, never()).getOrCreateSite();
    verify(newsletterLayout, never()).createPage(anyString(), anyLong(), anyString(), anyLong());
  }

  @Test
  void testADesignLockInForceRefusesThePickBeforeAnyWriteAndAStaleOneDoesNot() throws Exception {
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design(null, 0, 5L, Instant.now().minus(1, ChronoUnit.HOURS)));

    assertThrows(NewsletterDesignConflictException.class, () -> newsletterTemplateService.pickTemplate(ID, 1L, true, USER));
    verify(newsletterLayout, never()).createPage(anyString(), anyLong(), anyString(), anyLong());

    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design(null, 0, 5L, Instant.now().minus(3, ChronoUnit.HOURS)));
    when(newsletterLayout.getWindows(NEW_PAGE, USER)).thenReturn(List.of());
    when(newsletterDesignWriter.swapPage(any())).thenReturn(true);
    when(newsletterLayout.pointNode(0L, SITE, ID, "Weekly", NEW_PAGE)).thenReturn(77L);

    newsletterTemplateService.pickTemplate(ID, 1L, true, USER);
    verify(newsletterDesignWriter).swapPage(any());
  }

  @Test
  void testAnApplicationNotReadyDiscardsThePageBeforeItsRecord() {
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design(null, 0, 0L, null));
    ApplicationSettingsContext image = window(11L, "content/Image", Map.of());
    when(newsletterLayout.getWindows(NEW_PAGE, USER)).thenReturn(List.of(image));
    when(imageRenderer.isReady()).thenReturn(false);

    assertThrows(NewsletterRendererNotReadyException.class, () -> newsletterTemplateService.pickTemplate(ID, 1L, true, USER));
    verify(newsletterLayout).deletePage(NEW_PAGE);
    verify(newsletterDesignWriter, never()).recordPendingPage(anyLong(), anyString());
    verify(newsletterDesignWriter, never()).swapPage(any());
  }

  @Test
  void testAFirstPickGivesEachWindowItsSettingInsideTheMarkerSwapsThenCreatesTheNode() throws Exception {
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design(null, 2, 0L, null));
    ApplicationSettingsContext image = window(11L, "content/Image", Map.of("data.init", "aW1hZ2U="));
    ApplicationSettingsContext other = window(12L, "other/App", Map.of());
    when(newsletterLayout.getWindows(NEW_PAGE, USER)).thenReturn(List.of(image, other));
    when(imageRenderer.createSetting(any())).thenReturn("Untitled-11-a");
    List<Boolean> markedAtWrite = new ArrayList<>();
    doAnswer(invocation -> markedAtWrite.add(newsletterPageMarker.isMarked(ID))).when(newsletterLayout).markOwner(eq(image), any());
    when(newsletterDesignWriter.swapPage(any())).thenReturn(true);
    when(newsletterLayout.pointNode(0L, SITE, ID, "Weekly", NEW_PAGE)).thenReturn(77L);

    newsletterTemplateService.pickTemplate(ID, 1L, true, USER);

    ArgumentCaptor<EmailRendererSettingContext> created = ArgumentCaptor.forClass(EmailRendererSettingContext.class);
    verify(imageRenderer).createSetting(created.capture());
    assertTrue(created.getValue().getSettingName().matches("Untitled-11-[0-9a-f-]{36}"), created.getValue().getSettingName());
    assertEquals(new EmailRendererSettingContext(created.getValue().getSettingName(),
                                                 Map.of("data.init", "aW1hZ2U="),
                                                 NEW_PAGE.format(),
                                                 0L,
                                                 aclIdentity,
                                                 9L),
                 created.getValue());
    Map<String, String> keys = new LinkedHashMap<>();
    keys.put("name", "Untitled-11-a");
    keys.put("data.init", null);
    keys.put("image-path", null);
    verify(newsletterLayout).markOwner(image, keys);
    assertEquals(List.of(true), markedAtWrite);
    verify(newsletterDesignWriter).recordPendingPage(ID, "nl3_new");
    ArgumentCaptor<NewsletterPageSwap> swap = ArgumentCaptor.forClass(NewsletterPageSwap.class);
    verify(newsletterDesignWriter).swapPage(swap.capture());
    assertEquals(null, swap.getValue().readPageName());
    assertEquals(2, swap.getValue().readDesignVersion());
    assertEquals("nl3_new", swap.getValue().pageName());
    assertEquals(1L, swap.getValue().templateId());
    assertEquals(List.of(new NewsletterLiveSetting("imagePortlet", "Untitled-11-a")), swap.getValue().liveSettings());
    verify(newsletterDesignWriter).setNodeId(ID, 77L);
    verify(newsletterLayout, never()).deletePage(any());
  }

  @Test
  void testAnApplicationKeyingNoSettingGetsNoneAndIsNoLiveSetting() throws Exception {
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design(null, 0, 0L, null));
    EmailRendererPlugin activityListRenderer = mock(EmailRendererPlugin.class);
    when(activityListRenderer.isReady()).thenReturn(true);
    when(emailRendererService.getRenderer("content/ActivityList")).thenReturn(activityListRenderer);
    ApplicationSettingsContext activityList = window(14L, "content/ActivityList", Map.of("name", "anything"));
    when(newsletterLayout.getWindows(NEW_PAGE, USER)).thenReturn(List.of(activityList));
    when(newsletterDesignWriter.swapPage(any())).thenReturn(true);
    when(newsletterLayout.pointNode(0L, SITE, ID, "Weekly", NEW_PAGE)).thenReturn(77L);

    newsletterTemplateService.pickTemplate(ID, 1L, true, USER);

    verify(activityListRenderer, never()).getSettingPageReference(anyString());
    verify(activityListRenderer, never()).createSetting(any());
    verify(activityListRenderer, never()).copySetting(anyString(), any());
    verify(newsletterLayout, never()).markOwner(any(), any());
    ArgumentCaptor<NewsletterPageSwap> swap = ArgumentCaptor.forClass(NewsletterPageSwap.class);
    verify(newsletterDesignWriter).swapPage(swap.capture());
    assertEquals(List.of(), swap.getValue().liveSettings());
  }

  /**
   * A newsletter that has a design keeps it unless the request confirms its
   * replacement: refused before any write. A newsletter with no design needs
   * no confirmation.
   */
  @Test
  void testADesignIsReplacedOnlyWhenTheRequestConfirmsIt() throws Exception {
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design("nl3_old", 4, 0L, null));

    assertThrows(NewsletterDesignConflictException.class, () -> newsletterTemplateService.pickTemplate(ID, 1L, false, USER));
    verify(newsletterSiteService, never()).getOrCreateSite();
    verify(newsletterLayout, never()).createPage(anyString(), anyLong(), anyString(), anyLong());
    verify(newsletterDesignWriter, never()).swapPage(any());

    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design(null, 0, 0L, null));
    when(newsletterLayout.getWindows(NEW_PAGE, USER)).thenReturn(List.of());
    when(newsletterDesignWriter.swapPage(any())).thenReturn(true);
    when(newsletterLayout.pointNode(0L, SITE, ID, "Weekly", NEW_PAGE)).thenReturn(77L);

    newsletterTemplateService.pickTemplate(ID, 1L, false, USER);

    verify(newsletterDesignWriter).swapPage(any());
  }

  @Test
  void testASecondPickPointsTheNodeAndDeletesTheReplacedPage() throws Exception {
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design("nl3_old", 4, 0L, null));
    when(newsletterLayout.getWindows(NEW_PAGE, USER)).thenReturn(List.of());
    when(newsletterDesignWriter.swapPage(any())).thenReturn(true);
    when(newsletterLayout.pointNode(77L, SITE, ID, "Weekly", NEW_PAGE)).thenReturn(77L);

    newsletterTemplateService.pickTemplate(ID, 1L, true, USER);

    ArgumentCaptor<NewsletterPageSwap> swap = ArgumentCaptor.forClass(NewsletterPageSwap.class);
    verify(newsletterDesignWriter).swapPage(swap.capture());
    assertEquals("nl3_old", swap.getValue().readPageName());
    verify(newsletterDesignWriter, never()).setNodeId(anyLong(), anyLong());
    verify(newsletterLayout).deletePage(OLD_PAGE);
    verify(newsletterLayout, never()).deleteDraft(any(), anyLong(), anyString());
    // No lock recorded: no holder is looked up
    verify(identityManager, never()).getIdentity(anyString());
  }

  /**
   * A lock no longer in force lets the pick in: its holder's draft was made
   * from the replaced page, and goes with the copies it alone held, before
   * the replaced page itself
   */
  @Test
  void testASecondPickDeletesTheStaleLockHoldersDraftOfTheReplacedPageWithItsCopies() throws Exception {
    Instant stale = Instant.now().minus(3, ChronoUnit.HOURS);
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design("nl3_old", 4, 5L, stale), design("nl3_new", 4, 5L, stale));
    when(newsletterLayout.getWindows(NEW_PAGE, USER)).thenReturn(List.of());
    when(newsletterDesignWriter.swapPage(any())).thenReturn(true);
    when(newsletterLayout.pointNode(77L, SITE, ID, "Weekly", NEW_PAGE)).thenReturn(77L);
    org.exoplatform.social.core.identity.model.Identity holder = new org.exoplatform.social.core.identity.model.Identity("5");
    holder.setRemoteId("john");
    when(identityManager.getIdentity("5")).thenReturn(holder);
    List<ApplicationSettingsContext> draftWindows = List.of(window(8L, "content/Image", Map.of("name", "copy")));
    when(newsletterLayout.getDraftWindows(OLD_PAGE, "john")).thenReturn(draftWindows);
    lenient().when(imageRenderer.getSettingPageReference("copy")).thenReturn(OLD_PAGE.format());

    newsletterTemplateService.pickTemplate(ID, 1L, true, USER);

    InOrder order = inOrder(newsletterLayout, imageRenderer);
    order.verify(newsletterLayout).deleteDraft(OLD_PAGE, 77L, "john");
    order.verify(imageRenderer).deleteSetting("copy", aclIdentity);
    order.verify(newsletterLayout).deletePage(OLD_PAGE);
  }

  /**
   * Once the replaced page is gone, what is still recorded under it and no
   * live window names goes too: the copy of a window a stale draft's manager
   * removed, which no window named any more
   */
  @Test
  void testASecondPickDeletesWhatIsStillRecordedUnderTheReplacedPage() throws Exception {
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design("nl3_old", 4, 0L, null), design("nl3_new", 4, 0L, null));
    when(newsletterLayout.getWindows(NEW_PAGE, USER)).thenReturn(List.of());
    when(newsletterDesignWriter.swapPage(any())).thenReturn(true);
    when(newsletterLayout.pointNode(77L, SITE, ID, "Weekly", NEW_PAGE)).thenReturn(77L);
    when(emailRendererService.getRenderers()).thenReturn(List.of(imageRenderer));
    when(imageRenderer.getSettingNames(OLD_PAGE.format())).thenReturn(List.of("removed-window-copy"));
    when(imageRenderer.getApplicationKey()).thenReturn("content/Image");
    lenient().when(imageRenderer.getSettingPageReference("removed-window-copy")).thenReturn(OLD_PAGE.format());

    newsletterTemplateService.pickTemplate(ID, 1L, true, USER);

    InOrder order = inOrder(newsletterLayout, imageRenderer);
    order.verify(newsletterLayout).deletePage(OLD_PAGE);
    order.verify(imageRenderer).deleteSetting("removed-window-copy", aclIdentity);
  }

  /**
   * The replaced page goes with the content it alone holds: a setting one of
   * its windows named, recorded under that page, that no live window names.
   * It is deleted once the page is, inside the module's marker and as the
   * requester. A setting another page holds, a setting the live page still
   * names, and a window keying none are left.
   */
  @Test
  void testASecondPickDeletesTheContentTheReplacedPageAloneHolds() throws Exception {
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design("nl3_old", 4, 0L, null), design("nl3_new", 4, 0L, null));
    when(newsletterLayout.getWindows(NEW_PAGE, USER)).thenReturn(List.of());
    when(newsletterDesignWriter.swapPage(any())).thenReturn(true);
    when(newsletterLayout.pointNode(77L, SITE, ID, "Weekly", NEW_PAGE)).thenReturn(77L);
    EmailRendererPlugin keylessRenderer = mock(EmailRendererPlugin.class);
    when(emailRendererService.getRenderer("content/ActivityList")).thenReturn(keylessRenderer);
    List<ApplicationSettingsContext> replacedWindows = List.of(window(1L, "content/Image", Map.of("name", "own")),
                                                               window(2L, "content/Image", Map.of("name", "shared")),
                                                               window(3L, "content/Image", Map.of("name", "live")),
                                                               window(4L, "content/Image", Map.of()),
                                                               window(5L, "content/ActivityList", Map.of("name", "list")),
                                                               window(6L, "other/Unknown", Map.of("name", "unknown")));
    when(newsletterLayout.getWindows(OLD_PAGE, USER)).thenReturn(replacedWindows);
    // Lenient: a mutant that no longer reads where a setting is recorded
    // must fail on what it deletes, not on a stubbing it leaves unused
    lenient().when(imageRenderer.getSettingPageReference("own")).thenReturn(OLD_PAGE.format());
    lenient().when(imageRenderer.getSettingPageReference("shared")).thenReturn("portal::intranet::home");
    lenient().when(imageRenderer.getSettingPageReference("live")).thenReturn(OLD_PAGE.format());
    when(newsletterDesignStorage.isLiveSetting(eq(ID), eq("imagePortlet"), anyString())).thenAnswer(invocation -> "live".equals(invocation.getArgument(2)));
    List<Boolean> marked = new ArrayList<>();
    doAnswer(invocation -> marked.add(newsletterPageMarker.isMarked(ID))).when(imageRenderer).deleteSetting("own", aclIdentity);

    newsletterTemplateService.pickTemplate(ID, 1L, true, USER);

    InOrder order = inOrder(newsletterLayout, imageRenderer);
    order.verify(newsletterLayout).getWindows(OLD_PAGE, USER);
    order.verify(newsletterLayout).deletePage(OLD_PAGE);
    order.verify(imageRenderer).deleteSetting("own", aclIdentity);
    assertEquals(List.of(true), marked);
    assertFalse(newsletterPageMarker.isMarked(ID));
    verify(imageRenderer, never()).deleteSetting(eq("shared"), any());
    verify(imageRenderer, never()).deleteSetting(eq("live"), any());
    verify(keylessRenderer, never()).deleteSetting(anyString(), any());
  }

  /**
   * A setting the record of live names does not hold is kept all the same
   * while a window of the live page, as stored, names it.
   */
  @Test
  void testAContentAWindowOfTheLivePageNamesIsKept() throws Exception {
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design("nl3_old", 4, 0L, null), design("nl3_new", 4, 0L, null));
    when(newsletterDesignWriter.swapPage(any())).thenReturn(true);
    when(newsletterLayout.pointNode(77L, SITE, ID, "Weekly", NEW_PAGE)).thenReturn(77L);
    when(imageRenderer.getApplicationKey()).thenReturn("content/Image");
    List<ApplicationSettingsContext> liveWindows = List.of(window(9L, "content/Image", Map.of("name", "kept")));
    List<ApplicationSettingsContext> replacedWindows = List.of(window(1L, "content/Image", Map.of("name", "kept")),
                                                               window(2L, "content/Image", Map.of("name", "own")));
    when(newsletterLayout.getWindows(NEW_PAGE, USER)).thenReturn(List.of(), liveWindows);
    when(newsletterLayout.getWindows(OLD_PAGE, USER)).thenReturn(replacedWindows);
    when(imageRenderer.getSettingPageReference("kept")).thenReturn(OLD_PAGE.format());
    when(imageRenderer.getSettingPageReference("own")).thenReturn(OLD_PAGE.format());

    newsletterTemplateService.pickTemplate(ID, 1L, true, USER);

    verify(imageRenderer, never()).deleteSetting(eq("kept"), any());
    verify(imageRenderer).deleteSetting("own", aclIdentity);
  }

  /**
   * Each deletion stands alone: one that fails, or is refused, leaves its
   * content behind and the next one still runs; the pick is done all the same.
   */
  @Test
  void testAFailedDeletionLeavesItsContentAndTheOthersStillGo() throws Exception {
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design("nl3_old", 4, 0L, null), design("nl3_new", 4, 0L, null));
    when(newsletterLayout.getWindows(NEW_PAGE, USER)).thenReturn(List.of());
    when(newsletterDesignWriter.swapPage(any())).thenReturn(true);
    when(newsletterLayout.pointNode(77L, SITE, ID, "Weekly", NEW_PAGE)).thenReturn(77L);
    List<ApplicationSettingsContext> replacedWindows = List.of(window(1L, "content/Image", Map.of("name", "refused")),
                                                               window(2L, "content/Image", Map.of("name", "broken")),
                                                               window(3L, "content/Image", Map.of("name", "last")));
    when(newsletterLayout.getWindows(OLD_PAGE, USER)).thenReturn(replacedWindows);
    when(imageRenderer.getSettingPageReference(anyString())).thenReturn(OLD_PAGE.format());
    doThrow(new IllegalAccessException("refused")).when(imageRenderer).deleteSetting("refused", aclIdentity);
    doThrow(new IllegalStateException("broken")).when(imageRenderer).deleteSetting("broken", aclIdentity);

    newsletterTemplateService.pickTemplate(ID, 1L, true, USER);

    verify(imageRenderer).deleteSetting("last", aclIdentity);
    assertFalse(newsletterPageMarker.isMarked(ID));
  }

  /**
   * Each setting is checked again right before its own deletion: two windows
   * naming one setting delete it once, the second finding it gone, and a
   * check that cannot be read leaves its setting and lets the next one go.
   */
  @Test
  void testEachDeletionChecksItsOwnSettingAgain() throws Exception {
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design("nl3_old", 4, 0L, null), design("nl3_new", 4, 0L, null));
    when(newsletterLayout.getWindows(NEW_PAGE, USER)).thenReturn(List.of());
    when(newsletterDesignWriter.swapPage(any())).thenReturn(true);
    when(newsletterLayout.pointNode(77L, SITE, ID, "Weekly", NEW_PAGE)).thenReturn(77L);
    List<ApplicationSettingsContext> replacedWindows = List.of(window(1L, "content/Image", Map.of("name", "twice")),
                                                               window(2L, "content/Image", Map.of("name", "twice")),
                                                               window(3L, "content/Image", Map.of("name", "unreadable")),
                                                               window(4L, "content/Image", Map.of("name", "last")));
    when(newsletterLayout.getWindows(OLD_PAGE, USER)).thenReturn(replacedWindows);
    // The setting answers as stored: recorded under the page until its
    // deletion ran, gone after it. Checking every window before the first
    // deletion would read it twice as recorded, and delete it twice
    List<String> deleted = new ArrayList<>();
    when(imageRenderer.getSettingPageReference("twice")).thenAnswer(invocation -> deleted.contains("twice") ? null : OLD_PAGE.format());
    doAnswer(invocation -> deleted.add("twice")).when(imageRenderer).deleteSetting("twice", aclIdentity);
    when(imageRenderer.getSettingPageReference("unreadable")).thenThrow(new IllegalStateException("store down"));
    when(imageRenderer.getSettingPageReference("last")).thenReturn(OLD_PAGE.format());

    newsletterTemplateService.pickTemplate(ID, 1L, true, USER);

    verify(imageRenderer, times(1)).deleteSetting("twice", aclIdentity);
    verify(imageRenderer, never()).deleteSetting(eq("unreadable"), any());
    verify(imageRenderer).deleteSetting("last", aclIdentity);
  }

  /**
   * An application that is not ready is asked nothing, a deletion included:
   * its content is left behind.
   */
  @Test
  void testNothingIsDeletedThroughAnApplicationThatIsNotReady() throws Exception {
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design("nl3_old", 4, 0L, null));
    when(newsletterLayout.getWindows(NEW_PAGE, USER)).thenReturn(List.of());
    when(newsletterDesignWriter.swapPage(any())).thenReturn(true);
    when(newsletterLayout.pointNode(77L, SITE, ID, "Weekly", NEW_PAGE)).thenReturn(77L);
    List<ApplicationSettingsContext> replacedWindows = List.of(window(1L, "content/Image", Map.of("name", "own")));
    when(newsletterLayout.getWindows(OLD_PAGE, USER)).thenReturn(replacedWindows);
    when(imageRenderer.isReady()).thenReturn(false);

    newsletterTemplateService.pickTemplate(ID, 1L, true, USER);

    verify(newsletterLayout).deletePage(OLD_PAGE);
    verify(imageRenderer, never()).deleteSetting(anyString(), any());
    verify(imageRenderer, never()).getSettingPageReference(anyString());
  }

  /**
   * A requester UserACL cannot read is not "nobody": nothing is deleted on
   * that answer, and the page is deleted all the same.
   */
  @Test
  void testNothingIsDeletedForARequesterWhoCannotBeRead() throws Exception {
    lenient().when(newsletterDesignStorage.getDesign(ID)).thenReturn(design("nl3_old", 4, 0L, null), design("nl3_new", 4, 0L, null));
    when(newsletterLayout.getWindows(NEW_PAGE, USER)).thenReturn(List.of());
    when(newsletterDesignWriter.swapPage(any())).thenReturn(true);
    when(newsletterLayout.pointNode(77L, SITE, ID, "Weekly", NEW_PAGE)).thenReturn(77L);
    List<ApplicationSettingsContext> replacedWindows = List.of(window(1L, "content/Image", Map.of("name", "own")));
    when(newsletterLayout.getWindows(OLD_PAGE, USER)).thenReturn(replacedWindows);
    lenient().when(imageRenderer.getSettingPageReference("own")).thenReturn(OLD_PAGE.format());
    when(userAcl.getUserIdentity(USER)).thenReturn(null);

    newsletterTemplateService.pickTemplate(ID, 1L, true, USER);

    verify(newsletterLayout).deletePage(OLD_PAGE);
    verify(imageRenderer, never()).deleteSetting(anyString(), any());
  }

  /**
   * A refused swap discards its pending page with the settings the pick had
   * just given its windows, read on the page as stored.
   */
  @Test
  void testARefusedSwapDeletesTheSettingsItsPendingPageWasGiven() throws Exception {
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design("nl3_old", 4, 0L, null));
    List<ApplicationSettingsContext> unnamed = List.of(window(1L, "content/Image", Map.of()));
    List<ApplicationSettingsContext> given = List.of(window(1L, "content/Image", Map.of("name", "given")));
    when(newsletterLayout.getWindows(NEW_PAGE, USER)).thenReturn(unnamed, given);
    when(imageRenderer.createSetting(any())).thenReturn("given");
    when(imageRenderer.getSettingPageReference("given")).thenReturn(NEW_PAGE.format());
    when(newsletterDesignWriter.swapPage(any())).thenReturn(false);

    assertThrows(NewsletterDesignConflictException.class, () -> newsletterTemplateService.pickTemplate(ID, 1L, true, USER));

    InOrder order = inOrder(newsletterLayout, newsletterDesignWriter, imageRenderer);
    order.verify(newsletterLayout).deletePage(NEW_PAGE);
    order.verify(newsletterDesignWriter).deletePendingPage("nl3_new");
    order.verify(imageRenderer).deleteSetting("given", aclIdentity);
    verify(newsletterLayout, never()).deletePage(OLD_PAGE);
  }

  /**
   * The Sweep may delete a page a pick has just made, with the content
   * recorded under it at that moment: the pick's discard then finds no page
   * and no window, and leaves the pending record, so that the Sweep's turn
   * for pages left deletes what the pick recorded under the page meanwhile
   */
  @Test
  void testAPendingPageAlreadyGoneLeavesItsRecordToTheSweep() throws Exception {
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design("nl3_old", 4, 0L, null));
    when(newsletterLayout.getWindows(NEW_PAGE, USER)).thenReturn(List.of());
    when(newsletterDesignWriter.swapPage(any())).thenReturn(false);
    when(newsletterLayout.deletePage(NEW_PAGE)).thenReturn(false);

    assertThrows(NewsletterDesignConflictException.class, () -> newsletterTemplateService.pickTemplate(ID, 1L, true, USER));
    verify(newsletterDesignWriter).recordPendingPage(ID, "nl3_new");
    verify(newsletterLayout).deletePage(NEW_PAGE);
    verify(newsletterDesignWriter, never()).deletePendingPage(nullable(String.class));
  }

  @Test
  void testARefusedSwapDiscardsThePendingPageAndItsRecord() throws Exception {
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design("nl3_old", 4, 0L, null));
    when(newsletterLayout.getWindows(NEW_PAGE, USER)).thenReturn(List.of());
    when(newsletterDesignWriter.swapPage(any())).thenReturn(false);

    assertThrows(NewsletterDesignConflictException.class, () -> newsletterTemplateService.pickTemplate(ID, 1L, true, USER));
    verify(newsletterLayout).deletePage(NEW_PAGE);
    verify(newsletterDesignWriter).deletePendingPage("nl3_new");
    verify(newsletterLayout, never()).pointNode(anyLong(), anyString(), anyLong(), anyString(), any());
    verify(newsletterLayout, never()).deletePage(OLD_PAGE);
  }

  @Test
  void testAWindowKeepsASettingOfThePageAndGetsACopyOfAnotherPagesOne() throws Exception {
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design(null, 0, 0L, null));
    ApplicationSettingsContext own = window(11L, "content/Image", Map.of("name", "own"));
    ApplicationSettingsContext foreign = window(12L, "content/Image", Map.of("name", "foreign"));
    ApplicationSettingsContext stale = window(13L, "content/Image", Map.of("name", "gone"));
    when(newsletterLayout.getWindows(NEW_PAGE, USER)).thenReturn(List.of(own, foreign, stale));
    when(imageRenderer.getSettingPageReference("own")).thenReturn(NEW_PAGE.format());
    when(imageRenderer.getSettingPageReference("foreign")).thenReturn("portal::dw::home");
    when(imageRenderer.copySetting(eq("foreign"), any())).thenReturn("Untitled-12-b");
    when(imageRenderer.createSetting(any())).thenReturn("Untitled-13-c");
    when(newsletterDesignWriter.swapPage(any())).thenReturn(true);
    when(newsletterLayout.pointNode(0L, SITE, ID, "Weekly", NEW_PAGE)).thenReturn(77L);

    newsletterTemplateService.pickTemplate(ID, 1L, true, USER);

    verify(newsletterLayout, never()).markOwner(eq(own), any());
    verify(newsletterLayout).markOwner(eq(foreign), any());
    verify(newsletterLayout).markOwner(eq(stale), any());
    ArgumentCaptor<NewsletterPageSwap> swap = ArgumentCaptor.forClass(NewsletterPageSwap.class);
    verify(newsletterDesignWriter).swapPage(swap.capture());
    assertEquals(List.of(new NewsletterLiveSetting("imagePortlet", "own"),
                         new NewsletterLiveSetting("imagePortlet", "Untitled-12-b"),
                         new NewsletterLiveSetting("imagePortlet", "Untitled-13-c")),
                 swap.getValue().liveSettings());
  }

  @Test
  void testACopyTheRequesterMayNotReadRefusesThePickAndDiscardsThePage() throws Exception {
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design(null, 0, 0L, null));
    ApplicationSettingsContext foreign = window(12L, "content/Image", Map.of("name", "foreign"));
    when(newsletterLayout.getWindows(NEW_PAGE, USER)).thenReturn(List.of(foreign));
    when(imageRenderer.getSettingPageReference("foreign")).thenReturn("portal::dw::home");
    when(imageRenderer.copySetting(eq("foreign"), any())).thenThrow(new IllegalAccessException());

    assertThrows(IllegalAccessException.class, () -> newsletterTemplateService.pickTemplate(ID, 1L, true, USER));
    verify(newsletterDesignWriter, never()).swapPage(any());
    verify(newsletterLayout).deletePage(NEW_PAGE);
    verify(newsletterDesignWriter).deletePendingPage("nl3_new");
  }

  @Test
  void testANodeThatCannotBePointedKeepsTheReplacedPage() throws Exception {
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design("nl3_old", 4, 77L, null));
    when(newsletterLayout.getWindows(NEW_PAGE, USER)).thenReturn(List.of());
    when(newsletterDesignWriter.swapPage(any())).thenReturn(true);
    when(newsletterLayout.pointNode(77L, SITE, ID, "Weekly", NEW_PAGE)).thenThrow(new IllegalAccessException());

    assertThrows(IllegalStateException.class, () -> newsletterTemplateService.pickTemplate(ID, 1L, true, USER));
    verify(newsletterLayout, never()).deletePage(OLD_PAGE);
  }

  /**
   * Each write of the design's records runs in its own transaction, the
   * swap's statements in one: kills the mutants removing
   * {@code atomic = true}, or the annotation, from any of them.
   */
  @Test
  void testTheDesignWritesAreAtomic() {
    for (String method : List.of("recordPendingPage", "deletePendingPage", "swapPage", "setNodeId", "openDesign", "releaseDesign")) {
      ContainerTransactional transactional = java.util.Arrays.stream(NewsletterDesignWriter.class.getMethods())
                                                             .filter(m -> m.getName().equals(method))
                                                             .findFirst()
                                                             .orElseThrow()
                                                             .getAnnotation(ContainerTransactional.class);
      assertTrue(transactional != null && transactional.atomic(), method);
    }
  }

  private NewsletterDetails details() {
    return new NewsletterDetails(new Newsletter(ID,
                                                "Weekly",
                                                null,
                                                "weekly",
                                                NewsletterAudienceType.PUBLIC,
                                                1L,
                                                0L,
                                                0L,
                                                NewsletterStatus.DRAFT,
                                                false,
                                                Instant.now(),
                                                Instant.now(), null),
                                 List.of(),
                                 List.of());
  }

  private NewsletterDesign design(String pageName, int version, long lockedBy, Instant lockedAt) {
    return new NewsletterDesign(ID, pageName, pageName == null ? 0L : 77L, 0L, version, lockedBy, lockedAt, null, 0);
  }

  private PageTemplate template(boolean disabled, boolean newsletter) {
    PageTemplate template = new PageTemplate();
    template.setDisabled(disabled);
    template.setNewsletter(newsletter);
    return template;
  }

  private ApplicationSettingsContext window(long applicationId, String contentId, Map<String, String> preferences) {
    ApplicationSettingsContext context = mock(ApplicationSettingsContext.class);
    lenient().when(context.getApplicationId()).thenReturn(applicationId);
    lenient().when(context.getContentId()).thenReturn(contentId);
    lenient().when(context.getPreferences()).thenReturn(new HashMap<>(preferences));
    return context;
  }

}
