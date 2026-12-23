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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.navigation.NodeData;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.content.activitylist.constant.ActivityListConstants;
import io.meeds.content.activitylist.model.ActivityListSettings;
import io.meeds.content.activitylist.service.ActivityListSettingsService;
import io.meeds.content.activitylist.util.ActivityListPreferenceUtils;
import io.meeds.content.newsletter.constant.NewsletterMessages;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterDesignLock;
import io.meeds.content.newsletter.model.NewsletterDesignOpening;
import io.meeds.content.newsletter.model.NewsletterDraftPage;
import io.meeds.content.newsletter.model.NewsletterDraftWindows;
import io.meeds.content.newsletter.model.NewsletterLiveSetting;
import io.meeds.content.newsletter.model.NewsletterPublication;
import io.meeds.content.newsletter.storage.NewsletterDesignStorage;
import io.meeds.content.newsletter.storage.NewsletterDraftStorage;
import io.meeds.layout.model.ApplicationSettingsContext;
import io.meeds.layout.service.PageLayoutService;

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

  /**
   * Broadcast once a Save published a newsletter's design and committed: the
   * saver as its source, the reference of the newsletter's live page as its
   * data, the page whose name carries the newsletter's id
   */
  public static final String      DESIGN_SAVED_EVENT = "newsletter.design.saved";

  private static final Log        LOG                = ExoLogger.getLogger(NewsletterBuilderService.class);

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

  @Autowired
  private NewsletterDraftStorage  newsletterDraftStorage;

  @Autowired
  private ActivityListSettingsService activityListSettingsService;

  @Autowired
  private ListenerService         listenerService;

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
   * @param  takeOverOpening                     the opening of the lock the
   *                                               requester confirmed taking
   *                                               over, as the refusal named
   *                                               it, null for none: a lock
   *                                               that changed hands since is
   *                                               refused again, naming its
   *                                               holder
   * @param  username                            the requester
   * @return                                     the opening, with the draft
   *                                             node the page builder loads
   * @throws ObjectNotFoundException             when the requester does not
   *                                               manage the newsletter
   * @throws IllegalAccessException              when a window names a setting
   *                                               the requester may not read
   * @throws NewsletterDesignLockedException     when another manager is
   *                                               editing the design and the
   *                                               take-over of their opening
   *                                               is not confirmed
   * @throws NewsletterDesignConflictException   when the newsletter was
   *                                               deleted meanwhile or has no
   *                                               design, when its design is
   *                                               being published, when its
   *                                               page changed since it was
   *                                               read or the newsletter's
   *                                               node does not point at it
   *                                               yet, when another opening
   *                                               replaced this one meanwhile,
   *                                               or while the Sweep holds the
   *                                               lock, which no opening takes
   *                                               over
   * @throws NewsletterRendererNotReadyException when an application of the
   *                                               page cannot be called yet
   */
  public NewsletterDesignOpening openDesign(long newsletterId,
                                            String takeOverOpening,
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
    // The Sweep's lock is never taken over: it is released within its run
    String takeOver = takeOverOpening == null || takeOverOpening.startsWith(NewsletterDesign.SWEEP_OPENING_PREFIX) ? null : takeOverOpening;
    if (design.isLockedBySweep(staleBefore)) {
      throw sweeping(newsletterId);
    } else if (isLockedByAnother(design, identityId, staleBefore) && !Objects.equals(design.designOpening(), takeOver)) {
      throw lockedByAnother(design);
    }
    PageKey livePage = new PageKey(SiteKey.portal(newsletterSiteService.getSiteName()), design.pageName());
    newsletterDesignContent.requireReadyRenderers(newsletterLayout.getWindows(livePage, username));

    String opening = UUID.randomUUID().toString();
    if (!newsletterDesignWriter.openDesign(new NewsletterDesignLock(newsletterId,
                                                                   design.pageName(),
                                                                   identityId,
                                                                   opening,
                                                                   takeOver,
                                                                   staleBefore,
                                                                   now))) {
      NewsletterDesign current = newsletterDesignStorage.getDesign(newsletterId);
      if (current != null && current.isLockedBySweep(staleBefore)) {
        throw sweeping(newsletterId);
      } else if (current != null
                 && isLockedByAnother(current, identityId, staleBefore)
                 && !Objects.equals(current.designOpening(), takeOver)) {
        throw lockedByAnother(current);
      }
      throw new NewsletterDesignConflictException(String.format("The design of newsletter %s can't be opened now", newsletterId));
    }
    boolean opened = false;
    try {
      // The draft is made from the page the node points at: a pick points it
      // at its page once its swap committed, and no pick swaps the page while
      // this opening holds the lock; a pick that stalled before pointing the
      // node may still point it later
      if (!newsletterLayout.isNodeOf(design.nodeId(), livePage)) {
        throw new NewsletterDesignConflictException(String.format("The node of newsletter %s doesn't point at its page yet", newsletterId));
      }
      newsletterDesignContent.discardDraft(newsletterId, livePage, design.nodeId(), username, username);
      if (design.designLockedBy() > 0 && design.designLockedBy() != identityId) {
        // The manager whose lock this opening replaced, as read before it
        newsletterDesignContent.discardDraftOf(newsletterId, livePage, design.nodeId(), design.designLockedBy(), username);
      }
      // No draft of the page is in use until this opening makes its own: what
      // any earlier one left under the live page goes, a removed window's
      // copy included
      newsletterDesignContent.deleteContentRecordedUnder(newsletterId, livePage, username, () -> isNamedByTheLock(newsletterId, opening));
      NodeData draftNode = newsletterPageMarker.runMarked(newsletterId, () -> newsletterLayout.createDraft(design.nodeId(), username));
      List<ApplicationSettingsContext> windows = newsletterLayout.getDraftWindows(livePage, username);
      newsletterDesignContent.requireReadyRenderers(windows);
      newsletterDesignContent.copySettings(newsletterId, livePage, windows, username);
      // The draft is writable by its owner as soon as it exists: what it was
      // made with is read on the live page, which only a Save or a pick
      // writes, and nothing else while this opening holds the lock
      List<ApplicationSettingsContext> liveWindows = newsletterLayout.getWindows(livePage, username);
      newsletterDraftStorage.saveDraftWindows(newsletterId, new NewsletterDraftWindows(opening, getMadePreferences(liveWindows, windows)));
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
   * Saves a newsletter's design: publishes the draft the requester edits in
   * the page builder into the newsletter's page. The lock must name the
   * requester and the opening sent, and be in force. The draft is the one
   * the requester's co-editing revision names, read as stored. Each
   * reference its windows gained since the opening is checked against the
   * requester's own rights, then each window of an application that keys its
   * content is given its setting, or a copy of the one another page holds.
   * One atomic method makes the design version odd, renews the lock and
   * records the draft's names as live; layout then publishes the draft into
   * the live page, inside the module's marker; a second atomic method makes
   * the version even, records the last editor, releases the lock and reduces
   * the record of live names. The draft is then deleted with the content no
   * page uses any more, and {@value #DESIGN_SAVED_EVENT} is broadcast.
   * <p>
   * A publication that fails leaves the version odd, the lock held and the
   * draft kept: the next Save of the same opening publishes it whole.
   *
   * @param  newsletterId                        the newsletter
   * @param  opening                             the opening whose draft is
   *                                               published
   * @param  username                            the requester
   * @throws ObjectNotFoundException             when the requester does not
   *                                               manage the newsletter
   * @throws IllegalAccessException              when a window gained a
   *                                               reference the requester has
   *                                               no right on, or names a
   *                                               setting they may not read
   * @throws IllegalArgumentException            with
   *                                               {@link NewsletterMessages#INVALID_DESIGN}
   *                                               when a window holds a value
   *                                               its application does not
   *                                               accept
   * @throws NewsletterDesignConflictException   when the lock no longer names
   *                                               the requester and that
   *                                               opening, or is no longer in
   *                                               force, when the design
   *                                               changed since the draft was
   *                                               made, or when the requester
   *                                               edits no draft of the page
   * @throws NewsletterRendererNotReadyException when an application of the
   *                                               draft cannot be called yet
   */
  public void saveDesign(long newsletterId, String opening, String username) throws ObjectNotFoundException,
                                                                             IllegalAccessException,
                                                                             NewsletterDesignConflictException,
                                                                             NewsletterRendererNotReadyException {
    newsletterService.getNewsletter(newsletterId, username);
    NewsletterDesign design = newsletterDesignStorage.getDesign(newsletterId);
    Instant now = Instant.now();
    Instant staleBefore = now.minus(NewsletterTemplateService.LOCK_STALE_AFTER);
    long identityId = Long.parseLong(identityManager.getOrCreateUserIdentity(username).getId());
    if (design == null
        || StringUtils.isBlank(design.pageName())
        || StringUtils.isBlank(opening)
        || design.designLockedBy() != identityId
        || !opening.equals(design.designOpening())
        || !design.isLocked(staleBefore)) {
      throw new NewsletterDesignConflictException(String.format("The design lock of newsletter %s no longer names this opening",
                                                                newsletterId));
    }
    // Odd while the draft is published: the version drafted when it is odd
    // already (a lock taken over a publication that stopped), else the next
    int publishingVersion = design.designDraftedVersion() | 1;
    if (design.designVersion() != design.designDraftedVersion() && design.designVersion() != publishingVersion) {
      throw new NewsletterDesignConflictException(String.format("The design of newsletter %s changed since its draft was made",
                                                                newsletterId));
    }
    PageKey livePage = new PageKey(SiteKey.portal(newsletterSiteService.getSiteName()), design.pageName());
    PageKey draftPage = newsletterLayout.getDraftPage(design.nodeId(), livePage, username);
    if (draftPage == null) {
      throw new NewsletterDesignConflictException(String.format("No draft of newsletter %s is edited by %s", newsletterId, username));
    }
    // The draft is read once: its owner writes it at any time, and what is
    // checked below is what is published
    NewsletterDraftPage draft = newsletterLayout.readDraft(livePage, draftPage, username);
    if (draft == null) {
      throw new NewsletterDesignConflictException(String.format("The draft of newsletter %s edited by %s is gone", newsletterId, username));
    }
    List<ApplicationSettingsContext> windows = draft.windows();
    newsletterDesignContent.requireReadyRenderers(windows);
    checkReferences(newsletterId, opening, windows, username);
    List<NewsletterLiveSetting> liveSettings = newsletterDesignContent.giveSettings(livePage.format(), windows, username);
    List<ApplicationSettingsContext> previousWindows = newsletterLayout.getWindows(livePage, username);

    NewsletterPublication publication = new NewsletterPublication(newsletterId,
                                                                  identityId,
                                                                  opening,
                                                                  design.designVersion(),
                                                                  publishingVersion,
                                                                  liveSettings,
                                                                  staleBefore,
                                                                  now);
    if (!newsletterDesignWriter.startPublication(publication)) {
      throw new NewsletterDesignConflictException(String.format("The design of newsletter %s changed meanwhile", newsletterId));
    }
    try {
      newsletterPageMarker.runMarked(newsletterId, () -> {
        newsletterLayout.publishDraft(livePage, draft, username);
        return null;
      });
    } catch (IllegalStateException e) {
      if (PageLayoutService.PAGE_OUTDATED_ERROR.equals(e.getMessage())) {
        // The draft no longer holds the windows read: another window of this
        // opening stored it again, or saved it, publishing and deleting it,
        // meanwhile
        throw new NewsletterDesignConflictException(String.format("The draft of newsletter %s changed while it was published",
                                                                  newsletterId));
      }
      throw e;
    }
    if (!newsletterDesignWriter.endPublication(publication)) {
      // The version stays odd, the next Save of this opening ending it, unless
      // another Save of this opening, from another window, ended it already
      throw new NewsletterDesignConflictException(String.format("The publication of newsletter %s could not be ended", newsletterId));
    }
    newsletterDesignContent.discardDraft(newsletterId, livePage, design.nodeId(), username, username);
    newsletterDesignContent.deleteUnusedContent(newsletterId, livePage, previousWindows, username);
    deleteDraftRecord(newsletterId, opening);
    try {
      listenerService.broadcast(DESIGN_SAVED_EVENT, username, livePage.format());
    } catch (Exception e) {
      LOG.warn("A listener of the saved design of newsletter {} failed", newsletterId, e);
    }
  }

  /**
   * Checks, for each window whose application holds references in its
   * preferences, what the window gained since the opening made the draft,
   * against the requester's own rights: a window's preferences are written by
   * any editor of the draft, past the application's own settings form. A
   * window the opening did not make is checked whole. Entries the window held
   * when the draft was made are kept, the requester seeing them or not. Each
   * window then holds the settings the check returns, as its own settings
   * form stores them.
   */
  private void checkReferences(long newsletterId,
                               String opening,
                               List<ApplicationSettingsContext> windows,
                               String username) throws IllegalAccessException {
    NewsletterDraftWindows made = newsletterDraftStorage.getDraftWindows(newsletterId);
    Map<String, Map<String, String>> asMade = made != null && opening.equals(made.getOpening()) && made.getWindows() != null ?
                                                                                                                             made.getWindows() :
                                                                                                                             Map.of();
    for (ApplicationSettingsContext window : windows) {
      if (!ActivityListConstants.CONTENT_ID.equals(window.getContentId())) {
        continue;
      }
      Map<String, String> stored = asMade.getOrDefault(String.valueOf(window.getApplicationId()), Map.of());
      ActivityListSettings checked;
      try {
        checked = activityListSettingsService.validateSettings(activityListSettingsService.readSettings(stored),
                                                               activityListSettingsService.readSettings(getPreferences(window)),
                                                               username);
      } catch (IllegalArgumentException e) {
        throw new IllegalArgumentException(NewsletterMessages.INVALID_DESIGN, e);
      }
      // The window is published with the settings the check returns, the
      // values its type does not use cleared: none of them was checked
      Map<String, String> preferences = new LinkedHashMap<>(getPreferences(window));
      preferences.putAll(ActivityListPreferenceUtils.write(checked));
      window.setPreferences(preferences);
    }
  }

  /**
   * The draft is the live page cloned in tree order: each window a Save
   * checks the references of was made with the preferences of the live
   * window at its place.
   *
   * @return the preferences, by draft window storage id, the windows a Save
   *         checks the references of were made with: the live window's at
   *         the same place, of the same application. A window with no such
   *         live window, or of a draft whose tree no longer matches the live
   *         page's, is recorded with none, and is checked whole.
   */
  private Map<String, Map<String, String>> getMadePreferences(List<ApplicationSettingsContext> liveWindows,
                                                              List<ApplicationSettingsContext> draftWindows) {
    Map<String, Map<String, String>> preferences = new LinkedHashMap<>();
    if (liveWindows.size() != draftWindows.size()) {
      return preferences;
    }
    for (int i = 0; i < draftWindows.size(); i++) {
      ApplicationSettingsContext draftWindow = draftWindows.get(i);
      ApplicationSettingsContext liveWindow = liveWindows.get(i);
      if (ActivityListConstants.CONTENT_ID.equals(draftWindow.getContentId())
          && ActivityListConstants.CONTENT_ID.equals(liveWindow.getContentId())) {
        preferences.put(String.valueOf(draftWindow.getApplicationId()), new LinkedHashMap<>(getPreferences(liveWindow)));
      }
    }
    return preferences;
  }

  private Map<String, String> getPreferences(ApplicationSettingsContext window) {
    return window.getPreferences() == null ? Map.of() : window.getPreferences();
  }

  /**
   * Deletes the record of the draft an opening made, unless a later opening
   * already replaced it with its own
   */
  private void deleteDraftRecord(long newsletterId, String opening) {
    try {
      NewsletterDraftWindows made = newsletterDraftStorage.getDraftWindows(newsletterId);
      if (made != null && opening.equals(made.getOpening())) {
        newsletterDraftStorage.deleteDraftWindows(newsletterId);
      }
    } catch (RuntimeException e) {
      LOG.warn("The record of the draft of newsletter {} is left behind", newsletterId, e);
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
      deleteDraftRecord(newsletterId, opening);
    } catch (RuntimeException e) {
      LOG.warn("The opening {} of newsletter {} could not be abandoned: its lock stays until it is stale", opening, newsletterId, e);
    }
  }

  /**
   * @return whether the design lock still names the opening: once another
   *         opening replaced it, the content under the live page is that
   *         one's draft's
   */
  private boolean isNamedByTheLock(long newsletterId, String opening) {
    NewsletterDesign current = newsletterDesignStorage.getDesign(newsletterId);
    return current != null && opening.equals(current.designOpening());
  }

  private boolean isLockedByAnother(NewsletterDesign design, long identityId, Instant staleBefore) {
    return design.isLocked(staleBefore) && design.designLockedBy() != identityId;
  }

  private NewsletterDesignConflictException sweeping(long newsletterId) {
    return new NewsletterDesignConflictException(String.format("The Sweep holds the design lock of newsletter %s", newsletterId));
  }

  private NewsletterDesignLockedException lockedByAnother(NewsletterDesign design) {
    Identity holder = identityManager.getIdentity(String.valueOf(design.designLockedBy()));
    String holderName = holder == null || holder.getProfile() == null ? null : holder.getProfile().getFullName();
    return new NewsletterDesignLockedException(String.format("The design of newsletter %s is being edited", design.newsletterId()),
                                               holderName,
                                               design.designOpening());
  }

}
