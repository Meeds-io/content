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

import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import io.meeds.content.newsletter.service.NewsletterUnsubscribePage;
import io.meeds.content.newsletter.service.NewsletterUnsubscribeService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Open with no sign-in: a mail reader has none, and the token names one
 * recipient of one campaign.
 */
@RestController
@RequestMapping("newsletters")
@Profile("layout")
@Tag(name = "/content/rest/newsletters", description = "Managing newsletters")
public class NewsletterUnsubscribeRest {

  private static final Log             LOG    = ExoLogger.getLogger(NewsletterUnsubscribeRest.class);

  /** The page loads nothing, posts to itself alone and is shown in no other */
  static final String                  POLICY = "default-src 'none'; style-src 'unsafe-inline'; form-action 'self'; frame-ancestors 'none'; base-uri 'none'";

  private static final MediaType       HTML   = new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8);

  @Autowired
  private NewsletterUnsubscribeService newsletterUnsubscribeService;

  @Autowired
  private NewsletterUnsubscribePage    newsletterUnsubscribePage;

  @GetMapping("u/{token}")
  @Operation(summary = "Asks to confirm an unsubscription",
             method = "GET",
             description = "Returns the page an Unsubscribe link opens. It changes nothing: its button does.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "404", description = "No recipient has that address, or its campaign no longer exists"),
  })
  public ResponseEntity<String> getUnsubscription(@Parameter(description = "Signed name of the recipient", required = true) @PathVariable("token") String token) {
    try {
      return toResponse(HttpStatus.OK, newsletterUnsubscribePage.toConfirmation(newsletterUnsubscribeService.getUnsubscription(token)));
    } catch (ObjectNotFoundException _) {
      return toResponse(HttpStatus.NOT_FOUND, newsletterUnsubscribePage.toNotFound());
    }
  }

  @PostMapping("u/{token}")
  @Operation(summary = "Unsubscribes a recipient of a newsletter",
             method = "POST",
             description = "Turns the newsletters' emails off for a user, or takes an email address out of its newsletter. The page's "
                 + "button and a mail reader's own one-click unsubscription both post here.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "The recipient is unsubscribed"),
    @ApiResponse(responseCode = "404", description = "No recipient has that address, or its campaign no longer exists"),
    @ApiResponse(responseCode = "500", description = "The recipient could not be unsubscribed: the address still works"),
  })
  public ResponseEntity<String> unsubscribe(@Parameter(description = "Signed name of the recipient", required = true) @PathVariable("token") String token) {
    try {
      return toResponse(HttpStatus.OK, newsletterUnsubscribePage.toDone(newsletterUnsubscribeService.unsubscribe(token)));
    } catch (ObjectNotFoundException _) {
      return toResponse(HttpStatus.NOT_FOUND, newsletterUnsubscribePage.toNotFound());
    } catch (RuntimeException e) {
      LOG.warn("A newsletter's recipient can't be unsubscribed", e);
      return toResponse(HttpStatus.INTERNAL_SERVER_ERROR, newsletterUnsubscribePage.toFailure());
    }
  }

  private static ResponseEntity<String> toResponse(HttpStatus status, String page) {
    return ResponseEntity.status(status)
                         .cacheControl(CacheControl.noStore().cachePrivate())
                         .header("Content-Security-Policy", POLICY)
                         .header("Referrer-Policy", "no-referrer")
                         .header("X-Content-Type-Options", "nosniff")
                         .contentType(HTML)
                         .body(page);
  }

}
