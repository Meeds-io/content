/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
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
import java.util.List;
import java.util.Random;

import javax.portlet.ActionRequest;
import javax.portlet.ActionResponse;
import javax.portlet.PortletConfig;
import javax.portlet.PortletException;
import javax.portlet.PortletPreferences;
import javax.portlet.RenderRequest;
import javax.portlet.RenderResponse;

import io.meeds.social.translation.model.TranslationField;
import io.meeds.social.translation.service.TranslationService;
import io.meeds.social.util.JsonUtils;
import lombok.SneakyThrows;
import org.apache.commons.collections4.MapUtils;
import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.api.settings.SettingService;
import org.exoplatform.commons.api.settings.SettingValue;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;

import io.meeds.content.news.plugin.NewsListHiddenApplicationPlugin;
import io.meeds.content.news.service.NewsTargetingService;
import io.meeds.content.news.utils.NewsUtils;
import io.meeds.content.util.ListViewSettingValues;
import io.meeds.content.util.NewsListSettingValues;
import io.meeds.social.cms.service.CMSService;
import io.meeds.social.hidden.service.HiddenApplicationService;
import io.meeds.social.portlet.CMSPortlet;

public class NewsListViewPortlet extends CMSPortlet {

  private static final Log    LOG            = ExoLogger.getLogger(NewsListViewPortlet.class);

  private static final String OBJECT_TYPE    = "newsListViewPortlet";

  private static final String APPLICATION_ID = "applicationId";

  private static final String ALLOW_HIDE_PARAMETER = "allowHide";

  private static final String SHOW_AGAIN_PARAMETER = "showAgain";

  // the settings the News List settings drawer saves
  private static final List<String> SETTING_NAMES = List.of("viewTemplate",
                                                            "newsTarget",
                                                            "selectedArticleIds",
                                                            "articlesSourceOption",
                                                            "showHeader",
                                                            "showSeeAll",
                                                            "showArticleTitle",
                                                            "showArticleSummary",
                                                            "showArticleImage",
                                                            "showArticleAuthor",
                                                            "showArticleSpace",
                                                            "showArticleReactions",
                                                            "showArticleDate",
                                                            "seeAllUrl",
                                                            "limit");

  // the settings whose value is true or false
  private static final List<String> FLAG_NAMES    = List.of("showHeader",
                                                            "showSeeAll",
                                                            "showArticleTitle",
                                                            "showArticleSummary",
                                                            "showArticleImage",
                                                            "showArticleAuthor",
                                                            "showArticleSpace",
                                                            "showArticleReactions",
                                                            "showArticleDate");

  private SettingService settingService;

  private TranslationService translationService;

  private HiddenApplicationService hiddenApplicationService;

  private NewsListHiddenApplicationPlugin newsListHiddenApplicationPlugin;

  private NewsTargetingService newsTargetingService;

  private CMSService cmsService;

  @Override
  public void init(PortletConfig config) throws PortletException {
    super.init(config);
    this.contentType = OBJECT_TYPE;
  }

  @Override
  @SneakyThrows
  protected void postSettingInit(PortletPreferences preferences, String name) {
    String data = preferences.getValue(DATA_INIT_PREFERENCE_NAME, null);
    String applicationId = getOrCreateApplicationId(preferences);
    if (StringUtils.isNotBlank(data)) {
      TranslationField translationField = JsonUtils.fromJsonString(data, TranslationField.class);
      if (translationField != null && MapUtils.isNotEmpty(translationField.getLabels())) {
        getTranslationService().saveTranslationLabels(translationField.getObjectType(), applicationId, translationField.getFieldName(), translationField.getLabels(), false);
      }
      savePreference(DATA_INIT_PREFERENCE_NAME, null);
    }
    initNewsListHeaderTranslationSettings(applicationId, name);
  }

  @Override
  public void processAction(ActionRequest request, ActionResponse response) throws PortletException, IOException {
    PortletPreferences preferences = request.getPreferences();
    if (!canEditSettings(preferences)) {
      // The instance's edit right only, like the Content List save; the view
      // offers the settings to the holders of that right
      throw new PortletException("Current user is not authorized to edit this News List instance");
    }
    if (!areValidValues(request)) {
      throw new PortletException("The News List settings hold a value of an unexpected shape");
    }
    for (String settingName : SETTING_NAMES) {
      String value = request.getParameter(settingName);
      if (value != null) {
        // a cleared target is stored blank, what the view reads as no target
        preferences.setValue(settingName, "newsTarget".equals(settingName) && NewsListSettingValues.isBlankTarget(value) ? "" : value);
      }
    }
    String allowHide = request.getParameter(ALLOW_HIDE_PARAMETER);
    if (allowHide != null) {
      saveHideAllowed(preferences.getValue(NAME, null), Boolean.parseBoolean(allowHide));
    }
    if (Boolean.parseBoolean(request.getParameter(SHOW_AGAIN_PARAMETER))) {
      // After the hiding option, which this save may have turned off, and
      // before the display options, as when turning the option off: a failure
      // leaves them unsaved
      showAgain(preferences.getValue(NAME, null));
    }
    preferences.store();
  }

  @Override
  public void doView(RenderRequest request, RenderResponse response) throws PortletException, IOException {
    String applicationId = getOrCreateApplicationId(request.getPreferences());
    request.getPreferences().setValue(APPLICATION_ID, applicationId);
    super.doView(request, response);
  }

  @Override
  protected void setViewRequestAttributes(String name, RenderRequest request, RenderResponse response) {
    boolean allowHide = getHiddenApplicationService().isHideAllowed(NewsListHiddenApplicationPlugin.APPLICATION_TYPE, name);
    request.setAttribute(ALLOW_HIDE_PARAMETER, allowHide);
    request.setAttribute("hidden",
                         allowHide && getHiddenApplicationService().isHidden(NewsListHiddenApplicationPlugin.APPLICATION_TYPE,
                                                                             name,
                                                                             request.getRemoteUser()));
    request.setAttribute("hiddenByUsers", allowHide && getNewsListHiddenApplicationPlugin().isHiddenByUsers(name, getCurrentIdentity()));
  }

  private void showAgain(String name) {
    try {
      getNewsListHiddenApplicationPlugin().showAgain(name, getCurrentIdentity());
    } catch (IllegalAccessException | IllegalArgumentException e) {
      // As the hiding option: only an editor of the window shows it again
      LOG.debug("News list not shown again to the users who hid it", e);
    }
  }

  private Identity getCurrentIdentity() {
    ConversationState conversationState = ConversationState.getCurrent();
    return conversationState == null ? null : conversationState.getIdentity();
  }

  private void saveHideAllowed(String name, boolean allowed) {
    try {
      getNewsListHiddenApplicationPlugin().saveHideAllowed(name, allowed, getCurrentIdentity());
    } catch (IllegalAccessException | IllegalArgumentException e) {
      // The option is kept for the window, not for the page: only its editors
      // change it, whoever else may save the other display options
      LOG.debug("News list hiding option not saved", e);
    }
  }

  private boolean areValidValues(ActionRequest request) {
    return NewsListSettingValues.isValidLimit(request.getParameter("limit"))
        && NewsListSettingValues.isValidSeeAllUrl(request.getParameter("seeAllUrl"))
        && NewsListSettingValues.isKnownTarget(request.getParameter("newsTarget"), getNewsTargetingService())
        && ListViewSettingValues.isValidViewTemplate(request.getParameter("viewTemplate"))
        && ListViewSettingValues.isValidSourceOption(request.getParameter("articlesSourceOption"))
        && ListViewSettingValues.isValidIdList(request.getParameter("selectedArticleIds"))
        && FLAG_NAMES.stream().allMatch(name -> ListViewSettingValues.isValidFlag(request.getParameter(name)));
  }

  // the instance's edit right of the current user
  private boolean canEditSettings(PortletPreferences preferences) {
    String name = preferences.getValue(NAME, null);
    if (StringUtils.isBlank(name)) {
      return false;
    }
    ConversationState conversationState = ConversationState.getCurrent();
    Identity currentIdentity = conversationState == null ? null : conversationState.getIdentity();
    return getCmsService().hasEditPermission(currentIdentity, contentType, name);
  }

  private CMSService getCmsService() {
    if (cmsService == null) {
      cmsService = ExoContainerContext.getService(CMSService.class);
    }
    return cmsService;
  }

  private String getOrCreateApplicationId(PortletPreferences preferences) {
    String applicationId = preferences.getValue(APPLICATION_ID, null);
    if (applicationId == null) {
      Random random = new Random();
      applicationId = String.valueOf(Math.abs(random.nextLong()));
      savePreference(APPLICATION_ID, applicationId);
    }
    return applicationId;
  }

  private void initNewsListHeaderTranslationSettings(String applicationId, String settingName) {
    SettingValue<?> storedSettingNameValue = getSettingService().get(NewsUtils.NEWS_LIST_VIEW_CONTEXT,
                                                                     NewsUtils.NEWS_LIST_VIEW_SCOPE,
                                                                     applicationId);
    String storedSettingName = storedSettingNameValue != null ? storedSettingNameValue.getValue().toString() : null;
    if (storedSettingName == null || !storedSettingName.equals(settingName)) {
      getSettingService().set(NewsUtils.NEWS_LIST_VIEW_CONTEXT,
                              NewsUtils.NEWS_LIST_VIEW_SCOPE,
                              applicationId,
                              SettingValue.create(settingName));
    }
  }

  private NewsTargetingService getNewsTargetingService() {
    if (newsTargetingService == null) {
      newsTargetingService = ExoContainerContext.getService(NewsTargetingService.class);
    }
    return newsTargetingService;
  }

  private SettingService getSettingService() {
    if (settingService == null) {
      settingService = ExoContainerContext.getService(SettingService.class);
    }
    return settingService;
  }

  private HiddenApplicationService getHiddenApplicationService() {
    if (hiddenApplicationService == null) {
      hiddenApplicationService = ExoContainerContext.getService(HiddenApplicationService.class);
    }
    return hiddenApplicationService;
  }

  private NewsListHiddenApplicationPlugin getNewsListHiddenApplicationPlugin() {
    if (newsListHiddenApplicationPlugin == null) {
      newsListHiddenApplicationPlugin = ExoContainerContext.getService(NewsListHiddenApplicationPlugin.class);
    }
    return newsListHiddenApplicationPlugin;
  }

  private TranslationService getTranslationService() {
    if (translationService == null) {
      translationService = ExoContainerContext.getService(TranslationService.class);
    }
    return translationService;
  }
}
