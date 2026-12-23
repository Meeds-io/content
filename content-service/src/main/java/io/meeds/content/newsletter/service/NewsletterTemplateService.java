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

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import io.meeds.content.newsletter.constant.NewsletterMessages;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterDetails;
import io.meeds.content.newsletter.model.NewsletterLiveSetting;
import io.meeds.content.newsletter.model.NewsletterPageSwap;
import io.meeds.content.newsletter.storage.NewsletterDesignStorage;
import io.meeds.layout.model.ApplicationSettingsContext;
import io.meeds.layout.model.PageTemplate;

/**
 * Starts a newsletter's design from a page template. It writes through the
 * layout add-on's Services, so it exists only where that add-on runs: without
 * it, a newsletter has no template pick and content's other beans still start.
 */
@Service
@Profile("layout")
public class NewsletterTemplateService {

  /** A design lock not renewed for this long is no longer in force */
  public static final Duration    LOCK_STALE_AFTER    = Duration.ofHours(2);

  private static final Log        LOG                 = ExoLogger.getLogger(NewsletterTemplateService.class);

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

  /**
   * @return the Newsletter template content ships, 0 when it was not imported
   */
  public long getDefaultTemplateId() {
    return newsletterLayout.getDefaultTemplateId();
  }

  /**
   * Starts a newsletter's design from a template: the page is made from it as
   * a pending page, each of its windows given a setting of its own, then
   * swapped in as the current page if the design is still as it was read and
   * no design lock is in force; the newsletter's node then points at it, and
   * the replaced page is deleted with the content it alone holds.
   *
   * @param  newsletterId                        the newsletter
   * @param  templateId                          the page template
   * @param  replace                             whether the requester confirmed
   *                                               that a design the newsletter
   *                                               already has is replaced
   * @param  username                            the requester
   * @return                                     the newsletter's design
   * @throws ObjectNotFoundException             when the requester does not
   *                                               manage the newsletter
   * @throws IllegalArgumentException            when the template is unknown,
   *                                               disabled or not offered for
   *                                               newsletters
   * @throws IllegalAccessException              when a window names a
   *                                               setting the requester may
   *                                               not read
   * @throws NewsletterDesignConflictException   when the newsletter has a
   *                                               design whose replacement is
   *                                               not confirmed, when the design
   *                                               changed, or is being edited
   * @throws NewsletterRendererNotReadyException when an application of the
   *                                               template cannot be called yet
   */
  public NewsletterDesign pickTemplate(long newsletterId,
                                       long templateId,
                                       boolean replace,
                                       String username) throws ObjectNotFoundException,
                                                        IllegalAccessException,
                                                        NewsletterDesignConflictException,
                                                        NewsletterRendererNotReadyException {
    NewsletterDetails details = newsletterService.getNewsletter(newsletterId, username);
    PageTemplate template = newsletterLayout.getTemplate(templateId);
    if (template == null || template.isDisabled() || !Boolean.TRUE.equals(template.getNewsletter())) {
      throw new IllegalArgumentException(NewsletterMessages.INVALID_TEMPLATE);
    }
    Instant now = Instant.now();
    Instant lockStaleBefore = now.minus(LOCK_STALE_AFTER);
    NewsletterDesign design = newsletterDesignStorage.getDesign(newsletterId);
    if (design.isLocked(lockStaleBefore)) {
      throw new NewsletterDesignConflictException(String.format("The design of newsletter %s is being edited", newsletterId));
    } else if (!replace && StringUtils.isNotBlank(design.pageName())) {
      // A design made since the requester read the newsletter is not replaced
      // unseen; the swap refuses one made after this read
      throw new NewsletterDesignConflictException(String.format("The replacement of the design of newsletter %s isn't confirmed",
                                                                newsletterId));
    }
    String siteName = newsletterSiteService.getOrCreateSite();
    String name = details.newsletter().name();
    PageKey pageKey = newsletterLayout.createPage(siteName, newsletterId, name, templateId);
    boolean swapped = false;
    try {
      List<ApplicationSettingsContext> windows = newsletterLayout.getWindows(pageKey, username);
      newsletterDesignContent.requireReadyRenderers(windows);
      newsletterDesignWriter.recordPendingPage(newsletterId, pageKey.getName());
      List<NewsletterLiveSetting> liveSettings =
                                               newsletterPageMarker.runMarked(newsletterId,
                                                                              () -> newsletterDesignContent.giveSettings(pageKey.format(),
                                                                                                                         windows,
                                                                                                                         username));
      swapped = newsletterDesignWriter.swapPage(new NewsletterPageSwap(newsletterId,
                                                                       design.pageName(),
                                                                       design.designVersion(),
                                                                       lockStaleBefore,
                                                                       pageKey.getName(),
                                                                       templateId,
                                                                       liveSettings,
                                                                       now));
      if (!swapped) {
        throw new NewsletterDesignConflictException(String.format("The design of newsletter %s changed meanwhile", newsletterId));
      }
    } finally {
      if (!swapped) {
        discardPendingPage(newsletterId, pageKey, username);
      }
    }
    pointNode(newsletterId, design, siteName, name, pageKey);
    if (StringUtils.isNotBlank(design.pageName())) {
      PageKey replacedPage = new PageKey(pageKey.getSite(), design.pageName());
      if (design.designLockedBy() > 0) {
        // A lock no longer in force: its holder's draft was made from the
        // replaced page, and goes with it
        newsletterDesignContent.discardDraftOf(newsletterId, replacedPage, design.nodeId(), design.designLockedBy(), username);
      }
      deleteReplacedPage(newsletterId, replacedPage, username);
      // What no window named any more, a removed window's draft copy included
      // No draft is made of a page the newsletter no longer has
      newsletterDesignContent.deleteContentRecordedUnder(newsletterId, replacedPage, username, () -> true);
    }
    return newsletterDesignStorage.getDesign(newsletterId);
  }

  /**
   * The swap committed: a failure here answers 500 and keeps the replaced
   * page, which the node may still name, until the next pick points it
   */
  private void pointNode(long newsletterId, NewsletterDesign design, String siteName, String label, PageKey pageKey) {
    try {
      long nodeId = newsletterLayout.pointNode(design.nodeId(), siteName, newsletterId, label, pageKey);
      if (nodeId != design.nodeId()) {
        newsletterDesignWriter.setNodeId(newsletterId, nodeId);
      }
    } catch (ObjectNotFoundException | IllegalAccessException e) {
      throw new IllegalStateException(String.format("The node of newsletter %s can't be pointed at its page %s",
                                                    newsletterId,
                                                    pageKey.format()),
                                      e);
    }
  }

  private void discardPendingPage(long newsletterId, PageKey pageKey, String username) {
    try {
      List<ApplicationSettingsContext> windows = newsletterLayout.getWindows(pageKey, username);
      if (!newsletterLayout.deletePage(pageKey)) {
        // Already gone, its windows unread: its record stays for the Sweep,
        // which deletes the content recorded under the page
        return;
      }
      newsletterDesignWriter.deletePendingPage(pageKey.getName());
      newsletterDesignContent.deleteUnusedContent(newsletterId, pageKey, windows, username);
    } catch (RuntimeException e) {
      LOG.warn("The pending page {} of a refused template pick is left behind", pageKey.format(), e);
    }
  }

  private void deleteReplacedPage(long newsletterId, PageKey pageKey, String username) {
    try {
      List<ApplicationSettingsContext> windows = newsletterLayout.getWindows(pageKey, username);
      newsletterLayout.deletePage(pageKey);
      newsletterDesignContent.deleteUnusedContent(newsletterId, pageKey, windows, username);
    } catch (RuntimeException e) {
      LOG.warn("The replaced page {} is left behind", pageKey.format(), e);
    }
  }

}
