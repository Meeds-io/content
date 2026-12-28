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
package io.meeds.content.newsletter.service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.UserPortalConfigService;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.services.security.Identity;
import org.exoplatform.web.security.sso.SSOHelper;

import io.meeds.content.activitylist.model.ActivityListItemNumbers;
import io.meeds.content.activitylist.model.ActivityListSelection;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterCampaignReading;
import io.meeds.content.newsletter.model.NewsletterContentLinkReader;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterDeliveryStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;
import io.meeds.content.newsletter.util.NewsletterAddressUtils;
import io.meeds.content.newsletter.util.NewsletterContentLinkUtils;
import io.meeds.content.newsletter.util.NewsletterEmailSlotUtils;

/**
 * The web page of a campaign: what its email showed, to those who may still
 * read it. A campaign someone may not read and one that does not exist are
 * told apart nowhere.
 */
@Service
@Profile("layout")
public class NewsletterCampaignPageService {

  private static final String       PORTAL     = "/portal";

  private static final String       LOGIN_PATH = PORTAL + "/login";

  @Autowired
  private NewsletterService         newsletterService;

  @Autowired
  private NewsletterStorage         newsletterStorage;

  @Autowired
  private NewsletterCampaignStorage newsletterCampaignStorage;

  @Autowired
  private NewsletterDeliveryStorage newsletterDeliveryStorage;

  @Autowired
  private NewsletterDeliveryChecker newsletterDeliveryChecker;

  @Autowired
  private UserPortalConfigService   userPortalConfigService;

  @Autowired
  private UserACL                   userAcl;

  @Autowired(required = false)
  private SSOHelper                 ssoHelper;

  /**
   * @param  address                 the newsletter's address
   * @param  day                     what names the campaign, as its address
   *                                   writes it, null for the latest
   * @param  username                the reader, null or the anonymous user name
   *                                   for a visitor who is not signed in
   * @return                         the campaign as that reader gets it
   * @throws ObjectNotFoundException when it does not exist or the reader may
   *                                   not read it
   */
  public NewsletterCampaignReading getCampaign(String address, String day, String username) throws ObjectNotFoundException {
    List<NewsletterCampaign> readable = newsletterService.getReadableCampaigns(address, username);
    NewsletterCampaign campaign = find(readable, day);
    Newsletter newsletter = campaign == null ? null : newsletterStorage.getNewsletter(campaign.newsletterId());
    NewsletterEmailContent email = newsletter == null ? null : newsletterCampaignStorage.getEmail(campaign.id());
    if (email == null) {
      throw new ObjectNotFoundException(String.format("No campaign %s of newsletter %s to read", day, address));
    }
    // A campaign still being sent is listed on its own page only
    List<NewsletterCampaign> listed = readable.stream().filter(c -> c.status() == CampaignStatus.SENT || c.id() == campaign.id()).toList();
    return new NewsletterCampaignReading(newsletter.name(), campaign, toPage(campaign.id(), email, username), listed);
  }

  /**
   * Where a campaign's address leads. It is always a site's page, never the
   * global site's: there, the newsletter's address could name another page.
   *
   * @param  address  the newsletter's address
   * @param  day      what names the campaign, as its address writes it, null
   *                    for the latest
   * @param  username the visitor, null or the anonymous user name for one who
   *                    is not signed in
   * @return          the page of the user's default site; for a visitor who is
   *                  not signed in, the public site's when they may read the
   *                  campaign there, else the login, which leads back to it
   */
  public String getPageAddress(String address, String day, String username) {
    if (!userAcl.isAnonymousUser(username)) {
      PortalConfig site = userPortalConfigService.getDefaultSite(username);
      boolean named = site != null && PortalConfig.PORTAL_TYPE.equalsIgnoreCase(site.getType());
      return toPagePath(named ? site.getName() : userPortalConfigService.getMetaPortal(), address, day);
    }
    PortalConfig publicSite = userPortalConfigService.getDefaultSite(null);
    if (publicSite != null && find(newsletterService.getReadableCampaigns(address, username), day) != null) {
      return toPagePath(publicSite.getName(), address, day);
    }
    return toLoginPath(toPagePath(userPortalConfigService.getMetaPortal(), address, day));
  }

  private static NewsletterCampaign find(List<NewsletterCampaign> campaigns, String day) {
    return campaigns.stream()
                    .filter(campaign -> day == null || NewsletterAddressUtils.toCampaignDay(campaign.campaignDate(), campaign.dateSuffix()).equals(day))
                    .findFirst()
                    .orElse(null);
  }

  private static String toPagePath(String siteName, String address, String day) {
    return PORTAL + "/" + siteName + NewsletterAddressUtils.CAMPAIGNS_PATH + address + (day == null ? "" : "/" + day);
  }

  private String toLoginPath(String pagePath) {
    boolean sso = ssoHelper != null && ssoHelper.isSSOEnabled() && ssoHelper.skipJSPRedirection();
    return (sso ? PORTAL + ssoHelper.getSSORedirectURLSuffix() : LOGIN_PATH) + "?initialURI=" + URLEncoder.encode(pagePath, StandardCharsets.UTF_8);
  }

  /** Each link's title as an email to that reader shows it, the numbers of now, no link to the page itself */
  private String toPage(long campaignId, NewsletterEmailContent email, String username) {
    List<NewsletterContentLinkReader> readers = newsletterDeliveryStorage.getLinkReaders(campaignId);
    boolean isPublic = newsletterStorage.getCampaignAudience(campaignId).stream().anyMatch(entry -> entry.kind() == NewsletterAudienceKind.PUBLIC);
    Identity identity = isPublic ? null : userAcl.getUserIdentity(username);
    NewsletterEmailContent shown = identity == null ? NewsletterContentLinkUtils.toAnyoneEmail(email, readers)
                                                    : NewsletterContentLinkUtils.toUserEmail(email, readers, identity);
    Map<ActivityListSelection, ActivityListItemNumbers> numbers =
                                                              newsletterCampaignStorage.getPageNumbers(campaignId,
                                                                                                       () -> newsletterDeliveryChecker.readPageNumbers(campaignId));
    NewsletterEmailContent page = NewsletterEmailSlotUtils.withPageLink(NewsletterEmailSlotUtils.withNumbers(shown, numbers::get), null);
    return NewsletterEmailSlotUtils.withUnsubscribeLink(page, null, false).html();
  }

}
