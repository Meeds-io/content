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
package io.meeds.content.block.rest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.social.rest.api.RestUtils;

import io.meeds.content.block.exception.ContentBlockSaveInProgressException;
import io.meeds.content.block.model.ContentBlockView;
import io.meeds.content.block.model.SiteConsentItems;
import io.meeds.content.block.rest.model.ContentBlockRestEntity;
import io.meeds.content.block.service.ContentBlockService;
import io.meeds.content.block.service.ContentBlockUploadedVideoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("blocks")
@Tag(name = "/content/rest/blocks", description = "Managing the content of the page builder applications kept as blocks")
public class ContentBlockRest {

  /**
   * A block's answer depends on its reader: it is kept by the reader's
   * browser only, which asks again before each use
   */
  private static final CacheControl CACHE_CONTROL = CacheControl.noCache().cachePrivate();

  @Autowired
  private ContentBlockService       contentBlockService;

  @Autowired
  private ContentBlockUploadedVideoService contentBlockUploadedVideoService;

  @GetMapping(path = "uploadedVideos", produces = MediaType.APPLICATION_JSON_VALUE)
  @Secured("users")
  @Operation(summary = "Tells whether blocks hold an uploaded video",
             method = "GET",
             description = "Tells whether a block shown in a site, in a page or in a section of a page holds an uploaded video, which a template made from it does not include")
  @ApiResponses(value = {
                          @ApiResponse(responseCode = "200", description = "Request fulfilled"),
                          @ApiResponse(responseCode = "400", description = "Neither a site nor a page is given"),
                          @ApiResponse(responseCode = "404",
                                       description = "The site, the page or the section does not exist, or the user may not edit it"),
  })
  public ResponseEntity<Boolean> hasUploadedVideos(
                                                   @Parameter(description = "Site id")
                                                   @RequestParam(name = "siteId", required = false)
                                                   Long siteId,
                                                   @Parameter(description = "Page reference, of a page or of its draft")
                                                   @RequestParam(name = "pageRef", required = false)
                                                   String pageRef,
                                                   @Parameter(description = "Storage id of a section of the page")
                                                   @RequestParam(name = "containerId", required = false)
                                                   String containerId) {
    if (siteId == null && pageRef == null) {
      return ResponseEntity.badRequest().cacheControl(CACHE_CONTROL).build();
    }
    try {
      boolean uploadedVideos = siteId == null ?
                                              contentBlockUploadedVideoService.hasUploadedVideoInPage(pageRef,
                                                                                                      containerId,
                                                                                                      RestUtils.getCurrentUserAclIdentity()) :
                                              contentBlockUploadedVideoService.hasUploadedVideoInSite(siteId,
                                                                                                      RestUtils.getCurrentUserAclIdentity());
      return ResponseEntity.ok().cacheControl(CACHE_CONTROL).body(uploadedVideos);
    } catch (ObjectNotFoundException e) {
      return ResponseEntity.status(HttpStatus.NOT_FOUND).cacheControl(CACHE_CONTROL).build();
    }
  }

  @GetMapping(path = "{name}", produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Retrieves a block", method = "GET",
             description = "Retrieves the settings of a block, with its texts in one language, or in every language when read for edition")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "304", description = "Not modified"),
    @ApiResponse(responseCode = "403", description = "The block is read for edition by a user who may not edit it"),
    @ApiResponse(responseCode = "404", description = "The block does not exist or is not visible to the user"),
  })
  public ResponseEntity<ContentBlockRestEntity> getBlock(
                                                         WebRequest request,
                                                         @Parameter(description = "Block name", required = true)
                                                         @PathVariable("name")
                                                         String name,
                                                         @Parameter(description = "Language of the texts")
                                                         @RequestParam(name = "lang", required = false)
                                                         String lang,
                                                         @Parameter(description = "Whether to retrieve every language of each text, as stored")
                                                         @RequestParam(name = "edit", required = false, defaultValue = "false")
                                                         boolean edit) {
    try {
      ContentBlockView block = edit ? contentBlockService.getBlockForEdit(name, RestUtils.getCurrentUserAclIdentity()) :
                                    contentBlockService.getBlockView(name, lang, RestUtils.getCurrentUserAclIdentity());
      String eTag = String.valueOf(block.hashCode());
      if (request.checkNotModified(eTag)) {
        return ResponseEntity.status(HttpStatus.NOT_MODIFIED).cacheControl(CACHE_CONTROL).build();
      }
      return ResponseEntity.ok().cacheControl(CACHE_CONTROL).eTag(eTag).body(toRestEntity(block));
    } catch (ObjectNotFoundException e) {
      return ResponseEntity.status(HttpStatus.NOT_FOUND).cacheControl(CACHE_CONTROL).build();
    } catch (IllegalAccessException e) {
      return ResponseEntity.status(HttpStatus.FORBIDDEN).cacheControl(CACHE_CONTROL).build();
    }
  }

  @GetMapping(path = "{name}/consentItems", produces = MediaType.APPLICATION_JSON_VALUE)
  @Secured("users")
  @Operation(summary = "Lists what a Cookie Consent can cover", method = "GET",
             description = "Lists the embedded contents a Cookie Consent can cover and the site it belongs to, for a user who may edit it")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "403", description = "The user may not edit the block"),
    @ApiResponse(responseCode = "404", description = "No Cookie Consent visible to the user has this name"),
  })
  public ResponseEntity<SiteConsentItems> getConsentItems(
                                                          @Parameter(description = "Block name", required = true)
                                                          @PathVariable("name")
                                                          String name) {
    try {
      return ResponseEntity.ok()
                           .cacheControl(CACHE_CONTROL)
                           .body(contentBlockService.getConsentItems(name, RestUtils.getCurrentUserAclIdentity()));
    } catch (ObjectNotFoundException e) {
      return ResponseEntity.status(HttpStatus.NOT_FOUND).cacheControl(CACHE_CONTROL).build();
    } catch (IllegalAccessException e) {
      return ResponseEntity.status(HttpStatus.FORBIDDEN).cacheControl(CACHE_CONTROL).build();
    }
  }

  @PutMapping(path = "{name}", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
  @Secured("users")
  @Operation(summary = "Saves a block", method = "PUT", description = "Saves the settings of a block, with every language of each text")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "400", description = "The settings are not the ones the block type accepts: the body is a message code"),
    @ApiResponse(responseCode = "403", description = "The user may not edit the block"),
    @ApiResponse(responseCode = "404", description = "The block does not exist or is not visible to the user"),
    @ApiResponse(responseCode = "409", description = "Another save of the block is in progress: the body is a message code"),
  })
  public ResponseEntity<Object> saveBlock(
                                          @Parameter(description = "Block name", required = true)
                                          @PathVariable("name")
                                          String name,
                                          @RequestBody
                                          ContentBlockRestEntity block) {
    try {
      ContentBlockView savedBlock = contentBlockService.saveBlock(name, block.getSettings(), RestUtils.getCurrentUserAclIdentity());
      return ResponseEntity.ok().cacheControl(CACHE_CONTROL).body(toRestEntity(savedBlock));
    } catch (ObjectNotFoundException e) {
      return ResponseEntity.status(HttpStatus.NOT_FOUND).cacheControl(CACHE_CONTROL).build();
    } catch (IllegalAccessException e) {
      return ResponseEntity.status(HttpStatus.FORBIDDEN).cacheControl(CACHE_CONTROL).build();
    } catch (IllegalArgumentException e) {
      return ResponseEntity.badRequest().cacheControl(CACHE_CONTROL).contentType(MediaType.TEXT_PLAIN).body(e.getMessage());
    } catch (ContentBlockSaveInProgressException e) {
      return ResponseEntity.status(HttpStatus.CONFLICT)
                           .cacheControl(CACHE_CONTROL)
                           .contentType(MediaType.TEXT_PLAIN)
                           .body(ContentBlockSaveInProgressException.MESSAGE_CODE);
    }
  }

  private ContentBlockRestEntity toRestEntity(ContentBlockView block) {
    return new ContentBlockRestEntity(block.name(),
                                      block.type(),
                                      block.scope() == null ? null : block.scope().name(),
                                      block.settings(),
                                      block.canEdit(),
                                      block.lastModified());
  }

}
