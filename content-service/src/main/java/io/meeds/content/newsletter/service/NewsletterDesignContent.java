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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterLiveSetting;
import io.meeds.content.newsletter.storage.NewsletterDesignStorage;
import io.meeds.layout.model.ApplicationSettingsContext;
import io.meeds.layout.model.EmailRendererSettingContext;
import io.meeds.layout.plugin.EmailRendererPlugin;
import io.meeds.layout.service.EmailRendererService;

/**
 * The settings the windows of a newsletter's pages name, and the content
 * those settings hold: a window's first setting, the copy of a setting, and
 * the deletion of the content no page uses any more, each through the email
 * renderer of the window's application. It exists only where the layout
 * add-on runs.
 */
@Component
@Profile("layout")
public class NewsletterDesignContent {

  /** The window preference naming its setting */
  static final String             NAME_PREFERENCE     = "name";

  /** The prefix of the setting names social's CMSPortlet gives */
  static final String             SETTING_NAME_PREFIX = "Untitled";

  /** The window preferences a first setting imports, cleared once it exists */
  static final List<String>       IMPORT_PREFERENCES  = List.of("data.init", "image-path");

  private static final Log        LOG                 = ExoLogger.getLogger(NewsletterDesignContent.class);

  @Autowired
  private NewsletterDesignStorage newsletterDesignStorage;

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
   * @param  windows                             the windows of a page
   * @throws NewsletterRendererNotReadyException when the application of one
   *                                               of them cannot be called yet:
   *                                               nothing else is asked of its
   *                                               renderer meanwhile
   */
  public void requireReadyRenderers(List<ApplicationSettingsContext> windows) throws NewsletterRendererNotReadyException {
    for (ApplicationSettingsContext window : windows) {
      EmailRendererPlugin renderer = emailRendererService.getRenderer(window.getContentId());
      if (renderer != null && !renderer.isReady()) {
        throw new NewsletterRendererNotReadyException(String.format("Application %s isn't ready", window.getContentId()));
      }
    }
  }

  /**
   * Gives each window of an application with a renderer a setting of its own,
   * recorded under the page reference: a window naming none gets a first one,
   * a window naming a setting another page holds gets a copy of it, made as
   * the requester; the new name is written on the window and its import
   * preferences cleared. A window naming a setting recorded under that
   * reference keeps it.
   *
   * @param  pageReference the reference the windows' settings are recorded
   *                         under: the page's own, or the live page's for the
   *                         windows of a draft
   * @param  windows       the windows
   * @param  username      the requester
   * @return               the settings the windows name
   */
  public List<NewsletterLiveSetting> giveSettings(String pageReference,
                                                  List<ApplicationSettingsContext> windows,
                                                  String username) throws IllegalAccessException, ObjectNotFoundException {
    Identity identity = userAcl.getUserIdentity(username);
    long identityId = Long.parseLong(identityManager.getOrCreateUserIdentity(username).getId());
    List<NewsletterLiveSetting> liveSettings = new ArrayList<>();
    for (ApplicationSettingsContext window : windows) {
      EmailRendererPlugin renderer = emailRendererService.getRenderer(window.getContentId());
      if (renderer == null || renderer.getSettingType() == null) {
        // Only a CMS-keyed application's window holds a setting
        continue;
      }
      String name = getSettingName(window);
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
   * @param  windows the windows of a page, as stored
   * @return         the settings they name, through the applications that key
   *                 their content: the record of live names a live page has
   */
  public List<NewsletterLiveSetting> getNamedSettings(List<ApplicationSettingsContext> windows) {
    List<NewsletterLiveSetting> settings = new ArrayList<>();
    for (ApplicationSettingsContext window : windows) {
      EmailRendererPlugin renderer = emailRendererService.getRenderer(window.getContentId());
      String name = getSettingName(window);
      if (renderer != null && renderer.getSettingType() != null && StringUtils.isNotBlank(name)) {
        settings.add(new NewsletterLiveSetting(renderer.getSettingType(), name));
      }
    }
    return settings;
  }

  /**
   * Gives a draft its own content: each setting its windows name is copied,
   * as the requester, under a new name recorded under the live page, and the
   * copy's name written on the window, so that the applications' editors
   * write the draft's copies and never the live content. A window naming no
   * setting is left as it is: it gets its own at its first render in the
   * draft. A copy that fails deletes the copies made before it, then fails
   * the call.
   *
   * @param newsletterId the newsletter
   * @param livePage     the live page, under whose reference the copies are
   *                       recorded
   * @param windows      the draft's windows
   * @param username     the requester, the draft's owner
   */
  public void copySettings(long newsletterId,
                           PageKey livePage,
                           List<ApplicationSettingsContext> windows,
                           String username) throws IllegalAccessException, ObjectNotFoundException {
    String pageReference = livePage.format();
    Identity identity = userAcl.getUserIdentity(username);
    long identityId = Long.parseLong(identityManager.getOrCreateUserIdentity(username).getId());
    List<ApplicationSettingsContext> copies = new ArrayList<>();
    try {
      for (ApplicationSettingsContext window : windows) {
        EmailRendererPlugin renderer = emailRendererService.getRenderer(window.getContentId());
        String name = getSettingName(window);
        if (renderer == null || renderer.getSettingType() == null || StringUtils.isBlank(name)) {
          continue;
        }
        String copyName = newSettingName(window);
        // Recorded before the copy is made: a copy failing midway is deleted
        // with the ones made before it
        copies.add(namedWindow(window, copyName));
        EmailRendererSettingContext context = new EmailRendererSettingContext(copyName,
                                                                              window.getPreferences(),
                                                                              pageReference,
                                                                              0,
                                                                              identity,
                                                                              identityId);
        newsletterLayout.markOwner(window, Map.of(NAME_PREFERENCE, renderer.copySetting(name, context)));
      }
    } catch (RuntimeException | IllegalAccessException | ObjectNotFoundException e) {
      deleteUnusedContent(newsletterId, livePage, copies, username);
      throw e;
    }
  }

  /**
   * Deletes the content of a page of the newsletter that was just deleted, a
   * manager's draft included: each setting its windows named, when it is
   * recorded under the given page and no window of the live page names it,
   * through its application's renderer, inside the module's marker and as
   * the requester. A setting another page holds is never deleted. Each
   * deletion stands alone: a failure, or an application that is not ready,
   * leaves that content behind, logged.
   * <p>
   * Each setting is checked again right before its own deletion, not once for
   * the run. What remains is the time between that check and the deletion,
   * in which no setting recorded under a deleted page reaches the live page:
   * a pick gives each window a setting of its own, and a window naming
   * another page's setting a copy of it; a publication adds its draft's names
   * to the record of live names before it writes the live page.
   *
   * @param newsletterId  the newsletter
   * @param recordedUnder the page the deleted content is recorded under: the
   *                        deleted page itself, or the live page for the
   *                        content of a deleted draft
   * @param windows       the deleted page's windows, as read before its
   *                        deletion
   * @param username      the requester
   */
  public void deleteUnusedContent(long newsletterId, PageKey recordedUnder, List<ApplicationSettingsContext> windows, String username) {
    deleteUnusedContent(newsletterId, recordedUnder, windows, username, () -> true);
  }

  /**
   * Deletes every content recorded under a page of the newsletter that no
   * window of the live page names, a window of a draft naming it or not:
   * the content of a draft whose window the manager removed, which no window
   * names any more, goes with it. Each application lists its own
   * ({@link EmailRendererPlugin#getSettingNames(String)}); each deletion is
   * checked and made as {@link #deleteUnusedContent} makes it.
   * <p>
   * It takes every draft's content under that page, so it is called only
   * while no draft of the page is in use: right after an opening took the
   * design lock and before it makes its own draft, or once the page was
   * replaced. The caller's guard says so again right before each deletion,
   * as the live page is read again: an opening that another one replaced
   * meanwhile deletes nothing of the draft that one is making.
   *
   * @param newsletterId  the newsletter
   * @param recordedUnder the page the content is recorded under
   * @param username      the requester
   * @param noDraftInUse  whether no draft of the page is in use, asked right
   *                        before each deletion
   */
  public void deleteContentRecordedUnder(long newsletterId, PageKey recordedUnder, String username, BooleanSupplier noDraftInUse) {
    String pageReference = recordedUnder.format();
    List<ApplicationSettingsContext> recorded = new ArrayList<>();
    for (EmailRendererPlugin renderer : emailRendererService.getRenderers()) {
      try {
        if (renderer.getSettingType() != null && renderer.isReady()) {
          renderer.getSettingNames(pageReference).forEach(name -> recorded.add(namedWindow(renderer.getApplicationKey(), name)));
        }
      } catch (RuntimeException e) {
        LOG.warn("The content of application {} recorded under page {} could not be listed", renderer.getApplicationKey(), pageReference, e);
      }
    }
    deleteUnusedContent(newsletterId, recordedUnder, recorded, username, noDraftInUse);
  }

  /**
   * Deletes a manager's draft of a page of the newsletter, inside the
   * module's marker, then the content that draft alone held, as the
   * requester. A failure leaves it behind, logged: it never fails the call.
   *
   * @param newsletterId  the newsletter
   * @param livePage      the page drafted
   * @param nodeId        the newsletter's node
   * @param ownerUsername the manager the draft was made for
   * @param username      the requester
   */
  public void discardDraft(long newsletterId, PageKey livePage, long nodeId, String ownerUsername, String username) {
    try {
      List<ApplicationSettingsContext> windows = newsletterLayout.getDraftWindows(livePage, ownerUsername);
      newsletterPageMarker.runMarked(newsletterId, () -> {
        newsletterLayout.deleteDraft(livePage, nodeId, ownerUsername);
        return null;
      });
      deleteUnusedContent(newsletterId, livePage, windows, username);
    } catch (RuntimeException | IllegalAccessException | ObjectNotFoundException e) {
      LOG.warn("The draft of page {} made for {} is left behind", livePage.format(), ownerUsername, e);
    }
  }

  /**
   * Deletes the draft of a page of the newsletter made for the manager of the
   * given identity, as {@link #discardDraft} does; an identity that no
   * longer exists has no draft the page builder could have named
   *
   * @param ownerIdentityId the identity the draft was made for
   */
  public void discardDraftOf(long newsletterId, PageKey livePage, long nodeId, long ownerIdentityId, String username) {
    org.exoplatform.social.core.identity.model.Identity owner = identityManager.getIdentity(String.valueOf(ownerIdentityId));
    if (owner != null && StringUtils.isNotBlank(owner.getRemoteId())) {
      discardDraft(newsletterId, livePage, nodeId, owner.getRemoteId(), username);
    }
  }

  /**
   * @param  window a window
   * @return        the name of the setting it names, null when it names none
   */
  static String getSettingName(ApplicationSettingsContext window) {
    return window.getPreferences() == null ? null : window.getPreferences().get(NAME_PREFERENCE);
  }

  private void deleteUnusedContent(long newsletterId,
                                   PageKey recordedUnder,
                                   List<ApplicationSettingsContext> windows,
                                   String username,
                                   BooleanSupplier deletable) {
    String pageReference = recordedUnder.format();
    Identity identity = userAcl.getUserIdentity(username);
    if (identity == null) {
      // The user could not be read: nothing is deleted on that answer
      LOG.warn("The content of the deleted page {} is left behind: its requester {} could not be read", pageReference, username);
      return;
    }
    for (ApplicationSettingsContext window : windows) {
      String name = getSettingName(window);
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
                   && !isNamedByTheLivePage(newsletterId, recordedUnder, renderer, name, username)
                   && deletable.getAsBoolean()) {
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
                                       PageKey recordedUnder,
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
    return newsletterLayout.getWindows(new PageKey(recordedUnder.getSite(), design.pageName()), username)
                           .stream()
                           .anyMatch(window -> renderer.getApplicationKey().equals(window.getContentId())
                                               && settingName.equals(getSettingName(window)));
  }

  /**
   * @return a new setting name in CMSPortlet's shape, which carries the
   *         window's storage id
   */
  private String newSettingName(ApplicationSettingsContext window) {
    return SETTING_NAME_PREFIX + "-" + window.getApplicationId() + "-" + UUID.randomUUID();
  }

  /**
   * @return the window as it would name the given setting
   */
  private ApplicationSettingsContext namedWindow(ApplicationSettingsContext window, String settingName) {
    return namedWindow(window.getContentId(), settingName);
  }

  /**
   * @return a window of the application as it would name the given setting
   */
  private ApplicationSettingsContext namedWindow(String contentId, String settingName) {
    ApplicationSettingsContext window = new ApplicationSettingsContext();
    window.setContentId(contentId);
    window.setPreferences(Map.of(NAME_PREFERENCE, settingName));
    return window;
  }

}
