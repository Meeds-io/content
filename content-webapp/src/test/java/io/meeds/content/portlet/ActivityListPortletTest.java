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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.Map;

import javax.portlet.ActionRequest;
import javax.portlet.ActionResponse;
import javax.portlet.PortletConfig;
import javax.portlet.PortletContext;
import javax.portlet.PortletException;
import javax.portlet.PortletPreferences;
import javax.portlet.PortletRequestDispatcher;
import javax.portlet.RenderRequest;
import javax.portlet.RenderResponse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import io.meeds.content.activitylist.service.ActivityListWindowService;

class ActivityListPortletTest {

  private static final String       PAGE_REF = "portal::dw::highlights";

  private ActivityListWindowService windowService;

  private ActivityListPortlet       portlet;

  private ActionRequest             request;

  private PortletPreferences        preferences;

  @BeforeEach
  void setUp() {
    windowService = mock(ActivityListWindowService.class);
    portlet = new ActivityListPortlet() {
      @Override
      protected String getPageReference() {
        return PAGE_REF;
      }

      @Override
      protected long getApplicationId() {
        return 7L;
      }

      @Override
      protected ActivityListWindowService getActivityListWindowService() {
        return windowService;
      }
    };
    request = mock(ActionRequest.class);
    preferences = mock(PortletPreferences.class);
    when(request.getPreferences()).thenReturn(preferences);
    when(request.getRemoteUser()).thenReturn("mary");
  }

  /**
   * The render gives a viewer who may not edit the page the display settings
   * only and no administrator flag, and an editor all the settings and the
   * flag the platform gives them
   */
  @Test
  void theRenderGivesEachViewerWhatTheyMayRead() throws Exception {
    PortletConfig config = mock(PortletConfig.class);
    PortletContext context = mock(PortletContext.class);
    PortletRequestDispatcher dispatcher = mock(PortletRequestDispatcher.class);
    when(config.getInitParameter("portlet-view-dispatched-file-path")).thenReturn("/WEB-INF/jsp/activityList.jsp");
    when(config.getPortletContext()).thenReturn(context);
    when(context.getRequestDispatcher("/WEB-INF/jsp/activityList.jsp")).thenReturn(dispatcher);
    portlet.init(config);
    when(windowService.getViewSettings(any())).thenReturn("{\"headerTitle\":\"Latest\"}");
    when(windowService.getEditorSettings(any())).thenReturn("{\"spaceIds\":\"5\"}");
    when(windowService.isPlatformAdministrator("mary")).thenReturn(true);

    RenderRequest viewerRequest = renderRequest();
    when(windowService.canEditWindow(PAGE_REF, 7L, "mary")).thenReturn(false);
    portlet.doView(viewerRequest, mock(RenderResponse.class));
    verify(viewerRequest).setAttribute(ActivityListPortlet.CAN_EDIT_ATTRIBUTE, false);
    verify(viewerRequest).setAttribute(ActivityListPortlet.SETTINGS_ATTRIBUTE, "{\"headerTitle\":\"Latest\"}");
    verify(viewerRequest).setAttribute(ActivityListPortlet.ADMINISTRATOR_ATTRIBUTE, false);

    RenderRequest editorRequest = renderRequest();
    when(windowService.canEditWindow(PAGE_REF, 7L, "mary")).thenReturn(true);
    portlet.doView(editorRequest, mock(RenderResponse.class));
    verify(editorRequest).setAttribute(ActivityListPortlet.CAN_EDIT_ATTRIBUTE, true);
    verify(editorRequest).setAttribute(ActivityListPortlet.SETTINGS_ATTRIBUTE, "{\"spaceIds\":\"5\"}");
    verify(editorRequest).setAttribute(ActivityListPortlet.ADMINISTRATOR_ATTRIBUTE, true);

    // An editor who is not a platform administrator gets no administrator flag
    RenderRequest spaceEditorRequest = renderRequest();
    when(windowService.isPlatformAdministrator("mary")).thenReturn(false);
    portlet.doView(spaceEditorRequest, mock(RenderResponse.class));
    verify(spaceEditorRequest).setAttribute(ActivityListPortlet.CAN_EDIT_ATTRIBUTE, true);
    verify(spaceEditorRequest).setAttribute(ActivityListPortlet.ADMINISTRATOR_ATTRIBUTE, false);
    verify(dispatcher, org.mockito.Mockito.times(3)).include(any(), any());
  }

  private RenderRequest renderRequest() {
    RenderRequest renderRequest = mock(RenderRequest.class);
    PortletPreferences renderPreferences = mock(PortletPreferences.class);
    when(renderPreferences.getMap()).thenReturn(Map.of("spaceIds", new String[] { "5" }));
    when(renderRequest.getPreferences()).thenReturn(renderPreferences);
    when(renderRequest.getRemoteUser()).thenReturn("mary");
    return renderRequest;
  }

  /**
   * An editor gets all the settings, any other viewer the display ones only
   */
  @Test
  void theViewGetsTheSettingsItsViewerMayRead() {
    Map<String, String> preferences = Map.of("spaceIds", "5", "headerTitle", "Latest articles");
    when(windowService.getEditorSettings(preferences)).thenReturn("{\"spaceIds\":\"5\"}");
    when(windowService.getViewSettings(preferences)).thenReturn("{\"headerTitle\":\"Latest articles\"}");
    assertEquals("{\"spaceIds\":\"5\"}", portlet.getSettings(windowService, true, preferences));
    assertEquals("{\"headerTitle\":\"Latest articles\"}", portlet.getSettings(windowService, false, preferences));
    assertEquals("{}", portlet.getSettings(null, true, preferences));
  }

  /**
   * A refused or invalid write stores nothing: the right and the rules are
   * decided by the service before any value is read
   */
  @Test
  void aRefusedWriteStoresNothing() throws Exception {
    when(windowService.getPreferencesToStore(eq(PAGE_REF), eq(7L), eq("mary"), any())).thenThrow(new IllegalAccessException("refused"));
    assertThrows(PortletException.class, () -> portlet.processAction(request, mock(ActionResponse.class)));
    when(windowService.getPreferencesToStore(eq(PAGE_REF), eq(7L), eq("mary"), any())).thenThrow(new IllegalArgumentException("limit"));
    assertThrows(PortletException.class, () -> portlet.processAction(request, mock(ActionResponse.class)));
    verify(preferences, never()).setValue(anyString(), anyString());
    verify(preferences, never()).store();
  }

  /**
   * Only the app's own preference names are read from the request, and only
   * what the service returns is stored
   */
  @Test
  void onlyTheValidatedPreferencesAreStored() throws Exception {
    when(request.getParameter("limit")).thenReturn("5");
    when(request.getParameter("type")).thenReturn("POSTS");
    when(request.getParameter("name")).thenReturn("anotherSetting");
    when(request.getParameter("canEdit")).thenReturn("true");
    Map<String, String> toStore = new LinkedHashMap<>();
    toStore.put("limit", "5");
    toStore.put("type", "POSTS");
    when(windowService.getPreferencesToStore(eq(PAGE_REF), eq(7L), eq("mary"), any())).thenReturn(toStore);

    portlet.processAction(request, mock(ActionResponse.class));

    ArgumentCaptor<Map<String, String>> submitted = ArgumentCaptor.forClass(Map.class);
    verify(windowService).getPreferencesToStore(eq(PAGE_REF), eq(7L), eq("mary"), submitted.capture());
    assertEquals(Map.of("limit", "5", "type", "POSTS"), submitted.getValue());
    verify(preferences).setValue("limit", "5");
    verify(preferences).setValue("type", "POSTS");
    verify(preferences, never()).setValue(eq("name"), any());
    verify(preferences).store();
  }

}
