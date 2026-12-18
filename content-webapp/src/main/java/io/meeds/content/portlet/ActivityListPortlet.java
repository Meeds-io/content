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
package io.meeds.content.portlet;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import javax.portlet.ActionRequest;
import javax.portlet.ActionResponse;
import javax.portlet.GenericPortlet;
import javax.portlet.PortletConfig;
import javax.portlet.PortletException;
import javax.portlet.PortletPreferences;
import javax.portlet.RenderRequest;
import javax.portlet.RenderResponse;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.portal.webui.application.UIPortlet;
import org.exoplatform.portal.webui.page.UIPage;
import org.exoplatform.portal.webui.util.Util;

import io.meeds.content.activitylist.constant.ActivityListConstants;
import io.meeds.content.activitylist.service.ActivityListWindowService;

/**
 * The Activity List app. Its settings are its window preferences, written by
 * its settings drawer through this portlet's action once layout lets the user
 * edit the page that stores the window, never on the CMS right: the right and
 * the rules are decided in
 * {@link ActivityListWindowService#getPreferencesToStore(String, long, String, Map)},
 * and only the preferences that method returns are stored. The view receives
 * only the values this portlet sets, never a stored preference.
 */
public class ActivityListPortlet extends GenericPortlet {

  public static final String               PAGE_REFERENCE_ATTRIBUTE = "pageRef";

  public static final String               APPLICATION_ID_ATTRIBUTE = "applicationId";

  public static final String               CAN_EDIT_ATTRIBUTE       = "canEdit";

  public static final String               SETTINGS_ATTRIBUTE       = "settings";

  public static final String               ADMINISTRATOR_ATTRIBUTE  = "administrator";

  private static ActivityListWindowService activityListWindowService;

  private String                           viewPath;

  @Override
  public void init(PortletConfig config) throws PortletException {
    super.init(config);
    viewPath = config.getInitParameter("portlet-view-dispatched-file-path");
    if (StringUtils.isBlank(viewPath)) {
      throw new IllegalStateException("Portlet init parameter 'portlet-view-dispatched-file-path' is mandatory");
    }
  }

  @Override
  public void processAction(ActionRequest request, ActionResponse response) throws PortletException, IOException {
    ActivityListWindowService windowService = getActivityListWindowService();
    if (windowService == null) {
      throw new PortletException("Activity List settings can't be saved without the page layout service");
    }
    Map<String, String> submitted = new HashMap<>();
    for (String name : ActivityListConstants.PREFERENCE_NAMES) {
      String value = request.getParameter(name);
      if (value != null) {
        submitted.put(name, value);
      }
    }
    Map<String, String> preferencesToStore;
    try {
      preferencesToStore = windowService.getPreferencesToStore(getPageReference(),
                                                               getApplicationId(),
                                                               request.getRemoteUser(),
                                                               submitted);
    } catch (IllegalAccessException | IllegalArgumentException e) {
      throw new PortletException(e.getMessage());
    }
    PortletPreferences preferences = request.getPreferences();
    for (Map.Entry<String, String> preference : preferencesToStore.entrySet()) {
      preferences.setValue(preference.getKey(), preference.getValue());
    }
    preferences.store();
  }

  @Override
  protected void doView(RenderRequest request, RenderResponse response) throws PortletException, IOException {
    String pageReference = getPageReference();
    long applicationId = getApplicationId();
    ActivityListWindowService windowService = getActivityListWindowService();
    request.setAttribute(PAGE_REFERENCE_ATTRIBUTE, StringUtils.defaultString(pageReference));
    request.setAttribute(APPLICATION_ID_ATTRIBUTE, String.valueOf(applicationId));
    boolean canEdit = windowService != null && windowService.canEditWindow(pageReference, applicationId, request.getRemoteUser());
    request.setAttribute(CAN_EDIT_ATTRIBUTE, canEdit);
    // The settings as the app's rules read them, never a stored preference as
    // it is: all of them for an editor, the display ones for any other viewer
    request.setAttribute(SETTINGS_ATTRIBUTE, getSettings(windowService, canEdit, toMap(request.getPreferences())));
    request.setAttribute(ADMINISTRATOR_ATTRIBUTE, canEdit && windowService.isPlatformAdministrator(request.getRemoteUser()));
    getPortletContext().getRequestDispatcher(viewPath).include(request, response);
  }

  /**
   * @return all the settings for an editor, the display ones for any other
   *         viewer, as the app's rules read them
   */
  protected String getSettings(ActivityListWindowService windowService, boolean canEdit, Map<String, String> preferences) {
    if (windowService == null) {
      return "{}";
    }
    return canEdit ? windowService.getEditorSettings(preferences) : windowService.getViewSettings(preferences);
  }

  private Map<String, String> toMap(PortletPreferences preferences) {
    Map<String, String> values = new HashMap<>();
    if (preferences != null) {
      preferences.getMap().forEach((name, value) -> values.put(name, value == null || value.length == 0 ? null : value[0]));
    }
    return values;
  }

  /**
   * @return the page holding the rendered window, null outside a page: the
   *         right is decided on that page only when its stored layout holds
   *         the window
   */
  protected String getPageReference() {
    UIPage page = Util.getUIPage();
    return page == null ? null : page.getPageId();
  }

  /**
   * @return the storage id of the rendered window, 0 when it has none
   */
  protected long getApplicationId() {
    UIPortlet portlet = UIPortlet.getCurrentUIPortlet();
    return portlet == null ? 0 : NumberUtils.toLong(portlet.getStorageId());
  }

  protected ActivityListWindowService getActivityListWindowService() {
    if (activityListWindowService == null) {
      activityListWindowService = ExoContainerContext.getService(ActivityListWindowService.class);
    }
    return activityListWindowService;
  }

}
