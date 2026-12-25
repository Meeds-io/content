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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;

import org.exoplatform.container.PortalContainer;
import org.exoplatform.container.WebAppInitContext;

class NewsletterCampaignFilterPluginTest {

  private final NewsletterCampaignFilterPlugin plugin = new NewsletterCampaignFilterPlugin();

  @ParameterizedTest
  @ValueSource(strings = { "/", "/newsletter", "/newsletter/", "/newsletters/weekly", "/portal/newsletter/weekly", "/newsletter/weekly/latest",
    "/newsletter/weekly/2026-12-24/more", "/newsletter/../portal", "/newsletter/weekly//2026-12-24", "/newsletter/Weekly%2F..", "/newsletter/weekly;x/2026-12-24" })
  void testAnotherAddressIsLeftToThePlatform(String uri) {
    assertEquals(false, plugin.matches(new MockHttpServletRequest("GET", uri), new MockHttpServletResponse()));
  }

  @ParameterizedTest
  @CsvSource({ "/newsletter/weekly,weekly", "/newsletter/weekly/,weekly", "/newsletter/weekly/2026-12-24,weekly/2026-12-24",
    "/newsletter/weekly/2026-12-24-2/,weekly/2026-12-24-2" })
  void testACampaignsAddressIsForwardedToContent(String uri, String forwarded) throws Exception {
    assertEquals("/rest/newsletters/campaigns/open/" + forwarded, forward(uri));
  }

  @Test
  void testTheChainStopsThere() throws Exception {
    MockFilterChain chain = new MockFilterChain();
    forward("/newsletter/weekly", chain);
    assertNull(chain.getRequest());
  }

  private String forward(String uri) throws Exception {
    return forward(uri, new MockFilterChain());
  }

  private String forward(String uri, MockFilterChain chain) throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", uri);
    MockHttpServletResponse response = new MockHttpServletResponse();
    assertEquals(true, plugin.matches(request, response));
    WebAppInitContext portal = context("/portal");
    WebAppInitContext content = context("/content");
    PortalContainer container = mock(PortalContainer.class);
    when(container.getServletContexts()).thenReturn(Set.of(portal, content));
    try (MockedStatic<PortalContainer> containers = mockStatic(PortalContainer.class)) {
      containers.when(PortalContainer::getInstance).thenReturn(container);
      plugin.doFilter(request, response, chain);
    }
    return response.getForwardedUrl();
  }

  private static WebAppInitContext context(String path) {
    MockServletContext servletContext = new MockServletContext();
    servletContext.setContextPath(path);
    WebAppInitContext context = mock(WebAppInitContext.class);
    when(context.getServletContext()).thenReturn(servletContext);
    return context;
  }

}
