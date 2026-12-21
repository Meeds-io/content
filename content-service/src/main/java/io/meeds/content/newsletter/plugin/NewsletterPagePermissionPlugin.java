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
package io.meeds.content.newsletter.plugin;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.services.security.Identity;

import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.service.NewsletterDesignService;
import io.meeds.content.newsletter.service.NewsletterPageMarker;
import io.meeds.content.newsletter.service.NewsletterService;
import io.meeds.content.newsletter.service.NewsletterSiteService;
import io.meeds.portal.plugin.PagePermissionPlugin;

import jakarta.annotation.PostConstruct;

/**
 * Answers the page checks of the module's site, and of no other site. A page
 * named after a newsletter ({@code nl<id>}, up to its first {@code _}: its
 * live, pending and retired pages) is viewed and edited by the newsletter's
 * managers; a manager's draft of its live page ({@code <live page>_draft_<user>},
 * the live page as the newsletter records it) by its owner alone, while they
 * manage the newsletter; any other page of the site by no one but the
 * administrators UserACL admits first. A page of a newsletter is written only
 * inside the module's marker for that newsletter, administrators included; a
 * draft by its owner. A content recorded under a newsletter's page is written
 * inside that marker too, and outside it only when it is recorded under the
 * live page and no live window names it (a manager's draft's own content), by
 * the newsletter's managers.
 */
@Component
public class NewsletterPagePermissionPlugin implements PagePermissionPlugin {

  static final String             PAGE_PREFIX     = "nl";

  static final String             DRAFT_SEPARATOR = "_draft_";

  @Autowired
  private UserACL                 userAcl;

  @Autowired
  private NewsletterSiteService   newsletterSiteService;

  @Autowired
  private NewsletterService       newsletterService;

  @Autowired
  private NewsletterDesignService newsletterDesignService;

  @Autowired
  private NewsletterPageMarker    newsletterPageMarker;

  @PostConstruct
  public void init() {
    userAcl.addPagePermissionPlugin(this);
  }

  @Override
  public boolean isClaimed(String siteType, String siteName) {
    return newsletterSiteService.isModuleSite(siteType, siteName);
  }

  @Override
  public boolean hasAccessPermission(PageKey pageKey, Identity identity) {
    return isGranted(pageKey.getName(), identity);
  }

  @Override
  public boolean hasEditPermission(PageKey pageKey, Identity identity) {
    return isGranted(pageKey.getName(), identity);
  }

  @Override
  public boolean hasWritePermission(PageKey pageKey, Identity identity) {
    String pageName = pageKey.getName();
    long newsletterId = getNewsletterId(pageName);
    if (newsletterId == 0) {
      return false;
    } else if (pageName.contains(DRAFT_SEPARATOR)) {
      return isDraftOwner(newsletterId, pageName, identity);
    } else {
      return newsletterPageMarker.isMarked(newsletterId);
    }
  }

  /**
   * A setting a window of the live page names changes only inside the
   * module's marker, for everyone. So does a setting recorded under a pending
   * or retired page, or under a page whose record is gone: the page its name
   * carries the newsletter's id of, and no other. Any other setting recorded
   * under the live page is a manager's draft's own, a copy or a first
   * setting, which the draft's renders record under the live page: its
   * managers write it. A setting recorded under any other page of the site is
   * nobody's.
   */
  @Override
  public boolean hasContentEditPermission(PageKey pageKey, String contentType, String contentName, Identity identity) {
    String pageName = pageKey.getName();
    long newsletterId = getNewsletterId(pageName);
    if (newsletterId == 0) {
      return false;
    } else if (newsletterPageMarker.isMarked(newsletterId)) {
      return true;
    }
    NewsletterDesign design = newsletterDesignService.getDesign(newsletterId);
    return design != null
           && pageName.equals(design.pageName())
           && !isAnonymous(identity)
           && !newsletterDesignService.isLiveSetting(newsletterId, contentType, contentName)
           && newsletterService.canManage(newsletterId, identity.getUserId());
  }

  private boolean isGranted(String pageName, Identity identity) {
    long newsletterId = getNewsletterId(pageName);
    if (newsletterId == 0 || isAnonymous(identity)) {
      return false;
    } else if (pageName.contains(DRAFT_SEPARATOR)) {
      return isDraftOwner(newsletterId, pageName, identity);
    } else {
      return newsletterService.canManage(newsletterId, identity.getUserId());
    }
  }

  /**
   * The owner is the whole remainder after the recorded live page's name and
   * the separator, compared exactly: a username holding {@code _} never
   * matches the end of another one's.
   */
  private boolean isDraftOwner(long newsletterId, String pageName, Identity identity) {
    if (isAnonymous(identity)) {
      return false;
    }
    NewsletterDesign design = newsletterDesignService.getDesign(newsletterId);
    return design != null
           && StringUtils.isNotBlank(design.pageName())
           && pageName.equals(design.pageName() + DRAFT_SEPARATOR + identity.getUserId())
           && newsletterService.canManage(newsletterId, identity.getUserId());
  }

  private boolean isAnonymous(Identity identity) {
    return identity == null || userAcl.isAnonymousUser(identity);
  }

  /**
   * @return the id a page name carries ({@code nl<id>} up to its first
   *         {@code _}), 0 for a name carrying none
   */
  static long getNewsletterId(String pageName) {
    if (pageName == null || !pageName.startsWith(PAGE_PREFIX)) {
      return 0;
    }
    int end = pageName.indexOf('_');
    String id = end < 0 ? pageName.substring(PAGE_PREFIX.length()) : pageName.substring(PAGE_PREFIX.length(), end);
    if (id.isEmpty() || id.length() > 18 || !StringUtils.isNumeric(id)) {
      return 0;
    }
    return Long.parseLong(id);
  }

}
