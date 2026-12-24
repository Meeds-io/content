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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.io.ByteArrayInputStream;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.annotation.Secured;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.file.model.FileItem;

import io.meeds.content.newsletter.rest.model.NewsletterTestRestEntity;
import io.meeds.content.newsletter.service.NewsletterCampaignService;
import io.meeds.content.newsletter.service.NewsletterDesignConflictException;
import io.meeds.content.newsletter.service.NewsletterPictureService;

@ExtendWith(MockitoExtension.class)
class NewsletterCampaignRestTest {

  private static final String       BODY = "{\"requestId\":\"click-1\",\"emailAddresses\":[\"a@example.com\"]}";

  @Mock
  private NewsletterCampaignService newsletterCampaignService;

  @Mock
  private NewsletterPictureService  newsletterPictureService;

  @InjectMocks
  private NewsletterCampaignRest    rest;

  private MockMvc                   mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.standaloneSetup(rest).build();
  }

  @Test
  void testATestIsAcceptedAndNeverStoredByACache() throws Exception {
    MockHttpServletResponse response = send();

    assertEquals(202, response.getStatus());
    assertEquals("no-store, private", response.getHeader("Cache-Control"));
    verify(newsletterCampaignService).sendTest(org.mockito.ArgumentMatchers.eq(3L),
                                               org.mockito.ArgumentMatchers.eq("click-1"),
                                               org.mockito.ArgumentMatchers.eq(List.of("a@example.com")),
                                               any());
  }

  @Test
  void testEachRefusalHasItsStatusAndItsCode() throws Exception {
    assertRefused(new IllegalArgumentException("newsletter.test.noAddress"), 400, "newsletter.test.noAddress");
    assertRefused(new NewsletterDesignConflictException("editor gone"), 409, "newsletter.test.saveFirst");
    assertRefused(new ObjectNotFoundException("hidden"), 404, "");
  }

  @Test
  void testAPictureIsServedWithItsTypeForItsReaderOnly() throws Exception {
    when(newsletterPictureService.getPicture("a.b")).thenReturn(new FileItem(9L, "p", "image/png", "newsletter", 2, null, "", false, new ByteArrayInputStream(new byte[] { 1, 2 })));

    MockHttpServletResponse response = mockMvc.perform(get("/newsletters/p/a.b")).andReturn().getResponse();

    assertEquals(200, response.getStatus());
    assertEquals("image/png", response.getContentType());
    assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
    assertEquals("max-age=604800, private", response.getHeader("Cache-Control"));
    assertArrayEquals(new byte[] { 1, 2 }, response.getContentAsByteArray());

    when(newsletterPictureService.getPicture("bad")).thenThrow(new ObjectNotFoundException("none"));
    assertEquals(404, mockMvc.perform(get("/newsletters/p/bad")).andReturn().getResponse().getStatus());
  }

  /** A mail reader has no session; a test needs one */
  @Test
  void testATestIsDeclaredForSignedInUsersAndThePictureForAnyone() throws Exception {
    assertNull(NewsletterCampaignRest.class.getMethod("getPicture", String.class).getAnnotation(Secured.class));
    assertArrayEquals(new String[] { "users" },
                      NewsletterCampaignRest.class.getMethod("sendTest", long.class, NewsletterTestRestEntity.class).getAnnotation(Secured.class).value());
  }

  private void assertRefused(Exception refusal, int status, String body) throws Exception {
    doThrow(refusal).when(newsletterCampaignService).sendTest(anyLong(), anyString(), any(), any());
    MockHttpServletResponse response = send();
    assertEquals(status, response.getStatus());
    assertEquals(body, response.getContentAsString());
    assertTrue(response.getHeader("Cache-Control").contains("no-store"));
  }

  private MockHttpServletResponse send() throws Exception {
    return mockMvc.perform(post("/newsletters/3/test").contentType(MediaType.APPLICATION_JSON).content(BODY)).andReturn().getResponse();
  }

}
