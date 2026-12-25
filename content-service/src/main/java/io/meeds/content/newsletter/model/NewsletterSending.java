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
package io.meeds.content.newsletter.model;

import java.util.List;

import io.meeds.content.newsletter.constant.NewsletterAudienceKind;

/**
 * What one turn of a campaign's sending checks each delivery against
 *
 * @param audience    the audience the campaign was asked for
 * @param email       its email, each content link a placeholder
 * @param items       the contents it lists, with who may open them now
 * @param linkReaders who the title of each content link is for now
 * @param name        the newsletter's name
 * @param domain      the platform's address, with no trailing slash
 * @param pagePath    the path of its web page
 * @param secret      signs the addresses its email holds
 */
public record NewsletterSending(List<NewsletterAudience> audience,
                                NewsletterEmailContent email,
                                List<NewsletterCampaignItem> items,
                                List<NewsletterContentLinkReader> linkReaders,
                                String name,
                                String domain,
                                String pagePath,
                                String secret) {

  public String pageAddress() {
    return domain + pagePath;
  }

  public boolean isPublic() {
    return audience.stream().anyMatch(entry -> entry.kind() == NewsletterAudienceKind.PUBLIC);
  }

}
