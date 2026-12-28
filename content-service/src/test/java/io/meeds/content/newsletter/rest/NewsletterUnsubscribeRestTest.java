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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import org.exoplatform.commons.exception.ObjectNotFoundException;

import io.meeds.content.newsletter.model.NewsletterUnsubscription;
import io.meeds.content.newsletter.service.NewsletterUnsubscribePage;
import io.meeds.content.newsletter.service.NewsletterUnsubscribeService;

@ExtendWith(MockitoExtension.class)
class NewsletterUnsubscribeRestTest {

  private static final NewsletterUnsubscription MARY = new NewsletterUnsubscription("Été", "mary");

  @Mock
  private NewsletterUnsubscribeService          newsletterUnsubscribeService;

  @Mock
  private NewsletterUnsubscribePage             newsletterUnsubscribePage;

  @InjectMocks
  private NewsletterUnsubscribeRest             rest;

  private MockMvc                               mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.standaloneSetup(rest).build();
  }

  @Test
  void testTheLinkOnlyAsksAndItsButtonUnsubscribes() throws Exception {
    when(newsletterUnsubscribeService.getUnsubscription("a.b")).thenReturn(MARY);
    when(newsletterUnsubscribePage.toConfirmation(MARY)).thenReturn("<p>Été ?</p>");
    assertPage(get("/newsletters/u/a.b"), 200, "<p>Été ?</p>");
    verify(newsletterUnsubscribeService, never()).unsubscribe(any());

    when(newsletterUnsubscribeService.unsubscribe("a.b")).thenReturn(MARY);
    when(newsletterUnsubscribePage.toDone(MARY)).thenReturn("<p>done</p>");
    assertPage(post("/newsletters/u/a.b"), 200, "<p>done</p>");
  }

  /** RFC 8058: a mail reader posts that one field, as a form */
  @Test
  void testAMailReaderUnsubscribesInOneClick() throws Exception {
    when(newsletterUnsubscribeService.unsubscribe("a.b")).thenReturn(MARY);
    when(newsletterUnsubscribePage.toDone(MARY)).thenReturn("<p>done</p>");

    assertPage(post("/newsletters/u/a.b").contentType(MediaType.APPLICATION_FORM_URLENCODED).content("List-Unsubscribe=One-Click"), 200, "<p>done</p>");
  }

  @Test
  void testARefusedLinkAndAFailureHaveTheirPage() throws Exception {
    when(newsletterUnsubscribePage.toNotFound()).thenReturn("<p>none</p>");
    when(newsletterUnsubscribePage.toFailure()).thenReturn("<p>later</p>");
    when(newsletterUnsubscribeService.getUnsubscription("bad")).thenThrow(new ObjectNotFoundException("none"));
    when(newsletterUnsubscribeService.unsubscribe("bad")).thenThrow(new ObjectNotFoundException("none"));
    when(newsletterUnsubscribeService.unsubscribe("a.b")).thenThrow(new IllegalStateException("lock"));

    assertPage(get("/newsletters/u/bad"), 404, "<p>none</p>");
    assertPage(post("/newsletters/u/bad"), 404, "<p>none</p>");
    assertPage(post("/newsletters/u/a.b"), 500, "<p>later</p>");
  }

  /** A mail reader has no session */
  @Test
  void testTheLinkOpensWithNoSignIn() throws Exception {
    assertNull(NewsletterUnsubscribeRest.class.getAnnotation(Secured.class));
    assertNull(NewsletterUnsubscribeRest.class.getMethod("getUnsubscription", String.class).getAnnotation(Secured.class));
    assertNull(NewsletterUnsubscribeRest.class.getMethod("unsubscribe", String.class).getAnnotation(Secured.class));
  }

  private void assertPage(MockHttpServletRequestBuilder request, int status, String page) throws Exception {
    MockHttpServletResponse response = mockMvc.perform(request).andReturn().getResponse();
    assertEquals(status, response.getStatus());
    assertEquals(page, response.getContentAsString());
    assertEquals("text/html;charset=UTF-8", response.getContentType());
    assertEquals("no-store, private", response.getHeader("Cache-Control"));
    assertEquals("no-referrer", response.getHeader("Referrer-Policy"));
    assertTrue(response.getHeader("Content-Security-Policy").contains("form-action 'self'"));
  }

}
