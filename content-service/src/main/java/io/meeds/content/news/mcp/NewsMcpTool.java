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
package io.meeds.content.news.mcp;

import static io.meeds.mcp.server.tool.util.McpToolPluginUtils.getInteger;
import static io.meeds.mcp.server.util.McpToolUtils.formatDate;
import static io.meeds.mcp.server.util.McpToolUtils.contentToHtml;
import static io.meeds.mcp.server.util.McpToolUtils.userLinksToMentions;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.UserPortalConfigService;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.core.manager.ActivityManager;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.processor.I18NActivityProcessor;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.upload.UploadService;
import org.exoplatform.wiki.model.Page;
import org.exoplatform.wiki.service.NoteService;

import io.meeds.content.news.mcp.model.NewsModel;
import io.meeds.content.news.mcp.model.NewsTargetModel;
import io.meeds.content.news.model.ArticleTarget;
import io.meeds.content.news.model.News;
import io.meeds.content.news.model.filter.NewsFilter;
import io.meeds.content.news.rest.model.NewsTargetingEntity;
import io.meeds.content.news.service.NewsService;
import io.meeds.content.news.service.NewsTargetingService;
import io.meeds.content.news.utils.NewsUtils;
import io.meeds.content.news.utils.NewsUtils.NewsObjectType;
import io.meeds.content.news.utils.NewsUtils.NewsUpdateType;
import io.meeds.mcp.server.model.ActingIdentity;
import io.meeds.mcp.server.plugin.McpToolPlugin;
import io.meeds.mcp.server.tool.model.ActivityModel;
import io.meeds.mcp.server.tool.model.SpaceModel;
import io.meeds.mcp.server.tool.model.UserModel;
import io.meeds.mcp.server.tool.util.ActivityToolUtils;
import io.meeds.mcp.server.tool.util.SpaceToolUtils;
import io.meeds.mcp.server.tool.util.UploadToolUtils;
import io.meeds.mcp.server.tool.util.UserToolUtils;
import io.meeds.mcp.server.util.McpToolUtils;
import io.meeds.notes.model.NoteFeaturedImage;
import io.meeds.notes.model.NotePageProperties;
import io.meeds.portal.permlink.service.PermanentLinkService;
import io.meeds.social.translation.service.TranslationService;

import lombok.SneakyThrows;

@Service
@Profile("mcp-server")
public class NewsMcpTool implements McpToolPlugin {

  /** How many articles a scan of the articles of a space reads at a time. */
  static final int                SPACE_SCAN_CHUNK = 50;

  /** The most articles a scan of the articles of a space reads in all. */
  static final int                SPACE_SCAN_MAX   = 250;

  /** The refusal of an unreadable {@code published_since} (EXO-95851). */
  static final String             MSG_PUBLISHED_SINCE_UNREADABLE = "The date '%s' can't be read. Pass published_since as an ISO-8601 date or date-time, such as 2026-11-01 or 2026-11-01T08:00:00Z.";

  /** An article posted in its space's stream, whatever its news targets. */
  static final String             STATE_POSTED     = "posted";

  /** An article scheduled to be posted later, not visible in its space yet. */
  static final String             STATE_SCHEDULED  = "scheduled";

  /** An article never posted: only its author and the space's publishers see it. */
  static final String             STATE_DRAFT      = "draft";

  private static final Log        LOG           = ExoLogger.getLogger(NewsMcpTool.class);

  private static final String     EDIT_NEWS_URL = "/portal/%s/news-editor?spaceId=%s&newsId=%s&type=latest_draft";

  /**
   * The note of every publication or schedule made in a run limited to a
   * space, given the space's name: the agent tells the user who sees the
   * article.
   */
  static final String             SPACE_AUDIENCE_NOTE    =
                                                         "In a run limited to its space, this article is shown to the members of the space '%s' only, its publication targets included. Tell the user so.";

  /**
   * Added to {@link #SPACE_AUDIENCE_NOTE} when the article had been saved for
   * all users.
   */
  static final String             AUDIENCE_NARROWED_NOTE =
                                                         " It was set to be shown to all users: a person can widen its audience from the article's publication settings.";

  /** The prefix of a news target's permission given to a space's publishers. */
  private static final String     SPACE_TARGET_PERMISSION_PREFIX = "space:";

  private ActivityManager         activityManager;

  private PermanentLinkService    permanentLinkService;

  private I18NActivityProcessor   i18NActivityProcessor;

  private SpaceService            spaceService;

  private IdentityManager         identityManager;

  private NewsService             newsService;

  private UserACL                 userAcl;

  private ProfilePropertyService  profilePropertyService;

  private TranslationService      translationService;

  private UserPortalConfigService portalConfigService;

  private NoteService             noteService;

  private UploadService           uploadService;

  private AttachmentService       attachmentService;

  private FileService             fileService;

  private NewsTargetingService    newsTargetingService;

  private ArticleSpaceScopeResolver spaceScopeResolver;

  /**
   * @param container the portal container the platform services are read from
   * @param spaceScopeResolver tells the space of an article, for a run limited
   *          to a space
   */
  public NewsMcpTool(PortalContainer container, ArticleSpaceScopeResolver spaceScopeResolver) {
    this.spaceScopeResolver = spaceScopeResolver;
    this.spaceService = container.getComponentInstanceOfType(SpaceService.class);
    this.activityManager = container.getComponentInstanceOfType(ActivityManager.class);
    this.permanentLinkService = container.getComponentInstanceOfType(PermanentLinkService.class);
    this.i18NActivityProcessor = container.getComponentInstanceOfType(I18NActivityProcessor.class);
    this.identityManager = container.getComponentInstanceOfType(IdentityManager.class);
    this.newsService = container.getComponentInstanceOfType(NewsService.class);
    this.userAcl = container.getComponentInstanceOfType(UserACL.class);
    this.profilePropertyService = container.getComponentInstanceOfType(ProfilePropertyService.class);
    this.translationService = container.getComponentInstanceOfType(TranslationService.class);
    this.portalConfigService = container.getComponentInstanceOfType(UserPortalConfigService.class);
    this.noteService = container.getComponentInstanceOfType(NoteService.class);
    this.uploadService = container.getComponentInstanceOfType(UploadService.class);
    this.attachmentService = container.getComponentInstanceOfType(AttachmentService.class);
    this.fileService = container.getComponentInstanceOfType(FileService.class);
    this.newsTargetingService = container.getComponentInstanceOfType(NewsTargetingService.class);
  }

  /**
   * Shows an article in the activity stream of its space. An article that
   * already has an activity, visible or hidden, is marked posted and updated
   * through {@link NewsService#updateNews}, which shows that activity; it is
   * never posted again, since a post creates a second activity and sends the
   * post notification and the post events again. An article with no activity
   * yet, one {@code create_news} made, is posted, which creates its activity.
   * In a run limited to a space, the article gets the space's audience first,
   * so an article already published to all users is then shown to the
   * space's members only, and only the current user's own article is posted.
   *
   * @param newsId the article
   * @return the activity of the article
   * @throws IllegalAccessException when the user can't publish on the
   *           article's space, or the run is limited to a space and the
   *           article isn't the user's
   * @throws ObjectNotFoundException when the article or its space doesn't
   *           exist
   */
  @SneakyThrows
  public ActivityModel publishNewsInActivityStream(long newsId) throws IllegalAccessException, ObjectNotFoundException {
    return postInActivityStream(newsId, true);
  }

  /**
   * Shows an article in the activity stream of its space, as
   * {@link #publishNewsInActivityStream(long)} describes; {@code publish_news}
   * posts through it without the owner check, since a publisher of the space
   * publishes any article of that space (PO ruling, EXO-96257).
   *
   * @param newsId the article
   * @param ownArticleOnly whether a run limited to a space posts only the
   *          current user's own article
   * @return the activity of the article
   * @throws IllegalAccessException when the user can't publish on the
   *           article's space, or the owner check refuses the article
   * @throws ObjectNotFoundException when the article or its space doesn't
   *           exist
   */
  @SneakyThrows
  private ActivityModel postInActivityStream(long newsId,
                                             boolean ownArticleOnly) throws IllegalAccessException, ObjectNotFoundException {
    String currentUsername = getCurrentUserName();
    org.exoplatform.services.security.Identity currentIdentity = userAcl.getUserIdentity(currentUsername);
    News news = newsService.getNewsById(String.valueOf(newsId),
                                        currentIdentity,
                                        false,
                                        NewsObjectType.ARTICLE.name().toLowerCase());
    if (news == null) {
      throw new ObjectNotFoundException("""
          News with id '%s' doesn't exist. Use 'search_news' to search for a news bi title, summary or content.
          """.formatted(newsId));
    }
    Space space = spaceService.getSpaceById(news.getSpaceId());
    if (space == null) {
      throw new ObjectNotFoundException("""
          News with id '%s' doesn't have an associated space to post into.
          """.formatted(newsId));
    }
    if (!spaceService.canPublishOnSpace(space, currentUsername)) {
      throw new IllegalAccessException("""
          The current user can't publish a news on the designated space '%s' with id '%s'.
          """.formatted(space.getDisplayName(), space.getSpaceId()));
    }
    if (ownArticleOnly) {
      checkOwnArticleInSpaceScopedRun(news, currentUsername);
    }
    boolean hasActivity = StringUtils.isNotBlank(news.getActivityId());
    news.setPublicationState(NewsService.POSTED);
    news.setPublisher(currentUsername);
    news.setActivityPosted(true);
    narrowAudienceInSpaceScopedRun(news);
    News draft = newsService.getNewsById(String.valueOf(newsId),
                                         userAcl.getUserIdentity(getCurrentUserName()),
                                         false,
                                         NewsObjectType.LATEST_DRAFT.name().toLowerCase());
    useStoredBody(news);
    if (draft != null && !StringUtils.equals(draft.getId(), news.getId())) {
      useStoredBody(draft);
      news.setTitle(draft.getTitle());
      news.setBody(draft.getBody());
      news.setUpdater(currentUsername);
      news = newsService.updateNews(news,
                                    currentIdentity.getUserId(),
                                    true,
                                    news.isPublished(),
                                    NewsObjectType.ARTICLE.name().toLowerCase(),
                                    NewsUpdateType.CONTENT_AND_TITLE.name());
    } else {
      news = newsService.updateNews(news,
                                    currentIdentity.getUserId(),
                                    true,
                                    news.isPublished(),
                                    NewsObjectType.ARTICLE.name().toLowerCase(),
                                    NewsUpdateType.POSTING_AND_PUBLISHING.name());
    }
    if (!hasActivity) {
      newsService.postNews(news, currentUsername);
    }
    news = newsService.getNewsById(String.valueOf(newsId),
                                   currentIdentity,
                                   false,
                                   NewsObjectType.ARTICLE.name().toLowerCase());
    return toActivityModel(news.getActivityId());
  }

  // Lists the instance's publication targets (homepage slider / editorial
  // sections) with a per-user 'can_publish' hint. can_publish is true when the
  // target is part of NewsTargetingService#getAllowedTargets for the current
  // user (space-scoped canPublishNews / group-scoped publisher membership).
  @SneakyThrows
  public List<NewsTargetModel> listNewsTargets() {
    String currentUsername = getCurrentUserName();
    org.exoplatform.services.security.Identity currentIdentity = userAcl.getUserIdentity(currentUsername);
    List<NewsTargetingEntity> allTargets = newsTargetingService.getAllTargets();
    Set<String> allowedTargetNames = newsTargetingService.getAllowedTargets(currentIdentity)
                                                         .stream()
                                                         .map(NewsTargetingEntity::getName)
                                                         .collect(Collectors.toSet());
    return allTargets.stream()
                     .map(target -> new NewsTargetModel(target.getName(),
                                                        target.getProperties() == null ? null
                                                                                       : target.getProperties().get("label"),
                                                        allowedTargetNames.contains(target.getName())))
                     .toList();
  }

  /**
   * Publishes an article to the activity stream and/or the given publication
   * targets. When {@code targets} is empty it falls back to the plain
   * activity-stream publish (same path as
   * {@code publish_news_in_activity_stream}); otherwise it posts the article
   * first when it has no activity yet (activityPosted says whether an activity
   * is visible, not whether one exists, so the activity id decides), then
   * publishes it with the space audience by default to the targets through
   * {@link NewsService#updateNews} (POSTING_AND_PUBLISHING), the path the
   * publication drawer uses: it sets PUBLISHED, replaces the targets, fires
   * PUBLISH_NEWS, updates the permissions and notifies. In a run limited to a
   * space, the article, whoever wrote it (a publisher of the space publishes
   * any article of that space), is published only to the targets the user may
   * publish to as a publisher of that space, and it is shown to the space's
   * members only, even when it was saved for all users.
   *
   * @param newsId identifier of the article
   * @param targets names of the publication targets, or empty
   * @return the published article; in a run limited to a space, its
   *         {@code note} says it is shown to the space's members only
   * @throws IllegalArgumentException when the article id is missing
   * @throws IllegalAccessException when the user can't publish the article,
   *           or the run is limited to a space and a target isn't one of
   *           that space's
   * @throws ObjectNotFoundException when the article or its space doesn't
   *           exist
   */
  @SneakyThrows
  public NewsModel publishNews(long newsId, List<String> targets) throws IllegalAccessException, ObjectNotFoundException {
    checkNewsId(newsId);
    String currentUsername = getCurrentUserName();
    org.exoplatform.services.security.Identity currentIdentity = userAcl.getUserIdentity(currentUsername);
    News news = newsService.getNewsById(String.valueOf(newsId),
                                        currentIdentity,
                                        false,
                                        NewsObjectType.ARTICLE.name().toLowerCase());
    if (news == null) {
      throw new ObjectNotFoundException("""
          News with id '%s' doesn't exist. Use 'search_news' to search for a news by title, summary or content.
          """.formatted(newsId));
    }
    Space space = spaceService.getSpaceById(news.getSpaceId());
    if (space == null) {
      throw new ObjectNotFoundException("""
          News with id '%s' doesn't have an associated space to publish into.
          """.formatted(newsId));
    }
    if (!spaceService.canPublishOnSpace(space, currentUsername)) {
      throw new IllegalAccessException("""
          The current user can't publish the news '%s' on the space '%s' with id '%s'.
          Use 'list_news_targets' to see the targets the user is allowed to publish to.
          """.formatted(newsId, space.getDisplayName(), space.getSpaceId()));
    }
    checkTargetsInSpaceScopedRun(targets, news, currentIdentity);
    String note = spaceAudienceNoteInSpaceScopedRun(news, space);
    if (CollectionUtils.isEmpty(targets)) {
      // no explicit target: fall back to plain activity-stream publish
      postInActivityStream(newsId, false);
    } else {
      if (StringUtils.isBlank(news.getActivityId())) {
        postInActivityStream(newsId, false);
        news = newsService.getNewsById(String.valueOf(newsId),
                                       currentIdentity,
                                       false,
                                       NewsObjectType.ARTICLE.name().toLowerCase());
      }
      news.setTargets(targets.stream().map(target -> new ArticleTarget(target, 0)).toList());
      news.setPublisher(currentUsername);
      // NewsService#publishNews keeps the stored audience when none is given,
      // and an unpublished article has none: without one it is published but
      // listed nowhere
      news.setAudience(StringUtils.defaultIfBlank(news.getAudience(), NewsUtils.SPACE_NEWS_AUDIENCE));
      narrowAudienceInSpaceScopedRun(news);
      newsService.updateNews(news,
                             currentUsername,
                             null,
                             true,
                             NewsObjectType.ARTICLE.name().toLowerCase(),
                             NewsUpdateType.POSTING_AND_PUBLISHING.name());
    }
    news = newsService.getNewsById(String.valueOf(newsId),
                                   currentIdentity,
                                   false,
                                   NewsObjectType.ARTICLE.name().toLowerCase());
    return toNewsModel(news, space, note);
  }

  /**
   * Schedules an article to be published later at {@code publishDate}
   * (ISO-8601 with a zone/offset, e.g. 2026-07-10T09:00:00Z), optionally
   * staging the given publication targets; wraps
   * {@link NewsService#scheduleNews}. In a run limited to a space, the
   * article, whoever wrote it (a publisher of the space publishes any article
   * of that space), is scheduled only to the targets the user may publish to
   * as a publisher of that space, and it is shown to the space's members only,
   * even when it was saved for all users.
   *
   * @param newsId identifier of the article
   * @param publishDate the publication date, ISO-8601 with a zone or offset
   * @param targets names of the publication targets, or null
   * @return the scheduled article; in a run limited to a space, its
   *         {@code note} says it is shown to the space's members only
   * @throws IllegalArgumentException when the article id or the date is
   *           missing or invalid
   * @throws IllegalAccessException when the user can't schedule the article,
   *           or the run is limited to a space and a target isn't one of
   *           that space's
   * @throws ObjectNotFoundException when the article or its space doesn't
   *           exist
   */
  @SneakyThrows
  public NewsModel scheduleNews(long newsId,
                                String publishDate,
                                List<String> targets) throws IllegalAccessException, ObjectNotFoundException {
    checkNewsId(newsId);
    if (StringUtils.isBlank(publishDate)) {
      throw new IllegalArgumentException("""
          The 'publish_date' is mandatory. Provide an ISO-8601 date-time with a zone or offset, e.g. '2026-07-10T09:00:00Z'.
          """);
    }
    try {
      ZonedDateTime.parse(publishDate);
    } catch (DateTimeParseException e) {
      throw new IllegalArgumentException("""
          The 'publish_date' value '%s' is not a valid ISO-8601 date-time with a zone or offset.
          Provide something like '2026-07-10T09:00:00Z' or '2026-07-10T11:00:00+02:00'.
          """.formatted(publishDate));
    }
    String currentUsername = getCurrentUserName();
    org.exoplatform.services.security.Identity currentIdentity = userAcl.getUserIdentity(currentUsername);
    News news = newsService.getNewsById(String.valueOf(newsId),
                                        currentIdentity,
                                        false,
                                        NewsObjectType.ARTICLE.name().toLowerCase());
    if (news == null) {
      throw new ObjectNotFoundException("""
          News with id '%s' doesn't exist. Use 'search_news' to search for a news by title, summary or content.
          """.formatted(newsId));
    }
    Space space = spaceService.getSpaceById(news.getSpaceId());
    if (space == null) {
      throw new ObjectNotFoundException("""
          News with id '%s' doesn't have an associated space.
          """.formatted(newsId));
    }
    if (!newsService.canScheduleNews(news.getSpaceId(), currentIdentity, news)) {
      throw new IllegalAccessException("""
          The current user isn't allowed to schedule the news '%s' on the space '%s' with id '%s'.
          """.formatted(newsId, space.getDisplayName(), space.getSpaceId()));
    }
    checkTargetsInSpaceScopedRun(targets, news, currentIdentity);
    String note = spaceAudienceNoteInSpaceScopedRun(news, space);
    narrowAudienceInSpaceScopedRun(news);
    news.setSchedulePostDate(publishDate);
    news.setPublicationState(NewsService.STAGED);
    News scheduled = newsService.scheduleNews(news, currentIdentity, NewsObjectType.ARTICLE.name());
    if (CollectionUtils.isNotEmpty(targets)) {
      newsTargetingService.saveNewsTarget(scheduled, false, targets, currentUsername);
    }
    return toNewsModel(scheduled, space, note);
  }

  /**
   * Unpublishes an article (removes it from its publication targets and drops
   * its audience) without deleting it; wraps
   * {@link NewsService#unpublishNews}, like the UI's unpublish: the space
   * activity stays in the stream.
   *
   * @param newsId identifier of the article
   * @return the unpublished article
   * @throws IllegalArgumentException when the article id is missing
   * @throws IllegalAccessException when the user can't unpublish the article
   * @throws ObjectNotFoundException when the article or its space doesn't
   *           exist
   */
  @SneakyThrows
  public NewsModel unpublishNews(long newsId) throws IllegalAccessException, ObjectNotFoundException {
    checkNewsId(newsId);
    String currentUsername = getCurrentUserName();
    org.exoplatform.services.security.Identity currentIdentity = userAcl.getUserIdentity(currentUsername);
    News news = newsService.getNewsById(String.valueOf(newsId),
                                        currentIdentity,
                                        false,
                                        NewsObjectType.ARTICLE.name().toLowerCase());
    if (news == null) {
      throw new ObjectNotFoundException("""
          News with id '%s' doesn't exist. Use 'search_news' to search for a news by title, summary or content.
          """.formatted(newsId));
    }
    Space space = spaceService.getSpaceById(news.getSpaceId());
    if (space == null) {
      throw new ObjectNotFoundException("""
          News with id '%s' doesn't have an associated space.
          """.formatted(newsId));
    }
    if (!spaceService.canPublishOnSpace(space, currentUsername)) {
      throw new IllegalAccessException("""
          The current user can't unpublish the news '%s' on the space '%s' with id '%s'.
          """.formatted(newsId, space.getDisplayName(), space.getSpaceId()));
    }
    newsService.unpublishNews(news.getId(), currentUsername, false);
    news = newsService.getNewsById(String.valueOf(newsId),
                                   currentIdentity,
                                   false,
                                   NewsObjectType.ARTICLE.name().toLowerCase());
    return toNewsModel(news, space);
  }

  @SneakyThrows
  public NewsModel createNews(String title,
                              String summary,
                              String htmlContent,
                              long targetSpaceId) {
    if (targetSpaceId <= 0) {
      throw new IllegalArgumentException("""
          The news 'targetSpaceId' is mandatory.
          Use the tool get_my_spaces to search the destination space by name.
          Use the designated 'spaceId' field as input for 'targetSpaceId' parameter.
          """);
    }
    if (StringUtils.isBlank(title)) {
      throw new IllegalArgumentException("The news 'title' is mandatory");
    }
    if (StringUtils.isBlank(htmlContent)) {
      throw new IllegalArgumentException("The news 'content' is mandatory");
    }
    String currentUsername = getCurrentUserName();
    org.exoplatform.services.security.Identity currentIdentity = userAcl.getUserIdentity(currentUsername);
    Space space = spaceService.getSpaceById(targetSpaceId);
    if (space == null) {
      throw new ObjectNotFoundException("""
          Space with id '%s' doesn't exist.
          Use the tool get_my_spaces to search the destination space by name.
          Use the designated 'spaceId' field as input for 'targetSpaceId' parameter.
          """.formatted(targetSpaceId));
    }
    if (!newsService.canCreateNews(space, currentIdentity)) {
      throw new IllegalAccessException("""
          The current user can't post a news on the designated space '%s' with id '%s'.
          """.formatted(space.getDisplayName(), space.getSpaceId()));
    }
    NotePageProperties properties = new NotePageProperties();
    properties.setSummary(summary);
    News news = new News();
    news.setProperties(properties);
    news.setSpaceId(String.valueOf(targetSpaceId));
    news.setTitle(title);
    news.setBody(contentToHtml(htmlContent));
    news.setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
    news.setActivityPosted(true);
    news.getProperties().setDraft(false);
    news.setPublicationState(NewsService.POSTED);
    news.setAuthor(currentUsername);
    news.setUpdater(currentUsername);
    news.setPublisher(currentUsername);
    news = newsService.createNewsArticlePage(news, currentUsername);
    news = newsService.getNewsArticleById(news.getId());
    return toNewsModel(news, space);
  }

  // Updates a news (article) title, body and/or summary. Only the provided
  // fields are changed. Title/body go through NewsService#updateNews
  // (CONTENT_AND_TITLE) as before; the summary lives in the note metadata, so it
  // is persisted the same way as the cover image (NoteService#saveNoteMetadata,
  // language-aware), based on the loaded properties so the existing featured
  // image (cover) is preserved. A summary-only change is then refreshed
  // (re-index + recompute) so the new summary lands on the live article; a
  // title/body write already did that, so the article is written once.
  @SneakyThrows
  public NewsModel updateNews(long newsId,
                              String title,
                              String summary,
                              String htmlContent,
                              String language) {
    checkNewsId(newsId);
    String currentUsername = getCurrentUserName();
    org.exoplatform.services.security.Identity currentIdentity = userAcl.getUserIdentity(currentUsername);
    String lang = normalizeLanguage(language);
    // load in the language being written; buildArticle falls back to the default
    // version when it has none, which is how a new translation inherits it
    News news = newsService.getNewsByIdAndLang(String.valueOf(newsId),
                                               currentIdentity,
                                               false,
                                               NewsObjectType.ARTICLE.name().toLowerCase(),
                                               lang);
    if (news == null) {
      throw new ObjectNotFoundException("""
          News with id '%s' doesn't exist. Use 'search_news' to search for a news bi title, summary or content.
          """.formatted(newsId));
    }
    Space space = spaceService.getSpaceById(news.getSpaceId());
    if (space == null) {
      throw new ObjectNotFoundException("""
          News with id '%s' doesn't have an associated space.
          """.formatted(newsId));
    }
    if (!newsService.canEditNews(news, currentUsername)) {
      throw new IllegalAccessException("""
          The current user doesn't have priviledges to update the news with id '%s'.
          """.formatted(space.getDisplayName(), space.getSpaceId()));
    }
    checkOwnArticleInSpaceScopedRun(news, currentUsername);
    boolean titleOrContentChanged = false;
    if (StringUtils.isNotBlank(title)) {
      news.setTitle(title);
      titleOrContentChanged = true;
    }
    if (StringUtils.isNotBlank(htmlContent)) {
      news.setBody(contentToHtml(htmlContent));
      titleOrContentChanged = true;
    } else {
      useStoredBody(news);
    }
    // for a published article news_id == the note page id; a draft/staged
    // article points at its target page id
    long pageId = news.getTargetPageId() != null ? Long.parseLong(news.getTargetPageId()) : newsId;
    boolean isDraft = news.getTargetPageId() != null;
    NotePageProperties properties = resolveProperties(news, pageId, lang, currentIdentity).properties();
    if (StringUtils.isNotBlank(summary)) {
      properties.setSummary(summary);
      properties.setNoteId(pageId);
      properties.setDraft(isDraft);
    }
    // NewsService#updateNews routes to addNewArticleVersionWithLang only when
    // news.getLang() is set; without it the translated title and body go
    // straight into the MAIN article. The properties travel the same way,
    // because that version write re-saves news.getProperties() under the lang.
    news.setProperties(properties);
    news.setLang(lang);
    // the summary lives in the note metadata. For the default version it is
    // saved before any title/body write, which carries the same properties, so
    // a summary-only change is then refreshed and a title/body change is
    // written once
    boolean summaryChanged = StringUtils.isNotBlank(summary);
    if (summaryChanged && lang == null) {
      noteService.saveNoteMetadata(properties, null, getUserIdentityId(currentUsername));
    }
    if (titleOrContentChanged) {
      newsService.updateNews(news,
                             currentIdentity.getUserId(),
                             false,
                             news.isPublished(),
                             NewsObjectType.ARTICLE.name().toLowerCase(),
                             NewsUpdateType.CONTENT_AND_TITLE.name());
    }
    if (summaryChanged && lang != null) {
      noteService.saveNoteMetadata(properties, lang, getUserIdentityId(currentUsername));
    }
    return refreshAndModel(newsId, currentIdentity, space, lang, properties, titleOrContentChanged);
  }

  @SneakyThrows
  public void deleteNews(long newsId) {
    checkNewsId(newsId);
    String currentUsername = getCurrentUserName();
    org.exoplatform.services.security.Identity currentIdentity = userAcl.getUserIdentity(currentUsername);
    News news = newsService.getNewsById(String.valueOf(newsId),
                                        currentIdentity,
                                        false,
                                        NewsObjectType.ARTICLE.name().toLowerCase());
    if (news == null) {
      throw new ObjectNotFoundException("""
          News with id '%s' wasn't found.
          Use 'search_news' Tool to find News details by a search term.
          """);
    }
    Space space = spaceService.getSpaceById(news.getSpaceId());
    if (space == null) {
      throw new ObjectNotFoundException("""
          News with id '%s' doesn't have an associated space to post into.
          """.formatted(newsId));
    }
    if (!newsService.canEditNews(news, currentUsername)) {
      throw new IllegalAccessException("""
          The current user can't post a news on the designated space '%s' with id '%s'.
          """.formatted(space.getDisplayName(), space.getSpaceId()));
    }
    newsService.deleteNews(news.getId(), currentIdentity, NewsObjectType.ARTICLE.name());
  }

  /**
   * Lists the posted articles of a space, or of the spaces of the current
   * user when no space is given, with those published to everyone in both
   * cases, most recently updated first, optionally only those posted or
   * scheduled on or after a date (EXO-95851). A space that doesn't exist, or
   * that the current user can't view, gives no article: the article list
   * reads a given space as it is, without checking it. The list of a space
   * also holds the articles of other spaces published to everyone, each
   * labelled with its own space.
   * <p>
   * In a run limited to a space (a space scope on the call), the list holds
   * only the articles the space scope accepts for the given space, those
   * {@link ArticleSpaceScopeResolver} tells that space for, and that the
   * current user can view: never an article of another space published to
   * the whole platform, which the plain list adds. Without a space, such a
   * run gets an empty list. The selection is read in chunks of
   * {@value #SPACE_SCAN_CHUNK} articles, in the order of the plain list, and
   * stops once the page is full, a chunk comes back empty or
   * {@value #SPACE_SCAN_MAX} articles are read: past that bound, the page
   * holds the articles kept so far, possibly fewer than exist.
   *
   * <p>
   * With a publication bound, the articles are read in chunks of
   * {@value #SPACE_SCAN_CHUNK}, in the order of the plain list, and those
   * published on or after the bound are kept, until the page is full, a
   * chunk comes back empty or {@value #SPACE_SCAN_MAX} articles are read.
   *
   * @param targetSpaceId the space whose articles are listed, null or not
   *          positive for the spaces of the current user; those published to
   *          everyone are listed too
   * @param offset the first article returned
   * @param limit the most articles returned
   * @param publishedSince an ISO-8601 date or date-time: only the articles
   *          published on or after it; blank for no bound
   * @return the articles
   */
  @SneakyThrows
  public List<NewsModel> getNewsList(Long targetSpaceId,
                                     Integer offset,
                                     Integer limit,
                                     String publishedSince) {
    Long since = parsePublishedSince(publishedSince);
    String username = getCurrentUserName();
    org.exoplatform.services.security.Identity currentIdentity = userAcl.getUserIdentity(username);
    if (isSpaceScoped()) {
      if (targetSpaceId == null || targetSpaceId.longValue() <= 0) {
        return List.of();
      }
      Space space = spaceService.getSpaceById(targetSpaceId);
      if (space == null) {
        return List.of();
      }
      return scanSpaceArticles(targetSpaceId,
                               getInteger(offset, DEFAULT_OFFSET),
                               getInteger(limit, DEFAULT_LIMIT),
                               since,
                               (from, size) -> newsService.getNews(newsFilter(null,
                                                                              String.valueOf(targetSpaceId),
                                                                              from,
                                                                              size),
                                                                   currentIdentity)).stream()
                                                                                    .map(news -> toNewsModel(news, space))
                                                                                    .toList();
    }
    boolean spaceGiven = targetSpaceId != null && targetSpaceId.longValue() > 0;
    Space space = spaceGiven ? spaceService.getSpaceById(targetSpaceId) : null;
    if (spaceGiven && (space == null || !spaceService.canViewSpace(space, username))) {
      return List.of();
    }
    String spaceFilter = spaceGiven ? String.valueOf(targetSpaceId) : null;
    List<News> newsList;
    if (since == null) {
      newsList = newsService.getNews(newsFilter(null,
                                                spaceFilter,
                                                getInteger(offset, DEFAULT_OFFSET),
                                                getInteger(limit, DEFAULT_LIMIT)),
                                     currentIdentity);
    } else {
      newsList = scanArticles(getInteger(offset, DEFAULT_OFFSET),
                              getInteger(limit, DEFAULT_LIMIT),
                              news -> isPublishedSince(news, since),
                              (from, size) -> newsService.getNews(newsFilter(null, spaceFilter, from, size), currentIdentity));
    }
    // the plain list of a space adds the articles of other spaces published
    // to everyone: each article is labelled with its own space
    return newsList.stream().map(news -> toNewsModel(news, spaceOf(news, space))).toList();
  }

  /**
   * Searches the articles matching a term, in a space or in the spaces of the
   * current user when no space is given; a blank term lists the articles as
   * {@link #getNewsList(Long, Integer, Integer, String)} does (EXO-95851). A space is searched through its
   * identity, the one the article search filters the streams by; a space that
   * doesn't exist, or that the current user can't view, gives no article.
   * <p>
   * In a run limited to a space (a space scope on the call), the result holds
   * only the articles the space scope accepts for the given space, and that
   * the current user can view, as for {@link #getNewsList(Long, Integer,
   * Integer, String)}. Without a space, such a run gets an empty list. With a
   * publication bound, the matching articles are read in chunks and kept as
   * {@link #getNewsList(Long, Integer, Integer, String)} keeps them.
   *
   * @param query the search term, blank to list the articles
   * @param targetSpaceId the space searched, null or not positive for the
   *          spaces of the current user
   * @param offset the first article returned
   * @param limit the most articles returned
   * @param publishedSince an ISO-8601 date or date-time: only the articles
   *          published on or after it; blank for no bound
   * @return the matching articles
   */
  @SneakyThrows
  public List<NewsModel> searchNews(String query,
                                    Long targetSpaceId,
                                    Integer offset,
                                    Integer limit,
                                    String publishedSince) {
    if (StringUtils.isBlank(query)) {
      return getNewsList(targetSpaceId, offset, limit, publishedSince);
    }
    Long since = parsePublishedSince(publishedSince);
    String currentUsername = getCurrentUserName();
    org.exoplatform.social.core.identity.model.Identity userIdentity = identityManager.getOrCreateUserIdentity(currentUsername);
    boolean spaceGiven = targetSpaceId != null && targetSpaceId.longValue() > 0;
    boolean spaceScoped = isSpaceScoped();
    if (spaceScoped && !spaceGiven) {
      return List.of();
    }
    Space space = spaceGiven ? spaceService.getSpaceById(targetSpaceId) : null;
    String spaceIdentityId = space == null ? null : getSpaceIdentityId(space, currentUsername);
    if (spaceGiven && spaceIdentityId == null) {
      return List.of();
    }
    List<News> newsList;
    if (spaceScoped) {
      newsList = scanSpaceArticles(targetSpaceId,
                                   getInteger(offset, DEFAULT_OFFSET),
                                   getInteger(limit, DEFAULT_LIMIT),
                                   since,
                                   (from, size) -> newsService.searchNews(newsFilter(query, spaceIdentityId, from, size),
                                                                          userIdentity));
    } else if (since == null) {
      newsList = newsService.searchNews(newsFilter(query,
                                                   spaceIdentityId,
                                                   getInteger(offset, DEFAULT_OFFSET),
                                                   getInteger(limit, DEFAULT_LIMIT)),
                                        userIdentity);
    } else {
      newsList = scanArticles(getInteger(offset, DEFAULT_OFFSET),
                              getInteger(limit, DEFAULT_LIMIT),
                              news -> isPublishedSince(news, since),
                              (from, size) -> newsService.searchNews(newsFilter(query, spaceIdentityId, from, size), userIdentity));
    }
    return newsList.stream()
                   .map(news -> toNewsModel(news, spaceOf(news, space)))
                   .toList();
  }

  @SneakyThrows
  public NewsModel getNewsById(long newsId, String language) {
    checkNewsId(newsId);
    String currentUsername = getCurrentUserName();
    org.exoplatform.services.security.Identity currentIdentity = userAcl.getUserIdentity(currentUsername);
    News news = newsService.getNewsByIdAndLang(String.valueOf(newsId),
                                               currentIdentity,
                                               false,
                                               NewsObjectType.ARTICLE.name().toLowerCase(),
                                               normalizeLanguage(language));
    if (news == null) {
      throw new ObjectNotFoundException("""
          News with id '%s' wasn't found.
          Use 'search_news' Tool to find News details by a search term.
          """);
    } else if (!newsService.canViewNews(news, currentUsername)) {
      throw new IllegalAccessException("""
          The current user can't access the news with id '%s'.
          """.formatted(newsId));
    }
    Space space = spaceService.getSpaceById(news.getSpaceId());
    return toNewsModel(news, space);
  }

  /**
   * Sets a news (article) cover / illustration from exactly one of a public
   * http(s) URL, base64 bytes, an ACL-checked reference to an existing
   * platform attachment, or one of the user's uploads sent through an upload
   * link. Every source is capped at {@link UploadToolUtils#DEFAULT_MAX_BYTES}
   * and must hold a png, jpeg, gif or webp image. The cover is shared with the
   * backing note's featured image, so it is written onto the article note's
   * metadata and then the news lifecycle is refreshed (search re-index +
   * linked activity thumbnail). The image is staged in the platform's upload
   * service for the metadata to read, and released on every path.
   *
   * @param newsId the article
   * @param imageUrl a public http(s) URL serving the image
   * @param imageBase64 the image bytes, base64-encoded
   * @param attachmentObjectType the type of the object holding an attached
   *          image
   * @param attachmentObjectId the id of the object holding an attached image
   * @param altText the image's alternative text
   * @param language the translation to target, blank for the default article
   * @param uploadId the id start_upload returned, once its curl command sent
   *          the image: one of the user's own uploads, consumed once read,
   *          whether the cover is set or not
   * @return the article
   */
  @SneakyThrows
  public NewsModel setNewsIllustration(long newsId,
                                       String imageUrl,
                                       String imageBase64,
                                       String attachmentObjectType,
                                       String attachmentObjectId,
                                       String altText,
                                       String language,
                                       String uploadId) {
    checkNewsId(newsId);
    String currentUsername = getCurrentUserName();
    org.exoplatform.services.security.Identity currentIdentity = userAcl.getUserIdentity(currentUsername);
    News news = newsService.getNewsById(String.valueOf(newsId),
                                        currentIdentity,
                                        false,
                                        NewsObjectType.ARTICLE.name().toLowerCase());
    if (news == null) {
      throw new ObjectNotFoundException("""
          News with id '%s' wasn't found.
          Use 'search_news' Tool to find News details by a search term.
          """.formatted(newsId));
    }
    Space space = spaceService.getSpaceById(news.getSpaceId());
    if (space == null) {
      throw new ObjectNotFoundException("""
          News with id '%s' doesn't have an associated space.
          """.formatted(newsId));
    }
    if (!newsService.canEditNews(news, currentUsername)) {
      throw new IllegalAccessException("""
          The current user doesn't have priviledges to update the news with id '%s'.
          """.formatted(newsId));
    }
    checkOwnArticleInSpaceScopedRun(news, currentUsername);
    UploadToolUtils.FetchedContent image = UploadToolUtils.resolveImage(attachmentService,
                                                                        fileService,
                                                                        uploadService,
                                                                        getCurrentUserAclIdentity(),
                                                                        new UploadToolUtils.ImageSource(imageUrl,
                                                                                                        imageBase64,
                                                                                                        attachmentObjectType,
                                                                                                        attachmentObjectId,
                                                                                                        uploadId),
                                                                        UploadToolUtils.DEFAULT_MAX_BYTES);
    String imageUploadId = UploadToolUtils.materialize(uploadService, image.bytes(), image.fileName(), image.mimeType());
    // for a published article news_id == the note page id; a draft/staged article
    // points at its target page id
    long pageId = news.getTargetPageId() != null ? Long.parseLong(news.getTargetPageId()) : newsId;
    boolean isDraft = news.getTargetPageId() != null;
    String lang = normalizeLanguage(language);
    NotePageProperties written;
    try {
      LanguageProperties resolved = resolveProperties(news, pageId, lang, currentIdentity);
      NotePageProperties properties = resolved.properties();
      written = properties;
      NoteFeaturedImage featuredImage = new NoteFeaturedImage();
      NoteFeaturedImage existing = properties.getFeaturedImage();
      // Reuse the id only when this language owns the FILE: on a shared id
      // saveNoteFeaturedImage takes updateFile and replaces the default's binary.
      if (resolved.ownsCoverFile() && existing != null && existing.getId() != null && existing.getId() > 0) {
        featuredImage.setId(existing.getId()); // update this language's own cover file in place
      }
      featuredImage.setUploadId(imageUploadId);
      featuredImage.setMimeType(image.mimeType());
      featuredImage.setFileName(image.fileName());
      featuredImage.setAltText(altText);
      properties.setNoteId(pageId);
      properties.setDraft(isDraft);
      properties.setFeaturedImage(featuredImage);
      noteService.saveNoteMetadata(properties, lang, getUserIdentityId(currentUsername));
    } catch (Exception e) {
      throw new IllegalStateException("Could not set the news cover image: " + e.getMessage());
    } finally {
      // the cover's file is written from it synchronously, which removes it; a path that doesn't reach it releases it here
      UploadToolUtils.release(uploadService, imageUploadId);
    }
    return refreshAndModel(newsId, currentIdentity, space, lang, written, false);
  }

  // Removes a news (article) cover / illustration. Mirrors the note featured
  // image removal, then refreshes the news lifecycle.
  @SneakyThrows
  public NewsModel removeNewsIllustration(long newsId, String language) {
    checkNewsId(newsId);
    String currentUsername = getCurrentUserName();
    org.exoplatform.services.security.Identity currentIdentity = userAcl.getUserIdentity(currentUsername);
    News news = newsService.getNewsById(String.valueOf(newsId),
                                        currentIdentity,
                                        false,
                                        NewsObjectType.ARTICLE.name().toLowerCase());
    if (news == null) {
      throw new ObjectNotFoundException("""
          News with id '%s' wasn't found.
          Use 'search_news' Tool to find News details by a search term.
          """.formatted(newsId));
    }
    Space space = spaceService.getSpaceById(news.getSpaceId());
    if (space == null) {
      throw new ObjectNotFoundException("""
          News with id '%s' doesn't have an associated space.
          """.formatted(newsId));
    }
    if (!newsService.canEditNews(news, currentUsername)) {
      throw new IllegalAccessException("""
          The current user doesn't have priviledges to update the news with id '%s'.
          """.formatted(newsId));
    }
    checkOwnArticleInSpaceScopedRun(news, currentUsername);
    long pageId = news.getTargetPageId() != null ? Long.parseLong(news.getTargetPageId()) : newsId;
    boolean isDraft = news.getTargetPageId() != null;
    String lang = normalizeLanguage(language);
    LanguageProperties resolved = resolveProperties(news, pageId, lang, currentIdentity);
    NotePageProperties properties = resolved.properties();
    NoteFeaturedImage existing = properties.getFeaturedImage();
    if (existing == null || existing.getId() == null || existing.getId() <= 0) {
      throw new ObjectNotFoundException("News with id '%s' has no cover image to remove.".formatted(newsId));
    }
    // removeNoteFeaturedImage deletes the file unguarded (isDraft is always false
    // for a published article) and cleans only <pageId>-<lang>, so removing a
    // cover this language does not own strips the default article's image.
    if (resolved.coverOwnership() == CoverOwnership.UNDETERMINED) {
      throw new IllegalStateException(("The default version of the article with id '%s' could not be read, so it is not "
          + "known whether the cover shown in language '%s' is that translation's own or the default article's. Nothing was "
          + "changed; try again.").formatted(newsId, lang));
    }
    if (!resolved.ownsCoverFile()) {
      // not pointing at the no-language removal: it would leave every other
      // translation sharing this id pointing at a deleted file
      throw new IllegalArgumentException(("News with id '%s' has no cover image of its own in language '%s': it shows the "
          + "default article's, which other translations may show too. Give '%s' its own cover with set_news_illustration to "
          + "replace it, or remove the article's cover for every language from the article itself.").formatted(newsId,
                                                                                                               lang,
                                                                                                               lang));
    }
    try {
      noteService.removeNoteFeaturedImage(pageId, existing.getId(), lang, isDraft, getUserIdentityId(currentUsername));
    } catch (Exception e) {
      throw new IllegalStateException("Could not remove the news cover image: " + e.getMessage());
    }
    properties.setFeaturedImage(null);
    return refreshAndModel(newsId, currentIdentity, space, lang, properties, false);
  }

  // Refreshes the lifecycle after a metadata change through the same
  // NewsService#updateNews path the native editor uses. With no language that
  // re-indexes the article, refreshes the activity thumbnail and recomputes the
  // illustration URL; with a language updateNews returns before all of those
  // (pre-existing NewsService behaviour, shared with the native editor).
  private NewsModel refreshAndModel(long newsId,
                                    org.exoplatform.services.security.Identity currentIdentity,
                                    Space space,
                                    String lang,
                                    NotePageProperties written,
                                    boolean versionAlreadyWritten) throws Exception {
    News refreshed = newsService.getNewsByIdAndLang(String.valueOf(newsId),
                                                    currentIdentity,
                                                    false,
                                                    NewsObjectType.ARTICLE.name().toLowerCase(),
                                                    lang);
    // getNewsByIdAndLang is documented nullable and swallows buildArticle errors,
    // so say what happened: the write succeeded, the read back did not. An NPE
    // here surfaces to the model as "check your Tool input types", which invites
    // a retry that writes a second version.
    if (refreshed == null) {
      throw new ObjectNotFoundException(("News with id '%s' was updated but could not be read back.").formatted(newsId));
    }
    // the caller's CONTENT_AND_TITLE write already ran the lifecycle: a second
    // one would write the article again and, with a lang, duplicate the page
    // version it just created
    if (versionAlreadyWritten) {
      return toNewsModel(refreshed, space);
    }
    // with no lang the refresh would go through updateArticle and refresh the
    // MAIN article, leaving the translation's illustration URL stale
    refreshed.setLang(lang);
    // and it must carry what was just saved: for a language with no version yet
    // buildArticle falls back to the DEFAULT version, and handing those
    // properties to the lang write would make it undo itself
    if (written != null) {
      refreshed.setProperties(written);
    }
    String displayedBody = refreshed.getBody();
    useStoredBody(refreshed);
    News updated = newsService.updateNews(refreshed,
                                          currentIdentity.getUserId(),
                                          false,
                                          refreshed.isPublished(),
                                          NewsObjectType.ARTICLE.name().toLowerCase(),
                                          NewsUpdateType.CONTENT_AND_TITLE.name());
    // addNewArticleVersionWithLang -- the branch taken when lang is set --
    // returns null outright if the page vanished between the two calls
    if (updated == null) {
      throw new ObjectNotFoundException(("News with id '%s' was updated but could not be read back.").formatted(newsId));
    }
    if (refreshed.getOriginalBody() != null) {
      // the answer gives the displayed body, not the stored one just written
      updated.setBody(displayedBody);
    }
    return toNewsModel(updated, space);
  }

  /**
   * Gives an article read with the links of its mentions the body it is stored
   * with, so that writing it for another change keeps the mentions.
   *
   * @param news the article or the draft, as {@link NewsService} read it
   */
  private void useStoredBody(News news) {
    if (news.getOriginalBody() != null) {
      news.setBody(news.getOriginalBody());
    }
  }

  /**
   * Blank becomes null (the default version), the rest is trimmed and
   * lower-cased so "fr", " fr " and "FR" name one translation.
   */
  private String normalizeLanguage(String language) {
    String lang = StringUtils.trimToNull(language);
    // ROOT, not the JVM default: on a Turkish locale "FI" lower-cases to "fı"
    return lang == null ? null : lang.toLowerCase(Locale.ROOT);
  }

  // When a language is provided, the base metadata (summary + cover) must come
  // from THAT language's backing note, not the default article's: covers and
  // summaries are stored per language, so carrying the default's properties into
  // an EXISTING translation would clobber the translation's own distinct
  // cover/summary with the default's. A brand-new translation (no per-language
  // metadata yet) still inherits the default article's properties. The
  // default-language path (blank language) keeps using the loaded article's
  // properties.
  /**
   * The metadata a language write starts from, plus whether the cover FILE it
   * names is that language's own. SHARED_WITH_DEFAULT: the default article
   * points at the same file. UNDETERMINED: the default's metadata could not be
   * read. Writing or deleting the file must treat both as "not ours".
   */
  private record LanguageProperties(NotePageProperties properties, CoverOwnership coverOwnership) {
    private boolean ownsCoverFile() {
      return coverOwnership == CoverOwnership.OWN;
    }
  }

  private enum CoverOwnership {
    OWN, SHARED_WITH_DEFAULT, UNDETERMINED
  }

  /**
   * Resolves the metadata to write for a language. Takes an already-normalized
   * language: resolving with a raw code while judging ownership with a
   * normalized one would let the two disagree.
   */
  private LanguageProperties resolveProperties(News news,
                                               long pageId,
                                               String lang,
                                               org.exoplatform.services.security.Identity currentIdentity) {
    NotePageProperties loaded = news.getProperties() != null ? news.getProperties() : new NotePageProperties();
    if (lang == null) {
      return new LanguageProperties(loaded, CoverOwnership.OWN);
    }
    NotePageProperties defaultProperties = null;
    NotePageProperties resolved = null;
    // caught separately so the verdict can fail CLOSED: without the default's
    // metadata, ownership is unknowable and its callers delete or overwrite the
    // file, so a storage error must not read as "ours"
    boolean defaultRead = false;
    try {
      Page defaultNote = noteService.getNoteByIdAndLang(pageId, currentIdentity, null, null);
      defaultProperties = defaultNote == null ? null : defaultNote.getProperties();
      // a null page or null properties is as blind as a throw
      defaultRead = defaultProperties != null;
    } catch (Exception e) {
      LOG.warn("Could not read the default version of article {} while resolving the metadata of language '{}'."
          + " Treating its cover as shared with the default, so it is neither replaced nor deleted.", pageId, lang, e);
    }
    try {
      Page langNote = noteService.getNoteByIdAndLang(pageId, currentIdentity, null, lang);
      // the lang comes from the published version found, so this is
      // "that language has a version of its own"
      if (langNote != null && langNote.getProperties() != null && StringUtils.equalsIgnoreCase(langNote.getLang(), lang)) {
        resolved = langNote.getProperties();
      }
    } catch (Exception e) {
      LOG.warn("Could not read article {} in language '{}'; falling back to the metadata already loaded.", pageId, lang, e);
    }
    if (resolved == null) {
      resolved = defaultProperties != null ? defaultProperties : loaded;
    }
    CoverOwnership ownership;
    if (!defaultRead) {
      ownership = CoverOwnership.UNDETERMINED;
    } else {
      ownership = sharesCoverFile(resolved, defaultProperties) ? CoverOwnership.SHARED_WITH_DEFAULT : CoverOwnership.OWN;
    }
    return new LanguageProperties(resolved, ownership);
  }

  /**
   * A translation created by update_news carries the default's cover id into its
   * own metadata item, so "does this language have a version" is NOT the
   * question — the file id is. Mirrors NoteServiceImpl#isOriginalFeaturedImage.
   */
  private boolean sharesCoverFile(NotePageProperties properties, NotePageProperties defaultProperties) {
    Long coverId = coverFileId(properties);
    return coverId != null && coverId.equals(coverFileId(defaultProperties));
  }

  private Long coverFileId(NotePageProperties properties) {
    NoteFeaturedImage image = properties == null ? null : properties.getFeaturedImage();
    return image == null || image.getId() == null || image.getId() <= 0 ? null : image.getId();
  }

  private long getUserIdentityId(String username) {
    return Long.parseLong(identityManager.getOrCreateUserIdentity(username).getId());
  }

  /**
   * @return true when the current call is limited to a space; also true when
   *         its identity can't be read, which a limited call must never be
   *         taken for the opposite of
   */
  protected boolean isSpaceScoped() {
    try {
      ActingIdentity identity = McpToolUtils.getCurrentActingIdentity();
      return identity != null && identity.spaceScope() != null;
    } catch (IllegalStateException e) {
      return true;
    }
  }

  /**
   * Reads the articles of a space a run limited to that space may see: those
   * the given reader returns, in its order, that
   * {@link ArticleSpaceScopeResolver} tells that space for and that the
   * current user can view. The reader is called in chunks of
   * {@value #SPACE_SCAN_CHUNK} articles, until one returns none, enough
   * articles are kept for the page, or {@value #SPACE_SCAN_MAX} articles are
   * read: past that bound, the page holds what was kept so far, possibly
   * fewer articles than exist.
   *
   * @param spaceId the space of the run
   * @param offset the first kept article returned
   * @param limit the most kept articles returned
   * @param since the publication bound in milliseconds, null for none: an
   *          article published before it is not kept
   * @param reader reads a chunk of candidate articles
   * @return the page of kept articles
   * @throws Exception when the reader fails
   */
  private List<News> scanSpaceArticles(long spaceId, int offset, int limit, Long since, ArticleChunkReader reader) throws Exception {
    String username = getCurrentUserName();
    return scanArticles(offset,
                        limit,
                        news -> isPublishedSince(news, since) && isArticleOfSpace(news, spaceId, username),
                        reader);
  }

  /**
   * Reads the articles the given reader returns, in its order, keeping those
   * the predicate accepts: in chunks of {@value #SPACE_SCAN_CHUNK} articles,
   * until one returns none, enough articles are kept for the page, or
   * {@value #SPACE_SCAN_MAX} articles are read: past that bound, the page
   * holds what was kept so far, possibly fewer articles than exist.
   *
   * @param offset the first kept article returned
   * @param limit the most kept articles returned
   * @param keep tells an article to keep
   * @param reader reads a chunk of candidate articles
   * @return the page of kept articles
   * @throws Exception when the reader fails
   */
  private List<News> scanArticles(int offset, int limit, Predicate<News> keep, ArticleChunkReader reader) throws Exception {
    int usedOffset = Math.max(offset, 0);
    int wanted = usedOffset + Math.max(limit, 0);
    List<News> kept = new ArrayList<>();
    int from = 0;
    boolean finished = false;
    while (!finished && kept.size() < wanted && from < SPACE_SCAN_MAX) {
      List<News> chunk = reader.read(from, SPACE_SCAN_CHUNK);
      int read = chunk == null ? 0 : chunk.size();
      finished = read == 0;
      from += SPACE_SCAN_CHUNK;
      for (int i = 0; i < read && kept.size() < wanted; i++) {
        News news = chunk.get(i);
        if (news != null && keep.test(news)) {
          kept.add(news);
        }
      }
    }
    return kept.stream().skip(usedOffset).toList();
  }

  /**
   * Candidates are first dropped on the fields the listed article already
   * carries and that {@link ArticleSpaceScopeResolver} refuses on anyway (an
   * article of another space, a published, deleted or not posted one), which
   * saves its lookup; it stays the final word for the publication targets
   * and the shares.
   *
   * @param news an article
   * @param spaceId a space id
   * @param username the current user
   * @return true when the space scope tells that space for the article and
   *         the user can view it
   */
  private boolean isArticleOfSpace(News news, long spaceId, String username) {
    if (!String.valueOf(spaceId).equals(news.getSpaceId())
        || news.isPublished()
        || news.isDeleted()
        || !NewsService.POSTED.equals(news.getPublicationState())) {
      return false;
    }
    Long articleSpaceId = spaceScopeResolver.spaceOf(news.getId());
    return articleSpaceId != null && articleSpaceId.longValue() == spaceId && newsService.canViewNews(news, username);
  }

  /**
   * An article published to everyone from another space comes in a space's
   * listing too: it keeps its own space, which {@code toNewsModel} reads when
   * none is given (EXO-95851).
   *
   * @param news an article
   * @param space the space the listing was asked for, null for none
   * @return that space when the article belongs to it, else null
   */
  private static Space spaceOf(News news, Space space) {
    return space != null && String.valueOf(space.getSpaceId()).equals(news.getSpaceId()) ? space : null;
  }

  /**
   * @param news an article
   * @param since the publication bound in milliseconds, null for none
   * @return true when there is no bound, or the article was published on or
   *         after it; an article with no publication date is not kept under
   *         a bound
   */
  private static boolean isPublishedSince(News news, Long since) {
    return since == null || news.getPublicationDate() != null && news.getPublicationDate().getTime() >= since.longValue();
  }

  /**
   * Reads the publication bound as the model passes it: an ISO-8601
   * date-time with an offset, or a date-time or a date taken in UTC.
   *
   * @param publishedSince the bound, blank for none
   * @return the bound in milliseconds, null for none
   * @throws IllegalArgumentException when it can't be read
   */
  static Long parsePublishedSince(String publishedSince) {
    if (StringUtils.isBlank(publishedSince)) {
      return null;
    }
    String value = publishedSince.trim();
    try {
      Instant instant;
      try {
        instant = OffsetDateTime.parse(value).toInstant();
      } catch (DateTimeParseException e) {
        instant = parseWithoutOffset(value);
      }
      return instant.toEpochMilli();
    } catch (DateTimeException | ArithmeticException e) {
      // unreadable, or a year too far for a date in milliseconds
      throw new IllegalArgumentException(MSG_PUBLISHED_SINCE_UNREADABLE.formatted(publishedSince));
    }
  }

  /**
   * Reads a date-time or a date without an offset, in UTC.
   *
   * @param value the date-time or the date
   * @return the instant
   * @throws DateTimeParseException when it is neither
   */
  private static Instant parseWithoutOffset(String value) {
    try {
      return LocalDateTime.parse(value).toInstant(ZoneOffset.UTC);
    } catch (DateTimeParseException e) {
      return LocalDate.parse(value).atStartOfDay(ZoneOffset.UTC).toInstant();
    }
  }

  /**
   * @param space a space
   * @param username the current user
   * @return the id of the identity of the space, or null when the user can't
   *         view the space or it has no identity
   */
  private String getSpaceIdentityId(Space space, String username) {
    if (!spaceService.canViewSpace(space, username)) {
      return null;
    }
    org.exoplatform.social.core.identity.model.Identity spaceIdentity =
                                                                      identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    return spaceIdentity == null ? null : spaceIdentity.getId();
  }

  /**
   * @param query the search term, null for a plain list
   * @param spaceFilter the space filter value, null for none
   * @param offset the first article read
   * @param limit the most articles read
   * @return the filter, most recently updated first
   */
  private NewsFilter newsFilter(String query, String spaceFilter, int offset, int limit) {
    NewsFilter filter = new NewsFilter();
    filter.setSearchText(query);
    filter.setOffset(offset);
    filter.setLimit(limit);
    if (spaceFilter != null) {
      filter.setSpaces(List.of(spaceFilter));
    }
    filter.setSortField("UPDATED_DATE");
    filter.setSortDirection("desc");
    return filter;
  }

  /**
   * In a run limited to a space, an article is edited, or posted to its
   * space's stream by {@code publish_news_in_activity_stream}, only by the
   * user who owns it: the space roles that let {@link NewsService#canEditNews}
   * or a publisher's right write another member's article (manager, redactor,
   * publisher) are never lent to such a write someone else approved.
   * Publishing and scheduling aren't checked here: a publisher of the space
   * publishes any article of that space (PO ruling, EXO-96257). Outside such a
   * run, nothing more than the tool's own permission check is checked.
   *
   * @param news the article to write
   * @param username the current user
   * @throws IllegalAccessException when the run is limited to a space and the
   *           article isn't the current user's
   */
  private void checkOwnArticleInSpaceScopedRun(News news, String username) throws IllegalAccessException {
    if (isSpaceScoped() && (StringUtils.isBlank(news.getOwner()) || !news.getOwner().equals(username))) {
      throw new IllegalAccessException("""
          In a run limited to a space, only an article of the current user can be edited or posted: the article with id '%s' isn't.
          """.formatted(news.getId()));
    }
  }

  /**
   * In a run limited to a space, gives the article the space's audience before
   * it is published or scheduled, whatever it was saved with (all users, or
   * none yet): such a run reaches the members of its space only, so the
   * article and its news targets are shown to them only, as for a user who
   * publishes through a space role only (PO ruling, EXO-96257). Outside such
   * a run, nothing changes.
   *
   * @param news the article about to be published or scheduled
   */
  private void narrowAudienceInSpaceScopedRun(News news) {
    if (isSpaceScoped()) {
      news.setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
    }
  }

  /**
   * Words what the agent must tell the user about a publication or a schedule
   * made in a run limited to a space: the article is shown to the space's
   * members only, and, when it had been saved for all users, how a person can
   * widen that. Read before {@link #narrowAudienceInSpaceScopedRun(News)}
   * changes the audience.
   *
   * @param news the article about to be published or scheduled
   * @param space the article's space
   * @return the note, null outside a run limited to a space
   */
  private String spaceAudienceNoteInSpaceScopedRun(News news, Space space) {
    if (!isSpaceScoped()) {
      return null;
    }
    String note = SPACE_AUDIENCE_NOTE.formatted(space.getDisplayName());
    return NewsUtils.ALL_NEWS_AUDIENCE.equals(news.getAudience()) ? note + AUDIENCE_NARROWED_NOTE : note;
  }

  /**
   * In a run limited to a space, refuses, before any write, a publication
   * target the user may not publish to as a publisher of the article's space:
   * one the publication drawer doesn't offer the user, one it offers through
   * another space or a group only, or an unknown name, which would otherwise
   * create a new target. Outside such a run, nothing more is checked here.
   *
   * @param targets the target names asked for, or empty
   * @param news the article to publish or schedule
   * @param currentIdentity the current user's identity
   * @throws IllegalAccessException when a target isn't one of the space's
   */
  private void checkTargetsInSpaceScopedRun(List<String> targets,
                                            News news,
                                            org.exoplatform.services.security.Identity currentIdentity) throws IllegalAccessException {
    if (CollectionUtils.isEmpty(targets) || !isSpaceScoped()) {
      return;
    }
    String spacePermission = SPACE_TARGET_PERMISSION_PREFIX + news.getSpaceId();
    Set<String> spaceTargetNames = newsTargetingService.getAllowedTargets(currentIdentity)
                                                       .stream()
                                                       .filter(target -> target.getPermissions() != null
                                                           && target.getPermissions()
                                                                    .stream()
                                                                    .anyMatch(permission -> spacePermission.equals(permission.getId())))
                                                       .map(NewsTargetingEntity::getName)
                                                       .collect(Collectors.toSet());
    List<String> refused = targets.stream().filter(target -> !spaceTargetNames.contains(target)).toList();
    if (!refused.isEmpty()) {
      throw new IllegalAccessException("""
          In a run limited to a space, an article is published only to the targets the user may publish to as a publisher of that space: %s isn't one of them. The targets it can be published to are %s; ask the user which one to use.
          """.formatted(refused, spaceTargetNames.stream().sorted().toList()));
    }
  }

  private void checkNewsId(long newsId) {
    if (newsId <= 0) {
      throw new IllegalArgumentException("""
          The field 'newsId' is mandatory.
          Use 'search_news' Tool to find News details by a search term.
          """);
    }
  }

  /**
   * Maps an article to the model returned to the agent, with its absolute page
   * and edit URLs.
   *
   * @param news the article
   * @param space the article's space, resolved from the article when null
   * @return the news model
   */
  private NewsModel toNewsModel(News news, Space space) {
    return toNewsModel(news, space, null);
  }

  /**
   * Maps an article to the model returned to the agent, with a note the agent
   * must pass on to the user.
   *
   * @param news the article
   * @param space its space, read from the article when null
   * @param note what the agent must tell the user about the write, null for
   *          nothing
   * @return the model
   */
  private NewsModel toNewsModel(News news, Space space, String note) {
    String currentUserName = getCurrentUserName();
    UserModel publisherUser = null;
    if (StringUtils.isNotBlank(news.getPublisher())) {
      publisherUser = UserToolUtils.toUserModel(identityManager,
                                                profilePropertyService,
                                                userAcl,
                                                translationService,
                                                portalConfigService,
                                                news.getPublisher(),
                                                currentUserName,
                                                getCurrentUserLocale(currentUserName),
                                                true);

    }
    if (space == null) {
      space = spaceService.getSpaceById(news.getSpaceId());
    }
    SpaceModel targetSpace = SpaceToolUtils.toSpaceModel(spaceService,
                                                         space,
                                                         currentUserName);
    String baseUrl = CommonsUtils.getCurrentDomain();
    String pageUrl = StringUtils.isBlank(news.getUrl()) ? null : baseUrl + news.getUrl();
    String publicationState = getPublicationState(news);
    return new NewsModel(Long.parseLong(news.getId()),
                         news.getTitle(),
                         news.getProperties().getSummary(),
                         userLinksToMentions(news.getBody()),
                         pageUrl,
                         baseUrl + getNewsEditUrl(news, currentUserName),
                         news.isPublished(),
                         STATE_DRAFT.equals(publicationState),
                         publicationState,
                         STATE_POSTED.equals(publicationState),
                         getPublicationDate(news),
                         news.getCommentsCount(),
                         news.getLikesCount(),
                         news.getViewsCount() == null ? 0 : news.getViewsCount().intValue(),
                         news.isActivityPosted(),
                         getActivityId(news),
                         publisherUser,
                         targetSpace,
                         news.getIllustrationURL(),
                         pageUrl,
                         note);
  }

  private long getActivityId(News news) {
    return StringUtils.isBlank(news.getActivityId()) ? 0 : Long.parseLong(news.getActivityId());
  }

  /**
   * Tells where an article stands in its space, from its stored publication
   * state: {@link #STATE_POSTED} once posted in the space's stream,
   * {@link #STATE_SCHEDULED} while staged for a later post, {@link #STATE_DRAFT}
   * when never posted. Publication to the news targets (homepage, sections) is
   * a separate fact, {@code published_to_news_targets}. An article with no stored state is
   * posted when it has an activity, and a draft otherwise (EXO-95697).
   *
   * @param news the article
   * @return the article's state for the agent, never null
   */
  static String getPublicationState(News news) {
    String state = news.getPublicationState();
    if (NewsService.POSTED.equals(state)) {
      return STATE_POSTED;
    } else if (NewsService.STAGED.equals(state)) {
      return STATE_SCHEDULED;
    } else if (NewsService.DRAFT.equals(state)) {
      return STATE_DRAFT;
    } else {
      return StringUtils.isBlank(news.getActivityId()) ? STATE_DRAFT : STATE_POSTED;
    }
  }

  /**
   * Formats the article's publication date for the agent.
   *
   * @param news the article
   * @return the date in the acting user's time zone, or null when it has none
   */
  private String getPublicationDate(News news) {
    return news.getPublicationDate() == null ? null : formatDate(news.getPublicationDate());
  }

  private String getNewsEditUrl(News news, String currentUserName) {
    return EDIT_NEWS_URL.formatted(portalConfigService.getDefaultSite(currentUserName).getName(),
                                   news.getSpaceId(),
                                   news.getId());
  }

  private ActivityModel toActivityModel(String activityId) {
    return ActivityToolUtils.toActivityModel(activityManager,
                                             spaceService,
                                             identityManager,
                                             userAcl,
                                             permanentLinkService,
                                             profilePropertyService,
                                             translationService,
                                             i18NActivityProcessor,
                                             portalConfigService,
                                             activityId,
                                             getCurrentUserAclIdentity(),
                                             getCurrentUserLocale());
  }

}
