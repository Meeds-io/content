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
package io.meeds.content.block.listener;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.services.listener.Event;
import org.exoplatform.services.listener.Listener;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import io.meeds.content.block.service.ContentBlockSiteService;

import jakarta.annotation.PostConstruct;

/**
 * Keeps the properties a site has from the blocks of its layout in step with it
 * once it changed, such as the Language Switcher's languages or the Cookie
 * Consent's rules: those of the blocks the published layout holds, none once
 * they are removed. Synchronous, so that the next page of the site already
 * follows them.
 */
@Component
public class SitePropertiesListener extends Listener<String, SiteKey> {

  /** Broadcast by layout's SiteLayoutService once a draft is published over a site */
  public static final String       SITE_PUBLISHED_EVENT = "layout.site.published";

  /**
   * Broadcast by layout's SiteLayoutService once a site's layout is saved
   * without a draft, or restored
   */
  public static final String       SITE_UPDATED_EVENT   = "layout.site.updated";

  private static final Log         LOG                  = ExoLogger.getLogger(SitePropertiesListener.class);

  @Autowired
  private ContentBlockSiteService contentBlockSiteService;

  @Autowired
  private ListenerService         listenerService;

  @PostConstruct
  public void init() {
    listenerService.addListener(SITE_PUBLISHED_EVENT, this);
    listenerService.addListener(SITE_UPDATED_EVENT, this);
  }

  @Override
  public void onEvent(Event<String, SiteKey> event) {
    try {
      contentBlockSiteService.updateSiteProperties(event.getData());
    } catch (RuntimeException e) {
      LOG.warn("The properties of site {} could not be updated after its layout changed", event.getData(), e);
    }
  }

}
