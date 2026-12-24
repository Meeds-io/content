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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.Container;
import org.exoplatform.portal.config.model.ModelObject;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.config.model.TransientApplicationState;
import org.exoplatform.portal.mop.PageType;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.navigation.NodeContext;
import org.exoplatform.portal.mop.navigation.NodeData;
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
import io.meeds.layout.model.PageTemplate;
import io.meeds.layout.service.ApplicationSettingsService;
import io.meeds.layout.service.LayoutDraftService;
import io.meeds.layout.service.NavigationLayoutService;
import io.meeds.layout.service.PageLayoutService;
import io.meeds.layout.service.PageTemplateService;
import io.meeds.layout.service.injection.PageTemplateImportService;

/**
 * The layout writes of a newsletter's design. The page and its node are made
 * as the super user: the module's site and its navigation are edited by
 * platform administrators only, and layout's node writes refuse, as a missing
 * page, a page their caller cannot view (EXO-95008), while UserACL admits
 * every administrator first. It exists only where the layout add-on runs.
 */
@Component
@Profile("layout")
public class NewsletterLayout {

  /** A newsletter's pages and node are named after its id */
  public static final String         NAME_PREFIX            = "nl";

  /** The descriptor of the Newsletter template content ships */
  public static final String         DEFAULT_TEMPLATE       = "newsletter";

  @Autowired
  private PageLayoutService          pageLayoutService;

  @Autowired
  private PageTemplateService        pageTemplateService;

  @Autowired
  private NavigationLayoutService    navigationLayoutService;

  @Autowired
  private ApplicationSettingsService applicationSettingsService;

  @Autowired
  private LayoutService              layoutService;

  @Autowired
  private NavigationService          navigationService;

  @Autowired
  private UserACL                    userAcl;

  @Autowired
  private PageTemplateImportService  pageTemplateImportService;

  @Autowired
  private LayoutDraftService         layoutDraftService;

  /**
   * @return the Newsletter template content ships, 0 when it was not imported
   */
  public long getDefaultTemplateId() {
    return pageTemplateImportService.getImportedPageTemplateId(DEFAULT_TEMPLATE);
  }

  /**
   * @param  templateId a page template
   * @return            it, null when unknown
   */
  public PageTemplate getTemplate(long templateId) {
    return pageTemplateService.getPageTemplate(templateId);
  }

  /**
   * Creates a newsletter's page from a template in the module's site, named
   * {@code nl<id>} plus layout's suffix, viewed by platform administrators
   * through its permissions and by its managers through the page-rights
   * plugin
   *
   * @return                          the created page
   * @throws IllegalArgumentException with the invalid template's message code,
   *                                    when layout refuses the template: gone,
   *                                    disabled or holding what it rejects
   *                                    since the pick read it
   */
  public PageKey createPage(String siteName, long newsletterId, String title, long templateId) throws IllegalAccessException {
    PageCreateModel model = new PageCreateModel(NAME_PREFIX + newsletterId,
                                                title,
                                                PortalConfig.PORTAL_TYPE,
                                                siteName,
                                                PageType.PAGE.name(),
                                                null,
                                                templateId,
                                                null,
                                                new String[] { "*:" + userAcl.getAdminGroups() });
    try {
      return pageLayoutService.createPage(model, userAcl.getSuperUser()).getKey();
    } catch (ObjectNotFoundException | IllegalArgumentException e) {
      throw new IllegalArgumentException(NewsletterMessages.INVALID_TEMPLATE, e);
    }
  }

  /**
   * @param  pageKey  a stored page
   * @param  username the user acting on its windows
   * @return          every window of the page, as layout's settings plugins
   *                  see it, in tree order
   */
  public List<ApplicationSettingsContext> getWindows(PageKey pageKey, String username) {
    return getWindows(pageKey, pageKey.format(), false, username);
  }

  /**
   * @param  livePage the newsletter's live page
   * @param  username a manager
   * @return          every window of that manager's draft of the page, in
   *                  tree order, none when they hold no draft: each is
   *                  written on the draft, and its setting recorded under
   *                  the live page
   */
  public List<ApplicationSettingsContext> getDraftWindows(PageKey livePage, String username) {
    return getWindows(LayoutDraftService.draftPageKey(livePage, username), livePage.format(), true, username);
  }

  /**
   * @param  nodeId   the newsletter's node
   * @param  livePage the newsletter's page
   * @return          whether the node points at that page, the one a draft of
   *                  the node is made from
   */
  public boolean isNodeOf(long nodeId, PageKey livePage) {
    NodeData node = navigationService.getNodeById(nodeId);
    return node != null && node.getState() != null && livePage.equals(node.getState().getPageRef());
  }

  /**
   * Makes a manager a fresh draft of the newsletter's node and page, named
   * and recorded as the page editor's own draft of them, the one they held
   * deleted first. It is made as the super user and needs the module's marker
   * for the newsletter: a manager may neither clone the live page nor add a
   * node to the module's site.
   *
   * @param  nodeId        the newsletter's node
   * @param  ownerUsername the manager the draft is made for
   * @return               the draft node, whose state names the draft page
   */
  public NodeData createDraft(long nodeId, String ownerUsername) throws ObjectNotFoundException, IllegalAccessException {
    return layoutDraftService.createDraftPageFor(nodeId, ownerUsername, userAcl.getSuperUser());
  }

  /**
   * Deletes a manager's draft of a page of the newsletter: their co-editing
   * revision on the node when it names the draft, the draft node, then the
   * draft page. As the super user, inside the module's marker.
   *
   * @param livePage      the page drafted
   * @param nodeId        the newsletter's node
   * @param ownerUsername the manager the draft was made for
   */
  public void deleteDraft(PageKey livePage, long nodeId, String ownerUsername) throws ObjectNotFoundException,
                                                                               IllegalAccessException {
    layoutDraftService.deleteDraftPageOf(livePage, nodeId, ownerUsername, userAcl.getSuperUser());
  }

  /**
   * Writes the setting keys the module gave a window, as the user, which the
   * page-rights plugin's write answer allows inside the module's marker only
   */
  public void markOwner(ApplicationSettingsContext window, Map<String, String> keys) throws IllegalAccessException,
                                                                                    ObjectNotFoundException {
    applicationSettingsService.markOwner(window, keys);
  }

  /**
   * Points the newsletter's hidden node at the page: the recorded node, else
   * the site root's child named after the newsletter, which a pick that could
   * not record its node left, else a node created under the site's root
   *
   * @return the node's id
   */
  public long pointNode(long nodeId, String siteName, long newsletterId, String label, PageKey pageKey) throws ObjectNotFoundException,
                                                                                                      IllegalAccessException {
    String superUser = userAcl.getSuperUser();
    if (nodeId > 0 && navigationService.getNodeById(nodeId) != null) {
      updateNode(nodeId, label, pageKey, superUser);
      return nodeId;
    }
    NodeContext<NodeContext<Object>> root = navigationService.loadNode(SiteKey.portal(siteName));
    NodeContext<NodeContext<Object>> namedNode = root.get(NAME_PREFIX + newsletterId);
    if (namedNode != null) {
      long namedNodeId = Long.parseLong(namedNode.getId());
      updateNode(namedNodeId, label, pageKey, superUser);
      return namedNodeId;
    }
    NavigationCreateModel model = new NavigationCreateModel();
    model.setParentNodeId(Long.parseLong(root.getId()));
    model.setNodeId(NAME_PREFIX + newsletterId);
    model.setNodeLabel(label);
    model.setPageRef(pageKey.format());
    model.setVisible(false);
    NodeData node = navigationLayoutService.createNode(model, superUser);
    return Long.parseLong(node.getId());
  }

  /**
   * Deletes a page of the module's site, read once. One that is no longer
   * stored, as a page left by an interrupted template pick may be, is nothing
   * to delete: the portal's removal by key fails on a page it does not find.
   * The page read is removed as read, which the portal takes as done once
   * another deletion of that page is committed; two deletions of one page
   * running at once, the Sweep's and a pick's, can still fail one of them,
   * which its caller logs.
   *
   * @return whether the page was stored when read, and is removed
   */
  public boolean deletePage(PageKey pageKey) {
    Page page = layoutService.getPage(pageKey);
    if (page == null) {
      return false;
    }
    layoutService.remove(page);
    return true;
  }

  /**
   * @param  siteName the module's site
   * @return          the keys of its pages, the managers' drafts included
   */
  public List<PageKey> getPages(String siteName) {
    return layoutService.findPages(SiteKey.portal(siteName)).stream().map(PageContext::getKey).toList();
  }

  /**
   * @param  nodeId   the newsletter's node
   * @param  livePage the newsletter's live page
   * @param  username a manager
   * @return          the draft of the page that manager edits, null when
   *                  they edit none: the one their co-editing revision on the
   *                  node names, under layout's draft names for them and for
   *                  this page only, never a page a request names
   */
  public PageKey getDraftPage(long nodeId, PageKey livePage, String username) {
    PageKey draftPage = layoutDraftService.getDraftPageKey(nodeId, username);
    return draftPage != null && draftPage.equals(LayoutDraftService.draftPageKey(livePage, username)) ? draftPage : null;
  }

  /**
   * Reads a manager's draft of the live page once, as stored, never from a
   * request: its tree, and each stored window with the preferences it holds
   * at that read. The owner of a draft writes it at any time: what a Save
   * checks and what it publishes are this one read.
   *
   * @param  livePage  the newsletter's live page, the settings of the
   *                     draft's windows being recorded under it
   * @param  draftPage the manager's draft of it
   * @param  username  the manager
   * @return           the draft as read, null when it is not stored
   */
  public NewsletterDraftPage readDraft(PageKey livePage, PageKey draftPage, String username) {
    return readPage(livePage, draftPage, true, username);
  }

  /**
   * Reads a newsletter's live page once, as stored: its tree, and each window
   * with its preferences
   *
   * @param  livePage the newsletter's live page
   * @param  username the user its windows are read as
   * @return          the page as read, null when it is not stored
   */
  public NewsletterDraftPage readLivePage(PageKey livePage, String username) {
    return readPage(livePage, livePage, false, username);
  }

  private NewsletterDraftPage readPage(PageKey livePage, PageKey pageKey, boolean draft, String username) {
    Page page = pageLayoutService.getPageLayout(pageKey);
    if (page == null) {
      return null;
    }
    List<Application> stored = new ArrayList<>();
    collectWindows(page.getChildren(), stored);
    // A window with no storage id is not stored: nobody writes its preferences
    List<Application> applications = stored.stream().filter(window -> window.getStorageId() != null).toList();
    List<ApplicationSettingsContext> windows = applications.stream()
                                                           .map(window -> applicationSettingsService.newContext(window,
                                                                                                                pageKey,
                                                                                                                pageKey.getSite(),
                                                                                                                pageKey.getSite(),
                                                                                                                livePage.format(),
                                                                                                                draft,
                                                                                                                username))
                                                           .toList();
    return new NewsletterDraftPage(page, applications, windows);
  }

  /**
   * Publishes a draft into the live page in place, as the manager, as it was
   * read: each stored window carries the preferences of its context, the
   * ones the Save checked and the settings it gave, and layout publishes a
   * window that carries its preferences with them, where it would read
   * again the stored ones of a window named by its id only. A window is
   * published with one value per preference, none read-only, as layout's
   * own preference writers store them: a preference stored with several
   * values keeps its first. Layout admits the windows as the publisher's own
   * draft's. It needs the module's marker, the only moment a live page is
   * written.
   *
   * @param livePage the newsletter's live page
   * @param draft    the manager's draft of it, as read
   * @param username the manager
   */
  public void publishDraft(PageKey livePage, NewsletterDraftPage draft, String username) throws ObjectNotFoundException,
                                                                                         IllegalAccessException {
    for (int i = 0; i < draft.applications().size(); i++) {
      ApplicationSettingsContext window = draft.windows().get(i);
      Portlet preferences = new Portlet();
      if (window.getPreferences() != null) {
        window.getPreferences().forEach(preferences::setValue);
      }
      draft.applications().get(i).setState(new TransientApplicationState(window.getContentId(), preferences));
    }
    pageLayoutService.updatePageLayout(livePage.format(), draft.page(), true, username);
  }

  private void updateNode(long nodeId, String label, PageKey pageKey, String superUser) throws ObjectNotFoundException,
                                                                                         IllegalAccessException {
    NavigationUpdateModel model = new NavigationUpdateModel();
    model.setNodeLabel(label);
    model.setPageRef(pageKey.format());
    model.setVisible(false);
    navigationLayoutService.updateNode(nodeId, model, superUser);
  }

  private List<ApplicationSettingsContext> getWindows(PageKey pageKey, String pageReference, boolean draft, String username) {
    Page page = layoutService.getPage(pageKey);
    if (page == null) {
      return List.of();
    }
    List<Application> windows = new ArrayList<>();
    collectWindows(page.getChildren(), windows);
    return windows.stream()
                  .map(window -> applicationSettingsService.newContext(window,
                                                                       pageKey,
                                                                       pageKey.getSite(),
                                                                       pageKey.getSite(),
                                                                       pageReference,
                                                                       draft,
                                                                       username))
                  .toList();
  }

  private void collectWindows(List<ModelObject> children, List<Application> windows) {
    if (children == null) {
      return;
    }
    for (ModelObject child : children) {
      if (child instanceof Application window) {
        windows.add(window);
      } else if (child instanceof Container container) {
        collectWindows(container.getChildren(), windows);
      }
    }
  }

}
