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

import java.net.URI;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.social.rest.api.RestUtils;

import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterCampaignReading;
import io.meeds.content.newsletter.rest.model.NewsletterCampaignDayRestEntity;
import io.meeds.content.newsletter.rest.model.NewsletterCampaignPageRestEntity;
import io.meeds.content.newsletter.service.NewsletterCampaignPageService;
import io.meeds.content.newsletter.util.NewsletterAddressUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

/** With no sign-in: anyone reads a Public campaign, and the service refuses the others alike */
@RestController
@RequestMapping("newsletters/campaigns")
@Profile("layout")
@Tag(name = "/content/rest/newsletters/campaigns", description = "Reading the campaigns of a newsletter")
public class NewsletterCampaignPageRest {

  private static final CacheControl     NO_STORE = CacheControl.noStore().cachePrivate();

  @Autowired
  private NewsletterCampaignPageService newsletterCampaignPageService;

  @GetMapping(path = "by-address/{address}", produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Reads the latest campaign of a newsletter",
             method = "GET",
             description = "Returns the latest campaign the user reads, with the list of those they read.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "404", description = "No campaign of that newsletter exists that the user may read"),
  })
  public ResponseEntity<NewsletterCampaignPageRestEntity> getLatestCampaign(@Parameter(description = "Newsletter address", required = true) @PathVariable("address") String address) {
    return read(address, null);
  }

  @GetMapping(path = "by-address/{address}/{day}", produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Reads a campaign of a newsletter",
             method = "GET",
             description = "Returns the campaign as the user gets it, with the list of those they read.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "404", description = "The campaign does not exist or the user may not read it"),
  })
  public ResponseEntity<NewsletterCampaignPageRestEntity> getCampaign(@Parameter(description = "Newsletter address", required = true) @PathVariable("address") String address,
                                                                      @Parameter(description = "Date of the campaign, then -2, -3... for the next ones of a day", required = true) @PathVariable("day") String day) {
    return read(address, day);
  }

  @GetMapping("open/{address}")
  @Operation(summary = "Opens the latest campaign of a newsletter",
             method = "GET",
             description = "Redirects to its page in the site the user opens it in, or to the login.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "302", description = "Redirected"),
    @ApiResponse(responseCode = "404", description = "The address is not one of a newsletter"),
  })
  public ResponseEntity<Void> openLatestCampaign(@Parameter(description = "Newsletter address", required = true) @PathVariable("address") String address) {
    return open(address, null);
  }

  @GetMapping("open/{address}/{day}")
  @Operation(summary = "Opens a campaign of a newsletter",
             method = "GET",
             description = "Redirects to its page in the site the user opens it in, or to the login.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "302", description = "Redirected"),
    @ApiResponse(responseCode = "404", description = "The address is not one of a campaign"),
  })
  public ResponseEntity<Void> openCampaign(@Parameter(description = "Newsletter address", required = true) @PathVariable("address") String address,
                                           @Parameter(description = "Date of the campaign, then -2, -3... for the next ones of a day", required = true) @PathVariable("day") String day) {
    return open(address, day);
  }

  private ResponseEntity<NewsletterCampaignPageRestEntity> read(String address, String day) {
    try {
      NewsletterCampaignReading reading = newsletterCampaignPageService.getCampaign(address, day, RestUtils.getCurrentUser());
      return ResponseEntity.ok()
                           .cacheControl(NO_STORE)
                           .body(new NewsletterCampaignPageRestEntity(reading.newsletterName(),
                                                                      toDay(reading.campaign()).day(),
                                                                      reading.html(),
                                                                      reading.campaigns().stream().map(NewsletterCampaignPageRest::toDay).toList()));
    } catch (ObjectNotFoundException _) {
      return ResponseEntity.notFound().cacheControl(NO_STORE).build();
    }
  }

  private ResponseEntity<Void> open(String address, String day) {
    if (!NewsletterAddressUtils.isCampaignPath(address, day)) {
      return ResponseEntity.notFound().cacheControl(NO_STORE).build();
    }
    return ResponseEntity.status(HttpStatus.FOUND)
                         .cacheControl(NO_STORE)
                         .location(URI.create(newsletterCampaignPageService.getPageAddress(address, day, RestUtils.getCurrentUser())))
                         .build();
  }

  private static NewsletterCampaignDayRestEntity toDay(NewsletterCampaign campaign) {
    return new NewsletterCampaignDayRestEntity(NewsletterAddressUtils.toCampaignDay(campaign.campaignDate(), campaign.dateSuffix()),
                                               campaign.campaignDate(),
                                               campaign.dateSuffix());
  }

}
