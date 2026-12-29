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
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.security.Identity;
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

import io.meeds.content.activitylist.constant.ActivityListLeftOutReason;
import io.meeds.content.activitylist.constant.ActivityListPeriod;
import io.meeds.content.activitylist.constant.ActivityListType;
import io.meeds.content.activitylist.model.ActivityListAudience;
import io.meeds.content.activitylist.model.ActivityListItem;
import io.meeds.content.activitylist.model.ActivityListLeftOutItem;
import io.meeds.content.activitylist.model.ActivityListItemAccess;
import io.meeds.content.activitylist.model.ActivityListItemNumbers;
import io.meeds.content.activitylist.model.ActivityListResult;
import io.meeds.content.activitylist.model.ActivityListSelection;
import io.meeds.content.activitylist.model.ActivityListSettings;
import io.meeds.content.activitylist.model.RecipientsAccess;
import io.meeds.content.news.model.News;
import io.meeds.content.news.plugin.NewsCategoryPlugin;
import io.meeds.content.news.service.NewsService;
import io.meeds.content.news.service.NewsTargetingService;
import io.meeds.content.news.utils.NewsUtils;
import io.meeds.social.html.utils.HtmlUtils;

@ExtendWith(MockitoExtension.class)
class ActivityListServiceTest {

  private static final String                     VIEWER    = "john";

  private static final LocalDate                  TODAY     = LocalDate.of(2026, 12, 18);

  @Mock
  private ActivityManager                         activityManager;

  @Mock
  private IdentityManager                         identityManager;

  @Mock
  private SpaceService                            spaceService;

  @Mock
  private UserACL                                 userAcl;

  @Mock
  private NewsService                             newsService;

  @Mock
  private NewsTargetingService                    newsTargetingService;

  @Mock
  private RealtimeListAccess<ExoSocialActivity>   listAccess;

  @InjectMocks
  private ActivityListService                     service;

  private MockedStatic<LinkProvider>              linkProvider;

  private MockedStatic<NewsUtils>                 newsUtils;

  private MockedStatic<NewsCategoryPlugin>        newsCategoryPlugin;

  private MockedStatic<HtmlUtils>                 htmlUtils;

  private Identity                                viewerIdentity;

  @BeforeEach
  void setUp() throws Exception {
    ReflectionTestUtils.setField(service, "timeZone", "Europe/Paris");
    linkProvider = mockStatic(LinkProvider.class);
    linkProvider.when(() -> LinkProvider.getSingleActivityUrl(anyString())).thenAnswer(i -> "/portal/dw/activity?id=" + i.getArgument(0));
    newsUtils = mockStatic(NewsUtils.class);
    newsUtils.when(() -> NewsUtils.buildNewsArticleUrl(any(), any())).thenAnswer(i -> "/portal/dw/news-detail?newsId="
        + ((News) i.getArgument(0)).getId());
    newsCategoryPlugin = mockStatic(NewsCategoryPlugin.class);
    htmlUtils = mockStatic(HtmlUtils.class);
    htmlUtils.when(() -> HtmlUtils.transform(any(), any())).thenAnswer(i -> i.getArgument(0));
    viewerIdentity = new Identity(VIEWER);
    lenient().when(userAcl.getUserIdentity(VIEWER)).thenReturn(viewerIdentity);
    lenient().when(activityManager.getActivitiesByFilterWithListAccess(isNull(), any())).thenReturn(listAccess);
    Space space = new Space();
    space.setId("5");
    space.setPrettyName("marketing");
    lenient().when(spaceService.getSpaceById("5")).thenReturn(space);
    lenient().when(spaceService.getSpaceByPrettyName("marketing")).thenReturn(space);
    org.exoplatform.social.core.identity.model.Identity spaceIdentity = new org.exoplatform.social.core.identity.model.Identity("50");
    lenient().when(identityManager.getOrCreateSpaceIdentity("marketing")).thenReturn(spaceIdentity);
  }

  @AfterEach
  void tearDown() {
    linkProvider.close();
    newsUtils.close();
    newsCategoryPlugin.close();
    htmlUtils.close();
  }

  @Test
  void eachTypeQueriesItsSpacesForItsPeriodNewestPostedFirst() throws Exception {
    stubIds(List.of());
    service.getItems(settings(ActivityListType.ANY_ACTIVITY, List.of(1L), List.of(2L)), viewer(), Locale.ENGLISH, TODAY);
    service.getItems(settings(ActivityListType.POSTS, List.of(1L), List.of(2L)), viewer(), Locale.ENGLISH, TODAY);
    service.getItems(settings(ActivityListType.ARTICLES, List.of(1L), List.of(2L)), viewer(), Locale.ENGLISH, TODAY);
    ArgumentCaptor<ActivityFilter> filters = ArgumentCaptor.forClass(ActivityFilter.class);
    verify(activityManager, org.mockito.Mockito.times(3)).getActivitiesByFilterWithListAccess(isNull(), filters.capture());
    verify(listAccess, org.mockito.Mockito.times(3)).loadIdsAsList(0, 3);
    long weekStart = LocalDate.of(2026, 12, 14).atStartOfDay(ZoneId.of("Europe/Paris")).toInstant().toEpochMilli();
    long weekEnd = LocalDate.of(2026, 12, 21).atStartOfDay(ZoneId.of("Europe/Paris")).toInstant().toEpochMilli();
    for (ActivityFilter filter : filters.getAllValues()) {
      assertEquals(ActivityStreamType.SPACES_STREAM, filter.getStreamType());
      assertEquals(List.of(50L), filter.getSpaceIdentityIds());
      assertEquals(weekStart, filter.getPostedFrom());
      assertEquals(weekEnd, filter.getPostedTo());
      assertTrue(filter.isOrderByPosted());
    }
    ActivityFilter any = filters.getAllValues().get(0);
    assertNull(any.getActivityTypes());
    assertNull(any.getExcludedActivityTypes());
    assertNull(any.getCategoryIds());
    ActivityFilter posts = filters.getAllValues().get(1);
    assertEquals(List.of("news"), posts.getExcludedActivityTypes());
    assertEquals(List.of(1L), posts.getCategoryIds());
    assertEquals(List.of(2L), posts.getExcludedCategoryIds());
    ActivityFilter articles = filters.getAllValues().get(2);
    assertEquals(List.of("news"), articles.getActivityTypes());
    assertNull(articles.getCategoryIds());
  }

  @Test
  void aViewerGetsWhatTheyMayViewWithTheNumbersAndOneMoreTellsSeeAll() throws Exception {
    ExoSocialActivity first = activity("1", null, "First post");
    ExoSocialActivity hidden = activity("2", null, "Not for the viewer");
    ExoSocialActivity blank = activity("3", null, "");
    ExoSocialActivity fourth = activity("4", null, "Fourth post");
    stubIds(List.of("1", "2", "3", "4"));
    when(activityManager.isActivityViewable(first, viewerIdentity)).thenReturn(true);
    when(activityManager.isActivityViewable(hidden, viewerIdentity)).thenReturn(false);
    when(activityManager.isActivityViewable(blank, viewerIdentity)).thenReturn(true);
    when(activityManager.isActivityViewable(fourth, viewerIdentity)).thenReturn(true);
    when(first.getNumberOfLikes()).thenReturn(24);
    when(activityManager.getNumberOfAllComments("1")).thenReturn(8);
    lenient().when(activityManager.getActivityTitle(any(ExoSocialActivity.class))).thenAnswer(i -> ((ExoSocialActivity) i.getArgument(0)).getTitle());

    ActivityListResult result = service.getItems(withLimit(settings(ActivityListType.ANY_ACTIVITY, List.of(), List.of()), 2),
                                                 viewer(),
                                                 Locale.ENGLISH,
                                                 TODAY);
    assertEquals(List.of("1", "3"), result.items().stream().map(ActivityListItem::activityId).toList());
    assertTrue(result.hasMore());
    assertFalse(result.cut());
    ActivityListItem item = result.items().get(0);
    assertEquals("First post", item.title());
    assertEquals("/portal/dw/activity?id=1", item.url());
    assertEquals(24, item.reactionsCount());
    assertEquals(8, item.commentsCount());
    // A post with no text shows its address
    assertEquals("/portal/dw/activity?id=3", result.items().get(1).title());
  }

  @Test
  void theNumbersAreLeftOutWhenNotShown() throws Exception {
    ExoSocialActivity first = activity("1", null, "First post");
    stubIds(List.of("1"));
    when(activityManager.isActivityViewable(first, viewerIdentity)).thenReturn(true);
    when(activityManager.getActivityTitle(first)).thenReturn("First post");
    ActivityListSettings settings = settings(ActivityListType.POSTS, List.of(), List.of());
    ActivityListSettings hidden = new ActivityListSettings(settings.type(), settings.spaceIds(), List.of(), List.of(), List.of(),
                                                           settings.period(), null, null, List.of(), 3, null, false, null);
    ActivityListItem item = service.getItems(hidden, viewer(), Locale.ENGLISH, TODAY).items().get(0);
    assertNull(item.reactionsCount());
    assertNull(item.commentsCount());
    verify(activityManager, never()).getNumberOfAllComments(anyString());
  }

  /**
   * A list that read its bound of candidates without filling the limit keeps
   * its finds, marked cut
   */
  @Test
  void aListThatReadsItsBoundIsMarkedCut() throws Exception {
    List<String> ids = new ArrayList<>();
    for (int i = 1; i <= 11; i++) {
      ids.add(String.valueOf(i));
      ExoSocialActivity activity = activity(String.valueOf(i), null, "Post " + i);
      lenient().when(activityManager.isActivityViewable(activity, viewerIdentity)).thenReturn(i == 4);
    }
    stubIds(ids);
    lenient().when(activityManager.getActivityTitle(any(ExoSocialActivity.class))).thenReturn("Post");
    ActivityListResult result = service.getItems(withLimit(settings(ActivityListType.ANY_ACTIVITY, List.of(), List.of()), 1),
                                                 viewer(),
                                                 Locale.ENGLISH,
                                                 TODAY);
    assertEquals(List.of("4"), result.items().stream().map(ActivityListItem::activityId).toList());
    assertFalse(result.hasMore());
    assertTrue(result.cut());
  }

  /**
   * For every user recipient: an article published to all users passes
   * whatever its space, any other item only when no recipient is outside its
   * space, a draft never
   */
  @Test
  void everyUserRecipientGetsOnlyWhatAllOfThemCanOpen() {
    RecipientsAccess access = mock(RecipientsAccess.class);
    lenient().when(access.noUserRecipientOutside(5L)).thenReturn(false);
    lenient().when(access.noUserRecipientOutside(6L)).thenReturn(true);
    ActivityListAudience audience = ActivityListAudience.everyUserRecipient(access);

    assertTrue(service.isOpen(audience, null, article("5", NewsService.POSTED, true, "all")));
    assertTrue(service.isOpen(audience, null, article("5", NewsService.POSTED, true, null)));
    assertFalse(service.isOpen(audience, null, article("5", NewsService.POSTED, true, "space")));
    assertTrue(service.isOpen(audience, null, article("6", NewsService.POSTED, true, "space")));
    assertFalse(service.isOpen(audience, null, article("5", NewsService.POSTED, false, "all")));
    assertFalse(service.isOpen(audience, null, article("6", NewsService.DRAFT, true, "all")));
    assertFalse(service.isOpen(audience, null, article("6", NewsService.STAGED, true, "all")));
    assertFalse(service.isOpen(audience, null, article("6", "unknown", true, "all")));
    // An article with no state is an unpublished posted one, open to its space
    assertFalse(service.isOpen(audience, null, article("5", "", true, "all")));
    assertTrue(service.isOpen(audience, null, article("6", null, true, "all")));

    ExoSocialActivity spacePost = activity("1", null, "Post");
    ActivityStream stream = mock(ActivityStream.class);
    when(stream.getType()).thenReturn(ActivityStream.Type.SPACE);
    when(stream.getPrettyId()).thenReturn("marketing");
    when(spacePost.getActivityStream()).thenReturn(stream);
    assertFalse(service.isOpen(audience, spacePost, null));
    when(access.noUserRecipientOutside(5L)).thenReturn(true);
    assertTrue(service.isOpen(audience, spacePost, null));
    // An activity whose type decides who may view it is never listed to them
    when(activityManager.isActivityViewDecidedByType(spacePost)).thenReturn(true);
    assertFalse(service.isOpen(audience, spacePost, null));

    ExoSocialActivity userPost = activity("2", null, "Post");
    ActivityStream userStream = mock(ActivityStream.class);
    when(userStream.getType()).thenReturn(ActivityStream.Type.USER);
    when(userPost.getActivityStream()).thenReturn(userStream);
    assertFalse(service.isOpen(audience, userPost, null));
  }

  /** The classes the campaign stores: all users, the source space, or no user */
  @Test
  void anItemsAccessIsReadForNoUserInParticular() {
    when(newsService.buildArticle("1")).thenReturn(article("5", NewsService.POSTED, true, "all"));
    when(newsService.buildArticle("2")).thenReturn(article("5", NewsService.POSTED, true, "space"));
    when(newsService.buildArticle("3")).thenReturn(article("5", NewsService.DRAFT, true, "all"));
    assertEquals(ActivityListItemAccess.ALL_USERS, service.getItemAccess(new ActivityListSelection("news", "1")));
    assertEquals(new ActivityListItemAccess(false, 5), service.getItemAccess(new ActivityListSelection("news", "2")));
    assertEquals(ActivityListItemAccess.NO_USER, service.getItemAccess(new ActivityListSelection("news", "3")));
    assertNull(service.getItemAccess(new ActivityListSelection("news", "4")));

    ExoSocialActivity post = activity("1", null, "Post");
    ActivityStream stream = mock(ActivityStream.class);
    when(stream.getType()).thenReturn(ActivityStream.Type.SPACE);
    when(stream.getPrettyId()).thenReturn("marketing");
    when(post.getActivityStream()).thenReturn(stream);
    when(activityManager.getActivity("1")).thenReturn(post);
    assertEquals(new ActivityListItemAccess(false, 5), service.getItemAccess(new ActivityListSelection("activity", "1")));
    when(activityManager.isActivityViewDecidedByType(post)).thenReturn(true);
    assertEquals(ActivityListItemAccess.NO_USER, service.getItemAccess(new ActivityListSelection("activity", "1")));
    assertNull(service.getItemAccess(new ActivityListSelection("activity", "2")));
  }

  @Test
  void aListedItemIsCheckedAgainForItsAudienceUnlessItIsGone() {
    News article = article("5", NewsService.POSTED, true, "space");
    when(newsService.buildArticle("1")).thenReturn(article);
    assertFalse(service.isItemOpen(new ActivityListSelection("news", "1"), viewer()));
    when(newsService.canViewNews(article, VIEWER)).thenReturn(true);
    assertTrue(service.isItemOpen(new ActivityListSelection("news", "1"), viewer()));
    assertTrue(service.isItemOpen(new ActivityListSelection("news", "2"), viewer()));

    ExoSocialActivity post = activity("1", null, "Post");
    when(activityManager.getActivity("1")).thenReturn(post);
    assertFalse(service.isItemOpen(new ActivityListSelection("activity", "1"), viewer()));
    when(activityManager.isActivityViewable(post, viewerIdentity)).thenReturn(true);
    assertTrue(service.isItemOpen(new ActivityListSelection("activity", "1"), viewer()));
    assertTrue(service.isItemOpen(new ActivityListSelection("activity", "2"), viewer()));
  }

  /**
   * What a selection made now would still list of what it listed: a post
   * that exists, is not hidden and is open to the audience; an article that
   * exists and is open to it, whatever became of the post that shows it. One
   * that no longer exists is not listed, though nothing is left to protect of
   * it.
   */
  @Test
  void aListedItemIsStillListedWhileItExistsIsNotHiddenAndIsOpenToItsAudience() {
    ActivityListSelection listedPost = new ActivityListSelection("activity", "1");
    ExoSocialActivity post = activity("1", null, "Post");
    when(activityManager.getActivity("1")).thenReturn(post);
    assertFalse(service.isItemListed(listedPost, viewer()));
    when(activityManager.isActivityViewable(post, viewerIdentity)).thenReturn(true);
    assertTrue(service.isItemListed(listedPost, viewer()));
    // Hidden since: open still, and listed no more
    when(post.isHidden()).thenReturn(true);
    assertTrue(service.isItemOpen(listedPost, viewer()));
    assertFalse(service.isItemListed(listedPost, viewer()));
    // Gone
    assertTrue(service.isItemOpen(new ActivityListSelection("activity", "2"), viewer()));
    assertFalse(service.isItemListed(new ActivityListSelection("activity", "2"), viewer()));

    ActivityListSelection listedArticle = new ActivityListSelection("news", "1");
    News article = article("5", NewsService.POSTED, true, "space");
    when(newsService.buildArticle("1")).thenReturn(article);
    assertFalse(service.isItemListed(listedArticle, viewer()));
    when(newsService.canViewNews(article, VIEWER)).thenReturn(true);
    assertTrue(service.isItemListed(listedArticle, viewer()));
    // To every user recipient: its space's members alone open it
    assertTrue(service.isItemListed(listedArticle, ActivityListAudience.everyUserRecipient(spaceId -> spaceId == 5)));
    assertFalse(service.isItemListed(listedArticle, ActivityListAudience.everyUserRecipient(spaceId -> spaceId != 5)));
    // Gone
    assertTrue(service.isItemOpen(new ActivityListSelection("news", "2"), viewer()));
    assertFalse(service.isItemListed(new ActivityListSelection("news", "2"), viewer()));
  }

  /**
   * An article published to all users, read by a viewer who is not a member
   * of its space: the platform's own rule, canViewNews, answers; a draft is
   * never listed, even to its editor
   */
  @Test
  void aViewerGetsTheArticlesThePlatformLetsThemView() {
    News allArticle = article("5", NewsService.POSTED, true, "all");
    News draft = article("5", NewsService.DRAFT, false, null);
    when(newsService.canViewNews(allArticle, VIEWER)).thenReturn(true);
    assertTrue(service.isOpen(viewer(), null, allArticle));
    News spaceArticle = article("5", NewsService.POSTED, true, "space");
    when(newsService.canViewNews(spaceArticle, VIEWER)).thenReturn(false);
    assertFalse(service.isOpen(viewer(), null, spaceArticle));
    assertFalse(service.isOpen(viewer(), null, draft));
    verify(newsService, never()).canViewNews(draft, VIEWER);
    News noState = article("5", null, false, null);
    when(newsService.canViewNews(noState, VIEWER)).thenReturn(true);
    assertTrue(service.isOpen(viewer(), null, noState));
    assertFalse(service.isOpen(ActivityListAudience.viewer(null), null, allArticle));
  }

  @Test
  void selectedItemsKeepTheirOrderWithoutPeriod() throws Exception {
    ExoSocialActivity post = activity("1", null, "Kudos to the Support team");
    when(activityManager.isActivityViewable(post, viewerIdentity)).thenReturn(true);
    when(activityManager.getActivityTitle(post)).thenReturn("Kudos to the Support team");
    News article = article("5", NewsService.POSTED, true, "all");
    article.setId("9");
    article.setTitle("New travel policy");
    when(newsService.getNewsArticleById("9")).thenReturn(article);
    when(newsService.canViewNews(article, VIEWER)).thenReturn(true);
    ActivityListSettings settings = new ActivityListSettings(ActivityListType.SELECTED, List.of(), List.of(), List.of(), List.of(),
                                                             ActivityListPeriod.CUSTOM, null, null,
                                                             List.of(new ActivityListSelection("news", "9"),
                                                                     new ActivityListSelection("activity", "1"),
                                                                     new ActivityListSelection("activity", "404")),
                                                             3, null, false, null);
    ActivityListResult result = service.getItems(settings, viewer(), Locale.ENGLISH, TODAY);
    assertEquals(List.of("New travel policy", "Kudos to the Support team"), result.items().stream().map(ActivityListItem::title).toList());
    assertEquals("news", result.items().get(0).objectType());
    verify(activityManager, never()).getActivitiesByFilterWithListAccess(any(), any());
  }

  @Test
  void anyActivityFiltersTheCategoriesOfEachItem() throws Exception {
    ExoSocialActivity inCategory = activity("1", null, "In");
    ExoSocialActivity excluded = activity("2", null, "Excluded");
    ExoSocialActivity outside = activity("3", null, "Outside");
    when(inCategory.getCategoryIds()).thenReturn(List.of(1L));
    when(excluded.getCategoryIds()).thenReturn(List.of(1L, 2L));
    when(outside.getCategoryIds()).thenReturn(List.of(3L));
    stubIds(List.of("1", "2", "3"));
    lenient().when(activityManager.isActivityViewable(any(), eq(viewerIdentity))).thenReturn(true);
    lenient().when(activityManager.getActivityTitle(any(ExoSocialActivity.class))).thenReturn("Title");
    ActivityListResult result = service.getItems(settings(ActivityListType.ANY_ACTIVITY, List.of(1L), List.of(2L)),
                                                 viewer(),
                                                 Locale.ENGLISH,
                                                 TODAY);
    assertEquals(List.of("1"), result.items().stream().map(ActivityListItem::activityId).toList());
  }

  /**
   * An article's categories are read from its category links
   * (NewsCategoryPlugin#getCategoryIds), never from its activity's copy:
   * a space article and a target article, whose activities carry other
   * categories, are kept or left out by their own
   */
  @Test
  void articlesAreFilteredByTheirOwnCategories() throws Exception {
    ZoneId zone = ZoneId.of("Europe/Paris");
    long inPeriod = LocalDate.of(2026, 12, 15).atStartOfDay(zone).toInstant().toEpochMilli();
    ExoSocialActivity spaceArticleActivity = activity("1", "news", "Space article");
    when(spaceArticleActivity.getTemplateParams()).thenReturn(Map.of(NewsService.NEWS_ID, "41"));
    lenient().when(spaceArticleActivity.getCategoryIds()).thenReturn(List.of(2L));
    stubIds(List.of("1"));
    News spaceArticle = article("5", NewsService.POSTED, true, "all");
    spaceArticle.setId("41");
    spaceArticle.setTitle("Space article");
    spaceArticle.setActivityId("1");
    when(newsService.getNewsArticleById("41")).thenReturn(spaceArticle);
    lenient().when(newsService.canViewNews(spaceArticle, VIEWER)).thenReturn(true);
    List<MetadataItem> items = List.of(targetItem("42", inPeriod - 10));
    when(newsTargetingService.getNewsTargetItemsByTargetName(eq("snapshot"), anyLong(), anyLong(), eq(0L), eq(3L))).thenReturn(items);
    News targetArticle = article("5", NewsService.POSTED, true, "all");
    targetArticle.setId("42");
    targetArticle.setTitle("Target article");
    targetArticle.setActivityId("2");
    when(newsService.getNewsArticleById("42")).thenReturn(targetArticle);
    lenient().when(newsService.canViewNews(targetArticle, VIEWER)).thenReturn(true);
    ExoSocialActivity targetArticleActivity = activity("2", "news", "Target article");
    lenient().when(targetArticleActivity.getCategoryIds()).thenReturn(List.of(1L));
    newsCategoryPlugin.when(() -> NewsCategoryPlugin.getCategoryIds(spaceArticle)).thenReturn(List.of(1L));
    newsCategoryPlugin.when(() -> NewsCategoryPlugin.getCategoryIds(targetArticle)).thenReturn(List.of(1L, 2L));
    ActivityListSettings settings = new ActivityListSettings(ActivityListType.ARTICLES, List.of(5L), List.of("snapshot"), List.of(1L),
                                                             List.of(2L), ActivityListPeriod.WEEK, null, null, List.of(), 3, null, false,
                                                             null);
    ActivityListResult result = service.getItems(settings, viewer(), Locale.ENGLISH, TODAY);
    assertEquals(List.of("41"), result.items().stream().map(ActivityListItem::objectId).toList());
  }

  /**
   * A target's articles are read within the period, as the query bounds them:
   * the week holding the reference date, from Monday's start to the next
   * Monday's, in the configured zone
   */
  @Test
  void targetArticlesAreReadWithinThePeriod() {
    ZoneId zone = ZoneId.of("Europe/Paris");
    long weekStart = LocalDate.of(2026, 12, 14).atStartOfDay(zone).toInstant().toEpochMilli();
    long weekEnd = LocalDate.of(2026, 12, 21).atStartOfDay(zone).toInstant().toEpochMilli();
    List<MetadataItem> targetItems = List.of(targetItem("12", weekStart + 1000));
    when(newsTargetingService.getNewsTargetItemsByTargetName(eq("snapshot"), anyLong(), anyLong(), eq(0L), eq(3L))).thenReturn(targetItems);
    News article = article("5", NewsService.POSTED, true, "all");
    article.setId("12");
    article.setTitle("The Lyon office opens on Monday");
    when(newsService.getNewsArticleById("12")).thenReturn(article);
    when(newsService.canViewNews(article, VIEWER)).thenReturn(true);
    ActivityListSettings settings = new ActivityListSettings(ActivityListType.ARTICLES, List.of(), List.of("snapshot"), List.of(),
                                                             List.of(), ActivityListPeriod.WEEK, null, null, List.of(), 3, null, false,
                                                             null);
    ActivityListResult result = service.getItems(settings, viewer(), Locale.ENGLISH, TODAY);
    assertEquals(List.of("12"), result.items().stream().map(ActivityListItem::objectId).toList());
    verify(newsTargetingService).getNewsTargetItemsByTargetName("snapshot", weekStart, weekEnd, 0L, 3L);
    verify(newsTargetingService, never()).getNewsTargetItemsByTargetName(eq("snapshot"), anyLong(), anyLong(), eq(3L), anyLong());
  }

  /**
   * The ten further pages bound the whole list, not each source: a space
   * stream whose full pages hold only activities that are gone, and never
   * end, reads its first page and ten further pages, and the list is marked
   * cut. Without the shared bound the read would never end.
   */
  @Test
  void theSourcesShareTheListsPageBound() {
    when(listAccess.loadIdsAsList(anyInt(), anyInt())).thenAnswer(i -> List.of("gone" + i.getArgument(0)));
    ActivityListSettings settings = new ActivityListSettings(ActivityListType.ANY_ACTIVITY, List.of(5L), List.of(), List.of(), List.of(),
                                                             ActivityListPeriod.WEEK, null, null, List.of(), 1, null, false, null);
    ActivityListResult result = assertTimeoutPreemptively(Duration.ofSeconds(10),
                                                          () -> service.getItems(settings, viewer(), Locale.ENGLISH, TODAY));
    assertTrue(result.items().isEmpty());
    assertTrue(result.cut());
    verify(listAccess, org.mockito.Mockito.times(1 + 10)).loadIdsAsList(anyInt(), anyInt());
  }

  /**
   * A source that stops at the bound may hold newer candidates in a page it
   * did not read: the list does not go on with the other sources' older
   * candidates, it keeps what it found, marked cut
   */
  @Test
  void aSourceStoppedAtTheBoundStopsTheList() {
    ZoneId zone = ZoneId.of("Europe/Paris");
    long inPeriod = LocalDate.of(2026, 12, 15).atStartOfDay(zone).toInstant().toEpochMilli();
    // Full pages of activities that are gone, which never end
    when(listAccess.loadIdsAsList(anyInt(), anyInt())).thenAnswer(i -> List.of("goneA" + i.getArgument(0),
                                                                               "goneB" + i.getArgument(0),
                                                                               "goneC" + i.getArgument(0)));
    List<MetadataItem> latestItems = List.of(targetItem("21", inPeriod), targetItem("22", inPeriod - 1));
    lenient().when(newsTargetingService.getNewsTargetItemsByTargetName(eq("latest"), anyLong(), anyLong(), eq(0L), eq(3L))).thenReturn(latestItems);
    for (String newsId : List.of("21", "22")) {
      News article = article("5", NewsService.POSTED, true, "all");
      article.setId(newsId);
      article.setTitle("Article " + newsId);
      lenient().when(newsService.getNewsArticleById(newsId)).thenReturn(article);
      lenient().when(newsService.canViewNews(article, VIEWER)).thenReturn(true);
    }
    ActivityListSettings settings = new ActivityListSettings(ActivityListType.ARTICLES, List.of(5L), List.of("latest"), List.of(),
                                                             List.of(), ActivityListPeriod.WEEK, null, null, List.of(), 3, null, false,
                                                             null);
    ActivityListResult result = service.getItems(settings, viewer(), Locale.ENGLISH, TODAY);
    assertTrue(result.items().isEmpty());
    assertTrue(result.cut());
  }

  /**
   * Articles with no activity are each listed: the list tells items apart by
   * their activity, or by the article itself when it has none, even when the
   * article's id is another item's activity id
   */
  @Test
  void articlesWithNoActivityAreEachListed() {
    ZoneId zone = ZoneId.of("Europe/Paris");
    long inPeriod = LocalDate.of(2026, 12, 15).atStartOfDay(zone).toInstant().toEpochMilli();
    List<MetadataItem> items = List.of(targetItem("31", inPeriod), targetItem("32", inPeriod - 1), targetItem("33", inPeriod - 2));
    when(newsTargetingService.getNewsTargetItemsByTargetName(eq("snapshot"), anyLong(), anyLong(), eq(0L), eq(3L))).thenReturn(items);
    // Article 33 is displayed by activity 31, the id of the article above
    News displayed = article("5", NewsService.POSTED, true, "all");
    displayed.setId("33");
    displayed.setTitle("Article 33");
    displayed.setActivityId("31");
    when(newsService.getNewsArticleById("33")).thenReturn(displayed);
    when(newsService.canViewNews(displayed, VIEWER)).thenReturn(true);
    activity("31", "news", "Article 33");
    for (String newsId : List.of("31", "32")) {
      News article = article("5", NewsService.POSTED, true, "all");
      article.setId(newsId);
      article.setTitle("Article " + newsId);
      when(newsService.getNewsArticleById(newsId)).thenReturn(article);
      when(newsService.canViewNews(article, VIEWER)).thenReturn(true);
    }
    ActivityListSettings settings = new ActivityListSettings(ActivityListType.ARTICLES, List.of(), List.of("snapshot"), List.of(),
                                                             List.of(), ActivityListPeriod.WEEK, null, null, List.of(), 3, null, false,
                                                             null);
    ActivityListResult result = service.getItems(settings, viewer(), Locale.ENGLISH, TODAY);
    assertEquals(List.of("31", "32", "33"), result.items().stream().map(ActivityListItem::objectId).toList());
  }

  /**
   * An article published to a news target without a post in the stream has
   * a hidden activity: it is listed from its target and when selected, its
   * own state deciding
   */
  @Test
  void anArticlePublishedWithoutStreamPostIsListed() {
    ZoneId zone = ZoneId.of("Europe/Paris");
    long inPeriod = LocalDate.of(2026, 12, 15).atStartOfDay(zone).toInstant().toEpochMilli();
    List<MetadataItem> items = List.of(targetItem("51", inPeriod));
    when(newsTargetingService.getNewsTargetItemsByTargetName(eq("snapshot"), anyLong(), anyLong(), eq(0L), eq(3L))).thenReturn(items);
    News announcement = article("5", NewsService.POSTED, true, "all");
    announcement.setId("51");
    announcement.setTitle("Announcement");
    announcement.setActivityId("61");
    when(newsService.getNewsArticleById("51")).thenReturn(announcement);
    when(newsService.canViewNews(announcement, VIEWER)).thenReturn(true);
    ExoSocialActivity hiddenActivity = activity("61", "news", "Announcement");
    // Read by no listing rule: an activity refusal would read it
    lenient().when(hiddenActivity.isHidden()).thenReturn(true);
    ActivityListSettings targetList = new ActivityListSettings(ActivityListType.ARTICLES, List.of(), List.of("snapshot"), List.of(),
                                                               List.of(), ActivityListPeriod.WEEK, null, null, List.of(), 3, null, false,
                                                               null);
    assertEquals(List.of("51"), service.getItems(targetList, viewer(), Locale.ENGLISH, TODAY).items().stream().map(ActivityListItem::objectId).toList());
    ActivityListSettings selectedList = new ActivityListSettings(ActivityListType.SELECTED, List.of(), List.of(), List.of(), List.of(),
                                                                 ActivityListPeriod.WEEK, null, null,
                                                                 List.of(new ActivityListSelection("news", "51")), 3, null, false, null);
    assertEquals(List.of("51"),
                 service.getItems(selectedList, viewer(), Locale.ENGLISH, TODAY).items().stream().map(ActivityListItem::objectId).toList());
  }

  /**
   * An article reached from two news targets, or from a space stream and a
   * target, is listed once
   */
  @Test
  void anArticleReachedTwiceIsListedOnce() {
    ZoneId zone = ZoneId.of("Europe/Paris");
    long inPeriod = LocalDate.of(2026, 12, 15).atStartOfDay(zone).toInstant().toEpochMilli();
    ExoSocialActivity spaceActivity = activity("71", "news", "Shared");
    when(spaceActivity.getTemplateParams()).thenReturn(Map.of(NewsService.NEWS_ID, "81"));
    stubIds(List.of("71"));
    News shared = article("5", NewsService.POSTED, true, "all");
    shared.setId("81");
    shared.setTitle("Shared");
    shared.setActivityId("71");
    when(newsService.getNewsArticleById("81")).thenReturn(shared);
    when(newsService.canViewNews(shared, VIEWER)).thenReturn(true);
    List<MetadataItem> snapshotItems = List.of(targetItem("81", inPeriod - 5));
    List<MetadataItem> latestItems = List.of(targetItem("81", inPeriod - 6));
    when(newsTargetingService.getNewsTargetItemsByTargetName(eq("snapshot"), anyLong(), anyLong(), eq(0L), eq(1L))).thenReturn(snapshotItems);
    when(newsTargetingService.getNewsTargetItemsByTargetName(eq("latest"), anyLong(), anyLong(), eq(0L), eq(1L))).thenReturn(latestItems);
    ActivityListSettings settings = new ActivityListSettings(ActivityListType.ARTICLES, List.of(5L), List.of("snapshot", "latest"),
                                                             List.of(), List.of(), ActivityListPeriod.WEEK, null, null, List.of(), 1,
                                                             null, false, null);
    ActivityListResult result = service.getItems(settings, viewer(), Locale.ENGLISH, TODAY);
    assertEquals(List.of("81"), result.items().stream().map(ActivityListItem::objectId).toList());
    assertFalse(result.hasMore());
  }

  /**
   * A space and a news target share the list's further pages: with sparse
   * space pages (one activity among ids that are gone) and full target pages,
   * none the viewer may open, dated in turns, both sources read at most their
   * first pages and ten further pages between them, and the list is cut
   */
  @Test
  void aSpaceAndATargetShareTheListsPageBound() {
    ZoneId zone = ZoneId.of("Europe/Paris");
    long base = LocalDate.of(2026, 12, 16).atStartOfDay(zone).toInstant().toEpochMilli();
    when(listAccess.loadIdsAsList(anyInt(), anyInt())).thenAnswer(i -> {
      int page = (int) i.getArgument(0) / 3;
      ExoSocialActivity live = activity(String.valueOf(5000 + page), null, "Post " + page);
      lenient().when(live.getPostedTime()).thenReturn(base - 2000L * page);
      return List.of(String.valueOf(5000 + page), "goneA" + page, "goneB" + page);
    });
    when(newsTargetingService.getNewsTargetItemsByTargetName(eq("latest"), anyLong(), anyLong(), anyLong(), eq(3L))).thenAnswer(i -> {
      long page = (long) i.getArgument(3) / 3;
      return List.of(targetItem("t" + page + "a", base - 2000L * page - 1000),
                     targetItem("t" + page + "b", base - 2000L * page - 1001),
                     targetItem("t" + page + "c", base - 2000L * page - 1002));
    });
    ActivityListSettings settings = new ActivityListSettings(ActivityListType.ARTICLES, List.of(5L), List.of("latest"), List.of(),
                                                             List.of(), ActivityListPeriod.WEEK, null, null, List.of(), 3, null, false,
                                                             null);
    ActivityListResult result = assertTimeoutPreemptively(Duration.ofSeconds(10),
                                                          () -> service.getItems(settings, viewer(), Locale.ENGLISH, TODAY));
    assertTrue(result.items().isEmpty());
    assertTrue(result.cut());
    long reads = org.mockito.Mockito.mockingDetails(listAccess).getInvocations().size()
        + org.mockito.Mockito.mockingDetails(newsTargetingService)
                             .getInvocations()
                             .stream()
                             .filter(invocation -> invocation.getMethod().getName().equals("getNewsTargetItemsByTargetName"))
                             .count();
    assertTrue(reads <= 2 + 10, "pages read: " + reads);
  }

  /**
   * A target's full page is followed by its next one: the item that tells
   * "See All" comes from the second page
   */
  @Test
  void aTargetIsReadPastItsFirstFullPage() {
    ZoneId zone = ZoneId.of("Europe/Paris");
    long inPeriod = LocalDate.of(2026, 12, 15).atStartOfDay(zone).toInstant().toEpochMilli();
    List<MetadataItem> firstPage = List.of(targetItem("101", inPeriod), targetItem("102", inPeriod - 1), targetItem("103", inPeriod - 2));
    List<MetadataItem> secondPage = List.of(targetItem("104", inPeriod - 3));
    when(newsTargetingService.getNewsTargetItemsByTargetName(eq("snapshot"), anyLong(), anyLong(), eq(0L), eq(3L))).thenReturn(firstPage);
    when(newsTargetingService.getNewsTargetItemsByTargetName(eq("snapshot"), anyLong(), anyLong(), eq(3L), eq(3L))).thenReturn(secondPage);
    for (String newsId : List.of("101", "102", "103", "104")) {
      News article = article("5", NewsService.POSTED, true, "all");
      article.setId(newsId);
      article.setTitle("Article " + newsId);
      when(newsService.getNewsArticleById(newsId)).thenReturn(article);
      when(newsService.canViewNews(article, VIEWER)).thenReturn(true);
    }
    ActivityListSettings settings = new ActivityListSettings(ActivityListType.ARTICLES, List.of(), List.of("snapshot"), List.of(),
                                                             List.of(), ActivityListPeriod.WEEK, null, null, List.of(), 3, null, false,
                                                             null);
    ActivityListResult result = service.getItems(settings, viewer(), Locale.ENGLISH, TODAY);
    assertEquals(List.of("101", "102", "103"), result.items().stream().map(ActivityListItem::objectId).toList());
    assertTrue(result.hasMore());
  }

  /**
   * The same article selected as its activity and as its article is listed
   * once
   */
  @Test
  void anArticleSelectedTwiceIsListedOnce() {
    ExoSocialActivity articleActivity = activity("91", "news", "Twice");
    when(articleActivity.getTemplateParams()).thenReturn(Map.of(NewsService.NEWS_ID, "92"));
    News twice = article("5", NewsService.POSTED, true, "all");
    twice.setId("92");
    twice.setTitle("Twice");
    twice.setActivityId("91");
    when(newsService.getNewsArticleById("92")).thenReturn(twice);
    when(newsService.canViewNews(twice, VIEWER)).thenReturn(true);
    ActivityListSettings settings = new ActivityListSettings(ActivityListType.SELECTED, List.of(), List.of(), List.of(), List.of(),
                                                             ActivityListPeriod.WEEK, null, null,
                                                             List.of(new ActivityListSelection("activity", "91"),
                                                                     new ActivityListSelection("news", "92")),
                                                             3, null, false, null);
    assertEquals(List.of("92"), service.getItems(settings, viewer(), Locale.ENGLISH, TODAY).items().stream().map(ActivityListItem::objectId).toList());
  }

  @Test
  void noSourceOrAnInvalidChosenPeriodListsNothing() throws Exception {
    ActivityListSettings noSource = new ActivityListSettings(ActivityListType.ANY_ACTIVITY, List.of(), List.of(), List.of(), List.of(),
                                                             ActivityListPeriod.WEEK, null, null, List.of(), 3, null, true, null);
    assertTrue(service.getItems(noSource, viewer(), Locale.ENGLISH, TODAY).items().isEmpty());
    ActivityListSettings invalid = new ActivityListSettings(ActivityListType.ANY_ACTIVITY, List.of(5L), List.of(), List.of(), List.of(),
                                                            ActivityListPeriod.CUSTOM, TODAY, TODAY.minusDays(1), List.of(), 3, null,
                                                            true, null);
    assertTrue(service.getItems(invalid, viewer(), Locale.ENGLISH, TODAY).items().isEmpty());
    verify(activityManager, never()).getActivitiesByFilterWithListAccess(any(), any());
  }

  @Test
  void anUnknownTimeZoneIsTheServerZone() {
    ReflectionTestUtils.setField(service, "timeZone", "Mars/Olympus_Mons");
    ReflectionTestUtils.setField(service, "zone", null);
    assertEquals(ZoneId.systemDefault(), service.getZone());
  }

  /** A newsletter's titles are made for no reader, a post that links itself included; a page's viewer keeps their own */
  @Test
  void aNewslettersTitleNeverHoldsTheStoredTitleOfAnotherContent() {
    ExoSocialActivity post = activity("1", null, "<a data-object=\"activity:1\">Me</a> <a data-object=\"notes:5\">Secret</a>");
    when(activityManager.getActivity("1")).thenReturn(post);
    when(activityManager.getActivityTitle(post)).thenReturn("<a data-object=\"activity:1\">Me</a> <a data-object=\"notes:5\">Secret</a>");
    ActivityStream stream = mock(ActivityStream.class);
    when(stream.getType()).thenReturn(ActivityStream.Type.SPACE);
    when(stream.getPrettyId()).thenReturn("marketing");
    when(post.getActivityStream()).thenReturn(stream);
    htmlUtils.when(() -> HtmlUtils.transform(any(), any())).thenAnswer(call -> {
      io.meeds.social.html.model.HtmlTransformerContext context = call.getArgument(1);
      return context != null && context.isSystem() && Locale.FRENCH.equals(context.getLocale()) ? "restricted" : call.getArgument(0);
    });
    ActivityListSettings settings = new ActivityListSettings(ActivityListType.SELECTED, List.of(), List.of(), List.of(), List.of(), null, null, null,
                                                             List.of(new io.meeds.content.activitylist.model.ActivityListSelection("activity", "1")), 5, null, false, null);

    assertEquals("restricted",
                 service.getItems(settings, ActivityListAudience.everyUserRecipient(spaceId -> true), Locale.FRENCH, LocalDate.now()).items().getFirst().title());

    when(activityManager.getActivityTitle(post)).thenReturn("Hello <a data-object=\"notes:5\">Note</a>");
    when(activityManager.isActivityViewable(post, viewerIdentity)).thenReturn(true);
    assertEquals("Hello Note", service.getItems(settings, viewer(), Locale.FRENCH, LocalDate.now()).items().getFirst().title());
    htmlUtils.verify(() -> HtmlUtils.transform("Hello <a data-object=\"notes:5\">Note</a>", null));
  }

  @Test
  void anArticleOpenToEveryoneLeadsToItsPublicPageInANewsletterSentToNoUser() {
    News article = article("5", NewsService.POSTED, true, "all");
    article.setId("9");
    article.setTitle("Open");
    article.setLang("fr");
    when(newsService.getNewsArticleById("9")).thenReturn(article);
    when(newsService.canViewNews(article, VIEWER)).thenReturn(true);
    when(newsService.getContentLinkReaders(article, null)).thenReturn(new io.meeds.social.cms.model.ContentLinkReaders(true, null, null, "/portal/news-detail?newsId=9&type=article"),
                                                                      new io.meeds.social.cms.model.ContentLinkReaders(true, null, null, "/portal/news-detail?newsId=9&type=article"),
                                                                      new io.meeds.social.cms.model.ContentLinkReaders(false, null, null, null));
    ActivityListSettings settings = new ActivityListSettings(ActivityListType.SELECTED, List.of(), List.of(), List.of(), List.of(), null, null, null,
                                                             List.of(new io.meeds.content.activitylist.model.ActivityListSelection("news", "9")), 5, null, false, null);

    assertEquals("/portal/news-detail?newsId=9&type=article&lang=fr",
                 service.getItems(settings, ActivityListAudience.lastEditor(VIEWER), Locale.FRENCH, LocalDate.now()).items().getFirst().url());
    article.setLang(null);
    assertEquals("/portal/news-detail?newsId=9&type=article",
                 service.getItems(settings, ActivityListAudience.lastEditor(VIEWER), Locale.FRENCH, LocalDate.now()).items().getFirst().url());
    assertTrue(service.getItems(settings, ActivityListAudience.lastEditor(VIEWER), Locale.FRENCH, LocalDate.now()).items().getFirst().url().startsWith("/portal/dw/"));
  }

  @Test
  void anItemsNumbersAreItsActivitysAndNoneOnceItIsGone() {
    ExoSocialActivity post = activity("9", null, "Post");
    lenient().when(post.getNumberOfLikes()).thenReturn(24);
    when(activityManager.getActivity("9")).thenReturn(post);
    when(activityManager.getNumberOfAllComments("9")).thenReturn(8);
    News article = article("5", NewsService.POSTED, true, "all");
    when(newsService.buildArticle("1")).thenReturn(article);

    assertEquals(new ActivityListItemNumbers(24, 8), service.getItemNumbers(new ActivityListSelection("activity", "9")));
    article.setActivityId("9");
    assertEquals(new ActivityListItemNumbers(24, 8), service.getItemNumbers(new ActivityListSelection("news", "1")));
    article.setActivityId(null);
    assertEquals(new ActivityListItemNumbers(0, 0), service.getItemNumbers(new ActivityListSelection("news", "1")));
    article.setActivityId("10");
    assertNull(service.getItemNumbers(new ActivityListSelection("news", "1")));
    assertNull(service.getItemNumbers(new ActivityListSelection("news", "2")));
    assertNull(service.getItemNumbers(new ActivityListSelection("activity", "10")));
  }

  /**
   * The manager who edits a newsletter is told each item its recipients keep
   * from being listed, by its title only when they can open it themselves,
   * and nothing of those met once the list is full
   */
  @Test
  void theManagerIsToldWhatTheRecipientsLeaveOutOfTheList() throws Exception {
    activity("5", null, "Unknown to the manager");
    ExoSocialActivity readable = activity("1", null, "Readable by the manager");
    activity("2", null, "Unknown to the manager too");
    ExoSocialActivity listed = activity("3", "news", "Listed");
    when(listed.getTemplateParams()).thenReturn(Map.of(NewsService.NEWS_ID, "33"));
    ExoSocialActivity later = activity("4", null, "After the last one listed");
    stubIds(List.of("5", "1", "2", "3", "4"));
    News article = article("5", NewsService.POSTED, true, "all");
    article.setId("33");
    article.setActivityId("3");
    article.setTitle("Listed");
    when(newsService.getNewsArticleById("33")).thenReturn(article);
    lenient().when(activityManager.isActivityViewable(readable, viewerIdentity)).thenReturn(true);
    lenient().when(activityManager.isActivityViewable(later, viewerIdentity)).thenReturn(true);
    lenient().when(activityManager.getActivityTitle(any(ExoSocialActivity.class))).thenAnswer(i -> ((ExoSocialActivity) i.getArgument(0)).getTitle());
    ActivityListSettings settings = withLimit(settings(ActivityListType.ANY_ACTIVITY, List.of(), List.of()), 1);
    ActivityListAudience recipients = ActivityListAudience.everyUserRecipient(spaceId -> false);

    ActivityListResult told = service.getItems(settings, recipients.toldTo(VIEWER), Locale.ENGLISH, TODAY);
    assertEquals(List.of("3"), told.items().stream().map(ActivityListItem::activityId).toList());
    assertEquals(List.of(new ActivityListLeftOutItem(null, ActivityListLeftOutReason.RECIPIENTS),
                         new ActivityListLeftOutItem("Readable by the manager", ActivityListLeftOutReason.RECIPIENTS),
                         new ActivityListLeftOutItem(null, ActivityListLeftOutReason.RECIPIENTS)),
                 told.leftOut());

    ActivityListResult untold = service.getItems(settings, recipients, Locale.ENGLISH, TODAY);
    assertEquals(told.items(), untold.items());
    assertTrue(untold.leftOut().isEmpty());
  }

  /**
   * Among selected items, one that is not published is told as such, by its
   * title only to a manager who can open it; for a newsletter sent to no user in
   * particular, the manager's own access is what leaves an item out
   */
  @Test
  void theReasonOfASelectedItemLeftOutIsTold() {
    News draft = article("5", "draft", false, null);
    draft.setId("9");
    draft.setTitle("Not published yet");
    when(newsService.getNewsArticleById("9")).thenReturn(draft);
    lenient().when(newsService.canViewNews(draft, VIEWER)).thenReturn(true);
    News hidden = article("5", "draft", false, null);
    hidden.setId("8");
    hidden.setTitle("Nobody else's draft");
    when(newsService.getNewsArticleById("8")).thenReturn(hidden);
    News untitled = article("5", "draft", false, null);
    untitled.setId("7");
    untitled.setTitle(" ");
    when(newsService.getNewsArticleById("7")).thenReturn(untitled);
    lenient().when(newsService.canViewNews(untitled, VIEWER)).thenReturn(true);
    activity("1", null, "Out of reach");
    ActivityListSettings settings = new ActivityListSettings(ActivityListType.SELECTED, List.of(), List.of(), List.of(), List.of(),
                                                             ActivityListPeriod.CUSTOM, null, null,
                                                             List.of(new ActivityListSelection("news", "9"),
                                                                     new ActivityListSelection("news", "8"),
                                                                     new ActivityListSelection("news", "7"),
                                                                     new ActivityListSelection("activity", "1"),
                                                                     new ActivityListSelection("activity", "404")),
                                                             3, null, false, null);
    ActivityListResult result = service.getItems(settings, ActivityListAudience.lastEditor(VIEWER).toldTo(VIEWER), Locale.ENGLISH, TODAY);
    assertTrue(result.items().isEmpty());
    assertEquals(List.of(new ActivityListLeftOutItem("Not published yet", ActivityListLeftOutReason.NOT_PUBLISHED),
                         new ActivityListLeftOutItem(null, ActivityListLeftOutReason.EDITOR),
                         new ActivityListLeftOutItem(result.leftOut().get(2).title(), ActivityListLeftOutReason.NOT_PUBLISHED),
                         new ActivityListLeftOutItem(null, ActivityListLeftOutReason.EDITOR)),
                 result.leftOut());
    // An item with no title is told by its address
    assertTrue(result.leftOut().get(2).title().startsWith("/"), result.leftOut().get(2).title());
  }

  private void stubIds(List<String> ids) {
    when(listAccess.loadIdsAsList(anyInt(), anyInt())).thenAnswer(i -> {
      int offset = i.getArgument(0);
      int limit = i.getArgument(1);
      return ids.subList(Math.min(offset, ids.size()), Math.min(offset + limit, ids.size()));
    });
  }

  private ActivityListAudience viewer() {
    return ActivityListAudience.viewer(VIEWER);
  }

  private ActivityListSettings settings(ActivityListType type, List<Long> include, List<Long> exclude) {
    return new ActivityListSettings(type, List.of(5L), List.of(), include, exclude, ActivityListPeriod.WEEK, null, null, List.of(), 3,
                                    null, true, null);
  }

  private ActivityListSettings withLimit(ActivityListSettings settings, int limit) {
    return new ActivityListSettings(settings.type(), settings.spaceIds(), settings.targetNames(), settings.includeCategoryIds(),
                                    settings.excludeCategoryIds(), settings.period(), null, null, List.of(), limit, null, true, null);
  }

  private ExoSocialActivity activity(String id, String type, String title) {
    ExoSocialActivity activity = mock(ExoSocialActivity.class);
    lenient().when(activity.getId()).thenReturn(id);
    lenient().when(activity.getType()).thenReturn(type);
    lenient().when(activity.getTitle()).thenReturn(title);
    lenient().when(activity.getPostedTime()).thenReturn(1_000_000L - Long.parseLong(id));
    lenient().when(activity.getTemplateParams()).thenReturn(Map.of());
    lenient().when(activityManager.getActivity(id)).thenReturn(activity);
    return activity;
  }

  private News article(String spaceId, String state, boolean published, String audience) {
    News article = new News();
    article.setSpaceId(spaceId);
    article.setPublicationState(state);
    article.setPublished(published);
    article.setAudience(audience);
    return article;
  }

  private MetadataItem targetItem(String newsId, long createdDate) {
    MetadataItem item = mock(MetadataItem.class);
    lenient().when(item.getObjectId()).thenReturn(newsId);
    lenient().when(item.getCreatedDate()).thenReturn(createdDate);
    return item;
  }

}
