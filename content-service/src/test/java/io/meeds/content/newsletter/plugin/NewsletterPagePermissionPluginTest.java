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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.IdentityConstants;

import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.service.NewsletterDesignService;
import io.meeds.content.newsletter.service.NewsletterPageMarker;
import io.meeds.content.newsletter.service.NewsletterService;
import io.meeds.content.newsletter.service.NewsletterSiteService;

import jakarta.annotation.PostConstruct;

@ExtendWith(MockitoExtension.class)
class NewsletterPagePermissionPluginTest {

  private static final String            SITE      = "newsletters";

  private static final String            LIVE_PAGE = "nl3_6f1c";

  private final Identity                 manager   = new Identity("bob");

  private final Identity                 other     = new Identity("ob");

  private final Identity                 visitor   = new Identity(IdentityConstants.ANONIM);

  @Mock
  private UserACL                        userAcl;

  @Mock
  private NewsletterSiteService          newsletterSiteService;

  @Mock
  private NewsletterService              newsletterService;

  @Mock
  private NewsletterDesignService        newsletterDesignService;

  @Spy
  private NewsletterPageMarker           newsletterPageMarker = new NewsletterPageMarker();

  @InjectMocks
  private NewsletterPagePermissionPlugin plugin;

  @BeforeEach
  void setUp() {
    lenient().when(userAcl.isAnonymousUser(visitor)).thenReturn(true);
    lenient().when(newsletterDesignService.getDesign(3L)).thenReturn(new NewsletterDesign(3L, LIVE_PAGE, 7L, 1L, 0, 0L, (Instant) null, null, 0));
  }

  @Test
  void testRegistersItselfInUserAclAtItsStart() throws Exception {
    plugin.init();

    verify(userAcl).addPagePermissionPlugin(plugin);
    assertTrue(NewsletterPagePermissionPlugin.class.getMethod("init").isAnnotationPresent(PostConstruct.class),
               "the registration is the framework's call: kills the mutant removing @PostConstruct");
  }

  @Test
  void testClaimsTheModulesSiteOnly() {
    when(newsletterSiteService.isModuleSite("portal", SITE)).thenReturn(true);

    assertTrue(plugin.isClaimed("portal", SITE));
    assertFalse(plugin.isClaimed("portal", "dw"));
  }

  @Test
  void testNewslettersPagesAreViewedAndEditedByItsManagers() {
    when(newsletterService.canManage(3L, "bob")).thenReturn(true);

    for (String page : new String[] { LIVE_PAGE, "nl3_pending", "nl3_retired", "nl3" }) {
      assertTrue(plugin.hasAccessPermission(key(page), manager), page);
      assertTrue(plugin.hasEditPermission(key(page), manager), page);
      assertFalse(plugin.hasAccessPermission(key(page), other), page);
      assertFalse(plugin.hasEditPermission(key(page), other), page);
    }
  }

  @Test
  void testAVisitorAndAPageNamedAfterNoNewsletterAreRefusedWithoutAsking() {
    assertFalse(plugin.hasAccessPermission(key(LIVE_PAGE), visitor));
    assertFalse(plugin.hasAccessPermission(key(LIVE_PAGE), null));
    for (String page : new String[] { "home", "nl", "nl_3", "nlx3_a", "nl-3_a", "news3_a" }) {
      assertFalse(plugin.hasAccessPermission(key(page), manager), page);
      assertFalse(plugin.hasEditPermission(key(page), manager), page);
      assertFalse(plugin.hasWritePermission(key(page), manager), page);
    }
    verify(newsletterService, never()).canManage(anyLong(), anyString());
  }

  @Test
  void testADraftIsItsOwnersAloneWhileTheyManageTheNewsletter() {
    when(newsletterService.canManage(3L, "bob")).thenReturn(true);
    lenient().when(newsletterService.canManage(3L, "ob")).thenReturn(true);
    PageKey draft = key(LIVE_PAGE + "_draft_bob");

    assertTrue(plugin.hasAccessPermission(draft, manager));
    assertTrue(plugin.hasEditPermission(draft, manager));
    assertTrue(plugin.hasWritePermission(draft, manager));
    assertFalse(plugin.hasAccessPermission(draft, other), "a manager whose name ends the owner's");
    assertFalse(plugin.hasWritePermission(draft, other));
  }

  @Test
  void testADraftOfAnotherPageThanTheRecordedLiveOneIsNobodys() {
    lenient().when(newsletterService.canManage(3L, "bob")).thenReturn(true);

    assertFalse(plugin.hasAccessPermission(key("nl3_old_draft_bob"), manager));
    assertFalse(plugin.hasWritePermission(key("nl3_old_draft_bob"), manager));
  }

  @Test
  void testADraftsOwnerWhoNoLongerManagesTheNewsletterIsRefused() {
    when(newsletterService.canManage(3L, "bob")).thenReturn(false);

    assertFalse(plugin.hasAccessPermission(key(LIVE_PAGE + "_draft_bob"), manager));
    assertFalse(plugin.hasWritePermission(key(LIVE_PAGE + "_draft_bob"), manager));
  }

  @Test
  void testANewslettersPagesAreWrittenOnlyInsideItsMarker() throws Exception {
    assertFalse(plugin.hasWritePermission(key(LIVE_PAGE), manager));
    assertFalse(plugin.hasWritePermission(key("nl3_pending"), manager));

    assertTrue(newsletterPageMarker.runMarked(3L, () -> plugin.hasWritePermission(key(LIVE_PAGE), manager)));
    assertTrue(newsletterPageMarker.runMarked(3L, () -> plugin.hasWritePermission(key("nl3_pending"), visitor)));
    assertFalse(newsletterPageMarker.runMarked(4L, () -> plugin.hasWritePermission(key(LIVE_PAGE), manager)));
    assertThrows(IllegalAccessException.class, () -> newsletterPageMarker.runMarked(3L, () -> {
      throw new IllegalAccessException();
    }));
    assertFalse(plugin.hasWritePermission(key(LIVE_PAGE), manager));
    verify(newsletterService, never()).canManage(anyLong(), anyString());
  }

  /**
   * A live window's content, a pending or retired page's, and a page's whose
   * record is gone: written inside the marker of the newsletter the page's
   * name carries, by nobody outside it, a manager and an administrator
   * included; the plugin is asked for administrators too.
   */
  @Test
  void testALiveContentAndAnotherPagesContentAreWrittenOnlyInsideTheMarker() throws Exception {
    lenient().when(newsletterService.canManage(3L, "bob")).thenReturn(true);
    when(newsletterDesignService.isLiveSetting(3L, "notePage", "live")).thenReturn(true);

    assertFalse(plugin.hasContentEditPermission(key(LIVE_PAGE), "notePage", "live", manager));
    assertFalse(plugin.hasContentEditPermission(key("nl3_pending"), "notePage", "first", manager));
    assertFalse(plugin.hasContentEditPermission(key("nl9_gone"), "notePage", "first", manager));

    assertTrue(newsletterPageMarker.runMarked(3L, () -> plugin.hasContentEditPermission(key(LIVE_PAGE), "notePage", "live", manager)));
    assertTrue(newsletterPageMarker.runMarked(3L,
                                              () -> plugin.hasContentEditPermission(key("nl3_pending"), "notePage", "first", other)));
    assertFalse(newsletterPageMarker.runMarked(4L, () -> plugin.hasContentEditPermission(key(LIVE_PAGE), "notePage", "live", manager)));
    assertFalse(newsletterPageMarker.runMarked(4L,
                                               () -> plugin.hasContentEditPermission(key("nl3_pending"), "notePage", "first", manager)));
    assertFalse(plugin.hasContentEditPermission(key(LIVE_PAGE), "notePage", "live", manager));
  }

  /**
   * A setting recorded under the live page that no live window names is a
   * draft's own: the newsletter's managers write it, and no one else.
   */
  @Test
  void testAContentOfTheLivePageNoLiveWindowNamesIsItsManagers() {
    lenient().when(newsletterService.canManage(3L, "bob")).thenReturn(true);
    lenient().when(newsletterDesignService.isLiveSetting(3L, "notePage", "live")).thenReturn(true);

    assertTrue(plugin.hasContentEditPermission(key(LIVE_PAGE), "notePage", "draftCopy", manager));
    assertFalse(plugin.hasContentEditPermission(key(LIVE_PAGE), "notePage", "draftCopy", other));
    assertFalse(plugin.hasContentEditPermission(key(LIVE_PAGE), "notePage", "draftCopy", visitor));
    assertFalse(plugin.hasContentEditPermission(key(LIVE_PAGE), "notePage", "draftCopy", null));
    assertFalse(plugin.hasContentEditPermission(key(LIVE_PAGE), "notePage", "live", manager), "the same type's live setting");
    assertTrue(plugin.hasContentEditPermission(key(LIVE_PAGE), "imagePortlet", "live", manager),
               "a setting is told by its type and its name");
  }

  @Test
  void testAContentOfAPageNamedAfterNoNewsletterIsNobodys() throws Exception {
    assertFalse(plugin.hasContentEditPermission(key("home"), "notePage", "any", manager));
    assertFalse(newsletterPageMarker.runMarked(3L, () -> plugin.hasContentEditPermission(key("home"), "notePage", "any", manager)));
    verify(newsletterService, never()).canManage(anyLong(), anyString());
    verify(newsletterDesignService, never()).isLiveSetting(anyLong(), anyString(), anyString());
  }

  @Test
  void testTheIdAPageNameCarries() {
    assertEquals(3L, NewsletterPagePermissionPlugin.getNewsletterId("nl3_6f1c"));
    assertEquals(42L, NewsletterPagePermissionPlugin.getNewsletterId("nl42"));
    assertEquals(42L, NewsletterPagePermissionPlugin.getNewsletterId("nl42_a_draft_b"));
    assertEquals(0L, NewsletterPagePermissionPlugin.getNewsletterId("nl"));
    assertEquals(0L, NewsletterPagePermissionPlugin.getNewsletterId("nl_3"));
    assertEquals(0L, NewsletterPagePermissionPlugin.getNewsletterId("nl3a_b"));
    assertEquals(0L, NewsletterPagePermissionPlugin.getNewsletterId("nl1234567890123456789_a"));
    assertEquals(0L, NewsletterPagePermissionPlugin.getNewsletterId(null));
  }

  private PageKey key(String pageName) {
    return PageKey.parse("portal::" + SITE + "::" + pageName);
  }

}
