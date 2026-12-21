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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.content.newsletter.constant.NewsletterMessages;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterDetails;
import io.meeds.content.newsletter.model.NewsletterLiveSetting;
import io.meeds.content.newsletter.model.NewsletterPageSwap;
import io.meeds.content.newsletter.storage.NewsletterDesignStorage;
import io.meeds.layout.model.ApplicationSettingsContext;
import io.meeds.layout.model.EmailRendererSettingContext;
import io.meeds.layout.model.PageTemplate;
import io.meeds.layout.plugin.EmailRendererPlugin;
import io.meeds.layout.service.EmailRendererService;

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

  /** The window preference naming its setting */
  static final String             NAME_PREFERENCE     = "name";

  /** The prefix of the setting names social's CMSPortlet gives */
  static final String             SETTING_NAME_PREFIX = "Untitled";

  /** The window preferences a first setting imports, cleared once it exists */
  static final List<String>       IMPORT_PREFERENCES  = List.of("data.init", "image-path");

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
  private EmailRendererService    emailRendererService;

  @Autowired
  private UserACL                 userAcl;

  @Autowired
  private IdentityManager         identityManager;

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
    if (isLocked(design, lockStaleBefore)) {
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
      requireReadyRenderers(windows);
      newsletterDesignWriter.recordPendingPage(newsletterId, pageKey.getName());
      List<NewsletterLiveSetting> liveSettings = newsletterPageMarker.runMarked(newsletterId,
                                                                               () -> giveSettings(pageKey, windows, username));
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
      deleteReplacedPage(newsletterId, new PageKey(pageKey.getSite(), design.pageName()), username);
    }
    return newsletterDesignStorage.getDesign(newsletterId);
  }

  /**
   * Gives each window of an application with a renderer a setting of its own,
   * recorded under the page: a window naming none gets a first one, a window
   * naming a setting another page holds gets a copy of it, made as the
   * requester; the new name is written on the window and its import
   * preferences cleared. A window naming a setting recorded under the page
   * keeps it.
   *
   * @return the settings the page's windows name
   */
  List<NewsletterLiveSetting> giveSettings(PageKey pageKey,
                                           List<ApplicationSettingsContext> windows,
                                           String username) throws IllegalAccessException, ObjectNotFoundException {
    String pageReference = pageKey.format();
    Identity identity = userAcl.getUserIdentity(username);
    long identityId = Long.parseLong(identityManager.getOrCreateUserIdentity(username).getId());
    List<NewsletterLiveSetting> liveSettings = new ArrayList<>();
    for (ApplicationSettingsContext window : windows) {
      EmailRendererPlugin renderer = emailRendererService.getRenderer(window.getContentId());
      if (renderer == null || renderer.getSettingType() == null) {
        // Only a CMS-keyed application's window holds a setting
        continue;
      }
      String name = window.getPreferences() == null ? null : window.getPreferences().get(NAME_PREFERENCE);
      String recordedUnder = StringUtils.isBlank(name) ? null : renderer.getSettingPageReference(name);
      String settingName;
      if (pageReference.equals(recordedUnder)) {
        settingName = name;
      } else {
        EmailRendererSettingContext context = new EmailRendererSettingContext(newSettingName(window),
                                                                              window.getPreferences(),
                                                                              pageReference,
                                                                              0,
                                                                              identity,
                                                                              identityId);
        settingName = recordedUnder == null ? renderer.createSetting(context) : renderer.copySetting(name, context);
        Map<String, String> keys = new LinkedHashMap<>();
        keys.put(NAME_PREFERENCE, settingName);
        IMPORT_PREFERENCES.forEach(preference -> keys.put(preference, null));
        newsletterLayout.markOwner(window, keys);
      }
      liveSettings.add(new NewsletterLiveSetting(renderer.getSettingType(), settingName));
    }
    return liveSettings;
  }

  /**
   * @return a new setting name in CMSPortlet's shape, which carries the
   *         window's storage id
   */
  private String newSettingName(ApplicationSettingsContext window) {
    return SETTING_NAME_PREFIX + "-" + window.getApplicationId() + "-" + UUID.randomUUID();
  }

  private void requireReadyRenderers(List<ApplicationSettingsContext> windows) throws NewsletterRendererNotReadyException {
    for (ApplicationSettingsContext window : windows) {
      EmailRendererPlugin renderer = emailRendererService.getRenderer(window.getContentId());
      if (renderer != null && !renderer.isReady()) {
        throw new NewsletterRendererNotReadyException(String.format("Application %s isn't ready", window.getContentId()));
      }
    }
  }

  private boolean isLocked(NewsletterDesign design, Instant lockStaleBefore) {
    return design.designLockedBy() > 0
           && design.designLockedAt() != null
           && !design.designLockedAt().isBefore(lockStaleBefore);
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
      newsletterLayout.deletePage(pageKey);
      newsletterDesignWriter.deletePendingPage(pageKey.getName());
      deleteUnusedContent(newsletterId, pageKey, windows, username);
    } catch (RuntimeException e) {
      LOG.warn("The pending page {} of a refused template pick is left behind", pageKey.format(), e);
    }
  }

  private void deleteReplacedPage(long newsletterId, PageKey pageKey, String username) {
    try {
      List<ApplicationSettingsContext> windows = newsletterLayout.getWindows(pageKey, username);
      newsletterLayout.deletePage(pageKey);
      deleteUnusedContent(newsletterId, pageKey, windows, username);
    } catch (RuntimeException e) {
      LOG.warn("The replaced page {} is left behind", pageKey.format(), e);
    }
  }

  /**
   * Deletes the content of a page of the newsletter that was just deleted:
   * each setting its windows named, when it is recorded under that page and
   * no window of the live page names it, through its application's renderer,
   * inside the module's marker and as the requester. A setting another page
   * holds is never deleted. Each deletion stands alone: a failure, or an
   * application that is not ready, leaves that content behind, logged.
   * <p>
   * Each setting is checked again right before its own deletion, not once for
   * the run. What remains is the time between that check and the deletion,
   * in which a pick puts no setting recorded under the deleted page on the
   * live page: it gives each window a setting of its own, and a window naming
   * another page's setting a copy of it.
   *
   * @param windows the deleted page's windows, as read before its deletion
   */
  private void deleteUnusedContent(long newsletterId, PageKey deletedPage, List<ApplicationSettingsContext> windows, String username) {
    String pageReference = deletedPage.format();
    Identity identity = userAcl.getUserIdentity(username);
    if (identity == null) {
      // The user could not be read: nothing is deleted on that answer
      LOG.warn("The content of the deleted page {} is left behind: its requester {} could not be read", pageReference, username);
      return;
    }
    for (ApplicationSettingsContext window : windows) {
      String name = window.getPreferences() == null ? null : window.getPreferences().get(NAME_PREFERENCE);
      if (StringUtils.isBlank(name)) {
        continue;
      }
      try {
        EmailRendererPlugin renderer = emailRendererService.getRenderer(window.getContentId());
        if (renderer == null || renderer.getSettingType() == null) {
          // An application that keys no setting has no content to delete
        } else if (!renderer.isReady()) {
          LOG.warn("The content {} of the deleted page {} is left behind: its application isn't ready", name, pageReference);
        } else if (pageReference.equals(renderer.getSettingPageReference(name))
                   && !isNamedByTheLivePage(newsletterId, deletedPage, renderer, name, username)) {
          newsletterPageMarker.runMarked(newsletterId, () -> {
            renderer.deleteSetting(name, identity);
            return null;
          });
        }
      } catch (RuntimeException | IllegalAccessException | ObjectNotFoundException e) {
        LOG.warn("The content {} of the deleted page {} is left behind", name, pageReference, e);
      }
    }
  }

  /**
   * Read right before a deletion: the record of the names the live windows
   * use, and the live page as stored
   */
  private boolean isNamedByTheLivePage(long newsletterId,
                                       PageKey deletedPage,
                                       EmailRendererPlugin renderer,
                                       String settingName,
                                       String username) {
    if (newsletterDesignStorage.isLiveSetting(newsletterId, renderer.getSettingType(), settingName)) {
      return true;
    }
    NewsletterDesign design = newsletterDesignStorage.getDesign(newsletterId);
    if (design == null || StringUtils.isBlank(design.pageName())) {
      return false;
    }
    return newsletterLayout.getWindows(new PageKey(deletedPage.getSite(), design.pageName()), username)
                           .stream()
                           .anyMatch(window -> renderer.getApplicationKey().equals(window.getContentId())
                                               && window.getPreferences() != null
                                               && settingName.equals(window.getPreferences().get(NAME_PREFERENCE)));
  }

}
