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
package io.meeds.content.news.service;

import static io.meeds.content.news.utils.NewsUtils.NewsObjectType.ARTICLE;
import static io.meeds.content.news.utils.NewsUtils.NewsObjectType.LATEST_DRAFT;
import static io.meeds.content.news.utils.NewsUtils.NewsUpdateType.CONTENT_AND_TITLE;
import static io.meeds.content.news.utils.NewsUtils.NewsUpdateType.PAGE_REFERENCE;
import static io.meeds.content.news.utils.NewsUtils.NewsUpdateType.POSTING_AND_PUBLISHING;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.collections4.MapUtils;
import org.apache.commons.lang3.LocaleUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.api.notification.NotificationContext;
import org.exoplatform.commons.api.notification.model.PluginKey;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.notification.impl.NotificationContextImpl;
import org.exoplatform.commons.search.index.IndexingService;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.commons.utils.HTMLSanitizer;
import org.exoplatform.portal.application.localization.LocalizationFilter;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.common.RealtimeListAccess;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.manager.ActivityManager;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.core.utils.MentionUtils;
import org.exoplatform.social.metadata.MetadataFilter;
import org.exoplatform.social.metadata.MetadataService;
import org.exoplatform.social.metadata.model.MetadataItem;
import org.exoplatform.social.metadata.model.MetadataKey;
import org.exoplatform.social.metadata.model.MetadataObject;
import org.exoplatform.social.metadata.model.MetadataType;
import org.exoplatform.social.notification.LinkProviderUtils;
import org.exoplatform.wiki.WikiException;
import org.exoplatform.wiki.jpa.search.WikiPageIndexingServiceConnector;
import org.exoplatform.wiki.model.DraftPage;
import org.exoplatform.wiki.model.Page;
import org.exoplatform.wiki.model.PageVersion;
import org.exoplatform.wiki.model.Wiki;
import org.exoplatform.wiki.model.WikiType;
import org.exoplatform.wiki.service.NoteService;
import org.exoplatform.wiki.service.PageUpdateType;
import org.exoplatform.wiki.service.WikiService;
import org.exoplatform.wiki.service.plugin.WikiDraftPageAttachmentPlugin;

import io.meeds.content.news.exception.InvalidPublicationStateException;
import io.meeds.content.news.model.ArticleIdChange;
import io.meeds.content.news.model.ArticleRef;
import io.meeds.content.news.model.ArticleTarget;
import io.meeds.content.news.model.ContentPublishEvent;
import io.meeds.content.news.model.News;
import io.meeds.content.news.model.NewsDraftObject;
import io.meeds.content.news.model.NewsLatestDraftObject;
import io.meeds.content.news.model.NewsPageObject;
import io.meeds.content.news.model.NewsPageVersionObject;
import io.meeds.content.news.model.filter.NewsFilter;
import io.meeds.content.news.notification.plugin.MentionInNewsNotificationPlugin;
import io.meeds.content.news.notification.plugin.PostNewsNotificationPlugin;
import io.meeds.content.news.notification.plugin.PublishNewsNotificationPlugin;
import io.meeds.content.news.notification.utils.NotificationConstants;
import io.meeds.content.news.notification.utils.NotificationUtils;
import io.meeds.content.news.plugin.NewsCategoryPlugin;
import io.meeds.content.news.plugin.NewsPageAttachmentPlugin;
import io.meeds.content.news.rest.model.NewsSearchResultEntity;
import io.meeds.content.news.search.NewsESSearchResult;
import io.meeds.content.news.search.NewsIndexingServiceConnector;
import io.meeds.content.news.search.NewsSearchConnector;
import io.meeds.content.news.utils.EntityBuilder;
import io.meeds.content.news.utils.NewsUtils;
import io.meeds.content.news.utils.NewsUtils.NewsObjectType;
import io.meeds.notes.model.NotePageProperties;
import io.meeds.social.category.model.CategoryObject;
import io.meeds.social.category.service.CategoryLinkService;
import io.meeds.social.report.service.ActivityReportService;
import io.meeds.social.search.model.SearchFieldMatches;
import io.meeds.social.search.model.SearchMatchRequest;
import io.meeds.social.search.model.SearchMatches;
import io.meeds.social.search.service.SearchMatchService;
import lombok.SneakyThrows;

@Service
public class NewsService {

  public static final String       NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME      = "Articles";

  /**
   * The unified-search content type of the news section, which the news
   * search contributors declare.
   */
  public static final String       NEWS_SEARCH_CONTENT_TYPE               = "news";

  private static final String      HTML_AT_SYMBOL_PATTERN                 = "@";

  private static final String      HTML_AT_SYMBOL_ESCAPED_PATTERN         = "&#64;";

  public static final MetadataType NEWS_METADATA_TYPE                     = new MetadataType(1000, "news");

  public static final String       NEWS_METADATA_NAME                     = "news";

  public static final String       NEWS_ACTIVITY_TYPE                     = "news";

  public static final String       NEWS_METADATA_DRAFT_OBJECT_TYPE        = "newsDraftPage";

  public static final String       PUBLISHED                              = "published";

  /** The Constant PUBLISHER. */
  public static final String       PUBLISHER                              = "publisher";

  /** The Constant POSTED. */
  public static final String       POSTED                                 = "posted";

  public static final String       MISSING_DRAFT_ID_MESSAGE               = "news.create.missingDraftId";

  public static final String       MISSING_PUBLICATION_STATE_MESSAGE      = "news.create.missingPublicationState";

  /** The Constant DRAFT. */
  public static final String       DRAFT                                  = "draft";

  /** The Constant STAGED. */
  public static final String       STAGED                                 = "staged";

  /** The Constant AUDIENCE. */
  public static final String       NEWS_AUDIENCE                          = "audience";

  /** The Constant DELETED. */
  public static final String       NEWS_DELETED                           = "deleted";

  /** The Constant NEWS_ID. */
  public static final String       NEWS_ID                                = "newsId";

  /** The Constant SCHEDULE_POST_DATE. */
  public static final String       SCHEDULE_POST_DATE                     = "schedulePostDate";

  /** The Constant NEWS_ACTIVITIES. */
  public static final String       NEWS_ACTIVITIES                        = "activities";

  /** The Constant NEWS_PUBLICATION_STATE. */
  public static final String       NEWS_PUBLICATION_STATE                 = "publicationState";

  /** The Constant NEWS_ACTIVITY_POSTED. */
  public static final String       NEWS_ACTIVITY_POSTED                   = "activityPosted";

  /** The Constant NEWS_ACTIVITY_CATEGORIES. */
  public static final String       NEWS_ACTIVITY_CATEGORIES               = "activityCategories";

  /** The Constant NEWS_METADATA_PAGE_OBJECT_TYPE. */
  public static final String       NEWS_METADATA_PAGE_OBJECT_TYPE         = "newsPage";

  /** The Constant NEWS_METADATA_PAGE_VERSION_OBJECT_TYPE. */
  public static final String       NEWS_METADATA_PAGE_VERSION_OBJECT_TYPE = "newsPageVersion";

  /** The Constant NEWS_VIEWERS. */
  public static final String       NEWS_VIEWERS                           = "viewers";

  /** The Constant NEWS_VIEWS. */
  public static final String       NEWS_VIEWS                             = "viewsCount";

  /** The Constant NEWS_METADATA_LATEST_DRAFT_OBJECT_TYPE. */
  public static final String       NEWS_METADATA_LATEST_DRAFT_OBJECT_TYPE = "newsLatestDraftPage";

  public static final String       EXTERNAL_PAGE                          = "externalPage";

  public static final String       PAGE_REFERRED                          = "pageReferred";

  public static final String       DE_REFER_PAGE_ID                       = "deReferPageId";

  public static final String       ARTICLE_CONTENT                        = "content";

  public static final String       UNPUBLISH_SCHEDULED                    = "unpublishScheduled";

  public static final String       UNPUBLISH_SCHEDULED_DATE               = "unpublishScheduledDate";

  /**
   * The property of a {@code newsPage} or {@code newsDraftPage} item naming the
   * objects the article was stored under before, most recent first, as
   * {@code draft:<id>} and {@code page:<id>} joined with {@code ;}: the object
   * it replaces, then that object's own chain, at most
   * {@link #ORIGIN_CHAIN_MAX} entries, the oldest dropped. Posting or scheduling
   * a new article's draft writes it on the page's item; unscheduling a staged
   * article writes it on the new draft's item.
   */
  public static final String       ORIGIN_CHAIN                           = "originChain";

  /** The most entries an {@link #ORIGIN_CHAIN} keeps. */
  public static final int          ORIGIN_CHAIN_MAX                       = 20;

  /** The {@code content.update.permissions} data key holding the article's id. */
  public static final String       ARTICLE_ID                             = "articleId";

  /**
   * The {@code content.update.permissions} data key telling, as a Boolean,
   * whether {@link #ARTICLE_ID} is the id of the draft of a new article.
   */
  public static final String       ARTICLE_DRAFT                          = "articleDraft";

  /**
   * Metadata keys the service derives itself: a caller never writes them
   * through the metadata properties update
   */
  private static final Set<String> COMPUTED_METADATA_KEYS                 =
                                                          Set.of(NEWS_ACTIVITY_POSTED,
                                                                 NEWS_ACTIVITY_CATEGORIES,
                                                                 EXTERNAL_PAGE,
                                                                 NEWS_DELETED,
                                                                 PUBLISHER,
                                                                 PAGE_REFERRED,
                                                                 DE_REFER_PAGE_ID,
                                                                 NEWS_ACTIVITIES,
                                                                 NEWS_VIEWERS,
                                                                 NEWS_VIEWS,
                                                                 ORIGIN_CHAIN);

  /**
   * Metadata keys that change the publication of an article: the metadata
   * properties update changes them only for a user who can publish
   */
  private static final Set<String> PUBLICATION_METADATA_KEYS              =
                                                             Set.of(PUBLISHED,
                                                                    NEWS_AUDIENCE,
                                                                    NEWS_PUBLICATION_STATE,
                                                                    SCHEDULE_POST_DATE,
                                                                    UNPUBLISH_SCHEDULED,
                                                                    UNPUBLISH_SCHEDULED_DATE);

  public static final MetadataKey  NEWS_METADATA_KEY                      =
                                                     new MetadataKey(NEWS_METADATA_TYPE.getName(), NEWS_METADATA_NAME, 0);

  /** The keyset order of a space's articles: pages, then drafts, each by numeric id. */
  private static final Comparator<ArticleRef> ARTICLE_REF_ORDER =
                                                                Comparator.comparing(ArticleRef::draft)
                                                                          .thenComparingLong(article -> Long.parseLong(article.id()));

  private static final Log         LOG                                    = ExoLogger.getLogger(NewsService.class);

  /**
   * The keys of the page properties the service owns or computes: a new
   * article never takes them from the free-form parameters of its caller, but
   * for the publication state, taken from them when the article carries none
   * and it is a known one (posted, staged or draft).
   */
  static final Set<String>         COMPUTED_PAGE_PROPERTIES               = Stream.concat(COMPUTED_METADATA_KEYS.stream(),
                                                                                         PUBLICATION_METADATA_KEYS.stream())
                                                                                 .collect(Collectors.toUnmodifiableSet());

  @Autowired
  private SpaceService             spaceService;

  @Autowired
  private NoteService              noteService;

  @Autowired
  private MetadataService          metadataService;

  @Autowired
  private NewsTargetingService     newsTargetingService;

  @Autowired
  private IndexingService          indexingService;

  @Autowired
  private IdentityManager          identityManager;

  @Autowired
  private ActivityManager          activityManager;

  // required = false + null guard: the bean is a social @Service reached
  // through the cross-WAR bridge at runtime (content boots after social), but
  // it is absent from this module's own Spring test contexts, which scan a
  // closed list of packages (same pattern as the App Center badge
  // contributors, see eng-standards extensibility norm)
  @Autowired(required = false)
  private ActivityReportService    activityReportService;

  @Autowired
  private WikiService              wikiService;

  @Autowired
  private NewsSearchConnector      newsSearchConnector;

  @Autowired
  private UserACL                  userAcl;

  // required = false + null guard, as for activityReportService: a social
  // @Service reached through the cross-WAR bridge at runtime, absent from this
  // module's own Spring test contexts
  @Autowired(required = false)
  private SearchMatchService       searchMatchService;

  /**
   * Checks the fields a news creation request cannot do without, before
   * anything is created.
   *
   * @param news the news to create
   * @throws IllegalArgumentException when the publication state is missing,
   *           or the draft id of a posted article is missing, is not a number
   *           or does not fit in a long
   */
  public static void validateNewsToCreate(News news) {
    if (StringUtils.isBlank(news.getPublicationState())) {
      throw new IllegalArgumentException(MISSING_PUBLICATION_STATE_MESSAGE);
    }
    if (POSTED.equals(news.getPublicationState()) && news.getProperties() == null && !isDraftId(news.getId())) {
      throw new IllegalArgumentException(MISSING_DRAFT_ID_MESSAGE);
    }
  }

  private static boolean isDraftId(String id) {
    return StringUtils.isNumeric(id) && NumberUtils.toLong(id, -1L) >= 0;
  }

  /**
   * Create and publish a News containing the data. If the given News has an id
   * and that a draft already exists with this id, the draft is updated and
   * published. A news that carries a schedule date acts on the scheduled
   * article its id names, only when that article is in the news' space and the
   * user can schedule it.
   *
   * @param news The news to create
   * @param currentIdentity
   * @return created News object
   * @throws IllegalAccessException when the news carries a schedule date and
   *           its id does not name a scheduled article that the user can
   *           schedule in the news' space
   * @throws Exception when error
   */
  public News createNews(News news, Identity currentIdentity) throws Exception {
    validateNewsToCreate(news);
    checkPublicationState(news.getPublicationState(), null);
    Space space = spaceService.getSpaceById(news.getSpaceId());
    boolean canCreate = canCreateNews(space, currentIdentity);
    News namedArticle = null;
    if (canCreate) {
      // Checked outside the try below, which logs what it catches and returns
      // null: this refusal reaches the caller
      namedArticle = getArticleNamedByScheduleRequest(news, currentIdentity);
    }
    try {
      if (!canCreate) {
        throw new IllegalAccessException("User " + currentIdentity.getUserId() + " not authorized to create news");
      }
      restrictNewArticleAudience(news, currentIdentity.getUserId());
      News createdNews;
      if (POSTED.equals(news.getPublicationState())) {
        // A request that names a scheduled article posts that stored article:
        // its author, title and content are the stored ones, and only the
        // publication settings come from the request. The poster is the user
        // who posts it now.
        createdNews = postNews(namedArticle == null ? news : withRequestPublicationSettings(namedArticle, news),
                               currentIdentity.getUserId());
      } else if (news.getSchedulePostDate() != null) {
        createdNews = unScheduleNews(news, space, currentIdentity.getUserId());
      } else {
        createdNews = createDraftArticleForNewPage(news,
                                                   space.getGroupId(),
                                                   currentIdentity.getUserId(),
                                                   System.currentTimeMillis());
      }
      return createdNews;
    } catch (Exception e) {
      LOG.error("Error when creating the news " + news.getTitle(), e);
      return null;
    }
  }

  /**
   * Create and publish a News A news containing the data. If the given News has
   * an id and that a draft already exists with this id, the draft is updated
   * and published.
   * 
   * @param news The news to post
   * @param poster the Poster of the News
   * @return The posted News
   * @throws Exception when error
   */
  public News postNews(News news, String poster) throws Exception {
    return postNews(news, poster, poster);
  }

  /**
   * Create and publish a News on behalf of a poster, like
   * {@link #postNews(News, String)}, when the person who performs the operation
   * is not the poster. The files of the article, and those of its translations,
   * are opened according to the access of that person only.
   * 
   * @param news The news to post
   * @param poster the Poster of the News
   * @param actingUser the user who performs the operation, or null when nobody
   *          does (a scheduled publication): the poster then decides for the
   *          files of the article, and the author of each translation for the
   *          files of that translation
   * @return The posted News
   * @throws Exception when error
   */
  public News postNews(News news, String poster, String actingUser) throws Exception {
    if (news == null || poster == null || poster.isBlank()) {
      throw new IllegalArgumentException("News and poster cannot be null or empty.");
    }

    if (STAGED.equals(news.getPublicationState()) || news.getSchedulePostDate() != null) {
      news = postScheduledArticle(news);
    } else {
      restrictNewArticleAudience(news, poster);
      if (!news.isFromDraft() && noteService.getNoteById(news.getId()) != null) {
        news = createArticleFromExistingPage(news, poster);
      } else {
        news = createNewsArticlePage(news, poster);
      }
    }

    if (news != null) {
      postProcessing(news, poster, actingUser);
    }
    return news;
  }

  /**
   * Checks if the user can create a News
   *
   * @param space
   * @param currentIdentity
   * @return boolean true if the user can create the news
   */
  public boolean canCreateNews(Space space, Identity currentIdentity) {
    return space != null && (spaceService.canRedactOnSpace(space, currentIdentity));
  }

  /**
   * Update a news If the uploadId of the news is null, the illustration is not
   * updated. If the uploadId of the news is empty, the illustration is removed
   * (if any).
   *
   * @param news
   * @param updater user attempting to update news
   * @param post
   * @param publish
   * @param newsObjectType
   * @param newsUpdateType
   * @return updated News
   * @throws Exception
   */
  public News updateNews(News news,
                         String updater,
                         Boolean post,
                         boolean publish,
                         String newsObjectType,
                         String newsUpdateType) throws Exception {

    Identity updaterIdentity = NewsUtils.getUserIdentity(updater);
    String newsId = news.getTargetPageId() != null ? news.getTargetPageId() : news.getId();
    News originalNews = getNewsById(newsId, updaterIdentity, false, newsObjectType);
    if (originalNews != null && originalNews.getSpaceId() != null) {
      // The rights are checked, and the article is updated, in the space it
      // is stored in
      news.setSpaceId(originalNews.getSpaceId());
    }
    // Whatever the update type, only a user who can edit the stored news
    // updates it (the right to edit includes the right to publish and to
    // refer); the request's own flags play no part in that right
    if (originalNews == null || !canEditNews(originalNews, updater)) {
      throw new IllegalAccessException("User " + updater + " is not authorized to update news");
    }
    if (PAGE_REFERENCE.name().equalsIgnoreCase(newsUpdateType) && !canReferToNote(news, updaterIdentity)) {
      throw new IllegalAccessException("User " + updater + " is not authorized to refer or derefer news");
    }
    // A state the request leaves out (absent) is the state of what gets
    // written: a draft for the draft object types, the stored one for an
    // article (blank when it has none, so that nothing is stored and
    // canViewNews keeps reading it as it does); a blank one keeps its own path
    if (news.getPublicationState() == null) {
      if (NewsObjectType.DRAFT.name().equalsIgnoreCase(newsObjectType)
          || LATEST_DRAFT.name().equalsIgnoreCase(newsObjectType)) {
        news.setPublicationState(DRAFT);
      } else {
        news.setPublicationState(StringUtils.defaultString(originalNews.getPublicationState()));
      }
    }
    // An unchanged stored state sent back by the client is accepted
    checkPublicationState(news.getPublicationState(), originalNews.getPublicationState());
    List<ArticleTarget> oldTargets = newsTargetingService.getTargetsByNews(news);
    boolean canPublish = NewsUtils.canPublishNews(news.getSpaceId(), updaterIdentity);
    if (!canPublish) {
      // Only a publisher changes the audience, whatever the kind of update. A
      // draft, or a new version in a language, has no stored audience of its
      // own and takes the space one, which the permissions update requires
      String storedAudience = originalNews.getAudience();
      boolean takesSpaceAudience = NewsObjectType.DRAFT.name().equalsIgnoreCase(newsObjectType)
          || LATEST_DRAFT.name().equalsIgnoreCase(newsObjectType) || StringUtils.isNotEmpty(news.getLang());
      news.setAudience(storedAudience == null && takesSpaceAudience ? NewsUtils.SPACE_NEWS_AUDIENCE : storedAudience);
    }
    Space space = spaceService.getSpaceById(news.getSpaceId());
    Set<String> previousMentions = NewsUtils.processMentions(originalNews.getOriginalBody(), space);
    if (NewsObjectType.DRAFT.name().toLowerCase().equals(newsObjectType)) {
      return updateDraftArticleForNewPage(news, updater, space);
    } else if (LATEST_DRAFT.name().toLowerCase().equals(newsObjectType)) {
      return createOrUpdateDraftArticleForExistingPage(news, updater, space);
    } else if (ARTICLE.name().equalsIgnoreCase(newsObjectType) && CONTENT_AND_TITLE.name().equalsIgnoreCase(newsUpdateType)
        && StringUtils.isNotEmpty(news.getLang())) {
      return addNewArticleVersionWithLang(news, updaterIdentity, space);
    } else if (ARTICLE.name().equalsIgnoreCase(newsObjectType) && PAGE_REFERENCE.name().equalsIgnoreCase(newsUpdateType)) {
      return updateArticle(news, updaterIdentity, newsUpdateType);
    }
    boolean published = false;
    boolean unpublish = false;
    // A publication change needs the capability to publish the article
    // (isCanPublish) and, on top of it, the right to publish on the stored space
    if (publish != news.isPublished() && news.isCanPublish() && canPublish) {
      news.setPublished(publish);
      if (news.isPublished()) {
        publishNews(news, updater);
        published = true;
      } else {
        unpublish = true;
        // The article update below gives its images and attachments to its
        // spaces only, and the unpublish after it removes the audience
        news.setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
      }
    }
    // A published article whose audience changes gives the images and
    // attachments of its translations the same access as its own
    boolean audienceChanged = !published && news.isPublished() && news.getAudience() != null
        && !news.getAudience().equals(originalNews.getAudience());
    if (publish == news.isPublished() && news.isPublished() && canPublish) {
      if (news.getTargets() != null && (oldTargets == null || !oldTargets.equals(news.getTargets()))) {
        updateArticleTargets(news, oldTargets, updater);
      }
      if (news.getAudience() != null && news.getAudience().equals(NewsUtils.ALL_NEWS_AUDIENCE)
          && originalNews.getAudience() != null && originalNews.getAudience().equals(NewsUtils.SPACE_NEWS_AUDIENCE)) {
        sendNotification(updater, news, NotificationConstants.NOTIFICATION_CONTEXT.PUBLISH_NEWS);
      }
    }
    // update the news article after executing publish and send notification
    // methods
    // They need the original news to treat the news audience and exclude space
    // members from notification.
    if (ARTICLE.name().toLowerCase().equals(newsObjectType)) {
      news = updateArticle(news, updaterIdentity, newsUpdateType);
    }
    if (unpublish) {
      unpublishNews(newsId, updater, false);
    } else if (audienceChanged) {
      updateTranslationsPermissions(space, news, updater);
    }

    if (POSTED.equals(news.getPublicationState())) {
      // Send mention notifs
      if (StringUtils.isNotEmpty(newsId) && news.getCreationDate() != null) {
        News newMentionedNews = news;
        if (!previousMentions.isEmpty()) {
          // clear old mentions from news body before sending a custom object to
          // notification context.
          previousMentions.forEach(username -> newMentionedNews.setBody(newMentionedNews.getBody()
                                                                                        .replaceAll("@" + username, "")));
        }
        sendNotification(updater, newMentionedNews, NotificationConstants.NOTIFICATION_CONTEXT.MENTION_IN_NEWS);
      }
      indexingService.reindex(NewsIndexingServiceConnector.TYPE, String.valueOf(newsId));
    }
    if (!news.getPublicationState().isEmpty() && !DRAFT.equals(news.getPublicationState())) {
      if (post != null) {
        updateNewsActivity(news, post, originalNews.isActivityPosted(), true);
      }
      if (CONTENT_AND_TITLE.name().equalsIgnoreCase(newsUpdateType)) {
        // an article edit never fires the activity update lifecycle event
        // (updateNewsActivity updates the activity with broadcast=false), so
        // the report stale flip is delegated explicitly on content edits only:
        // posting/publishing/categories updates must not reset reports
        markArticleReportsStale(news);
      }
      NewsUtils.broadcastEvent(NewsUtils.UPDATE_NEWS, updater, news);
      NewsUtils.broadcastEvent(NewsUtils.UPDATE_PUBLISH_CONTENT, updater, new ContentPublishEvent(originalNews, news));
    }
    return news;
  }

  /**
   * Delete news
   * 
   * @param newsId the news id to delete
   * @param currentIdentity user attempting to delete news
   * @param newsObjectType the News object type to be deleted
   * @throws Exception when error
   */
  public void deleteNews(String newsId, Identity currentIdentity, String newsObjectType) throws Exception {
    deleteNews(newsId, currentIdentity, newsObjectType, false);
  }

  /**
   * Delete news, keeping or not the note the article is linked to. An article
   * is linked to a note when it was published from that note, or when it was
   * referred in the space's notes tree: in both cases its page is that note.
   *
   * @param newsId the news id to delete
   * @param currentIdentity user attempting to delete news
   * @param newsObjectType the News object type to be deleted
   * @param keepNote true to delete the article and keep the note it is linked
   *          to, with its content and its history. Ignored unless
   *          newsObjectType is ARTICLE (any case), and for an article linked to
   *          no note, whose page is always deleted.
   * @throws Exception when error
   */
  public void deleteNews(String newsId, Identity currentIdentity, String newsObjectType, boolean keepNote) throws Exception {
    News news = getNewsById(newsId, currentIdentity, false, newsObjectType);
    if (!news.isCanDelete()) {
      throw new IllegalAccessException("User " + currentIdentity.getUserId() + " is not authorized to delete news");
    }
    if (NewsObjectType.DRAFT.name().toLowerCase().equals(newsObjectType)) {
      deleteDraftArticle(newsId, currentIdentity.getUserId());
    } else {
      boolean noteKept = keepNote && NewsObjectType.ARTICLE.name().equalsIgnoreCase(newsObjectType) && isLinkedToNote(news);
      if (noteKept) {
        // The note no longer belongs to an article published to all users: the
        // all-users read right is taken away from the files of its latest
        // version and of each translation's published version, as when the
        // article is unpublished
        removeAllUsersReadRightOfFiles(news, currentIdentity.getUserId());
        deleteArticleVersionsMetadata(news);
        // Targets, favorites, tags and the categories of an article without an
        // activity are keyed on the page id, and a translation's favorites on
        // <page id>-<lang>: a new publication of the kept note reuses both, so
        // the kept note must carry none of them
        unlinkArticleCategories(news);
        metadataService.deleteMetadataItemsByObject(new MetadataObject(NewsUtils.NEWS_METADATA_OBJECT_TYPE, news.getId()));
        getArticleLanguages(news.getId(), false).forEach(lang -> metadataService.deleteMetadataItemsByObject(new MetadataObject(NewsUtils.NEWS_METADATA_OBJECT_TYPE,
                                                                                                                              news.getId()
                                                                                                                                  .concat("-")
                                                                                                                                  .concat(lang))));
        // An unsaved article edit is a draft of the page, made the article's by
        // a latest-draft item: without it, the draft stays the note's own
        metadataService.deleteMetadataItemsByParentObject(new MetadataObject(NEWS_METADATA_LATEST_DRAFT_OBJECT_TYPE,
                                                                             null,
                                                                             news.getId(),
                                                                             Long.parseLong(news.getSpaceId())));
      } else {
        deleteArticle(news, currentIdentity.getUserId());
      }
      if (news.getActivities() != null) {
        String newsActivities = news.getActivities();
        Stream.of(newsActivities.split(";")).map(activity -> activity.split(":")[1]).forEach(activityManager::deleteActivity);
      }
      MetadataObject newsMetadataObject = new MetadataObject(NEWS_METADATA_PAGE_OBJECT_TYPE, newsId);
      metadataService.deleteMetadataItemsByObject(newsMetadataObject);
      indexingService.unindex(NewsIndexingServiceConnector.TYPE, String.valueOf(news.getId()));
      List<String> articleLanguages = getArticleLanguages(newsId, false);
      if (CollectionUtils.isNotEmpty(articleLanguages)) {
        articleLanguages.forEach(lang -> indexingService.unindex(NewsIndexingServiceConnector.TYPE,
                                                                 news.getId().concat("-").concat(lang)));
      }
      if (noteKept) {
        // Posting the note as an article took it out of the notes index
        // (referOrDeReferArticlePage): the kept note is searchable again
        indexingService.reindex(WikiPageIndexingServiceConnector.TYPE, news.getId());
      }
      NewsUtils.broadcastEvent(NewsUtils.DELETE_NEWS, currentIdentity.getUserId(), news);
    }
  }

  /**
   * @param news a news article
   * @return true when the article's page is a note of the space's notes tree:
   *         the article was published from that note, or referred in the tree
   */
  public boolean isLinkedToNote(News news) {
    return news != null && (news.isFromExternalPage() || news.isReferred());
  }

  /**
   * @param pageId a note page id
   * @return true when the page carries its news article item. Any error
   *         reading it propagates, so that a caller deciding a right on it
   *         refuses
   */
  public boolean isArticlePage(String pageId) {
    if (!StringUtils.isNumeric(pageId)) {
      return false;
    }
    NewsPageObject newsPageObject = new NewsPageObject(NEWS_METADATA_PAGE_OBJECT_TYPE, pageId, null, 0);
    return !metadataService.getMetadataItemsByMetadataAndObject(NEWS_METADATA_KEY, newsPageObject).isEmpty();
  }

  /**
   * Publish a news
   *
   * @param newsToPublish to be published
   * @param publisher of the News
   * @throws Exception when error
   */
  public void publishNews(News newsToPublish, String publisher) throws Exception {
    publishNews(newsToPublish, publisher, publisher);
  }

  private void publishNews(News newsToPublish, String publisher, String actingUser) throws Exception {
    Identity publisherIdentity = NewsUtils.getUserIdentity(publisher);
    News news = getNewsArticleById(newsToPublish.getId());

    // update page metadata
    NewsPageObject newsPageObject = new NewsPageObject(NEWS_METADATA_PAGE_OBJECT_TYPE,
                                                       news.getId(),
                                                       null,
                                                       Long.parseLong(news.getSpaceId()));
    MetadataItem metadataItem = metadataService.getMetadataItemsByMetadataAndObject(NEWS_METADATA_KEY, newsPageObject).get(0);
    if (metadataItem != null) {
      Map<String, String> properties = metadataItem.getProperties();
      if (properties == null) {
        properties = new HashMap<>();
      }
      properties.put(PUBLISHED, String.valueOf(true));
      if (StringUtils.isNotEmpty(newsToPublish.getAudience())) {
        properties.put(NEWS_AUDIENCE, news.getAudience());
      }
      metadataItem.setProperties(properties);
      Date updatedDate = Calendar.getInstance().getTime();
      metadataItem.setUpdatedDate(updatedDate.getTime());
      String publisherId = identityManager.getOrCreateUserIdentity(publisherIdentity.getUserId()).getId();
      metadataService.updateMetadataItem(metadataItem, Long.parseLong(publisherId), false);
    }
    if (newsToPublish.getTargets() != null) {
      updateArticleTargets(newsToPublish, news.getTargets(), publisher);
    }
    news.setAudience(newsToPublish.getAudience());
    NewsUtils.broadcastEvent(NewsUtils.PUBLISH_NEWS, news.getId(), news);

    Space space = spaceService.getSpaceById(news.getSpaceId());
    // Update content permissions
    updateArticlePermissions(List.of(space), news, actingUser == null ? publisher : actingUser);
    if (news.getAudience() != null) {
      updateTranslationsPermissions(space, news, actingUser);
    }
    try {
      sendNotification(publisher, news, NotificationConstants.NOTIFICATION_CONTEXT.PUBLISH_NEWS);
    } catch (Error | Exception e) {
      LOG.warn("Error sending notification when publishing news with Id " + news.getId(), e);
    }
  }

  /**
   * Unpublish a News
   * 
   * @param newsId the ID of the News
   * @param publisher the publisher of the News
   * @param unpublishScheduled
   * @throws Exception when an error occurs
   */
  public void unpublishNews(String newsId, String publisher, boolean unpublishScheduled) throws Exception {
    News news = getNewsArticleById(newsId);
    if (news != null) {
      Space space = spaceService.getSpaceById(news.getSpaceId());
      if (unpublishScheduled) {
        newsTargetingService.deleteNewsTargets(news);
      } else {
        newsTargetingService.deleteNewsTargets(news, publisher);
      }

      NewsPageObject newsPageObject = new NewsPageObject(NEWS_METADATA_PAGE_OBJECT_TYPE,
                                                         news.getId(),
                                                         null,
                                                         Long.parseLong(news.getSpaceId()));
      MetadataItem newsMetadataItem = metadataService.getMetadataItemsByMetadataAndObject(NEWS_METADATA_KEY, newsPageObject)
                                                     .stream()
                                                     .findFirst()
                                                     .orElse(null);

      if (newsMetadataItem != null) {
        Map<String, String> properties = newsMetadataItem.getProperties();
        if (properties != null) {
          properties.put(PUBLISHED, String.valueOf(false));
          properties.remove(NEWS_AUDIENCE);
          if (unpublishScheduled) {
            properties.put(UNPUBLISH_SCHEDULED, "false");
            properties.remove(UNPUBLISH_SCHEDULED_DATE);
          }
        }
        newsMetadataItem.setProperties(properties);
        Date updatedDate = Calendar.getInstance().getTime();
        newsMetadataItem.setUpdatedDate(updatedDate.getTime());
        String publisherId = identityManager.getOrCreateUserIdentity(publisher).getId();
        metadataService.updateMetadataItem(newsMetadataItem, Long.parseLong(publisherId), false);
        // An unpublished article's images and attachments are readable by its
        // spaces only, as for an article published to its space
        news.setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
        updateArticlePermissions(List.of(space), news, publisher);
        // and so are those of its translations
        updateTranslationsPermissions(space, news, unpublishScheduled ? null : publisher);
      }
    }
  }

  /**
   * Retrieves a news identified by its technical identifier
   *
   * @param newsId {@link News} identifier
   * @param currentIdentity user attempting to access news
   * @param editMode access mode to news: whether to edit news to to view it.
   * @param newsObjectType news object type to be retrieved.
   * @return {@link News} if found else null
   * @throws IllegalAccessException when user doesn't have access to
   *           {@link News}
   */
  public News getNewsById(String newsId,
                          Identity currentIdentity,
                          boolean editMode,
                          String newsObjectType) throws IllegalAccessException {
    return getNewsByIdAndLang(newsId, currentIdentity, editMode, newsObjectType, null);
  }

  /**
   * Retrieves a news identified by its technical identifier and corresponding
   * translation
   *
   * @param newsId {@link News} identifier
   * @param currentIdentity user attempting to access news
   * @param editMode access mode to news: whether to edit news to to view it.
   * @param newsObjectType news object type to be retrieved.
   * @param lang news translate version
   * @return {@link News} if found else null
   * @throws IllegalAccessException when user doesn't have access to
   *           {@link News}
   */
  public News getNewsByIdAndLang(String newsId,
                                 Identity currentIdentity,
                                 boolean editMode,
                                 String newsObjectType,
                                 String lang) throws IllegalAccessException {
    News news = null;
    try {
      if (newsObjectType == null) {
        throw new IllegalArgumentException("Required argument news object type could not be null");
      }
      if (NewsObjectType.DRAFT.name().equalsIgnoreCase(newsObjectType)) {
        news = buildDraftArticle(newsId, currentIdentity);
      } else if (LATEST_DRAFT.name().equalsIgnoreCase(newsObjectType)) {
        news = buildLatestDraftArticle(newsId, currentIdentity, lang);
      } else if (ARTICLE.name().equalsIgnoreCase(newsObjectType)) {
        news = buildArticle(newsId, currentIdentity, lang, true);
      }
    } catch (Exception exception) {
      LOG.error("An error occurred while retrieving news with id {}", newsId, exception);
    }
    if (news != null) {
      boolean canEdit = canEditNews(news, currentIdentity.getUserId());
      if (editMode) {
        if (!canEdit) {
          throw new IllegalAccessException("User " + currentIdentity.getUserId() + " is not authorized to edit News");
        }
      } else if (!canViewNews(news, currentIdentity.getUserId())) {
        throw new IllegalAccessException("User " + currentIdentity.getUserId() + " is not authorized to view News");
      }
      boolean canPublish = NewsUtils.canPublishNews(news.getSpaceId(), currentIdentity);
      news.setCanEdit(canEdit);
      news.setCanDelete(canEdit);
      news.setCanPublish(canPublish);
      news.setCanRefer(canReferToNote(news, currentIdentity, canEdit));
      news.setCanSchedule(canEdit || canPublish);
      news.setTargets(newsTargetingService.getTargetsByNews(news));
      ExoSocialActivity activity = null;
      try {
        activity = activityManager.getActivity(news.getActivityId());
      } catch (Exception e) {
        LOG.debug("Error getting activity of News with id {}", news.getActivityId(), e);
      }
      if (activity != null) {
        RealtimeListAccess<ExoSocialActivity> listAccess = activityManager.getCommentsWithListAccess(activity, true);
        news.setCommentsCount(listAccess.getSize());
        news.setLikesCount(activity.getLikeIdentityIds() == null ? 0 : activity.getLikeIdentityIds().length);
        news.setCategories(activity.getCategoryIds());
      }
    }
    return news;
  }

  /**
   * Retrieves a news identified by its technical identifier without identity
   * and lang
   *
   * @param newsId {@link News} identifier
   * @return {@link News} if found else null
   */
  public News buildArticle(String newsId) {
    return buildArticle(newsId, null, null, false);
  }

  /**
   * Retrieves a news identified by its technical identifier
   * 
   * @param newsId {@link News} identifier
   * @return {@link News} if found else null
   */
  public News getNewsArticleById(String newsId) {
    return getNewsArticleByIdAndLang(newsId, null);
  }

  /**
   * Retrieves the identifier of the activity displaying a news article,
   * without building the whole article
   *
   * @param newsId {@link News} identifier
   * @return the news activity identifier, or null when the article doesn't
   *         exist or has no activity
   */
  public String getNewsActivityId(String newsId) {
    if (!StringUtils.isNumeric(newsId)) {
      return null;
    }
    Page newsPage = noteService.getNoteById(newsId);
    if (newsPage == null) {
      return null;
    } else if (StringUtils.isNotBlank(newsPage.getActivityId())) {
      return newsPage.getActivityId();
    } else {
      // Pages created before the activity id was persisted on the page
      // itself: read the first (original) entry of the news metadata
      // 'activities' property, like buildArticleProperties does
      NewsPageObject newsPageObject = new NewsPageObject(NEWS_METADATA_PAGE_OBJECT_TYPE, newsPage.getId(), null, 0);
      MetadataItem metadataItem = metadataService.getMetadataItemsByMetadataAndObject(NEWS_METADATA_KEY, newsPageObject)
                                                 .stream()
                                                 .findFirst()
                                                 .orElse(null);
      if (metadataItem == null || MapUtils.isEmpty(metadataItem.getProperties())
          || StringUtils.isBlank(metadataItem.getProperties().get(NEWS_ACTIVITIES))) {
        return null;
      }
      String[] newsActivityParts = metadataItem.getProperties().get(NEWS_ACTIVITIES).split(";")[0].split(":");
      return newsActivityParts.length > 1 ? newsActivityParts[1] : null;
    }
  }

  /**
   * Retrieves a news identified by its technical identifier
   *
   * @param newsId {@link News} identifier
   * @param lang {@link News} news translation language
   * @return {@link News} if found else null
   */
  public News getNewsArticleByIdAndLang(String newsId, String lang) {
    News news = null;
    try {
      news = buildArticle(newsId, null, lang, true);
      if (news != null) {
        news.setTargets(newsTargetingService.getTargetsByNews(news));

      }
    } catch (Exception exception) {
      LOG.error("An error occurred while retrieving news with id {}", newsId, exception);
    }
    return news;
  }

  /**
   * Get all news. Without a search text, the spaces of the filter that the
   * current user can't view are ignored, as the news page refuses them, and a
   * filter naming no space the user can view gives no news.
   *
   * @param filter the news filter. Without a search text, its space list is
   *          replaced with the subset of those spaces the current user can
   *          view: a caller that reuses the filter afterwards reads that
   *          subset
   * @param currentIdentity
   * @return all news
   * @throws Exception when error
   */
  public List<News> getNews(NewsFilter filter, Identity currentIdentity) throws Exception {
    List<News> newsList = new ArrayList<>();
    if (filter != null && StringUtils.isBlank(filter.getSearchText()) && CollectionUtils.isNotEmpty(filter.getSpaces())) {
      filter.setSpaces(getViewableSpaceIds(filter.getSpaces(), currentIdentity.getUserId()));
      if (filter.getSpaces().isEmpty()) {
        return newsList;
      }
    }
    if (filter != null) {
      if (StringUtils.isNotBlank(filter.getSearchText())) {
        newsList =
                 searchNews(filter,
                            identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, currentIdentity.getUserId()));
      } else if (filter.isPublishedNews()) {
        newsList = getPublishedArticles(filter, currentIdentity);
      } else if (filter.isDraftNews()) {
        newsList = buildDraftArticles(filter, currentIdentity);
      } else if (filter.isScheduledNews()) {
        newsList = getScheduledArticles(filter, currentIdentity);
      } else if (filter.getAuthor() != null) {
        newsList = getMyPostedArticles(filter, currentIdentity);
      } else {
        newsList = getPostedArticles(filter, currentIdentity);
      }
    } else {
      throw new Exception("Unable to build query, filter is null");
    }
    newsList.stream().filter(Objects::nonNull).forEach(news -> {
      boolean canEdit = canEditNews(news, currentIdentity.getUserId());
      boolean canPublish = NewsUtils.canPublishNews(news.getSpaceId(), currentIdentity);
      news.setCanEdit(canEdit);
      news.setCanDelete(canEdit);
      news.setCanPublish(canPublish);
      news.setCanRefer(canReferToNote(news, currentIdentity, canEdit));
      news.setCanSchedule(canEdit || canPublish);
      if (StringUtils.isNotBlank(news.getActivityId())) {
        try {
          ExoSocialActivity activity = activityManager.getActivity(news.getActivityId());
          if (activity != null) {
            news.setCategories(activity.getCategoryIds());
          }
        } catch (Exception e) {
          LOG.debug("Error getting activity of News with id {}", news.getActivityId(), e);
        }
      }
    });
    return newsList;
  }

  /**
   * Get list of news by a given target name
   * 
   * @param newsFilter
   * @param targetName
   * @param currentIdentity user attempting to access news
   * @return {@link News} list by target name.
   * @throws Exception when error
   */
  public List<News> getNewsByTargetName(NewsFilter newsFilter, String targetName, Identity currentIdentity) throws Exception {
    List<MetadataItem> newsTargetItems =
                                       newsTargetingService.getNewsTargetItemsByTargetName(targetName, newsFilter.getOffset(), 0);
    return newsTargetItems.stream().map(target -> {
      try {
        News news = getNewsByIdAndLang(target.getObjectId(),
                                       currentIdentity,
                                       false,
                                       ARTICLE.name().toLowerCase(),
                                       newsFilter.getLang());
        news.setPublishDate(new Date(target.getCreatedDate()));
        return news;
      } catch (Exception e) {
        return null;
      }
    })
                          .filter(news -> news != null && (StringUtils.isEmpty(news.getAudience())
                              || news.getAudience().equals(NewsUtils.ALL_NEWS_AUDIENCE) || news.isSpaceMember()))
                          .limit(newsFilter.getLimit())
                          .toList();
  }

  /**
   * get the count of News after applying a filter
   * 
   * @param filter
   * @return int the number of News
   * @throws Exception
   */
  public int getNewsCount(NewsFilter filter) throws Exception {
    return 0;
  }

  /**
   * Increment the number of views for a news
   * 
   * @param news The news to be updated
   * @param userId The current user id
   * @throws Exception when error
   */
  public void markAsRead(News news, String userId) throws Exception {
    try {
      MetadataItem metadataItem =
                                metadataService.getMetadataItemsByMetadataAndObject(NEWS_METADATA_KEY,
                                                                                    new NewsPageObject(NEWS_METADATA_PAGE_OBJECT_TYPE,
                                                                                                       news.getId(),
                                                                                                       null,
                                                                                                       Long.parseLong(news.getSpaceId())))
                                               .getFirst();
      if (metadataItem != null) {
        NewsUtils.broadcastEvent(NewsUtils.VIEW_NEWS, userId, news);
        Map<String, String> properties = metadataItem.getProperties();
        if (properties == null) {
          properties = new HashMap<>();
        }
        if (properties.containsKey(NEWS_VIEWERS) && StringUtils.isNotEmpty(properties.get(NEWS_VIEWERS))) {
          String newsViewers = properties.get(NEWS_VIEWERS);
          String[] newsViewersArray = newsViewers.split(",");
          boolean isUserInNewsViewers = Arrays.stream(newsViewersArray).anyMatch(userId::equals);
          if (isUserInNewsViewers) {
            return;
          }
          newsViewers = newsViewers.concat("," + userId);
          properties.put(NEWS_VIEWERS, newsViewers);
          if (properties.containsKey(NEWS_VIEWS) && StringUtils.isNotEmpty(properties.get(NEWS_VIEWS))) {
            Long newsViewsCount = Long.parseLong(properties.get(NEWS_VIEWS)) + 1L;
            properties.put(NEWS_VIEWS, String.valueOf(newsViewsCount));
          } else {
            properties.put(NEWS_VIEWS, "1");
          }
        } else {
          properties.put(NEWS_VIEWERS, userId);
          properties.put(NEWS_VIEWS, "1");
        }
        metadataItem.setProperties(properties);
        String userIdentityId = identityManager.getOrCreateUserIdentity(userId).getId();
        metadataService.updateMetadataItem(metadataItem, Long.parseLong(userIdentityId), false);
      }
    } catch (Exception exception) {
      LOG.error("Failed to mark news article " + news.getId() + " as read for current user", exception);
      return;
    }
  }

  /**
   * Search news with the given text
   * 
   * @param filter news filter
   * @param currentIdentity current user identity
   * @throws Exception when error
   * @return List of News returned by the search
   */
  public List<News> searchNews(NewsFilter filter,
                               org.exoplatform.social.core.identity.model.Identity currentIdentity) throws Exception {
    Identity scheduler = filter.isScheduledNews() ? NewsUtils.getUserIdentity(currentIdentity.getRemoteId()) : null;
    return newsSearchConnector.search(currentIdentity, filter)
                              .stream()
                              .filter(articleSearchResult -> filter.getNewsIds() == null
                                  || filter.getNewsIds().contains(articleSearchResult.getId()))
                              .map(articleSearchResult -> {
                                try {
                                  return buildArticle(articleSearchResult.getId());
                                } catch (Exception e) {
                                  LOG.error("Error while building news article", e);
                                  return null;
                                }
                              })
                              .filter(Objects::nonNull)
                              // The search index knows no publication state: a
                              // scheduled listing keeps what getScheduledArticles
                              // selects, a staged article or one with a scheduled
                              // unpublish, that the user can schedule.
                              .filter(news -> !filter.isScheduledNews()
                                  || (isScheduled(news) && scheduler != null
                                      && canScheduleNews(news.getSpaceId(), scheduler, news)))
                              .toList();
  }

  /**
   * Whether an article belongs to the scheduled listing: it is staged, or it is
   * posted with a scheduled unpublish (which keeps the posted state).
   *
   * @param news the article
   * @return true when the article is one that {@code getScheduledArticles}
   *         selects, before its check of the right to schedule
   */
  public static boolean isScheduled(News news) {
    return StringUtils.equals(news.getPublicationState(), STAGED) || StringUtils.isNotBlank(news.getScheduleUnpublishDate());
  }

  /**
   * Retrieves a news item identified by originating Activity identifier or a
   * shared activity identifier
   * 
   * @param activityId {@link ExoSocialActivity} identifier
   * @param currentIdentity user attempting to access news
   * @return {@link News} if found else null
   * @throws IllegalAccessException when user doesn't have access to
   *           {@link News} or {@link ExoSocialActivity}
   * @throws ObjectNotFoundException when a {@link News} wasn't found for this
   *           activity identifier
   */
  public News getNewsByActivityId(String activityId, Identity currentIdentity) throws IllegalAccessException,
                                                                               ObjectNotFoundException {
    return getNewsByActivityIdAndLang(activityId, currentIdentity, null);
  }

  /**
   * Retrieves a {@link News} by its related activity identifier or its shared
   * activity identifier
   * 
   * @param activityId {@link ExoSocialActivity} identifier
   * @param currentIdentity user attempting to access news
   * @param lang {@link News} translation language
   * @return {@link News} if found else null
   * @throws IllegalAccessException when user doesn't have access to
   *           {@link News} or {@link ExoSocialActivity}
   * @throws ObjectNotFoundException when a {@link News} wasn't found for the
   *           given activity identifier
   */
  public News getNewsByActivityIdAndLang(String activityId, Identity currentIdentity, String lang) throws IllegalAccessException,
                                                                                                   ObjectNotFoundException {
    ExoSocialActivity activity = activityManager.getActivity(activityId);
    if (activity == null) {
      throw new ObjectNotFoundException("Activity with id " + activityId + " wasn't found");
    }
    Identity viewerIdentity = NewsUtils.getUserIdentity(currentIdentity.getUserId());
    if (!activityManager.isActivityViewable(activity, viewerIdentity)) {
      throw new IllegalAccessException("User " + currentIdentity.getUserId() + " isn't allowed to access activity with id "
          + activityId);
    }
    Map<String, String> templateParams = activity.getTemplateParams();
    if (templateParams == null) {
      throw new ObjectNotFoundException("Activity with id " + activityId + " isn't of type news nor a shared news");
    }
    String newsId = templateParams.get(NEWS_ID);
    if (StringUtils.isBlank(newsId)) {
      String originalActivityId = templateParams.get("originalActivityId");
      if (StringUtils.isNotBlank(originalActivityId)) {
        org.exoplatform.social.core.identity.model.Identity sharedActivityPosterIdentity =
                                                                                         identityManager.getIdentity(activity.getPosterId());
        if (sharedActivityPosterIdentity == null) {
          throw new IllegalAccessException("Shared Activity '" + activityId + "' Poster " + activity.getPosterId()
              + " isn't found");
        }
        return getNewsByActivityIdAndLang(originalActivityId,
                                          NewsUtils.getUserIdentity(sharedActivityPosterIdentity.getRemoteId()),
                                          lang);
      }
      throw new ObjectNotFoundException("Activity with id " + activityId + " isn't of type news nor a shared news");
    }
    return getNewsByIdAndLang(newsId, currentIdentity, false, ARTICLE.name().toLowerCase(), lang);
  }

  /**
   * Schedule publishing a News
   * 
   * @param news
   * @param currentIdentity
   * @param newsObjectType
   * @return the published news
   * @throws Exception when error occurs
   */
  public News scheduleNews(News news, Identity currentIdentity, String newsObjectType) throws Exception {
    checkPublicationState(news.getPublicationState(), null);
    News originalArticle = null;
    News storedArticle = null;
    if (newsObjectType.equalsIgnoreCase(ARTICLE.name()) || newsObjectType.equalsIgnoreCase(LATEST_DRAFT.name())) {
      if (newsObjectType.equalsIgnoreCase(ARTICLE.name())) {
        // The schedule of an article is written to the article the request
        // names, the one whose rights are checked below
        news.setTargetPageId(null);
      }
      // The right is evaluated on the stored article that is written, resolved
      // the way updateArticle resolves it, not on the request
      String storedId = news.getTargetPageId() != null ? news.getTargetPageId() : news.getId();
      storedArticle = getNewsArticleById(storedId);
      if (storedArticle != null && newsObjectType.equalsIgnoreCase(ARTICLE.name())) {
        // The article is written in the space it is stored in
        news.setSpaceId(storedArticle.getSpaceId());
        if (!NewsUtils.canPublishNews(news.getSpaceId(), currentIdentity)) {
          // Only a publisher changes the audience of a stored article
          news.setAudience(storedArticle.getAudience());
        }
      }
      if (storedArticle == null || !canScheduleNews(storedArticle.getSpaceId(), currentIdentity, storedArticle)) {
        throw new IllegalAccessException("User " + currentIdentity.getUserId() + " is not authorized to schedule news");
      }
      if (newsObjectType.equalsIgnoreCase(ARTICLE.name())) {
        originalArticle = storedArticle;
      }
    } else if (!canScheduleNews(news.getSpaceId(), currentIdentity, news)) {
      throw new IllegalAccessException("User " + currentIdentity.getUserId() + " is not authorized to schedule news");
    }
    if (newsObjectType.equalsIgnoreCase(NewsObjectType.DRAFT.name())
        || newsObjectType.equalsIgnoreCase(NewsObjectType.EXISTING_PAGE.name())) {
      restrictNewArticleAudience(news, currentIdentity.getUserId());
    }
    if (newsObjectType.equalsIgnoreCase(NewsObjectType.DRAFT.name())) {
      // Create news article with the publication state STAGED without posting
      // or publishing it ( displayed false news target)
      // it will be posted and published by the news schedule job or the edit
      // scheduling.
      news = createNewsArticlePage(news, currentIdentity.getUserId());
    } else if (newsObjectType.equalsIgnoreCase(NewsObjectType.EXISTING_PAGE.name())) {
      news = createArticleFromExistingPage(news, currentIdentity.getUserId());
    } else if (newsObjectType.equalsIgnoreCase(ARTICLE.name())) {
      news = updateArticle(news, currentIdentity, NewsUtils.NewsUpdateType.SCHEDULE.name().toLowerCase());
    }
    if (news != null) {
      if (storedArticle != null) {
        // Publishing and unpublishing apply to the stored article, with the
        // publish right read from its own space
        news.setId(storedArticle.getId());
        news.setSpaceId(storedArticle.getSpaceId());
      }
      if (NewsUtils.canPublishNews(news.getSpaceId(), currentIdentity)) {
        if (news.isPublished()) {
          publishNews(news, currentIdentity.getUserId());
        } else {
          unpublishNews(news.getId(), currentIdentity.getUserId(), false);
        }
      }
      // set the url and the space url to the scheduled news
      news.setUrl(NewsUtils.buildNewsArticleUrl(news, currentIdentity.getUserId()));
      news.setSpaceUrl(NewsUtils.buildSpaceUrl(news.getSpaceId()));
      NewsUtils.broadcastEvent(NewsUtils.SCHEDULE_NEWS, currentIdentity.getUserId(), news);
      if (originalArticle != null && !originalArticle.getPublicationState().equalsIgnoreCase(STAGED)) {
        NewsUtils.broadcastEvent(NewsUtils.UPDATE_PUBLISH_CONTENT,
                                 currentIdentity.getUserId(),
                                 new ContentPublishEvent(originalArticle, news));
      }
      if (originalArticle != null && originalArticle.getPublicationState().equalsIgnoreCase(STAGED)
          && news.getSchedulePostDate() == null) {
        postNews(originalArticle, originalArticle.getAuthor(), currentIdentity.getUserId());
      }
      return news;
    }
    return null;
  }

  /**
   * Un-schedule publishing a News. The draft it makes takes the author, the
   * title and the body of the stored article, and its other fields from the
   * given news. A staged article written in the news editor
   * goes back to a new draft, whose {@link #ORIGIN_CHAIN} starts with its page;
   * the page is then deleted, and {@link NewsUtils#ARTICLE_ID_CHANGED}
   * broadcast. The chain and the event name only a staged article of the
   * given space that its unscheduler may schedule: any other article names
   * no origin and broadcasts no id change. A page posted as an article keeps
   * its id and only loses its article items.
   *
   * @param news news article
   * @param space owner space
   * @param articleCreator article creator
   * @return unscheduled News
   * @throws Exception when error occurs
   */
  public News unScheduleNews(News news, Space space, String articleCreator) throws Exception {
    News existingNews = getNewsArticleById(news.getId());
    if (existingNews != null && !existingNews.isFromExternalPage()) {
      if (news.getProperties() != null) {
        news.getProperties().setDraft(true);
      }
      // The draft takes the author, the title and the body of the stored
      // article, whatever the request holds. The original body holds the
      // mentions, the displayed one only their links
      news.setAuthor(existingNews.getAuthor());
      news.setTitle(existingNews.getTitle());
      news.setBody(existingNews.getOriginalBody());
      boolean ownStagedArticle = isOwnStagedArticle(existingNews, space, articleCreator);
      String originChain = ownStagedArticle ? extendOriginChain(new ArticleRef(existingNews.getId(), false),
                                                                readOriginChain(NEWS_METADATA_PAGE_OBJECT_TYPE,
                                                                                existingNews.getId(),
                                                                                space.getId()))
                                            : null;
      news = createDraftArticleForNewPage(news, space.getGroupId(), articleCreator, System.currentTimeMillis(), originChain);
      broadcastUnScheduleArticleEvent(existingNews, news.getId());
      deleteArticle(existingNews, articleCreator);
      if (ownStagedArticle) {
        NewsUtils.broadcastEvent(NewsUtils.ARTICLE_ID_CHANGED,
                                 articleCreator,
                                 new ArticleIdChange(existingNews.getId(), false, news.getId(), true, space.getId()));
      }
      return buildDraftArticle(news.getId(), userAcl.getUserIdentity(articleCreator));
    } else if (existingNews != null) {
      PageVersion pageVersion = noteService.getPublishedVersionByPageIdAndLang(Long.parseLong(existingNews.getId()), null);
      NewsPageVersionObject articleVersionMetaDataObject = new NewsPageVersionObject(NEWS_METADATA_PAGE_VERSION_OBJECT_TYPE,
                                                                                     pageVersion.getId(),
                                                                                     null,
                                                                                     Long.parseLong(space.getId()));
      NewsPageObject newsPageObject = new NewsPageObject(NEWS_METADATA_PAGE_OBJECT_TYPE,
                                                         existingNews.getId(),
                                                         null,
                                                         Long.parseLong(space.getId()));
      metadataService.deleteMetadataItemsByObject(articleVersionMetaDataObject);
      metadataService.deleteMetadataItemsByObject(newsPageObject);
      return existingNews;
    }
    return null;
  }

  /**
   * Search news by term. With the filter's {@code fieldMatches} set, the
   * articles a search contributor found by their form values are searched
   * too, and each returned article whose original language's document a
   * contributed id names carries what matched.
   *
   * @param currentIdentity the viewer
   * @param filter the search filters; its spaces are the social space ids
   * @return News Search Result
   */
  public List<NewsSearchResultEntity> search(org.exoplatform.social.core.identity.model.Identity currentIdentity,
                                             NewsFilter filter) {
    // Asked before the spaces become identity ids: the contributors filter on
    // social space ids
    SearchMatches searchMatches = collectFieldMatches(currentIdentity, filter);
    if (CollectionUtils.isNotEmpty(filter.getSpaces())) {
      filter.setSpaces(SpaceUtils.getSpaceIdentityIds(currentIdentity.getRemoteId(), filter.getSpaces()));
    }
    List<NewsESSearchResult> searchResults = newsSearchConnector.search(currentIdentity, filter);
    return searchResults.stream().map(result -> {
      try {
        News news = getNewsArticleByIdAndLang(result.getId(), result.getLang());
        NewsSearchResultEntity entity = news != null ? EntityBuilder.toSearchResultEntity(result, news, getCurrentIdentity()) : null;
        if (entity != null) {
          entity.setFieldMatches(fieldMatchesOf(result, searchMatches));
        }
        return entity;
      } catch (Exception e) {
        LOG.error("Error when searching the news with id {}", result.getId(), e);
        return null;
      }
    }).filter(Objects::nonNull).toList();
  }

  /**
   * @param state publication state
   * @return true when the state is not empty and is none of {@link #POSTED},
   *         {@link #STAGED} and {@link #DRAFT}
   */
  private static boolean isUnknownPublicationState(String state) {
    return StringUtils.isNotEmpty(state)
        && !POSTED.equals(state)
        && !STAGED.equals(state)
        && !DRAFT.equals(state);
  }

  /**
   * Refuses a publication state that is unknown, unless it is the one already
   * stored (an unchanged state sent back by a client)
   *
   * @param state publication state about to be stored
   * @param storedState publication state currently stored, if any
   * @throws InvalidPublicationStateException when the state is unknown and
   *           differs from the stored one
   */
  private static void checkPublicationState(String state, String storedState) {
    if (isUnknownPublicationState(state) && !state.equals(storedState)) {
      throw new InvalidPublicationStateException();
    }
  }

  /**
   * Asks the news search contributors, once, for the articles matching the
   * searched text in their own data, and adds the ids they found to the
   * filter, so that the query returns those of them the viewer may see.
   * Nothing is asked when the search does not ask for field matches, has no
   * searched text, or when no contributor service is deployed.
   *
   * The contributors are asked for the page's end ({@code offset + limit},
   * summed as a long so that it cannot wrap), capped at
   * {@link SearchMatchService#MAX_CONTRIBUTED}, the most ids the service
   * keeps, and at least 1: a client-chosen offset or limit never sizes a
   * contributor's search. The contributed set therefore depends on the page
   * asked, so offset paging is not stable with form-value matches: a caller
   * grows the limit instead.
   *
   * @param currentIdentity the viewer
   * @param filter the search filters, its spaces still the social space ids;
   *          given the contributed ids
   * @return what the contributors found, {@link SearchMatches#EMPTY} when
   *         nothing was asked or found
   */
  SearchMatches collectFieldMatches(org.exoplatform.social.core.identity.model.Identity currentIdentity, NewsFilter filter) {
    if (searchMatchService == null || !filter.isFieldMatches() || StringUtils.isBlank(filter.getSearchText())
        || currentIdentity == null) {
      return SearchMatches.EMPTY;
    }
    org.exoplatform.services.security.Identity viewer = userAcl.getUserIdentity(currentIdentity.getRemoteId());
    if (viewer == null) {
      return SearchMatches.EMPTY;
    }
    List<Long> spaceIds = filter.getSpaces() == null ? List.of()
                                                     : filter.getSpaces()
                                                             .stream()
                                                             .filter(StringUtils::isNumeric)
                                                             .map(Long::parseLong)
                                                             .toList();
    SearchMatchRequest request = new SearchMatchRequest(viewer,
                                                        filter.getSearchText().trim(),
                                                        spaceIds,
                                                        (int) Math.min(Math.max((long) filter.getOffset() + filter.getLimit(), 1),
                                                                       SearchMatchService.MAX_CONTRIBUTED),
                                                        filter.getLocale() == null ? Locale.ENGLISH : filter.getLocale());
    SearchMatches searchMatches = searchMatchService.collect(NEWS_SEARCH_CONTENT_TYPE, request, List.of());
    if (searchMatches == null || searchMatches.ids() == null || searchMatches.ids().isEmpty()) {
      return SearchMatches.EMPTY;
    }
    filter.setContributedIds(searchMatches.ids());
    return searchMatches;
  }

  /**
   * What matched for a returned article, when its index document is the one a
   * contributed id names: a translation found by its text gets nothing.
   *
   * @param result the returned article's document
   * @param searchMatches what the contributors found
   * @return the match line, or null
   */
  static SearchFieldMatches fieldMatchesOf(NewsESSearchResult result, SearchMatches searchMatches) {
    if (result == null || result.getDocumentId() == null || searchMatches == null || searchMatches.matches() == null) {
      return null;
    }
    return searchMatches.matches().get(result.getDocumentId());
  }

  /**
   * Checks if the user can view the News
   *
   * @param news {@link News} to check
   * @param authenticatedUser authenticated username
   * @return true if user has access to news, else false
   */
  public boolean canViewNews(News news, String authenticatedUser) {
    try {
      String spaceId = news.getSpaceId();
      Space space = spaceId == null ? null : spaceService.getSpaceById(spaceId);
      if (space == null) {
        LOG.warn("Can't find space with id {} when checking access on news with id {}", spaceId, news.getId());
        return false;
      } else if (spaceService.isSuperManager(space, authenticatedUser)) {
        return true;
      }
      if (isUnknownPublicationState(news.getPublicationState()) || DRAFT.equals(news.getPublicationState())) {
        // Fail closed: only those who can edit the article see a draft or an
        // article whose state is none of the known ones
        return canEditNews(news, authenticatedUser);
      }
      if (StringUtils.isEmpty(news.getPublicationState())
          && !(spaceService.canViewSpace(space, authenticatedUser) || canViewSharedInSpaces(news, authenticatedUser))) {
        // A missing state is treated as an unpublished posted article
        return false;
      }
      if (!news.isPublished() && StringUtils.equals(news.getPublicationState(), POSTED)
          && !(spaceService.canViewSpace(space, authenticatedUser) || canViewSharedInSpaces(news, authenticatedUser))) {
        return false;
      }
      if (news.isPublished() && StringUtils.equals(news.getPublicationState(), POSTED)
          && NewsUtils.SPACE_NEWS_AUDIENCE.equals(news.getAudience())
          && !(spaceService.canViewSpace(space, authenticatedUser) || canViewSharedInSpaces(news, authenticatedUser))) {
        return false;
      }
      if (StringUtils.equals(news.getPublicationState(), STAGED)
          && !canScheduleNews(spaceId, NewsUtils.getUserIdentity(authenticatedUser), news)) {
        return false;
      }
    } catch (Exception e) {
      LOG.warn("Error retrieving access permission for user {} on news with id {}", authenticatedUser, news.getId());
      return false;
    }
    return true;
  }

  /**
   * Checks if the user can schedule publishing a News
   *
   * @param spaceId target space id
   * @param currentIdentity current user identity id
   * @param article target article
   * @return boolean : true if the user can schedule publishing a News
   */
  public boolean canScheduleNews(String spaceId, Identity currentIdentity, News article) {
    return canEditNews(article, currentIdentity.getUserId()) || NewsUtils.canPublishNews(spaceId, currentIdentity);
  }

  /**
   * Checks if the user can schedule publishing a News
   * 
   * @param articleId external article to be scheduled identifier
   * @param currentIdentity current user identity
   * @return boolean : true if the user can schedule publishing a News
   */
  public boolean canScheduleExternalPageAsNews(String articleId, Identity currentIdentity) {
    try {
      Page pageToBeScheduled = noteService.getNoteById(articleId, currentIdentity);
      return pageToBeScheduled != null && pageToBeScheduled.isCanManage();
    } catch (Exception exception) {
      return false;
    }
  }

  /**
   * Shares a news item into a dedicated space
   *
   * @param news {@link News} to share
   * @param space {@link Space} to share with, the news
   * @param userIdentity {@link Identity} of user making the modification
   * @param sharedActivityId newly generated activity identifier
   * @throws Exception when user doesn't have access to {@link News}
   */
  public void shareNews(News news,
                        Space space,
                        org.exoplatform.social.core.identity.model.Identity userIdentity,
                        String sharedActivityId) throws Exception {

    if (!canViewNews(news, userIdentity.getRemoteId())) {
      throw new IllegalAccessException("User with id " + userIdentity.getRemoteId() + "doesn't have access to news");
    }
    if (sharedActivityId != null) {
      // update article metadata activities
      NewsPageObject newsPageObject = new NewsPageObject(NEWS_METADATA_PAGE_OBJECT_TYPE,
                                                         news.getId(),
                                                         null,
                                                         Long.parseLong(news.getSpaceId()));
      MetadataItem metadataItem = metadataService.getMetadataItemsByMetadataAndObject(NEWS_METADATA_KEY, newsPageObject)
                                                 .stream()
                                                 .findFirst()
                                                 .orElse(null);
      if (metadataItem == null) {
        throw new ObjectNotFoundException("News metadata object with id " + news.getId() + " wasn't found");
      }

      Map<String, String> properties = metadataItem.getProperties();
      if (properties == null) {
        properties = new HashMap<>();
      }
      if (properties.containsKey(NEWS_ACTIVITIES)) {
        String newsActivities = properties.get(NEWS_ACTIVITIES);
        newsActivities = newsActivities.concat(";").concat(space.getId()).concat(":").concat(sharedActivityId);
        properties.put(NEWS_ACTIVITIES, newsActivities);
      } else {
        properties.put(NEWS_ACTIVITIES, space.getId().concat(":").concat(sharedActivityId));
      }

      metadataItem.setProperties(properties);
      metadataService.updateMetadataItem(metadataItem, Long.parseLong(userIdentity.getId()), false);
      // Update content permissions
      updateArticlePermissions(List.of(space), news, userIdentity.getRemoteId());
      NewsUtils.broadcastEvent(NewsUtils.SHARE_NEWS, userIdentity.getRemoteId(), news);
    }

  }

  /**
   * Deletes an article version by its given id and lang
   *
   * @param articleId article id
   * @param lang article version language
   */
  @SneakyThrows
  public void deleteVersionsByArticleIdAndLang(String articleId, String lang) {
    News article = getNewsArticleByIdAndLang(articleId, lang);
    noteService.deleteVersionsByNoteIdAndLang(Long.parseLong(articleId), lang);
    NewsUtils.broadcastEvent(NewsUtils.REMOVE_ARTICLE_TRANSLATION, article.getAuthor(), article);
    String newsTranslationId = articleId.concat("-").concat(lang);
    indexingService.unindex(NewsIndexingServiceConnector.TYPE, newsTranslationId);
    // A translation's favorites are keyed on <page id>-<lang>: a translation
    // added again later in the same language must not get them back
    metadataService.deleteMetadataItemsByObject(new MetadataObject(NewsUtils.NEWS_METADATA_OBJECT_TYPE, newsTranslationId));
  }

  /**
   * Creates the draft of a new article.
   *
   * @param draftArticle {@link News} news draft article to be created
   * @param pageOwnerId the group id of the space's wiki
   * @param draftArticleCreator the username of its creator
   * @param creationDate its creation date
   * @return the created draft news article
   * @throws Exception when error occurs
   */
  public News createDraftArticleForNewPage(News draftArticle,
                                           String pageOwnerId,
                                           String draftArticleCreator,
                                           long creationDate) throws Exception {
    return createDraftArticleForNewPage(draftArticle, pageOwnerId, draftArticleCreator, creationDate, null);
  }

  /**
   * Creates the draft of a new article, its {@code newsDraftPage} item naming
   * the article page it was created from when there is one.
   *
   * @param draftArticle {@link News} news draft article to be created
   * @param pageOwnerId the group id of the space's wiki
   * @param draftArticleCreator the username of its creator
   * @param creationDate its creation date
   * @param originChain the {@link #ORIGIN_CHAIN} of the draft, starting with
   *          the article page it replaces; null for none
   * @return the created draft news article
   * @throws Exception when error occurs
   */
  News createDraftArticleForNewPage(News draftArticle,
                                    String pageOwnerId,
                                    String draftArticleCreator,
                                    long creationDate,
                                    String originChain) throws Exception {
    Wiki wiki = wikiService.getWikiByTypeAndOwner(WikiType.GROUP.name().toLowerCase(), pageOwnerId);
    Page newsArticlesRootNotePage = null;
    if (wiki != null) {
      newsArticlesRootNotePage = noteService.getNoteOfNoteBookByName(WikiType.GROUP.name().toLowerCase(),
                                                                     pageOwnerId,
                                                                     NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME);
      // create the news root page if the wiki exist
      if (newsArticlesRootNotePage == null) {
        newsArticlesRootNotePage = createNewsArticlesNoteRootPage(wiki);
      }
    } else {
      // create the wiki
      pageOwnerId = formatWikiOwnerToGroupId(pageOwnerId);
      wiki = wikiService.createWiki(WikiType.GROUP.name().toLowerCase(), pageOwnerId);
      // create the news root page
      newsArticlesRootNotePage = createNewsArticlesNoteRootPage(wiki);
    }
    if (newsArticlesRootNotePage != null) {
      DraftPage draftArticlePage = new DraftPage();
      draftArticlePage.setNewPage(true);
      draftArticlePage.setTargetPageId(null);
      draftArticlePage.setTitle(draftArticle.getTitle());
      draftArticlePage.setContent(draftArticle.getBody());
      draftArticlePage.setParentPageId(newsArticlesRootNotePage.getId());
      draftArticlePage.setAuthor(draftArticle.getAuthor());
      draftArticlePage.setProperties(draftArticle.getProperties());
      draftArticlePage.setAttachmentObjectType(WikiDraftPageAttachmentPlugin.OBJECT_TYPE);
      draftArticlePage =
                       noteService.createDraftForNewPage(draftArticlePage,
                                                         creationDate,
                                                         Long.parseLong(identityManager.getOrCreateUserIdentity(draftArticleCreator)
                                                                                       .getId()));

      draftArticle.setProperties(draftArticlePage.getProperties());
      draftArticle.setIllustrationURL(NewsUtils.buildIllustrationUrl(draftArticle.getProperties(), draftArticlePage.getLang()));
      draftArticle.setId(draftArticlePage.getId());
      draftArticle.setOwner(draftArticlePage.getOwner());
      draftArticle.setCreationDate(draftArticlePage.getCreatedDate());
      draftArticle.setUpdateDate(draftArticlePage.getUpdatedDate());
      draftArticle.setBody(draftArticlePage.getContent());
      Space draftArticleSpace = spaceService.getSpaceByGroupId(pageOwnerId);
      draftArticle.setSpaceId(draftArticleSpace.getId());
      NewsDraftObject draftArticleMetaDataObject = new NewsDraftObject(NEWS_METADATA_DRAFT_OBJECT_TYPE,
                                                                       draftArticlePage.getId(),
                                                                       null,
                                                                       Long.parseLong(draftArticleSpace.getId()));
      String draftArticleMetadataItemCreatorIdentityId = identityManager.getOrCreateUserIdentity(draftArticleCreator).getId();
      Map<String, String> draftArticleMetadataItemProperties = new HashMap<>();
      draftArticleMetadataItemProperties.put(NEWS_PUBLICATION_STATE, DRAFT);
      draftArticle.setPublicationState(DRAFT);
      if (originChain != null) {
        draftArticleMetadataItemProperties.put(ORIGIN_CHAIN, originChain);
      }
      metadataService.createMetadataItem(draftArticleMetaDataObject,
                                         NEWS_METADATA_KEY,
                                         draftArticleMetadataItemProperties,
                                         Long.parseLong(draftArticleMetadataItemCreatorIdentityId),
                                         false);
      // Update content permissions
      updateArticlePermissions(List.of(draftArticleSpace), draftArticle, draftArticleCreator, true);
      return draftArticle;
    }
    return null;
  }

  /**
   * Create an article from exiting page
   *
   * @param article article object
   * @param creator article creator
   * @return {@link News}
   * @throws Exception
   */
  public News createArticleFromExistingPage(News article, String creator) throws Exception {
    Page articlePage = noteService.getNoteById(article.getId());
    Space space = spaceService.getSpaceById(article.getSpaceId());
    if (articlePage != null && space != null) {
      PageVersion pageVersion = noteService.getPublishedVersionByPageIdAndLang(Long.parseLong(articlePage.getId()), null);
      article.setAuthor(pageVersion != null ? pageVersion.getAuthor() : articlePage.getAuthor());
      article.setIllustrationURL(NewsUtils.buildIllustrationUrl(articlePage.getProperties(), articlePage.getLang()));
      buildNewArticleProperties(article, articlePage, creator, space.getId(), pageVersion.getId(), true, null);
    }
    return article;
  }

  /**
   * Posts an existing space note in its space activity stream as a news
   * article, following the business rules of the Notes publication drawer. A
   * note that is already an article is not built twice: a scheduled article is
   * posted now, and an article posted without being displayed in the stream is
   * displayed there.
   *
   * @param note the note to post
   * @param currentIdentity identity of the user posting the note
   * @return the article displayed in the stream, with its activity identifier,
   *         or null when the note doesn't belong to a space
   * @throws IllegalAccessException when the user can't create a news in the
   *           space of the note
   * @throws Exception when the article can't be posted
   */
  public News postNoteArticle(Page note, Identity currentIdentity) throws Exception {
    if (note == null || !PortalConfig.GROUP_TYPE.equals(note.getWikiType())) {
      return null;
    }
    Space space = spaceService.getSpaceByGroupId(note.getWikiOwner());
    if (space == null) {
      return null;
    }
    String poster = currentIdentity.getUserId();
    if (!canCreateNews(space, currentIdentity)) {
      throw new IllegalAccessException("User " + poster + " not authorized to post the note " + note.getId() + " as a news");
    }
    NewsPageObject newsPageObject = new NewsPageObject(NEWS_METADATA_PAGE_OBJECT_TYPE, note.getId(), null, space.getSpaceId());
    News article;
    if (metadataService.getMetadataItemsByMetadataAndObject(NEWS_METADATA_KEY, newsPageObject).isEmpty()) {
      article = new News();
      article.setId(note.getId());
      article.setSpaceId(space.getId());
      article.setTitle(note.getTitle());
      article.setBody(note.getContent());
      article.setProperties(note.getProperties());
      article.setPublicationState(POSTED);
      article.setActivityPosted(true);
      article.setFromExternalPage(true);
      article = postNews(article, poster);
    } else {
      article = getNewsArticleById(note.getId());
      if (article == null) {
        throw new IllegalStateException("The news article of the note '%s' can't be retrieved".formatted(note.getId()));
      }
      if (STAGED.equals(article.getPublicationState())) {
        article = postNews(article, poster);
      }
      if (!article.isActivityPosted()) {
        article.setActivityPosted(true);
        article = updateNews(article,
                             poster,
                             true,
                             article.isPublished(),
                             ARTICLE.name().toLowerCase(),
                             POSTING_AND_PUBLISHING.name());
      }
    }
    String activityId = getNewsActivityId(note.getId());
    if (activityId == null) {
      throw new IllegalStateException("The note '%s' was posted as a news article without an activity".formatted(note.getId()));
    }
    article.setActivityId(activityId);
    return article;
  }

  /**
   * Creates the page of a new article, then deletes the draft of a new article
   * it was written in, when there is one. In that case the page's
   * {@code newsPage} item's {@link #ORIGIN_CHAIN} starts with the draft, and
   * {@link NewsUtils#ARTICLE_ID_CHANGED} is broadcast once the draft is
   * deleted: a value write still in flight then either commits before the
   * move, or finds its object gone. An article created with no draft, as the MCP
   * {@code create_news} tool does, broadcasts nothing.
   *
   * @param newsArticle {@link News} news article to be created, its id the
   *          draft's when it was written in one
   * @param newsArticleCreator the username of its creator
   * @return the created news article
   * @throws Exception when error occurs
   */
  public News createNewsArticlePage(News newsArticle, String newsArticleCreator) throws Exception {
    // get the news draft article from the news model before setting the news
    // article id to the news model
    String draftNewsId = newsArticle.getId();

    Identity poster = NewsUtils.getUserIdentity(newsArticleCreator);
    News originDraft = getNewArticleDraft(draftNewsId, poster, newsArticle.getSpaceId());
    Space space = spaceService.getSpaceById(newsArticle.getSpaceId());
    String pageOwnerId = space.getGroupId();

    Wiki wiki = wikiService.getWikiByTypeAndOwner(WikiType.GROUP.name().toLowerCase(), pageOwnerId);
    Page newsArticlesRootNotePage = null;
    if (wiki != null) {
      newsArticlesRootNotePage = noteService.getNoteOfNoteBookByName(WikiType.GROUP.name().toLowerCase(),
                                                                     pageOwnerId,
                                                                     NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME);
      // create the news root page if the wiki exist
      if (newsArticlesRootNotePage == null) {
        newsArticlesRootNotePage = createNewsArticlesNoteRootPage(wiki);
      }
    } else {
      // create the wiki
      pageOwnerId = formatWikiOwnerToGroupId(pageOwnerId);
      wiki = wikiService.createWiki(WikiType.GROUP.name().toLowerCase(), pageOwnerId);
      // create the news root page
      newsArticlesRootNotePage = createNewsArticlesNoteRootPage(wiki);
    }

    if (newsArticlesRootNotePage != null) {
      Page newsArticlePage = new Page();
      newsArticlePage.setAttachmentObjectType(NewsPageAttachmentPlugin.OBJECT_TYPE);
      newsArticlePage.setName(newsArticle.getName());
      newsArticlePage.setTitle(newsArticle.getTitle());
      newsArticlePage.setContent(newsArticle.getBody());
      newsArticlePage.setParentPageId(newsArticlesRootNotePage.getId());
      newsArticlePage.setAuthor(newsArticle.getAuthor());
      newsArticlePage.setLang(null);
      newsArticlePage.setProperties(newsArticle.getProperties());
      if (newsArticlePage.getProperties() == null) {
        newsArticlePage.setProperties(new NotePageProperties(Long.parseLong(draftNewsId), null, null, false, false, true));
      }
      newsArticlePage = noteService.createNote(wiki, newsArticlesRootNotePage.getName(), newsArticlePage, poster, false);
      if (newsArticlePage != null) {
        PageVersion pageVersion = noteService.getPublishedVersionByPageIdAndLang(Long.parseLong(newsArticlePage.getId()), null);
        // set properties
        newsArticle.setId(newsArticlePage.getId());
        newsArticle.setBody(pageVersion.getContent());
        newsArticle.setLang(newsArticlePage.getLang());
        newsArticle.setCreationDate(pageVersion.getCreatedDate());
        newsArticle.setProperties(newsArticlePage.getProperties());
        newsArticle.setLatestVersionId(pageVersion.getId());
        newsArticle.setIllustrationURL(NewsUtils.buildIllustrationUrl(newsArticlePage.getProperties(), newsArticle.getLang()));

        buildNewArticleProperties(newsArticle,
                                  newsArticlePage,
                                  newsArticleCreator,
                                  space.getId(),
                                  pageVersion.getId(),
                                  false,
                                  originDraft == null ? null
                                                      : extendOriginChain(new ArticleRef(originDraft.getId(), true),
                                                                          readOriginChain(NEWS_METADATA_DRAFT_OBJECT_TYPE,
                                                                                          originDraft.getId(),
                                                                                          space.getId())));
        // delete the draft, only when it is a draft of the space the article
        // is posted in that the poster may delete
        deleteDraftOfPostedArticle(draftNewsId, space.getId(), poster.getUserId());
        if (originDraft != null) {
          NewsUtils.broadcastEvent(NewsUtils.ARTICLE_ID_CHANGED,
                                   newsArticleCreator,
                                   new ArticleIdChange(originDraft.getId(), true, newsArticlePage.getId(), false, space.getId()));
        }
        return newsArticle;
      }
    }
    return null;
  }

  /**
   * @param draftArticle {@link News} news draft article to be created
   * @param updater
   * @param targetArticlePage
   * @param creationDate
   * @param space
   * @return the created news draft for an existing news article
   */
  @SneakyThrows
  public News createDraftForExistingPage(News draftArticle,
                                         String updater,
                                         Page targetArticlePage,
                                         long creationDate,
                                         Space space) {
    DraftPage draftArticlePage = new DraftPage();
    draftArticlePage.setAttachmentObjectType(NewsPageAttachmentPlugin.OBJECT_TYPE);
    draftArticlePage.setNewPage(false);
    draftArticlePage.setTargetPageId(targetArticlePage.getId());
    draftArticlePage.setTitle(draftArticle.getTitle());
    draftArticlePage.setContent(draftArticle.getBody());
    draftArticlePage.setParentPageId(targetArticlePage.getParentPageId());
    draftArticlePage.setAuthor(draftArticle.getAuthor());
    draftArticlePage.setLang(draftArticle.getLang());
    draftArticlePage.setProperties(draftArticle.getProperties());

    draftArticlePage = noteService.createDraftForExistPage(draftArticlePage, targetArticlePage, null, creationDate, updater);

    draftArticle.setDraftUpdateDate(draftArticlePage.getCreatedDate());
    draftArticle.setDraftUpdater(draftArticlePage.getAuthor());
    draftArticle.setTargetPageId(draftArticlePage.getTargetPageId());
    draftArticle.setProperties(draftArticlePage.getProperties());
    draftArticle.setId(draftArticlePage.getId());
    draftArticle.setBody(draftArticlePage.getContent());
    NewsLatestDraftObject latestDraftObject = new NewsLatestDraftObject(NEWS_METADATA_LATEST_DRAFT_OBJECT_TYPE,
                                                                        draftArticlePage.getId(),
                                                                        targetArticlePage.getId(),
                                                                        Long.parseLong(draftArticle.getSpaceId()));

    Map<String, String> draftArticleMetadataItemProperties = new HashMap<>();
    draftArticleMetadataItemProperties.put(NEWS_PUBLICATION_STATE, DRAFT);
    draftArticleMetadataItemProperties.put(NEWS_ACTIVITY_POSTED, String.valueOf(draftArticle.isActivityPosted()));
    draftArticleMetadataItemProperties.put(PUBLISHED, String.valueOf(draftArticle.isPublished()));

    setScheduleProperties(draftArticle, draftArticleMetadataItemProperties);
    String draftArticleMetadataItemCreatorIdentityId = identityManager.getOrCreateUserIdentity(updater).getId();
    metadataService.createMetadataItem(latestDraftObject,
                                       NEWS_METADATA_KEY,
                                       draftArticleMetadataItemProperties,
                                       Long.parseLong(draftArticleMetadataItemCreatorIdentityId),
                                       false);

    // Update content permissions
    updateArticlePermissions(List.of(space), draftArticle, updater);
    return draftArticle;
  }

  /**
   * @param news {@link News} news article to be deleted
   * @param articleCreator
   */
  public void deleteArticle(News news, String articleCreator) {
    Page articlePage = noteService.getNoteById(news.getId());

    if (articlePage != null) {
      if (!articlePage.isDeleted()) {
        deleteAllDrafts(articlePage, articleCreator);
        if (noteService.deleteNote(articlePage.getWikiType(), articlePage.getWikiOwner(), articlePage.getName())) {
          updateDeletedArticleMetadata(news, articleCreator);
        }
      } else {
        // If the article is already deleted,
        // case of external publish, still update metadata
        updateDeletedArticleMetadata(news, articleCreator);
      }
    }
  }

  /**
   * Deletes the draft a news article is posted from, as the id comes from the
   * request: it deletes it only when it belongs to the space the article is
   * posted in and the poster passes {@code canEditNews}, the draft deletion
   * endpoint's rule; any other draft is left untouched.
   */
  private void deleteDraftOfPostedArticle(String draftArticleId, String spaceId, String poster) throws Exception {
    DraftPage draftArticlePage;
    try {
      draftArticlePage = noteService.getDraftNoteById(draftArticleId, poster);
    } catch (IllegalAccessException e) {
      LOG.warn("User {} posted a news article from the draft {} that the user cannot read, the draft is kept",
               poster,
               draftArticleId);
      return;
    }
    if (draftArticlePage == null) {
      return;
    }
    Space draftArticleSpace = spaceService.getSpaceByGroupId(draftArticlePage.getWikiOwner());
    if (draftArticleSpace == null || !StringUtils.equals(draftArticleSpace.getId(), spaceId)) {
      LOG.warn("User {} posted a news article from the draft {} that does not belong to the space {}, the draft is kept",
               poster,
               draftArticleId,
               spaceId);
      return;
    }
    News draftArticle = new News();
    draftArticle.setId(draftArticlePage.getId());
    draftArticle.setSpaceId(draftArticleSpace.getId());
    draftArticle.setOwner(draftArticlePage.getOwner());
    if (!canEditNews(draftArticle, poster)) {
      LOG.warn("User {} posted a news article from the draft {} that the user is not allowed to delete, the draft is kept",
               poster,
               draftArticleId);
      return;
    }
    deleteDraftArticle(draftArticleId, poster);
  }

  /**
   * Deletes a draft article by its given id
   *
   * @param draftArticleId draft article id
   * @param draftArticleCreator creator
   * @throws Exception when error occurs
   */
  public void deleteDraftArticle(String draftArticleId, String draftArticleCreator) throws Exception {
    DraftPage draftArticlePage = noteService.getDraftNoteById(draftArticleId, draftArticleCreator);
    if (draftArticlePage != null) {
      noteService.removeDraftById(draftArticlePage.getId());
      Space draftArticleSpace = spaceService.getSpaceByGroupId(draftArticlePage.getWikiOwner());
      MetadataObject draftArticleMetaDataObject =
                                                new MetadataObject(draftArticlePage.getTargetPageId() != null ? NEWS_METADATA_LATEST_DRAFT_OBJECT_TYPE
                                                                                                              : NEWS_METADATA_DRAFT_OBJECT_TYPE,
                                                                   draftArticlePage.getId(),
                                                                   draftArticlePage.getTargetPageId(),
                                                                   Long.parseLong(draftArticleSpace.getId()));
      List<MetadataItem> draftArticleMetadataItems =
                                                   metadataService.getMetadataItemsByMetadataAndObject(NEWS_METADATA_KEY,
                                                                                                       draftArticleMetaDataObject);
      metadataService.deleteMetadataItem(draftArticleMetadataItems.getFirst().getId(), false);
    }
  }

  /**
   * Get all article available languages by its given id
   *
   * @param articleId article id
   */
  @SneakyThrows
  public List<String> getArticleLanguages(String articleId, boolean withDrafts) {
    return noteService.getPageAvailableTranslationLanguages(Long.parseLong(articleId), withDrafts);
  }

  /**
   * Get the available languages of an article for a given user: only when the
   * article exists and the user can view it. The drafts languages are
   * included only when the user can edit the article.
   *
   * @param articleId article id
   * @param withDrafts whether the drafts languages are requested
   * @param username authenticated username
   * @return the available languages
   * @throws ObjectNotFoundException when the article doesn't exist, is deleted
   *           or isn't viewable by the user
   */
  public List<String> getArticleLanguages(String articleId,
                                          boolean withDrafts,
                                          String username) throws ObjectNotFoundException {
    News article = getNewsArticleByIdAndLang(articleId, null);
    if (article == null || article.isDeleted() || !canViewNews(article, username)) {
      throw new ObjectNotFoundException("Article with id " + articleId + " wasn't found");
    }
    return getArticleLanguages(articleId, withDrafts && canEditNews(article, username));
  }

  public List<News> getNewsByIds(List<Long> ids, Identity currentUser, String lang, String expand) {
    if (CollectionUtils.isEmpty(ids)) {
      return Collections.emptyList();
    }
    return ids.stream()
              .map(id -> buildArticleWithExpand(String.valueOf(id), currentUser, lang, true, expand))
              .filter(news -> news != null && canViewNews(news, currentUser.getUserId()))
              .toList();
  }

  /**
   * Reads the draft of a new article, whoever asks: <strong>no right is
   * checked</strong>, as {@link #getNewsArticleById} checks none. Callers
   * that serve a user must check access through
   * {@code getNewsById(id, identity, editMode, "draft")}. Only a draft that
   * carries its {@code newsDraftPage} item and has no target page is
   * returned: a notes draft, or the draft of an existing article, is not the
   * draft of a new article.
   *
   * @param draftId the draft's id
   * @return the draft's id, title, author, owner, space, dates and properties,
   *         its state {@code draft}; null when the id names no draft of a new
   *         article
   */
  public News getDraftArticleById(String draftId) {
    if (!StringUtils.isNumeric(draftId)) {
      return null;
    }
    DraftPage draft = noteService.getDraftNoteById(draftId);
    if (draft == null || StringUtils.isNotBlank(draft.getTargetPageId())) {
      return null;
    }
    Space space = spaceService.getSpaceByGroupId(draft.getWikiOwner());
    if (space == null) {
      return null;
    }
    List<MetadataItem> items = metadataService.getMetadataItemsByMetadataAndObject(NEWS_METADATA_KEY,
                                                                                   new MetadataObject(NEWS_METADATA_DRAFT_OBJECT_TYPE,
                                                                                                      draftId,
                                                                                                      null,
                                                                                                      Long.parseLong(space.getId())));
    if (CollectionUtils.isEmpty(items)) {
      return null;
    }
    News article = new News();
    article.setId(draft.getId());
    article.setTitle(draft.getTitle());
    article.setAuthor(draft.getAuthor());
    article.setOwner(draft.getOwner());
    article.setSpaceId(space.getId());
    article.setCreationDate(draft.getCreatedDate());
    article.setUpdateDate(draft.getUpdatedDate());
    article.setLang(draft.getLang());
    article.setProperties(draft.getProperties());
    article.setPublicationState(DRAFT);
    return article;
  }

  /**
   * Lists a space's articles by keyset: its article pages that are not
   * deleted, then the drafts of its new articles, each ascending by numeric
   * id. A page posted from an existing note is a note, never listed; the
   * draft of an existing article is its page, never listed twice. The space's
   * article items are read in one query, never the pages' content.
   *
   * @param spaceId the space id
   * @param after the last article of the previous page, or null for the first
   *          page
   * @param limit the most articles
   * @return the articles after that one, in that order
   */
  public List<ArticleRef> getArticleRefs(String spaceId, ArticleRef after, int limit) {
    if (limit <= 0) {
      return List.of();
    }
    return readArticleRefs(spaceId).stream()
                                   .filter(article -> after == null || ARTICLE_REF_ORDER.compare(article, after) > 0)
                                   .limit(limit)
                                   .toList();
  }

  /**
   * @param spaceId the space id
   * @return the number of the space's articles {@link #getArticleRefs} lists
   */
  public int countArticles(String spaceId) {
    return readArticleRefs(spaceId).size();
  }

  /**
   * Tells, for each article of a space {@link #getArticleRefs} lists, the
   * objects it was stored under before, from the same read: its
   * {@link #ORIGIN_CHAIN}, most recent first. A gone draft or page found in a
   * chain is the past of the live article holding that chain.
   *
   * @param spaceId the space id
   * @return each live article and its past objects, in
   *         {@link #getArticleRefs}' order; an article with no past maps to an
   *         empty list
   */
  public Map<ArticleRef, List<ArticleRef>> getArticleOrigins(String spaceId) {
    Map<ArticleRef, List<ArticleRef>> origins = new LinkedHashMap<>();
    readArticleItems(spaceId).forEach((article, properties) -> origins.put(article,
                                                                           parseOriginChain(properties == null ? null
                                                                                                               : properties.get(ORIGIN_CHAIN))));
    return origins;
  }

  /**
   * Removes a property an add-on set on an article's {@code newsPage} item. A
   * key the service computes or that changes the publication
   * ({@link #COMPUTED_PAGE_PROPERTIES}) is never removed.
   *
   * @param articleId the article id
   * @param propertyKey the property to remove
   * @param updater the identity id of the updater
   */
  public void removeArticleMetadataProperty(String articleId, String propertyKey, long updater) {
    if (COMPUTED_PAGE_PROPERTIES.contains(propertyKey)) {
      return;
    }
    News article = getNewsArticleById(articleId);
    if (article == null) {
      return;
    }
    MetadataItem metadataItem = getArticlePageMetadataItem(article);
    if (metadataItem == null) {
      return;
    }
    Map<String, String> properties = metadataItem.getProperties();
    if (!properties.containsKey(propertyKey)) {
      return;
    }
    properties.remove(propertyKey);
    metadataItem.setProperties(properties);
    metadataService.updateMetadataItem(metadataItem, updater, false);
  }

  /**
   * Merges properties an add-on sets on an article's {@code newsPage} item
   * (publish-extension metadata such as {@code eventId}) over the stored
   * ones. A key the service computes ({@code COMPUTED_METADATA_KEYS}, the
   * origin included) is ignored, and a key that changes the publication
   * ({@code PUBLICATION_METADATA_KEYS}) changes only for a user who can
   * publish.
   *
   * @param articleId the article id
   * @param properties the properties to set
   * @param updater the identity id of the updater
   * @return the item's properties once merged
   * @throws ObjectNotFoundException when no article carries the id
   * @throws IllegalAccessException when the updater may not edit the article,
   *           or changes a publication key without the right to publish
   */
  public Map<String, String> updateMetadataProperties(String articleId,
                                                      Map<String, String> properties,
                                                      Long updater) throws ObjectNotFoundException, IllegalAccessException {

    News article = getNewsArticleById(articleId);
    if (article == null) {
      throw new ObjectNotFoundException("Article not found");
    }

    org.exoplatform.social.core.identity.model.Identity updaterIdentity =
                                                                       identityManager.getIdentity(String.valueOf(updater));
    if (updaterIdentity == null) {
      throw new IllegalAccessException("User " + updater + " is not authorized to update news metadata");
    }
    String updaterUserId = updaterIdentity.getRemoteId();
    if (!canEditNews(article, updaterUserId)) {
      if (!canViewNews(article, updaterUserId)) {
        throw new ObjectNotFoundException("Article not found");
      }
      throw new IllegalAccessException("User " + updater + " is not authorized to update news metadata");
    }

    MetadataItem existingItem = getArticlePageMetadataItem(article);
    Map<String, String> storedProperties = existingItem == null || existingItem.getProperties() == null ? Map.of()
                                                                                                         : existingItem.getProperties();
    // The keys the service computes are ignored, whoever the caller is
    Map<String, String> acceptedProperties = new HashMap<>(properties);
    acceptedProperties.keySet().removeAll(COMPUTED_METADATA_KEYS);
    // A publication key changes only with the right to publish
    if (acceptedProperties.entrySet()
                          .stream()
                          .anyMatch(e -> PUBLICATION_METADATA_KEYS.contains(e.getKey())
                              && !Objects.equals(e.getValue(), storedProperties.get(e.getKey())))
        && !NewsUtils.canPublishNews(article.getSpaceId(), NewsUtils.getUserIdentity(updaterUserId))) {
      throw new IllegalAccessException("User " + updater + " is not authorized to update news publication metadata");
    }

    if (existingItem != null) {
      checkPublicationState(acceptedProperties.get(NEWS_PUBLICATION_STATE),
                            storedProperties.get(NEWS_PUBLICATION_STATE));
      Map<String, String> mergedProperties = new HashMap<>(storedProperties);
      mergedProperties.putAll(acceptedProperties);
      existingItem.setProperties(mergedProperties);
      metadataService.updateMetadataItem(existingItem, updater, false);
      updateNewsActivity(article, false, article.isActivityPosted(), false);
      article.setParameters(mergedProperties);
      NewsUtils.broadcastEvent(NewsUtils.UPDATE_NEWS, updater, article);
      return mergedProperties;
    } else {
      return acceptedProperties;
    }
  }

  private MetadataItem getArticlePageMetadataItem(News article) {
    NewsPageObject newsPageObject = new NewsPageObject(NEWS_METADATA_PAGE_OBJECT_TYPE,
                                                       article.getId(),
                                                       null,
                                                       Long.parseLong(article.getSpaceId()));

    return metadataService.getMetadataItemsByMetadataAndObject(NEWS_METADATA_KEY, newsPageObject)
                          .stream()
                          .findFirst()
                          .orElse(null);
  }

  @SneakyThrows
  private void updateArticleTargets(News article, List<ArticleTarget> oldTargets, String updater) {
    Set<String> oldTargetNames = new HashSet<>(NewsUtils.toTargetNames(oldTargets));
    Set<String> newTargetNames = new HashSet<>(NewsUtils.toTargetNames(article.getTargets()));
    if (!oldTargetNames.isEmpty()) {
      newsTargetingService.deleteNewsTargets(article, oldTargetNames);
    }
    if (!newTargetNames.isEmpty()) {
      newsTargetingService.saveNewsTarget(article,
                                          !(StringUtils.equals(article.getPublicationState(), STAGED)),
                                          List.copyOf(newTargetNames),
                                          updater);
    }
  }

  public boolean canEditNews(News news, String authenticatedUser) {
    String spaceId = news.getSpaceId();
    Space space = spaceId == null ? null : spaceService.getSpaceById(spaceId);
    if (space == null) {
      return false;
    }
    Identity authenticatedUserIdentity = NewsUtils.getUserIdentity(authenticatedUser);
    if (authenticatedUserIdentity == null) {
      LOG.warn("Can't find user with id {} when checking access on news with id {}", authenticatedUser, news.getId());
      return false;
    }
    return (spaceService.canRedactOnSpace(space, authenticatedUserIdentity)
        && (news.isReferred() || news.isFromExternalPage() || isArticleOwner(news, authenticatedUser)))
        || spaceService.isManager(space, authenticatedUser) || spaceService.isSuperManager(space, authenticatedUser)
        || spaceService.isRedactor(space, authenticatedUser) || spaceService.canPublishOnSpace(space, authenticatedUser);
  }

  private boolean canReferToNote(News article, org.exoplatform.services.security.Identity currentIdentity) {
    return currentIdentity != null && canReferToNote(article, currentIdentity, canEditNews(article, currentIdentity.getUserId()));
  }

  private boolean canReferToNote(News article, org.exoplatform.services.security.Identity currentIdentity, boolean canEdit) {
    if (currentIdentity == null || article.isFromExternalPage()) {
      return false;
    }
    if (canEdit) {
      return true;
    }
    Space space = article.getSpaceId() == null ? null : spaceService.getSpaceById(article.getSpaceId());
    return space != null && spaceService.canPublishOnSpace(space, currentIdentity.getUserId());
  }

  private void deleteAllDrafts(Page articlePage, String articleCreator) {
    boolean hasDraft = true;
    while (hasDraft) {
      try {
        DraftPage latestDraft = noteService.getLatestDraftOfPage(articlePage);

        if (latestDraft != null) {
          deleteDraftArticle(latestDraft.getId(), articleCreator);
        } else {
          hasDraft = false;
        }
      } catch (Exception e) {
        LOG.error("Error while deleting draft", e.getMessage());
        hasDraft = false;
      }
    }
  }

  private void deleteArticleVersionsMetadata(News news) {
    long pageId = Long.parseLong(news.getId());
    List<String> languages = new ArrayList<>();
    languages.add(null);
    List<String> translations = getArticleLanguages(news.getId(), false);
    if (CollectionUtils.isNotEmpty(translations)) {
      languages.addAll(translations);
    }
    languages.stream()
             .map(lang -> noteService.getPublishedVersionByPageIdAndLang(pageId, lang))
             .filter(Objects::nonNull)
             .map(pageVersion -> new NewsPageVersionObject(NEWS_METADATA_PAGE_VERSION_OBJECT_TYPE,
                                                           pageVersion.getId(),
                                                           null,
                                                           Long.parseLong(news.getSpaceId())))
             .forEach(metadataService::deleteMetadataItemsByObject);
  }

  private void unlinkArticleCategories(News news) {
    CategoryObject articleCategoryObject = new CategoryObject(NewsCategoryPlugin.OBJECT_TYPE,
                                                              news.getId(),
                                                              Long.parseLong(news.getSpaceId()));
    CategoryLinkService categoryLinkService = CommonsUtils.getService(CategoryLinkService.class);
    categoryLinkService.getLinkedIds(articleCategoryObject)
                       .forEach(categoryId -> categoryLinkService.unlink(categoryId, articleCategoryObject));
  }

  private void updateDeletedArticleMetadata(News news, String articleCreator) {
    NewsPageObject newsPageObject = new NewsPageObject(NEWS_METADATA_PAGE_OBJECT_TYPE,
                                                       news.getId(),
                                                       null,
                                                       Long.parseLong(news.getSpaceId()));

    MetadataItem metadataItem = metadataService.getMetadataItemsByMetadataAndObject(NEWS_METADATA_KEY, newsPageObject)
                                               .stream()
                                               .findFirst()
                                               .orElse(null);

    if (metadataItem != null) {
      Map<String, String> properties = metadataItem.getProperties();
      properties.put(NEWS_DELETED, String.valueOf(true));
      metadataItem.setProperties(properties);
      String currentIdentityId = identityManager.getOrCreateUserIdentity(articleCreator).getId();
      metadataService.updateMetadataItem(metadataItem, Long.parseLong(currentIdentityId), false);
    }
  }

  private void postProcessing(News news, String poster, String actingUser) throws Exception {
    postNewsActivity(news);
    sendNotification(poster, news, NotificationConstants.NOTIFICATION_CONTEXT.POST_NEWS);

    if (news.isPublished()) {
      publishNews(news, poster, actingUser);
    }
    news.setUrl(NewsUtils.buildNewsArticleUrl(news, poster));
    // Broadcast events for gamification and analytics
    NewsUtils.broadcastEvent(NewsUtils.POST_NEWS_ARTICLE, news.getId(), news);
    NewsUtils.broadcastEvent(NewsUtils.POST_NEWS, news.getAuthor(), news);
    NewsUtils.broadcastEvent(NewsUtils.CREATE_PUBLISH_CONTENT, poster, new ContentPublishEvent(null, news));
  }

  /**
   * Creates the metadata items of a new article: its page version item, and
   * its {@code newsPage} item holding the properties computed from the article.
   * The caller's {@link News#getParameters()} adds only keys outside
   * {@link #COMPUTED_PAGE_PROPERTIES}, the publication state apart, taken from
   * them when the article carries none and it is a known one.
   *
   * @param article the article created
   * @param articlePage its page
   * @param creator the username of its creator
   * @param spaceId the id of its space
   * @param versionId the id of its page version
   * @param externalPage true for an existing page posted as an article
   * @param originChain the page's {@link #ORIGIN_CHAIN}, starting with the
   *          draft of a new article it was created from; null for none
   * @throws Exception when a metadata item cannot be created
   */
  private void buildNewArticleProperties(News article,
                                         Page articlePage,
                                         String creator,
                                         String spaceId,
                                         String versionId,
                                         boolean externalPage,
                                         String originChain) throws Exception {
    NewsPageVersionObject articleVersionMetaDataObject = new NewsPageVersionObject(NEWS_METADATA_PAGE_VERSION_OBJECT_TYPE,
                                                                                   versionId,
                                                                                   null,
                                                                                   Long.parseLong(spaceId));
    org.exoplatform.social.core.identity.model.Identity creatorIdentity = identityManager.getOrCreateUserIdentity(creator);
    Map<String, String> newsArticleVersionMetadataItemProperties = new HashMap<>();
    // create the page version metadata item
    metadataService.createMetadataItem(articleVersionMetaDataObject,
                                       NEWS_METADATA_KEY,
                                       newsArticleVersionMetadataItemProperties,
                                       Long.parseLong(creatorIdentity.getId()),
                                       false);

    // create metadata item page
    NewsPageObject newsPageObject = new NewsPageObject(NEWS_METADATA_PAGE_OBJECT_TYPE,
                                                       articlePage.getId(),
                                                       null,
                                                       Long.parseLong(spaceId));
    Map<String, String> newsPageProperties = new HashMap<>();
    if (StringUtils.isNotEmpty(article.getAudience())) {
      newsPageProperties.put(NEWS_AUDIENCE, article.getAudience());
    }
    setScheduleProperties(article, newsPageProperties);

    newsPageProperties.put(EXTERNAL_PAGE, String.valueOf(externalPage));
    newsPageProperties.put(NEWS_ACTIVITY_POSTED, String.valueOf(article.isActivityPosted()));
    if (article.getSchedulePostDate() != null && CollectionUtils.isNotEmpty(article.getCategories())) {
      String categories = article.getCategories().stream().map(String::valueOf).collect(Collectors.joining(";"));
      newsPageProperties.put(NEWS_ACTIVITY_CATEGORIES, categories);
    }
    newsPageProperties.put(PUBLISHED, String.valueOf(article.isPublished()));
    newsPageProperties.put(NEWS_DELETED, String.valueOf(articlePage.isDeleted()));
    newsPageProperties.put(PUBLISHER, creatorIdentity.getProfile().getFullName());

    if (MapUtils.isNotEmpty(article.getParameters())) {
      // The caller's parameters add their own keys; the keys computed above
      // are never replaced by them
      article.getParameters()
             .entrySet()
             .stream()
             .filter(parameter -> !COMPUTED_PAGE_PROPERTIES.contains(parameter.getKey()))
             .forEach(parameter -> newsPageProperties.put(parameter.getKey(), parameter.getValue()));
    }
    // The article publication state is the stored one; when the article
    // carries none, a known state of its parameters is kept, and an unknown
    // state is never stored
    String parametersState = MapUtils.isEmpty(article.getParameters()) ? null
                                                                       : article.getParameters().get(NEWS_PUBLICATION_STATE);
    if (StringUtils.isNotEmpty(article.getPublicationState())) {
      newsPageProperties.put(NEWS_PUBLICATION_STATE, article.getPublicationState());
    } else if (StringUtils.isNotEmpty(parametersState) && !isUnknownPublicationState(parametersState)) {
      newsPageProperties.put(NEWS_PUBLICATION_STATE, parametersState);
    }
    // An article with no state of its own or from its parameters stores
    // posted, or staged when scheduled
    if (StringUtils.isEmpty(newsPageProperties.get(NEWS_PUBLICATION_STATE))) {
      newsPageProperties.put(NEWS_PUBLICATION_STATE, article.getSchedulePostDate() != null ? STAGED : POSTED);
    }
    article.setPublicationState(newsPageProperties.get(NEWS_PUBLICATION_STATE));
    if (originChain != null) {
      newsPageProperties.put(ORIGIN_CHAIN, originChain);
    }
    // A brand-new article page is indexed into the notes index immediately
    // by PageIndexingListener.postAddPage - without this, it stays
    // duplicated (once as news, once as notes) until the article's first
    // update, since that's the only other place this cleanup runs.
    referOrDeReferArticlePage(article, articlePage, newsPageProperties);

    metadataService.createMetadataItem(newsPageObject,
                                       NEWS_METADATA_KEY,
                                       newsPageProperties,
                                       Long.parseLong(creatorIdentity.getId()),
                                       false);
  }

  /**
   * A creation request that carries a schedule date does not create an
   * article: it acts on the article its id names, turning a scheduled article
   * back into a draft or posting it now. It is allowed only on a scheduled
   * (staged) article of the request's own space that the user can schedule. An
   * id naming no article, an article that is not scheduled, an article of
   * another space and an article the user cannot schedule are refused alike, so
   * that the answer does not tell them apart.
   *
   * @param news creation request
   * @param currentIdentity identity of the user creating the news
   * @return the stored article the request names, or null when the request
   *         carries no schedule date
   * @throws IllegalAccessException when the request names no scheduled article
   *           that the user can schedule in the request's space
   */
  private News getArticleNamedByScheduleRequest(News news, Identity currentIdentity) throws IllegalAccessException {
    if (news.getSchedulePostDate() == null) {
      return null;
    }
    News storedArticle = getNewsArticleById(news.getId());
    if (storedArticle == null
        || !STAGED.equals(storedArticle.getPublicationState())
        || !StringUtils.equals(storedArticle.getSpaceId(), news.getSpaceId())
        || !canScheduleNews(storedArticle.getSpaceId(), currentIdentity, storedArticle)) {
      throw new IllegalAccessException("User " + currentIdentity.getUserId() + " is not authorized to schedule the news "
          + news.getId());
    }
    return storedArticle;
  }

  /**
   * Gives the stored article the publication settings a post-now request
   * carries: whether the article is published and posted in the stream, its
   * audience, its targets and its categories. Every other field of the request
   * is ignored.
   *
   * @param storedArticle the stored article the request names
   * @param request creation request
   * @return the stored article, with the publication settings of the request
   */
  private News withRequestPublicationSettings(News storedArticle, News request) {
    storedArticle.setPublished(request.isPublished());
    storedArticle.setActivityPosted(request.isActivityPosted());
    storedArticle.setAudience(request.getAudience());
    storedArticle.setTargets(request.getTargets());
    storedArticle.setCategories(request.getCategories());
    return storedArticle;
  }

  /**
   * An article created by someone who can create but not publish gets the
   * audience of its spaces, whatever the request says (an empty one included),
   * and is never published. Only a publisher chooses the audience and the
   * publication. It is applied where a user's request creates an
   * article, never in the builders, which the data upgrade also uses to
   * migrate articles unchanged.
   */
  private void restrictNewArticleAudience(News article, String creator) {
    if (!NewsUtils.canPublishNews(article.getSpaceId(), NewsUtils.getUserIdentity(creator))) {
      article.setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
      article.setPublished(false);
    }
  }

  /**
   * The draft an article is posted from, as its origin: only the draft of a
   * new article of the same space, which the poster may edit; any other id
   * names no origin.
   *
   * @param draftId an id as a caller gave it for the article's draft, or null
   * @param creator the poster
   * @param spaceId the space of the article posted
   * @return the draft, or null when the id names no such draft
   */
  private News getNewArticleDraft(String draftId, Identity creator, String spaceId) {
    if (creator == null || spaceId == null) {
      return null;
    }
    News draft = getDraftArticleById(draftId);
    return draft != null && spaceId.equals(draft.getSpaceId()) && canEditNews(draft, creator.getUserId()) ? draft : null;
  }

  /**
   * @param spaceId the space id
   * @return the space's articles in {@link #ARTICLE_REF_ORDER}, as
   *         {@link #readArticleItems} reads them
   */
  private List<ArticleRef> readArticleRefs(String spaceId) {
    return List.copyOf(readArticleItems(spaceId).keySet());
  }

  /**
   * Reads a space's articles in {@link #ARTICLE_REF_ORDER}, from its
   * {@code newsPage} and {@code newsDraftPage} items in one query: a page
   * whose item says it is deleted (an unscheduled article) or an external page
   * (a note posted as an article) is left out, and an id is kept once.
   *
   * @param spaceId the space id
   * @return each of the space's articles with its item's properties; none for
   *         an id that is not a number
   */
  private SortedMap<ArticleRef, Map<String, String>> readArticleItems(String spaceId) {
    SortedMap<ArticleRef, Map<String, String>> articles = new TreeMap<>(ARTICLE_REF_ORDER);
    if (!StringUtils.isNumeric(spaceId)) {
      return articles;
    }
    MetadataFilter metadataFilter = new MetadataFilter();
    metadataFilter.setMetadataName(NEWS_METADATA_NAME);
    metadataFilter.setMetadataTypeName(NEWS_METADATA_TYPE.getName());
    metadataFilter.setMetadataObjectTypes(List.of(NEWS_METADATA_PAGE_OBJECT_TYPE, NEWS_METADATA_DRAFT_OBJECT_TYPE));
    metadataFilter.setMetadataSpaceIds(List.of(Long.parseLong(spaceId)));
    // No limit: a single query, since the filter's order is not stable
    // enough for offset paging (creation date, then the metadata's own id)
    List<MetadataItem> items = metadataService.getMetadataItemsByFilter(metadataFilter, 0, 0);
    for (MetadataItem item : items) {
      if (item == null || !StringUtils.isNumeric(item.getObjectId())) {
        continue;
      }
      if (NEWS_METADATA_DRAFT_OBJECT_TYPE.equals(item.getObjectType())) {
        articles.putIfAbsent(new ArticleRef(item.getObjectId(), true), item.getProperties());
      } else if (NEWS_METADATA_PAGE_OBJECT_TYPE.equals(item.getObjectType()) && isListedArticlePage(item.getProperties())) {
        articles.putIfAbsent(new ArticleRef(item.getObjectId(), false), item.getProperties());
      }
    }
    return articles;
  }

  /**
   * @param properties the properties of an article page's {@code newsPage}
   *          item
   * @return false when the page is deleted or is an external page
   */
  private static boolean isListedArticlePage(Map<String, String> properties) {
    return properties == null
        || !(Boolean.parseBoolean(properties.get(NEWS_DELETED)) || Boolean.parseBoolean(properties.get(EXTERNAL_PAGE)));
  }

  /**
   * @param article an article being unscheduled
   * @param space the space it is unscheduled in
   * @param username its unscheduler
   * @return true when the article is staged, of that space, and the user may
   *         schedule it: only then is it the origin of the new draft
   */
  private boolean isOwnStagedArticle(News article, Space space, String username) {
    Identity identity = username == null ? null : NewsUtils.getUserIdentity(username);
    return identity != null && space != null && space.getId().equals(article.getSpaceId())
        && STAGED.equals(article.getPublicationState()) && canScheduleNews(space.getId(), identity, article);
  }

  /**
   * Reads the {@link #ORIGIN_CHAIN} of an article object from its own metadata
   * item, never from a caller's {@link News#getParameters()}.
   *
   * @param objectType {@code newsPage} or {@code newsDraftPage}
   * @param objectId the page's or the draft's id
   * @param spaceId the article's space id
   * @return the stored chain, null when the object's item carries none
   */
  private String readOriginChain(String objectType, String objectId, String spaceId) {
    List<MetadataItem> items = metadataService.getMetadataItemsByMetadataAndObject(NEWS_METADATA_KEY,
                                                                                   new MetadataObject(objectType,
                                                                                                      objectId,
                                                                                                      null,
                                                                                                      Long.parseLong(spaceId)));
    return CollectionUtils.isEmpty(items) || items.getFirst() == null || items.getFirst().getProperties() == null ? null
                                                                                                                  : items.getFirst()
                                                                                                                         .getProperties()
                                                                                                                         .get(ORIGIN_CHAIN);
  }

  /**
   * @param replaced the object the article was stored under until now
   * @param replacedChain that object's own {@link #ORIGIN_CHAIN}, or null
   * @return the chain of the object replacing it: that object first, then its
   *         chain, at most {@link #ORIGIN_CHAIN_MAX} entries
   */
  static String extendOriginChain(ArticleRef replaced, String replacedChain) {
    List<ArticleRef> chain = new ArrayList<>();
    chain.add(replaced);
    chain.addAll(parseOriginChain(replacedChain));
    return chain.stream()
                .limit(ORIGIN_CHAIN_MAX)
                .map(article -> (article.draft() ? "draft:" : "page:") + article.id())
                .collect(Collectors.joining(";"));
  }

  /**
   * @param originChain a stored {@link #ORIGIN_CHAIN}, or null
   * @return its entries, most recent first; an entry that is not
   *         {@code draft:<id>} or {@code page:<id>} with a numeric id is
   *         dropped
   */
  static List<ArticleRef> parseOriginChain(String originChain) {
    if (StringUtils.isBlank(originChain)) {
      return List.of();
    }
    List<ArticleRef> chain = new ArrayList<>();
    for (String entry : originChain.split(";")) {
      String id = StringUtils.substringAfter(entry, ":");
      if (StringUtils.isNumeric(id) && (entry.startsWith("draft:") || entry.startsWith("page:"))) {
        chain.add(new ArticleRef(id, entry.startsWith("draft:")));
      }
    }
    return chain;
  }

  private void referOrDeReferArticlePage(News article, Page articlePage, Map<String, String> properties) {
    if (article.isReferred()) {
      properties.put(PAGE_REFERRED, Boolean.TRUE.toString());
      properties.put(DE_REFER_PAGE_ID, articlePage.getParentPageId());
    } else {
      properties.remove(PAGE_REFERRED);
      properties.remove(DE_REFER_PAGE_ID);
      // Articles are wiki pages, so PageIndexingListener indexes every save
      // into the notes index too - unconditionally undoing that here on
      // every non-referred update is what keeps an article from showing up
      // twice in the merged Content List (once as news, once as notes).
      indexingService.unindex(WikiPageIndexingServiceConnector.TYPE, articlePage.getId());
    }
  }

  private News updateDraftArticleForNewPage(News draftArticle, String draftArticleUpdater, Space space) throws WikiException,
                                                                                                        IllegalAccessException {
    DraftPage draftArticlePage = noteService.getDraftNoteById(draftArticle.getId(), draftArticleUpdater);
    if (draftArticlePage != null) {
      draftArticlePage.setTitle(draftArticle.getTitle());
      draftArticlePage.setContent(draftArticle.getBody());
      draftArticlePage.setProperties(draftArticle.getProperties());
      draftArticlePage.setAttachmentObjectType(WikiDraftPageAttachmentPlugin.OBJECT_TYPE);
      // created and updated date set by default during the draft creation
      DraftPage draftPage =
                          noteService.updateDraftForNewPage(draftArticlePage,
                                                            System.currentTimeMillis(),
                                                            Long.parseLong(identityManager.getOrCreateUserIdentity(draftArticleUpdater)
                                                                                          .getId()));
      draftArticle.setProperties(draftPage.getProperties());
      draftArticle.setBody(draftPage.getContent());
      draftArticle.setIllustrationURL(NewsUtils.buildIllustrationUrl(draftPage.getProperties(), draftArticle.getLang()));

      // Update content permissions
      updateArticlePermissions(List.of(space), draftArticle, draftArticleUpdater, true);
      return draftArticle;
    }
    return null;
  }

  private News buildDraftArticle(String draftArticleId, Identity currentIdentity) throws Exception {
    String currentUserId = currentIdentity == null ? null : currentIdentity.getUserId();
    DraftPage draftArticlePage = noteService.getDraftNoteById(draftArticleId, currentUserId);
    if (draftArticlePage != null) {
      News draftArticle = new News();
      draftArticle.setId(draftArticlePage.getId());
      draftArticle.setTargetPageId(draftArticlePage.getTargetPageId());
      draftArticle.setTitle(draftArticlePage.getTitle());
      draftArticle.setAuthor(draftArticlePage.getAuthor());
      draftArticle.setOwner(draftArticlePage.getOwner());
      draftArticle.setCreationDate(draftArticlePage.getCreatedDate());
      draftArticle.setUpdateDate(draftArticlePage.getUpdatedDate());
      draftArticle.setDraftUpdateDate(draftArticlePage.getUpdatedDate());
      draftArticle.setDraftUpdaterUserName(draftArticlePage.getAuthor());
      draftArticle.setLang(draftArticlePage.getLang());
      draftArticle.setProperties(draftArticlePage.getProperties());
      if (draftArticlePage.getProperties() != null && draftArticlePage.getProperties().getFeaturedImage() != null
          && draftArticlePage.getProperties().getFeaturedImage().getId() != 0) {
        draftArticle.setIllustrationURL(NewsUtils.buildIllustrationUrl(draftArticlePage.getProperties(),
                                                                       draftArticlePage.getLang()));
      }
      org.exoplatform.social.core.identity.model.Identity draftUpdaterIdentity =
                                                                               currentIdentity == null ? null
                                                                                                       : identityManager.getOrCreateUserIdentity(currentIdentity.getUserId());
      if (draftUpdaterIdentity != null && draftUpdaterIdentity.getProfile() != null) {
        draftArticle.setDraftUpdaterDisplayName(draftUpdaterIdentity.getProfile().getFullName());
      }
      processPageContent(draftArticlePage, draftArticle, draftArticle.getLang());
      draftArticle.setPublicationState(DRAFT);
      Space draftArticleSpace = spaceService.getSpaceByGroupId(draftArticlePage.getWikiOwner());
      draftArticle.setSpaceId(draftArticleSpace.getId());
      draftArticle.setSpaceAvatarUrl(draftArticleSpace.getAvatarUrl());
      draftArticle.setSpaceDisplayName(draftArticleSpace.getDisplayName());
      boolean hiddenSpace = draftArticleSpace.getVisibility().equals(Space.HIDDEN)
          && !spaceService.canViewSpace(draftArticleSpace, currentUserId);
      draftArticle.setHiddenSpace(hiddenSpace);
      boolean isSpaceMember = spaceService.canViewSpace(draftArticleSpace, currentUserId);
      draftArticle.setSpaceMember(isSpaceMember);
      if (StringUtils.isNotEmpty(draftArticleSpace.getGroupId())) {
        draftArticle.setSpaceUrl(NewsUtils.buildSpaceUrl(draftArticleSpace.getId()));
      }

      draftArticle.setUrl(NewsUtils.buildDraftUrl(draftArticlePage));
      MetadataObject draftArticleMetaDataObject;
      if (draftArticlePage.getTargetPageId() == null) {
        draftArticleMetaDataObject = new NewsDraftObject(NEWS_METADATA_DRAFT_OBJECT_TYPE,
                                                         draftArticle.getId(),
                                                         null,
                                                         Long.parseLong(draftArticleSpace.getId()));
      } else {
        draftArticleMetaDataObject = new NewsLatestDraftObject(NEWS_METADATA_LATEST_DRAFT_OBJECT_TYPE,
                                                               draftArticle.getId(),
                                                               draftArticlePage.getTargetPageId(),
                                                               Long.parseLong(draftArticleSpace.getId()));
      }
      MetadataItem draftArticleMetadataItem = metadataService
                                                             .getMetadataItemsByMetadataAndObject(NEWS_METADATA_KEY,
                                                                                                  draftArticleMetaDataObject)
                                                             .stream()
                                                             .findFirst()
                                                             .orElse(null);
      buildDraftArticleProperties(draftArticle, draftArticleMetadataItem);
      if (draftArticlePage.getTargetPageId() != null) {
        draftArticle.setPublicationDate(noteService.getNoteById(draftArticlePage.getTargetPageId()).getCreatedDate());
      }
      return draftArticle;
    }
    return null;
  }

  private void buildArticleProperties(News article, String currentUsername, MetadataItem metadataItem) {
    if (metadataItem != null && !MapUtils.isEmpty(metadataItem.getProperties())) {
      Map<String, String> properties = metadataItem.getProperties();
      if (properties.containsKey(NEWS_ACTIVITIES) && properties.get(NEWS_ACTIVITIES) != null) {
        String[] activities = properties.get(NEWS_ACTIVITIES).split(";");
        StringBuilder memberSpaceActivities = new StringBuilder();
        String newsActivityId = activities[0].split(":")[1];
        article.setActivityId(newsActivityId);
        memberSpaceActivities.append(activities[0]).append(";");
        List<String> sharedInSpacesList = new ArrayList<>();
        for (int i = 1; i < activities.length; i++) {
          String sharedInSpaceId = activities[i].split(":")[0];
          sharedInSpacesList.add(sharedInSpaceId);
          Space sharedInSpace = spaceService.getSpaceById(sharedInSpaceId);
          String activityId = activities[i].split(":")[1];
          if (sharedInSpace != null && currentUsername != null && spaceService.canViewSpace(sharedInSpace, currentUsername)
              && activityManager.isActivityExists(activityId)) {
            memberSpaceActivities.append(activities[i]).append(";");
          }
        }
        article.setActivities(memberSpaceActivities.toString());
        article.setSharedInSpacesList(sharedInSpacesList);
      }
      if (properties.containsKey(NEWS_AUDIENCE) && StringUtils.isNotEmpty(properties.get(NEWS_AUDIENCE))) {
        article.setAudience(properties.get(NEWS_AUDIENCE));
      }
      if (properties.containsKey(SCHEDULE_POST_DATE) && StringUtils.isNotEmpty(properties.get(SCHEDULE_POST_DATE))) {
        article.setSchedulePostDate(properties.get(SCHEDULE_POST_DATE));
      }
      if (properties.containsKey(UNPUBLISH_SCHEDULED_DATE) && StringUtils.isNotEmpty(properties.get(UNPUBLISH_SCHEDULED_DATE))) {
        article.setScheduleUnpublishDate(properties.get(UNPUBLISH_SCHEDULED_DATE));
      }
      if (properties.containsKey(NEWS_PUBLICATION_STATE) && StringUtils.isNotEmpty(properties.get(NEWS_PUBLICATION_STATE))) {
        article.setPublicationState(properties.get(NEWS_PUBLICATION_STATE));
      }
      if (properties.containsKey(PUBLISHED) && StringUtils.isNotEmpty(properties.get(PUBLISHED))) {
        article.setPublished(Boolean.parseBoolean(properties.get(PUBLISHED)));
      }
      if (properties.containsKey(PUBLISHER) && StringUtils.isNotEmpty(properties.get(PUBLISHER))) {
        article.setPublisher(properties.get(PUBLISHER));
      }
      if (properties.containsKey(EXTERNAL_PAGE) && StringUtils.isNotEmpty(properties.get(EXTERNAL_PAGE))) {
        article.setFromExternalPage(Boolean.parseBoolean(properties.get(EXTERNAL_PAGE)));
      }
      if (properties.containsKey(PAGE_REFERRED) && StringUtils.isNotEmpty(properties.get(PAGE_REFERRED))) {
        article.setReferred(Boolean.parseBoolean(properties.get(PAGE_REFERRED)));
      }
      if (properties.containsKey(DE_REFER_PAGE_ID) && StringUtils.isNotEmpty(properties.get(DE_REFER_PAGE_ID))) {
        article.setDeReferPageId(Long.parseLong(properties.get(DE_REFER_PAGE_ID)));
      }
      if (properties.containsKey(NEWS_VIEWS) && StringUtils.isNotEmpty(properties.get(NEWS_VIEWS))) {
        article.setViewsCount(Long.parseLong(properties.get(NEWS_VIEWS)));
      }
      if (properties.containsKey(NEWS_ACTIVITY_POSTED)) {
        article.setActivityPosted(Boolean.parseBoolean(properties.get(NEWS_ACTIVITY_POSTED)));
      } else {
        article.setActivityPosted(false);
      }
      if (properties.containsKey(NEWS_ACTIVITY_CATEGORIES) && StringUtils.isNotEmpty(properties.get(NEWS_ACTIVITY_CATEGORIES))) {
        List<Long> categories = Arrays.stream(properties.get(NEWS_ACTIVITY_CATEGORIES).split(";"))
                                      .map(Long::valueOf)
                                      .collect(Collectors.toList());
        article.setCategories(categories);
      }
      article.setParameters(properties);
    }
  }

  private void buildDraftArticleProperties(News draftArticle, MetadataItem metadataItem) {
    if (metadataItem != null) {
      Map<String, String> draftArticleMetadataItemProperties = metadataItem.getProperties();
      if (!MapUtils.isEmpty(draftArticleMetadataItemProperties)) {
        if (draftArticleMetadataItemProperties.containsKey(NEWS_ACTIVITY_POSTED)) {
          draftArticle.setActivityPosted(Boolean.parseBoolean(draftArticleMetadataItemProperties.get(NEWS_ACTIVITY_POSTED)));
        } else {
          draftArticle.setActivityPosted(false);
        }
      }
      if (metadataItem.getParentObjectId() != null) {
        NewsPageObject newsPageObject = new NewsPageObject(NEWS_METADATA_PAGE_OBJECT_TYPE,
                                                           metadataItem.getParentObjectId(),
                                                           null,
                                                           metadataItem.getSpaceId());
        MetadataItem parentMetadataItem = metadataService.getMetadataItemsByMetadataAndObject(NEWS_METADATA_KEY, newsPageObject)
                                                         .get(0);
        Map<String, String> properties = parentMetadataItem.getProperties();
        if (properties.containsKey(NEWS_ACTIVITIES) && properties.get(NEWS_ACTIVITIES) != null) {
          String[] activities = properties.get(NEWS_ACTIVITIES).split(";");
          String newsActivityId = activities[0].split(":")[1];
          draftArticle.setActivityId(newsActivityId);
        }
        if (properties.containsKey(NEWS_VIEWS) && StringUtils.isNotEmpty(properties.get(NEWS_VIEWS))) {
          draftArticle.setViewsCount(Long.parseLong(properties.get(NEWS_VIEWS)));
        }
        if (properties.containsKey(SCHEDULE_POST_DATE) && StringUtils.isNotEmpty(properties.get(SCHEDULE_POST_DATE))) {
          draftArticle.setSchedulePostDate(properties.get(SCHEDULE_POST_DATE));
        }
        if (properties.containsKey(UNPUBLISH_SCHEDULED_DATE)
            && StringUtils.isNotEmpty(properties.get(UNPUBLISH_SCHEDULED_DATE))) {
          draftArticle.setScheduleUnpublishDate(properties.get(UNPUBLISH_SCHEDULED_DATE));
        }
        if (properties.containsKey(PUBLISHED) && StringUtils.isNotEmpty(properties.get(PUBLISHED))) {
          draftArticle.setPublished(Boolean.valueOf(properties.get(PUBLISHED)));
        }
      }
    }
  }

  private List<News> getPublishedArticles(NewsFilter filter, Identity currentIdentity) throws Exception {
    MetadataFilter metadataFilter = new MetadataFilter();
    metadataFilter.setMetadataName(NEWS_METADATA_NAME);
    metadataFilter.setMetadataTypeName(NEWS_METADATA_TYPE.getName());
    metadataFilter.setMetadataObjectTypes(List.of(NEWS_METADATA_PAGE_OBJECT_TYPE));
    metadataFilter.setSortField(filter.getSortField());
    metadataFilter.setMetadataProperties(Map.of(PUBLISHED,
                                                "true",
                                                NEWS_AUDIENCE,
                                                NewsUtils.SPACE_NEWS_AUDIENCE,
                                                NEWS_DELETED,
                                                "false",
                                                NEWS_PUBLICATION_STATE,
                                                POSTED));
    metadataFilter.setMetadataSpaceIds(NewsUtils.getMyFilteredSpacesIds(currentIdentity, filter.getSpaces()));
    metadataFilter.setCombinedMetadataProperties(Map.of(PUBLISHED,
                                                        "true",
                                                        NEWS_AUDIENCE,
                                                        NewsUtils.ALL_NEWS_AUDIENCE,
                                                        NEWS_DELETED,
                                                        "false",
                                                        NEWS_PUBLICATION_STATE,
                                                        POSTED));
    return metadataService.getMetadataItemsByFilter(metadataFilter, filter.getOffset(), filter.getLimit())
                          .stream()
                          .filter(article -> matchesFilteredNewsIds(filter, article))
                          .map(article -> {
                            try {
                              return buildArticle(article.getObjectId(), currentIdentity, filter.getLang(), true);
                            } catch (Exception e) {
                              LOG.error("Error while building published news article", e);
                              return null;
                            }
                          })
                          .filter(Objects::nonNull)
                          .toList();
  }

  private List<News> getPostedArticles(NewsFilter filter, Identity currentIdentity) throws Exception {
    MetadataFilter metadataFilter = new MetadataFilter();
    metadataFilter.setMetadataName(NEWS_METADATA_NAME);
    metadataFilter.setMetadataTypeName(NEWS_METADATA_TYPE.getName());
    metadataFilter.setMetadataObjectTypes(List.of(NEWS_METADATA_PAGE_OBJECT_TYPE));
    metadataFilter.setMetadataProperties(Map.of(NEWS_PUBLICATION_STATE,
                                                POSTED,
                                                NEWS_DELETED,
                                                "false"));
    metadataFilter.setMetadataSpaceIds(NewsUtils.getMyFilteredSpacesIds(currentIdentity, filter.getSpaces()));
    metadataFilter.setSortField(filter.getSortField());
    metadataFilter.setCombinedMetadataProperties(Map.of(PUBLISHED,
                                                        "true",
                                                        NEWS_AUDIENCE,
                                                        NewsUtils.ALL_NEWS_AUDIENCE,
                                                        NEWS_DELETED,
                                                        "false",
                                                        NEWS_PUBLICATION_STATE,
                                                        POSTED));
    return metadataService.getMetadataItemsByFilter(metadataFilter, filter.getOffset(), filter.getLimit())
                          .stream()
                          .filter(article -> matchesFilteredNewsIds(filter, article))
                          .map(article -> {
                            try {
                              return buildArticleWithExpand(article.getObjectId(),
                                                            currentIdentity,
                                                            filter.getLang(),
                                                            true,
                                                            filter.getExpand());
                            } catch (Exception e) {
                              LOG.error("Error while building news article", e);
                              return null;
                            }
                          })
                          .filter(Objects::nonNull)
                          .toList();
  }

  private List<News> getScheduledArticles(NewsFilter filter, Identity currentIdentity) throws Exception {
    MetadataFilter metadataFilter = new MetadataFilter();
    metadataFilter.setMetadataName(NEWS_METADATA_NAME);
    metadataFilter.setMetadataTypeName(NEWS_METADATA_TYPE.getName());
    metadataFilter.setMetadataObjectTypes(List.of(NEWS_METADATA_PAGE_OBJECT_TYPE));
    metadataFilter.setMetadataProperties(Map.of(NEWS_PUBLICATION_STATE, STAGED, NEWS_DELETED, "false"));
    metadataFilter.setCombinedMetadataProperties(Map.of(UNPUBLISH_SCHEDULED, "true", NEWS_DELETED, "false"));
    metadataFilter.setSortField(filter.getSortField());
    metadataFilter.setMetadataSpaceIds(NewsUtils.getMyFilteredSpacesIds(currentIdentity, filter.getSpaces()));
    return metadataService.getMetadataItemsByFilter(metadataFilter, filter.getOffset(), filter.getLimit())
                          .stream()
                          .filter(article -> matchesFilteredNewsIds(filter, article))
                          .map(article -> {
                            try {
                              return buildArticle(article.getObjectId(), currentIdentity, filter.getLang(), true);
                            } catch (Exception e) {
                              LOG.error("Error while building news article", e);
                              return null;
                            }
                          })
                          .filter(article -> {
                            if (article != null) {
                              return canScheduleNews(article.getSpaceId(), currentIdentity, article);
                            }
                            return false;
                          })
                          .toList();
  }

  private List<News> getMyPostedArticles(NewsFilter filter, Identity currentIdentity) throws Exception {
    MetadataFilter metadataFilter = new MetadataFilter();
    metadataFilter.setMetadataName(NEWS_METADATA_NAME);
    metadataFilter.setMetadataTypeName(NEWS_METADATA_TYPE.getName());
    metadataFilter.setMetadataObjectTypes(List.of(NEWS_METADATA_PAGE_OBJECT_TYPE));
    metadataFilter.setCreatorId(Long.parseLong(identityManager.getOrCreateUserIdentity(filter.getAuthor()).getId()));
    metadataFilter.setMetadataProperties(Map.of(NEWS_PUBLICATION_STATE,
                                                POSTED,
                                                NEWS_DELETED,
                                                "false"));
    metadataFilter.setMetadataSpaceIds(NewsUtils.getMyFilteredSpacesIds(currentIdentity, filter.getSpaces()));
    metadataFilter.setSortField(filter.getSortField());
    metadataFilter.setCombinedMetadataProperties(Map.of(PUBLISHED,
                                                        "true",
                                                        NEWS_AUDIENCE,
                                                        NewsUtils.ALL_NEWS_AUDIENCE,
                                                        NEWS_DELETED,
                                                        "false",
                                                        NEWS_PUBLICATION_STATE,
                                                        POSTED));
    return metadataService.getMetadataItemsByFilter(metadataFilter, filter.getOffset(), filter.getLimit())
                          .stream()
                          .filter(article -> matchesFilteredNewsIds(filter, article))
                          .map(article -> {
                            try {
                              return buildArticle(article.getObjectId(), currentIdentity, filter.getLang(), true);
                            } catch (Exception e) {
                              LOG.error("Error while building news article", e);
                              return null;
                            }
                          })
                          .filter(Objects::nonNull)
                          .toList();
  }

  private List<News> buildDraftArticles(NewsFilter filter, Identity currentIdentity) throws Exception {
    MetadataFilter metadataFilter = new MetadataFilter();
    metadataFilter.setMetadataName(NEWS_METADATA_NAME);
    metadataFilter.setMetadataTypeName(NEWS_METADATA_TYPE.getName());
    metadataFilter.setSortField(filter.getSortField());
    metadataFilter.setMetadataObjectTypes(List.of(NEWS_METADATA_DRAFT_OBJECT_TYPE, NEWS_METADATA_LATEST_DRAFT_OBJECT_TYPE));
    metadataFilter.setMetadataSpaceIds(NewsUtils.getMyFilteredSpacesIds(currentIdentity, filter.getSpaces()));

    int limit = filter.getLimit();
    int offset = filter.getOffset();
    List<News> drafts = new ArrayList<>();
    int fetchedCount;
    do {
      List<MetadataItem> metadataItems = metadataService.getMetadataItemsByFilter(metadataFilter, offset, limit);
      fetchedCount = metadataItems.size();
      offset += fetchedCount;
      metadataItems.stream()
                    .filter(draftArticle -> matchesFilteredNewsIds(filter, draftArticle))
                    .map(draftArticle -> buildDraftArticleOrNull(draftArticle, currentIdentity))
                    .filter(article -> article != null && canEditNews(article, currentIdentity.getUserId()))
                    .forEach(drafts::add);
    } while (limit > 0 && drafts.size() < limit && fetchedCount == limit);

    return limit > 0 && drafts.size() > limit ? drafts.subList(0, limit) : drafts;
  }

  private boolean matchesFilteredNewsIds(NewsFilter filter, MetadataItem metadataItem) {
    return filter.getNewsIds() == null || filter.getNewsIds().contains(metadataItem.getObjectId());
  }

  private News buildDraftArticleOrNull(MetadataItem draftArticle, Identity currentIdentity) {
    try {
      News draft = buildDraftArticle(draftArticle.getObjectId(), currentIdentity);
      if (draft != null && draftArticle.getParentObjectId() != null) {
        News parentArticle = buildArticle(draftArticle.getParentObjectId(),
                                          currentIdentity,
                                          draft.getLang(),
                                          true);
        draft.setReferred(parentArticle.isReferred());
        draft.setFromExternalPage(parentArticle.isFromExternalPage());
        draft.setOwner(parentArticle.getOwner());
      }
      return draft;
    } catch (IllegalAccessException e) {
      return null;
    } catch (Exception e) {
      LOG.error("Error while building new draft article", e);
      return null;
    }
  }

  private boolean isArticleOwner(News article, String userName) {
    return StringUtils.isNotEmpty(article.getOwner()) && article.getOwner().equals(userName);
  }

  private List<String> getViewableSpaceIds(List<String> spaceIds, String username) {
    return spaceIds.stream().filter(spaceId -> {
      Space space = spaceService.getSpaceById(spaceId);
      return space != null && spaceService.canViewSpace(space, username);
    }).toList();
  }

  private boolean canViewSharedInSpaces(News news, String username) {
    if (CollectionUtils.isEmpty(news.getSharedInSpacesList())) {
      return false;
    }
    for (String sharedInSpaceId : news.getSharedInSpacesList()) {
      Space sharedInSpace = spaceService.getSpaceById(sharedInSpaceId);
      if (sharedInSpace != null && spaceService.canViewSpace(sharedInSpace, username)) {
        return true;
      }
    }
    return false;
  }

  private Page createNewsArticlesNoteRootPage(Wiki wiki) throws WikiException {
    if (wiki != null) {
      Page newsArticlesRootNotePage = new Page();
      newsArticlesRootNotePage.setWikiType(wiki.getType());
      newsArticlesRootNotePage.setWikiOwner(wiki.getOwner());
      newsArticlesRootNotePage.setName(NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME);
      newsArticlesRootNotePage.setTitle(NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME);
      Date now = Calendar.getInstance().getTime();
      newsArticlesRootNotePage.setCreatedDate(now);
      newsArticlesRootNotePage.setUpdatedDate(now);
      newsArticlesRootNotePage.setContent("");
      // inherit syntax from wiki
      newsArticlesRootNotePage.setSyntax(wiki.getPreferences().getWikiPreferencesSyntax().getDefaultSyntax());
      return noteService.createNote(wiki, null, newsArticlesRootNotePage, false);
    }
    return null;
  }

  private String formatWikiOwnerToGroupId(String wikiOwner) {
    if (wikiOwner == null || wikiOwner.length() == 0) {
      return null;
    }
    if (!wikiOwner.startsWith("/")) {
      wikiOwner = "/" + wikiOwner;
    }
    if (wikiOwner.endsWith("/")) {
      wikiOwner = wikiOwner.substring(0, wikiOwner.length() - 1);
    }
    return wikiOwner;
  }

  private void sendNotification(String currentUserId,
                                News news,
                                NotificationConstants.NOTIFICATION_CONTEXT context) throws Exception {
    if (news.getActivities() == null || news.getActivities().isEmpty()) {
      return;
    }
    String newsId = news.getTargetPageId() != null ? news.getTargetPageId() : news.getId();
    String contentAuthor = news.getAuthor();
    String currentUser = currentUserId != null ? currentUserId : contentAuthor;
    String activities = news.getActivities();
    String contentTitle = news.getTitle();
    String contentBody = news.getBody();
    String lastSpaceIdActivityId = StringUtils.deleteWhitespace(activities.split(";")[activities.split(";").length - 1]);
    String contentSpaceId = lastSpaceIdActivityId.split(":")[0];
    String contentActivityId = lastSpaceIdActivityId.split(":")[1];
    Space contentSpace = spaceService.getSpaceById(contentSpaceId);
    boolean canView = spaceService.canViewSpace(contentSpace, contentAuthor);
    if (contentSpace == null) {
      throw new NullPointerException("Cannot find a space with id " + contentSpaceId + ", it may not exist");
    }
    org.exoplatform.social.core.identity.model.Identity identity = identityManager.getOrCreateUserIdentity(contentAuthor);
    String authorAvatarUrl = LinkProviderUtils.getUserAvatarUrl(identity.getProfile());
    String activityLink = NotificationUtils.getNotificationActivityLink(contentSpace, contentActivityId, canView);
    String contentSpaceName = contentSpace.getDisplayName();

    // Send Notification
    NotificationContext ctx = NotificationContextImpl.cloneInstance()
                                                     .append(PostNewsNotificationPlugin.CONTEXT, context)
                                                     .append(PostNewsNotificationPlugin.CONTENT_TITLE, contentTitle)
                                                     .append(PostNewsNotificationPlugin.CONTENT_AUTHOR, contentAuthor)
                                                     .append(PostNewsNotificationPlugin.CURRENT_USER, currentUser)
                                                     .append(PostNewsNotificationPlugin.CONTENT_SPACE_ID, contentSpaceId)
                                                     .append(PostNewsNotificationPlugin.CONTENT_SPACE, contentSpaceName)
                                                     .append(PostNewsNotificationPlugin.AUTHOR_AVATAR_URL, authorAvatarUrl)
                                                     .append(PostNewsNotificationPlugin.ACTIVITY_LINK, activityLink)
                                                     .append(PostNewsNotificationPlugin.NEWS_ID, newsId);

    if (context.equals(NotificationConstants.NOTIFICATION_CONTEXT.POST_NEWS)) {
      ctx.getNotificationExecutor().with(ctx.makeCommand(PluginKey.key(PostNewsNotificationPlugin.ID))).execute(ctx);
      Matcher matcher = MentionInNewsNotificationPlugin.MENTION_PATTERN.matcher(contentBody);
      if (matcher.find()) {
        sendMentionInNewsNotification(newsId,
                                      contentAuthor,
                                      currentUser,
                                      contentTitle,
                                      contentBody,
                                      contentSpaceId,
                                      authorAvatarUrl,
                                      activityLink,
                                      contentSpaceName);
      }
    } else if (context.equals(NotificationConstants.NOTIFICATION_CONTEXT.MENTION_IN_NEWS)) {
      sendMentionInNewsNotification(newsId,
                                    contentAuthor,
                                    currentUser,
                                    contentTitle,
                                    contentBody,
                                    contentSpaceId,
                                    authorAvatarUrl,
                                    activityLink,
                                    contentSpaceName);
    } else if (context.equals(NotificationConstants.NOTIFICATION_CONTEXT.PUBLISH_NEWS)) {
      if (news.getAudience() != null) {
        News originalNews = getNewsArticleById(news.getId());
        if (news.getAudience().equals(NewsUtils.ALL_NEWS_AUDIENCE) && originalNews.getAudience() != null
            && originalNews.getAudience().equals(NewsUtils.SPACE_NEWS_AUDIENCE)) {
          ctx.append(PostNewsNotificationPlugin.AUDIENCE, "excludeSpaceMembers"); // Notification
                                                                                  // will
                                                                                  // not
                                                                                  // be
                                                                                  // sent
                                                                                  // to
                                                                                  // news
                                                                                  // space
                                                                                  // members
                                                                                  // when
                                                                                  // news
                                                                                  // audience
                                                                                  // is
                                                                                  // changed
                                                                                  // from
                                                                                  // "space"
                                                                                  // to
                                                                                  // "all"
        } else {
          ctx.append(PostNewsNotificationPlugin.AUDIENCE, news.getAudience());
        }
      }
      ctx.getNotificationExecutor().with(ctx.makeCommand(PluginKey.key(PublishNewsNotificationPlugin.ID))).execute(ctx);
    }
  }

  private void updateNewsActivity(News news, boolean post, boolean isPosted, boolean linkCategories) {
    ExoSocialActivity activity = activityManager.getActivity(news.getActivityId());
    if (activity != null) {
      if (post && !isPosted) {
        activity.setUpdated(System.currentTimeMillis());
      }
      activity.isHidden(!news.isActivityPosted());
      Map<String, String> templateParams = activity.getTemplateParams() == null ? new HashMap<>() : activity.getTemplateParams();
      templateParams.put(NEWS_ID, news.getId());
      activity.setTemplateParams(templateParams);
      activity.setMetadataObjectId(news.getId());
      activity.setMetadataObjectType(NewsUtils.NEWS_METADATA_OBJECT_TYPE);
      activityManager.updateActivity(activity, false);
      if (linkCategories) {
        linkActivityCategories(activity, news.getCategories());
      }
    } else if (linkCategories) {
      linkNewsCategories(news);
    }
  }

  private void sendMentionInNewsNotification(String newsId,
                                             String contentAuthor,
                                             String currentUser,
                                             String contentTitle,
                                             String contentBody,
                                             String contentSpaceId,
                                             String authorAvatarUrl,
                                             String activityLink,
                                             String contentSpaceName) {
    Space space = spaceService.getSpaceById(contentSpaceId);
    Set<String> mentionedIds = NewsUtils.processMentions(contentBody, space);
    NotificationContext mentionNotificationCtx =
                                               NotificationContextImpl.cloneInstance()
                                                                      .append(MentionInNewsNotificationPlugin.CONTEXT,
                                                                              NotificationConstants.NOTIFICATION_CONTEXT.MENTION_IN_NEWS)
                                                                      .append(PostNewsNotificationPlugin.CURRENT_USER,
                                                                              currentUser)
                                                                      .append(PostNewsNotificationPlugin.CONTENT_AUTHOR,
                                                                              contentAuthor)
                                                                      .append(PostNewsNotificationPlugin.CONTENT_SPACE_ID,
                                                                              contentSpaceId)
                                                                      .append(PostNewsNotificationPlugin.CONTENT_TITLE,
                                                                              contentTitle)
                                                                      .append(PostNewsNotificationPlugin.CONTENT_SPACE,
                                                                              contentSpaceName)
                                                                      .append(PostNewsNotificationPlugin.AUTHOR_AVATAR_URL,
                                                                              authorAvatarUrl)
                                                                      .append(PostNewsNotificationPlugin.ACTIVITY_LINK,
                                                                              activityLink)
                                                                      .append(MentionInNewsNotificationPlugin.MENTIONED_IDS,
                                                                              mentionedIds)
                                                                      .append(PostNewsNotificationPlugin.NEWS_ID, newsId);
    mentionNotificationCtx.getNotificationExecutor()
                          .with(mentionNotificationCtx.makeCommand(PluginKey.key(MentionInNewsNotificationPlugin.ID)))
                          .execute(mentionNotificationCtx);
  }

  private Identity getCurrentIdentity() {
    ConversationState conversationState = ConversationState.getCurrent();
    return conversationState == null ? null : conversationState.getIdentity();
  }

  private void updateNewsActivities(String activityId, News news) throws Exception {
    if (activityId != null && !StringUtils.isEmpty(news.getId())) {
      Page newsPage = noteService.getNoteById(news.getId());
      if (newsPage != null) {
        if (!activityId.equals(newsPage.getActivityId())) {
          // Persist the activity id on the underlying page so that later lookups
          // (e.g. category resolution) can resolve the news metadata object type
          // instead of falling back to the plain note object type.
          newsPage.setActivityId(activityId);
          noteService.updateNote(newsPage);
        }
        NewsPageObject newsPageObject = new NewsPageObject(NEWS_METADATA_PAGE_OBJECT_TYPE,
                                                           newsPage.getId(),
                                                           null,
                                                           Long.parseLong(news.getSpaceId()));
        MetadataItem metadataItem = metadataService.getMetadataItemsByMetadataAndObject(NEWS_METADATA_KEY, newsPageObject).get(0);
        if (metadataItem != null) {
          Map<String, String> properties = metadataItem.getProperties();
          if (properties == null) {
            properties = new HashMap<>();
          }
          String newsActivity = news.getSpaceId().concat(":").concat(activityId);
          if (properties.containsKey(NEWS_ACTIVITIES)) {
            properties.put(NEWS_ACTIVITIES, properties.get(NEWS_ACTIVITIES).concat("; ").concat(newsActivity));
          } else {
            properties.put(NEWS_ACTIVITIES, newsActivity);
          }
          if (properties.containsKey(NEWS_ACTIVITY_CATEGORIES)) {
            properties.remove(NEWS_ACTIVITY_CATEGORIES);
          }
          metadataItem.setProperties(properties);
          String updaterId = identityManager.getOrCreateUserIdentity(news.getAuthor()).getId();
          Date updateDate = Calendar.getInstance().getTime();
          metadataItem.setUpdatedDate(updateDate.getTime());
          metadataService.updateMetadataItem(metadataItem, Long.parseLong(updaterId), false);
          news.setActivities(properties.get(NEWS_ACTIVITIES));
          news.setActivityId(activityId);
        }
      } else {
        throw new ObjectNotFoundException("No metadata item found for the news article page " + news.getId());
      }
    }
  }

  private void postNewsActivity(News news) throws Exception {
    org.exoplatform.social.core.identity.model.Identity poster = identityManager.getOrCreateUserIdentity(news.getAuthor());

    Space space = spaceService.getSpaceById(news.getSpaceId());
    org.exoplatform.social.core.identity.model.Identity spaceIdentity =
                                                                      identityManager.getOrCreateSpaceIdentity(space.getPrettyName());

    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(news.getTitle());
    activity.setType(NEWS_ACTIVITY_TYPE);
    activity.setUserId(poster.getId());
    activity.isHidden(!news.isActivityPosted());
    Map<String, String> templateParams = new HashMap<>();
    templateParams.put(NEWS_ID, news.getId());
    activity.setTemplateParams(templateParams);
    activity.setMetadataObjectId(news.getId());
    activity.setMetadataObjectType(NewsUtils.NEWS_METADATA_OBJECT_TYPE);
    activityManager.saveActivityNoReturn(spaceIdentity, activity);
    linkActivityCategories(activity, news.getCategories());
    updateNewsActivities(activity.getId(), news);
  }

  private News updateArticle(News news, Identity updater, String newsUpdateType) throws Exception {
    String newsId = news.getTargetPageId() != null ? news.getTargetPageId() : news.getId();
    Page existingPage = noteService.getNoteById(newsId);
    if (existingPage != null) {
      if (newsUpdateType.equals(CONTENT_AND_TITLE.name())) {
        existingPage.setTitle(news.getTitle());
        existingPage.setContent(news.getBody());
      }
      existingPage.setProperties(news.getProperties());
      existingPage.setAttachmentObjectType(NewsPageAttachmentPlugin.OBJECT_TYPE);
      existingPage = noteService.updateNote(existingPage, PageUpdateType.EDIT_PAGE_CONTENT_AND_TITLE, updater, false);
      news.setUpdateDate(existingPage.getUpdatedDate());
      news.setUpdater(existingPage.getAuthor());
      news.setLang(existingPage.getLang());
      news.setUpdaterFullName(existingPage.getAuthorFullName());
      news.setProperties(existingPage.getProperties());
      news.setUrl(NewsUtils.buildNewsArticleUrl(news, updater.getUserId()));
      news.setIllustrationURL(NewsUtils.buildIllustrationUrl(existingPage.getProperties(), news.getLang()));

      String newsArticleUpdaterIdentityId = identityManager.getOrCreateUserIdentity(updater.getUserId()).getId();

      // update the metadata item page
      NewsPageObject newsPageObject = new NewsPageObject(NEWS_METADATA_PAGE_OBJECT_TYPE,
                                                         newsId,
                                                         null,
                                                         Long.parseLong(news.getSpaceId()));
      MetadataItem existingPageMetadataItem =
                                            metadataService.getMetadataItemsByMetadataAndObject(NEWS_METADATA_KEY, newsPageObject)
                                                           .stream()
                                                           .findFirst()
                                                           .orElse(null);
      if (existingPageMetadataItem != null) {
        Map<String, String> newsPageProperties = existingPageMetadataItem.getProperties();
        if (StringUtils.isNotEmpty(news.getAudience())) {
          newsPageProperties.put(NEWS_AUDIENCE, news.getAudience());
        }

        setScheduleProperties(news, newsPageProperties);

        if (StringUtils.isNotEmpty(news.getPublicationState())) {
          newsPageProperties.put(NEWS_PUBLICATION_STATE, news.getPublicationState());
        }
        referOrDeReferArticlePage(news, existingPage, newsPageProperties);
        newsPageProperties.put(NEWS_ACTIVITY_POSTED, String.valueOf(news.isActivityPosted()));
        if (newsUpdateType.equalsIgnoreCase(NewsUtils.NewsUpdateType.SCHEDULE.name())
            && CollectionUtils.isNotEmpty(news.getCategories())) {
          String categories = news.getCategories().stream().map(String::valueOf).collect(Collectors.joining(";"));
          if (news.getActivityId() == null) {
            newsPageProperties.put(NEWS_ACTIVITY_CATEGORIES, categories);
          } else {
            ExoSocialActivity activity = activityManager.getActivity(news.getActivityId());
            linkActivityCategories(activity, news.getCategories());
          }
        }
        if (newsUpdateType.equalsIgnoreCase(POSTING_AND_PUBLISHING.name())) {
          org.exoplatform.social.core.identity.model.Identity publisherIdentity =
                                                                                identityManager.getOrCreateUserIdentity(updater.getUserId());
          newsPageProperties.put(PUBLISHER, publisherIdentity.getProfile().getFullName());
        }
        existingPageMetadataItem.setProperties(newsPageProperties);
        Date updateDate = Calendar.getInstance().getTime();
        existingPageMetadataItem.setUpdatedDate(updateDate.getTime());
        metadataService.updateMetadataItem(existingPageMetadataItem, Long.parseLong(newsArticleUpdaterIdentityId), false);
      } else {
        throw new ObjectNotFoundException("No such news article metadata item exists with id " + newsId);
      }

      // create the version
      if (newsUpdateType.equalsIgnoreCase(CONTENT_AND_TITLE.name())) {
        noteService.createVersionOfNote(existingPage, updater.getUserId());
        PageVersion pageVersion = noteService.getPublishedVersionByPageIdAndLang(Long.valueOf(news.getId()), news.getLang());
        news.setLatestVersionId(pageVersion.getId());
        news.setBody(pageVersion.getContent());
        // remove the draft
        DraftPage draftPage = noteService.getLatestDraftPageByUserAndTargetPageAndLang(Long.parseLong(existingPage.getId()),
                                                                                       updater.getUserId(),
                                                                                       null);
        if (draftPage != null) {
          deleteDraftArticle(draftPage.getId(), updater.getUserId());
        }
      }
      Map<String, String> metadataItemProperties = existingPageMetadataItem.getProperties();
      if (metadataItemProperties.containsKey(NEWS_ACTIVITIES) && metadataItemProperties.get(NEWS_ACTIVITIES) != null) {
        String[] articleActivities = metadataItemProperties.get(NEWS_ACTIVITIES).split(";");
        List<Space> articleSpaces = new ArrayList<>();
        for (int i = 0; i < articleActivities.length; i++) {
          String sharedInSpaceId = articleActivities[i].split(":")[0];
          Space space = spaceService.getSpaceById(sharedInSpaceId);
          if (space != null) {
            articleSpaces.add(space);
          }
        }
        updateArticlePermissions(articleSpaces, news, updater.getUserId());
      }
      return news;
    }
    return null;
  }

  private News buildArticleWithExpand(String newsId,
                                      Identity currentIdentity,
                                      String lang,
                                      boolean fetchOriginal,
                                      String expand) {
    News article = buildArticle(newsId, currentIdentity, lang, fetchOriginal);
    if (article == null) {
      return null;
    }
    if (expand != null && StringUtils.isNotBlank(article.getActivityId())) {
      List<String> expandFields = Arrays.asList(expand.split(","));
      if (expandFields.contains("activityReactions")) {
        ExoSocialActivity activity = null;
        try {
          activity = activityManager.getActivity(article.getActivityId());
        } catch (Exception e) {
          LOG.debug("Error getting activity of News with id {}", article.getActivityId(), e);
        }
        if (activity != null) {
          RealtimeListAccess<ExoSocialActivity> listAccess = activityManager.getCommentsWithListAccess(activity, true);
          article.setCommentsCount(listAccess.getSize());
          article.setLikesCount(activity.getLikeIdentityIds() == null ? 0 : activity.getLikeIdentityIds().length);
          article.setCategories(activity.getCategoryIds());
        }
      }
    }
    return article;
  }

  private News buildArticle(String newsId, Identity currentIdentity, String lang, boolean fetchOriginal) {
    if (StringUtils.isNumeric(newsId)) {
      Page articlePage = noteService.getNoteById(newsId);
      Identity userIdentity = currentIdentity != null ? currentIdentity : getCurrentIdentity();
      String currentUsername = userIdentity == null ? null : userIdentity.getUserId();
      if (articlePage != null) {
        // fetch the last version of the given lang
        PageVersion pageVersion = noteService.getPublishedVersionByPageIdAndLang(Long.parseLong(articlePage.getId()), lang);
        if (pageVersion == null && fetchOriginal) {
          pageVersion = noteService.getPublishedVersionByPageIdAndLang(Long.parseLong(articlePage.getId()), null);
        }
        News news = new News();
        news.setId(articlePage.getId());
        news.setCreationDate(articlePage.getCreatedDate());
        news.setAuthor(pageVersion != null ? pageVersion.getAuthor() : articlePage.getAuthor());
        news.setUpdater(pageVersion != null ? pageVersion.getAuthor() : articlePage.getAuthor());
        news.setOwner(articlePage.getOwner());
        long spaceId = 0;
        if (PortalConfig.GROUP_TYPE.equals(articlePage.getWikiType())) {
          Space space = spaceService.getSpaceByGroupId(articlePage.getWikiOwner());
          if (space != null) {
            spaceId = space.getSpaceId();
            news.setSpaceId(space.getId());
            news.setSpaceAvatarUrl(space.getAvatarUrl());
            news.setSpaceDisplayName(space.getDisplayName());
            boolean hiddenSpace = space.getVisibility().equals(Space.HIDDEN)
                                  && !spaceService.canViewSpace(space, currentUsername);
            news.setHiddenSpace(hiddenSpace);
            news.setSpaceMember(spaceService.isMember(space, currentUsername));
            if (StringUtils.isNotEmpty(space.getGroupId())) {
              news.setSpaceUrl(NewsUtils.buildSpaceUrl(space.getId()));
            }
          }
        }
        org.exoplatform.social.core.identity.model.Identity identity =
                                                                     identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME,
                                                                                                         news.getAuthor());
        if (identity != null && identity.getProfile() != null) {
          news.setAuthorDisplayName(identity.getProfile().getFullName());
          news.setAuthorAvatarUrl(identity.getProfile().getAvatarUrl());
        }

        // fetch related metadata item properties
        NewsPageObject newsPageObject = new NewsPageObject(NEWS_METADATA_PAGE_OBJECT_TYPE,
                                                           articlePage.getId(),
                                                           null,
                                                           spaceId);
        List<MetadataItem> metadataItems = metadataService.getMetadataItemsByMetadataAndObject(NEWS_METADATA_KEY, newsPageObject);

        if (metadataItems.isEmpty()) {
          return null;
        }

        MetadataItem metadataItem = metadataItems.getFirst();
        buildArticleProperties(news, currentUsername, metadataItem);
        news.setDeleted(articlePage.isDeleted());
        news.setPublicationDate(articlePage.getCreatedDate());
        news.setTitle(pageVersion != null ? pageVersion.getTitle() : articlePage.getTitle());
        processPageContent(pageVersion, news, lang);
        news.setUpdaterFullName(pageVersion.getAuthorFullName());
        news.setLang(pageVersion.getLang());
        news.setUpdateDate(metadataItem != null ? new Date(metadataItem.getUpdatedDate()) : articlePage.getUpdatedDate());
        news.setProperties(pageVersion.getProperties());
        news.setUrl(NewsUtils.buildNewsArticleUrl(news, currentUsername));
        news.setLatestVersionId(pageVersion.getId());
        if (news.getProperties() != null && news.getProperties().getFeaturedImage() != null
            && news.getProperties().getFeaturedImage().getId() != 0) {
          news.setIllustrationURL(NewsUtils.buildIllustrationUrl(news.getProperties(), pageVersion.getLang()));

        }
        return news;
      }
    }
    return null;
  }

  private News createOrUpdateDraftArticleForExistingPage(News news, String updater, Space space) throws Exception {
    String pageId = news.getTargetPageId() != null ? news.getTargetPageId() : news.getId();
    Page existingPage = noteService.getNoteById(pageId);
    if (existingPage == null) {
      return null;
    }
    DraftPage draftPage =
                        noteService.getLatestDraftPageByUserAndTargetPageAndLang(Long.parseLong(pageId), updater, news.getLang());
    if (draftPage == null) {
      news = createDraftForExistingPage(news, updater, existingPage, System.currentTimeMillis(), space);
    } else {
      news = updateDraftArticleForExistingPage(news, updater, existingPage, draftPage, space);
    }
    return news;
  }

  private News updateDraftArticleForExistingPage(News news, String updater, Page page, DraftPage draftPage, Space space) {
    try {
      draftPage.setTitle(news.getTitle());
      draftPage.setContent(news.getBody());
      draftPage.setAuthor(news.getAuthor());
      draftPage.setTargetPageId(page.getId());
      draftPage.setLang(news.getLang());
      draftPage.setProperties(news.getProperties());
      draftPage.setAttachmentObjectType(NewsPageAttachmentPlugin.OBJECT_TYPE);

      draftPage = noteService.updateDraftForExistPage(draftPage, page, null, System.currentTimeMillis(), updater);
      news.setId(draftPage.getId());
      news.setDraftUpdateDate(draftPage.getUpdatedDate());
      news.setDraftUpdater(draftPage.getAuthor());
      news.setTargetPageId(draftPage.getTargetPageId());
      news.setProperties(draftPage.getProperties());
      news.setBody(draftPage.getContent());
      news.setIllustrationURL(NewsUtils.buildIllustrationUrl(draftPage.getProperties(), news.getLang()));

      NewsLatestDraftObject latestDraftObject = new NewsLatestDraftObject(NEWS_METADATA_LATEST_DRAFT_OBJECT_TYPE,
                                                                          draftPage.getId(),
                                                                          page.getId(),
                                                                          Long.parseLong(news.getSpaceId()));

      MetadataItem latestDraftArticleMetadataItem = metadataService
                                                                   .getMetadataItemsByMetadataAndObject(NEWS_METADATA_KEY,
                                                                                                        latestDraftObject)
                                                                   .stream()
                                                                   .findFirst()
                                                                   .orElse(null);
      if (latestDraftArticleMetadataItem != null) {
        Map<String, String> latestDraftArticleMetadataItemProperties = latestDraftArticleMetadataItem.getProperties();
        if (latestDraftArticleMetadataItemProperties == null) {
          latestDraftArticleMetadataItemProperties = new HashMap<>();
        }
        setLatestDraftProperties(latestDraftArticleMetadataItemProperties, news);
        latestDraftArticleMetadataItem.setProperties(latestDraftArticleMetadataItemProperties);
        String draftArticleMetadataItemUpdaterIdentityId = identityManager.getOrCreateUserIdentity(updater).getId();
        metadataService.updateMetadataItem(latestDraftArticleMetadataItem,
                                           Long.parseLong(draftArticleMetadataItemUpdaterIdentityId),
                                           false);
      } else {
        Map<String, String> latestDraftArticleMetadataItemProperties = new HashMap<>();
        setLatestDraftProperties(latestDraftArticleMetadataItemProperties, news);
        metadataService.createMetadataItem(latestDraftObject, NEWS_METADATA_KEY, latestDraftArticleMetadataItemProperties, false);

      }
      // Update content permissions
      updateArticlePermissions(List.of(space), news, updater);
    } catch (Exception exception) {
      return null;
    }
    return news;
  }

  private void setLatestDraftProperties(Map<String, String> properties, News news) {
    properties.put(NEWS_PUBLICATION_STATE, DRAFT);
    properties.put(NEWS_ACTIVITY_POSTED, String.valueOf(news.isActivityPosted()));
    setScheduleProperties(news, properties);
  }

  private News buildLatestDraftArticle(String parentPageId, Identity currentIdentity, String lang) throws Exception {
    Page parentPage = noteService.getNoteById(parentPageId);
    if (parentPage == null) {
      return null;
    }
    // if the latest draft exist return it , else return the article
    DraftPage latestDraft = noteService.getLatestDraftPageByUserAndTargetPageAndLang(Long.parseLong(parentPageId),
                                                                                     currentIdentity.getUserId(),
                                                                                     lang);
    News parentArticle = buildArticle(parentPageId, currentIdentity, lang, true);
    if (latestDraft == null) {
      return parentArticle;
    }
    News draftArticle = buildDraftArticle(latestDraft.getId(), currentIdentity);
    draftArticle.setActivityId(parentArticle.getActivityId());   
    draftArticle.setReferred(parentArticle.isReferred());
    draftArticle.setFromExternalPage(parentArticle.isFromExternalPage());
    draftArticle.setOwner(parentArticle.getOwner());
    return draftArticle;
  }

  private void processPageContent(Page page, News news, String lang) {
    String portalOwner = CommonsUtils.getCurrentPortalOwner();
    Locale locale = lang == null ? LocalizationFilter.getCurrentLocale() : LocaleUtils.toLocale(news.getLang());
    String body = page.getContent();
    String sanitizedBody = HTMLSanitizer.sanitize(body);
    sanitizedBody = sanitizedBody.replaceAll(HTML_AT_SYMBOL_ESCAPED_PATTERN, HTML_AT_SYMBOL_PATTERN);
    news.setBody(MentionUtils.substituteUsernames(portalOwner, sanitizedBody));
    news.setBody(MentionUtils.substituteRoleWithLocale(news.getBody(), locale));
    news.setOriginalBody(sanitizedBody);
  }

  private String parseAndNormalizeScheduleDate(String date, String timeZoneId) {
    if (StringUtils.isBlank(date) || date.equals("0")) {
      return null;
    }
    ZoneId userTimeZone = StringUtils.isBlank(timeZoneId) ? ZoneId.of("UTC") : ZoneId.of(timeZoneId);
    ZonedDateTime zonedDateTime = ZonedDateTime.parse(date);
    ZonedDateTime userZonedDateTime = zonedDateTime.withZoneSameInstant(userTimeZone);
    ZonedDateTime utcDateTime = userZonedDateTime.withZoneSameInstant(ZoneId.of("UTC"));

    DateTimeFormatter outputFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");
    return utcDateTime.format(outputFormatter);
  }

  private void setScheduleProperties(News news, Map<String, String> newsProperties) throws DateTimeParseException {
    String scheduledPostDate = parseAndNormalizeScheduleDate(news.getSchedulePostDate(), news.getTimeZoneId());
    String scheduledUnpublishDate = parseAndNormalizeScheduleDate(news.getScheduleUnpublishDate(), news.getTimeZoneId());
    if (scheduledPostDate != null) {
      newsProperties.put(SCHEDULE_POST_DATE, scheduledPostDate);
    } else {
      newsProperties.remove(SCHEDULE_POST_DATE);
    }
    if (scheduledUnpublishDate != null) {
      newsProperties.put(UNPUBLISH_SCHEDULED_DATE, scheduledUnpublishDate);
      newsProperties.put(UNPUBLISH_SCHEDULED, "true");
    } else {
      newsProperties.remove(UNPUBLISH_SCHEDULED_DATE);
      newsProperties.remove(UNPUBLISH_SCHEDULED);
    }
  }

  private News postScheduledArticle(News news) throws ObjectNotFoundException {
    NewsPageObject newsPageObject = new NewsPageObject(NEWS_METADATA_PAGE_OBJECT_TYPE,
                                                       news.getId(),
                                                       null,
                                                       Long.parseLong(news.getSpaceId()));
    MetadataItem metadataItem = metadataService.getMetadataItemsByMetadataAndObject(NEWS_METADATA_KEY, newsPageObject)
                                               .stream()
                                               .findFirst()
                                               .orElse(null);
    if (metadataItem == null) {
      throw new ObjectNotFoundException("Metadata items not found for news " + news.getId());
    }
    Map<String, String> properties = metadataItem.getProperties();
    if (properties != null) {
      properties.put(NEWS_PUBLICATION_STATE, POSTED);
      properties.remove(SCHEDULE_POST_DATE);
      String poster = identityManager.getOrCreateUserIdentity(news.getAuthor()).getId();
      Date updateDate = Calendar.getInstance().getTime();
      metadataItem.setUpdatedDate(updateDate.getTime());
      metadataService.updateMetadataItem(metadataItem, Long.parseLong(poster), false);
      news.setSchedulePostDate(null);
      news.setPublicationState(POSTED);
      return news;
    }
    return null;
  }

  private News addNewArticleVersionWithLang(News news, Identity versionCreator, Space space) throws Exception {
    News existingNews = getNewsArticleById(news.getId());
    String newsId = news.getTargetPageId() != null ? news.getTargetPageId() : news.getId();
    Page existingPage = noteService.getNoteById(newsId);
    if (existingPage != null) {
      existingPage.setAttachmentObjectType(NewsPageAttachmentPlugin.OBJECT_TYPE);
      existingPage = noteService.updateNote(existingPage, PageUpdateType.EDIT_PAGE_CONTENT_AND_TITLE, versionCreator, false);
      news.setPublicationState(POSTED);
      // update the metadata item
      MetadataItem metadataItem =
                                metadataService.getMetadataItemsByMetadataAndObject(NEWS_METADATA_KEY,
                                                                                    new NewsPageObject(NEWS_METADATA_PAGE_OBJECT_TYPE,
                                                                                                       newsId,
                                                                                                       null,
                                                                                                       Long.parseLong(existingNews.getSpaceId())))
                                               .stream()
                                               .findFirst()
                                               .orElse(null);
      if (metadataItem != null) {
        Calendar calendar = Calendar.getInstance();
        metadataItem.setUpdatedDate(calendar.getTime().getTime());
        metadataService.updateMetadataItem(metadataItem,
                                           Long.parseLong(identityManager.getOrCreateUserIdentity(versionCreator.getUserId())
                                                                         .getId()),
                                           false);
      }
      existingPage.setTitle(news.getTitle());
      existingPage.setContent(news.getBody());
      existingPage.setLang(news.getLang());
      NotePageProperties properties = news.getProperties();
      if (properties != null) {
        properties.setDraft(false);
      }
      existingPage.setProperties(properties);
      noteService.createVersionOfNote(existingPage, versionCreator.getUserId());
      PageVersion pageVersion = noteService.getPublishedVersionByPageIdAndLang(Long.valueOf(newsId), news.getLang());
      news.setLatestVersionId(pageVersion.getId());
      news.setBody(pageVersion.getContent());
      news.setIllustrationURL(NewsUtils.buildIllustrationUrl(news.getProperties(), news.getLang()));
      DraftPage draftPage = noteService.getLatestDraftPageByTargetPageAndLang(Long.parseLong(newsId), news.getLang());
      if (draftPage != null) {
        deleteDraftArticle(draftPage.getId(), draftPage.getAuthor());
      }
      NewsUtils.broadcastEvent(NewsUtils.ADD_ARTICLE_TRANSLATION, versionCreator.getUserId(), news);
      if (StringUtils.isNotEmpty(news.getLang())) {
        String newsTranslationId = news.getId().concat("-").concat(news.getLang());
        indexingService.index(NewsIndexingServiceConnector.TYPE, newsTranslationId);
      }
      updateArticlePermissions(List.of(space), news, versionCreator.getUserId());
      return news;
    }
    return null;
  }

  /**
   * Takes away the all-users read right that an article published to all users
   * gave to the files of its page: those of the latest version and those of the
   * published version of each translation. It sends the content permissions
   * update of the space audience, as the unpublication of an article does.
   *
   * @param article the article, never a draft, whose page is kept as a note
   * @param username the user who deletes the article, whose access decides for
   *          the files of the note and of each translation
   */
  private void removeAllUsersReadRightOfFiles(News article, String username) {
    News note = new News();
    note.setId(article.getId());
    note.setPublicationState(POSTED);
    note.setLatestVersionId(article.getLatestVersionId());
    note.setBody(article.getBody());
    note.setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
    Space space = spaceService.getSpaceById(article.getSpaceId());
    updateArticlePermissions(List.of(space), note, username);
    updateTranslationsPermissions(space, note, username);
  }

  /**
   * @param username the user whose access decides for the files of every
   *          translation, or null when nobody acts: each translation then
   *          goes out with its own author
   */
  private void updateTranslationsPermissions(Space space, News article, String username) {
    for (String lang : getArticleLanguages(article.getId(), false)) {
      PageVersion translation = noteService.getPublishedVersionByPageIdAndLang(Long.valueOf(article.getId()), lang);
      if (translation != null) {
        News translatedArticle = new News();
        translatedArticle.setId(article.getId());
        translatedArticle.setSharedInSpacesList(article.getSharedInSpacesList());
        translatedArticle.setPublicationState(article.getPublicationState());
        translatedArticle.setAudience(article.getAudience());
        translatedArticle.setLatestVersionId(translation.getId());
        translatedArticle.setBody(translation.getContent());
        updateArticlePermissions(List.of(space), translatedArticle, username == null ? translation.getAuthor() : username);
      }
    }
  }

  /**
   * Broadcasts {@link NewsUtils#UPDATE_CONTENT_PERMISSIONS} for an article's
   * content: its spaces, its body, the stored entity it is read from, its
   * audience, and the article itself, as {@link #ARTICLE_ID} (its page id, the
   * page's for the draft of an existing article) and {@link #ARTICLE_DRAFT}
   * ({@code true} for the draft of a new article, whose id is the draft's).
   *
   * @param spaces the article's space, and the spaces it is shared in are
   *          added
   * @param article the article, a page or the draft of an existing article
   * @param username the user who performs the change, named in the event when
   *          not blank
   */
  private void updateArticlePermissions(List<Space> spaces, News article, String username) {
    updateArticlePermissions(spaces, article, username, false);
  }

  /**
   * Broadcasts {@link NewsUtils#UPDATE_CONTENT_PERMISSIONS} for an article's
   * content, as {@link #updateArticlePermissions(List, News, String)} does.
   *
   * @param spaces the article's space, and the spaces it is shared in are
   *          added
   * @param article the article
   * @param username the user who performs the change, named in the event when
   *          not blank
   * @param newArticleDraft true when the article is the draft of a new
   *          article: the event then names the draft ({@code WIKI_DRAFT_PAGES}
   *          and the draft's id), whatever the article's state, since a staged
   *          article unscheduled back to a draft keeps its staged state until
   *          saved
   */
  private void updateArticlePermissions(List<Space> spaces, News article, String username, boolean newArticleDraft) {
    Map<String, Object> updateContentPermissionEventListenerData = new HashMap<>();
    if (CollectionUtils.isNotEmpty(article.getSharedInSpacesList())) {
      List<Space> spaceList = article.getSharedInSpacesList().stream().map(spaceId -> {
        try {
          return spaceService.getSpaceById(spaceId);
        } catch (Exception e) {
          return null;
        }
      }).filter(Objects::nonNull).toList();
      // create new ref to avoid ImmutableCollections exception
      spaces = new ArrayList<>(spaces);
      spaces.addAll(spaceList);
    }
    updateContentPermissionEventListenerData.putAll(Map.of("spaces", spaces, ARTICLE_CONTENT, article.getBody()));
    String entityType = newArticleDraft || DRAFT.equals(article.getPublicationState()) ? "WIKI_DRAFT_PAGES" : "WIKI_PAGE_VERSIONS";
    String entityId = entityType.equals("WIKI_DRAFT_PAGES") ? article.getId() : article.getLatestVersionId();
    updateContentPermissionEventListenerData.put("entityId", entityId);
    updateContentPermissionEventListenerData.put("entityType", entityType);
    updateContentPermissionEventListenerData.put(ARTICLE_ID,
                                                 newArticleDraft || StringUtils.isBlank(article.getTargetPageId()) ? article.getId()
                                                                                                                   : article.getTargetPageId());
    updateContentPermissionEventListenerData.put(ARTICLE_DRAFT, newArticleDraft);
    if (article.getAudience() != null) {
      updateContentPermissionEventListenerData.put(NEWS_AUDIENCE, article.getAudience());
    }
    if (StringUtils.isNotBlank(username)) {
      updateContentPermissionEventListenerData.put(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER, username);
    }
    NewsUtils.broadcastEvent(NewsUtils.UPDATE_CONTENT_PERMISSIONS, this, updateContentPermissionEventListenerData);
  }

  private void broadcastUnScheduleArticleEvent(News unscheduledArticle, String createdDraftId) {
    String unscheduledPageVersionId = noteService.getPublishedVersionByPageIdAndLang(Long.parseLong(unscheduledArticle.getId()),
                                                                                     unscheduledArticle.getLang())
                                                 .getId();
    if (unscheduledPageVersionId != null) {
      Map<String, String> eventData = new HashMap();
      eventData.put("draftPageId", createdDraftId);
      eventData.put("unscheduledPageVersionId", unscheduledPageVersionId);
      NewsUtils.broadcastEvent("note.draft.for.new.page.created", this, eventData);
    }
  }

  private void markArticleReportsStale(News news) {
    if (activityReportService == null || StringUtils.isBlank(news.getActivityId())) {
      return;
    }
    ExoSocialActivity activity = activityManager.getActivity(news.getActivityId());
    if (activity != null) {
      activityReportService.markReportsStale(activity);
    }
  }

  private void linkActivityCategories(ExoSocialActivity activity, List<Long> categories) {
    if (activity.getSpaceId() == null || (activity.getCategoryIds() == null && categories == null)) {
      return;
    }
    CategoryObject activityCategoryObject =
                                          new CategoryObject("activity", activity.getId(), Long.parseLong(activity.getSpaceId()));
    Set<Long> currentCategories = activity.getCategoryIds() != null ? new HashSet<>(activity.getCategoryIds())
                                                                    : Collections.emptySet();
    Set<Long> newCategories = categories != null ? new HashSet<>(categories) : Collections.emptySet();
    CategoryLinkService categoryLinkService = CommonsUtils.getService(CategoryLinkService.class);
    for (Long categoryId : currentCategories) {
      if (!newCategories.contains(categoryId)) {
        categoryLinkService.unlink(categoryId, activityCategoryObject);
      }
    }
    for (Long categoryId : newCategories) {
      if (!currentCategories.contains(categoryId)) {
        categoryLinkService.link(categoryId, activityCategoryObject);
      }
    }
  }

  private void linkNewsCategories(News news) {
    CategoryObject newsCategoryObject = NewsCategoryPlugin.toCategoryObject(news);
    if (newsCategoryObject == null) {
      return;
    }
    CategoryLinkService categoryLinkService = CommonsUtils.getService(CategoryLinkService.class);
    Set<Long> currentCategories = new HashSet<>(categoryLinkService.getLinkedIds(newsCategoryObject));
    Set<Long> newCategories = news.getCategories() != null ? new HashSet<>(news.getCategories()) : Collections.emptySet();
    for (Long categoryId : currentCategories) {
      if (!newCategories.contains(categoryId)) {
        categoryLinkService.unlink(categoryId, newsCategoryObject);
      }
    }
    for (Long categoryId : newCategories) {
      if (!currentCategories.contains(categoryId)) {
        categoryLinkService.link(categoryId, newsCategoryObject);
      }
    }
  }
}
