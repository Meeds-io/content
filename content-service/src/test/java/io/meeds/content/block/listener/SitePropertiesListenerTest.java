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
package io.meeds.content.block.listener;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.services.listener.Event;
import org.exoplatform.services.listener.ListenerService;

import io.meeds.content.block.service.ContentBlockSiteService;

import jakarta.annotation.PostConstruct;

@ExtendWith(MockitoExtension.class)
class SitePropertiesListenerTest {

  private static final SiteKey    SITE_KEY = SiteKey.portal("public");

  @Mock
  private ContentBlockSiteService contentBlockSiteService;

  @Mock
  private ListenerService         listenerService;

  @InjectMocks
  private SitePropertiesListener   listener;

  /**
   * Spring calls {@link SitePropertiesListener#init()} only through its
   * annotation: kills the mutant that removes {@link PostConstruct}, which a
   * test calling the method by hand cannot see.
   */
  @Test
  void initIsCalledByTheContainer() throws Exception {
    assertTrue(SitePropertiesListener.class.getMethod("init").isAnnotationPresent(PostConstruct.class));
  }

  /**
   * The event names are a contract with layout's SiteLayoutService, which
   * broadcasts them: written literally here so a change of either constant
   * fails.
   */
  @Test
  void initListensToTheSitePublicationAndUpdate() {
    listener.init();

    verify(listenerService).addListener("layout.site.published", listener);
    verify(listenerService).addListener("layout.site.updated", listener);
  }

  @Test
  void onEventUpdatesTheLanguagesOfTheChangedSite() {
    listener.onEvent(new Event<>("layout.site.published", "root", SITE_KEY));

    verify(contentBlockSiteService).updateSiteProperties(SITE_KEY);
  }

  @Test
  void onEventKeepsTheLayoutSaveWhenTheLanguagesUpdateFails() {
    doThrow(new IllegalStateException("failure")).when(contentBlockSiteService).updateSiteProperties(SITE_KEY);

    assertDoesNotThrow(() -> listener.onEvent(new Event<>("layout.site.updated", "root", SITE_KEY)));
    verify(contentBlockSiteService).updateSiteProperties(SITE_KEY);
  }

}
