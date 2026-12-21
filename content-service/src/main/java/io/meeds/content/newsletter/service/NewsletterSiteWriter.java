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

import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import io.meeds.common.ContainerTransactional;
import io.meeds.content.newsletter.dao.NewsletterSiteDAO;
import io.meeds.content.newsletter.entity.NewsletterSiteEntity;

/**
 * Creates the module's site in one transaction with the row naming it. It is a
 * bean of its own so that {@link NewsletterSiteService} runs a refused
 * creation again in a new transaction.
 */
@Component
public class NewsletterSiteWriter {

  static final String          BASE_SITE_NAME = "newsletters";

  @Autowired
  private NewsletterSiteDAO    newsletterSiteDAO;

  @Autowired
  private NewsletterSiteLayout newsletterSiteLayout;

  /**
   * @return the module's site name: the stored one, or the first free one,
   *         stored and created
   */
  @ContainerTransactional(atomic = true)
  public String createSite() {
    return createSiteInTransaction();
  }

  /**
   * The row is read first and inserted before the site: its fixed key refuses
   * a racer's row, and the sites' unique key a name another site took since
   * the read, either rolling the whole creation back.
   */
  String createSiteInTransaction() {
    Optional<NewsletterSiteEntity> stored = newsletterSiteDAO.findById(NewsletterSiteEntity.SITE_ROW_ID);
    if (stored.isPresent()) {
      return stored.get().getName();
    }
    String name = newsletterSiteLayout.getFirstFreeSiteName(BASE_SITE_NAME);
    newsletterSiteDAO.saveAndFlush(new NewsletterSiteEntity(NewsletterSiteEntity.SITE_ROW_ID, name));
    newsletterSiteLayout.createSite(name);
    return name;
  }

}
