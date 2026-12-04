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

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.Map;

import javax.portlet.ActionRequest;
import javax.portlet.ActionResponse;
import javax.portlet.PortletPreferences;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;

import io.meeds.content.news.plugin.NewsListHiddenApplicationPlugin;
import io.meeds.social.cms.service.CMSService;

class NewsListViewPortletTest {

  private static final String                    SETTING_NAME = "Untitled-news-list";

  private MockedStatic<ExoContainerContext>      containerContext;

  private NewsListHiddenApplicationPlugin        plugin;

  private PortletPreferences                     preferences;

  private Identity                               identity;

  @BeforeEach
  void setUp() {
    plugin = mock(NewsListHiddenApplicationPlugin.class);
    containerContext = mockStatic(ExoContainerContext.class);
    containerContext.when(() -> ExoContainerContext.getService(NewsListHiddenApplicationPlugin.class)).thenReturn(plugin);
    // the save is the instance's editors' only
    CMSService cmsService = mock(CMSService.class);
    when(cmsService.hasEditPermission(any(), any(), any())).thenReturn(true);
    containerContext.when(() -> ExoContainerContext.getService(CMSService.class)).thenReturn(cmsService);
    preferences = mock(PortletPreferences.class);
    when(preferences.getValue("name", null)).thenReturn(SETTING_NAME);
    identity = new Identity("editor");
    ConversationState.setCurrent(new ConversationState(identity));
  }

  @AfterEach
  void tearDown() {
    containerContext.close();
    ConversationState.setCurrent(null);
  }

  @Test
  void processActionShowsTheListAgainBeforeStoringItsSettings() throws Exception {
    new NewsListViewPortlet().processAction(actionRequest(Map.of("showAgain", "true", "limit", "4")), mock(ActionResponse.class));

    org.mockito.InOrder inOrder = org.mockito.Mockito.inOrder(plugin, preferences);
    inOrder.verify(plugin).showAgain(SETTING_NAME, identity);
    inOrder.verify(preferences).store();
    verify(preferences).setValue("limit", "4");
    verify(preferences, never()).setValue(org.mockito.ArgumentMatchers.eq("showAgain"), anyString());
  }

  @Test
  void processActionStoresNoSettingWhenShowingAgainFails() throws Exception {
    doThrow(new IllegalStateException("clear failed")).when(plugin).showAgain(any(), any());

    assertThrows(IllegalStateException.class,
                 () -> new NewsListViewPortlet().processAction(actionRequest(Map.of("showAgain", "true")),
                                                               mock(ActionResponse.class)));
    verify(preferences, never()).store();
  }

  @Test
  void processActionDoesNotShowTheListAgainUnlessAsked() throws Exception {
    new NewsListViewPortlet().processAction(actionRequest(Map.of("showAgain", "false")), mock(ActionResponse.class));

    verify(plugin, never()).showAgain(any(), any());
    verify(preferences).store();
  }

  private ActionRequest actionRequest(Map<String, String> parameters) {
    ActionRequest request = mock(ActionRequest.class);
    when(request.getPreferences()).thenReturn(preferences);
    when(request.getParameterNames()).thenReturn(Collections.enumeration(parameters.keySet()));
    parameters.forEach((name, value) -> when(request.getParameter(name)).thenReturn(value));
    return request;
  }

}
