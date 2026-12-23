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

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterLiveSetting;
import io.meeds.content.newsletter.model.NewsletterPageRecord;
import io.meeds.content.newsletter.storage.NewsletterDesignStorage;
import io.meeds.content.newsletter.storage.NewsletterDraftStorage;
import io.meeds.content.newsletter.util.NewsletterPageUtils;
import io.meeds.layout.service.LayoutDraftService;

/**
 * The Sweep: removes what an interrupted template pick, a Save that stopped
 * or a manager who left the page builder without saving leaves in the
 * module's site. Each turn runs in its own transaction and decides by one
 * conditional statement, but for a page whose record is gone, which it
 * decides by a read; it then deletes through layout, as the super user
 * inside the module's marker. A turn that fails is logged and the next goes
 * on. Pages and drafts it deletes take the content no page uses any more
 * with them; no other content is deleted.
 */
@Service
@Profile("layout")
public class NewsletterSweepService {

  /** A page pending or retired for this long is deleted */
  public static final Duration    LEFT_PAGE_AGE   = Duration.ofDays(1);

  /**
   * The most turns of each kind one run of the Sweep takes: pages left,
   * stopped publications, drafts and pages no record names; the site's pages
   * are listed whole, in one read, and the records of its newsletters' pages
   * read for all of them at once
   */
  static final int                SWEEP_LIMIT     = 100;

  private static final Log        LOG             = ExoLogger.getLogger(NewsletterSweepService.class);

  @Autowired
  private NewsletterDesignStorage newsletterDesignStorage;

  @Autowired
  private NewsletterDesignWriter  newsletterDesignWriter;

  @Autowired
  private NewsletterDraftStorage  newsletterDraftStorage;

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
  private UserACL                 userAcl;

  /**
   * One run of the Sweep: the pages pending or retired for a day, the pages
   * of a newsletter whose record is gone, the publications that stopped, then
   * the drafts whose owner holds no lock in force.
   */
  public void sweep() {
    Instant now = Instant.now();
    Instant staleBefore = now.minus(NewsletterTemplateService.LOCK_STALE_AFTER);
    for (NewsletterPageRecord page : newsletterDesignStorage.getPagesLeftSince(now.minus(LEFT_PAGE_AGE), SWEEP_LIMIT)) {
      turn(() -> sweepLeftPage(page, now.minus(LEFT_PAGE_AGE)), String.format("the page %s left by newsletter %s", page.pageName(), page.newsletterId()));
    }
    for (NewsletterDesign design : newsletterDesignStorage.getStoppedPublications(staleBefore, SWEEP_LIMIT)) {
      turn(() -> endStoppedPublication(design, staleBefore), String.format("the stopped publication of newsletter %s", design.newsletterId()));
    }
    String siteName = newsletterSiteService.getSiteName();
    if (StringUtils.isBlank(siteName)) {
      return;
    }
    List<PageKey> pages = newsletterLayout.getPages(siteName);
    pages.stream()
         .filter(page -> isDraft(page) && getNewsletterId(page) > 0)
         .limit(SWEEP_LIMIT)
         .forEach(page -> turn(() -> sweepDraft(page, staleBefore), String.format("the draft %s", page.format())));
    List<String> newsletterPages = pages.stream()
                                        .filter(page -> !isDraft(page) && getNewsletterId(page) > 0)
                                        .map(PageKey::getName)
                                        .toList();
    // A page a record names is left out at once; each other one is read
    // again at its turn
    Set<String> recorded = newsletterDesignStorage.getRecordedPageNames(newsletterPages);
    // Each page's turn reads its record again, in a transaction of its own
    restartTransaction();
    pages.stream()
         .filter(page -> !isDraft(page) && getNewsletterId(page) > 0 && !recorded.contains(page.getName()))
         .limit(SWEEP_LIMIT)
         .forEach(page -> turn(() -> sweepUnrecordedPage(page), String.format("the page %s", page.format())));
  }

  /**
   * Deletes the record of a page pending or retired since before that date,
   * restating it, then the page and the content recorded under it
   */
  void sweepLeftPage(NewsletterPageRecord record, Instant before) {
    if (newsletterDesignWriter.deletePageLeftSince(record.id(), before)) {
      PageKey page = new PageKey(SiteKey.portal(newsletterSiteService.getSiteName()), record.pageName());
      deletePage(record.newsletterId(), page);
    }
  }

  /**
   * Deletes a page of a newsletter that no record names at its turn, then the
   * content recorded under it. The turn decides by a read: a page a template
   * pick has just made and not recorded yet can be deleted, and that pick
   * then fails; nothing records a page's age to tell it from a page left.
   */
  void sweepUnrecordedPage(PageKey page) {
    long newsletterId = getNewsletterId(page);
    if (newsletterId > 0 && !newsletterDesignStorage.isRecordedPage(page.getName())) {
      deletePage(newsletterId, page);
    }
  }

  /**
   * Ends a publication that stopped: the version made even, while it is the
   * odd one read on the page read and no lock is in force, with the record of
   * live names rewritten from that page as stored; a pick that swapped the
   * page meanwhile keeps the version as it is
   */
  void endStoppedPublication(NewsletterDesign design, Instant staleBefore) {
    List<NewsletterLiveSetting> liveSettings = List.of();
    if (StringUtils.isNotBlank(design.pageName()) && StringUtils.isNotBlank(newsletterSiteService.getSiteName())) {
      PageKey livePage = new PageKey(SiteKey.portal(newsletterSiteService.getSiteName()), design.pageName());
      liveSettings = newsletterDesignContent.getNamedSettings(newsletterLayout.getWindows(livePage, userAcl.getSuperUser()));
    }
    if (newsletterDesignWriter.endStoppedPublication(design, staleBefore, liveSettings)) {
      LOG.info("The publication of newsletter {} that stopped on version {} was ended", design.newsletterId(), design.designVersion());
    }
  }

  /**
   * Deletes a manager's draft whose owner holds no lock in force: the lock is
   * read after the listing, and taken by the Sweep under its own opening while
   * it is free or stale and as read; a lock in force, whoever holds it, keeps
   * the draft. The draft then goes with its record and the content it alone
   * held, and the Sweep releases the lock it took.
   */
  void sweepDraft(PageKey draftPage, Instant staleBefore) {
    long newsletterId = getNewsletterId(draftPage);
    NewsletterDesign design = newsletterId > 0 ? newsletterDesignStorage.getDesign(newsletterId) : null;
    if (design == null || design.nodeId() == 0 || design.isLocked(staleBefore)) {
      return;
    }
    String opening = NewsletterDesign.SWEEP_OPENING_PREFIX + UUID.randomUUID();
    long sweeperId = Long.parseLong(identityManager.getOrCreateUserIdentity(userAcl.getSuperUser()).getId());
    if (!newsletterDesignWriter.sweepLock(design, staleBefore, sweeperId, opening, Instant.now())) {
      return;
    }
    try {
      String draftName = draftPage.getName();
      int marker = draftName.indexOf(LayoutDraftService.DRAFT_NAME_MARKER);
      PageKey livePage = new PageKey(draftPage.getSite(), draftName.substring(0, marker));
      String owner = draftName.substring(marker + LayoutDraftService.DRAFT_NAME_MARKER.length());
      newsletterDesignContent.discardDraft(newsletterId, livePage, design.nodeId(), owner, userAcl.getSuperUser());
      // No opening runs while the Sweep holds the lock: the record left is the
      // one of an opening no longer in force
      newsletterDraftStorage.deleteDraftWindows(newsletterId);
    } finally {
      newsletterDesignWriter.releaseDesign(newsletterId, sweeperId, opening);
    }
  }

  /**
   * Ends the turn's transaction so that the next turn reads what is stored;
   * a method of its own for the tests, which run with no request life cycle
   */
  void restartTransaction() {
    RequestLifeCycle.restartTransaction();
  }

  private void turn(Runnable sweep, String what) {
    try {
      sweep.run();
    } catch (RuntimeException e) {
      LOG.warn("The Sweep left {} as it is", what, e);
    } finally {
      restartTransaction();
    }
  }

  private void deletePage(long newsletterId, PageKey page) {
    try {
      newsletterPageMarker.runMarked(newsletterId, () -> {
        newsletterLayout.deletePage(page);
        return null;
      });
    } catch (RuntimeException | IllegalAccessException | ObjectNotFoundException e) {
      LOG.warn("The Sweep could not delete page {}: its content is deleted, the page is left", page.format(), e);
    }
    newsletterDesignContent.deleteContentRecordedUnder(newsletterId, page, userAcl.getSuperUser(), () -> true);
  }

  private static boolean isDraft(PageKey page) {
    return page.getName().contains(LayoutDraftService.DRAFT_NAME_MARKER);
  }

  private static long getNewsletterId(PageKey page) {
    return NewsletterPageUtils.getNewsletterId(page.getName());
  }

}
