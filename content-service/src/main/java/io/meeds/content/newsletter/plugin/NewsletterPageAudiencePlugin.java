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

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.portal.mop.page.PageKey;

import io.meeds.content.newsletter.service.NewsletterRecipientsService;
import io.meeds.layout.model.AudienceAccess;
import io.meeds.layout.plugin.PageAudiencePlugin;

/**
 * A newsletter's page shows its managers what its recipients get: layout's
 * page audience, answered by {@link NewsletterRecipientsService}.
 */
@Service
@Profile("layout")
public class NewsletterPageAudiencePlugin implements PageAudiencePlugin {

  @Autowired
  private NewsletterRecipientsService newsletterRecipientsService;

  @Override
  public AudienceAccess getAudienceAccess(PageKey pageKey, String username) {
    return newsletterRecipientsService.getPageAudienceAccess(pageKey, username);
  }

}
