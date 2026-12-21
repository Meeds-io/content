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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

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
import org.exoplatform.portal.mop.navigation.NodeContext;
import org.exoplatform.portal.mop.navigation.NodeData;
import org.exoplatform.portal.mop.page.PageContext;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.mop.service.NavigationService;

import io.meeds.content.newsletter.constant.NewsletterMessages;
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
   * The draft is published as stored, read by layout and never taken from a
   * request, into the live page, as the manager
   */
  @Test
  void testADraftIsPublishedAsStoredIntoTheLivePageAsTheManager() throws Exception {
    PageKey draft = PageKey.parse("portal::newsletters::nl3_abc_draft_mary");
    Page stored = new Page();
    when(pageLayoutService.getPageLayout(draft)).thenReturn(stored);

    newsletterLayout.publishDraft(PAGE, draft, "mary");

    verify(pageLayoutService).updatePageLayout(PAGE.format(), stored, true, "mary");
    verify(pageLayoutService, never()).updatePageLayout(eq(PAGE.format()), any(), eq(false), any());
  }

  @Test
  void testADraftThatIsGoneIsNotPublished() throws Exception {
    PageKey draft = PageKey.parse("portal::newsletters::nl3_abc_draft_mary");

    assertThrows(ObjectNotFoundException.class, () -> newsletterLayout.publishDraft(PAGE, draft, "mary"));
    verify(pageLayoutService, never()).updatePageLayout(any(), any(), eq(true), any());
  }

}
