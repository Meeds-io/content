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

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.jsoup.Jsoup;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.social.common.RealtimeListAccess;
import org.exoplatform.social.core.activity.ActivityFilter;
import org.exoplatform.social.core.activity.ActivityStreamType;
import org.exoplatform.social.core.activity.model.ActivityStream;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.manager.ActivityManager;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.service.LinkProvider;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.metadata.model.MetadataItem;

import io.meeds.content.activitylist.constant.ActivityListAudienceKind;
import io.meeds.content.activitylist.constant.ActivityListLeftOutReason;
import io.meeds.content.activitylist.constant.ActivityListType;
import io.meeds.content.activitylist.model.ActivityListAudience;
import io.meeds.content.activitylist.model.ActivityListCandidate;
import io.meeds.content.activitylist.model.ActivityListCandidatePage;
import io.meeds.content.activitylist.model.ActivityListItem;
import io.meeds.content.activitylist.model.ActivityListItemAccess;
import io.meeds.content.activitylist.model.ActivityListItemNumbers;
import io.meeds.content.activitylist.model.ActivityListLeftOutItem;
import io.meeds.content.activitylist.model.ActivityListPeriodRange;
import io.meeds.content.activitylist.model.ActivityListResult;
import io.meeds.content.activitylist.model.ActivityListSelection;
import io.meeds.content.activitylist.model.ActivityListSettings;
import io.meeds.content.activitylist.util.ActivityListPeriodUtils;
import io.meeds.content.news.model.News;
import io.meeds.content.news.plugin.NewsCategoryPlugin;
import io.meeds.content.news.service.NewsService;
import io.meeds.content.news.service.NewsTargetingService;
import io.meeds.content.news.utils.NewsUtils;
import io.meeds.social.html.model.HtmlTransformerContext;
import io.meeds.social.html.utils.HtmlUtils;

/**
 * Computes what an Activity List lists for an audience: the viewer of a
 * regular page, every user recipient of a newsletter, or the last editor of a
 * newsletter sent to a public or email-only audience. Periods are computed in
 * the zone {@code meeds.newsletter.timezone} names.
 */
@Service
public class ActivityListService {

  private static final Log     LOG = ExoLogger.getLogger(ActivityListService.class);

  @Autowired
  private ActivityManager      activityManager;

  @Autowired
  private IdentityManager      identityManager;

  @Autowired
  private SpaceService         spaceService;

  @Autowired
  private UserACL              userAcl;

  @Autowired
  private NewsService          newsService;

  @Autowired
  private NewsTargetingService newsTargetingService;

  @Value("${meeds.newsletter.timezone:}")
  private String               timeZone;

  private ZoneId               zone;

  /**
   * @return the zone periods are computed in: the one
   *         {@code meeds.newsletter.timezone} names, the server's when it
   *         names none or an unknown one
   */
  public ZoneId getZone() {
    if (zone == null) {
      zone = ActivityListPeriodUtils.resolveZone(timeZone);
    }
    return zone;
  }

  /**
   * @param  settings      the window's settings
   * @param  audience      for whom the list is computed
   * @param  locale        the language of the titles
   * @param  referenceDate the day the week, month or quarter holds
   * @return               the items the settings and the audience's access
   *                       admit, the limit at most; when the audience names
   *                       a manager to tell, with those it leaves out, until
   *                       the list is full
   */
  public ActivityListResult getItems(ActivityListSettings settings,
                                     ActivityListAudience audience,
                                     Locale locale,
                                     LocalDate referenceDate) {
    if (settings.type() == ActivityListType.SELECTED) {
      return getSelectedItems(settings, audience, locale);
    }
    ActivityListPeriodRange range = ActivityListPeriodUtils.bounds(settings.period(),
                                                                  settings.periodFrom(),
                                                                  settings.periodTo(),
                                                                  referenceDate,
                                                                  getZone());
    boolean withTargets = settings.hasTargets();
    if (range == null || !settings.hasSource()) {
      return ActivityListResult.empty();
    }
    int maxCandidates = MAX_PAGES * settings.limit();
    List<ActivityListCandidateCursor> cursors = new ArrayList<>();
    ActivityListCandidateCursor spaceCursor = getSpaceCursor(settings, range);
    if (spaceCursor != null) {
      cursors.add(spaceCursor);
    }
    if (withTargets) {
      settings.targetNames().forEach(targetName -> cursors.add(getTargetCursor(targetName, range, settings.limit())));
    }

    // The space activities' categories are filtered by their query for the
    // posts only: an article's category links are recorded under its news
    // object, never on its activity
    boolean filterCategoriesByItem = settings.type() != ActivityListType.POSTS;
    // Each source reads its first page; the whole list reads ten further
    // pages at most and examines ten pages of candidates at most
    AtomicInteger pageBudget = new AtomicInteger(MAX_PAGES);
    List<ActivityListItem> items = new ArrayList<>();
    Map<String, ActivityListLeftOutItem> leftOut = new LinkedHashMap<>();
    Set<String> listedActivityIds = new HashSet<>();
    int examined = 0;
    boolean sourcesCut = false;
    while (items.size() <= settings.limit()) {
      ActivityListCandidateCursor newestCursor = null;
      ActivityListCandidate candidate = null;
      for (ActivityListCandidateCursor cursor : cursors) {
        ActivityListCandidate head = cursor.peek(pageBudget);
        if (head != null && (candidate == null || head.date() > candidate.date())) {
          candidate = head;
          newestCursor = cursor;
        }
      }
      if (cursors.stream().anyMatch(ActivityListCandidateCursor::isCut)) {
        // A source stopped at the bound may hold, in a page it did not read,
        // a candidate newer than any other source's: the list keeps what it
        // found, marked cut
        sourcesCut = true;
        break;
      } else if (candidate == null) {
        break;
      } else if (examined++ >= maxCandidates) {
        sourcesCut = true;
        break;
      }
      newestCursor.take();
      ActivityListItem item = toItem(candidate, settings, audience, locale, filterCategoriesByItem, getLeftOut(leftOut, items, settings));
      if (item != null && listedActivityIds.add(getItemKey(item))) {
        items.add(item);
      }
    }
    boolean hasMore = items.size() > settings.limit();
    return new ActivityListResult(List.copyOf(hasMore ? items.subList(0, settings.limit()) : items), hasMore, !hasMore && sourcesCut, List.copyOf(leftOut.values()));
  }

  /**
   * The item access predicate: one rule for the selection, the read and the
   * re-check of an item.
   * <ul>
   * <li>For a viewer or a last editor, that user's own access: an article they
   * may view, an activity they may view.</li>
   * <li>For every user recipient: a posted article published to all users, or
   * with no audience, is open to all; any other item is open when no user
   * recipient is outside its space, unless its activity's type decides who
   * may view it.</li>
   * </ul>
   * A draft, staged or unknown-state article is never listed; one with no
   * state is an unpublished posted article, open to its space.
   *
   * @param  audience for whom the item is checked
   * @param  activity the activity displaying the item, null for an article
   *                    with none
   * @param  article  the article, null for an activity that is not one
   * @return          true when the item may be listed to the audience
   */
  public boolean isOpen(ActivityListAudience audience, ExoSocialActivity activity, News article) {
    if (article != null
        && StringUtils.isNotEmpty(article.getPublicationState())
        && !NewsService.POSTED.equals(article.getPublicationState())) {
      return false;
    }
    switch (audience.kind()) {
    case EVERY_USER_RECIPIENT -> {
      ActivityListItemAccess access = getAccess(activity, article);
      return access.allUsers() || isSpaceOpenToRecipients(audience, access.spaceId());
    }
    default -> {
      if (StringUtils.isBlank(audience.username())) {
        return false;
      } else if (article != null) {
        return newsService.canViewNews(article, audience.username());
      }
      org.exoplatform.services.security.Identity aclIdentity = userAcl.getUserIdentity(audience.username());
      return aclIdentity != null && activityManager.isActivityViewable(activity, aclIdentity);
    }
    }
  }

  /**
   * @param  item an item already listed
   * @return      who may open it now, null when it no longer exists
   */
  public ActivityListItemAccess getItemAccess(ActivityListSelection item) {
    if (ACTIVITY_OBJECT_TYPE.equals(item.objectType())) {
      ExoSocialActivity activity = activityManager.getActivity(item.objectId());
      return activity == null ? null : getAccess(activity, null);
    }
    // A read that fails throws: it is not an article that no longer exists
    News article = newsService.buildArticle(item.objectId());
    return article == null ? null : getAccess(null, article);
  }

  /**
   * @param  item     an item already listed
   * @param  audience for whom it is checked
   * @return          whether it is open to the audience now, true for one that
   *                  no longer exists: nothing is left to protect
   */
  public boolean isItemOpen(ActivityListSelection item, ActivityListAudience audience) {
    if (ACTIVITY_OBJECT_TYPE.equals(item.objectType())) {
      ExoSocialActivity activity = activityManager.getActivity(item.objectId());
      return activity == null || isOpen(audience, activity, null);
    }
    // A read that fails throws: it is not an article that no longer exists
    News article = newsService.buildArticle(item.objectId());
    return article == null || isOpen(audience, null, article);
  }

  /**
   * @param  item     an item already listed
   * @param  audience for whom it was listed
   * @return          whether it still exists, is open to the audience and,
   *                  for a post, was not hidden since: what a selection made
   *                  now asks of it. An article is answered on its own state
   *                  alone, as a selection of a news target's or of chosen
   *                  articles lists it; a selection that lists an article
   *                  through its post in a stream drops it once that post is
   *                  hidden, which a listed item, that does not say how it
   *                  was listed, can't tell: such an article is answered as
   *                  listed.
   */
  public boolean isItemListed(ActivityListSelection item, ActivityListAudience audience) {
    if (ACTIVITY_OBJECT_TYPE.equals(item.objectType())) {
      ExoSocialActivity activity = activityManager.getActivity(item.objectId());
      return activity != null && !activity.isHidden() && isOpen(audience, activity, null);
    }
    // A read that fails throws: it is not an article that no longer exists
    News article = newsService.buildArticle(item.objectId());
    return article != null && isOpen(audience, null, article);
  }

  /**
   * @param  item an item already listed
   * @return      its numbers now, whoever may open it, null when it or its
   *              activity no longer exists
   */
  public ActivityListItemNumbers getItemNumbers(ActivityListSelection item) {
    String activityId = item.objectId();
    if (!ACTIVITY_OBJECT_TYPE.equals(item.objectType())) {
      News article = newsService.buildArticle(item.objectId());
      if (article == null) {
        return null;
      }
      activityId = article.getActivityId();
    }
    if (StringUtils.isBlank(activityId)) {
      return new ActivityListItemNumbers(0, 0);
    }
    ExoSocialActivity activity = activityManager.getActivity(activityId);
    return activity == null ? null : new ActivityListItemNumbers(activity.getNumberOfLikes(), activityManager.getNumberOfAllComments(activityId));
  }

  /** The classes of the access predicate: all users, the item's source space, or no user */
  private ActivityListItemAccess getAccess(ExoSocialActivity activity, News article) {
    if (article != null) {
      boolean posted = NewsService.POSTED.equals(article.getPublicationState());
      if (!posted && StringUtils.isNotEmpty(article.getPublicationState())) {
        return ActivityListItemAccess.NO_USER;
      }
      boolean openToAll = posted
                          && article.isPublished()
                          && (StringUtils.isBlank(article.getAudience())
                              || NewsUtils.ALL_NEWS_AUDIENCE.equals(article.getAudience()));
      return openToAll ? ActivityListItemAccess.ALL_USERS : ActivityListItemAccess.ofSpace(NumberUtils.toLong(article.getSpaceId()));
    } else if (activityManager.isActivityViewDecidedByType(activity)) {
      return ActivityListItemAccess.NO_USER;
    }
    Space space = getStreamSpace(activity);
    return space == null ? ActivityListItemAccess.NO_USER : ActivityListItemAccess.ofSpace(Long.parseLong(space.getId()));
  }

  private ActivityListResult getSelectedItems(ActivityListSettings settings, ActivityListAudience audience, Locale locale) {
    List<ActivityListItem> items = new ArrayList<>();
    Map<String, ActivityListLeftOutItem> leftOut = new LinkedHashMap<>();
    Set<String> listedKeys = new HashSet<>();
    for (ActivityListSelection selection : settings.selections()) {
      if (items.size() > settings.limit()) {
        break;
      }
      ActivityListCandidate candidate = ACTIVITY_OBJECT_TYPE.equals(selection.objectType()) ? new ActivityListCandidate(0,
                                                                                                                         selection.objectId(),
                                                                                                                         null)
                                                                                            : new ActivityListCandidate(0,
                                                                                                                        null,
                                                                                                                        selection.objectId());
      ActivityListItem item = toItem(candidate, settings, audience, locale, false, getLeftOut(leftOut, items, settings));
      if (item != null && listedKeys.add(getItemKey(item))) {
        items.add(item);
      }
    }
    boolean hasMore = items.size() > settings.limit();
    return new ActivityListResult(List.copyOf(hasMore ? items.subList(0, settings.limit()) : items), hasMore, false, List.copyOf(leftOut.values()));
  }

  /**
   * @return the cursor reading the space streams the settings name, newest
   *         posted first, null when they name none
   */
  private ActivityListCandidateCursor getSpaceCursor(ActivityListSettings settings, ActivityListPeriodRange range) {
    List<Long> spaceIdentityIds = settings.spaceIds()
                                          .stream()
                                          .map(spaceId -> spaceService.getSpaceById(String.valueOf(spaceId)))
                                          .filter(Objects::nonNull)
                                          .map(space -> identityManager.getOrCreateSpaceIdentity(space.getPrettyName()))
                                          .filter(Objects::nonNull)
                                          .map(identity -> Long.parseLong(identity.getId()))
                                          .toList();
    if (spaceIdentityIds.isEmpty()) {
      return null;
    }
    ActivityFilter filter = new ActivityFilter();
    filter.setStreamType(ActivityStreamType.SPACES_STREAM);
    filter.setSpaceIdentityIds(spaceIdentityIds);
    filter.setPostedFrom(range.start().toEpochMilli());
    filter.setPostedTo(range.end().toEpochMilli());
    filter.setOrderByPosted(true);
    if (settings.type() == ActivityListType.ARTICLES) {
      filter.setActivityTypes(List.of(ARTICLE_ACTIVITY_TYPE));
    } else if (settings.type() == ActivityListType.POSTS) {
      filter.setExcludedActivityTypes(List.of(ARTICLE_ACTIVITY_TYPE));
      if (CollectionUtils.isNotEmpty(settings.includeCategoryIds())) {
        filter.setCategoryIds(new ArrayList<>(settings.includeCategoryIds()));
      }
      if (CollectionUtils.isNotEmpty(settings.excludeCategoryIds())) {
        filter.setExcludedCategoryIds(new ArrayList<>(settings.excludeCategoryIds()));
      }
    }
    RealtimeListAccess<ExoSocialActivity> listAccess;
    try {
      listAccess = activityManager.getActivitiesByFilterWithListAccess(null, filter);
    } catch (ObjectNotFoundException | IllegalAccessException e) {
      LOG.debug("Activities of spaces {} not readable", spaceIdentityIds, e);
      return null;
    }
    int pageSize = settings.limit();
    return new ActivityListCandidateCursor(page -> {
      List<String> activityIds = listAccess.loadIdsAsList(page * pageSize, pageSize);
      List<ActivityListCandidate> candidates = new ArrayList<>();
      for (String activityId : activityIds) {
        ExoSocialActivity activity = activityManager.getActivity(activityId);
        if (activity != null) {
          candidates.add(new ActivityListCandidate(activity.getPostedTime() == null ? 0 : activity.getPostedTime(), activityId, null));
        }
      }
      return new ActivityListCandidatePage(candidates, activityIds.size() < pageSize);
    });
  }

  /**
   * @return the cursor reading the articles a target listed within the
   *         period, newest first
   */
  private ActivityListCandidateCursor getTargetCursor(String targetName, ActivityListPeriodRange range, int pageSize) {
    long start = range.start().toEpochMilli();
    long end = range.end().toEpochMilli();
    return new ActivityListCandidateCursor(page -> {
      List<MetadataItem> targetItems = newsTargetingService.getNewsTargetItemsByTargetName(targetName,
                                                                                         start,
                                                                                         end,
                                                                                         (long) page * pageSize,
                                                                                         pageSize);
      if (targetItems == null) {
        return new ActivityListCandidatePage(List.of(), true);
      }
      List<ActivityListCandidate> candidates = targetItems.stream()
                                                          .map(targetItem -> new ActivityListCandidate(targetItem.getCreatedDate(),
                                                                                                       null,
                                                                                                       targetItem.getObjectId()))
                                                          .toList();
      return new ActivityListCandidatePage(candidates, targetItems.size() < pageSize);
    });
  }

  private ActivityListItem toItem(ActivityListCandidate candidate,
                                  ActivityListSettings settings,
                                  ActivityListAudience audience,
                                  Locale locale,
                                  boolean filterCategories,
                                  Map<String, ActivityListLeftOutItem> leftOut) {
    ExoSocialActivity activity = null;
    News article;
    if (candidate.activityId() != null) {
      activity = activityManager.getActivity(candidate.activityId());
      if (activity == null || activity.isHidden() || activity.isComment()) {
        return null;
      }
      boolean isArticle = ARTICLE_ACTIVITY_TYPE.equals(activity.getType());
      article = isArticle ? getArticle(getNewsId(activity), locale) : null;
      if (isArticle && article == null) {
        return null;
      }
    } else {
      article = getArticle(candidate.newsId(), locale);
      if (article == null) {
        return null;
      }
      // An article published without a post in the stream has a hidden
      // activity: its own state decides, the activity only gives its numbers
      activity = StringUtils.isBlank(article.getActivityId()) ? null : activityManager.getActivity(article.getActivityId());
    }
    if (filterCategories && !isInCategories(settings, activity, article)) {
      return null;
    }
    if (isOpen(audience, activity, article)) {
      return toItem(activity, article, settings, audience, locale);
    }
    if (leftOut != null && StringUtils.isNotBlank(audience.manager())) {
      leftOut.putIfAbsent(getItemKey(activity == null ? null : activity.getId(), article == null ? null : article.getId()),
                          toLeftOutItem(activity, article, audience, locale));
    }
    return null;
  }

  private String getNewsId(ExoSocialActivity activity) {
    return activity.getTemplateParams() == null ? null : activity.getTemplateParams().get(NewsService.NEWS_ID);
  }

  /** What is shown of an article, or of an activity when there is none */
  private ActivityListItem toItem(ExoSocialActivity activity,
                                  News article,
                                  ActivityListSettings settings,
                                  ActivityListAudience audience,
                                  Locale locale) {
    String activityId = activity == null ? null : activity.getId();
    String url = article == null ? LinkProvider.getSingleActivityUrl(activityId)
                                 : getArticleUrl(audience, article);
    String title = article == null ? getActivityTitle(audience, activity, locale) : StringUtils.trimToEmpty(article.getTitle());
    Integer reactionsCount = null;
    Integer commentsCount = null;
    if (settings.showNumbers()) {
      reactionsCount = activity == null ? 0 : activity.getNumberOfLikes();
      commentsCount = activity == null ? 0 : activityManager.getNumberOfAllComments(activityId);
    }
    return new ActivityListItem(article == null ? ACTIVITY_OBJECT_TYPE : ARTICLE_OBJECT_TYPE,
                                article == null ? activityId : article.getId(),
                                activityId,
                                StringUtils.isBlank(title) ? url : title,
                                url,
                                reactionsCount,
                                commentsCount);
  }

  /**
   * An item is the same as another when it is displayed by the same
   * activity; one with no activity is the article itself, whose id comes from
   * another sequence, so each id is kept with its kind
   */
  private String getItemKey(ActivityListItem item) {
    return getItemKey(item.activityId(), item.objectId());
  }

  private String getItemKey(String activityId, String objectId) {
    return activityId == null ? ARTICLE_OBJECT_TYPE + ":" + objectId : ACTIVITY_OBJECT_TYPE + ":" + activityId;
  }

  /**
   * @return where an item the audience leaves out is kept, null once the list
   *         is full: a later one takes no place in it
   */
  private Map<String, ActivityListLeftOutItem> getLeftOut(Map<String, ActivityListLeftOutItem> leftOut,
                                                          List<ActivityListItem> items,
                                                          ActivityListSettings settings) {
    return items.size() < settings.limit() ? leftOut : null;
  }

  /**
   * What a manager is told of an item left out: its title and why it is left
   * out; of an item they can't open, only what its audience requires, as a
   * restricted content link tells nothing of its content
   */
  private ActivityListLeftOutItem toLeftOutItem(ExoSocialActivity activity, News article, ActivityListAudience audience, Locale locale) {
    ActivityListLeftOutReason reason = audience.kind() == ActivityListAudienceKind.EVERY_USER_RECIPIENT ? ActivityListLeftOutReason.RECIPIENTS
                                                                                                        : ActivityListLeftOutReason.EDITOR;
    ActivityListAudience manager = ActivityListAudience.viewer(audience.manager());
    boolean readable = article == null ? isOpen(manager, activity, null) : newsService.canViewNews(article, audience.manager());
    if (!readable) {
      return new ActivityListLeftOutItem(null, reason);
    }
    String title = article == null ? getActivityTitle(audience, activity, locale) : StringUtils.trimToEmpty(article.getTitle());
    if (StringUtils.isBlank(title)) {
      title = article == null ? LinkProvider.getSingleActivityUrl(activity.getId()) : getArticleUrl(manager, article);
    }
    boolean unpublished = article != null
                          && StringUtils.isNotEmpty(article.getPublicationState())
                          && !NewsService.POSTED.equals(article.getPublicationState());
    return new ActivityListLeftOutItem(title, unpublished ? ActivityListLeftOutReason.NOT_PUBLISHED : reason);
  }

  private boolean isInCategories(ActivityListSettings settings, ExoSocialActivity activity, News article) {
    if (settings.includeCategoryIds().isEmpty() && settings.excludeCategoryIds().isEmpty()) {
      return true;
    }
    List<Long> categoryIds;
    if (article != null) {
      categoryIds = NewsCategoryPlugin.getCategoryIds(article);
    } else {
      categoryIds = activity.getCategoryIds();
    }
    if (categoryIds == null) {
      categoryIds = List.of();
    }
    return (settings.includeCategoryIds().isEmpty() || CollectionUtils.containsAny(settings.includeCategoryIds(), categoryIds))
           && !CollectionUtils.containsAny(settings.excludeCategoryIds(), categoryIds);
  }

  private News getArticle(String newsId, Locale locale) {
    if (StringUtils.isBlank(newsId)) {
      return null;
    }
    News article = locale == null ? null : newsService.getNewsArticleByIdAndLang(newsId, locale.getLanguage());
    return article == null ? newsService.getNewsArticleById(newsId) : article;
  }

  /** A newsletter sent to no user in particular is read signed out: an article open to everyone leads to its public page */
  private String getArticleUrl(ActivityListAudience audience, News article) {
    String publicPath = audience.kind() == ActivityListAudienceKind.LAST_EDITOR ? newsService.getContentLinkReaders(article, null).address() : null;
    if (publicPath == null) {
      return NewsUtils.buildNewsArticleUrl(article, audience.username());
    }
    return StringUtils.isBlank(article.getLang()) ? publicPath : publicPath + "&lang=" + article.getLang();
  }

  /**
   * For a newsletter, a title made for no reader: every content its text links
   * is shown as restricted, a title stored beside the link included, and the
   * activity linking itself recurses into nothing
   */
  private String getActivityTitle(ActivityListAudience audience, ExoSocialActivity activity, Locale locale) {
    String content = activityManager.getActivityTitle(activity);
    if (audience.kind() != ActivityListAudienceKind.VIEWER) {
      content = HtmlUtils.transform(content, new HtmlTransformerContext(true, locale));
      return content == null ? "" : StringUtils.abbreviate(Jsoup.parse(content).text(), MAX_ITEM_TITLE_LENGTH);
    }
    // Same text as the activity's content link: a mention of the activity
    // itself is not transformed, which would recurse
    if (!StringUtils.contains(content, String.format("%s:%s", ACTIVITY_OBJECT_TYPE, activity.getId()))) {
      content = HtmlUtils.transform(content, null);
    }
    return content == null ? "" : StringUtils.abbreviate(Jsoup.parse(content).text(), MAX_ITEM_TITLE_LENGTH);
  }

  private Space getStreamSpace(ExoSocialActivity activity) {
    ActivityStream stream = activity == null ? null : activity.getActivityStream();
    if (stream == null || stream.getType() != ActivityStream.Type.SPACE) {
      return null;
    }
    return spaceService.getSpaceByPrettyName(stream.getPrettyId());
  }

  private boolean isSpaceOpenToRecipients(ActivityListAudience audience, long spaceId) {
    return spaceId > 0 && audience.recipientsAccess() != null && audience.recipientsAccess().noUserRecipientOutside(spaceId);
  }

}
