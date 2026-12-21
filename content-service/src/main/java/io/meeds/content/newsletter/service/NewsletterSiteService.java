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

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import io.meeds.content.newsletter.dao.NewsletterSiteDAO;
import io.meeds.content.newsletter.entity.NewsletterSiteEntity;

/**
 * The module's site, known by its row, never by its name: it holds every
 * newsletter's pages.
 */
// A bean of this add-on's context alone: a @Service is exported to the other add-ons
@SuppressWarnings("java:S5673")
@Component
public class NewsletterSiteService {

  /** How many creations are tried before the site is reported missing */
  static final int             MAX_ATTEMPTS      = 3;

  private static final Log     LOG               = ExoLogger.getLogger(NewsletterSiteService.class);

  /** The names the module's site can take: no other is read from the row */
  private static final Pattern SITE_NAME_PATTERN = Pattern.compile(NewsletterSiteWriter.BASE_SITE_NAME + "(-\\d+)?");

  /**
   * The stored sites another owner holds under a name the module's site could
   * have taken, each by its id: the module takes a free name only, so the row
   * is not read again at each page check of such a site. A site of another id
   * under that name, stored since the first one was deleted, is read again.
   */
  final Map<String, Long>      otherSites = new ConcurrentHashMap<>();

  @Autowired
  private NewsletterSiteDAO    newsletterSiteDAO;

  @Autowired
  private NewsletterSiteWriter newsletterSiteWriter;

  @Autowired
  private NewsletterSiteLayout newsletterSiteLayout;

  /** Read once found: the row never changes once inserted */
  private volatile String      siteName;

  /**
   * @return the module's site name, null before the site exists
   */
  public String getSiteName() {
    if (siteName == null) {
      siteName = newsletterSiteDAO.findById(NewsletterSiteEntity.SITE_ROW_ID).map(NewsletterSiteEntity::getName).orElse(null);
    }
    return siteName;
  }

  /**
   * Called by every page check of the platform: the row is read only for a
   * portal site whose name the module's site can take, until it is found,
   * and not at each check of such a site another owner holds.
   *
   * @param  siteType a site's type
   * @param  name     its name
   * @return          whether it is the module's site
   */
  public boolean isModuleSite(String siteType, String name) {
    if (!PortalConfig.PORTAL_TYPE.equals(siteType) || name == null) {
      return false;
    }
    String knownName = siteName;
    if (knownName != null) {
      return knownName.equals(name);
    } else if (!SITE_NAME_PATTERN.matcher(name).matches()) {
      return false;
    }
    // The site is read before the row, from portal's cache: the module's site
    // and its row are committed together, so a site stored while no row exists
    // is another owner's, and stays so as long as it is that same site
    long storedSiteId = newsletterSiteLayout.getStoredSiteId(name);
    if (storedSiteId > 0 && Long.valueOf(storedSiteId).equals(otherSites.get(name))) {
      return false;
    }
    String moduleSiteName = getSiteName();
    if (moduleSiteName == null && storedSiteId > 0) {
      otherSites.put(name, storedSiteId);
    }
    return name.equals(moduleSiteName);
  }

  /**
   * Called outside any transaction, each creation running in its own: after a
   * failure the stored row is used, else the next free name
   *
   * @return                       the module's site name
   * @throws IllegalStateException when no creation succeeded
   */
  public String getOrCreateSite() {
    String name = getSiteName();
    if (name != null) {
      return name;
    }
    RuntimeException failure = null;
    for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
      try {
        siteName = newsletterSiteWriter.createSite();
        return siteName;
      } catch (RuntimeException e) {
        LOG.debug("Attempt {} to create the newsletters' site failed", attempt, e);
        failure = e;
      }
    }
    throw new IllegalStateException("The newsletters' site could not be created", failure);
  }

}
