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
package io.meeds.content.newsletter.plugin;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.container.xml.InitParams;
import org.exoplatform.container.xml.ValueParam;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.mop.page.PageContext;
import org.exoplatform.portal.mop.page.PageState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.MembershipEntry;

import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.service.NewsletterDesignService;
import io.meeds.content.newsletter.service.NewsletterPageMarker;
import io.meeds.content.newsletter.service.NewsletterService;
import io.meeds.content.newsletter.service.NewsletterSiteService;

/**
 * A newsletter's page as the template pick creates it (its access and edit
 * permissions the platform administrators'), checked by the real UserACL with
 * the module's plugin registered: in both page forms a manager who is no
 * administrator views and edits it and another space's administrator does
 * not; nobody writes it outside the module's marker; another site keeps its
 * expressions. Layout's page read (LayoutAclService#canViewPage) is the same
 * UserACL call.
 */
@ExtendWith(MockitoExtension.class)
class NewsletterPageAccessTest {

  private static final String            ADMINISTRATORS = "/platform/administrators";

  private final Identity                 manager        = new Identity("manager", List.of(new MembershipEntry("/spaces/team", "manager")));

  private final Identity                 otherAdmin     = new Identity("other", List.of(new MembershipEntry("/spaces/other", "manager")));

  private final Identity                 administrator  = new Identity("admin", List.of(new MembershipEntry(ADMINISTRATORS, "manager")));

  @Mock
  private NewsletterSiteService          newsletterSiteService;

  @Mock
  private NewsletterService              newsletterService;

  @Mock
  private NewsletterDesignService        newsletterDesignService;

  @Spy
  private NewsletterPageMarker           newsletterPageMarker = new NewsletterPageMarker();

  @Spy
  private UserACL                        userAcl              = newUserAcl();

  @InjectMocks
  private NewsletterPagePermissionPlugin plugin;

  @BeforeEach
  void setUp() {
    lenient().when(newsletterSiteService.isModuleSite("portal", "newsletters")).thenReturn(true);
    lenient().when(newsletterService.canManage(3L, "manager")).thenReturn(true);
    lenient().when(newsletterDesignService.getDesign(3L)).thenReturn(new NewsletterDesign(3L, "nl3_abc", 7L, 1L, 0, 0L, (Instant) null, null, 0));
    plugin.init();
  }

  @Test
  void testAManagerWhoIsNoAdministratorViewsAndEditsTheNewslettersPageInBothForms() {
    Page page = newsletterPage("nl3_abc");

    assertTrue(userAcl.hasAccessPermission(page, manager));
    assertTrue(userAcl.hasAccessPermission(pageContext(page), manager));
    assertTrue(userAcl.hasEditPermission(page, manager));
    assertTrue(userAcl.hasEditPermission(pageContext(page), manager));
    assertFalse(userAcl.hasAccessPermission(page, otherAdmin));
    assertFalse(userAcl.hasAccessPermission(pageContext(page), otherAdmin));
    assertTrue(userAcl.hasAccessPermission(page, administrator));
  }

  @Test
  void testNobodyWritesTheNewslettersPageOutsideTheModulesMarker() throws Exception {
    Page page = newsletterPage("nl3_abc");

    assertFalse(userAcl.hasWritePermission(page, manager));
    assertFalse(userAcl.hasWritePermission(page, administrator));
    assertTrue(newsletterPageMarker.runMarked(3L, () -> userAcl.hasWritePermission(page, manager)));
    assertTrue(newsletterPageMarker.runMarked(3L, () -> userAcl.hasWritePermission(page, administrator)));
    assertFalse(newsletterPageMarker.runMarked(3L, () -> userAcl.hasWritePermission(page, otherAdmin)));
  }

  @Test
  void testAnotherSiteKeepsItsExpressions() {
    when(newsletterSiteService.isModuleSite("portal", "dw")).thenReturn(false);
    Page page = new Page("portal", "dw", "nl3_abc");
    page.setAccessPermissions(new String[] { "*:/spaces/team" });
    page.setEditPermission("manager:/spaces/team");

    assertTrue(userAcl.hasAccessPermission(page, manager));
    assertTrue(userAcl.hasWritePermission(page, manager));
    assertFalse(userAcl.hasAccessPermission(page, otherAdmin));
  }

  private Page newsletterPage(String name) {
    Page page = new Page("portal", "newsletters", name);
    page.setAccessPermissions(new String[] { "*:" + ADMINISTRATORS });
    page.setEditPermission("*:" + ADMINISTRATORS);
    return page;
  }

  private PageContext pageContext(Page page) {
    return new PageContext(page.getPageKey(),
                           new PageState(page.getTitle(), null, false, null, List.of(page.getAccessPermissions()), page.getEditPermission()));
  }

  private static UserACL newUserAcl() {
    InitParams params = new InitParams();
    ValueParam groups = new ValueParam();
    groups.setName("portal.administrator.groups");
    groups.setValue(ADMINISTRATORS);
    params.addParameter(groups);
    ValueParam membershipType = new ValueParam();
    membershipType.setName("portal.administrator.mstype");
    membershipType.setValue("manager");
    params.addParameter(membershipType);
    return new UserACL(params);
  }

}
