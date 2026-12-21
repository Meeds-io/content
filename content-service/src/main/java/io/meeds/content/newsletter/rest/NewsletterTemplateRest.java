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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.social.rest.api.RestUtils;

import io.meeds.content.newsletter.constant.NewsletterMessages;
import io.meeds.content.newsletter.rest.model.NewsletterTemplateRestEntity;
import io.meeds.content.newsletter.rest.util.NewsletterRestEntityBuilder;
import io.meeds.content.newsletter.service.NewsletterDesignConflictException;
import io.meeds.content.newsletter.service.NewsletterRendererNotReadyException;
import io.meeds.content.newsletter.service.NewsletterService;
import io.meeds.content.newsletter.service.NewsletterTemplateService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * A newsletter's template pick, served only where the layout add-on runs, as
 * {@link NewsletterTemplateService} is.
 */
@RestController
@RequestMapping("newsletters")
@Profile("layout")
@Tag(name = "/content/rest/newsletters", description = "Managing newsletters")
public class NewsletterTemplateRest {

  /** What a manager reads or writes is theirs: no cache keeps it. */
  private static final CacheControl   CACHE_CONTROL = CacheControl.noStore().cachePrivate();

  @Autowired
  private NewsletterService           newsletterService;

  @Autowired
  private NewsletterTemplateService   newsletterTemplateService;

  @Autowired
  private NewsletterRestEntityBuilder newsletterRestEntityBuilder;

  @PutMapping(path = "{id}/template", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
  @Secured("users")
  @Operation(summary = "Starts a newsletter's design from a template",
             method = "PUT",
             description = "Makes the newsletter's page from a page template offered for newsletters, and replaces its "
                 + "current design with it only when the request confirms the replacement, for a user who manages the newsletter. "
                 + "Returns the newsletter.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "400", description = "The template is unknown, disabled or not offered for newsletters: the body is its message code"),
    @ApiResponse(responseCode = "403", description = "A window of the template names content the user may not read"),
    @ApiResponse(responseCode = "404", description = "The newsletter does not exist, is deleted or is not managed by the user"),
    @ApiResponse(responseCode = "409", description = "The newsletter has a design whose replacement the request does not confirm, "
        + "the design changed meanwhile, or another manager is editing it"),
    @ApiResponse(responseCode = "503", description = "An application the template holds cannot be called yet"),
  })
  public ResponseEntity<Object> pickTemplate(@Parameter(description = "Newsletter id", required = true) @PathVariable("id") long id,
                                             @RequestBody NewsletterTemplateRestEntity template) {
    try {
      String username = RestUtils.getCurrentUser();
      newsletterTemplateService.pickTemplate(id, template.getTemplateId(), template.isReplace(), username);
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
      if (!NewsletterMessages.INVALID_TEMPLATE.equals(e.getMessage())) {
        // Another add-on's refusal is no message code the client can show
        throw e;
      }
      return refused(HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }

  /** Every refusal is built here, so that none is stored by a cache. */
  private static <T> ResponseEntity<T> refused(HttpStatus status) {
    return ResponseEntity.status(status).cacheControl(CACHE_CONTROL).build();
  }

  @SuppressWarnings("unchecked")
  private static <T> ResponseEntity<T> refused(HttpStatus status, String messageCode) {
    return (ResponseEntity<T>) ResponseEntity.status(status)
                                             .cacheControl(CACHE_CONTROL)
                                             .contentType(MediaType.TEXT_PLAIN)
                                             .body(messageCode);
  }

}
