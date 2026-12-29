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

import java.time.Duration;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.file.model.FileItem;
import org.exoplatform.commons.file.services.FileStorageException;
import org.exoplatform.social.rest.api.RestUtils;

import io.meeds.content.newsletter.constant.NewsletterMessages;
import io.meeds.content.newsletter.rest.model.NewsletterCampaignRecipientsRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterRecipientsCountRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterSendRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterTestRestEntity;
import io.meeds.content.newsletter.service.NewsletterApprovalService;
import io.meeds.content.newsletter.service.NewsletterCampaignDeletionService;
import io.meeds.content.newsletter.service.NewsletterCampaignRefusedException;
import io.meeds.content.newsletter.service.NewsletterCampaignService;
import io.meeds.content.newsletter.service.NewsletterDesignConflictException;
import io.meeds.content.newsletter.service.NewsletterPictureService;
import io.meeds.content.newsletter.service.NewsletterSendRefusedException;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("newsletters")
@Profile("layout")
@Tag(name = "/content/rest/newsletters", description = "Managing newsletters")
public class NewsletterCampaignRest {

  private static final CacheControl NO_STORE       = CacheControl.noStore().cachePrivate();

  /** A copy's address always serves the same bytes */
  private static final CacheControl PICTURE_CACHE  = CacheControl.maxAge(Duration.ofDays(7)).cachePrivate();

  @Autowired
  private NewsletterCampaignService newsletterCampaignService;

  @Autowired
  private NewsletterPictureService  newsletterPictureService;

  @Autowired
  private NewsletterApprovalService newsletterApprovalService;

  @Autowired
  private NewsletterCampaignDeletionService newsletterCampaignDeletionService;

  @PostMapping(path = "{id}/test", consumes = MediaType.APPLICATION_JSON_VALUE)
  @Secured("users")
  @Operation(summary = "Sends a test of a newsletter",
             method = "POST",
             description = "Queues an email of the newsletter's design, as last saved, to the given addresses. It is composed and "
                 + "sent after the answer.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "202", description = "The test is queued"),
    @ApiResponse(responseCode = "400", description = "A value is not accepted: the body is its message code"),
    @ApiResponse(responseCode = "404", description = "The newsletter does not exist, is deleted or is not managed by the user"),
    @ApiResponse(responseCode = "409", description = "A manager saves the design first: the body is a message code"),
  })
  public ResponseEntity<String> sendTest(@Parameter(description = "Newsletter id", required = true) @PathVariable("id") long id,
                                         @RequestBody NewsletterTestRestEntity test) {
    try {
      newsletterCampaignService.sendTest(id, test.getRequestId(), test.getEmailAddresses(), RestUtils.getCurrentUser());
      return ResponseEntity.accepted().cacheControl(NO_STORE).build();
    } catch (ObjectNotFoundException _) {
      return ResponseEntity.notFound().cacheControl(NO_STORE).build();
    } catch (NewsletterDesignConflictException _) {
      return refused(HttpStatus.CONFLICT, NewsletterMessages.TEST_SAVE_FIRST);
    } catch (IllegalArgumentException e) {
      return refused(HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }

  @PostMapping(path = "{id}/send", consumes = MediaType.APPLICATION_JSON_VALUE)
  @Secured("users")
  @Operation(summary = "Sends a newsletter now",
             method = "POST",
             description = "Queues a campaign of the newsletter's design, as last saved, to its recipients. It is composed and sent "
                 + "after the answer. A scheduled newsletter's schedule ends with it.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "202", description = "The campaign is queued"),
    @ApiResponse(responseCode = "400", description = "A value is not accepted: the body is its message code"),
    @ApiResponse(responseCode = "404", description = "The newsletter does not exist, is deleted or is not managed by the user"),
    @ApiResponse(responseCode = "409", description = "The newsletter can't be sent as it is: the body is a message code"),
  })
  public ResponseEntity<String> sendNow(@Parameter(description = "Newsletter id", required = true) @PathVariable("id") long id,
                                        @RequestBody NewsletterSendRestEntity sending) {
    try {
      newsletterCampaignService.sendNow(id, sending.getRequestId(), RestUtils.getCurrentUser());
      return ResponseEntity.accepted().cacheControl(NO_STORE).build();
    } catch (ObjectNotFoundException _) {
      return ResponseEntity.notFound().cacheControl(NO_STORE).build();
    } catch (NewsletterSendRefusedException e) {
      return refused(HttpStatus.CONFLICT, e.getMessage());
    } catch (IllegalArgumentException e) {
      return refused(HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }

  @GetMapping(path = "{id}/recipients/count", produces = MediaType.APPLICATION_JSON_VALUE)
  @Secured("users")
  @Operation(summary = "Counts the recipients of a newsletter",
             method = "GET",
             description = "Returns how many users and email addresses a sending of the newsletter, as last saved, reaches now, "
                 + "and what its manager is warned of: an Activity List with no space or news target selected, or Activity Lists that have nothing new to list.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "404", description = "The newsletter does not exist, is deleted or is not managed by the user"),
  })
  public ResponseEntity<NewsletterRecipientsCountRestEntity> countRecipients(@Parameter(description = "Newsletter id", required = true) @PathVariable("id") long id) {
    try {
      String username = RestUtils.getCurrentUser();
      long count = newsletterCampaignService.countRecipients(id, username);
      return ResponseEntity.ok()
                           .cacheControl(NO_STORE)
                           .body(new NewsletterRecipientsCountRestEntity(count, newsletterCampaignService.getContentWarning(id, username)));
    } catch (ObjectNotFoundException _) {
      return ResponseEntity.notFound().cacheControl(NO_STORE).build();
    }
  }

  @PostMapping(path = "campaigns/{id}/approve")
  @Secured("users")
  @Operation(summary = "Approves a newsletter campaign that waits for an approval",
             method = "POST",
             description = "Sends, as it was prepared, a scheduled campaign that waits for the approval of a manager of its newsletter. "
                 + "What it lists is read again first: a content that no longer exists, a post hidden since, a content no longer "
                 + "open to its audience, or one open to fewer people than when the campaign was prepared, leaves it unsent, "
                 + "prepared again to wait for a new approval.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "204", description = "The campaign is being sent"),
    @ApiResponse(responseCode = "404", description = "The campaign does not exist, or its newsletter is deleted or not managed by the user"),
    @ApiResponse(responseCode = "409",
                 description = "The campaign is not sent: the body is a message code. newsletter.campaign.notWaiting: it no longer waits for an "
                     + "approval. newsletter.contentChanged: a content it lists fails what is read again of it, it is prepared again. "
                     + "newsletter.campaign.lastEditorNoLongerManages: who answers for its content no longer manages the newsletter, it is "
                     + "ended. newsletter.send.tryAgain: the approval is to make again."),
  })
  public ResponseEntity<String> approveCampaign(@Parameter(description = "Campaign id", required = true) @PathVariable("id") long id) {
    try {
      newsletterApprovalService.approve(id, RestUtils.getCurrentUser());
      return ResponseEntity.noContent().cacheControl(NO_STORE).build();
    } catch (ObjectNotFoundException _) {
      return ResponseEntity.notFound().cacheControl(NO_STORE).build();
    } catch (NewsletterCampaignRefusedException e) {
      return refused(HttpStatus.CONFLICT, e.getMessage());
    }
  }

  @PostMapping(path = "campaigns/{id}/cancel")
  @Secured("users")
  @Operation(summary = "Cancels a newsletter campaign that waits for an approval",
             method = "POST",
             description = "Cancels a scheduled campaign that waits for the approval of a manager of its newsletter: it is never sent. "
                 + "The newsletter keeps its schedule.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "204", description = "The campaign is cancelled"),
    @ApiResponse(responseCode = "404", description = "The campaign does not exist, or its newsletter is deleted or not managed by the user"),
    @ApiResponse(responseCode = "409", description = "The campaign no longer waits for an approval: the body is a message code"),
  })
  public ResponseEntity<String> cancelCampaign(@Parameter(description = "Campaign id", required = true) @PathVariable("id") long id) {
    try {
      newsletterApprovalService.cancel(id, RestUtils.getCurrentUser());
      return ResponseEntity.noContent().cacheControl(NO_STORE).build();
    } catch (ObjectNotFoundException _) {
      return ResponseEntity.notFound().cacheControl(NO_STORE).build();
    } catch (NewsletterCampaignRefusedException e) {
      return refused(HttpStatus.CONFLICT, e.getMessage());
    }
  }

  @DeleteMapping(path = "campaigns/{id}")
  @Secured("users")
  @Operation(summary = "Deletes a newsletter campaign that was sent",
             method = "DELETE",
             description = "Deletes a campaign a newsletter has sent, for a manager of that newsletter, deleted or not: "
                 + "its page, its pictures and the Unsubscribe links of its emails answer nothing any more.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "204", description = "The campaign is deleted"),
    @ApiResponse(responseCode = "404", description = "The campaign does not exist, or its newsletter is not managed by the user"),
    @ApiResponse(responseCode = "409", description = "The campaign is not sent: the body is a message code"),
  })
  public ResponseEntity<String> deleteCampaign(@Parameter(description = "Campaign id", required = true) @PathVariable("id") long id) {
    try {
      newsletterCampaignDeletionService.delete(id, RestUtils.getCurrentUser());
      return ResponseEntity.noContent().cacheControl(NO_STORE).build();
    } catch (ObjectNotFoundException _) {
      return ResponseEntity.notFound().cacheControl(NO_STORE).build();
    } catch (NewsletterCampaignRefusedException e) {
      return refused(HttpStatus.CONFLICT, e.getMessage());
    }
  }

  @GetMapping(path = "campaigns/{id}/recipients/count", produces = MediaType.APPLICATION_JSON_VALUE)
  @Secured("users")
  @Operation(summary = "Counts the recipients of a newsletter campaign that waits for an approval",
             method = "GET",
             description = "Returns how many users and email addresses the approval of the campaign reaches now, those of the audience it "
                 + "was prepared for, whether that audience is Public, and what its manager is warned of, as its preparation found it: an "
                 + "Activity List with no space or news target selected, or Activity Lists that had nothing new to list.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "404", description = "The campaign does not exist, or its newsletter is deleted or not managed by the user"),
    @ApiResponse(responseCode = "409", description = "The campaign no longer waits for an approval: the body is a message code"),
  })
  public ResponseEntity<Object> countCampaignRecipients(@Parameter(description = "Campaign id", required = true) @PathVariable("id") long id) {
    try {
      String username = RestUtils.getCurrentUser();
      long count = newsletterApprovalService.countRecipients(id, username);
      return ResponseEntity.ok()
                           .cacheControl(NO_STORE)
                           .body(new NewsletterCampaignRecipientsRestEntity(count,
                                                                            newsletterApprovalService.getContentWarning(id, username),
                                                                            newsletterApprovalService.isPublic(id, username)));
    } catch (ObjectNotFoundException _) {
      return ResponseEntity.notFound().cacheControl(NO_STORE).build();
    } catch (NewsletterCampaignRefusedException e) {
      return ResponseEntity.status(HttpStatus.CONFLICT).cacheControl(NO_STORE).contentType(MediaType.TEXT_PLAIN).body(e.getMessage());
    }
  }

  /** With no sign-in: a mail reader has none, and the token names one picture of one campaign */
  @GetMapping("p/{token}")
  @Operation(summary = "Reads a picture of a newsletter's email",
             method = "GET",
             description = "Returns the picture an email shows, for whoever holds its address.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "404", description = "No picture has that address, or its email no longer shows it"),
  })
  public ResponseEntity<byte[]> getPicture(@Parameter(description = "Signed name of the picture", required = true) @PathVariable("token") String token) throws FileStorageException {
    try {
      FileItem picture = newsletterPictureService.getPicture(token);
      return ResponseEntity.ok()
                           .cacheControl(PICTURE_CACHE)
                           .header("X-Content-Type-Options", "nosniff")
                           .contentType(MediaType.parseMediaType(picture.getFileInfo().getMimetype()))
                           .body(picture.getAsByte());
    } catch (ObjectNotFoundException _) {
      return ResponseEntity.notFound().cacheControl(NO_STORE).build();
    }
  }

  private static ResponseEntity<String> refused(HttpStatus status, String messageCode) {
    return ResponseEntity.status(status).cacheControl(NO_STORE).contentType(MediaType.TEXT_PLAIN).body(messageCode);
  }

}
