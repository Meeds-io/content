/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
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
package io.meeds.content.activitylist.rest;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.annotation.Secured;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import org.exoplatform.commons.exception.ObjectNotFoundException;

import io.meeds.content.activitylist.model.ActivityListItem;
import io.meeds.content.activitylist.model.ActivityListResult;
import io.meeds.content.activitylist.service.ActivityListWindowService;

class ActivityListRestTest {

  private static final String                       PATH     = "/activity-lists/7/items?pageRef=portal::dw::highlights&lang=fr";

  private ActivityListWindowService                 windowService;

  private ObjectProvider<ActivityListWindowService> provider;

  private MockMvc                                   mockMvc;

  @BeforeEach
  @SuppressWarnings("unchecked")
  void setUp() {
    windowService = mock(ActivityListWindowService.class);
    provider = mock(ObjectProvider.class);
    when(provider.getIfAvailable()).thenReturn(windowService);
    ActivityListRest rest = new ActivityListRest();
    ReflectionTestUtils.setField(rest, "activityListWindowService", provider);
    mockMvc = MockMvcBuilders.standaloneSetup(rest).build();
  }

  @Test
  void theItemsAreAnsweredPrivatelyAndRevalidated() throws Exception {
    ActivityListResult result = new ActivityListResult(List.of(new ActivityListItem("activity", "12", "12", "Photos from the Paris meetup",
                                                                                    "/portal/dw/activity?id=12", 42, 5)),
                                                       true,
                                                       false);
    when(windowService.getWindowItems("portal::dw::highlights", 7L, "john", Locale.forLanguageTag("fr"))).thenReturn(result);
    String eTag = mockMvc.perform(get(PATH).with(user("john")))
                         .andExpect(status().isOk())
                         .andExpect(header().string("Cache-Control", "no-cache, private"))
                         .andExpect(jsonPath("$.items[0].title").value("Photos from the Paris meetup"))
                         .andExpect(jsonPath("$.items[0].reactionsCount").value(42))
                         .andExpect(jsonPath("$.hasMore").value(true))
                         .andReturn()
                         .getResponse()
                         .getHeader("ETag");
    mockMvc.perform(get(PATH).with(user("john")).header("If-None-Match", eTag))
           .andExpect(status().isNotModified())
           .andExpect(header().string("Cache-Control", "no-cache, private"));
  }

  @Test
  void aPageOrWindowTheUserMayNotSeeIsNotFound() throws Exception {
    when(windowService.getWindowItems(anyString(), anyLong(), any(), any())).thenThrow(ObjectNotFoundException.class);
    mockMvc.perform(get(PATH).with(user("john")))
           .andExpect(status().isNotFound())
           .andExpect(header().string("Cache-Control", "no-cache, private"));
  }

  @Test
  void withoutThePageLayoutServiceNothingIsFound() throws Exception {
    when(provider.getIfAvailable()).thenReturn(null);
    mockMvc.perform(get(PATH).with(user("john"))).andExpect(status().isNotFound());
    verify(windowService, never()).getWindowItems(anyString(), anyLong(), any(), any());
  }

  @Test
  void onlySignedInUsersMayAsk() throws Exception {
    Secured secured = ActivityListRest.class.getMethod("getItems",
                                                        jakarta.servlet.http.HttpServletRequest.class,
                                                        org.springframework.web.context.request.WebRequest.class,
                                                        long.class,
                                                        String.class,
                                                        String.class)
                                             .getAnnotation(Secured.class);
    assertTrue(secured != null && List.of(secured.value()).contains("users"));
  }

  private RequestPostProcessor user(String username) {
    return request -> {
      request.setRemoteUser(username);
      return request;
    };
  }

}
