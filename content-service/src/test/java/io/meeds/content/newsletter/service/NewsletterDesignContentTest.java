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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import io.meeds.content.newsletter.model.NewsletterLiveSetting;
import io.meeds.layout.model.ApplicationSettingsContext;
import io.meeds.layout.plugin.EmailRendererPlugin;
import io.meeds.layout.service.EmailRendererService;

@ExtendWith(MockitoExtension.class)
class NewsletterDesignContentTest {

  @Mock
  private EmailRendererService    emailRendererService;

  @InjectMocks
  private NewsletterDesignContent newsletterDesignContent;

  /**
   * The record of live names holds a setting for each window of an
   * application that keys its content and names one: neither a window of an
   * application with no renderer or that keys nothing, nor a window naming
   * none
   */
  @Test
  void theNamedSettingsAreThoseOfTheWindowsOfApplicationsKeyingTheirContent() {
    EmailRendererPlugin image = mock(EmailRendererPlugin.class);
    EmailRendererPlugin list = mock(EmailRendererPlugin.class);
    when(image.getSettingType()).thenReturn("imagePortlet");
    when(emailRendererService.getRenderer("content/Image")).thenReturn(image);
    when(emailRendererService.getRenderer("content/ActivityList")).thenReturn(list);

    List<NewsletterLiveSetting> named = newsletterDesignContent.getNamedSettings(List.of(window("content/Image", "a"),
                                                                                         window("content/Image", " "),
                                                                                         window("content/Image", null),
                                                                                         window("content/ActivityList", "b"),
                                                                                         window("other/App", "c")));

    assertEquals(List.of(new NewsletterLiveSetting("imagePortlet", "a")), named);
  }

  private ApplicationSettingsContext window(String contentId, String name) {
    ApplicationSettingsContext window = new ApplicationSettingsContext();
    window.setContentId(contentId);
    window.setPreferences(name == null ? Map.of() : Map.of(NewsletterDesignContent.NAME_PREFERENCE, name));
    return window;
  }

}
