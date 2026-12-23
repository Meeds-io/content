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
package io.meeds.content.newsletter.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.api.settings.SettingService;
import org.exoplatform.commons.api.settings.SettingValue;
import org.exoplatform.commons.api.settings.data.Context;
import org.exoplatform.commons.api.settings.data.Scope;

import io.meeds.content.newsletter.model.NewsletterDraftWindows;

/**
 * The record of a draft as its opening made it: one value per newsletter in
 * the platform's settings, read back as it was written.
 */
@ExtendWith(MockitoExtension.class)
class NewsletterDraftStorageTest {

  private static final Scope     SCOPE = Scope.APPLICATION.id("NewsletterDraft");

  @Mock
  private SettingService         settingService;

  @InjectMocks
  private NewsletterDraftStorage newsletterDraftStorage;

  @Test
  @SuppressWarnings({ "unchecked", "rawtypes" })
  void testTheDraftIsReadBackAsItsOpeningRecordedItUnderTheNewslettersKey() {
    NewsletterDraftWindows made = new NewsletterDraftWindows("opening-a", Map.of("15", Map.of("spaceIds", "3,4", "type", "ARTICLES")));

    newsletterDraftStorage.saveDraftWindows(3L, made);

    ArgumentCaptor<SettingValue> stored = ArgumentCaptor.forClass(SettingValue.class);
    verify(settingService).set(eq(Context.GLOBAL), eq(SCOPE), eq("3"), stored.capture());
    when(settingService.get(Context.GLOBAL, SCOPE, "3")).thenReturn(stored.getValue());
    assertEquals(made, newsletterDraftStorage.getDraftWindows(3L));
  }

  @Test
  void testANewsletterWithNoRecordHasNoDraftAsMade() {
    assertNull(newsletterDraftStorage.getDraftWindows(3L));

    when(settingService.get(any(), any(), eq("4"))).thenReturn((SettingValue) SettingValue.create(" "));
    assertNull(newsletterDraftStorage.getDraftWindows(4L));
  }

  @Test
  void testTheRecordIsDeletedUnderTheNewslettersKey() {
    newsletterDraftStorage.deleteDraftWindows(3L);

    verify(settingService).remove(Context.GLOBAL, SCOPE, "3");
  }

}
