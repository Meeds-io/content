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

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import org.exoplatform.services.resources.ResourceBundleService;

import io.meeds.content.activitylist.constant.ActivityListType;
import io.meeds.content.activitylist.model.ActivityListAudience;
import io.meeds.content.activitylist.model.ActivityListItem;
import io.meeds.content.activitylist.model.ActivityListItemAccess;
import io.meeds.content.activitylist.model.ActivityListResult;
import io.meeds.content.activitylist.model.ActivityListSelection;
import io.meeds.content.activitylist.model.ActivityListSettings;
import io.meeds.content.activitylist.service.ActivityListService;
import io.meeds.content.activitylist.service.ActivityListSettingsService;
import io.meeds.content.activitylist.util.ActivityListNumbersUtils;
import io.meeds.layout.constant.EmailNoNewContent;
import io.meeds.layout.model.AudienceAccess;
import io.meeds.layout.model.EmailBlock;
import io.meeds.layout.model.EmailListedItem;
import io.meeds.layout.model.EmailRenderContext;
import io.meeds.layout.plugin.EmailRendererPlugin;

/**
 * The Activity List in a newsletter's email: what its settings list for the
 * email's audience on the day it is composed. Its settings are the window's
 * preferences: it keys no setting.
 */
@Service
@Profile("layout")
public class ActivityListEmailRendererPlugin implements EmailRendererPlugin {

  public static final String          APPLICATION_KEY = "content/ActivityList";

  static final String                 BUNDLE          = "locale.portlet.content.Content";

  static final String                 NUMBERS_KEY     = "activityList.numbers";

  static final String                 SEE_ALL_KEY     = "activityList.seeAll";

  @Autowired
  private ActivityListService         activityListService;

  @Autowired
  private ActivityListSettingsService activityListSettingsService;

  @Autowired
  private ResourceBundleService       resourceBundleService;

  @Override
  public String getApplicationKey() {
    return APPLICATION_KEY;
  }

  @Override
  public EmailBlock render(EmailRenderContext context) {
    return render(context, LocalDate.now(activityListService.getZone()));
  }

  /**
   * Renders a window for an email composed on a given day: the newsletter
   * module reads with it what a campaign to come would list
   *
   * @param  context       the window, the user it is read as and the audience
   * @param  referenceDate the day the week, month or quarter of a list of a
   *                         period holds
   * @return               the block, as {@link #render(EmailRenderContext)}
   *                       answers it on that day
   */
  public EmailBlock render(EmailRenderContext context, LocalDate referenceDate) {
    AudienceAccess access = context.audienceAccess();
    if (access == null) {
      return null;
    }
    ActivityListSettings settings = activityListSettingsService.readSettings(context.preferences());
    ActivityListAudience audience = access.isEveryUserRecipient() ? ActivityListAudience.everyUserRecipient(access.recipientsAccess()::noUserRecipientOutside)
                                                                  : ActivityListAudience.lastEditor(access.editor());
    ActivityListResult result = activityListService.getItems(settings, audience, context.locale(), referenceDate);
    List<ActivityListItem> items = result == null || result.items() == null ? List.of() : result.items();
    if (items.isEmpty()) {
      // A list of selected activities lists no period: it has nothing new to miss
      return settings.type() == ActivityListType.SELECTED ? null : EmailBlock.noNewContent(getNoNewContent(settings, audience, result, context, referenceDate));
    }
    StringBuilder html = new StringBuilder();
    if (StringUtils.isNotBlank(settings.title())) {
      html.append("<h3>").append(escape(settings.title())).append("</h3>");
    }
    items.forEach(item -> html.append(renderItem(item, context.locale())));
    if (result.hasMore() && StringUtils.isNotBlank(settings.seeAllUrl())) {
      html.append(String.format("<p><a href=\"%s\">%s</a></p>", escape(settings.seeAllUrl()), escape(getLabel(SEE_ALL_KEY, "See All", context.locale()))));
    }
    return new EmailBlock(html.toString(), null, items.stream()
                                                      .filter(item -> StringUtils.isNotBlank(item.title()) && !item.title().equals(item.url()))
                                                      .map(ActivityListItem::title)
                                                      .toList(), null, items.stream().map(this::toListedItem).toList());
  }

  /**
   * @param  preferences a window's preferences
   * @return             whether the window lists a period and names no space,
   *                     nor, for a list of articles, a news target: it lists
   *                     nothing, whatever is published
   */
  public boolean hasNoSelection(Map<String, String> preferences) {
    ActivityListSettings settings = activityListSettingsService.readSettings(preferences);
    return settings.type() != ActivityListType.SELECTED && !settings.hasSource();
  }

  /**
   * Why the list's period lists nothing: its read stopped at its bound, or
   * the audience alone keeps out what was published, or nothing was. What the
   * audience keeps out is read a second time, as its manager is told of it:
   * the list that shows items never pays for that read.
   */
  private EmailNoNewContent getNoNewContent(ActivityListSettings settings,
                                            ActivityListAudience audience,
                                            ActivityListResult result,
                                            EmailRenderContext context,
                                            LocalDate referenceDate) {
    if (result != null && result.cut()) {
      return EmailNoNewContent.LIST_CUT;
    }
    String editor = context.identity() == null ? null : context.identity().getUserId();
    if (StringUtils.isBlank(editor)) {
      return EmailNoNewContent.NOTHING_PUBLISHED;
    }
    ActivityListResult told = activityListService.getItems(settings, audience.toldTo(editor), context.locale(), referenceDate);
    return told == null || told.leftOut() == null || told.leftOut().isEmpty() ? EmailNoNewContent.NOTHING_PUBLISHED : EmailNoNewContent.NOTHING_OPEN;
  }

  /** One gone since it was listed is open to no user: what it was open to is not known */
  private EmailListedItem toListedItem(ActivityListItem item) {
    ActivityListItemAccess access = activityListService.getItemAccess(new ActivityListSelection(item.objectType(), item.objectId()));
    if (access != null && access.allUsers()) {
      return EmailListedItem.ofAllUsers(item.objectType(), item.objectId());
    }
    return access == null || access.spaceId() <= 0 ? EmailListedItem.ofNoUser(item.objectType(), item.objectId())
                                                   : EmailListedItem.ofSpace(item.objectType(), item.objectId(), access.spaceId());
  }

  private String renderItem(ActivityListItem item, Locale locale) {
    String numbers = "";
    if (item.reactionsCount() != null && item.commentsCount() != null) {
      // Not the numbers themselves: an email shows those of its sending, a campaign's page the current ones
      numbers = String.format(" <span style=\"color:#707070;font-size:12px\">%s</span>",
                              ActivityListNumbersUtils.toSlot(item.objectType(),
                                                              item.objectId(),
                                                              getLabel(NUMBERS_KEY, "{0} reactions, {1} comments", locale)));
    }
    return String.format("<p style=\"margin:0 0 8px\"><a href=\"%s\">%s</a>%s</p>",
                         escape(item.url()),
                         escape(StringUtils.defaultIfBlank(item.title(), item.url())),
                         numbers);
  }

  private String getLabel(String key, String defaultLabel, Locale locale) {
    ResourceBundle bundle = resourceBundleService.getResourceBundle(BUNDLE, locale);
    return bundle == null || !bundle.containsKey(key) ? defaultLabel : bundle.getString(key);
  }

  private static String escape(String text) {
    return HtmlUtils.htmlEscape(StringUtils.defaultString(text), "UTF-8");
  }

}
