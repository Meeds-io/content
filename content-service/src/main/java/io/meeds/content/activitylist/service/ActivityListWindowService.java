/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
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
package io.meeds.content.activitylist.service;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.TransientApplicationState;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.portal.pom.spi.portlet.Preference;

import io.meeds.content.activitylist.constant.ActivityListConstants;
import io.meeds.content.activitylist.model.ActivityListAudience;
import io.meeds.content.activitylist.model.ActivityListResult;
import io.meeds.content.activitylist.util.ActivityListPreferenceUtils;
import io.meeds.layout.model.AudienceAccess;
import io.meeds.layout.service.LayoutAclService;
import io.meeds.layout.service.LayoutDraftService;
import io.meeds.layout.service.PageAudienceService;
import io.meeds.layout.service.PageLayoutService;
import io.meeds.social.util.JsonUtils;

/**
 * An Activity List window, read from the page that stores it, never from the
 * page that renders it: a client names the page and the window, and the
 * window must be one that page's stored layout holds. Its view right is that
 * page's, its write right layout's edit answer on that page, never the CMS
 * right.
 */
@Service
@Profile("layout")
public class ActivityListWindowService {

  @Autowired
  private PageLayoutService           pageLayoutService;

  @Autowired
  private LayoutAclService            layoutAclService;

  @Autowired
  private ActivityListService         activityListService;

  @Autowired
  private ActivityListSettingsService activityListSettingsService;

  @Autowired
  private UserACL                     userAcl;

  @Autowired
  private PageAudienceService         pageAudienceService;

  /**
   * @param  pageReference           the page storing the window
   * @param  applicationId           the window's storage id
   * @param  username                the viewer
   * @param  locale                  the language of the titles
   * @return                         what the window lists for the viewer
   * @throws ObjectNotFoundException when the page does not exist, the viewer
   *                                   may not view it or the window, or the
   *                                   page holds no such Activity List
   */
  public ActivityListResult getWindowItems(String pageReference,
                                           long applicationId,
                                           String username,
                                           Locale locale) throws ObjectNotFoundException {
    PageKey pageKey = toPageKey(pageReference);
    Map<String, String> preferences = getWindowPreferences(pageKey, applicationId, username);
    return activityListService.getItems(activityListSettingsService.readSettings(preferences),
                                        getAudience(pageKey, username),
                                        locale,
                                        LocalDate.now(activityListService.getZone()));
  }

  /**
   * @return true when the page stores the window and layout lets the user
   *         edit that page
   */
  public boolean canEditWindow(String pageReference, long applicationId, String username) {
    if (StringUtils.isBlank(username)) {
      return false;
    }
    try {
      PageKey pageKey = toPageKey(pageReference);
      if (!layoutAclService.canEditPage(pageKey, username)) {
        return false;
      }
      getWindowPreferences(pageKey, applicationId, username);
      return true;
    } catch (ObjectNotFoundException e) {
      return false;
    }
  }

  /**
   * Decides the write right before reading anything submitted, then applies
   * the app's rules
   *
   * @param  pageReference          the page storing the window
   * @param  applicationId          the window's storage id
   * @param  username               the writer
   * @param  submitted              the values the settings drawer posted
   * @return                        the preferences to store
   * @throws IllegalAccessException   when the writer may not edit the page
   *                                    storing the window, or may not use a
   *                                    space, a target or an item it adds
   * @throws IllegalArgumentException when a value is not accepted
   */
  public Map<String, String> getPreferencesToStore(String pageReference,
                                                   long applicationId,
                                                   String username,
                                                   Map<String, String> submitted) throws IllegalAccessException {
    if (!canEditWindow(pageReference, applicationId, username)) {
      throw new IllegalAccessException("activityList.notAllowed");
    }
    Map<String, String> storedPreferences;
    try {
      storedPreferences = getWindowPreferences(toPageKey(pageReference), applicationId, username);
    } catch (ObjectNotFoundException e) {
      throw new IllegalAccessException("activityList.notAllowed");
    }
    return activityListSettingsService.validatePreferences(storedPreferences, submitted, username);
  }

  /**
   * @param  preferences a window's preferences
   * @return             the settings the app's rules read from them, as the
   *                     JSON object of the preferences they write, for the
   *                     settings drawer
   */
  public String getEditorSettings(Map<String, String> preferences) {
    return JsonUtils.toJsonString(ActivityListPreferenceUtils.write(activityListSettingsService.readSettings(preferences)));
  }

  /**
   * @param  preferences a window's preferences
   * @return             the display settings every viewer's view applies:
   *                     the header title, the "See All" address and whether
   *                     the numbers are shown, as the app's rules read them
   */
  public String getViewSettings(Map<String, String> preferences) {
    Map<String, String> settings = ActivityListPreferenceUtils.write(activityListSettingsService.readSettings(preferences));
    Map<String, String> viewSettings = new LinkedHashMap<>();
    for (String name : List.of(ActivityListConstants.TITLE_PREFERENCE,
                               ActivityListConstants.SEE_ALL_URL_PREFERENCE,
                               ActivityListConstants.SHOW_NUMBERS_PREFERENCE)) {
      viewSettings.put(name, settings.get(name));
    }
    return JsonUtils.toJsonString(viewSettings);
  }

  /**
   * @return true for a platform administrator, who may list any space and any
   *         news target
   */
  public boolean isPlatformAdministrator(String username) {
    org.exoplatform.services.security.Identity aclIdentity = userAcl.getUserIdentity(username);
    return aclIdentity != null && activityListSettingsService.isPlatformAdministrator(aclIdentity);
  }

  /**
   * The audience a window's list is computed for: on a page sent to
   * recipients, a newsletter's, what layout answers for that page and that
   * viewer (every user recipient, or the one who answers for its content);
   * on every other page, the viewer. While a module's plugin fails, layout
   * answers what all users open, on any page it could have answered for.
   */
  private ActivityListAudience getAudience(PageKey pageKey, String username) {
    AudienceAccess access = pageAudienceService.getAudienceAccess(pageKey, username);
    if (access == null) {
      return ActivityListAudience.viewer(username);
    }
    ActivityListAudience audience = access.isEveryUserRecipient() ? ActivityListAudience.everyUserRecipient(access.recipientsAccess()::noUserRecipientOutside)
                                                                  : ActivityListAudience.lastEditor(access.editor());
    // Only the requester's own draft tells them which items are left out, and
    // not while the answer is a failing plugin's: it says nothing of recipients
    boolean told = StringUtils.isNotBlank(username)
                   && pageKey.getName().endsWith(LayoutDraftService.DRAFT_NAME_MARKER + username)
                   && !PageAudienceService.isFailed(access);
    return told ? audience.toldTo(username) : audience;
  }

  private Map<String, String> getWindowPreferences(PageKey pageKey,
                                                   long applicationId,
                                                   String username) throws ObjectNotFoundException {
    Application application;
    try {
      application = pageLayoutService.getPageApplicationLayout(pageKey, applicationId, username);
    } catch (IllegalAccessException e) {
      throw new ObjectNotFoundException(String.format("Window %s not found in page %s", applicationId, pageKey));
    }
    if (application == null
        || !(application.getState() instanceof TransientApplicationState state)
        || !ActivityListConstants.CONTENT_ID.equals(state.getContentId())) {
      throw new ObjectNotFoundException(String.format("Activity List %s not found in page %s", applicationId, pageKey));
    }
    Map<String, String> preferences = new LinkedHashMap<>();
    Portlet portlet = state.getContentState();
    if (portlet != null) {
      for (Preference preference : portlet) {
        preferences.put(preference.getName(), preference.getValue());
      }
    }
    return preferences;
  }

  private PageKey toPageKey(String pageReference) throws ObjectNotFoundException {
    try {
      return PageKey.parse(pageReference);
    } catch (RuntimeException e) {
      throw new ObjectNotFoundException(String.format("Page %s not found", pageReference));
    }
  }

}
