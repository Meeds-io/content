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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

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
import io.meeds.content.activitylist.util.ActivityListPeriodUtils;
import io.meeds.content.activitylist.util.ActivityListPreferenceUtils;
import io.meeds.content.news.model.News;
import io.meeds.content.news.rest.model.NewsTargetingEntity;
import io.meeds.content.news.service.NewsService;
import io.meeds.content.news.service.NewsTargetingService;
import io.meeds.content.utils.ApplicationSettingsUtils;
import io.meeds.social.category.service.CategoryService;

/**
 * The rules of an Activity List's settings: the one method every writer
 * calls before storing them, the settings drawer's portlet action and the AI
 * tools' settings plugin alike. A value the writer leaves unchanged passes
 * unchecked; every reader re-applies the value rules when reading
 * ({@link ActivityListPreferenceUtils#read(Map)}).
 */
@Service
public class ActivityListSettingsService {

  @Autowired
  private UserACL              userAcl;

  @Autowired
  private SpaceService         spaceService;

  @Autowired
  private ActivityManager      activityManager;

  @Autowired
  private NewsService          newsService;

  @Autowired
  private NewsTargetingService newsTargetingService;

  @Autowired
  private CategoryService      categoryService;

  /**
   * @return the settings a window's preferences hold
   */
  public ActivityListSettings readSettings(Map<String, String> preferences) {
    return ActivityListPreferenceUtils.read(preferences);
  }

  /**
   * @param  storedPreferences the window's current preferences
   * @param  submitted         the values a settings form posted, by
   *                             preference name
   * @param  username          the writer
   * @return                   the preferences to store
   * @throws IllegalAccessException   when the writer may not use a space, a
   *                                    news target or an item it adds
   * @throws IllegalArgumentException when a value is not accepted
   */
  public Map<String, String> validatePreferences(Map<String, String> storedPreferences,
                                                 Map<String, String> submitted,
                                                 String username) throws IllegalAccessException {
    ActivityListSettings settings = validateSettings(readSettings(storedPreferences),
                                                     ActivityListPreferenceUtils.parse(submitted),
                                                     username);
    return ActivityListPreferenceUtils.write(settings);
  }

  /**
   * @param  stored    the window's current settings
   * @param  submitted the settings a writer submits
   * @param  username  the writer
   * @return           the settings to store, the values its type does not
   *                   use cleared
   * @throws IllegalAccessException   when the writer may not use a space, a
   *                                    news target or an item it adds
   * @throws IllegalArgumentException when a value is not accepted
   */
  public ActivityListSettings validateSettings(ActivityListSettings stored,
                                               ActivityListSettings submitted,
                                               String username) throws IllegalAccessException {
    Identity aclIdentity = userAcl.getUserIdentity(username);
    if (aclIdentity == null) {
      throw new IllegalAccessException("activityList.notAllowed");
    }
    if (submitted.limit() < MIN_LIMIT || submitted.limit() > MAX_LIMIT) {
      throw ApplicationSettingsUtils.notAccepted(LIMIT_PREFERENCE);
    }
    if (submitted.title() != null && submitted.title().length() > MAX_TITLE_LENGTH) {
      throw ApplicationSettingsUtils.notAccepted(TITLE_PREFERENCE);
    }
    if (submitted.seeAllUrl() != null) {
      ApplicationSettingsUtils.toUrl(submitted.seeAllUrl(), SEE_ALL_URL_PREFERENCE);
    }
    if (submitted.type() == ActivityListType.SELECTED) {
      validateSelections(stored.selections(), submitted.selections(), username, aclIdentity);
      return new ActivityListSettings(ActivityListType.SELECTED,
                                      List.of(),
                                      List.of(),
                                      List.of(),
                                      List.of(),
                                      ActivityListPeriod.WEEK,
                                      null,
                                      null,
                                      submitted.selections(),
                                      submitted.limit(),
                                      submitted.title(),
                                      submitted.showNumbers(),
                                      submitted.seeAllUrl());
    }
    if (!submitted.targetNames().isEmpty() && submitted.type() != ActivityListType.ARTICLES) {
      throw ApplicationSettingsUtils.notAccepted(TARGET_NAMES_PREFERENCE);
    }
    if (submitted.spaceIds().size() + submitted.targetNames().size() > MAX_SOURCES) {
      throw ApplicationSettingsUtils.notAccepted(SPACE_IDS_PREFERENCE);
    }
    if (submitted.includeCategoryIds().size() > MAX_CATEGORIES || submitted.excludeCategoryIds().size() > MAX_CATEGORIES) {
      throw ApplicationSettingsUtils.notAccepted(INCLUDE_CATEGORIES_PREFERENCE);
    }
    if (CollectionUtils.containsAny(submitted.includeCategoryIds(), submitted.excludeCategoryIds())) {
      throw new IllegalArgumentException(CATEGORY_IN_BOTH_LISTS);
    }
    boolean administrator = isPlatformAdministrator(aclIdentity);
    validateSpaces(stored.spaceIds(), submitted.spaceIds(), username, administrator);
    validateTargets(stored.targetNames(), submitted.targetNames(), aclIdentity, administrator);
    validateCategories(stored, submitted);
    boolean customPeriod = submitted.period() == ActivityListPeriod.CUSTOM;
    boolean periodChanged = submitted.period() != stored.period()
                            || !Objects.equals(submitted.periodFrom(), stored.periodFrom())
                            || !Objects.equals(submitted.periodTo(), stored.periodTo());
    if (customPeriod && periodChanged && !ActivityListPeriodUtils.isValidPeriod(submitted.periodFrom(), submitted.periodTo())) {
      throw ApplicationSettingsUtils.notAccepted(PERIOD_FROM_PREFERENCE);
    }
    return new ActivityListSettings(submitted.type(),
                                    submitted.spaceIds(),
                                    submitted.targetNames(),
                                    submitted.includeCategoryIds(),
                                    submitted.excludeCategoryIds(),
                                    submitted.period(),
                                    customPeriod ? submitted.periodFrom() : null,
                                    customPeriod ? submitted.periodTo() : null,
                                    List.of(),
                                    submitted.limit(),
                                    submitted.title(),
                                    submitted.showNumbers(),
                                    submitted.seeAllUrl());
  }

  /**
   * @return true for a platform administrator, who may list any space and
   *         any news target
   */
  public boolean isPlatformAdministrator(Identity aclIdentity) {
    return userAcl.isAdministrator(aclIdentity);
  }

  private void validateSelections(List<ActivityListSelection> stored,
                                  List<ActivityListSelection> submitted,
                                  String username,
                                  Identity aclIdentity) throws IllegalAccessException {
    if (submitted.size() > MAX_LIMIT) {
      throw ApplicationSettingsUtils.notAccepted(SELECTED_ITEMS_PREFERENCE);
    }
    for (ActivityListSelection selection : added(stored, submitted)) {
      if (ACTIVITY_OBJECT_TYPE.equals(selection.objectType())) {
        ExoSocialActivity activity = activityManager.getActivity(selection.objectId());
        if (activity == null || activity.isComment() || activity.isHidden()) {
          throw ApplicationSettingsUtils.notAccepted(SELECTED_ITEMS_PREFERENCE);
        } else if (!activityManager.isActivityViewable(activity, aclIdentity)) {
          throw new IllegalAccessException("activityList.itemNotAllowed");
        }
      } else {
        News article = newsService.getNewsArticleById(selection.objectId());
        if (article == null) {
          throw ApplicationSettingsUtils.notAccepted(SELECTED_ITEMS_PREFERENCE);
        } else if (!newsService.canViewNews(article, username)) {
          throw new IllegalAccessException("activityList.itemNotAllowed");
        }
      }
    }
  }

  private void validateSpaces(List<Long> stored,
                              List<Long> submitted,
                              String username,
                              boolean administrator) throws IllegalAccessException {
    for (Long spaceId : added(stored, submitted)) {
      Space space = spaceService.getSpaceById(String.valueOf(spaceId));
      if (space == null) {
        throw ApplicationSettingsUtils.notAccepted(SPACE_IDS_PREFERENCE);
      } else if (!administrator && !spaceService.isManager(space, username)) {
        throw new IllegalAccessException("activityList.spaceNotAllowed");
      }
    }
  }

  private void validateTargets(List<String> stored,
                               List<String> submitted,
                               Identity aclIdentity,
                               boolean administrator) throws IllegalAccessException {
    List<String> added = added(stored, submitted);
    if (added.isEmpty()) {
      return;
    }
    List<String> existing = targetNames(newsTargetingService.getAllTargets());
    List<String> allowed = administrator ? existing : targetNames(newsTargetingService.getAllowedTargets(aclIdentity));
    for (String targetName : added) {
      if (!existing.contains(targetName)) {
        throw ApplicationSettingsUtils.notAccepted(TARGET_NAMES_PREFERENCE);
      } else if (!allowed.contains(targetName)) {
        throw new IllegalAccessException("activityList.targetNotAllowed");
      }
    }
  }

  private void validateCategories(ActivityListSettings stored, ActivityListSettings submitted) {
    List<Long> storedIds = new ArrayList<>(stored.includeCategoryIds());
    storedIds.addAll(stored.excludeCategoryIds());
    List<Long> submittedIds = new ArrayList<>(submitted.includeCategoryIds());
    submittedIds.addAll(submitted.excludeCategoryIds());
    for (Long categoryId : added(storedIds, submittedIds)) {
      if (categoryService.getCategory(categoryId) == null) {
        throw ApplicationSettingsUtils.notAccepted(INCLUDE_CATEGORIES_PREFERENCE);
      }
    }
  }

  private List<String> targetNames(List<NewsTargetingEntity> targets) {
    return targets == null ? List.of() : targets.stream().map(NewsTargetingEntity::getName).toList();
  }

  private <T> List<T> added(List<T> stored, List<T> submitted) {
    return submitted.stream().filter(value -> stored == null || !stored.contains(value)).toList();
  }

}
