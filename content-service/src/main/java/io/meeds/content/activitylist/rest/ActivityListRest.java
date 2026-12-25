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

import java.util.Locale;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;

import org.exoplatform.commons.exception.ObjectNotFoundException;

import io.meeds.content.activitylist.model.ActivityListResult;
import io.meeds.content.activitylist.service.ActivityListWindowService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("activity-lists")
@Tag(name = "/content/rest/activity-lists", description = "Lists the items of Activity List windows")
public class ActivityListRest {

  /**
   * A list depends on its reader: it is kept by the reader's browser only,
   * which asks again before each use
   */
  private static final CacheControl                  CACHE_CONTROL = CacheControl.noCache().cachePrivate();

  @Autowired
  private ObjectProvider<ActivityListWindowService> activityListWindowService;

  @GetMapping(path = "{applicationId}/items", produces = MediaType.APPLICATION_JSON_VALUE)
  @Secured("users")
  @Operation(summary = "Retrieves the items of an Activity List window", method = "GET",
             description = "Retrieves what an Activity List window lists for the user: the items its settings and the user's access admit, with their numbers of reactions and comments when the window shows them. On the user's own draft of a newsletter, also those left out of the list, each with the reason, by title only when the user can open them")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "304", description = "Not modified"),
    @ApiResponse(responseCode = "404",
                 description = "The page does not exist, the user may not view it, or it holds no such Activity List window"),
  })
  public ResponseEntity<ActivityListResult> getItems(
                                                     HttpServletRequest httpRequest,
                                                     WebRequest request,
                                                     @Parameter(description = "Storage id of the window", required = true)
                                                     @PathVariable("applicationId")
                                                     long applicationId,
                                                     @Parameter(description = "Reference of the page storing the window, of a page or of its draft", required = true)
                                                     @RequestParam("pageRef")
                                                     String pageRef,
                                                     @Parameter(description = "Language of the titles")
                                                     @RequestParam(name = "lang", required = false)
                                                     String lang) {
    ActivityListWindowService windowService = activityListWindowService.getIfAvailable();
    if (windowService == null) {
      return ResponseEntity.status(HttpStatus.NOT_FOUND).cacheControl(CACHE_CONTROL).build();
    }
    try {
      Locale locale = StringUtils.isBlank(lang) ? httpRequest.getLocale() : Locale.forLanguageTag(lang);
      ActivityListResult result = windowService.getWindowItems(pageRef, applicationId, httpRequest.getRemoteUser(), locale);
      String eTag = String.valueOf(result.hashCode());
      if (request.checkNotModified(eTag)) {
        return ResponseEntity.status(HttpStatus.NOT_MODIFIED).cacheControl(CACHE_CONTROL).build();
      }
      return ResponseEntity.ok().cacheControl(CACHE_CONTROL).eTag(eTag).body(result);
    } catch (ObjectNotFoundException e) {
      return ResponseEntity.status(HttpStatus.NOT_FOUND).cacheControl(CACHE_CONTROL).build();
    }
  }

}
