/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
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
package io.meeds.content.link.rest;

import java.io.IOException;
import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.ResponseEntity.BodyBuilder;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.server.ResponseStatusException;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.file.model.FileItem;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.rest.api.RestUtils;

import io.meeds.content.link.model.Link;
import io.meeds.content.link.model.LinkSetting;
import io.meeds.content.link.rest.model.LinkSettingRestEntity;
import io.meeds.content.link.rest.util.LinkEntityBuilder;
import io.meeds.content.link.service.LinkService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("links")
@Tag(name = "/content/rest/links", description = "Managing links for Links Application")
public class LinkRest {

  // The response depends on the reader: a shared cache must not store it,
  // while the reader's browser keeps revalidating it with its ETag
  private static final CacheControl PRIVATE_REVALIDATED = CacheControl.noCache().cachePrivate();

  @Autowired
  private LinkService linkService;

  @GetMapping(path = "{name}", produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Retrieves a link application settings with associated links", description = "Retrieves a link application settings with associated links", method = "GET")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "304", description = "Not modified"),
    @ApiResponse(responseCode = "401", description = "Unauthorized"),
    @ApiResponse(responseCode = "404", description = "Resource not found"), })
  public ResponseEntity<LinkSettingRestEntity> getLinkSetting(
                                                              WebRequest request,
                                                              @Parameter(description = "Link name", required = true)
                                                              @PathVariable("name")
                                                              String name,
                                                              @Parameter(description = "User language", required = false)
                                                              @RequestParam(name = "lang", required = false)
                                                              String lang) {
    try {
      LinkSetting linkSetting = linkService.getLinkSettingByName(name, lang, RestUtils.getCurrentUserAclIdentity());
      if (linkSetting == null) {
        return ResponseEntity.notFound().build();
      }
      LinkSettingRestEntity linkSettingEntity = getLinkSettingEntity(linkSetting, lang);
      String eTag = String.valueOf(linkSettingEntity.hashCode());
      if (request.checkNotModified(eTag)) {
        return ResponseEntity.status(HttpStatus.NOT_MODIFIED)
                             .cacheControl(PRIVATE_REVALIDATED)
                             .eTag(eTag)
                             .build();
      } else {
        return ResponseEntity.ok()
                             .cacheControl(PRIVATE_REVALIDATED)
                             .eTag(eTag)
                             .body(linkSettingEntity);
      }
    } catch (IllegalAccessException e) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
  }

  @PutMapping(path = "{name}", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
  @Secured("users")
  @Operation(summary = "Saves a link application settings with associated links", description = "Saves a link application settings with associated links", method = "GET")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "401", description = "Unauthorized"),
  })
  public LinkSettingRestEntity saveLinkSetting(
                                               WebRequest request,
                                               @Parameter(description = "Link name", required = true)
                                               @PathVariable("name")
                                               String name,
                                               @RequestBody
                                               LinkSettingRestEntity linkSettingEntity) {
    try {
      LinkSetting linkSetting = LinkEntityBuilder.toLinkSetting(linkSettingEntity);
      List<Link> linksToSave = LinkEntityBuilder.toLinks(linkSettingEntity);
      linkSetting = linkService.saveLinkSetting(linkSetting,
                                                linksToSave,
                                                linkSettingEntity.isShowAgain(),
                                                RestUtils.getCurrentUserAclIdentity());
      return getLinkSettingEntity(linkSetting, null);
    } catch (IllegalAccessException e) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, e.getMessage());
    } catch (ObjectNotFoundException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
    }
  }

  @GetMapping(path = "{name}/{id}/icon")
  @Operation(summary = "Gets a link icon specified by setting name and link id", method = "GET", description = "Gets a link icon specified by setting name and link id")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "304", description = "Not modified"),
    @ApiResponse(responseCode = "401", description = "Unauthorized"),
    @ApiResponse(responseCode = "404", description = "Resource not found"), })
  public ResponseEntity<InputStreamResource> getLinkIcon(
                                                         WebRequest request,
                                                         @Parameter(description = "Link name", required = true)
                                                         @PathVariable("name")
                                                         String name,
                                                         @Parameter(description = "Link id", required = true)
                                                         @PathVariable("id")
                                                         long id) {
    try {
      LinkSetting linkSetting = linkService.getLinkSettingByName(name, null, RestUtils.getCurrentUserAclIdentity());
      if (linkSetting == null) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
      }
      String eTag = String.valueOf(linkSetting.hashCode());
      if (request.checkNotModified(eTag)) {
        return ResponseEntity.status(HttpStatus.NOT_MODIFIED).build();
      } else {
        FileItem iconFile = linkService.getLinkIconFile(linkSetting.getName(), id);
        if (iconFile == null) {
          return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        } else {
          BodyBuilder builder = ResponseEntity.ok();
          // Serve the icon with its original content type (e.g. image/svg+xml)
          // instead of a hardcoded one, otherwise the browser can't render
          // formats such as SVG.
          return builder.contentType(getIconMediaType(iconFile))
                        .lastModified(linkSetting.getLastModified())
                        .eTag(eTag)
                        .body(new InputStreamResource(iconFile.getAsStream()));
        }
      }
    } catch (IllegalAccessException e) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, e.getMessage());
    } catch (IOException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
    }
  }

  private MediaType getIconMediaType(FileItem iconFile) {
    String mimeType = iconFile.getFileInfo() == null ? null : iconFile.getFileInfo().getMimetype();
    if (StringUtils.isBlank(mimeType)) {
      return MediaType.IMAGE_PNG;
    }
    try {
      return MediaType.parseMediaType(mimeType);
    } catch (Exception e) {
      return MediaType.IMAGE_PNG;
    }
  }

  private LinkSettingRestEntity getLinkSettingEntity(LinkSetting linkSetting, String lang) {
    List<Link> links = linkService.getLinks(linkSetting.getName(), lang, true);
    LinkSettingRestEntity linkSettingEntity = LinkEntityBuilder.build(linkSetting, links);
    Identity identity = RestUtils.getCurrentUserAclIdentity();
    linkSettingEntity.getLinks()
                     .forEach(link -> link.setUnavailable(!linkService.isLinkTargetAvailable(linkSetting, link.getUrl(), identity)));
    linkSettingEntity.setHidden(linkService.isHidden(linkSetting, RestUtils.getCurrentUser()));
    linkSettingEntity.setHiddenByUsers(linkService.isHiddenByUsers(linkSetting, identity));
    return linkSettingEntity;
  }

}
