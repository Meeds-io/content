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
package io.meeds.content.activitylist.plugin;

import static org.mockito.ArgumentMatchers.argThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.services.resources.ResourceBundleService;
import org.exoplatform.services.security.Identity;

import io.meeds.content.activitylist.constant.ActivityListLeftOutReason;
import io.meeds.content.activitylist.constant.ActivityListType;
import io.meeds.content.activitylist.model.ActivityListLeftOutItem;
import io.meeds.layout.constant.EmailNoNewContent;
import io.meeds.content.activitylist.constant.ActivityListAudienceKind;
import io.meeds.content.activitylist.model.ActivityListAudience;
import io.meeds.content.activitylist.model.ActivityListItem;
import io.meeds.content.activitylist.model.ActivityListItemAccess;
import io.meeds.content.activitylist.model.ActivityListItemNumbers;
import io.meeds.content.activitylist.model.ActivityListResult;
import io.meeds.content.activitylist.model.ActivityListSelection;
import io.meeds.content.activitylist.model.ActivityListSettings;
import io.meeds.content.activitylist.service.ActivityListService;
import io.meeds.content.activitylist.service.ActivityListSettingsService;
import io.meeds.content.activitylist.util.ActivityListNumbersUtils;
import io.meeds.layout.model.AudienceAccess;
import io.meeds.layout.model.EmailBlock;
import io.meeds.layout.model.EmailListedItem;
import io.meeds.layout.model.EmailRenderContext;

@ExtendWith(MockitoExtension.class)
class ActivityListEmailRendererPluginTest {

  private static final ZoneId             ZONE        = ZoneId.of("Pacific/Kiritimati");

  private static final Map<String, String> PREFERENCES = Map.of("limit", "2");

  @Mock
  private ActivityListService             activityListService;

  @Mock
  private ActivityListSettingsService     activityListSettingsService;

  @Mock
  private ResourceBundleService           resourceBundleService;

  @InjectMocks
  private ActivityListEmailRendererPlugin plugin;

  @BeforeEach
  void setUp() {
    lenient().when(activityListService.getZone()).thenReturn(ZONE);
  }

  @Test
  void testTheItemsAreRenderedWithTheirNumbersAndTheirTitlesTold() {
    settings("Latest & <news>", "/portal/news");
    result(true, item("Travel <policy>", "/portal/x?a=1&b=2", 24, 8), item(null, "/portal/post", null, null));

    EmailBlock block = plugin.render(context(AudienceAccess.editor("editor")));

    assertTrue(block.html().startsWith("<h3>Latest &amp; &lt;news&gt;</h3>"), block.html());
    assertTrue(block.html().contains("<a href=\"/portal/x?a=1&amp;b=2\">Travel &lt;policy&gt;</a>"), block.html());
    ActivityListSelection activity = new ActivityListSelection("activity", "1");
    assertTrue(ActivityListNumbersUtils.hasSlot(block.html(), activity), block.html());
    assertFalse(ActivityListNumbersUtils.hasSlot(block.html(), new ActivityListSelection("activity", "2")), block.html());
    assertTrue(ActivityListNumbersUtils.fillHtml(block.html(), _ -> new ActivityListItemNumbers(24, 8)).contains("24 reactions, 8 comments"), block.html());
    assertTrue(block.html().contains(">/portal/post</a></p>"), block.html());
    assertTrue(block.html().endsWith("<p><a href=\"/portal/news\">See All</a></p>"), block.html());
    assertEquals(List.of("Travel <policy>"), block.items());
  }

  @Test
  void testEachItemIsToldWithWhoMayOpenIt() {
    settings(null, null);
    result(false,
           new ActivityListItem("news", "1", "11", "One", "/1", null, null),
           new ActivityListItem("news", "2", "12", "Two", "/2", null, null),
           new ActivityListItem("activity", "3", "3", "Three", "/3", null, null),
           new ActivityListItem("activity", "4", "4", "Four", "/4", null, null));
    when(activityListService.getItemAccess(new ActivityListSelection("news", "1"))).thenReturn(ActivityListItemAccess.ALL_USERS);
    when(activityListService.getItemAccess(new ActivityListSelection("news", "2"))).thenReturn(ActivityListItemAccess.ofSpace(5));
    when(activityListService.getItemAccess(new ActivityListSelection("activity", "3"))).thenReturn(ActivityListItemAccess.NO_USER);

    assertEquals(List.of(EmailListedItem.ofAllUsers("news", "1"),
                         EmailListedItem.ofSpace("news", "2", 5),
                         EmailListedItem.ofNoUser("activity", "3"),
                         EmailListedItem.ofNoUser("activity", "4")),
                 plugin.render(context(AudienceAccess.editor("editor"))).listed());
  }

  @Test
  void testSeeAllIsShownOnlyWhenMoreIsListed() {
    settings(null, "/portal/news");
    result(false, item("One", "/a", 1, 1));
    EmailBlock block = plugin.render(context(AudienceAccess.editor("editor")));
    assertFalse(block.html().contains("See All") || block.html().contains("<h3>"), block.html());
  }

  /** Never as a viewer: a list a user recipient could not open would reach them */
  @Test
  void testTheListIsTheEmailsAudiencesOnTheDayOfTheNewslettersZone() {
    settings(null, null);
    // A list that lists an item is read once
    result(false, item("First", "https://platform.example/a/1", null, null));
    plugin.render(context(AudienceAccess.everyUserRecipient(spaceId -> spaceId == 5)));
    plugin.render(context(AudienceAccess.editor("editor")));

    ArgumentCaptor<ActivityListAudience> audience = ArgumentCaptor.forClass(ActivityListAudience.class);
    ArgumentCaptor<LocalDate> day = ArgumentCaptor.forClass(LocalDate.class);
    verify(activityListService, times(2)).getItems(any(), audience.capture(), eq(Locale.ENGLISH), day.capture());
    ActivityListAudience everyone = audience.getAllValues().get(0);
    assertEquals(ActivityListAudienceKind.EVERY_USER_RECIPIENT, everyone.kind());
    assertTrue(everyone.recipientsAccess().noUserRecipientOutside(5));
    assertFalse(everyone.recipientsAccess().noUserRecipientOutside(6));
    assertEquals(ActivityListAudience.lastEditor("editor"), audience.getAllValues().get(1));
    assertEquals(LocalDate.now(ZONE), day.getValue());
  }

  /** A list of selected activities lists no period: empty, it has nothing new to miss and says nothing */
  @Test
  void testNoAudienceOrASelectionThatListsNothingShowsNothingAndSaysNothing() {
    settings(ActivityListType.SELECTED);
    result(false);
    assertNull(plugin.render(context(AudienceAccess.editor("editor"))));
    assertNull(plugin.render(context(null)));
    verify(activityListService, times(1)).getItems(any(), any(), any(), any());
  }

  /** The newsletter module warns a newsletter's managers on this answer */
  @Test
  void testAPeriodThatListsNothingShowsNothingAndSaysWhy() {
    for (ActivityListType type : List.of(ActivityListType.ANY_ACTIVITY, ActivityListType.POSTS, ActivityListType.ARTICLES)) {
      settings(type);
      when(activityListService.getItems(any(), any(), any(), any())).thenReturn(new ActivityListResult(List.of(), false, false));

      EmailBlock nothingPublished = plugin.render(context(AudienceAccess.editor("editor")));

      assertEquals(EmailNoNewContent.NOTHING_PUBLISHED, nothingPublished.noNewContent(), type.name());
      assertNull(nothingPublished.html());
      assertTrue(nothingPublished.listed().isEmpty());
    }
  }

  /** What the audience alone keeps out is read as its manager is told of it, a second time and only for a list that lists nothing */
  @Test
  void testAPeriodWhoseItemsTheAudienceKeepsOutSaysSo() {
    settings(ActivityListType.POSTS);
    when(activityListService.getItems(any(), argThat(audience -> audience != null && audience.manager() == null), any(), any()))
                                                                                                                         .thenReturn(new ActivityListResult(List.of(), false, false));
    when(activityListService.getItems(any(), argThat(audience -> audience != null && "editor".equals(audience.manager())), any(), any()))
                                                                                                                               .thenReturn(new ActivityListResult(List.of(),
                                                                                                                                                                  false,
                                                                                                                                                                  false,
                                                                                                                                                                  List.of(new ActivityListLeftOutItem("Private post",
                                                                                                                                                                                                      ActivityListLeftOutReason.RECIPIENTS))));

    assertEquals(EmailNoNewContent.NOTHING_OPEN, plugin.render(context(AudienceAccess.editor("editor"))).noNewContent());
  }

  @Test
  void testAPeriodWhoseReadStoppedAtItsBoundSaysSo() {
    settings(ActivityListType.POSTS);
    when(activityListService.getItems(any(), any(), any(), any())).thenReturn(new ActivityListResult(List.of(), false, true));

    assertEquals(EmailNoNewContent.LIST_CUT, plugin.render(context(AudienceAccess.editor("editor"))).noNewContent());
    // The bound tells enough: what the audience keeps out is not read
    verify(activityListService, times(1)).getItems(any(), any(), any(), any());
  }

  @Test
  void testAListThatListsItemsGivesNoReasonAndIsReadOnce() {
    settings(ActivityListType.POSTS);
    result(false, item("First", "https://platform.example/a/1", 2, 1));

    EmailBlock block = plugin.render(context(AudienceAccess.editor("editor")));

    assertNull(block.noNewContent());
    assertTrue(block.html().contains("First"));
    verify(activityListService, times(1)).getItems(any(), any(), any(), any());
  }

  /** The newsletter module reads with it what a campaign to come would list: the period is the one that holds the day given, the reason of an empty one read on that day too */
  @Test
  void testAListIsRenderedForTheDayItIsGiven() {
    settings(ActivityListType.POSTS);
    LocalDate day = LocalDate.of(2026, 12, 28);
    LocalDate emptyDay = day.plusDays(7);
    when(activityListService.getItems(any(), any(), any(), eq(day))).thenReturn(new ActivityListResult(List.of(item("First", "/a", 1, 1)), false, false));
    when(activityListService.getItems(any(), any(), any(), eq(emptyDay))).thenReturn(new ActivityListResult(List.of(), false, false));

    assertTrue(plugin.render(context(AudienceAccess.editor("editor")), day).html().contains("First"));
    assertEquals(EmailNoNewContent.NOTHING_PUBLISHED, plugin.render(context(AudienceAccess.editor("editor")), emptyDay).noNewContent());

    verify(activityListService, times(1)).getItems(any(), any(), any(), eq(day));
    // The list, then what its audience keeps out
    verify(activityListService, times(2)).getItems(any(), any(), any(), eq(emptyDay));
    verify(activityListService, times(3)).getItems(any(), any(), any(), any());
    assertNull(plugin.render(context(null), day));
  }

  /** An email composed now lists the period that holds today, in the lists' zone */
  @Test
  void testAListRenderedWithNoDayIsRenderedForToday() {
    settings(ActivityListType.POSTS);
    result(false, item("First", "/a", 1, 1));
    LocalDate before = LocalDate.now(ZONE);

    plugin.render(context(AudienceAccess.editor("editor")));

    LocalDate after = LocalDate.now(ZONE);
    ArgumentCaptor<LocalDate> day = ArgumentCaptor.forClass(LocalDate.class);
    verify(activityListService).getItems(any(), any(), any(), day.capture());
    assertTrue(day.getValue().equals(before) || day.getValue().equals(after), day.getValue().toString());
  }

  /** Such a list lists nothing, whatever is published: news targets are read by a list of articles alone, and a list of selected items reads none */
  @Test
  void testAListOfAPeriodThatNamesNoSpaceNorANewsTargetForArticlesHasNoSelection() {
    for (ActivityListType type : List.of(ActivityListType.ANY_ACTIVITY, ActivityListType.POSTS, ActivityListType.ARTICLES)) {
      sources(type, List.of(), List.of());
      assertTrue(plugin.hasNoSelection(PREFERENCES), type.name());
      sources(type, List.of(5L), List.of());
      assertFalse(plugin.hasNoSelection(PREFERENCES), type.name());
    }
    sources(ActivityListType.ARTICLES, List.of(), List.of("homepage"));
    assertFalse(plugin.hasNoSelection(PREFERENCES));
    sources(ActivityListType.POSTS, List.of(), List.of("homepage"));
    assertTrue(plugin.hasNoSelection(PREFERENCES));
    sources(ActivityListType.ANY_ACTIVITY, List.of(), List.of("homepage"));
    assertTrue(plugin.hasNoSelection(PREFERENCES));
    sources(ActivityListType.SELECTED, List.of(), List.of());
    assertFalse(plugin.hasNoSelection(PREFERENCES));
  }

  private void sources(ActivityListType type, List<Long> spaceIds, List<String> targetNames) {
    when(activityListSettingsService.readSettings(PREFERENCES)).thenReturn(new ActivityListSettings(type, spaceIds, targetNames, List.of(), List.of(), null, null, null,
                                                                                                    List.of(), 2, "Title", true, null));
  }

  private void settings(ActivityListType type) {
    when(activityListSettingsService.readSettings(PREFERENCES)).thenReturn(new ActivityListSettings(type, null, null, null, null, null, null, null, null, 2, "Title", true, null));
  }

  private void settings(String title, String seeAllUrl) {
    when(activityListSettingsService.readSettings(PREFERENCES)).thenReturn(new ActivityListSettings(null, null, null, null, null, null, null, null, null, 2, title, true, seeAllUrl));
  }

  private void result(boolean hasMore, ActivityListItem... items) {
    when(activityListService.getItems(any(), any(), any(), any())).thenReturn(new ActivityListResult(List.of(items), hasMore, false));
  }

  private ActivityListItem item(String title, String url, Integer reactions, Integer comments) {
    return new ActivityListItem("activity", "1", "1", title, url, reactions, comments);
  }

  private EmailRenderContext context(AudienceAccess access) {
    return new EmailRenderContext(PREFERENCES, Locale.ENGLISH, "https://platform.example", access, new Identity("editor"));
  }

}
