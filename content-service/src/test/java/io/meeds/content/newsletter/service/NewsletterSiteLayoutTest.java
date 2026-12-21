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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.Container;
import org.exoplatform.portal.config.model.PageBody;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.navigation.NavigationContext;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.mop.service.NavigationService;

@ExtendWith(MockitoExtension.class)
class NewsletterSiteLayoutTest {

  @Mock
  private LayoutService        layoutService;

  @Mock
  private NavigationService    navigationService;

  @Mock
  private UserACL              userAcl;

  @InjectMocks
  private NewsletterSiteLayout newsletterSiteLayout;

  /**
   * The id of the site stored under a name, which tells that site from another
   * one stored under the same name later; 0 when none is stored.
   */
  @Test
  void testTheStoredSitesIdIsTheOneOfTheSiteUnderThatName() {
    when(layoutService.getPortalConfig(SiteKey.portal("newsletters"))).thenReturn(new PortalConfig("portal", "newsletters", "site_12"));
    when(layoutService.getPortalConfig(SiteKey.portal("newsletters-1"))).thenReturn(new PortalConfig("portal", "newsletters-1", "site_31"));

    assertEquals(12L, newsletterSiteLayout.getStoredSiteId("newsletters"));
    assertEquals(31L, newsletterSiteLayout.getStoredSiteId("newsletters-1"));
    assertEquals(0L, newsletterSiteLayout.getStoredSiteId("newsletters-2"));

    // Another site stored under the first name since: read again, not remembered
    when(layoutService.getPortalConfig(SiteKey.portal("newsletters"))).thenReturn(new PortalConfig("portal", "newsletters", "site_13"));

    assertEquals(13L, newsletterSiteLayout.getStoredSiteId("newsletters"));
  }

  @Test
  void testFirstFreeNameSkipsTheSitesThatExist() {
    when(layoutService.getPortalConfig(SiteKey.portal("newsletters"))).thenReturn(new PortalConfig("portal", "newsletters"));
    when(layoutService.getPortalConfig(SiteKey.portal("newsletters-1"))).thenReturn(new PortalConfig("portal", "newsletters-1"));

    assertEquals("newsletters-2", newsletterSiteLayout.getFirstFreeSiteName("newsletters"));
    assertEquals("free", newsletterSiteLayout.getFirstFreeSiteName("free"));
  }

  @Test
  void testSiteIsAHiddenPortalSiteNotRemovableOpenToSignedInUsersWithItsNavigation() {
    when(userAcl.getAdminGroups()).thenReturn("/platform/administrators");

    newsletterSiteLayout.createSite("newsletters");

    ArgumentCaptor<PortalConfig> created = ArgumentCaptor.forClass(PortalConfig.class);
    verify(layoutService).create(created.capture());
    PortalConfig site = created.getValue();
    assertEquals(PortalConfig.PORTAL_TYPE, site.getType());
    assertEquals("newsletters", site.getName());
    assertFalse(site.isDisplayed());
    assertFalse(site.isRemovable());
    assertArrayEquals(new String[] { "*:/platform/users", "*:/platform/externals" }, site.getAccessPermissions());
    assertEquals("*:/platform/administrators", site.getEditPermission());
    Container layout = site.getPortalLayout();
    assertEquals(1, layout.getChildren().size());
    assertInstanceOf(PageBody.class, layout.getChildren().get(0));
    ArgumentCaptor<NavigationContext> navigation = ArgumentCaptor.forClass(NavigationContext.class);
    verify(navigationService).saveNavigation(navigation.capture());
    assertEquals(SiteKey.portal("newsletters"), navigation.getValue().getKey());
  }

}
