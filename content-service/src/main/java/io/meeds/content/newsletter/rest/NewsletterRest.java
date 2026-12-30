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

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import org.exoplatform.commons.ObjectAlreadyExistsException;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.social.rest.api.RestUtils;

import io.meeds.content.newsletter.constant.NewsletterMessages;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.model.NewsletterDetails;
import io.meeds.content.newsletter.model.NewsletterSave;
import io.meeds.content.newsletter.rest.model.NewsletterCampaignListRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterListRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterSaveRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterScheduleRestEntity;
import io.meeds.content.newsletter.rest.util.NewsletterRestEntityBuilder;
import io.meeds.content.newsletter.service.NewsletterScheduleService;
import io.meeds.content.newsletter.service.NewsletterSendRefusedException;
import io.meeds.content.newsletter.service.NewsletterService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("newsletters")
@Tag(name = "/content/rest/newsletters", description = "Managing newsletters")
public class NewsletterRest {

  /** What a manager reads or writes is theirs: no cache keeps it. */
  private static final CacheControl   CACHE_CONTROL = CacheControl.noStore().cachePrivate();

  @Autowired
  private NewsletterService           newsletterService;

  @Autowired
  private NewsletterRestEntityBuilder newsletterRestEntityBuilder;

  @Autowired
  private ObjectProvider<NewsletterScheduleService> newsletterScheduleService;

  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  @Secured("users")
  @Operation(summary = "Lists the newsletters the user manages",
             method = "GET",
             description = "Returns the newsletters of a status the authenticated user manages, the one changed last first. "
                 + "A user who manages none gets an empty list.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
  })
  public ResponseEntity<NewsletterListRestEntity> getNewsletters(@Parameter(description = "Status of the newsletters: DRAFT or SCHEDULED") @RequestParam(name = "status", required = false, defaultValue = "DRAFT") NewsletterStatus status,
                                                                 @Parameter(description = "What their name holds, whatever its case") @RequestParam(name = "query", required = false) String query,
                                                                 @Parameter(description = "How many newsletters to skip") @RequestParam(name = "offset", required = false, defaultValue = "0") int offset,
                                                                 @Parameter(description = "How many newsletters to return, 100 at most") @RequestParam(name = "limit", required = false, defaultValue = "20") int limit) {
    return ResponseEntity.ok()
                         .cacheControl(CACHE_CONTROL)
                         .body(newsletterRestEntityBuilder.toRestEntity(newsletterService.getManagedNewsletters(status,
                                                                                                                query,
                                                                                                                offset,
                                                                                                                limit,
                                                                                                                RestUtils.getCurrentUser())));
  }

  @GetMapping(path = "campaigns", produces = MediaType.APPLICATION_JSON_VALUE)
  @Secured("users")
  @Operation(summary = "Lists the sent campaigns the user reads",
             method = "GET",
             description = "Returns, newest first, the sent campaigns whose audience holds the authenticated user now and whose contents they can open, "
                 + "the Public ones and those of the newsletters they manage.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
  })
  public ResponseEntity<NewsletterCampaignListRestEntity> getCampaigns(@Parameter(description = "What the newsletter's name holds, whatever its case") @RequestParam(name = "query", required = false) String query,
                                                                       @Parameter(description = "How many campaigns to skip") @RequestParam(name = "offset", required = false, defaultValue = "0") int offset,
                                                                       @Parameter(description = "How many campaigns to return, 100 at most") @RequestParam(name = "limit", required = false, defaultValue = "20") int limit) {
    String username = RestUtils.getCurrentUser();
    return ResponseEntity.ok()
                         .cacheControl(CACHE_CONTROL)
                         .body(newsletterRestEntityBuilder.toRestEntity(newsletterService.getSentCampaigns(query, offset, limit, username), username));
  }

  @GetMapping(path = "{id}", produces = MediaType.APPLICATION_JSON_VALUE)
  @Secured("users")
  @Operation(summary = "Retrieves a newsletter",
             method = "GET",
             description = "Returns a newsletter the authenticated user manages, with its audience and email addresses.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "404", description = "The newsletter does not exist, is deleted or is not managed by the user"),
  })
  public ResponseEntity<NewsletterRestEntity> getNewsletter(@Parameter(description = "Newsletter id", required = true) @PathVariable("id") long id) {
    try {
      return ok(newsletterRestEntityBuilder.toRestEntity(newsletterService.getNewsletter(id, RestUtils.getCurrentUser())));
    } catch (ObjectNotFoundException _) {
      return refused(HttpStatus.NOT_FOUND);
    }
  }

  @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
  @Secured("users")
  @Operation(summary = "Creates a newsletter",
             method = "POST",
             description = "Creates a draft newsletter with its audience and email addresses. A platform administrator "
                 + "saves any audience; a space administrator saves the spaces they manage, or Public.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "400", description = "A value is not accepted: the body is its message code"),
    @ApiResponse(responseCode = "403", description = "The user may create no newsletter, or not for this audience"),
    @ApiResponse(responseCode = "409", description = "No address could be given to the newsletter: the body is a message code"),
  })
  public ResponseEntity<Object> createNewsletter(@RequestBody NewsletterSaveRestEntity newsletter) {
    try {
      return ResponseEntity.ok()
                           .cacheControl(CACHE_CONTROL)
                           .body(newsletterRestEntityBuilder.toRestEntity(newsletterService.createNewsletter(newsletterRestEntityBuilder.toSave(newsletter),
                                                                                                           RestUtils.getCurrentUser())));
    } catch (IllegalAccessException _) {
      return refused(HttpStatus.FORBIDDEN);
    } catch (ObjectAlreadyExistsException _) {
      return refused(HttpStatus.CONFLICT, NewsletterMessages.ADDRESS_NOT_AVAILABLE);
    } catch (IllegalArgumentException e) {
      return badRequest(e);
    }
  }

  @PutMapping(path = "{id}", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
  @Secured("users")
  @Operation(summary = "Saves a newsletter",
             method = "PUT",
             description = "Saves the name, the email subject, the audience and the email addresses of a newsletter the "
                 + "authenticated user manages. With a schedule, the newsletter is scheduled by the same write: a campaign of "
                 + "its design, as last saved then, is prepared at each occurrence, and the next occurrence is computed anew "
                 + "only when the newsletter had no schedule or when the frequency, the day or the time changes.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "400", description = "A value is not accepted: the body is its message code"),
    @ApiResponse(responseCode = "403", description = "The user may not save this audience"),
    @ApiResponse(responseCode = "404", description = "The newsletter does not exist, is deleted or is not managed by the user"),
    @ApiResponse(responseCode = "409", description = "The newsletter can't be scheduled as it is: the body is a message code"),
  })
  public ResponseEntity<Object> updateNewsletter(@Parameter(description = "Newsletter id", required = true) @PathVariable("id") long id,
                                                 @RequestBody NewsletterSaveRestEntity newsletter) {
    try {
      NewsletterSave save = newsletterRestEntityBuilder.toSave(newsletter);
      String username = RestUtils.getCurrentUser();
      NewsletterDetails saved = newsletter.getSchedule() == null ? newsletterService.updateNewsletter(id, save, username) :
                                                                 schedule(id, save, newsletter.getSchedule(), username);
      return ResponseEntity.ok().cacheControl(CACHE_CONTROL).body(newsletterRestEntityBuilder.toRestEntity(saved));
    } catch (ObjectNotFoundException _) {
      return refused(HttpStatus.NOT_FOUND);
    } catch (IllegalAccessException _) {
      return refused(HttpStatus.FORBIDDEN);
    } catch (NewsletterSendRefusedException e) {
      return refused(HttpStatus.CONFLICT, e.getMessage());
    } catch (IllegalArgumentException e) {
      return badRequest(e);
    }
  }

  /** A newsletter is scheduled only where the layout add-on runs: elsewhere a schedule is a value that is not accepted */
  private NewsletterDetails schedule(long id, NewsletterSave save, NewsletterScheduleRestEntity schedule, String username) throws ObjectNotFoundException,
                                                                                                                         IllegalAccessException,
                                                                                                                         NewsletterSendRefusedException {
    NewsletterScheduleService scheduleService = newsletterScheduleService.getIfAvailable();
    if (scheduleService == null) {
      throw new IllegalArgumentException(NewsletterMessages.SCHEDULE_INVALID);
    }
    return scheduleService.schedule(id, save, newsletterRestEntityBuilder.toSchedule(schedule), username);
  }

  @DeleteMapping(path = "{id}")
  @Secured("users")
  @Operation(summary = "Deletes a newsletter",
             method = "DELETE",
             description = "Deletes a newsletter the authenticated user manages. Its address is never given to another one. "
                 + "The campaigns it has sent stay readable unless their deletion is asked.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "204", description = "Request fulfilled"),
    @ApiResponse(responseCode = "404",
                 description = "The newsletter does not exist, is deleted already or is not managed by the user"),
  })
  public ResponseEntity<Void> deleteNewsletter(@Parameter(description = "Newsletter id", required = true) @PathVariable("id") long id,
                                               @Parameter(description = "Whether the campaigns it has sent are deleted with it") @RequestParam(name = "deleteCampaigns", required = false, defaultValue = "false") boolean deleteCampaigns) {
    try {
      newsletterService.deleteNewsletter(id, deleteCampaigns, RestUtils.getCurrentUser());
      return ResponseEntity.noContent().cacheControl(CACHE_CONTROL).build();
    } catch (ObjectNotFoundException _) {
      return refused(HttpStatus.NOT_FOUND);
    }
  }

  private static ResponseEntity<NewsletterRestEntity> ok(NewsletterRestEntity entity) {
    return ResponseEntity.ok().cacheControl(CACHE_CONTROL).body(entity);
  }

  private static ResponseEntity<Object> badRequest(IllegalArgumentException e) {
    return refused(HttpStatus.BAD_REQUEST, e.getMessage());
  }

  /** Every refusal is built here, so that none is stored by a cache. */
  private static <T> ResponseEntity<T> refused(HttpStatus status) {
    return ResponseEntity.status(status).cacheControl(CACHE_CONTROL).build();
  }

  @SuppressWarnings("unchecked")
  private static <T> ResponseEntity<T> refused(HttpStatus status, String messageCode) {
    return (ResponseEntity<T>) ResponseEntity.status(status).cacheControl(CACHE_CONTROL).contentType(MediaType.TEXT_PLAIN).body(messageCode);
  }

}
