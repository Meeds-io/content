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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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

import io.meeds.content.newsletter.rest.model.NewsletterSendRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterTestRestEntity;
import io.meeds.content.newsletter.constant.NewsletterContentWarning;
import io.meeds.content.newsletter.service.NewsletterApprovalService;
import io.meeds.content.newsletter.service.NewsletterCampaignDeletionService;
import io.meeds.content.newsletter.service.NewsletterCampaignRefusedException;
import io.meeds.content.newsletter.service.NewsletterCampaignService;
import io.meeds.content.newsletter.service.NewsletterDesignConflictException;
import io.meeds.content.newsletter.service.NewsletterPictureService;
import io.meeds.content.newsletter.service.NewsletterSendRefusedException;

@ExtendWith(MockitoExtension.class)
class NewsletterCampaignRestTest {

  private static final String       BODY = "{\"requestId\":\"click-1\",\"emailAddresses\":[\"a@example.com\"]}";

  @Mock
  private NewsletterCampaignService newsletterCampaignService;

  @Mock
  private NewsletterPictureService  newsletterPictureService;

  @Mock
  private NewsletterApprovalService newsletterApprovalService;

  @Mock
  private NewsletterCampaignDeletionService newsletterCampaignDeletionService;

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
  void testASendingIsAcceptedAndEachRefusalHasItsStatusAndItsCode() throws Exception {
    assertSending(202, "");
    verify(newsletterCampaignService).sendNow(org.mockito.ArgumentMatchers.eq(3L), org.mockito.ArgumentMatchers.eq("click-1"), any());

    doThrow(new IllegalArgumentException("newsletter.send.invalidRequest")).when(newsletterCampaignService).sendNow(anyLong(), anyString(), any());
    assertSending(400, "newsletter.send.invalidRequest");
    doThrow(new NewsletterSendRefusedException("newsletter.send.noDesign")).when(newsletterCampaignService).sendNow(anyLong(), anyString(), any());
    assertSending(409, "newsletter.send.noDesign");
    doThrow(new ObjectNotFoundException("hidden")).when(newsletterCampaignService).sendNow(anyLong(), anyString(), any());
    assertSending(404, "");
  }

  @Test
  void testTheRecipientsAreCountedForAManagerOnly() throws Exception {
    when(newsletterCampaignService.countRecipients(org.mockito.ArgumentMatchers.eq(3L), any())).thenReturn(1248L);
    MockHttpServletResponse response = mockMvc.perform(get("/newsletters/3/recipients/count")).andReturn().getResponse();
    assertEquals(200, response.getStatus());
    assertEquals("{\"count\":1248,\"warning\":null}", response.getContentAsString());
    assertEquals("no-store, private", response.getHeader("Cache-Control"));

    // What the manager is warned of as they confirm the sending comes with the count
    when(newsletterCampaignService.getContentWarning(org.mockito.ArgumentMatchers.eq(3L), any())).thenReturn(NewsletterContentWarning.NO_SELECTION);
    assertEquals("{\"count\":1248,\"warning\":\"NO_SELECTION\"}",
                 mockMvc.perform(get("/newsletters/3/recipients/count")).andReturn().getResponse().getContentAsString());

    when(newsletterCampaignService.countRecipients(org.mockito.ArgumentMatchers.eq(3L), any())).thenThrow(new ObjectNotFoundException("hidden"));
    assertEquals(404, mockMvc.perform(get("/newsletters/3/recipients/count")).andReturn().getResponse().getStatus());
  }

  /** Approved, the campaign is being sent: the answer holds nothing, and no cache keeps it or a refusal */
  @Test
  void testAnApprovalAnswersNothingAndEachRefusalItsStatusAndItsCode() throws Exception {
    assertDecided("approve", 204, "");
    verify(newsletterApprovalService).approve(org.mockito.ArgumentMatchers.eq(91L), any());

    for (String code : List.of("newsletter.campaign.notWaiting",
                               "newsletter.contentChanged",
                               "newsletter.campaign.lastEditorNoLongerManages",
                               "newsletter.send.tryAgain")) {
      doThrow(new NewsletterCampaignRefusedException(code)).when(newsletterApprovalService).approve(anyLong(), any());
      assertDecided("approve", 409, code);
    }
    doThrow(new ObjectNotFoundException("hidden")).when(newsletterApprovalService).approve(anyLong(), any());
    assertDecided("approve", 404, "");
    verify(newsletterApprovalService, never()).cancel(anyLong(), any());
  }

  @Test
  void testACancellationAnswersNothingAndEachRefusalItsStatusAndItsCode() throws Exception {
    assertDecided("cancel", 204, "");
    verify(newsletterApprovalService).cancel(org.mockito.ArgumentMatchers.eq(91L), any());

    doThrow(new NewsletterCampaignRefusedException("newsletter.campaign.notWaiting")).when(newsletterApprovalService).cancel(anyLong(), any());
    assertDecided("cancel", 409, "newsletter.campaign.notWaiting");
    doThrow(new ObjectNotFoundException("hidden")).when(newsletterApprovalService).cancel(anyLong(), any());
    assertDecided("cancel", 404, "");
    verify(newsletterApprovalService, never()).approve(anyLong(), any());
  }

  /** What the manager is told as they confirm an approval: the recipients of the campaign that waits, and what they are warned of */
  @Test
  void testTheRecipientsOfAWaitingCampaignAreCountedWithItsWarning() throws Exception {
    when(newsletterApprovalService.countRecipients(org.mockito.ArgumentMatchers.eq(91L), any())).thenReturn(12L);
    MockHttpServletResponse response = mockMvc.perform(get("/newsletters/campaigns/91/recipients/count")).andReturn().getResponse();
    assertEquals(200, response.getStatus());
    assertEquals("{\"count\":12,\"warning\":null,\"publicAudience\":false}", response.getContentAsString());
    assertEquals("no-store, private", response.getHeader("Cache-Control"));

    when(newsletterApprovalService.getContentWarning(org.mockito.ArgumentMatchers.eq(91L), any())).thenReturn(NewsletterContentWarning.NOTHING_NEW);
    when(newsletterApprovalService.isPublic(org.mockito.ArgumentMatchers.eq(91L), any())).thenReturn(true);
    assertEquals("{\"count\":12,\"warning\":\"NOTHING_NEW\",\"publicAudience\":true}",
                 mockMvc.perform(get("/newsletters/campaigns/91/recipients/count")).andReturn().getResponse().getContentAsString());
    // The newsletter's own count, of the audience last saved, is another one
    verify(newsletterCampaignService, never()).countRecipients(anyLong(), any());

    when(newsletterApprovalService.countRecipients(org.mockito.ArgumentMatchers.eq(91L), any())).thenThrow(new NewsletterCampaignRefusedException("newsletter.campaign.notWaiting"));
    response = mockMvc.perform(get("/newsletters/campaigns/91/recipients/count")).andReturn().getResponse();
    assertEquals(409, response.getStatus());
    assertEquals("newsletter.campaign.notWaiting", response.getContentAsString());
    assertEquals("no-store, private", response.getHeader("Cache-Control"));

    when(newsletterApprovalService.countRecipients(org.mockito.ArgumentMatchers.eq(91L), any())).thenThrow(new ObjectNotFoundException("hidden"));
    response = mockMvc.perform(get("/newsletters/campaigns/91/recipients/count")).andReturn().getResponse();
    assertEquals(404, response.getStatus());
    assertEquals("no-store, private", response.getHeader("Cache-Control"));
  }

  private void assertDecided(String decision, int status, String body) throws Exception {
    MockHttpServletResponse response = mockMvc.perform(post("/newsletters/campaigns/91/" + decision)).andReturn().getResponse();
    assertEquals(status, response.getStatus());
    assertEquals(body, response.getContentAsString());
    assertEquals("no-store, private", response.getHeader("Cache-Control"));
  }

  private void assertSending(int status, String body) throws Exception {
    MockHttpServletResponse response = mockMvc.perform(post("/newsletters/3/send").contentType(MediaType.APPLICATION_JSON).content("{\"requestId\":\"click-1\"}"))
                                              .andReturn()
                                              .getResponse();
    assertEquals(status, response.getStatus());
    assertEquals(body, response.getContentAsString());
    assertEquals("no-store, private", response.getHeader("Cache-Control"));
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

  @Test
  void testADeletionAnswersNothingAndEachRefusalItsStatusAndItsCode() throws Exception {
    assertDeletion(204, "");
    verify(newsletterCampaignDeletionService).delete(org.mockito.ArgumentMatchers.eq(91L), any());

    doThrow(new NewsletterCampaignRefusedException("newsletter.campaign.notSent")).when(newsletterCampaignDeletionService).delete(anyLong(), any());
    assertDeletion(409, "newsletter.campaign.notSent");
    doThrow(new ObjectNotFoundException("hidden")).when(newsletterCampaignDeletionService).delete(anyLong(), any());
    assertDeletion(404, "");
    verify(newsletterApprovalService, never()).cancel(anyLong(), any());
  }

  private void assertDeletion(int status, String body) throws Exception {
    MockHttpServletResponse response = mockMvc.perform(delete("/newsletters/campaigns/91")).andReturn().getResponse();
    assertEquals(status, response.getStatus());
    assertEquals(body, response.getContentAsString());
    assertEquals("no-store, private", response.getHeader("Cache-Control"));
  }

  /** A mail reader has no session; a test needs one */
  @Test
  void testATestIsDeclaredForSignedInUsersAndThePictureForAnyone() throws Exception {
    assertNull(NewsletterCampaignRest.class.getMethod("getPicture", String.class).getAnnotation(Secured.class));
    assertArrayEquals(new String[] { "users" },
                      NewsletterCampaignRest.class.getMethod("sendTest", long.class, NewsletterTestRestEntity.class).getAnnotation(Secured.class).value());
    assertArrayEquals(new String[] { "users" },
                      NewsletterCampaignRest.class.getMethod("sendNow", long.class, NewsletterSendRestEntity.class).getAnnotation(Secured.class).value());
    assertArrayEquals(new String[] { "users" },
                      NewsletterCampaignRest.class.getMethod("countRecipients", long.class).getAnnotation(Secured.class).value());
    // What a manager decides of a campaign that waits, and what they are told before
    for (String decision : List.of("approveCampaign", "cancelCampaign", "countCampaignRecipients", "deleteCampaign")) {
      assertArrayEquals(new String[] { "users" }, NewsletterCampaignRest.class.getMethod(decision, long.class).getAnnotation(Secured.class).value(), decision);
    }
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
