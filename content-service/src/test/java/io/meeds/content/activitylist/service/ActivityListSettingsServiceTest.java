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

import static io.meeds.content.activitylist.constant.ActivityListConstants.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.manager.ActivityManager;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.content.activitylist.constant.ActivityListPeriod;
import io.meeds.content.activitylist.constant.ActivityListType;
import io.meeds.content.activitylist.model.ActivityListSelection;
import io.meeds.content.activitylist.model.ActivityListSettings;
import io.meeds.content.news.model.News;
import io.meeds.content.news.rest.model.NewsTargetingEntity;
import io.meeds.content.news.service.NewsService;
import io.meeds.content.news.service.NewsTargetingService;
import io.meeds.social.category.model.Category;
import io.meeds.social.category.service.CategoryService;

@ExtendWith(MockitoExtension.class)
class ActivityListSettingsServiceTest {

  private static final String         USER    = "mary";

  private static final ActivityListSettings EMPTY = settings(ActivityListType.ANY_ACTIVITY, List.of(), List.of(), List.of(), List.of());

  @Mock
  private UserACL                     userAcl;

  @Mock
  private SpaceService                spaceService;

  @Mock
  private ActivityManager             activityManager;

  @Mock
  private NewsService                 newsService;

  @Mock
  private NewsTargetingService        newsTargetingService;

  @Mock
  private CategoryService             categoryService;

  @InjectMocks
  private ActivityListSettingsService service;

  private Identity                    identity;

  @BeforeEach
  void setUp() {
    identity = new Identity(USER);
    lenient().when(userAcl.getUserIdentity(USER)).thenReturn(identity);
  }

  @Test
  void unknownWriterIsRefused() {
    assertThrows(IllegalAccessException.class, () -> service.validateSettings(EMPTY, EMPTY, "ghost"));
  }

  @Test
  void displayValuesAreChecked() {
    assertThrows(IllegalArgumentException.class, () -> service.validateSettings(EMPTY, withLimit(EMPTY, 0), USER));
    assertThrows(IllegalArgumentException.class, () -> service.validateSettings(EMPTY, withLimit(EMPTY, 21), USER));
    ActivityListSettings longTitle = new ActivityListSettings(EMPTY.type(), List.of(), List.of(), List.of(), List.of(), EMPTY.period(),
                                                              null, null, List.of(), 3, "x".repeat(MAX_TITLE_LENGTH + 1), true, null);
    assertThrows(IllegalArgumentException.class, () -> service.validateSettings(EMPTY, longTitle, USER));
    ActivityListSettings badUrl = new ActivityListSettings(EMPTY.type(), List.of(), List.of(), List.of(), List.of(), EMPTY.period(),
                                                           null, null, List.of(), 3, null, true, "javascript:alert(1)");
    assertThrows(IllegalArgumentException.class, () -> service.validateSettings(EMPTY, badUrl, USER));
    assertEquals(20, assertDoesNotThrow(withLimit(EMPTY, 20)).limit());
  }

  @Test
  void aCategoryCantBeInBothLists() {
    lenient().when(categoryService.getCategory(1L)).thenReturn(mock(Category.class));
    ActivityListSettings submitted = settings(ActivityListType.POSTS, List.of(), List.of(), List.of(1L), List.of(1L));
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> service.validateSettings(EMPTY, submitted, USER));
    assertEquals(CATEGORY_IN_BOTH_LISTS, e.getMessage());
  }

  @Test
  void newsTargetsAreSourcesOfArticlesOnly() {
    ActivityListSettings submitted = settings(ActivityListType.POSTS, List.of(), List.of("snapshot"), List.of(), List.of());
    assertThrows(IllegalArgumentException.class, () -> service.validateSettings(EMPTY, submitted, USER));
  }

  @Test
  void aSpaceAdministratorAddsOnlyTheSpacesTheyManage() throws Exception {
    Space managed = space("1");
    Space other = space("2");
    when(spaceService.getSpaceById("1")).thenReturn(managed);
    when(spaceService.getSpaceById("2")).thenReturn(other);
    when(spaceService.isManager(managed, USER)).thenReturn(true);
    when(spaceService.isManager(other, USER)).thenReturn(false);
    assertEquals(List.of(1L), service.validateSettings(EMPTY, spaces(List.of(1L)), USER).spaceIds());
    assertThrows(IllegalAccessException.class, () -> service.validateSettings(EMPTY, spaces(List.of(1L, 2L)), USER));
    assertThrows(IllegalArgumentException.class, () -> service.validateSettings(EMPTY, spaces(List.of(3L)), USER));
  }

  @Test
  void aPlatformAdministratorAddsAnySpace() throws Exception {
    when(userAcl.isAdministrator(identity)).thenReturn(true);
    when(spaceService.getSpaceById("2")).thenReturn(space("2"));
    assertEquals(List.of(2L), service.validateSettings(EMPTY, spaces(List.of(2L)), USER).spaceIds());
    verify(spaceService, never()).isManager(any(Space.class), anyString());
  }

  @Test
  void aStoredSourceIsLeftUnchecked() throws Exception {
    ActivityListSettings stored = spaces(List.of(2L));
    assertEquals(List.of(2L), service.validateSettings(stored, spaces(List.of(2L)), USER).spaceIds());
    verify(spaceService, never()).getSpaceById(anyString());
  }

  @Test
  void aNewsTargetIsOneTheWriterMayPublishTo() throws Exception {
    when(newsTargetingService.getAllTargets()).thenReturn(List.of(target("snapshot"), target("latest")));
    when(newsTargetingService.getAllowedTargets(identity)).thenReturn(List.of(target("snapshot")));
    assertEquals(List.of("snapshot"), service.validateSettings(EMPTY, targets(List.of("snapshot")), USER).targetNames());
    assertThrows(IllegalAccessException.class, () -> service.validateSettings(EMPTY, targets(List.of("latest")), USER));
    assertThrows(IllegalArgumentException.class, () -> service.validateSettings(EMPTY, targets(List.of("unknown")), USER));
  }

  @Test
  void aSelectedItemIsOneTheWriterMayView() throws Exception {
    ExoSocialActivity viewable = activity(false);
    ExoSocialActivity hidden = activity(false);
    ExoSocialActivity comment = activity(true);
    when(activityManager.getActivity("1")).thenReturn(viewable);
    when(activityManager.getActivity("2")).thenReturn(hidden);
    when(activityManager.getActivity("3")).thenReturn(comment);
    when(activityManager.isActivityViewable(viewable, identity)).thenReturn(true);
    when(activityManager.isActivityViewable(hidden, identity)).thenReturn(false);
    News article = new News();
    when(newsService.getNewsArticleById("4")).thenReturn(article);
    when(newsService.canViewNews(article, USER)).thenReturn(true);

    ActivityListSettings result = service.validateSettings(EMPTY, selected(List.of(selection(ACTIVITY_OBJECT_TYPE, "1"),
                                                                                     selection(ARTICLE_OBJECT_TYPE, "4"))), USER);
    assertEquals(2, result.selections().size());
    assertTrue(result.spaceIds().isEmpty());
    assertThrows(IllegalAccessException.class,
                 () -> service.validateSettings(EMPTY, selected(List.of(selection(ACTIVITY_OBJECT_TYPE, "2"))), USER));
    assertThrows(IllegalArgumentException.class,
                 () -> service.validateSettings(EMPTY, selected(List.of(selection(ACTIVITY_OBJECT_TYPE, "3"))), USER));
    assertThrows(IllegalArgumentException.class,
                 () -> service.validateSettings(EMPTY, selected(List.of(selection(ACTIVITY_OBJECT_TYPE, "5"))), USER));
  }

  /**
   * The values a type does not use are returned cleared, unchecked: the
   * selections of a list by its sources, as the sources of a list of selected
   * items above
   */
  @Test
  void theSelectionsOfAListByItsSourcesAreClearedUnchecked() throws Exception {
    ActivityListSettings submitted = new ActivityListSettings(ActivityListType.ANY_ACTIVITY, List.of(), List.of(), List.of(), List.of(),
                                                              ActivityListPeriod.WEEK, null, null,
                                                              List.of(selection(ACTIVITY_OBJECT_TYPE, "2")), 3, null, true, null);

    assertTrue(service.validateSettings(EMPTY, submitted, USER).selections().isEmpty());
    verifyNoInteractions(activityManager);
  }

  /**
   * The rules' bounds and references: more than 50 sources, news targets
   * included, more than 50 included or excluded categories, more than 20
   * selections, an unknown category, an unknown or unviewable selected
   * article and a hidden activity are refused
   */
  @Test
  void boundsAndUnknownReferencesAreRefused() {
    List<Long> manySpaces = java.util.stream.LongStream.rangeClosed(1, 51).boxed().toList();
    assertThrows(IllegalArgumentException.class, () -> service.validateSettings(manySpaces(manySpaces), manySpaces(manySpaces), USER));
    ActivityListSettings manyCategories = settings(ActivityListType.POSTS, List.of(), List.of(), manySpaces, List.of());
    assertThrows(IllegalArgumentException.class, () -> service.validateSettings(manyCategories, manyCategories, USER));
    List<ActivityListSelection> manySelections = new java.util.ArrayList<>();
    for (int i = 1; i <= 21; i++) {
      manySelections.add(selection(ACTIVITY_OBJECT_TYPE, String.valueOf(i)));
    }
    assertThrows(IllegalArgumentException.class, () -> service.validateSettings(selected(manySelections), selected(manySelections), USER));
    when(categoryService.getCategory(7L)).thenReturn(null);
    assertThrows(IllegalArgumentException.class,
                 () -> service.validateSettings(EMPTY, settings(ActivityListType.POSTS, List.of(), List.of(), List.of(7L), List.of()), USER));
    ActivityListSettings manyExcluded = settings(ActivityListType.POSTS, List.of(), List.of(), List.of(), manySpaces);
    assertThrows(IllegalArgumentException.class, () -> service.validateSettings(manyExcluded, manyExcluded, USER));
    // News targets count among the sources
    ActivityListSettings spacesAndTarget = settings(ActivityListType.ARTICLES, manySpaces.subList(0, 50), List.of("snapshot"), List.of(),
                                                    List.of());
    assertThrows(IllegalArgumentException.class, () -> service.validateSettings(spacesAndTarget, spacesAndTarget, USER));
    // A selected article that doesn't exist, or that the writer may not view
    assertThrows(IllegalArgumentException.class,
                 () -> service.validateSettings(EMPTY, selected(List.of(selection(ARTICLE_OBJECT_TYPE, "9"))), USER));
    News unviewable = new News();
    unviewable.setId("10");
    when(newsService.getNewsArticleById("10")).thenReturn(unviewable);
    when(newsService.canViewNews(unviewable, USER)).thenReturn(false);
    assertThrows(IllegalAccessException.class,
                 () -> service.validateSettings(EMPTY, selected(List.of(selection(ARTICLE_OBJECT_TYPE, "10"))), USER));
    ExoSocialActivity hidden = activity(false);
    when(hidden.isHidden()).thenReturn(true);
    when(activityManager.getActivity("8")).thenReturn(hidden);
    assertThrows(IllegalArgumentException.class,
                 () -> service.validateSettings(EMPTY, selected(List.of(selection(ACTIVITY_OBJECT_TYPE, "8"))), USER));
  }

  @Test
  void aPlatformAdministratorAddsAnyNewsTarget() throws Exception {
    when(userAcl.isAdministrator(identity)).thenReturn(true);
    when(newsTargetingService.getAllTargets()).thenReturn(List.of(target("snapshot"), target("latest")));
    assertEquals(List.of("latest"), service.validateSettings(EMPTY, targets(List.of("latest")), USER).targetNames());
    verify(newsTargetingService, never()).getAllowedTargets(any());
  }

  @Test
  void aChangedChosenPeriodMustBeValidAndAnUnchangedOnePasses() throws Exception {
    LocalDate from = LocalDate.of(2026, 12, 10);
    LocalDate to = LocalDate.of(2026, 12, 1);
    ActivityListSettings invalid = period(ActivityListPeriod.CUSTOM, from, to);
    assertThrows(IllegalArgumentException.class, () -> service.validateSettings(EMPTY, invalid, USER));
    assertEquals(from, service.validateSettings(invalid, invalid, USER).periodFrom());
    ActivityListSettings valid = period(ActivityListPeriod.CUSTOM, to, from);
    assertEquals(to, service.validateSettings(EMPTY, valid, USER).periodFrom());
    ActivityListSettings month = service.validateSettings(valid, period(ActivityListPeriod.MONTH, to, from), USER);
    assertNull(month.periodFrom());
    assertNull(month.periodTo());
  }

  private ActivityListSettings assertDoesNotThrow(ActivityListSettings submitted) {
    try {
      return service.validateSettings(EMPTY, submitted, USER);
    } catch (IllegalAccessException e) {
      throw new AssertionError(e);
    }
  }

  private static ActivityListSettings settings(ActivityListType type,
                                               List<Long> spaceIds,
                                               List<String> targetNames,
                                               List<Long> include,
                                               List<Long> exclude) {
    return new ActivityListSettings(type, spaceIds, targetNames, include, exclude, ActivityListPeriod.WEEK, null, null, List.of(), 3, null,
                                    true, null);
  }

  private static ActivityListSettings withLimit(ActivityListSettings settings, int limit) {
    return new ActivityListSettings(settings.type(), settings.spaceIds(), settings.targetNames(), settings.includeCategoryIds(),
                                    settings.excludeCategoryIds(), settings.period(), null, null, List.of(), limit, null, true, null);
  }

  private static ActivityListSettings manySpaces(List<Long> spaceIds) {
    return spaces(spaceIds);
  }

  private static ActivityListSettings spaces(List<Long> spaceIds) {
    return settings(ActivityListType.ANY_ACTIVITY, spaceIds, List.of(), List.of(), List.of());
  }

  private static ActivityListSettings targets(List<String> targetNames) {
    return settings(ActivityListType.ARTICLES, List.of(), targetNames, List.of(), List.of());
  }

  private static ActivityListSettings selected(List<ActivityListSelection> selections) {
    return new ActivityListSettings(ActivityListType.SELECTED, List.of(1L), List.of(), List.of(), List.of(), ActivityListPeriod.WEEK,
                                    null, null, selections, 3, null, true, null);
  }

  private static ActivityListSettings period(ActivityListPeriod period, LocalDate from, LocalDate to) {
    return new ActivityListSettings(ActivityListType.ANY_ACTIVITY, List.of(), List.of(), List.of(), List.of(), period, from, to,
                                    List.of(), 3, null, true, null);
  }

  private static ActivityListSelection selection(String objectType, String objectId) {
    return new ActivityListSelection(objectType, objectId);
  }

  private static Space space(String id) {
    Space space = new Space();
    space.setId(id);
    return space;
  }

  private static NewsTargetingEntity target(String name) {
    NewsTargetingEntity target = new NewsTargetingEntity();
    target.setName(name);
    return target;
  }

  private static ExoSocialActivity activity(boolean comment) {
    ExoSocialActivity activity = mock(ExoSocialActivity.class);
    lenient().when(activity.isComment()).thenReturn(comment);
    return activity;
  }

}
