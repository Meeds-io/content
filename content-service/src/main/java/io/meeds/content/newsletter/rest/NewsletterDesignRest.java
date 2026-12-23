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

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.social.rest.api.RestUtils;

import io.meeds.content.newsletter.constant.NewsletterMessages;
import io.meeds.content.newsletter.model.NewsletterDesignOpening;
import io.meeds.content.newsletter.rest.model.NewsletterDesignLockRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterDesignOpenRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterDesignOpeningRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterDesignSaveRestEntity;
import io.meeds.content.newsletter.rest.util.NewsletterRestEntityBuilder;
import io.meeds.content.newsletter.service.NewsletterBuilderService;
import io.meeds.content.newsletter.service.NewsletterDesignConflictException;
import io.meeds.content.newsletter.service.NewsletterDesignLockedException;
import io.meeds.content.newsletter.service.NewsletterRendererNotReadyException;
import io.meeds.content.newsletter.service.NewsletterService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * A newsletter's design in the page builder, served only where the layout
 * add-on runs, as {@link NewsletterBuilderService} is.
 */
@RestController
@RequestMapping("newsletters")
@Profile("layout")
@Tag(name = "/content/rest/newsletters", description = "Managing newsletters")
public class NewsletterDesignRest {

  /** What a manager reads or writes is theirs: no cache keeps it. */
  private static final CacheControl CACHE_CONTROL = CacheControl.noStore().cachePrivate();

  @Autowired
  private NewsletterBuilderService  newsletterBuilderService;

  @Autowired
  private NewsletterService         newsletterService;

  @Autowired
  private NewsletterRestEntityBuilder newsletterRestEntityBuilder;

  @PostMapping(path = "{id}/design", produces = MediaType.APPLICATION_JSON_VALUE)
  @Secured("users")
  @Operation(summary = "Opens the page builder on a newsletter's design",
             method = "POST",
             description = "Takes the newsletter's design lock for a user who manages the newsletter and makes them a fresh draft "
                 + "of its page, which the page builder then loads. Another manager's lock in force is taken over only when the "
                 + "request confirms it for the opening the refusal named. Returns the opening's id, the newsletter's node and the "
                 + "draft node.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "403", description = "A window of the page names content the user may not read"),
    @ApiResponse(responseCode = "404", description = "The newsletter does not exist, is deleted or is not managed by the user"),
    @ApiResponse(responseCode = "409", description = "Another manager is editing the design and the request does not confirm taking "
        + "over their opening: the body names that manager and their opening. With no body: the newsletter was deleted "
        + "meanwhile or has no design, its design is being published, its page changed since it was read or the "
        + "newsletter's node does not point at it yet, or another opening replaced this one meanwhile"),
    @ApiResponse(responseCode = "503", description = "An application the page holds cannot be called yet"),
  })
  public ResponseEntity<Object> openDesign(@Parameter(description = "Newsletter id", required = true) @PathVariable("id") long id,
                                           @RequestBody(required = false) NewsletterDesignOpenRestEntity open) {
    try {
      NewsletterDesignOpening opening = newsletterBuilderService.openDesign(id,
                                                                            open == null ? null : open.getTakeOverOpening(),
                                                                            RestUtils.getCurrentUser());
      return ResponseEntity.ok()
                           .cacheControl(CACHE_CONTROL)
                           .body(new NewsletterDesignOpeningRestEntity(opening.opening(), opening.nodeId(), opening.draftNodeId()));
    } catch (ObjectNotFoundException _) {
      return refused(HttpStatus.NOT_FOUND);
    } catch (IllegalAccessException _) {
      return refused(HttpStatus.FORBIDDEN);
    } catch (NewsletterDesignLockedException e) {
      return ResponseEntity.status(HttpStatus.CONFLICT)
                           .cacheControl(CACHE_CONTROL)
                           .contentType(MediaType.APPLICATION_JSON)
                           .body(new NewsletterDesignLockRestEntity(e.getHolderName(), e.getHolderOpening()));
    } catch (NewsletterDesignConflictException _) {
      return refused(HttpStatus.CONFLICT);
    } catch (NewsletterRendererNotReadyException _) {
      return refused(HttpStatus.SERVICE_UNAVAILABLE);
    }
  }

  @PutMapping(path = "{id}/design", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
  @Secured("users")
  @Operation(summary = "Saves a newsletter's design from the page builder",
             method = "PUT",
             description = "Publishes the draft the user edits in the page builder into the newsletter's page, for a user who "
                 + "manages the newsletter and holds its design lock under the opening sent, then releases the lock. Returns the "
                 + "newsletter.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "400", description = "A window of the design holds a value its application does not accept: the body is its message code"),
    @ApiResponse(responseCode = "403", description = "A window gained a reference the user has no right on, or names content the user may not read"),
    @ApiResponse(responseCode = "404", description = "The newsletter does not exist, is deleted or is not managed by the user"),
    @ApiResponse(responseCode = "409", description = "The design lock no longer names the user and the opening sent, or is no "
        + "longer in force, the design changed since the draft was made, or the user edits no draft of it"),
    @ApiResponse(responseCode = "503", description = "An application the draft holds cannot be called yet"),
  })
  public ResponseEntity<Object> saveDesign(@Parameter(description = "Newsletter id", required = true) @PathVariable("id") long id,
                                           @RequestBody NewsletterDesignSaveRestEntity save) {
    try {
      String username = RestUtils.getCurrentUser();
      newsletterBuilderService.saveDesign(id, save.getOpening(), username);
      return ResponseEntity.ok()
                           .cacheControl(CACHE_CONTROL)
                           .body(newsletterRestEntityBuilder.toRestEntity(newsletterService.getNewsletter(id, username)));
    } catch (ObjectNotFoundException _) {
      return refused(HttpStatus.NOT_FOUND);
    } catch (IllegalAccessException _) {
      return refused(HttpStatus.FORBIDDEN);
    } catch (NewsletterDesignConflictException _) {
      return refused(HttpStatus.CONFLICT);
    } catch (NewsletterRendererNotReadyException _) {
      return refused(HttpStatus.SERVICE_UNAVAILABLE);
    } catch (IllegalArgumentException e) {
      if (!NewsletterMessages.INVALID_DESIGN.equals(e.getMessage())) {
        // Another add-on's refusal is no message code the client can show
        throw e;
      }
      return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                           .cacheControl(CACHE_CONTROL)
                           .contentType(MediaType.TEXT_PLAIN)
                           .body(e.getMessage());
    }
  }

  /** Every refusal is built here, so that none is stored by a cache. */
  private static <T> ResponseEntity<T> refused(HttpStatus status) {
    return ResponseEntity.status(status).cacheControl(CACHE_CONTROL).build();
  }

}
