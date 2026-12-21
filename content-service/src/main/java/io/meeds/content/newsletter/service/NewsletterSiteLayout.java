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

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.Container;
import org.exoplatform.portal.config.model.ModelObject;
import org.exoplatform.portal.config.model.PageBody;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.navigation.NavigationContext;
import org.exoplatform.portal.mop.navigation.NavigationState;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.mop.service.NavigationService;

/**
 * Creates the module's site through portal's own Services, as the system:
 * layout's Services create a site from a site template only, and as removable.
 */
@Component
public class NewsletterSiteLayout {

  static final String       SITE_LABEL        = "Newsletters";

  static final String[]     SITE_ACCESS       = { "*:/platform/users", "*:/platform/externals" };

  @Autowired
  private LayoutService     layoutService;

  @Autowired
  private NavigationService navigationService;

  @Autowired
  private UserACL           userAcl;

  /**
   * Read from portal's sites cache.
   *
   * @param  name a portal site's name
   * @return      the id of the site stored under that name, 0 when none is
   */
  public long getStoredSiteId(String name) {
    PortalConfig site = layoutService.getPortalConfig(SiteKey.portal(name));
    return site == null ? 0 : site.getId();
  }

  /**
   * @param  baseName the name the site takes when it is free
   * @return          the base name, else the first {@code <base>-<n>} no site
   *                  holds
   */
  public String getFirstFreeSiteName(String baseName) {
    String name = baseName;
    for (int rank = 1; layoutService.getPortalConfig(SiteKey.portal(name)) != null; rank++) {
      name = baseName + "-" + rank;
    }
    return name;
  }

  /**
   * Creates the module's site: a portal site, hidden, not removable, open to
   * signed-in users and edited by platform administrators, whose layout holds
   * the page body alone, with its navigation's root
   *
   * @param name the site's name
   */
  public void createSite(String name) {
    PortalConfig site = new PortalConfig(PortalConfig.PORTAL_TYPE, name);
    site.setLabel(SITE_LABEL);
    site.setDisplayed(false);
    site.setDisplayOrder(0);
    site.setRemovable(false);
    site.setAccessPermissions(SITE_ACCESS.clone());
    site.setEditPermission("*:" + userAcl.getAdminGroups());
    site.setPortalLayout(pageBodyLayout());
    layoutService.create(site);
    navigationService.saveNavigation(new NavigationContext(SiteKey.portal(name), new NavigationState(0)));
  }

  private Container pageBodyLayout() {
    Container layout = new Container();
    List<ModelObject> children = new ArrayList<>();
    children.add(new PageBody());
    layout.setChildren(new ArrayList<>(children));
    return layout;
  }

}
