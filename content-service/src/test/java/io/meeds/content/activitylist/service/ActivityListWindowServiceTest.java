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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.ZoneId;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.TransientApplicationState;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.pom.spi.portlet.Portlet;

import io.meeds.content.activitylist.constant.ActivityListAudienceKind;
import io.meeds.content.activitylist.model.ActivityListAudience;
import io.meeds.content.activitylist.model.ActivityListResult;
import io.meeds.content.activitylist.model.ActivityListSettings;
import io.meeds.layout.model.AudienceAccess;
import io.meeds.layout.service.LayoutAclService;
import io.meeds.layout.service.PageAudienceService;
import io.meeds.layout.service.PageLayoutService;

@ExtendWith(MockitoExtension.class)
class ActivityListWindowServiceTest {

  private static final String         PAGE_REF = "portal::dw::highlights";

  private static final PageKey        PAGE_KEY = PageKey.parse(PAGE_REF);

  private static final String         USER     = "john";

  @Mock
  private PageLayoutService           pageLayoutService;

  @Mock
  private LayoutAclService            layoutAclService;

  @Mock
  private ActivityListService         activityListService;

  @Mock
  private ActivityListSettingsService activityListSettingsService;

  @Mock
  private UserACL                     userAcl;

  @Mock
  private PageAudienceService         pageAudienceService;

  @InjectMocks
  private ActivityListWindowService   service;

  @BeforeEach
  void setUp() {
    lenient().when(activityListService.getZone()).thenReturn(ZoneId.of("UTC"));
  }

  /**
   * The window is read from the page that stores it, for its viewer: the
   * page's view right and the window's own access decide through layout
   */
  @Test
  void theItemsOfAWindowAreComputedForItsViewer() throws Exception {
    when(pageLayoutService.getPageApplicationLayout(PAGE_KEY, 7L, USER)).thenReturn(window("content/ActivityList",
                                                                                            Map.of("limit", "5")));
    ActivityListSettings settings = org.mockito.Mockito.mock(ActivityListSettings.class);
    when(activityListSettingsService.readSettings(Map.of("limit", "5"))).thenReturn(settings);
    ActivityListResult result = ActivityListResult.empty();
    ArgumentCaptor<ActivityListAudience> audience = ArgumentCaptor.forClass(ActivityListAudience.class);
    when(activityListService.getItems(eq(settings), audience.capture(), eq(Locale.FRENCH), any())).thenReturn(result);
    assertSame(result, service.getWindowItems(PAGE_REF, 7L, USER, Locale.FRENCH));
    assertEquals(ActivityListAudienceKind.VIEWER, audience.getValue().kind());
    assertEquals(USER, audience.getValue().username());
  }

  /**
   * On a page sent to recipients, the list is computed for whom layout
   * answers: every user recipient, through the answer's own check of a space,
   * or the one who answers for its content
   */
  @Test
  void theItemsOfAPageSentToRecipientsAreComputedForWhomLayoutAnswers() throws Exception {
    when(pageLayoutService.getPageApplicationLayout(PAGE_KEY, 7L, USER)).thenReturn(window("content/ActivityList", Map.of()));
    ActivityListSettings settings = org.mockito.Mockito.mock(ActivityListSettings.class);
    when(activityListSettingsService.readSettings(Map.of())).thenReturn(settings);
    ArgumentCaptor<ActivityListAudience> audience = ArgumentCaptor.forClass(ActivityListAudience.class);
    when(activityListService.getItems(eq(settings), audience.capture(), eq(Locale.ENGLISH), any())).thenReturn(ActivityListResult.empty());
    when(pageAudienceService.getAudienceAccess(PAGE_KEY, USER)).thenReturn(AudienceAccess.everyUserRecipient(spaceId -> spaceId == 4L),
                                                                         AudienceAccess.editor("mary"));

    service.getWindowItems(PAGE_REF, 7L, USER, Locale.ENGLISH);
    assertEquals(ActivityListAudienceKind.EVERY_USER_RECIPIENT, audience.getValue().kind());
    assertTrue(audience.getValue().recipientsAccess().noUserRecipientOutside(4L));
    assertFalse(audience.getValue().recipientsAccess().noUserRecipientOutside(5L));

    service.getWindowItems(PAGE_REF, 7L, USER, Locale.ENGLISH);
    assertEquals(ActivityListAudienceKind.LAST_EDITOR, audience.getValue().kind());
    assertEquals("mary", audience.getValue().username());
  }

  /**
   * Only the requester's own draft, the page builder's, tells them which items
   * are left out: neither the live page nor a regular page's draft does, nor
   * a draft whose recipients can't be told
   */
  @Test
  void onlyTheBuilderTellsItsManagerWhatIsLeftOut() throws Exception {
    PageKey draft = PageKey.parse(PAGE_REF + "_draft_" + USER);
    when(pageLayoutService.getPageApplicationLayout(any(), eq(7L), eq(USER))).thenReturn(window("content/ActivityList", Map.of()));
    ArgumentCaptor<ActivityListAudience> audience = ArgumentCaptor.forClass(ActivityListAudience.class);
    when(activityListService.getItems(any(), audience.capture(), any(), any())).thenReturn(ActivityListResult.empty());
    when(pageAudienceService.getAudienceAccess(draft, USER)).thenReturn(AudienceAccess.everyUserRecipient(spaceId -> false),
                                                                      AudienceAccess.editor(USER),
                                                                      null,
                                                                      PageAudienceService.FAILED_ANSWER);
    when(pageAudienceService.getAudienceAccess(PAGE_KEY, USER)).thenReturn(AudienceAccess.everyUserRecipient(spaceId -> false));

    service.getWindowItems(draft.format(), 7L, USER, Locale.ENGLISH);
    assertEquals(USER, audience.getValue().manager());
    assertEquals(ActivityListAudienceKind.EVERY_USER_RECIPIENT, audience.getValue().kind());
    service.getWindowItems(draft.format(), 7L, USER, Locale.ENGLISH);
    assertEquals(USER, audience.getValue().manager());
    service.getWindowItems(draft.format(), 7L, USER, Locale.ENGLISH);
    assertNull(audience.getValue().manager());
    service.getWindowItems(draft.format(), 7L, USER, Locale.ENGLISH);
    assertNull(audience.getValue().manager());
    assertEquals(ActivityListAudienceKind.EVERY_USER_RECIPIENT, audience.getValue().kind());
    service.getWindowItems(PAGE_REF, 7L, USER, Locale.ENGLISH);
    assertNull(audience.getValue().manager());
  }

  @Test
  void aWindowThePageDoesNotHoldOrTheViewerMayNotSeeIsNotFound() throws Exception {
    when(pageLayoutService.getPageApplicationLayout(PAGE_KEY, 7L, USER)).thenThrow(IllegalAccessException.class);
    assertThrows(ObjectNotFoundException.class, () -> service.getWindowItems(PAGE_REF, 7L, USER, Locale.ENGLISH));
    when(pageLayoutService.getPageApplicationLayout(PAGE_KEY, 8L, USER)).thenThrow(ObjectNotFoundException.class);
    assertThrows(ObjectNotFoundException.class, () -> service.getWindowItems(PAGE_REF, 8L, USER, Locale.ENGLISH));
    when(pageLayoutService.getPageApplicationLayout(PAGE_KEY, 9L, USER)).thenReturn(window("content/Links", Map.of()));
    assertThrows(ObjectNotFoundException.class, () -> service.getWindowItems(PAGE_REF, 9L, USER, Locale.ENGLISH));
    assertThrows(ObjectNotFoundException.class, () -> service.getWindowItems("not a page", 7L, USER, Locale.ENGLISH));
    verify(activityListService, never()).getItems(any(), any(), any(), any());
  }

  /**
   * The write right is layout's edit answer on the page that stores the
   * window, asked only once that page's stored layout holds it
   */
  @Test
  void theWriteRightIsTheEditRightOfThePageStoringTheWindow() throws Exception {
    when(pageLayoutService.getPageApplicationLayout(PAGE_KEY, 7L, USER)).thenReturn(window("content/ActivityList", Map.of()));
    when(layoutAclService.canEditPage(PAGE_KEY, USER)).thenReturn(true);
    assertTrue(service.canEditWindow(PAGE_REF, 7L, USER));
    when(layoutAclService.canEditPage(PAGE_KEY, USER)).thenReturn(false);
    assertFalse(service.canEditWindow(PAGE_REF, 7L, USER));
    // Without the edit right the stored layout is not read
    verify(pageLayoutService, org.mockito.Mockito.times(1)).getPageApplicationLayout(PAGE_KEY, 7L, USER);

    when(layoutAclService.canEditPage(PAGE_KEY, USER)).thenReturn(true);
    when(pageLayoutService.getPageApplicationLayout(PAGE_KEY, 8L, USER)).thenThrow(ObjectNotFoundException.class);
    assertFalse(service.canEditWindow(PAGE_REF, 8L, USER));
    assertFalse(service.canEditWindow(null, 7L, USER));
    assertFalse(service.canEditWindow(PAGE_REF, 7L, null));
  }

  @Test
  void settingsAreValidatedOnlyAfterTheWriteRightPasses() throws Exception {
    when(pageLayoutService.getPageApplicationLayout(PAGE_KEY, 7L, USER)).thenReturn(window("content/ActivityList",
                                                                                            Map.of("limit", "3")));
    when(layoutAclService.canEditPage(PAGE_KEY, USER)).thenReturn(false);
    Map<String, String> submitted = Map.of("limit", "5");
    assertThrows(IllegalAccessException.class, () -> service.getPreferencesToStore(PAGE_REF, 7L, USER, submitted));
    verify(activityListSettingsService, never()).validatePreferences(anyMap(), anyMap(), anyString());

    when(layoutAclService.canEditPage(PAGE_KEY, USER)).thenReturn(true);
    when(activityListSettingsService.validatePreferences(Map.of("limit", "3"), submitted, USER)).thenReturn(Map.of("limit", "5"));
    assertEquals(Map.of("limit", "5"), service.getPreferencesToStore(PAGE_REF, 7L, USER, submitted));
  }

  @Test
  void aWindowOutsideAPageIsNeverEditable() throws Exception {
    assertThrows(IllegalAccessException.class, () -> service.getPreferencesToStore(null, 7L, USER, Map.of()));
    verify(pageLayoutService, never()).getPageApplicationLayout(any(), anyLong(), anyString());
  }

  @Test
  void aViewerGetsOnlyTheDisplaySettings() {
    when(activityListSettingsService.readSettings(Map.of())).thenReturn(io.meeds.content.activitylist.util.ActivityListPreferenceUtils.read(
                                                                                                                                              Map.of("headerTitle",
                                                                                                                                                     "Latest articles",
                                                                                                                                                     "spaceIds",
                                                                                                                                                     "5",
                                                                                                                                                     "showNumbers",
                                                                                                                                                     "false")));
    String settings = service.getViewSettings(Map.of());
    assertTrue(settings.contains("\"headerTitle\":\"Latest articles\""), settings);
    assertTrue(settings.contains("\"showNumbers\":\"false\""), settings);
    assertTrue(settings.contains("\"seeAllUrl\":\"\""), settings);
    assertFalse(settings.contains("spaceIds"), settings);
  }

  private Application window(String contentId, Map<String, String> preferences) {
    Application application = new Application("7");
    Portlet portlet = new Portlet();
    preferences.forEach((name, value) -> portlet.putPreference(new org.exoplatform.portal.pom.spi.portlet.Preference(name, value, false)));
    application.setState(new TransientApplicationState(contentId, portlet));
    return application;
  }

}
