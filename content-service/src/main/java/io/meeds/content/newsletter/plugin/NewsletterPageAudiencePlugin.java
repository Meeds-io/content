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

import java.time.Instant;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterDetails;
import io.meeds.content.newsletter.service.NewsletterLayout;
import io.meeds.content.newsletter.service.NewsletterRecipientsService;
import io.meeds.content.newsletter.service.NewsletterService;
import io.meeds.content.newsletter.service.NewsletterSiteService;
import io.meeds.content.newsletter.service.NewsletterTemplateService;
import io.meeds.content.newsletter.storage.NewsletterDesignStorage;
import io.meeds.layout.model.AudienceAccess;
import io.meeds.layout.model.RecipientsAccess;
import io.meeds.layout.plugin.PageAudiencePlugin;
import io.meeds.layout.service.LayoutDraftService;

/**
 * A newsletter's page shows its managers what its recipients get: the items
 * every user recipient can open, or, for a Public newsletter, what the one
 * who answers for its content can open. It answers only for a newsletter's
 * live page, and for the requester's draft of it while the design lock in
 * force names the requester. A requester who manages the newsletter gets
 * that view; one who no longer does, as the AI introduction written as a
 * former manager asks, gets on the live page only what is open to all
 * users, never the page's own permissions, which open every space to its
 * administrators. To anyone else, nothing.
 */
@Service
@Profile("layout")
public class NewsletterPageAudiencePlugin implements PageAudiencePlugin {

  /** Every user recipient inside no space: only what is open to all users is listed */
  private static final RecipientsAccess NO_SPACE = spaceId -> false;

  @Autowired
  private NewsletterSiteService       newsletterSiteService;

  @Autowired
  private NewsletterDesignStorage     newsletterDesignStorage;

  @Autowired
  private NewsletterService           newsletterService;

  @Autowired
  private NewsletterRecipientsService newsletterRecipientsService;

  @Autowired
  private IdentityManager             identityManager;

  @Override
  public AudienceAccess getAudienceAccess(PageKey pageKey, String username) {
    // A page whose name is no newsletter's is answered before any read: the
    // plugin is asked for every page that shows a list
    long newsletterId = pageKey == null ? 0 : NewsletterLayout.getNewsletterId(pageKey.getName());
    if (newsletterId <= 0 || StringUtils.isBlank(username)) {
      return null;
    }
    String siteName = newsletterSiteService.getSiteName();
    if (StringUtils.isBlank(siteName) || !SiteKey.portal(siteName).equals(pageKey.getSite())) {
      return null;
    }
    NewsletterDesign design = newsletterDesignStorage.getDesign(newsletterId);
    if (design == null || StringUtils.isBlank(design.pageName())) {
      return null;
    }
    PageKey livePage = new PageKey(pageKey.getSite(), design.pageName());
    boolean draft = LayoutDraftService.draftPageKey(livePage, username).equals(pageKey);
    if (!draft && !livePage.equals(pageKey)) {
      return null;
    } else if (draft && !isLockedBy(design, username)) {
      return null;
    }
    NewsletterDetails details;
    try {
      details = newsletterService.getNewsletter(newsletterId, username);
    } catch (ObjectNotFoundException e) {
      // No recipient's view to one who does not manage it: what all users open
      return draft ? null : AudienceAccess.everyUserRecipient(NO_SPACE);
    }
    Newsletter newsletter = details.newsletter();
    if (newsletter.audienceType() == NewsletterAudienceType.PUBLIC) {
      // What the one who answers for its content can open: the editing
      // manager in the builder, the last one who saved it on the live page
      return AudienceAccess.editor(draft ? username : getLastEditor(newsletter, username));
    }
    return AudienceAccess.everyUserRecipient(newsletterRecipientsService.getRecipientsAccess(details.audience()));
  }

  private boolean isLockedBy(NewsletterDesign design, String username) {
    Identity identity = identityManager.getOrCreateUserIdentity(username);
    return identity != null
           && design.isLocked(Instant.now().minus(NewsletterTemplateService.LOCK_STALE_AFTER))
           && StringUtils.equals(identity.getId(), String.valueOf(design.designLockedBy()));
  }

  /**
   * @return the last manager who saved the design, the requester before the
   *         first Save
   */
  private String getLastEditor(Newsletter newsletter, String username) {
    Identity lastEditor = newsletter.lastEditorId() > 0 ? identityManager.getIdentity(String.valueOf(newsletter.lastEditorId())) : null;
    return lastEditor == null || StringUtils.isBlank(lastEditor.getRemoteId()) ? username : lastEditor.getRemoteId();
  }

}
