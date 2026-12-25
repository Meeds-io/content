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
package io.meeds.content.newsletter.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.annotation.Secured;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import org.exoplatform.commons.exception.ObjectNotFoundException;

import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterCampaignReading;
import io.meeds.content.newsletter.service.NewsletterCampaignPageService;

@ExtendWith(MockitoExtension.class)
class NewsletterCampaignPageRestTest {

  private static final NewsletterCampaign FIRST  = campaign(1);

  private static final NewsletterCampaign SECOND = campaign(2);

  @Mock
  private NewsletterCampaignPageService   newsletterCampaignPageService;

  @InjectMocks
  private NewsletterCampaignPageRest      rest;

  private MockMvc                         mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.standaloneSetup(rest).build();
  }

  @Test
  void testACampaignIsReadWithTheOnesAroundItAndNeverStoredByACache() throws Exception {
    NewsletterCampaignReading reading = new NewsletterCampaignReading("Weekly", SECOND, "<p>x</p>", List.of(SECOND, FIRST));
    when(newsletterCampaignPageService.getCampaign(eq("weekly"), eq("2026-12-24-2"), any())).thenReturn(reading);
    when(newsletterCampaignPageService.getCampaign(eq("weekly"), isNull(), any())).thenReturn(reading);

    for (String path : List.of("/weekly/2026-12-24-2", "/weekly")) {
      MockHttpServletResponse response = read(path);
      assertEquals(200, response.getStatus());
      assertEquals("no-store, private", response.getHeader("Cache-Control"));
      String body = response.getContentAsString();
      assertTrue(body.contains("\"newsletterName\":\"Weekly\"") && body.contains("\"html\":\"<p>x</p>\""), body);
      assertTrue(body.contains("\"day\":\"2026-12-24-2\"") && body.contains("\"day\":\"2026-12-24\""), body);
    }
  }

  @Test
  void testAHiddenOrMissingCampaignIsNotFound() throws Exception {
    when(newsletterCampaignPageService.getCampaign(any(), any(), any())).thenThrow(new ObjectNotFoundException("hidden"));
    MockHttpServletResponse response = read("/weekly/2026-12-24");
    assertEquals(404, response.getStatus());
    assertEquals("", response.getContentAsString());
    assertEquals("no-store, private", response.getHeader("Cache-Control"));
  }

  @Test
  void testAnAddressOpensWhereTheServiceSays() throws Exception {
    when(newsletterCampaignPageService.getPageAddress(eq("weekly"), eq("2026-12-24"), any())).thenReturn("/portal/dw/newsletter/weekly/2026-12-24");
    when(newsletterCampaignPageService.getPageAddress(eq("weekly"), isNull(), any())).thenReturn("/portal/login?initialURI=%2Fportal");

    assertOpened("/weekly/2026-12-24", "/portal/dw/newsletter/weekly/2026-12-24");
    assertOpened("/weekly", "/portal/login?initialURI=%2Fportal");
  }

  @Test
  void testWhatIsNotACampaignsAddressLeadsNowhere() throws Exception {
    for (String path : List.of("/Weekly", "/weekly/latest", "/..a/2026-12-24")) {
      MockHttpServletResponse response = mockMvc.perform(get("/newsletters/campaigns/open" + path)).andReturn().getResponse();
      assertEquals(404, response.getStatus(), path);
      assertNull(response.getHeader("Location"));
    }
    verify(newsletterCampaignPageService, never()).getPageAddress(any(), any(), any());
  }

  /** A Public campaign is read with no sign-in: the service alone refuses */
  @Test
  void testNoEndpointAsksForASignIn() {
    assertNull(NewsletterCampaignPageRest.class.getAnnotation(Secured.class));
    assertTrue(Arrays.stream(NewsletterCampaignPageRest.class.getDeclaredMethods()).noneMatch(method -> method.isAnnotationPresent(Secured.class)));
  }

  private void assertOpened(String path, String address) throws Exception {
    MockHttpServletResponse response = mockMvc.perform(get("/newsletters/campaigns/open" + path)).andReturn().getResponse();
    assertEquals(302, response.getStatus());
    assertEquals(address, response.getHeader("Location"));
    assertEquals("no-store, private", response.getHeader("Cache-Control"));
  }

  private MockHttpServletResponse read(String path) throws Exception {
    return mockMvc.perform(get("/newsletters/campaigns/by-address" + path)).andReturn().getResponse();
  }

  private static NewsletterCampaign campaign(int suffix) {
    return new NewsletterCampaign(90L + suffix, 3, CampaignKind.CAMPAIGN, LocalDate.of(2026, 12, 24), suffix, "r", CampaignStatus.SENT, Instant.EPOCH, Instant.EPOCH);
  }

}
