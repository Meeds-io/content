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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.social.rest.api.RestUtils;

import io.meeds.content.newsletter.constant.NewsletterMessages;
import io.meeds.content.newsletter.model.NewsletterDetails;
import io.meeds.content.newsletter.rest.model.NewsletterRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterTemplateRestEntity;
import io.meeds.content.newsletter.rest.util.NewsletterRestEntityBuilder;
import io.meeds.content.newsletter.service.NewsletterDesignConflictException;
import io.meeds.content.newsletter.service.NewsletterRendererNotReadyException;
import io.meeds.content.newsletter.service.NewsletterService;
import io.meeds.content.newsletter.service.NewsletterTemplateService;

/**
 * Each answer of the template pick: its status, its body and its cache header.
 */
@ExtendWith(MockitoExtension.class)
class NewsletterTemplateRestTest {

  private static final String                USERNAME = "mary";

  private static final String                NO_STORE = "no-store, private";

  private final NewsletterTemplateRestEntity template = new NewsletterTemplateRestEntity(5L, true);

  @Mock
  private NewsletterService                  newsletterService;

  @Mock
  private NewsletterTemplateService          newsletterTemplateService;

  @Mock
  private NewsletterRestEntityBuilder        newsletterRestEntityBuilder;

  @InjectMocks
  private NewsletterTemplateRest             newsletterTemplateRest;

  private MockedStatic<RestUtils>            restUtils;

  @BeforeEach
  void setUp() {
    restUtils = mockStatic(RestUtils.class);
    restUtils.when(RestUtils::getCurrentUser).thenReturn(USERNAME);
  }

  @AfterEach
  void tearDown() {
    restUtils.close();
  }

  @Test
  void testAPickAnswersTheNewsletterWithItsDesign() throws Exception {
    NewsletterDetails details = new NewsletterDetails(null, List.of(), List.of());
    NewsletterRestEntity entity = new NewsletterRestEntity();
    when(newsletterService.getNewsletter(3L, USERNAME)).thenReturn(details);
    when(newsletterRestEntityBuilder.toRestEntity(details)).thenReturn(entity);

    ResponseEntity<Object> answer = newsletterTemplateRest.pickTemplate(3L, template);

    assertEquals(HttpStatus.OK, answer.getStatusCode());
    assertSame(entity, answer.getBody());
    assertEquals(NO_STORE, answer.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
    verify(newsletterTemplateService).pickTemplate(3L, 5L, true, USERNAME);
  }

  /** The replacement is confirmed by the request alone, never assumed */
  @Test
  void testAPickSaysWhetherItsRequestConfirmedTheReplacement() throws Exception {
    newsletterTemplateRest.pickTemplate(3L, new NewsletterTemplateRestEntity(5L, false));

    verify(newsletterTemplateService).pickTemplate(3L, 5L, false, USERNAME);
  }

  @Test
  void testEachRefusalOfAPickAnswersItsStatus() throws Exception {
    assertRefusal(new ObjectNotFoundException("not managed"), HttpStatus.NOT_FOUND, null);
    assertRefusal(new IllegalAccessException("unreadable"), HttpStatus.FORBIDDEN, null);
    assertRefusal(new NewsletterDesignConflictException("changed"), HttpStatus.CONFLICT, null);
    assertRefusal(new NewsletterRendererNotReadyException("not ready"), HttpStatus.SERVICE_UNAVAILABLE, null);
    assertRefusal(new IllegalArgumentException(NewsletterMessages.INVALID_TEMPLATE),
                  HttpStatus.BAD_REQUEST,
                  NewsletterMessages.INVALID_TEMPLATE);
    verify(newsletterService, never()).getNewsletter(anyLong(), anyString());
  }

  @Test
  void testAnotherAddOnsRefusalIsNoMessageCodeOfTheAnswer() throws Exception {
    IllegalArgumentException refusal = new IllegalArgumentException("pageTemplate with designated Id is disabled");
    doThrow(refusal).when(newsletterTemplateService).pickTemplate(3L, 5L, true, USERNAME);

    assertSame(refusal, assertThrows(IllegalArgumentException.class, () -> newsletterTemplateRest.pickTemplate(3L, template)));
  }

  @Test
  void testThePickIsServedToUsersWhereTheLayoutAddOnRuns() throws Exception {
    assertArrayEquals(new String[] { "layout" }, NewsletterTemplateRest.class.getAnnotation(Profile.class).value());
    assertArrayEquals(new String[] { "users" },
                      NewsletterTemplateRest.class.getMethod("pickTemplate", long.class, NewsletterTemplateRestEntity.class)
                                                  .getAnnotation(Secured.class)
                                                  .value());
  }

  private void assertRefusal(Exception refusal, HttpStatus status, String body) throws Exception {
    doThrow(refusal).when(newsletterTemplateService).pickTemplate(3L, 5L, true, USERNAME);

    ResponseEntity<Object> answer = newsletterTemplateRest.pickTemplate(3L, template);

    assertEquals(status, answer.getStatusCode(), refusal.getClass().getSimpleName());
    assertEquals(body, answer.getBody());
    assertEquals(NO_STORE, answer.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
  }

}
