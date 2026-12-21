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

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.navigation.NodeData;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterDesignLock;
import io.meeds.content.newsletter.model.NewsletterDesignOpening;
import io.meeds.content.newsletter.storage.NewsletterDesignStorage;
import io.meeds.layout.model.ApplicationSettingsContext;

/**
 * A newsletter's design in the page builder. A manager edits a draft of the
 * newsletter's page that the module makes for them, under the design lock:
 * one manager at a time, the lock naming the opening whose draft a Save
 * publishes. It writes through the layout add-on's Services, so it exists
 * only where that add-on runs.
 */
@Service
@Profile("layout")
public class NewsletterBuilderService {

  private static final Log        LOG = ExoLogger.getLogger(NewsletterBuilderService.class);

  @Autowired
  private NewsletterDesignStorage newsletterDesignStorage;

  @Autowired
  private NewsletterDesignWriter  newsletterDesignWriter;

  @Autowired
  private NewsletterService       newsletterService;

  @Autowired
  private NewsletterSiteService   newsletterSiteService;

  @Autowired
  private NewsletterLayout        newsletterLayout;

  @Autowired
  private NewsletterPageMarker    newsletterPageMarker;

  @Autowired
  private NewsletterDesignContent newsletterDesignContent;

  @Autowired
  private IdentityManager         identityManager;

  /**
   * Opens the page builder on a newsletter's design: the requester takes the
   * design lock under a new opening, then, outside any transaction, the draft
   * they left and, on a take-over, the previous holder's are deleted with
   * the content they alone hold, a fresh draft of the newsletter's node and
   * page is made for the requester, and each setting its windows name is
   * copied for the draft. A step that fails deletes the draft and its copies
   * and releases the lock, if it still names this opening.
   *
   * @param  newsletterId                        the newsletter
   * @param  takeOver                            whether the requester
   *                                               confirmed taking the lock
   *                                               over from the manager
   *                                               editing the design
   * @param  username                            the requester
   * @return                                     the opening, with the draft
   *                                             node the page builder loads
   * @throws ObjectNotFoundException             when the requester does not
   *                                               manage the newsletter
   * @throws IllegalAccessException              when a window names a setting
   *                                               the requester may not read
   * @throws NewsletterDesignLockedException     when another manager is
   *                                               editing the design and the
   *                                               take-over is not confirmed
   * @throws NewsletterDesignConflictException   when the newsletter has no
   *                                               design, when its design is
   *                                               being published, or when
   *                                               another opening replaced
   *                                               this one meanwhile
   * @throws NewsletterRendererNotReadyException when an application of the
   *                                               page cannot be called yet
   */
  public NewsletterDesignOpening openDesign(long newsletterId,
                                            boolean takeOver,
                                            String username) throws ObjectNotFoundException,
                                                             IllegalAccessException,
                                                             NewsletterDesignConflictException,
                                                             NewsletterRendererNotReadyException {
    newsletterService.getNewsletter(newsletterId, username);
    NewsletterDesign design = newsletterDesignStorage.getDesign(newsletterId);
    if (design == null || StringUtils.isBlank(design.pageName()) || design.nodeId() == 0) {
      throw new NewsletterDesignConflictException(String.format("Newsletter %s has no design to edit", newsletterId));
    }
    Instant now = Instant.now();
    Instant staleBefore = now.minus(NewsletterTemplateService.LOCK_STALE_AFTER);
    long identityId = Long.parseLong(identityManager.getOrCreateUserIdentity(username).getId());
    if (!takeOver && isLockedByAnother(design, identityId, staleBefore)) {
      throw lockedByAnother(design);
    }
    PageKey livePage = new PageKey(SiteKey.portal(newsletterSiteService.getSiteName()), design.pageName());
    newsletterDesignContent.requireReadyRenderers(newsletterLayout.getWindows(livePage, username));

    String opening = UUID.randomUUID().toString();
    if (!newsletterDesignWriter.openDesign(new NewsletterDesignLock(newsletterId, identityId, opening, takeOver, staleBefore, now))) {
      NewsletterDesign current = newsletterDesignStorage.getDesign(newsletterId);
      if (!takeOver && current != null && isLockedByAnother(current, identityId, staleBefore)) {
        throw lockedByAnother(current);
      }
      throw new NewsletterDesignConflictException(String.format("The design of newsletter %s can't be opened now", newsletterId));
    }
    boolean opened = false;
    try {
      newsletterDesignContent.discardDraft(newsletterId, livePage, design.nodeId(), username, username);
      if (design.designLockedBy() > 0 && design.designLockedBy() != identityId) {
        // The manager whose lock this opening replaced, as read before it
        newsletterDesignContent.discardDraftOf(newsletterId, livePage, design.nodeId(), design.designLockedBy(), username);
      }
      NodeData draftNode = newsletterPageMarker.runMarked(newsletterId, () -> newsletterLayout.createDraft(design.nodeId(), username));
      List<ApplicationSettingsContext> windows = newsletterLayout.getDraftWindows(livePage, username);
      newsletterDesignContent.requireReadyRenderers(windows);
      newsletterDesignContent.copySettings(newsletterId, livePage, windows, username);
      NewsletterDesign current = newsletterDesignStorage.getDesign(newsletterId);
      if (current == null || !opening.equals(current.designOpening())) {
        throw new NewsletterDesignConflictException(String.format("Another opening replaced this one on newsletter %s", newsletterId));
      }
      opened = true;
      return new NewsletterDesignOpening(opening, design.nodeId(), Long.parseLong(draftNode.getId()));
    } finally {
      if (!opened) {
        abandonOpening(newsletterId, livePage, design.nodeId(), identityId, opening, username);
      }
    }
  }

  /**
   * A failed opening leaves nothing behind: its draft goes with its copies,
   * unless the requester's own later opening replaced this one, whose draft
   * the page then is; the lock is released while it still names this opening
   */
  private void abandonOpening(long newsletterId, PageKey livePage, long nodeId, long identityId, String opening, String username) {
    try {
      NewsletterDesign current = newsletterDesignStorage.getDesign(newsletterId);
      boolean replacedByOwnOpening = current != null
                                     && current.designLockedBy() == identityId
                                     && current.designOpening() != null
                                     && !opening.equals(current.designOpening());
      if (!replacedByOwnOpening) {
        newsletterDesignContent.discardDraft(newsletterId, livePage, nodeId, username, username);
      }
      newsletterDesignWriter.releaseDesign(newsletterId, identityId, opening);
    } catch (RuntimeException e) {
      LOG.warn("The opening {} of newsletter {} could not be abandoned: its lock stays until it is stale", opening, newsletterId, e);
    }
  }

  private boolean isLockedByAnother(NewsletterDesign design, long identityId, Instant staleBefore) {
    return design.isLocked(staleBefore) && design.designLockedBy() != identityId;
  }

  private NewsletterDesignLockedException lockedByAnother(NewsletterDesign design) {
    Identity holder = identityManager.getIdentity(String.valueOf(design.designLockedBy()));
    String holderName = holder == null || holder.getProfile() == null ? null : holder.getProfile().getFullName();
    return new NewsletterDesignLockedException(String.format("The design of newsletter %s is being edited", design.newsletterId()),
                                               holderName);
  }

}
