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
import io.meeds.content.newsletter.model.NewsletterDesignOpening;
import io.meeds.content.newsletter.model.NewsletterDetails;
import io.meeds.content.newsletter.rest.model.NewsletterDesignLockRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterDesignOpenRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterDesignOpeningRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterDesignSaveRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterRestEntity;
import io.meeds.content.newsletter.rest.util.NewsletterRestEntityBuilder;
import io.meeds.content.newsletter.service.NewsletterBuilderService;
import io.meeds.content.newsletter.service.NewsletterDesignConflictException;
import io.meeds.content.newsletter.service.NewsletterDesignLockedException;
import io.meeds.content.newsletter.service.NewsletterRendererNotReadyException;
import io.meeds.content.newsletter.service.NewsletterService;

/**
 * Each answer of the page builder's endpoints on a newsletter's design: its
 * status, its body and its cache header.
 */
@ExtendWith(MockitoExtension.class)
class NewsletterDesignRestTest {

  private static final String      USERNAME = "mary";

  private static final String      NO_STORE = "no-store, private";

  @Mock
  private NewsletterBuilderService newsletterBuilderService;

  @Mock
  private NewsletterService        newsletterService;

  @Mock
  private NewsletterRestEntityBuilder newsletterRestEntityBuilder;

  @InjectMocks
  private NewsletterDesignRest     newsletterDesignRest;

  private MockedStatic<RestUtils>  restUtils;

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
  void testAnOpeningAnswersItsIdTheNodeAndTheDraftNode() throws Exception {
    when(newsletterBuilderService.openDesign(3L, null, USERNAME)).thenReturn(new NewsletterDesignOpening("opening-a", 77L, 88L));

    ResponseEntity<Object> answer = newsletterDesignRest.openDesign(3L, new NewsletterDesignOpenRestEntity(null));

    assertEquals(HttpStatus.OK, answer.getStatusCode());
    assertEquals(new NewsletterDesignOpeningRestEntity("opening-a", 77L, 88L), answer.getBody());
    assertEquals(NO_STORE, answer.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
  }

  /** The take-over is confirmed by the request alone: a request with no body confirms none */
  @Test
  void testAnOpeningSaysWhetherItsRequestConfirmedTheTakeOver() throws Exception {
    when(newsletterBuilderService.openDesign(3L, "theirs", USERNAME)).thenReturn(new NewsletterDesignOpening("opening-a", 77L, 88L));
    when(newsletterBuilderService.openDesign(3L, null, USERNAME)).thenReturn(new NewsletterDesignOpening("opening-b", 77L, 89L));

    assertEquals(new NewsletterDesignOpeningRestEntity("opening-a", 77L, 88L),
                 newsletterDesignRest.openDesign(3L, new NewsletterDesignOpenRestEntity("theirs")).getBody());
    assertEquals(new NewsletterDesignOpeningRestEntity("opening-b", 77L, 89L), newsletterDesignRest.openDesign(3L, null).getBody());
    verify(newsletterBuilderService).openDesign(3L, "theirs", USERNAME);
  }

  /**
   * Another manager's lock answers who holds it and under which opening, so
   * that the take-over can be confirmed for that opening alone
   */
  @Test
  void testAnOpeningRefusedByAnotherManagersLockNamesThem() throws Exception {
    doThrow(new NewsletterDesignLockedException("being edited", "John Doe", "theirs")).when(newsletterBuilderService)
                                                                             .openDesign(3L, null, USERNAME);

    ResponseEntity<Object> answer = newsletterDesignRest.openDesign(3L, new NewsletterDesignOpenRestEntity(null));

    assertEquals(HttpStatus.CONFLICT, answer.getStatusCode());
    assertEquals(new NewsletterDesignLockRestEntity("John Doe", "theirs"), answer.getBody());
    assertEquals(NO_STORE, answer.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
  }

  @Test
  void testEachRefusalOfAnOpeningAnswersItsStatusWithNoBody() throws Exception {
    assertOpeningRefused(new ObjectNotFoundException("not managed"), HttpStatus.NOT_FOUND);
    assertOpeningRefused(new IllegalAccessException("unreadable"), HttpStatus.FORBIDDEN);
    assertOpeningRefused(new NewsletterDesignConflictException("being published"), HttpStatus.CONFLICT);
    assertOpeningRefused(new NewsletterRendererNotReadyException("not ready"), HttpStatus.SERVICE_UNAVAILABLE);
  }

  @Test
  void testASaveAnswersTheNewsletter() throws Exception {
    NewsletterDetails details = new NewsletterDetails(null, List.of(), List.of());
    NewsletterRestEntity entity = new NewsletterRestEntity();
    when(newsletterService.getNewsletter(3L, USERNAME)).thenReturn(details);
    when(newsletterRestEntityBuilder.toRestEntity(details)).thenReturn(entity);

    ResponseEntity<Object> answer = newsletterDesignRest.saveDesign(3L, new NewsletterDesignSaveRestEntity("opening-a"));

    assertEquals(HttpStatus.OK, answer.getStatusCode());
    assertSame(entity, answer.getBody());
    assertEquals(NO_STORE, answer.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
    verify(newsletterBuilderService).saveDesign(3L, "opening-a", USERNAME);
  }

  @Test
  void testEachRefusalOfASaveAnswersItsStatus() throws Exception {
    assertSaveRefused(new ObjectNotFoundException("not managed"), HttpStatus.NOT_FOUND, null);
    assertSaveRefused(new IllegalAccessException("not allowed"), HttpStatus.FORBIDDEN, null);
    assertSaveRefused(new NewsletterDesignConflictException("taken over"), HttpStatus.CONFLICT, null);
    assertSaveRefused(new NewsletterDesignLockedException("being edited", "John Doe", "theirs"), HttpStatus.CONFLICT, null);
    assertSaveRefused(new NewsletterRendererNotReadyException("not ready"), HttpStatus.SERVICE_UNAVAILABLE, null);
    assertSaveRefused(new IllegalArgumentException(NewsletterMessages.INVALID_DESIGN), HttpStatus.BAD_REQUEST, NewsletterMessages.INVALID_DESIGN);
    verify(newsletterService, never()).getNewsletter(anyLong(), anyString());
  }

  @Test
  void testAnotherAddOnsRefusalIsNoMessageCodeOfTheSavesAnswer() throws Exception {
    IllegalArgumentException refusal = new IllegalArgumentException("a window id the page does not hold");
    doThrow(refusal).when(newsletterBuilderService).saveDesign(3L, "opening-a", USERNAME);

    assertSame(refusal,
               assertThrows(IllegalArgumentException.class,
                            () -> newsletterDesignRest.saveDesign(3L, new NewsletterDesignSaveRestEntity("opening-a"))));
  }

  @Test
  void testTheSaveIsServedToUsers() throws Exception {
    assertArrayEquals(new String[] { "users" },
                      NewsletterDesignRest.class.getMethod("saveDesign", long.class, NewsletterDesignSaveRestEntity.class)
                                                .getAnnotation(Secured.class)
                                                .value());
  }

  @Test
  void testTheOpeningIsServedToUsersWhereTheLayoutAddOnRuns() throws Exception {
    assertArrayEquals(new String[] { "layout" }, NewsletterDesignRest.class.getAnnotation(Profile.class).value());
    assertArrayEquals(new String[] { "users" },
                      NewsletterDesignRest.class.getMethod("openDesign", long.class, NewsletterDesignOpenRestEntity.class)
                                                .getAnnotation(Secured.class)
                                                .value());
  }

  private void assertSaveRefused(Exception refusal, HttpStatus status, String body) throws Exception {
    doThrow(refusal).when(newsletterBuilderService).saveDesign(3L, "opening-a", USERNAME);
    ResponseEntity<Object> answer = newsletterDesignRest.saveDesign(3L, new NewsletterDesignSaveRestEntity("opening-a"));
    assertEquals(status, answer.getStatusCode(), refusal.getClass().getSimpleName());
    assertEquals(body, answer.getBody());
    assertEquals(NO_STORE, answer.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
  }

  private void assertOpeningRefused(Exception refusal, HttpStatus status) throws Exception {
    doThrow(refusal).when(newsletterBuilderService).openDesign(3L, null, USERNAME);
    ResponseEntity<Object> answer = newsletterDesignRest.openDesign(3L, new NewsletterDesignOpenRestEntity(null));
    assertEquals(status, answer.getStatusCode(), refusal.getClass().getSimpleName());
    assertNull(answer.getBody());
    assertEquals(NO_STORE, answer.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
  }

}
