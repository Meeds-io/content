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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.exoplatform.commons.ObjectAlreadyExistsException;
import org.exoplatform.social.rest.api.RestUtils;

import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterMessages;
import io.meeds.content.newsletter.model.NewsletterSave;
import io.meeds.content.newsletter.rest.model.NewsletterSaveRestEntity;
import io.meeds.content.newsletter.rest.util.NewsletterRestEntityBuilder;
import io.meeds.content.newsletter.service.NewsletterService;

/**
 * The refusals the newsletters' REST maps that the service reaches only with
 * spaces, or with a name whose addresses are all taken: the service refuses,
 * and each answer's status, body and cache header are read.
 */
@ExtendWith(MockitoExtension.class)
class NewsletterRestRefusalTest {

  private static final String         USERNAME = "mary";

  private static final String         NO_STORE = "no-store, private";

  @Mock
  private NewsletterService           newsletterService;

  @Mock
  private NewsletterRestEntityBuilder newsletterRestEntityBuilder;

  @InjectMocks
  private NewsletterRest              newsletterRest;

  private MockedStatic<RestUtils>     restUtils;

  private final NewsletterSaveRestEntity entity = new NewsletterSaveRestEntity("Name", "Subject", NewsletterAudienceType.PUBLIC, List.of(), List.of(), null);

  private final NewsletterSave        save     = new NewsletterSave("Name", "Subject", NewsletterAudienceType.PUBLIC, List.of(), List.of());

  @BeforeEach
  void setUp() {
    restUtils = mockStatic(RestUtils.class);
    restUtils.when(RestUtils::getCurrentUser).thenReturn(USERNAME);
    when(newsletterRestEntityBuilder.toSave(entity)).thenReturn(save);
  }

  @AfterEach
  void tearDown() {
    restUtils.close();
  }

  @Test
  void testASaveOfAnAudienceTheUserMayNotSaveAnswers403() throws Exception {
    when(newsletterService.updateNewsletter(anyLong(), any(), anyString())).thenThrow(new IllegalAccessException("audience"));

    ResponseEntity<Object> answer = newsletterRest.updateNewsletter(3, entity);

    assertEquals(HttpStatus.FORBIDDEN, answer.getStatusCode());
    assertEquals(NO_STORE, answer.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
  }

  @Test
  void testASaveOfAValueThatIsNotAcceptedAnswers400WithItsCode() throws Exception {
    when(newsletterService.updateNewsletter(anyLong(), any(), anyString())).thenThrow(new IllegalArgumentException(NewsletterMessages.INVALID_NAME));

    ResponseEntity<Object> answer = newsletterRest.updateNewsletter(3, entity);

    assertEquals(HttpStatus.BAD_REQUEST, answer.getStatusCode());
    assertEquals(NewsletterMessages.INVALID_NAME, answer.getBody());
    assertEquals(NO_STORE, answer.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
  }

  @Test
  void testACreationLeftWithNoAddressAnswers409WithItsCode() throws Exception {
    when(newsletterService.createNewsletter(any(), anyString())).thenThrow(new ObjectAlreadyExistsException("Name"));

    ResponseEntity<Object> answer = newsletterRest.createNewsletter(entity);

    assertEquals(HttpStatus.CONFLICT, answer.getStatusCode());
    assertEquals(NewsletterMessages.ADDRESS_NOT_AVAILABLE, answer.getBody());
    assertEquals(NO_STORE, answer.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
  }

}
