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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.Container;
import org.exoplatform.portal.config.model.ModelObject;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.config.model.PersistentApplicationState;
import org.exoplatform.portal.config.model.TransientApplicationState;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.navigation.NodeContext;
import org.exoplatform.portal.mop.navigation.NodeData;
import org.exoplatform.portal.mop.navigation.NodeState;
import org.exoplatform.portal.mop.page.PageContext;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.mop.service.NavigationService;
import org.exoplatform.portal.pom.spi.portlet.Portlet;

import io.meeds.content.newsletter.constant.NewsletterMessages;
import io.meeds.content.newsletter.model.NewsletterDraftPage;
import io.meeds.layout.model.ApplicationSettingsContext;
import io.meeds.layout.model.NavigationCreateModel;
import io.meeds.layout.model.NavigationUpdateModel;
import io.meeds.layout.model.PageCreateModel;
import io.meeds.layout.service.ApplicationSettingsService;
import io.meeds.layout.service.LayoutDraftService;
import io.meeds.layout.service.NavigationLayoutService;
import io.meeds.layout.service.PageLayoutService;
import io.meeds.layout.service.PageTemplateService;
import io.meeds.layout.service.injection.PageTemplateImportService;

/**
 * The layout calls of a newsletter's design: the page and the node are made as
 * the super user, whom layout's view check on a chosen page admits, never as
 * the requester (EXO-95008).
 */
@ExtendWith(MockitoExtension.class)
class NewsletterLayoutTest {

  private static final PageKey       PAGE = PageKey.parse("portal::newsletters::nl3_abc");

  @Mock
  private PageLayoutService          pageLayoutService;

  @Mock
  private PageTemplateService        pageTemplateService;

  @Mock
  private NavigationLayoutService    navigationLayoutService;

  @Mock
  private ApplicationSettingsService applicationSettingsService;

  @Mock
  private LayoutService              layoutService;

  @Mock
  private NavigationService          navigationService;

  @Mock
  private UserACL                    userAcl;

  @Mock
  private PageTemplateImportService  pageTemplateImportService;

  @Mock
  private LayoutDraftService         layoutDraftService;

  @InjectMocks
  private NewsletterLayout           newsletterLayout;

  @BeforeEach
  void setUp() {
    lenient().when(userAcl.getSuperUser()).thenReturn("root");
  }

  @Test
  void testThePageIsCreatedFromTheTemplateAsTheSuperUserViewedByAdministrators() throws Exception {
    when(userAcl.getAdminGroups()).thenReturn("/platform/administrators");
    PageContext created = mock(PageContext.class);
    when(created.getKey()).thenReturn(PAGE);
    when(pageLayoutService.createPage(any(), eq("root"))).thenReturn(created);

    assertEquals(PAGE, newsletterLayout.createPage("newsletters", 3L, "Weekly", 5L));

    ArgumentCaptor<PageCreateModel> model = ArgumentCaptor.forClass(PageCreateModel.class);
    verify(pageLayoutService).createPage(model.capture(), eq("root"));
    assertEquals("nl3", model.getValue().getPageName());
    assertEquals("Weekly", model.getValue().getPageTitle());
    assertEquals("portal", model.getValue().getPageSiteType());
    assertEquals("newsletters", model.getValue().getPageSiteName());
    assertEquals("PAGE", model.getValue().getPageType());
    assertEquals(5L, model.getValue().getPageTemplateId());
    assertArrayEquals(new String[] { "*:/platform/administrators" }, model.getValue().getAccessPermissions());
  }

  @Test
  void testLayoutsRefusalOfTheTemplateIsTheInvalidTemplateCode() throws Exception {
    for (Exception refusal : List.of(new IllegalArgumentException("pageTemplate with designated Id is disabled"),
                                     new ObjectNotFoundException("pageTemplate not found"))) {
      reset(pageLayoutService);
      when(pageLayoutService.createPage(any(), eq("root"))).thenThrow(refusal);

      IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                                                     () -> newsletterLayout.createPage("newsletters", 3L, "Weekly", 5L));

      assertEquals(NewsletterMessages.INVALID_TEMPLATE, thrown.getMessage());
      assertSame(refusal, thrown.getCause());
    }
  }

  @Test
  void testAFirstNodeIsCreatedHiddenUnderTheSitesRootAsTheSuperUser() throws Exception {
    NodeContext<NodeContext<Object>> root = mock(NodeContext.class);
    when(root.getId()).thenReturn("10");
    when(navigationService.loadNode(org.exoplatform.portal.mop.SiteKey.portal("newsletters"))).thenReturn(root);
    NodeData node = mock(NodeData.class);
    when(node.getId()).thenReturn("77");
    when(navigationLayoutService.createNode(any(), eq("root"))).thenReturn(node);

    assertEquals(77L, newsletterLayout.pointNode(0L, "newsletters", 3L, "Weekly", PAGE));

    ArgumentCaptor<NavigationCreateModel> model = ArgumentCaptor.forClass(NavigationCreateModel.class);
    verify(navigationLayoutService).createNode(model.capture(), eq("root"));
    assertEquals(10L, model.getValue().getParentNodeId());
    assertEquals("nl3", model.getValue().getNodeId());
    assertEquals(PAGE.format(), model.getValue().getPageRef());
    assertFalse(model.getValue().isVisible());
  }

  /** The node points at the page when its state names it; a node gone or pointing elsewhere does not */
  @Test
  void testANodePointsAtThePageItsStateNames() {
    NodeData node = mock(NodeData.class);
    NodeState state = mock(NodeState.class);
    when(node.getState()).thenReturn(state);
    when(state.getPageRef()).thenReturn(PAGE);
    when(navigationService.getNodeById(77L)).thenReturn(node);

    assertTrue(newsletterLayout.isNodeOf(77L, PAGE));
    assertFalse(newsletterLayout.isNodeOf(77L, PageKey.parse("portal::newsletters::nl3_previous")), "another page");
    assertFalse(newsletterLayout.isNodeOf(78L, PAGE), "a node gone");
    when(node.getState()).thenReturn(null);
    assertFalse(newsletterLayout.isNodeOf(77L, PAGE), "a node with no state");
  }

  @Test
  void testAnExistingNodeIsPointedAtThePageAsTheSuperUser() throws Exception {
    NodeData node = mock(NodeData.class);
    when(navigationService.getNodeById(77L)).thenReturn(node);

    assertEquals(77L, newsletterLayout.pointNode(77L, "newsletters", 3L, "Weekly", PAGE));

    ArgumentCaptor<NavigationUpdateModel> model = ArgumentCaptor.forClass(NavigationUpdateModel.class);
    verify(navigationLayoutService).updateNode(eq(77L), model.capture(), eq("root"));
    assertEquals(PAGE.format(), model.getValue().getPageRef());
    assertFalse(model.getValue().isVisible());
    verify(navigationLayoutService, never()).createNode(any(), any());
  }

  @Test
  void testTheNodeNamedAfterTheNewsletterIsPointedWhenNoneIsRecorded() throws Exception {
    NodeContext<NodeContext<Object>> root = mock(NodeContext.class);
    NodeContext<NodeContext<Object>> named = mock(NodeContext.class);
    when(named.getId()).thenReturn("88");
    when(root.get("nl3")).thenReturn(named);
    when(navigationService.loadNode(org.exoplatform.portal.mop.SiteKey.portal("newsletters"))).thenReturn(root);
    when(navigationService.getNodeById(77L)).thenReturn(null);

    for (long recordedNodeId : List.of(0L, 77L)) {
      assertEquals(88L, newsletterLayout.pointNode(recordedNodeId, "newsletters", 3L, "Weekly", PAGE));
    }

    ArgumentCaptor<NavigationUpdateModel> model = ArgumentCaptor.forClass(NavigationUpdateModel.class);
    verify(navigationLayoutService, times(2)).updateNode(eq(88L), model.capture(), eq("root"));
    assertEquals(PAGE.format(), model.getValue().getPageRef());
    assertFalse(model.getValue().isVisible());
    verify(navigationLayoutService, never()).createNode(any(), any());
  }

  @Test
  void testTheDefaultTemplateIsTheOneContentsNewsletterDescriptorImported() {
    when(pageTemplateImportService.getImportedPageTemplateId("newsletter")).thenReturn(12L);

    assertEquals(12L, newsletterLayout.getDefaultTemplateId());
  }

  @Test
  void testEveryWindowOfThePageIsReadInTreeOrderRecordedUnderThePage() {
    Application image = mock(Application.class);
    Application block = mock(Application.class);
    Container section = new Container();
    section.setChildren(new ArrayList<>(List.<ModelObject> of(block)));
    Page page = new Page("portal", "newsletters", "nl3_abc");
    page.setChildren(new ArrayList<>(List.<ModelObject> of(image, section)));
    when(layoutService.getPage(PAGE)).thenReturn(page);
    ApplicationSettingsContext imageContext = mock(ApplicationSettingsContext.class);
    ApplicationSettingsContext blockContext = mock(ApplicationSettingsContext.class);
    when(applicationSettingsService.newContext(image, PAGE, PAGE.getSite(), PAGE.getSite(), PAGE.format(), false, "mary")).thenReturn(imageContext);
    when(applicationSettingsService.newContext(block, PAGE, PAGE.getSite(), PAGE.getSite(), PAGE.format(), false, "mary")).thenReturn(blockContext);

    assertEquals(List.of(imageContext, blockContext), newsletterLayout.getWindows(PAGE, "mary"));
  }

  /**
   * The page is read once and removed as read: the portal's removal by key
   * reads it again and throws when another actor, the Sweep or a pick,
   * deleted it between the two reads
   */
  @Test
  void testAStoredPageIsDeletedAsRead() {
    Page page = mock(Page.class);
    when(layoutService.getPage(PAGE)).thenReturn(page);

    assertTrue(newsletterLayout.deletePage(PAGE));

    verify(layoutService).remove(page);
    verify(layoutService, never()).remove(any(PageKey.class));
  }

  /**
   * The portal's removal of a page throws on one it does not find
   * (LayoutServiceImpl#remove(PageKey) reads the page, then its key): a page
   * left by an interrupted pick may already be gone when the Sweep or a later
   * pick deletes it, and is then nothing to delete
   */
  @Test
  void testAPageThatIsNoLongerStoredIsNothingToDelete() {
    when(layoutService.getPage(PAGE)).thenReturn(null);
    lenient().doThrow(new NullPointerException("page is null")).when(layoutService).remove(PAGE);
    lenient().doThrow(new NullPointerException("page is null")).when(layoutService).remove((Page) null);

    assertFalse(assertDoesNotThrow(() -> newsletterLayout.deletePage(PAGE)));

    verify(layoutService, never()).remove(any(PageKey.class));
    verify(layoutService, never()).remove(nullable(Page.class));
  }

  @Test
  void testThePagesOfTheSiteAreListedDraftsIncluded() {
    PageKey draft = PageKey.parse("portal::newsletters::nl3_abc_draft_mary");
    PageContext live = mock(PageContext.class);
    PageContext drafted = mock(PageContext.class);
    when(live.getKey()).thenReturn(PAGE);
    when(drafted.getKey()).thenReturn(draft);
    when(layoutService.findPages(SiteKey.portal("newsletters"))).thenReturn(List.of(live, drafted));

    assertEquals(List.of(PAGE, draft), newsletterLayout.getPages("newsletters"));
  }

  /**
   * A manager may neither clone the live page nor add a node to the module's
   * site: their draft is made, and deleted, as the super user
   */
  @Test
  void testAManagersDraftIsMadeAndDeletedAsTheSuperUser() throws Exception {
    NodeData draftNode = mock(NodeData.class);
    // Lenient: a mutant calling under another identity fails on what it
    // returns, not on a stubbing it leaves unmatched
    lenient().when(layoutDraftService.createDraftPageFor(77L, "mary", "root")).thenReturn(draftNode);

    assertSame(draftNode, newsletterLayout.createDraft(77L, "mary"));
    newsletterLayout.deleteDraft(PAGE, 77L, "mary");

    verify(layoutDraftService).deleteDraftPageOf(PAGE, 77L, "mary", "root");
    verify(layoutDraftService, never()).createDraftPageFor(77L, "mary", "mary");
  }

  /**
   * A draft's window is written on the draft page, and its setting recorded
   * under the live page, never under the draft's own reference
   */
  @Test
  void testTheWindowsOfADraftAreReadOnTheDraftAndRecordedUnderTheLivePage() {
    PageKey draft = PageKey.parse("portal::newsletters::nl3_abc_draft_mary");
    Application image = new Application("12");
    Page page = new Page();
    page.setChildren(new ArrayList<ModelObject>(List.of(image)));
    lenient().when(layoutService.getPage(draft)).thenReturn(page);
    lenient().when(layoutService.getPage(PAGE)).thenReturn(page);
    ApplicationSettingsContext imageContext = new ApplicationSettingsContext();
    imageContext.setApplicationId(12L);
    lenient().when(applicationSettingsService.newContext(image, draft, draft.getSite(), draft.getSite(), PAGE.format(), true, "mary"))
             .thenReturn(imageContext);

    assertEquals(List.of(imageContext), newsletterLayout.getDraftWindows(PAGE, "mary"));
    assertEquals(List.of(), newsletterLayout.getDraftWindows(PAGE, "john"), "a manager who holds no draft");
  }

  /**
   * The draft a Save publishes is the one the manager's co-editing revision
   * names, and only when it is their draft of this page: a revision naming
   * another page, or none, is no draft
   */
  @Test
  void testTheDraftAManagerEditsIsTheOneTheirRevisionNamesForThisPage() {
    PageKey draft = PageKey.parse("portal::newsletters::nl3_abc_draft_mary");
    when(layoutDraftService.getDraftPageKey(77L, "mary")).thenReturn(draft);
    when(layoutDraftService.getDraftPageKey(77L, "john")).thenReturn(PageKey.parse("portal::newsletters::nl3_old_draft_john"));

    assertEquals(draft, newsletterLayout.getDraftPage(77L, PAGE, "mary"));
    assertNull(newsletterLayout.getDraftPage(77L, PAGE, "john"), "a draft of another page");
    assertNull(newsletterLayout.getDraftPage(77L, PAGE, "bob"), "no revision");
  }

  /**
   * A Save reads the draft once, as layout stores it, never from a request:
   * its tree, and each stored window with the context holding the
   * preferences read with it, recorded under the live page. A window with no
   * storage id is not stored and gets no context.
   */
  @Test
  void testADraftIsReadOnceAsStoredWithItsStoredWindows() {
    PageKey draft = PageKey.parse("portal::newsletters::nl3_abc_draft_mary");
    Application image = new Application("12");
    Application unstored = new Application((String) null);
    Container section = new Container();
    section.setChildren(new ArrayList<ModelObject>(List.of(image, unstored)));
    Page stored = new Page();
    stored.setChildren(new ArrayList<ModelObject>(List.of(section)));
    when(pageLayoutService.getPageLayout(draft)).thenReturn(stored);
    ApplicationSettingsContext imageContext = new ApplicationSettingsContext();
    imageContext.setApplicationId(12L);
    when(applicationSettingsService.newContext(image, draft, draft.getSite(), draft.getSite(), PAGE.format(), true, "mary"))
                                                                                                                             .thenReturn(imageContext);

    NewsletterDraftPage read = newsletterLayout.readDraft(PAGE, draft, "mary");

    assertSame(stored, read.page());
    assertEquals(List.of(image), read.applications());
    assertEquals(List.of(imageContext), read.windows());
    verify(pageLayoutService, times(1)).getPageLayout(draft);
    verify(applicationSettingsService, never()).newContext(eq(unstored), any(), any(), any(), any(), anyBoolean(), any());
    assertNull(newsletterLayout.readDraft(PAGE, PageKey.parse("portal::newsletters::nl3_abc_draft_john"), "john"),
               "a draft that is not stored");
  }

  /**
   * The draft is published into the live page as it was read, as the
   * manager: each stored window carries the preferences of its context, the
   * ones the Save checked, in place of a state naming the stored window,
   * whose preferences layout would read again; it keeps the id that makes
   * layout admit it as the publisher's own draft's, and the draft is not
   * read a second time
   */
  @Test
  void testADraftIsPublishedAsReadWithThePreferencesOfItsContexts() throws Exception {
    Application image = new Application("12");
    image.setState(new PersistentApplicationState("12"));
    Application list = new Application("13");
    list.setState(new PersistentApplicationState("13"));
    Page read = new Page();
    read.setChildren(new ArrayList<ModelObject>(List.of(image, list)));
    ApplicationSettingsContext imageContext = new ApplicationSettingsContext();
    imageContext.setContentId("content/Image");
    imageContext.setPreferences(Map.of("name", "checked"));
    ApplicationSettingsContext listContext = new ApplicationSettingsContext();
    listContext.setContentId("content/ActivityList");

    newsletterLayout.publishDraft(PAGE,
                                  new NewsletterDraftPage(read, List.of(image, list), List.of(imageContext, listContext)),
                                  "mary");

    verify(pageLayoutService).updatePageLayout(PAGE.format(), read, true, "mary");
    verify(pageLayoutService, never()).updatePageLayout(eq(PAGE.format()), any(), eq(false), any());
    verify(pageLayoutService, never()).getPageLayout(any(PageKey.class));
    TransientApplicationState imageState = assertInstanceOf(TransientApplicationState.class, image.getState());
    assertEquals("content/Image", imageState.getContentId());
    Portlet imagePreferences = imageState.getContentState();
    assertEquals("checked", imagePreferences.getValue("name"));
    assertEquals(1, StreamSupport.stream(imagePreferences.spliterator(), false).count());
    assertEquals("12", image.getStorageId(), "the id layout admits as the publisher's own draft's");
    TransientApplicationState listState = assertInstanceOf(TransientApplicationState.class, list.getState());
    assertEquals("content/ActivityList", listState.getContentId());
    assertEquals(0, StreamSupport.stream(listState.getContentState().spliterator(), false).count());
  }

}
