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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterFrequency;
import io.meeds.content.newsletter.constant.NewsletterSendingMode;
import io.meeds.content.newsletter.model.NewsletterSave;
import io.meeds.content.newsletter.model.NewsletterSchedule;
import io.meeds.content.newsletter.rest.model.NewsletterScheduleRestEntity;
import io.meeds.content.newsletter.rest.util.NewsletterRestEntityBuilder;
import io.meeds.content.newsletter.service.NewsletterScheduleService;
import io.meeds.content.newsletter.service.NewsletterSendRefusedException;
import io.meeds.content.newsletter.service.NewsletterService;

/**
 * The stepper's Schedule is one request: a save that carries a schedule is
 * written with it, by the schedule's service, and a save that carries none
 * leaves the schedule the newsletter has.
 */
@ExtendWith(MockitoExtension.class)
class NewsletterRestScheduleTest {

  private static final String                       SAVE_BODY     = "{\"name\":\"Weekly\",\"emailSubject\":\"This week\",\"audienceType\":\"ALL_USERS\"";

  private static final String                       SCHEDULE_BODY = SAVE_BODY + ",\"schedule\":{\"frequency\":\"WEEKLY\",\"day\":5,\"time\":\"18:00\",\"mode\":\"AUTOMATIC\"}}";

  private static final NewsletterSave               SAVE          = new NewsletterSave("Weekly", "This week", NewsletterAudienceType.ALL_USERS, List.of(), null);

  private static final NewsletterSchedule           SCHEDULE      = new NewsletterSchedule(NewsletterFrequency.WEEKLY,
                                                                                           DayOfWeek.FRIDAY.getValue(),
                                                                                           LocalTime.of(18, 0),
                                                                                           NewsletterSendingMode.AUTOMATIC);

  @Mock
  private NewsletterService                         newsletterService;

  @Mock
  private NewsletterRestEntityBuilder               newsletterRestEntityBuilder;

  @Mock
  private ObjectProvider<NewsletterScheduleService> newsletterScheduleService;

  @Mock
  private NewsletterScheduleService                 scheduleService;

  @InjectMocks
  private NewsletterRest                            rest;

  private MockMvc                                   mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.standaloneSetup(rest).build();
    lenient().when(newsletterRestEntityBuilder.toSave(any())).thenReturn(SAVE);
    lenient().when(newsletterRestEntityBuilder.toSchedule(new NewsletterScheduleRestEntity("WEEKLY", 5, "18:00", "AUTOMATIC"))).thenReturn(SCHEDULE);
    lenient().when(newsletterScheduleService.getIfAvailable()).thenReturn(scheduleService);
  }

  @Test
  void aSaveThatCarriesAScheduleIsWrittenWithItByOneCall() throws Exception {
    assertEquals(200, save(SCHEDULE_BODY).getStatus());

    verify(scheduleService).schedule(eq(3L), eq(SAVE), eq(SCHEDULE), any());
    verify(newsletterService, never()).updateNewsletter(anyLong(), any(), any());
  }

  @Test
  void aSaveThatCarriesNoScheduleSchedulesNothing() throws Exception {
    assertEquals(200, save(SAVE_BODY + "}").getStatus());

    verify(newsletterService).updateNewsletter(eq(3L), eq(SAVE), any());
    verify(scheduleService, never()).schedule(anyLong(), any(), any(), any());
  }

  @Test
  void eachRefusalOfAScheduleHasItsStatusAndItsCode() throws Exception {
    when(scheduleService.schedule(anyLong(), any(), any(), any())).thenThrow(new NewsletterSendRefusedException("newsletter.schedule.noDesign"));
    assertRefused(409, "newsletter.schedule.noDesign");

    when(newsletterRestEntityBuilder.toSchedule(any())).thenThrow(new IllegalArgumentException("newsletter.schedule.invalid"));
    assertRefused(400, "newsletter.schedule.invalid");

    // No newsletter is scheduled where the layout add-on does not run
    when(newsletterScheduleService.getIfAvailable()).thenReturn(null);
    assertRefused(400, "newsletter.schedule.invalid");
    verify(newsletterService, never()).updateNewsletter(anyLong(), any(), any());
  }

  private void assertRefused(int status, String code) throws Exception {
    MockHttpServletResponse response = save(SCHEDULE_BODY);
    assertEquals(status, response.getStatus());
    assertEquals(code, response.getContentAsString());
    assertEquals("no-store, private", response.getHeader("Cache-Control"));
  }

  private MockHttpServletResponse save(String body) throws Exception {
    return mockMvc.perform(put("/newsletters/3").contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse();
  }

}
