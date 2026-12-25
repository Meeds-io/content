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

import java.io.IOException;

import org.apache.commons.lang3.StringUtils;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.container.PortalContainer;
import org.exoplatform.container.WebAppInitContext;

import io.meeds.content.newsletter.util.NewsletterAddressUtils;
import io.meeds.web.security.plugin.RootWebappFilterPlugin;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * The short address of a campaign, the one its emails hold for ever:
 * /newsletter/{address}[/{date}]. The endpoint it is forwarded to picks the
 * site it opens in.
 */
@Service
@Profile("layout")
public class NewsletterCampaignFilterPlugin implements RootWebappFilterPlugin {

  private static final String CONTEXT_PATH = "/content";

  private static final String OPEN_PATH    = "/rest/newsletters/campaigns/open/";

  @Override
  public boolean matches(HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
    return getCampaignPath(httpRequest) != null;
  }

  @Override
  public void doFilter(HttpServletRequest httpRequest, HttpServletResponse httpResponse, FilterChain chain) throws IOException, ServletException {
    PortalContainer.getInstance()
                   .getServletContexts()
                   .stream()
                   .map(WebAppInitContext::getServletContext)
                   .filter(context -> CONTEXT_PATH.equals(context.getContextPath()))
                   .findFirst()
                   .orElseThrow()
                   .getRequestDispatcher(OPEN_PATH + getCampaignPath(httpRequest))
                   .forward(httpRequest, httpResponse);
  }

  /** What follows /newsletter/ when it is written as a campaign's address is, null otherwise */
  private static String getCampaignPath(HttpServletRequest httpRequest) {
    String uri = httpRequest.getRequestURI();
    if (!StringUtils.startsWith(uri, NewsletterAddressUtils.CAMPAIGNS_PATH)) {
      return null;
    }
    String path = StringUtils.removeEnd(uri.substring(NewsletterAddressUtils.CAMPAIGNS_PATH.length()), "/");
    String day = path.contains("/") ? StringUtils.substringAfter(path, "/") : null;
    return NewsletterAddressUtils.isCampaignPath(StringUtils.substringBefore(path, "/"), day) ? path : null;
  }

}
