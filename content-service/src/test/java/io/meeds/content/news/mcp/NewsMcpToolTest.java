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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.UserPortalConfigService;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.core.manager.ActivityManager;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.processor.I18NActivityProcessor;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.upload.UploadService;
import org.exoplatform.wiki.WikiException;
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
import io.meeds.mcp.server.tool.model.SpaceModel;
import io.meeds.mcp.server.tool.model.UserModel;
import io.meeds.mcp.server.tool.util.SpaceToolUtils;
import io.meeds.mcp.server.tool.util.UploadToolUtils;
import io.meeds.mcp.server.tool.util.UserToolUtils;
import io.meeds.mcp.server.util.McpToolUtils;
import io.meeds.notes.model.NoteFeaturedImage;
import io.meeds.notes.model.NotePageProperties;
import io.meeds.portal.permlink.service.PermanentLinkService;
import io.meeds.social.translation.service.TranslationService;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@RunWith(MockitoJUnitRunner.class)
public class NewsMcpToolTest {

  private static final String     CONTENT  = "Content";

  private static final String     SUMMARY  = "Summary";

  private static final String     STORED_BODY      = "<p>Ask @mary</p>";

  private static final String     MENTION_LINK     =
                                               "<a class=\"user-suggester\" href=\"/portal/dw/profile/mary\">Mary</a>";

  private static final String     TITLE    = "Title";

  private static final String     USER     = "root";

  private static final long       NEWS_ID  = 12L;

  private static final long       SPACE_ID = 33L;

  @Mock
  private PortalContainer         container;

  @Mock
  private SpaceService            spaceService;

  @Mock
  private ActivityManager         activityManager;

  @Mock
  private PermanentLinkService    permanentLinkService;

  @Mock
  private I18NActivityProcessor   i18NActivityProcessor;

  @Mock
  private IdentityManager         identityManager;

  @Mock
  private NewsService             newsService;

  @Mock
  private UserACL                 userAcl;

  @Mock
  private ProfilePropertyService  profilePropertyService;

  @Mock
  private TranslationService      translationService;

  @Mock
  private UserPortalConfigService portalConfigService;

  @Mock
  private NoteService             noteService;

  @Mock
  private UploadService           uploadService;

  @Mock
  private AttachmentService       attachmentService;

  @Mock
  private FileService             fileService;

  @Mock
  private NewsTargetingService    newsTargetingService;

  @Mock
  private Identity                currentIdentity;

  @Mock
  private ArticleSpaceScopeResolver spaceScopeResolver;

  /** The acting identity the static mocks give, null for none. */
  private ActingIdentity          actingIdentity;

  /** True when the static mocks fail to read the acting identity. */
  private boolean                 actingIdentityUnreadable;

  private NewsMcpTool             tool;

  @Before
  public void setUp() {
    when(container.getComponentInstanceOfType(SpaceService.class)).thenReturn(spaceService);
    when(container.getComponentInstanceOfType(ActivityManager.class)).thenReturn(activityManager);
    when(container.getComponentInstanceOfType(PermanentLinkService.class)).thenReturn(permanentLinkService);
    when(container.getComponentInstanceOfType(I18NActivityProcessor.class)).thenReturn(i18NActivityProcessor);
    when(container.getComponentInstanceOfType(IdentityManager.class)).thenReturn(identityManager);
    when(container.getComponentInstanceOfType(NewsService.class)).thenReturn(newsService);
    when(container.getComponentInstanceOfType(UserACL.class)).thenReturn(userAcl);
    when(container.getComponentInstanceOfType(ProfilePropertyService.class)).thenReturn(profilePropertyService);
    when(container.getComponentInstanceOfType(TranslationService.class)).thenReturn(translationService);
    when(container.getComponentInstanceOfType(UserPortalConfigService.class)).thenReturn(portalConfigService);
    when(container.getComponentInstanceOfType(NoteService.class)).thenReturn(noteService);
    when(container.getComponentInstanceOfType(UploadService.class)).thenReturn(uploadService);
    when(container.getComponentInstanceOfType(AttachmentService.class)).thenReturn(attachmentService);
    when(container.getComponentInstanceOfType(FileService.class)).thenReturn(fileService);
    when(container.getComponentInstanceOfType(NewsTargetingService.class)).thenReturn(newsTargetingService);

    lenient().when(currentIdentity.getUserId()).thenReturn(USER);
    lenient().when(userAcl.getUserIdentity(USER)).thenReturn(currentIdentity);

    PortalConfig portalConfig = mock(PortalConfig.class);
    lenient().when(portalConfig.getName()).thenReturn("intranet");
    lenient().when(portalConfigService.getDefaultSite(USER)).thenReturn(portalConfig);

    tool = new TestableNewsMcpTool(container);
  }

  @Test(expected = IllegalArgumentException.class)
  public void createNewsWhenSpaceIdMissingShouldThrowException() throws Exception { // NOSONAR
    tool.createNews(TITLE, SUMMARY, CONTENT, 0);
  }

  @Test(expected = IllegalArgumentException.class)
  public void createNewsWhenTitleBlankShouldThrowException() throws Exception { // NOSONAR
    tool.createNews(" ", SUMMARY, CONTENT, SPACE_ID);
  }

  @Test(expected = IllegalArgumentException.class)
  public void createNewsWhenContentBlankShouldThrowException() throws Exception { // NOSONAR
    tool.createNews(TITLE, SUMMARY, " ", SPACE_ID);
  }

  @Test(expected = ObjectNotFoundException.class)
  public void createNewsWhenSpaceDoesNotExistShouldThrowException() throws Exception { // NOSONAR
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(null);

    tool.createNews(TITLE, SUMMARY, CONTENT, SPACE_ID);
  }

  @Test(expected = IllegalAccessException.class)
  public void createNewsWhenUserCannotCreateNewsShouldThrowException() throws Exception { // NOSONAR
    Space space = mockSpace();

    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(space);
    when(newsService.canCreateNews(space, currentIdentity)).thenReturn(false);

    tool.createNews(TITLE, SUMMARY, CONTENT, SPACE_ID);
  }

  @Test
  public void createNewsShouldCreateAndReturnNewsModel() throws Exception { // NOSONAR
    Space space = mockSpace();
    News createdNews = mockNews();

    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(space);
    when(newsService.canCreateNews(space, currentIdentity)).thenReturn(true);
    when(newsService.createNewsArticlePage(any(News.class), eq(USER))).thenReturn(createdNews);
    when(newsService.getNewsArticleById(String.valueOf(NEWS_ID))).thenReturn(createdNews);

    NewsModel result = runWithStaticMocks(() -> tool.createNews(TITLE, SUMMARY, "**Content**", SPACE_ID));

    assertEquals(NEWS_ID, result.id());
    assertEquals(TITLE, result.title());
    // The article's page link, absolute on this platform, under the field
    // name link finders read
    assertEquals("https://meeds.test/news/" + NEWS_ID, result.url());
    verify(newsService).createNewsArticlePage(any(News.class), eq(USER));
  }

  /**
   * An article with no page URL gets neither access_url nor url, instead of
   * the bare domain in one and nothing in the other.
   */
  @Test
  public void createNewsWhenArticleHasNoPageUrlShouldLeaveBothUrlsOut() throws Exception { // NOSONAR
    Space space = mockSpace();
    News createdNews = mockNews();
    lenient().when(createdNews.getUrl()).thenReturn(null);

    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(space);
    when(newsService.canCreateNews(space, currentIdentity)).thenReturn(true);
    when(newsService.createNewsArticlePage(any(News.class), eq(USER))).thenReturn(createdNews);
    when(newsService.getNewsArticleById(String.valueOf(NEWS_ID))).thenReturn(createdNews);

    NewsModel result = runWithStaticMocks(() -> tool.createNews(TITLE, SUMMARY, "**Content**", SPACE_ID));

    assertEquals(NEWS_ID, result.id());
    assertNull(result.accessUrl());
    assertNull(result.url());
  }

  @Test(expected = IllegalArgumentException.class)
  public void updateNewsWhenNewsIdInvalidShouldThrowException() throws Exception { // NOSONAR
    tool.updateNews(0, TITLE, SUMMARY, CONTENT, "en");
  }

  @Test(expected = ObjectNotFoundException.class)
  public void updateNewsWhenNewsDoesNotExistShouldThrowException() throws Exception { // NOSONAR
    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                    eq(currentIdentity),
                                    eq(false),
                                    anyString(),
                                    any())).thenReturn(null);

    tool.updateNews(NEWS_ID, TITLE, SUMMARY, CONTENT, "en");
  }

  @Test(expected = IllegalAccessException.class)
  public void updateNewsWhenUserCannotEditShouldThrowException() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();

    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                    eq(currentIdentity),
                                    eq(false),
                                    anyString(),
                                    any())).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(false);

    tool.updateNews(NEWS_ID, TITLE, SUMMARY, CONTENT, "en");
  }

  /**
   * Outside a run limited to a space, an article another member owns is updated as before, on the edit right alone.
   * Mutant: the owner guard applied outside a run limited to a space.
   */
  @Test
  public void updateNewsShouldUpdateTitleSummaryAndContent() throws Exception { // NOSONAR
    actingIdentity = limitedTo(null);
    updateTitleSummaryAndContent("someone");
  }

  /**
   * In a run limited to a space, the user's own article is updated.
   * Mutant: the guard refusing the user's own article.
   */
  @Test
  public void updateNewsShouldUpdateTitleSummaryAndContentOnTheUsersOwnArticleInASpaceScopedRun() throws Exception { // NOSONAR
    actingIdentity = limitedTo(SPACE_ID);
    updateTitleSummaryAndContent(USER);
  }

  /**
   * Runs the edit on an article of the given owner, which the current user
   * may edit, and checks it is written.
   *
   * @param owner the owner of the article
   * @throws Exception when the edit fails
   */
  private void updateTitleSummaryAndContent(String owner) throws Exception {
    News news = mockNews();
    lenient().when(news.getOwner()).thenReturn(owner);
    Space space = mockSpace();
    mockUserIdentity();

    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                    eq(currentIdentity),
                                    eq(false),
                                    anyString(),
                                    any())).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);
    when(newsService.updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString()))
                                                                                                       .thenReturn(news);

    NewsModel result = runWithStaticMocks(() -> tool.updateNews(NEWS_ID, "Updated", "Updated summary", "Updated content", "en"));

    assertEquals(NEWS_ID, result.id());
    verify(news).setTitle("Updated");
    verify(news).setBody("<p>Updated content</p>");
    // title/body persisted via CONTENT_AND_TITLE, then the article is refreshed
    verify(newsService, atLeastOnce()).updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString());
    // summary persisted as note metadata (not via CONTENT_AND_TITLE)
    verify(noteService).saveNoteMetadata(any(NotePageProperties.class), eq("en"), eq(1L));
    assertEquals("Updated summary", news.getProperties().getSummary());
  }

  @Test(expected = ObjectNotFoundException.class)
  public void deleteNewsWhenNewsDoesNotExistShouldThrowException() throws Exception { // NOSONAR
    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString()))
                                                                                                           .thenReturn(null);

    tool.deleteNews(NEWS_ID);
  }

  @Test
  public void deleteNewsShouldDeleteArticle() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString()))
                                                                                                           .thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);

    tool.deleteNews(NEWS_ID);

    verify(newsService).deleteNews(String.valueOf(NEWS_ID), currentIdentity, NewsObjectType.ARTICLE.name());
  }

  @Test
  public void getNewsByIdShouldReturnNewsModel() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();

    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                    eq(currentIdentity),
                                    eq(false),
                                    anyString(),
                                    any())).thenReturn(news);
    when(newsService.canViewNews(news, USER)).thenReturn(true);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);

    NewsModel result = runWithStaticMocks(() -> tool.getNewsById(NEWS_ID, null));

    assertEquals(NEWS_ID, result.id());
    assertEquals(TITLE, result.title());
  }

  @Test(expected = IllegalAccessException.class)
  public void getNewsByIdWhenUserCannotViewShouldThrowException() throws Exception { // NOSONAR
    News news = mockNews();

    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                    eq(currentIdentity),
                                    eq(false),
                                    anyString(),
                                    any())).thenReturn(news);
    when(newsService.canViewNews(news, USER)).thenReturn(false);

    tool.getNewsById(NEWS_ID, null);
  }

  /**
   * A listed article carries its summary and its full content, so that
   * get_news_list's description may say a listed article needs no read with
   * get_news_by_id (EXO-97909). Mutants: the summary or the content left out
   * of the listed article.
   */
  @Test
  public void aListedArticleCarriesItsSummaryAndItsContent() throws Exception { // NOSONAR
    News news = mockNews();
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(Collections.singletonList(news));
    Space space = mockSpace();
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(space);
    when(spaceService.canViewSpace(space, USER)).thenReturn(true);

    NewsModel model = runWithStaticMocks(() -> tool.getNewsList(SPACE_ID, null, null, null)).get(0);

    assertEquals(SUMMARY, model.summary());
    assertEquals("<p>Content</p>", model.content());
  }

  /**
   * An article posted in its space and published to no news target is no
   * draft: is_draft is false and publication_state is posted, while
   * published_to_news_targets stays false (EXO-95697); it is published in
   * its space, published_in_space true, and the answer names its fields so
   * that no key reads as « published at all » (EXO-95864).
   * Mutants: is_draft computed again from the news targets flag;
   * published_in_space from the news targets flag; the former is_published
   * key back.
   */
  @Test
  public void anArticlePostedOnlyInItsSpaceIsNoDraft() throws Exception { // NOSONAR
    News news = postedInItsSpace(mockNews());
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(Collections.singletonList(news));
    Space space = mockSpace();
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(space);
    when(spaceService.canViewSpace(space, USER)).thenReturn(true);

    NewsModel model = runWithStaticMocks(() -> tool.getNewsList(SPACE_ID, null, null, null)).get(0);

    assertFalse(model.publishedToNewsTargets());
    assertFalse(model.isDraft());
    assertEquals(NewsMcpTool.STATE_POSTED, model.publicationState());
    assertTrue(model.publishedInSpace());
    JsonNode json = JsonMapper.builder().build().valueToTree(model);
    assertTrue(json.path("published_in_space").asBoolean());
    assertTrue(json.has("published_to_news_targets"));
    assertFalse(json.path("published_to_news_targets").asBoolean());
    assertFalse(json.toString(), json.has("is_published"));
  }

  /**
   * Each stored publication state gives its own value, and only a draft is
   * a draft; with no stored state, an article with an activity is posted and
   * one without is a draft (EXO-95697).
   * Mutants: a state mapped to another value; the fallback inverted or
   * dropped; is_draft true for a scheduled article.
   */
  @Test
  public void eachPublicationStateGivesItsOwnValue() throws Exception { // NOSONAR
    assertEquals(NewsMcpTool.STATE_POSTED, NewsMcpTool.getPublicationState(withState(NewsService.POSTED, "99")));
    assertEquals(NewsMcpTool.STATE_SCHEDULED, NewsMcpTool.getPublicationState(withState(NewsService.STAGED, null)));
    assertEquals(NewsMcpTool.STATE_DRAFT, NewsMcpTool.getPublicationState(withState(NewsService.DRAFT, null)));
    assertEquals(NewsMcpTool.STATE_DRAFT, NewsMcpTool.getPublicationState(withState(NewsService.DRAFT, "99")));
    assertEquals(NewsMcpTool.STATE_POSTED, NewsMcpTool.getPublicationState(withState(null, "99")));
    assertEquals(NewsMcpTool.STATE_DRAFT, NewsMcpTool.getPublicationState(withState(null, "")));
    assertEquals(NewsMcpTool.STATE_DRAFT, NewsMcpTool.getPublicationState(withState(null, null)));

    News scheduled = withState(NewsService.STAGED, null);
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(Collections.singletonList(scheduled));
    Space space = mockSpace();
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(space);
    when(spaceService.canViewSpace(space, USER)).thenReturn(true);
    NewsModel model = runWithStaticMocks(() -> tool.getNewsList(SPACE_ID, null, null, null)).get(0);
    assertFalse(model.isDraft());
    assertEquals(NewsMcpTool.STATE_SCHEDULED, model.publicationState());
    // a scheduled article is not posted yet: not published in its space (EXO-95864)
    assertFalse(model.publishedInSpace());

    News draft = withState(NewsService.DRAFT, null);
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(Collections.singletonList(draft));
    model = runWithStaticMocks(() -> tool.getNewsList(SPACE_ID, null, null, null)).get(0);
    assertTrue(model.isDraft());
    assertEquals(NewsMcpTool.STATE_DRAFT, model.publicationState());
    assertFalse(model.publishedInSpace());
  }

  @Test
  public void getNewsListShouldUseDefaultPaginationAndMapNews() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();

    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity)))
                                                                         .thenReturn(Collections.singletonList(news));
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(space);
    when(spaceService.canViewSpace(space, USER)).thenReturn(true);

    List<NewsModel> result = runWithStaticMocks(() -> tool.getNewsList(SPACE_ID, null, null, null));

    assertEquals(1, result.size());
    assertEquals(NEWS_ID, result.get(0).id());
    verify(newsService).getNews(any(NewsFilter.class), eq(currentIdentity));
  }

  @Test
  public void searchNewsShouldSearchAndMapNews() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    org.exoplatform.social.core.identity.model.Identity socialIdentity =
                                                                       mock(org.exoplatform.social.core.identity.model.Identity.class);

    when(identityManager.getOrCreateUserIdentity(USER)).thenReturn(socialIdentity);
    when(newsService.searchNews(any(NewsFilter.class), eq(socialIdentity)))
                                                                           .thenReturn(Collections.singletonList(news));
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);

    List<NewsModel> result = runWithStaticMocks(() -> tool.searchNews("title", null, 0, 5, null));

    assertEquals(1, result.size());
    assertEquals(NEWS_ID, result.get(0).id());
    verify(newsService).searchNews(any(NewsFilter.class), eq(socialIdentity));
  }

  /**
   * In a run limited to a space, the list keeps only the articles the space
   * scope tells that space for and the current user can view: an article of
   * another space published to the whole platform, which the plain list adds,
   * and one the user can't view are dropped, and so are the posted articles
   * of the space the resolver tells no space for (a targeted or shared one)
   * or another space for. The articles are read from the first one, a chunk
   * at a time, until a chunk is empty.
   * Mutants: the narrowing skipped, the resolver's verdict dropped, its
   * space not compared to the run's, or the view check dropped.
   */
  @Test
  public void getNewsListInASpaceScopedRunKeepsOnlyTheArticlesOfTheSpace() throws Exception { // NOSONAR
    actingIdentity = limitedTo(SPACE_ID);
    Space space = mockSpace();
    News ofSpace = postedInItsSpace(mockNews("12", SPACE_ID, "of space"));
    News publishedElsewhere = mockNews("13", 44L, "published elsewhere");
    News notViewable = postedInItsSpace(mockNews("14", SPACE_ID, "not viewable"));
    News targeted = postedInItsSpace(mockNews("15", SPACE_ID, "targeted"));
    News toldElsewhere = postedInItsSpace(mockNews("16", SPACE_ID, "told another space"));
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(space);
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(List.of(ofSpace,
                                                                                             publishedElsewhere,
                                                                                             notViewable,
                                                                                             targeted,
                                                                                             toldElsewhere),
                                                                                     List.of());
    when(spaceScopeResolver.spaceOf("12")).thenReturn(SPACE_ID);
    when(spaceScopeResolver.spaceOf("14")).thenReturn(SPACE_ID);
    when(spaceScopeResolver.spaceOf("15")).thenReturn(null);
    when(spaceScopeResolver.spaceOf("16")).thenReturn(44L);
    when(newsService.canViewNews(ofSpace, USER)).thenReturn(true);
    when(newsService.canViewNews(notViewable, USER)).thenReturn(false);
    lenient().when(newsService.canViewNews(targeted, USER)).thenReturn(true);
    lenient().when(newsService.canViewNews(toldElsewhere, USER)).thenReturn(true);

    List<NewsModel> result = runWithStaticMocks(() -> tool.getNewsList(SPACE_ID, 0, 5, null));

    assertEquals(List.of(12L), result.stream().map(NewsModel::id).toList());
    ArgumentCaptor<NewsFilter> filters = ArgumentCaptor.forClass(NewsFilter.class);
    verify(newsService, times(2)).getNews(filters.capture(), eq(currentIdentity));
    assertEquals(List.of(String.valueOf(SPACE_ID)), filters.getAllValues().get(0).getSpaces());
    assertEquals(List.of(0, NewsMcpTool.SPACE_SCAN_CHUNK),
                 filters.getAllValues().stream().map(NewsFilter::getOffset).toList());
    assertEquals(NewsMcpTool.SPACE_SCAN_CHUNK, filters.getAllValues().get(0).getLimit());
  }

  /**
   * A candidate the listed article already shows the resolver would refuse
   * (another space, published, deleted, not posted) is dropped before the
   * resolver is asked; one that passes is still asked, since the targets and
   * the shares are its to tell.
   * Mutants: a pre-filter condition dropped, or the resolver skipped for the
   * candidates that pass.
   */
  @Test
  public void spaceScopedListDropsObviousCandidatesBeforeTheResolver() throws Exception { // NOSONAR
    actingIdentity = limitedTo(SPACE_ID);
    Space space = mockSpace();
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(space);
    News otherSpace = postedInItsSpace(mockNews("20", 44L, "other space"));
    News published = postedInItsSpace(mockNews("21", SPACE_ID, "published"));
    when(published.isPublished()).thenReturn(true);
    News deleted = postedInItsSpace(mockNews("22", SPACE_ID, "deleted"));
    when(deleted.isDeleted()).thenReturn(true);
    News draft = postedInItsSpace(mockNews("23", SPACE_ID, "draft"));
    when(draft.getPublicationState()).thenReturn(NewsService.DRAFT);
    News candidate = postedInItsSpace(mockNews("24", SPACE_ID, "candidate"));
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(List.of(otherSpace,
                                                                                             published,
                                                                                             deleted,
                                                                                             draft,
                                                                                             candidate),
                                                                                     List.of());
    when(spaceScopeResolver.spaceOf("24")).thenReturn(SPACE_ID);
    when(newsService.canViewNews(candidate, USER)).thenReturn(true);

    List<NewsModel> result = runWithStaticMocks(() -> tool.getNewsList(SPACE_ID, 0, 5, null));

    assertEquals(List.of(24L), result.stream().map(NewsModel::id).toList());
    verify(spaceScopeResolver).spaceOf("24");
    verify(spaceScopeResolver, never()).spaceOf("20");
    verify(spaceScopeResolver, never()).spaceOf("21");
    verify(spaceScopeResolver, never()).spaceOf("22");
    verify(spaceScopeResolver, never()).spaceOf("23");
  }

  /**
   * In a run limited to a space, a list without a space, or of a space that
   * doesn't exist, is empty and reads nothing: the run never falls back to the
   * spaces of the user.
   * Mutant: the no-space guard or the missing-space guard dropped.
   */
  @Test
  public void getNewsListInASpaceScopedRunWithoutAKnownSpaceIsEmpty() throws Exception { // NOSONAR
    actingIdentity = limitedTo(SPACE_ID);
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(null);

    assertEquals(List.of(), runWithStaticMocks(() -> tool.getNewsList(null, 0, 5, null)));
    assertEquals(List.of(), runWithStaticMocks(() -> tool.getNewsList(0L, 0, 5, null)));
    assertEquals(List.of(), runWithStaticMocks(() -> tool.getNewsList(SPACE_ID, 0, 5, null)));
    verify(newsService, never()).getNews(any(NewsFilter.class), any());
  }

  /**
   * Outside a run limited to a space, the list is the plain one: the space
   * scope resolver is never asked.
   * Mutant: the narrowing applied to every call.
   */
  @Test
  public void getNewsListOutsideASpaceScopedRunIsNotNarrowed() throws Exception { // NOSONAR
    actingIdentity = limitedTo(null);
    News publishedElsewhere = mockNews("13", 44L, "published elsewhere");
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(List.of(publishedElsewhere));
    Space space = mockSpace();
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(space);
    when(spaceService.canViewSpace(space, USER)).thenReturn(true);

    List<NewsModel> result = runWithStaticMocks(() -> tool.getNewsList(SPACE_ID, 0, 5, null));

    assertEquals(List.of(13L), result.stream().map(NewsModel::id).toList());
    verify(spaceScopeResolver, never()).spaceOf(anyString());
  }

  /**
   * Outside a run limited to a space, the list of a space also holds the
   * articles of other spaces published to everyone, which the article list
   * adds: such an article is labelled with its own space, read by its id,
   * while an article of the listed space takes the space already loaded.
   * Mutants: every article labelled with the listed space, or every article's
   * space read again.
   */
  @Test
  public void getNewsListOfASpaceLabelsAnArticleOfAnotherSpaceWithItsOwn() throws Exception { // NOSONAR
    actingIdentity = limitedTo(null);
    Space space = mockSpace();
    Space otherSpace = mock(Space.class);
    News ofSpace = mockNews("12", SPACE_ID, "of space");
    News publishedElsewhere = mockNews("13", 44L, "published elsewhere");
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(List.of(ofSpace, publishedElsewhere));
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(space);
    when(spaceService.canViewSpace(space, USER)).thenReturn(true);
    when(spaceService.getSpaceById("44")).thenReturn(otherSpace);

    List<NewsModel> result = runWithStaticMocks(() -> tool.getNewsList(SPACE_ID, 0, 5, null));

    assertEquals(List.of(12L, 13L), result.stream().map(NewsModel::id).toList());
    verify(spaceService).getSpaceById("44");
    verify(spaceService, never()).getSpaceById(String.valueOf(SPACE_ID));
  }

  /**
   * With no space, the list is asked with no space filter: the service then
   * lists the posted articles of the user's spaces and those published to
   * everyone (EXO-95851, the « news of the last 30 days » asked with no
   * space). Mutant: a space filter set from a missing id.
   */
  @Test
  public void getNewsListWithoutASpaceAsksTheServiceForEveryViewableArticle() throws Exception { // NOSONAR
    actingIdentity = limitedTo(null);
    News elsewhere = mockNews("13", 44L, "elsewhere");
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(List.of(elsewhere));
    Space listedSpace = mockSpace();
    when(spaceService.getSpaceById("44")).thenReturn(listedSpace);

    List<NewsModel> result = runWithStaticMocks(() -> tool.getNewsList(null, null, null, null));

    assertEquals(List.of(13L), result.stream().map(NewsModel::id).toList());
    ArgumentCaptor<NewsFilter> filter = ArgumentCaptor.forClass(NewsFilter.class);
    verify(newsService).getNews(filter.capture(), eq(currentIdentity));
    assertNull(filter.getValue().getSpaces());
  }

  /**
   * A space's listing also holds the articles published to everyone from
   * other spaces: each keeps its own space, never the one the listing was
   * asked for (EXO-95851). Mutant: the requested space given to every
   * article.
   */
  @Test
  public void getNewsListInASpaceKeepsTheOwnSpaceOfAnArticlePublishedToEveryone() throws Exception { // NOSONAR
    actingIdentity = limitedTo(null);
    News own = mockNews("12", SPACE_ID, "of the space");
    News publishedElsewhere = mockNews("13", 44L, "published elsewhere");
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(List.of(own, publishedElsewhere));
    Space requested = mockSpace();
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(requested);
    when(spaceService.canViewSpace(requested, USER)).thenReturn(true);
    Space other = mock(Space.class);
    lenient().when(other.getSpaceId()).thenReturn(44L);
    lenient().when(other.getDisplayName()).thenReturn("Other space");
    when(spaceService.getSpaceById("44")).thenReturn(other);

    List<NewsModel> result = runWithStaticMocks(() -> tool.getNewsList(SPACE_ID, 0, 5, null));

    assertEquals(List.of(12L, 13L), result.stream().map(NewsModel::id).toList());
    verify(spaceService).getSpaceById("44");
    verify(spaceService, never()).getSpaceById(String.valueOf(SPACE_ID));
  }

  /**
   * Outside a run limited to a space, a list of a space the current user
   * can't view, or that doesn't exist, is empty and reads nothing: the
   * article list takes a given space as it is, so the tool is the one check
   * between the caller and that space's posted articles. A list without a
   * space still reads the spaces of the user.
   * Mutants: the view check or the missing-space guard dropped, or the check
   * applied to a list without a space.
   */
  @Test
  public void getNewsListOfASpaceTheUserCantViewIsEmpty() throws Exception { // NOSONAR
    actingIdentity = limitedTo(null);
    Space space = mockSpace();
    News news = mockNews();
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(List.of(news));
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(space, (Space) null);
    when(spaceService.canViewSpace(space, USER)).thenReturn(false);
    // a missing space is refused on its own, whatever the view check answers
    lenient().when(spaceService.canViewSpace((Space) null, USER)).thenReturn(true);

    assertEquals(List.of(), runWithStaticMocks(() -> tool.getNewsList(SPACE_ID, 0, 5, null)));
    assertEquals(List.of(), runWithStaticMocks(() -> tool.getNewsList(SPACE_ID, 0, 5, null)));
    verify(newsService, never()).getNews(any(NewsFilter.class), any());

    assertEquals(1, runWithStaticMocks(() -> tool.getNewsList(null, 0, 5, null)).size());
    ArgumentCaptor<NewsFilter> filter = ArgumentCaptor.forClass(NewsFilter.class);
    verify(newsService).getNews(filter.capture(), eq(currentIdentity));
    assertNull(filter.getValue().getSpaces());
  }

  /**
   * A publication bound keeps the articles published on or after it, the one
   * published exactly at the bound included, and drops the older ones and
   * one with no publication date; the list is read a chunk at a time from
   * the first article until a chunk is empty. Mutants: the bound ignored, the
   * comparison made strict or inverted, the dateless article kept, the scan
   * stopped after one chunk.
   */
  @Test
  public void getNewsListWithAPublicationBoundKeepsTheArticlesPublishedSince() throws Exception { // NOSONAR
    actingIdentity = limitedTo(null);
    News recent = publishedOn(mockNews("69", 44L, "FN5 rig published to all"), "2026-11-17T08:41:59Z");
    News atBound = publishedOn(mockNews("70", 44L, "at the bound"), "2026-11-01T00:00:00Z");
    News old = publishedOn(mockNews("26", 44L, "FN rig parent"), "2026-10-11T20:21:00Z");
    News dateless = publishedOn(mockNews("27", 44L, "no date"), null);
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(List.of(recent, old, dateless, atBound), List.of());
    Space listedSpace = mockSpace();
    when(spaceService.getSpaceById("44")).thenReturn(listedSpace);

    List<NewsModel> result = runWithStaticMocks(() -> tool.getNewsList(null, 0, 5, "2026-11-01"));

    assertEquals(List.of(69L, 70L), result.stream().map(NewsModel::id).toList());
    ArgumentCaptor<NewsFilter> filter = ArgumentCaptor.forClass(NewsFilter.class);
    verify(newsService, times(2)).getNews(filter.capture(), eq(currentIdentity));
    assertEquals(List.of(0, NewsMcpTool.SPACE_SCAN_CHUNK), filter.getAllValues().stream().map(NewsFilter::getOffset).toList());
    assertEquals(NewsMcpTool.SPACE_SCAN_CHUNK, filter.getAllValues().get(0).getLimit());
    assertNull(filter.getAllValues().get(0).getSpaces());
  }

  /**
   * A bound that is not a date is refused, naming the expected form, before
   * any article is read. Mutant: the bound read as no bound.
   */
  @Test
  public void getNewsListRefusesAnUnreadableBound() throws Exception { // NOSONAR
    actingIdentity = limitedTo(null);
    try {
      runWithStaticMocks(() -> tool.getNewsList(null, 0, 5, "last 30 days"));
      fail("an unreadable bound is refused");
    } catch (IllegalArgumentException e) {
      assertTrue(e.getMessage(), e.getMessage().contains("published_since"));
    }
    verify(newsService, never()).getNews(any(NewsFilter.class), any());
  }

  /**
   * The bound reads a date as its first instant in UTC, a date-time without
   * an offset in UTC, and a date-time with an offset at that offset; blank is
   * no bound. Mutant: a date read at its end, or in the server's zone.
   */
  @Test
  public void parsePublishedSinceReadsDatesAndDateTimes() {
    // a zone other than UTC, so that a date read in the server's zone fails
    TimeZone serverZone = TimeZone.getDefault();
    TimeZone.setDefault(TimeZone.getTimeZone("Europe/Paris"));
    try {
      assertPublishedSinceReadings();
    } finally {
      TimeZone.setDefault(serverZone);
    }
  }

  /**
   * The readings {@link #parsePublishedSinceReadsDatesAndDateTimes()} checks,
   * whatever the default zone.
   */
  private void assertPublishedSinceReadings() {
    assertNull(NewsMcpTool.parsePublishedSince(" "));
    assertNull(NewsMcpTool.parsePublishedSince(null));
    assertEquals(Long.valueOf(Instant.parse("2026-11-01T00:00:00Z").toEpochMilli()), NewsMcpTool.parsePublishedSince("2026-11-01"));
    assertEquals(Long.valueOf(Instant.parse("2026-11-01T08:00:00Z").toEpochMilli()), NewsMcpTool.parsePublishedSince("2026-11-01T08:00"));
    assertEquals(Long.valueOf(Instant.parse("2026-11-01T07:00:00Z").toEpochMilli()),
                 NewsMcpTool.parsePublishedSince("2026-11-01T08:00:00+01:00"));
  }

  /**
   * A search with a blank term lists the articles as the list does, instead
   * of the service's « Filter term is mandatory » (EXO-95851, the French
   * « actualités des 30 derniers jours »). Mutant: the blank term searched.
   */
  @Test
  public void searchNewsWithABlankTermListsTheArticles() throws Exception { // NOSONAR
    actingIdentity = limitedTo(null);
    News elsewhere = mockNews("13", 44L, "elsewhere");
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(List.of(elsewhere));
    Space listedSpace = mockSpace();
    when(spaceService.getSpaceById("44")).thenReturn(listedSpace);

    List<NewsModel> result = runWithStaticMocks(() -> tool.searchNews("  ", null, 0, 5, null));

    assertEquals(List.of(13L), result.stream().map(NewsModel::id).toList());
    verify(newsService, never()).searchNews(any(NewsFilter.class), any());
  }

  /**
   * In a run limited to a space, a search with a blank term lists as the
   * space scoped list does: another space's article is dropped. Mutant: the
   * blank term handed to a plain list that skips the space scope.
   */
  @Test
  public void spaceScopedSearchWithABlankTermKeepsOnlyTheArticlesOfTheSpace() throws Exception { // NOSONAR
    actingIdentity = limitedTo(SPACE_ID);
    Space listedSpace = mockSpace();
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(listedSpace);
    News ofTheSpace = postedInItsSpace(mockNews("100", SPACE_ID, "of the space"));
    News elsewhere = mockNews("13", 44L, "published elsewhere");
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(List.of(ofTheSpace, elsewhere), List.of());
    when(spaceScopeResolver.spaceOf("100")).thenReturn(SPACE_ID);
    when(newsService.canViewNews(any(News.class), eq(USER))).thenReturn(true);

    List<NewsModel> result = runWithStaticMocks(() -> tool.searchNews("", SPACE_ID, 0, 5, null));

    assertEquals(List.of(100L), result.stream().map(NewsModel::id).toList());
    verify(newsService, never()).searchNews(any(NewsFilter.class), any());
  }

  /**
   * A search with a publication bound reads the matching articles a chunk at
   * a time and keeps those published since the bound. Mutant: the bound
   * ignored on the search path.
   */
  @Test
  public void searchNewsWithAPublicationBoundKeepsTheArticlesPublishedSince() throws Exception { // NOSONAR
    actingIdentity = limitedTo(null);
    org.exoplatform.social.core.identity.model.Identity socialIdentity =
                                                                       mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(identityManager.getOrCreateUserIdentity(USER)).thenReturn(socialIdentity);
    News recent = publishedOn(mockNews("69", 44L, "FN5 rig"), "2026-11-17T08:41:59Z");
    News old = publishedOn(mockNews("26", 44L, "FN rig parent"), "2026-10-11T20:21:00Z");
    when(newsService.searchNews(any(NewsFilter.class), eq(socialIdentity))).thenReturn(List.of(old, recent), List.of());
    Space listedSpace = mockSpace();
    when(spaceService.getSpaceById("44")).thenReturn(listedSpace);

    List<NewsModel> result = runWithStaticMocks(() -> tool.searchNews("rig", null, 0, 5, "2026-11-01"));

    assertEquals(List.of(69L), result.stream().map(NewsModel::id).toList());
    verify(newsService, times(2)).searchNews(any(NewsFilter.class), eq(socialIdentity));
  }

  /**
   * In a run limited to a space, a publication bound drops the older articles
   * of the space too. Mutant: the bound dropped from the space scan.
   */
  @Test
  public void spaceScopedListWithAPublicationBoundDropsTheOlderArticles() throws Exception { // NOSONAR
    actingIdentity = limitedTo(SPACE_ID);
    Space listedSpace = mockSpace();
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(listedSpace);
    News recent = publishedOn(postedInItsSpace(mockNews("100", SPACE_ID, "recent")), "2026-11-17T08:41:59Z");
    News old = publishedOn(postedInItsSpace(mockNews("101", SPACE_ID, "old")), "2026-10-11T20:21:00Z");
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(List.of(recent, old), List.of());
    lenient().when(spaceScopeResolver.spaceOf(anyString())).thenReturn(SPACE_ID);
    lenient().when(newsService.canViewNews(any(News.class), eq(USER))).thenReturn(true);

    List<NewsModel> result = runWithStaticMocks(() -> tool.getNewsList(SPACE_ID, 0, 5, "2026-11-01"));

    assertEquals(List.of(100L), result.stream().map(NewsModel::id).toList());
  }

  /**
   * The scan reads chunk after chunk until the page is full, then stops: the
   * second article of the space is the second chunk's first, and no third
   * chunk is read.
   * Mutants: the scan stops after one chunk, or reads on once the page is
   * full.
   */
  @Test
  public void spaceScopedListReadsChunksUntilThePageIsFull() throws Exception { // NOSONAR
    actingIdentity = limitedTo(SPACE_ID);
    Space space = mockSpace();
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(space);
    List<News> firstChunk = new ArrayList<>();
    for (int i = 0; i < NewsMcpTool.SPACE_SCAN_CHUNK; i++) {
      firstChunk.add(i == 0 ? postedInItsSpace(mockNews("100", SPACE_ID, "first"))
                            : mockNews(String.valueOf(100 + i), 44L, "elsewhere"));
    }
    News second = postedInItsSpace(mockNews("200", SPACE_ID, "second"));
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(firstChunk, List.of(second));
    when(spaceScopeResolver.spaceOf("100")).thenReturn(SPACE_ID);
    when(spaceScopeResolver.spaceOf("200")).thenReturn(SPACE_ID);
    when(newsService.canViewNews(any(News.class), eq(USER))).thenReturn(true);

    List<NewsModel> result = runWithStaticMocks(() -> tool.getNewsList(SPACE_ID, 1, 1, null));

    assertEquals(List.of(200L), result.stream().map(NewsModel::id).toList());
    verify(newsService, times(2)).getNews(any(NewsFilter.class), eq(currentIdentity));
  }

  /**
   * The scan reads at most {@value NewsMcpTool#SPACE_SCAN_MAX} articles: a
   * space whose articles never come back gives an empty page after that many
   * reads, not an endless scan.
   * Mutant: the bound dropped, which loops until the timeout.
   */
  @Test(timeout = 20000)
  public void spaceScopedListStopsAtTheScanBound() throws Exception { // NOSONAR
    actingIdentity = limitedTo(SPACE_ID);
    Space space = mockSpace();
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(space);
    List<News> rejected = new ArrayList<>();
    for (int i = 0; i < NewsMcpTool.SPACE_SCAN_CHUNK; i++) {
      rejected.add(mockNews(String.valueOf(100 + i), 44L, "elsewhere"));
    }
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(rejected);

    List<NewsModel> result = runWithStaticMocks(() -> tool.getNewsList(SPACE_ID, 0, 5, null));

    assertEquals(List.of(), result);
    verify(newsService, times(NewsMcpTool.SPACE_SCAN_MAX / NewsMcpTool.SPACE_SCAN_CHUNK)).getNews(any(NewsFilter.class),
                                                                                                eq(currentIdentity));
  }

  /**
   * A search in a space filters the article streams by the identity of the
   * space, the id the article search reads, not by the space id.
   * Mutant: the space id passed as it is.
   */
  @Test
  public void searchNewsInASpaceFiltersByTheSpaceIdentity() throws Exception { // NOSONAR
    Space space = mockSpace();
    org.exoplatform.social.core.identity.model.Identity socialIdentity =
                                                                       mock(org.exoplatform.social.core.identity.model.Identity.class);
    org.exoplatform.social.core.identity.model.Identity spaceIdentity =
                                                                      mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(identityManager.getOrCreateUserIdentity(USER)).thenReturn(socialIdentity);
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(space);
    when(space.getPrettyName()).thenReturn("space");
    when(spaceService.canViewSpace(space, USER)).thenReturn(true);
    when(identityManager.getOrCreateSpaceIdentity("space")).thenReturn(spaceIdentity);
    when(spaceIdentity.getId()).thenReturn("77");
    News news = mockNews();
    when(newsService.searchNews(any(NewsFilter.class), eq(socialIdentity))).thenReturn(List.of(news));

    List<NewsModel> result = runWithStaticMocks(() -> tool.searchNews("title", SPACE_ID, 0, 5, null));

    assertEquals(1, result.size());
    ArgumentCaptor<NewsFilter> filter = ArgumentCaptor.forClass(NewsFilter.class);
    verify(newsService).searchNews(filter.capture(), eq(socialIdentity));
    assertEquals(List.of("77"), filter.getValue().getSpaces());
    assertEquals("title", filter.getValue().getSearchText());
  }

  /**
   * A dated list of a space keeps the space filter on every chunk it reads
   * (EXO-95851). Mutant: the dated scan asked with no space filter.
   */
  @Test
  public void getNewsListInASpaceWithAPublicationBoundKeepsTheSpaceFilter() throws Exception { // NOSONAR
    actingIdentity = limitedTo(null);
    Space space = mockSpace();
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(space);
    when(spaceService.canViewSpace(space, USER)).thenReturn(true);
    News recent = publishedOn(mockNews("12", SPACE_ID, "recent"), "2026-11-17T08:41:59Z");
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(List.of(recent), List.of());

    List<NewsModel> result = runWithStaticMocks(() -> tool.getNewsList(SPACE_ID, 0, 5, "2026-11-01"));

    assertEquals(List.of(12L), result.stream().map(NewsModel::id).toList());
    ArgumentCaptor<NewsFilter> filter = ArgumentCaptor.forClass(NewsFilter.class);
    verify(newsService, times(2)).getNews(filter.capture(), eq(currentIdentity));
    filter.getAllValues().forEach(read -> assertEquals(List.of(String.valueOf(SPACE_ID)), read.getSpaces()));
  }

  /**
   * A dated search in a space keeps filtering the streams by the identity of
   * the space on every chunk it reads (EXO-95851). Mutant: the dated scan
   * searched with no space filter.
   */
  @Test
  public void searchNewsInASpaceWithAPublicationBoundKeepsTheSpaceIdentityFilter() throws Exception { // NOSONAR
    actingIdentity = limitedTo(null);
    Space space = mockSpace();
    org.exoplatform.social.core.identity.model.Identity socialIdentity =
                                                                       mock(org.exoplatform.social.core.identity.model.Identity.class);
    org.exoplatform.social.core.identity.model.Identity spaceIdentity =
                                                                      mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(identityManager.getOrCreateUserIdentity(USER)).thenReturn(socialIdentity);
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(space);
    when(space.getPrettyName()).thenReturn("space");
    when(spaceService.canViewSpace(space, USER)).thenReturn(true);
    when(identityManager.getOrCreateSpaceIdentity("space")).thenReturn(spaceIdentity);
    when(spaceIdentity.getId()).thenReturn("77");
    News recent = publishedOn(mockNews("12", SPACE_ID, "recent"), "2026-11-17T08:41:59Z");
    when(newsService.searchNews(any(NewsFilter.class), eq(socialIdentity))).thenReturn(List.of(recent), List.of());

    List<NewsModel> result = runWithStaticMocks(() -> tool.searchNews("rig", SPACE_ID, 0, 5, "2026-11-01"));

    assertEquals(List.of(12L), result.stream().map(NewsModel::id).toList());
    ArgumentCaptor<NewsFilter> filter = ArgumentCaptor.forClass(NewsFilter.class);
    verify(newsService, times(2)).searchNews(filter.capture(), eq(socialIdentity));
    filter.getAllValues().forEach(read -> assertEquals(List.of("77"), read.getSpaces()));
  }

  /**
   * A search in a space the current user can't view, or that doesn't exist,
   * finds nothing and searches nothing, though the space has an identity the
   * search could filter by.
   * Mutant: the view check or the missing-space guard dropped.
   */
  @Test
  public void searchNewsInASpaceTheUserCantViewIsEmpty() throws Exception { // NOSONAR
    Space space = mockSpace();
    when(identityManager.getOrCreateUserIdentity(USER)).thenReturn(mock(org.exoplatform.social.core.identity.model.Identity.class));
    lenient().when(space.getPrettyName()).thenReturn("space");
    org.exoplatform.social.core.identity.model.Identity spaceIdentity =
                                                                      mock(org.exoplatform.social.core.identity.model.Identity.class);
    lenient().when(spaceIdentity.getId()).thenReturn("77");
    lenient().when(identityManager.getOrCreateSpaceIdentity("space")).thenReturn(spaceIdentity);
    News news = mockNews();
    lenient().when(newsService.searchNews(any(NewsFilter.class), any())).thenReturn(List.of(news));
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(space, (Space) null);
    when(spaceService.canViewSpace(space, USER)).thenReturn(false);

    assertEquals(List.of(), runWithStaticMocks(() -> tool.searchNews("title", SPACE_ID, 0, 5, null)));
    assertEquals(List.of(), runWithStaticMocks(() -> tool.searchNews("title", SPACE_ID, 0, 5, null)));
    verify(newsService, never()).searchNews(any(NewsFilter.class), any());
    verify(identityManager, never()).getOrCreateSpaceIdentity(anyString());
  }

  /**
   * In a run limited to a space, the search keeps only the articles the space
   * scope tells that space for and the user can view: a posted article of
   * the space the resolver tells no space for (a targeted or shared one) or
   * another space for is dropped. A search without a space is empty.
   * Mutants: the narrowing skipped, the resolver's verdict dropped, its
   * space not compared to the run's, or the no-space guard dropped.
   */
  @Test
  public void searchNewsInASpaceScopedRunKeepsOnlyTheArticlesOfTheSpace() throws Exception { // NOSONAR
    actingIdentity = limitedTo(SPACE_ID);
    Space space = mockSpace();
    org.exoplatform.social.core.identity.model.Identity socialIdentity =
                                                                       mock(org.exoplatform.social.core.identity.model.Identity.class);
    org.exoplatform.social.core.identity.model.Identity spaceIdentity =
                                                                      mock(org.exoplatform.social.core.identity.model.Identity.class);
    News ofSpace = postedInItsSpace(mockNews("12", SPACE_ID, "of space"));
    News publishedElsewhere = mockNews("13", 44L, "published elsewhere");
    News targeted = postedInItsSpace(mockNews("15", SPACE_ID, "targeted"));
    News toldElsewhere = postedInItsSpace(mockNews("16", SPACE_ID, "told another space"));
    when(identityManager.getOrCreateUserIdentity(USER)).thenReturn(socialIdentity);
    when(spaceService.getSpaceById(SPACE_ID)).thenReturn(space);
    when(space.getPrettyName()).thenReturn("space");
    when(spaceService.canViewSpace(space, USER)).thenReturn(true);
    when(identityManager.getOrCreateSpaceIdentity("space")).thenReturn(spaceIdentity);
    when(spaceIdentity.getId()).thenReturn("77");
    when(newsService.searchNews(any(NewsFilter.class), eq(socialIdentity))).thenReturn(List.of(ofSpace,
                                                                                               publishedElsewhere,
                                                                                               targeted,
                                                                                               toldElsewhere),
                                                                                       List.of());
    when(spaceScopeResolver.spaceOf("12")).thenReturn(SPACE_ID);
    when(spaceScopeResolver.spaceOf("15")).thenReturn(null);
    when(spaceScopeResolver.spaceOf("16")).thenReturn(44L);
    when(newsService.canViewNews(ofSpace, USER)).thenReturn(true);
    lenient().when(newsService.canViewNews(targeted, USER)).thenReturn(true);
    lenient().when(newsService.canViewNews(toldElsewhere, USER)).thenReturn(true);

    List<NewsModel> result = runWithStaticMocks(() -> tool.searchNews("title", SPACE_ID, 0, 5, null));

    assertEquals(List.of(12L), result.stream().map(NewsModel::id).toList());
    assertEquals(List.of(), runWithStaticMocks(() -> tool.searchNews("title", null, 0, 5, null)));
    verify(newsService, times(2)).searchNews(any(NewsFilter.class), eq(socialIdentity));
  }

  /**
   * A call is limited to a space when its acting identity carries a space
   * scope, and also when that identity can't be read; it isn't when the
   * identity carries none or there is no identity.
   * Mutant: a failing read taken for an unlimited call.
   */
  @Test
  public void isSpaceScopedReadsTheActingIdentity() throws Exception { // NOSONAR
    actingIdentity = limitedTo(SPACE_ID);
    assertTrue(runWithStaticMocks(() -> tool.isSpaceScoped()));
    actingIdentity = limitedTo(null);
    assertFalse(runWithStaticMocks(() -> tool.isSpaceScoped()));
    actingIdentity = null;
    assertFalse(runWithStaticMocks(() -> tool.isSpaceScoped()));
    try (MockedStatic<McpToolUtils> mcp = mockStatic(McpToolUtils.class)) {
      mcp.when(McpToolUtils::getCurrentActingIdentity).thenThrow(new IllegalStateException("unreadable"));
      assertTrue(tool.isSpaceScoped());
    }
  }

  @Test(expected = ObjectNotFoundException.class)
  public void publishNewsWhenNewsDoesNotExistShouldThrowException() throws Exception { // NOSONAR
    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString()))
                                                                                                           .thenReturn(null);

    tool.publishNewsInActivityStream(NEWS_ID);
  }

  @Test(expected = IllegalAccessException.class)
  public void publishNewsWhenUserCannotPublishShouldThrowException() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString()))
                                                                                                           .thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(spaceService.canPublishOnSpace(space, USER)).thenReturn(false);

    tool.publishNewsInActivityStream(NEWS_ID);
  }

  /**
   * An article with no activity yet, one {@code create_news} made, takes its
   * latest draft's title and body, is marked posted and is posted, which
   * creates its activity.
   * Mutant: the activity guard inverted.
   */
  @Test
  public void publishNewsShouldUpdatePostAndReturnActivity() throws Exception { // NOSONAR
    News article = mockNews();
    when(article.getActivityId()).thenReturn(null);
    News draft = mockNews("13", SPACE_ID, "Draft title");
    Space space = mockSpace();

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.ARTICLE.name().toLowerCase())))
                                                                                  .thenReturn(article);
    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.LATEST_DRAFT.name().toLowerCase())))
                                                                                       .thenReturn(draft);

    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(spaceService.canPublishOnSpace(space, USER)).thenReturn(true);
    when(newsService.updateNews(eq(article), eq(USER), eq(true), anyBoolean(), anyString(), anyString()))
                                                                                                         .thenReturn(article);

    runWithStaticMocks(() -> tool.publishNewsInActivityStream(NEWS_ID));

    verify(article).setPublicationState(NewsService.POSTED);
    verify(article).setPublisher(USER);
    verify(article).setActivityPosted(true);
    verify(article).setTitle("Draft title");
    verify(newsService).postNews(article, USER);
  }

  /**
   * An article that already has a visible activity is never posted again: it
   * is marked posted and updated through the service, and its activity is
   * answered.
   * Mutant: the activity guard dropped.
   */
  @Test
  public void publishNewsInActivityStreamNeverPostsAgainAnArticleWithAVisibleActivity() throws Exception { // NOSONAR
    News article = mockNews();
    lenient().when(article.isActivityPosted()).thenReturn(true);

    publishInActivityStreamAnArticleWithAnActivity(article);
  }

  /**
   * An article whose activity is hidden, one published from the drawer
   * without posting, is never posted again either: the tool marks it posted
   * and updates it through the service, whose {@code updateNewsActivity}
   * (mocked here) shows the activity. Among the cases with an activity, this
   * is the one that kills a guard reading {@code isActivityPosted()} instead
   * of {@code getActivityId()}.
   * Mutants: the activity guard dropped or read from the posted flag, or the
   * posted flag not set.
   */
  @Test
  public void publishNewsInActivityStreamShowsAgainAnArticleWithAHiddenActivity() throws Exception { // NOSONAR
    News article = mockNews();
    lenient().when(article.isActivityPosted()).thenReturn(false);

    publishInActivityStreamAnArticleWithAnActivity(article);
  }

  /**
   * Posts to the stream an article that has activity {@code 99}, and checks
   * that the article is marked posted, updated through the service with the
   * post flag, and never posted again.
   *
   * @param article the article
   * @throws Exception when the call fails
   */
  private void publishInActivityStreamAnArticleWithAnActivity(News article) throws Exception {
    Space space = mockSpace();
    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.ARTICLE.name().toLowerCase()))).thenReturn(article);
    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.LATEST_DRAFT.name().toLowerCase()))).thenReturn(null);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(spaceService.canPublishOnSpace(space, USER)).thenReturn(true);
    when(newsService.updateNews(eq(article), eq(USER), eq(true), anyBoolean(), anyString(), anyString())).thenReturn(article);

    runWithStaticMocks(() -> tool.publishNewsInActivityStream(NEWS_ID));

    verify(article).setPublicationState(NewsService.POSTED);
    verify(article).setActivityPosted(true);
    verify(newsService).updateNews(article,
                                   USER,
                                   true,
                                   true,
                                   NewsObjectType.ARTICLE.name().toLowerCase(),
                                   NewsUpdateType.POSTING_AND_PUBLISHING.name());
    verify(newsService, never()).postNews(any(), anyString());
  }

  @Test
  public void listNewsTargetsShouldReturnTargetsWithCanPublishFlag() throws Exception { // NOSONAR
    NewsTargetingEntity slider = mockTarget("slider", "Homepage slider");
    NewsTargetingEntity latest = mockTarget("latestNews", "Latest news");

    when(newsTargetingService.getAllTargets()).thenReturn(List.of(slider, latest));
    when(newsTargetingService.getAllowedTargets(currentIdentity)).thenReturn(List.of(slider));

    List<NewsTargetModel> result = tool.listNewsTargets();

    assertEquals(2, result.size());
    NewsTargetModel sliderModel = result.stream().filter(t -> "slider".equals(t.name())).findFirst().orElseThrow();
    NewsTargetModel latestModel = result.stream().filter(t -> "latestNews".equals(t.name())).findFirst().orElseThrow();
    assertEquals("Homepage slider", sliderModel.label());
    assertTrue(sliderModel.canPublish());
    assertFalse(latestModel.canPublish());
  }

  @Test(expected = IllegalAccessException.class)
  public void publishNewsWhenUserCannotPublishShouldThrowAccessException() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.ARTICLE.name().toLowerCase()))).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(spaceService.canPublishOnSpace(space, USER)).thenReturn(false);

    tool.publishNews(NEWS_ID, List.of("slider"));
  }

  @Test
  public void publishNewsWithTargetsShouldPublishThroughTheNewsServiceFlow() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.ARTICLE.name().toLowerCase()))).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(spaceService.canPublishOnSpace(space, USER)).thenReturn(true);

    List<String> targets = List.of("slider", "latestNews");
    NewsModel result = runWithStaticMocks(() -> tool.publishNews(NEWS_ID, targets));

    assertEquals(NEWS_ID, result.id());
    // publishing to targets goes through NewsService#updateNews, which sets
    // PUBLISHED, fires PUBLISH_NEWS, updates permissions and notifies
    verify(newsService).updateNews(news,
                                   USER,
                                   null,
                                   true,
                                   NewsObjectType.ARTICLE.name().toLowerCase(),
                                   NewsUpdateType.POSTING_AND_PUBLISHING.name());
    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<ArticleTarget>> targetsCaptor = ArgumentCaptor.forClass(List.class);
    verify(news).setTargets(targetsCaptor.capture());
    assertEquals(targets, targetsCaptor.getValue().stream().map(ArticleTarget::getName).toList());
    verify(newsTargetingService, never()).saveNewsTarget(any(News.class), anyBoolean(), anyList(), anyString());
    // already in the stream: not posted again
    verify(newsService, never()).postNews(any(News.class), anyString());
  }

  @Test
  public void publishNewsWithTargetsShouldDefaultAMissingAudienceToTheSpace() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    when(news.getAudience()).thenReturn(null);

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.ARTICLE.name().toLowerCase()))).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(spaceService.canPublishOnSpace(space, USER)).thenReturn(true);

    runWithStaticMocks(() -> tool.publishNews(NEWS_ID, List.of("slider")));

    verify(news).setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
  }

  @Test
  public void publishNewsWithTargetsShouldKeepTheStoredAudience() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    when(news.getAudience()).thenReturn(NewsUtils.ALL_NEWS_AUDIENCE);

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.ARTICLE.name().toLowerCase()))).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(spaceService.canPublishOnSpace(space, USER)).thenReturn(true);

    runWithStaticMocks(() -> tool.publishNews(NEWS_ID, List.of("slider")));

    // re-targeting an article published to everyone must not narrow it to the space
    verify(news).setAudience(NewsUtils.ALL_NEWS_AUDIENCE);
    verify(news, never()).setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
  }

  /**
   * In a run limited to a space, an article is published to its targets with
   * the space's audience, whatever it was saved with (all users, the space,
   * none yet), before the save, and every answer carries the note naming the
   * space, with the hint to widen it when the article had been saved for all
   * users; a homepage target included. Outside such a run nothing is narrowed
   * and no note is given (PO ruling, EXO-96257).
   * Mutants: the narrowing dropped, kept to an all-users article, or made after
   * the save; applied outside a limited run; the note left out of the answer,
   * or given only when the audience was narrowed.
   */
  @Test
  public void publishNewsInASpaceScopedRunShowsTheArticleToTheSpaceMembersOnly() throws Exception { // NOSONAR
    actingIdentity = limitedTo(SPACE_ID);
    allowTargets(spaceTarget("slider", "space:" + SPACE_ID));
    News news = articleToPublish(NewsUtils.ALL_NEWS_AUDIENCE);

    NewsModel result = runWithStaticMocks(() -> tool.publishNews(NEWS_ID, List.of("slider")));

    InOrder order = inOrder(news, newsService);
    order.verify(news).setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
    order.verify(newsService).updateNews(eq(news), eq(USER), any(), eq(true), anyString(), anyString());
    String spaceNote = NewsMcpTool.SPACE_AUDIENCE_NOTE.formatted("Space");
    assertEquals(spaceNote + NewsMcpTool.AUDIENCE_NARROWED_NOTE, result.note());

    for (String audience : new String[] { NewsUtils.SPACE_NEWS_AUDIENCE, null }) {
      News article = articleToPublish(audience);
      assertEquals(spaceNote, runWithStaticMocks(() -> tool.publishNews(NEWS_ID, List.of("slider"))).note());
      verify(article, atLeastOnce()).setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
      verify(article, never()).setAudience(NewsUtils.ALL_NEWS_AUDIENCE);
    }

    News outside = articleToPublish(NewsUtils.ALL_NEWS_AUDIENCE);
    actingIdentity = limitedTo(null);
    assertNull(runWithStaticMocks(() -> tool.publishNews(NEWS_ID, List.of("slider"))).note());
    verify(outside, never()).setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
  }

  /**
   * In a run limited to a space, a publication without targets, a stream
   * post, also gives the article the space's audience before the save, so an
   * article already published to all users is shown to the space's members
   * only, as the answer's note says; outside such a run its audience is kept.
   * Mutant: the narrowing dropped from the stream post.
   */
  @Test
  public void publishNewsWithoutTargetsInASpaceScopedRunShowsTheArticleToTheSpaceMembersOnly() throws Exception { // NOSONAR
    actingIdentity = limitedTo(SPACE_ID);
    News news = articleToPublish(NewsUtils.ALL_NEWS_AUDIENCE);

    NewsModel result = runWithStaticMocks(() -> tool.publishNews(NEWS_ID, List.of()));

    InOrder order = inOrder(news, newsService);
    order.verify(news).setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
    order.verify(newsService).updateNews(eq(news), eq(USER), eq(true), anyBoolean(), anyString(), anyString());
    assertEquals(NewsMcpTool.SPACE_AUDIENCE_NOTE.formatted("Space") + NewsMcpTool.AUDIENCE_NARROWED_NOTE, result.note());

    News outside = articleToPublish(NewsUtils.ALL_NEWS_AUDIENCE);
    actingIdentity = limitedTo(null);
    runWithStaticMocks(() -> tool.publishNews(NEWS_ID, List.of()));
    verify(outside, never()).setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);

    // the stream post itself, a tool of its own, narrows the same way
    actingIdentity = limitedTo(SPACE_ID);
    News posted = articleToPublish(NewsUtils.ALL_NEWS_AUDIENCE);
    runWithStaticMocks(() -> tool.publishNewsInActivityStream(NEWS_ID));
    InOrder streamOrder = inOrder(posted, newsService);
    streamOrder.verify(posted).setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
    streamOrder.verify(newsService).updateNews(eq(posted), eq(USER), eq(true), anyBoolean(), anyString(), anyString());
  }

  /**
   * In a run limited to a space, an article is scheduled with the space's
   * audience, whatever it was saved with, before the schedule saves it, and
   * the answer carries the note naming the space; outside such a run it keeps
   * its audience and no note is given.
   * Mutants: the narrowing dropped from the schedule; made after the save; the
   * note given only when the audience was narrowed.
   */
  @Test
  public void scheduleNewsInASpaceScopedRunShowsTheArticleToTheSpaceMembersOnly() throws Exception { // NOSONAR
    actingIdentity = limitedTo(SPACE_ID);
    News news = articleToSchedule(NewsUtils.ALL_NEWS_AUDIENCE);

    NewsModel result = runWithStaticMocks(() -> tool.scheduleNews(NEWS_ID, "2026-07-10T09:00:00Z", null));

    InOrder order = inOrder(news, newsService);
    order.verify(news).setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
    order.verify(newsService).scheduleNews(news, currentIdentity, NewsObjectType.ARTICLE.name());
    String spaceNote = NewsMcpTool.SPACE_AUDIENCE_NOTE.formatted("Space");
    assertEquals(spaceNote + NewsMcpTool.AUDIENCE_NARROWED_NOTE, result.note());

    News fresh = articleToSchedule(null);
    assertEquals(spaceNote, runWithStaticMocks(() -> tool.scheduleNews(NEWS_ID, "2026-07-10T09:00:00Z", null)).note());
    verify(fresh).setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);

    News outside = articleToSchedule(NewsUtils.ALL_NEWS_AUDIENCE);
    actingIdentity = limitedTo(null);
    assertNull(runWithStaticMocks(() -> tool.scheduleNews(NEWS_ID, "2026-07-10T09:00:00Z", null)).note());
    verify(outside, never()).setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
  }

  /**
   * In a run limited to a space, a publication or a schedule takes only the
   * targets the user may publish to as a publisher of that space: a target
   * the user reaches through another space or a group only, one the user may
   * not publish to, and an unknown name (which saving would create) are
   * refused before anything is written. Outside such a run the names are not
   * checked here.
   * Mutants: the check dropped from one of the two tools, made after a write,
   * applied outside a limited run, or taking every allowed target.
   */
  @Test
  public void publicationWritesInASpaceScopedRunTakeOnlyTheSpaceTargets() throws Exception { // NOSONAR
    actingIdentity = limitedTo(SPACE_ID);
    allowTargets(spaceTarget("slider", "/platform/web-contributors", "space:" + SPACE_ID),
                 spaceTarget("otherSpace", "space:44"),
                 spaceTarget("groupOnly", "/platform/web-contributors"));
    articleToSchedule(NewsUtils.SPACE_NEWS_AUDIENCE);
    for (String target : List.of("otherSpace", "groupOnly", "notAllowed", "unknownName")) {
      List<CheckedSupplier<?>> writes = List.of(() -> tool.publishNews(NEWS_ID, List.of("slider", target)),
                                                () -> tool.scheduleNews(NEWS_ID, "2026-07-10T09:00:00Z", List.of(target)));
      for (CheckedSupplier<?> write : writes) {
        Exception refusal = null;
        try {
          runWithStaticMocks(write);
        } catch (Exception e) {
          refusal = e;
        }
        assertTrue(target + " not refused: " + refusal,
                   refusal instanceof IllegalAccessException && refusal.getMessage().contains("[" + target + "]"));
      }
    }
    verify(newsService, never()).updateNews(any(), anyString(), any(), anyBoolean(), anyString(), anyString());
    verify(newsService, never()).scheduleNews(any(), any(), anyString());
    verify(newsTargetingService, never()).saveNewsTarget(any(News.class), anyBoolean(), anyList(), anyString());

    runWithStaticMocks(() -> tool.scheduleNews(NEWS_ID, "2026-07-10T09:00:00Z", List.of("slider")));
    verify(newsTargetingService).saveNewsTarget(any(News.class), eq(false), eq(List.of("slider")), eq(USER));

    actingIdentity = limitedTo(null);
    runWithStaticMocks(() -> tool.scheduleNews(NEWS_ID, "2026-07-10T09:00:00Z", List.of("unknownName")));
    verify(newsTargetingService).saveNewsTarget(any(News.class), eq(false), eq(List.of("unknownName")), eq(USER));
  }

  /**
   * In a run limited to a space, or one whose identity can't be read, a
   * publisher of the space publishes or schedules an article another member
   * wrote, as any publisher can (PO ruling, EXO-96257): with targets, with no
   * target (the stream post it falls back to) and scheduled. The stream post
   * as a tool of its own still posts only the user's own article.
   * Mutants: the owner guard re-added to publish, to schedule, or to the
   * stream post publish falls back to; the guard dropped from the stream post
   * tool.
   */
  @Test
  public void publicationWritesInASpaceScopedRunAcceptAnArticleOfAnotherMemberOfTheSpace() throws Exception { // NOSONAR
    allowTargets(spaceTarget("slider", "space:" + SPACE_ID));
    for (boolean unreadable : new boolean[] { false, true }) {
      actingIdentity = unreadable ? null : limitedTo(SPACE_ID);
      actingIdentityUnreadable = unreadable;
      News news = articleToSchedule(NewsUtils.SPACE_NEWS_AUDIENCE);
      lenient().when(news.getOwner()).thenReturn("someone");

      runWithStaticMocks(() -> tool.publishNews(NEWS_ID, List.of("slider")));
      runWithStaticMocks(() -> tool.publishNews(NEWS_ID, List.of()));
      runWithStaticMocks(() -> tool.scheduleNews(NEWS_ID, "2026-07-10T09:00:00Z", null));

      Exception refusal = null;
      try {
        runWithStaticMocks(() -> tool.publishNewsInActivityStream(NEWS_ID));
      } catch (Exception e) {
        refusal = e;
      }
      assertTrue("The stream post tool posted another member's article: " + refusal,
                 refusal instanceof IllegalAccessException
                     && refusal.getMessage().contains("only an article of the current user"));
    }
    // per loop: one publish to targets, one stream post (the no-target
    // publish), one schedule; the stream post tool saved nothing
    verify(newsService, times(2)).updateNews(any(),
                                             eq(USER),
                                             org.mockito.ArgumentMatchers.isNull(),
                                             eq(true),
                                             anyString(),
                                             eq(NewsUpdateType.POSTING_AND_PUBLISHING.name()));
    verify(newsService, times(2)).updateNews(any(), eq(USER), eq(true), anyBoolean(), anyString(), anyString());
    verify(newsService, times(2)).scheduleNews(any(), any(), anyString());
  }

  /**
   * The publication tools declare their refusals, so a refusal reaches the
   * caller as itself through a Spring proxy (CGLIB wraps an undeclared checked
   * exception into an {@code UndeclaredThrowableException}, whose text the
   * model never reads): a target refused in a space-scoped run, an article
   * that doesn't exist, and a user who can't publish.
   * Mutants: the declaration dropped from one of the four tools.
   */
  @Test
  public void publicationRefusalsReachTheCallerThroughASpringProxy() throws Exception { // NOSONAR
    org.springframework.aop.framework.ProxyFactory factory = new org.springframework.aop.framework.ProxyFactory(tool);
    factory.setProxyTargetClass(true);
    factory.addAdvice((org.aopalliance.intercept.MethodInterceptor) org.aopalliance.intercept.MethodInvocation::proceed);
    NewsMcpTool proxy = (NewsMcpTool) factory.getProxy();

    actingIdentity = limitedTo(SPACE_ID);
    allowTargets();
    articleToSchedule(NewsUtils.SPACE_NEWS_AUDIENCE);
    assertRefusal(IllegalAccessException.class, () -> proxy.publishNews(NEWS_ID, List.of("unknownName")));
    assertRefusal(IllegalAccessException.class, () -> proxy.scheduleNews(NEWS_ID, "2026-07-10T09:00:00Z", List.of("unknownName")));

    actingIdentity = limitedTo(null);
    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString())).thenReturn(null);
    assertRefusal(ObjectNotFoundException.class, () -> proxy.unpublishNews(NEWS_ID));
    assertRefusal(ObjectNotFoundException.class, () -> proxy.publishNewsInActivityStream(NEWS_ID));
  }

  /**
   * @param type the exception the call must throw, as itself
   * @param call the call through the proxy
   * @throws Exception never
   */
  private void assertRefusal(Class<? extends Exception> type, CheckedSupplier<?> call) throws Exception {
    Exception refusal = null;
    try {
      runWithStaticMocks(call);
    } catch (Exception e) {
      refusal = e;
    }
    assertTrue("Expected " + type.getSimpleName() + " as itself, got " + refusal, type.isInstance(refusal));
  }

  /**
   * @param targets the targets the publication drawer offers the user
   */
  private void allowTargets(NewsTargetingEntity... targets) {
    lenient().when(newsTargetingService.getAllowedTargets(currentIdentity)).thenReturn(List.of(targets));
  }

  /**
   * @param name the target's name
   * @param permissions the ids of the permissions it is given to, a space's
   *          as {@code space:<id>}
   * @return the target
   */
  private static NewsTargetingEntity spaceTarget(String name, String... permissions) {
    NewsTargetingEntity target = new NewsTargetingEntity();
    target.setName(name);
    target.setPermissions(java.util.Arrays.stream(permissions).map(id -> {
      io.meeds.content.news.rest.model.NewsTargetingPermissionsEntity permission =
                                                                             new io.meeds.content.news.rest.model.NewsTargetingPermissionsEntity();
      permission.setId(id);
      return permission;
    }).toList());
    return target;
  }

  /**
   * @param audience the audience the article is saved with
   * @return an article of the user, ready to be published to targets
   * @throws Exception never
   */
  private News articleToPublish(String audience) throws Exception {
    News news = mockNews();
    Space space = mockSpace();
    lenient().when(news.getAudience()).thenReturn(audience);
    lenient().when(news.getOwner()).thenReturn(USER);
    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.ARTICLE.name().toLowerCase()))).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(spaceService.canPublishOnSpace(space, USER)).thenReturn(true);
    return news;
  }

  /**
   * @param audience the audience the article is saved with
   * @return an article of the user, ready to be scheduled or published
   * @throws Exception never
   */
  private News articleToSchedule(String audience) throws Exception {
    News news = articleToPublish(audience);
    lenient().when(newsService.canScheduleNews(String.valueOf(SPACE_ID), currentIdentity, news)).thenReturn(true);
    lenient().when(newsService.scheduleNews(eq(news), eq(currentIdentity), eq(NewsObjectType.ARTICLE.name()))).thenReturn(news);
    return news;
  }

  @Test
  public void publishNewsWithTargetsShouldNotPostAgainAnArticleWithAHiddenActivity() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    // published from the drawer without posting: the activity exists, hidden
    lenient().when(news.isActivityPosted()).thenReturn(false);

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.ARTICLE.name().toLowerCase()))).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(spaceService.canPublishOnSpace(space, USER)).thenReturn(true);

    runWithStaticMocks(() -> tool.publishNews(NEWS_ID, List.of("slider")));

    verify(newsService, never()).postNews(any(), anyString());
    verify(newsService).updateNews(news,
                                   USER,
                                   null,
                                   true,
                                   NewsObjectType.ARTICLE.name().toLowerCase(),
                                   NewsUpdateType.POSTING_AND_PUBLISHING.name());
  }

  @Test
  public void publishNewsWithTargetsShouldPostAnArticleNotYetInTheStream() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    // created by create_news: activityPosted is set, no activity exists yet
    when(news.getActivityId()).thenReturn(null);

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.ARTICLE.name().toLowerCase()))).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(spaceService.canPublishOnSpace(space, USER)).thenReturn(true);
    when(newsService.updateNews(eq(news), eq(USER), eq(true), anyBoolean(), anyString(), anyString())).thenReturn(news);

    runWithStaticMocks(() -> tool.publishNews(NEWS_ID, List.of("slider")));

    verify(newsService).postNews(news, USER);
    verify(newsService).updateNews(news,
                                   USER,
                                   null,
                                   true,
                                   NewsObjectType.ARTICLE.name().toLowerCase(),
                                   NewsUpdateType.POSTING_AND_PUBLISHING.name());
  }

  @Test
  public void publishNewsWithEmptyTargetsShouldFallBackToStreamPublish() throws Exception { // NOSONAR
    News article = mockNews();
    // not in the stream yet: the fallback posts it
    when(article.getActivityId()).thenReturn(null);
    Space space = mockSpace();

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.ARTICLE.name().toLowerCase()))).thenReturn(article);
    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.LATEST_DRAFT.name().toLowerCase()))).thenReturn(null);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(spaceService.canPublishOnSpace(space, USER)).thenReturn(true);
    when(newsService.updateNews(eq(article), eq(USER), eq(true), anyBoolean(), anyString(), anyString()))
                                                                                                         .thenReturn(article);

    runWithStaticMocks(() -> tool.publishNews(NEWS_ID, Collections.emptyList()));

    verify(newsService).postNews(article, USER);
    verify(newsTargetingService, never()).saveNewsTarget(any(News.class), anyBoolean(), anyList(), anyString());
  }

  @Test(expected = IllegalArgumentException.class)
  public void scheduleNewsWhenPublishDateBlankShouldThrowException() throws Exception { // NOSONAR
    tool.scheduleNews(NEWS_ID, " ", null);
  }

  @Test(expected = IllegalArgumentException.class)
  public void scheduleNewsWhenPublishDateInvalidShouldThrowException() throws Exception { // NOSONAR
    tool.scheduleNews(NEWS_ID, "not-a-date", null);
  }

  @Test
  public void scheduleNewsShouldSetScheduleDateAndCallService() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.ARTICLE.name().toLowerCase()))).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canScheduleNews(String.valueOf(SPACE_ID), currentIdentity, news)).thenReturn(true);
    when(newsService.scheduleNews(eq(news), eq(currentIdentity), eq(NewsObjectType.ARTICLE.name()))).thenReturn(news);

    List<String> targets = List.of("slider");
    NewsModel result = runWithStaticMocks(() -> tool.scheduleNews(NEWS_ID, "2026-07-10T09:00:00Z", targets));

    assertEquals(NEWS_ID, result.id());
    verify(news).setSchedulePostDate("2026-07-10T09:00:00Z");
    verify(news).setPublicationState(NewsService.STAGED);
    verify(newsService).scheduleNews(news, currentIdentity, NewsObjectType.ARTICLE.name());
    verify(newsTargetingService).saveNewsTarget(news, false, targets, USER);
  }

  @Test(expected = IllegalAccessException.class)
  public void scheduleNewsWhenUserCannotScheduleShouldThrowException() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.ARTICLE.name().toLowerCase()))).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canScheduleNews(String.valueOf(SPACE_ID), currentIdentity, news)).thenReturn(false);

    tool.scheduleNews(NEWS_ID, "2026-07-10T09:00:00Z", null);
  }

  @Test
  public void unpublishNewsShouldCallService() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.ARTICLE.name().toLowerCase()))).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(spaceService.canPublishOnSpace(space, USER)).thenReturn(true);

    NewsModel result = runWithStaticMocks(() -> tool.unpublishNews(NEWS_ID));

    assertEquals(NEWS_ID, result.id());
    verify(newsService).unpublishNews(String.valueOf(NEWS_ID), USER, false);
  }

  @Test(expected = IllegalAccessException.class)
  public void unpublishNewsWhenUserCannotPublishShouldThrowException() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.ARTICLE.name().toLowerCase()))).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(spaceService.canPublishOnSpace(space, USER)).thenReturn(false);

    tool.unpublishNews(NEWS_ID);
  }

  private NewsTargetingEntity mockTarget(String name, String label) {
    NewsTargetingEntity target = new NewsTargetingEntity();
    target.setName(name);
    target.setProperties(Map.of("label", label));
    return target;
  }

  @Test
  public void updateNewsShouldSetSummaryOnProperties() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    mockUserIdentity();
    NotePageProperties properties = news.getProperties();

    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                    eq(currentIdentity),
                                    eq(false),
                                    anyString(),
                                    any())).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);
    when(newsService.updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString()))
                                                                                                       .thenReturn(news);

    runWithStaticMocks(() -> tool.updateNews(NEWS_ID, null, "New summary", null, "en"));

    assertEquals("New summary", properties.getSummary());
    // summary persisted via the metadata-aware path, not CONTENT_AND_TITLE
    verify(noteService).saveNoteMetadata(eq(properties), eq("en"), eq(1L));
  }

  @Test
  public void updateNewsShouldPreserveFeaturedImageWhenUpdatingSummary() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    mockUserIdentity();
    NotePageProperties properties = news.getProperties();
    NoteFeaturedImage cover = new NoteFeaturedImage(500L, null, null, 0L, 0L, null, null);
    properties.setFeaturedImage(cover);

    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                    eq(currentIdentity),
                                    eq(false),
                                    anyString(),
                                    any())).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);
    when(newsService.updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString()))
                                                                                                       .thenReturn(news);

    runWithStaticMocks(() -> tool.updateNews(NEWS_ID, null, "New summary", null, "en"));

    // the cover image is not wiped when only the summary is updated
    assertEquals(cover, properties.getFeaturedImage());
    verify(noteService).saveNoteMetadata(eq(properties), eq("en"), eq(1L));
  }

  // Regression for EXO-88373: editing a translation's summary must not clobber
  // that translation's OWN cover with the default article's. The "fr" backing
  // note already has its own distinct featured image (600); updating the "fr"
  // summary must keep 600, never copy the default's (500).
  @Test
  public void updateNewsInLanguageShouldPreserveExistingTranslationCover() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    mockUserIdentity();
    news.getProperties().setFeaturedImage(new NoteFeaturedImage(500L, null, null, 0L, 0L, null, null));

    Page frNote = mock(Page.class);
    lenient().when(frNote.getLang()).thenReturn("fr");
    NotePageProperties frProperties = new NotePageProperties();
    frProperties.setSummary("fr summary");
    frProperties.setFeaturedImage(new NoteFeaturedImage(600L, null, null, 0L, 0L, null, null));
    lenient().when(frNote.getProperties()).thenReturn(frProperties);
    Page defaultPage = mock(Page.class);
    NotePageProperties defaultPageProperties = new NotePageProperties();
    defaultPageProperties.setFeaturedImage(new NoteFeaturedImage(500L, null, null, 0L, 0L, null, null));
    lenient().when(defaultPage.getProperties()).thenReturn(defaultPageProperties);

    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                    eq(currentIdentity),
                                    eq(false),
                                    anyString(),
                                    any())).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);
    when(newsService.updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString()))
                                                                                                       .thenReturn(news);
    when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq("fr"))).thenReturn(frNote);
    lenient().when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq(null))).thenReturn(defaultPage);

    ArgumentCaptor<NotePageProperties> captor = ArgumentCaptor.forClass(NotePageProperties.class);

    runWithStaticMocks(() -> tool.updateNews(NEWS_ID, null, "New fr summary", null, "fr"));

    verify(noteService).saveNoteMetadata(captor.capture(), eq("fr"), eq(1L));
    // the write carries the translation's OWN cover (600), not the default's (500)
    assertEquals(Long.valueOf(600L), captor.getValue().getFeaturedImage().getId());
    assertEquals("New fr summary", captor.getValue().getSummary());
  }

  // A brand-new translation (no per-language backing-note metadata yet) still
  // inherits the default article's cover (500).
  @Test
  public void updateNewsNewTranslationShouldInheritDefaultCover() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    mockUserIdentity();
    news.getProperties().setFeaturedImage(new NoteFeaturedImage(500L, null, null, 0L, 0L, null, null));

    Page frNote = mock(Page.class);
    lenient().when(frNote.getProperties()).thenReturn(null);
    Page defaultPage = mock(Page.class);
    NotePageProperties defaultPageProperties = new NotePageProperties();
    defaultPageProperties.setFeaturedImage(new NoteFeaturedImage(500L, null, null, 0L, 0L, null, null));
    lenient().when(defaultPage.getProperties()).thenReturn(defaultPageProperties);

    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                    eq(currentIdentity),
                                    eq(false),
                                    anyString(),
                                    any())).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);
    when(newsService.updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString()))
                                                                                                       .thenReturn(news);
    lenient().when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq("fr"))).thenReturn(frNote);
    lenient().when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq(null))).thenReturn(defaultPage);

    ArgumentCaptor<NotePageProperties> captor = ArgumentCaptor.forClass(NotePageProperties.class);

    runWithStaticMocks(() -> tool.updateNews(NEWS_ID, null, "New summary", null, "fr"));

    verify(noteService).saveNoteMetadata(captor.capture(), eq("fr"), eq(1L));
    // a brand-new translation inherits the default article's cover (500)
    assertEquals(Long.valueOf(500L), captor.getValue().getFeaturedImage().getId());
  }

  // EXO-90294: a blank language is the article's OWN default version. It used to
  // fall back to whatever lang the loaded article carried, so an update meant for
  // the main article could land on a translation.
  // Unreachable today: buildArticle sets the lang from the version it read, and
  // the lang-null query matches `p.lang IS NULL`, so getLang() is always null
  // after a lang-less load. Kept so the tool does not depend on that property of
  // another class.
  @Test
  public void updateNewsWithoutLanguageShouldWriteTheDefaultArticle() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    mockUserIdentity();
    lenient().when(news.getLang()).thenReturn("fr");

    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                        eq(currentIdentity),
                                        eq(false),
                                        anyString(),
                                        any())).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);
    when(newsService.updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString()))
                                                                                                       .thenReturn(news);

    runWithStaticMocks(() -> tool.updateNews(NEWS_ID, null, "New summary", null, null));

    verify(noteService).saveNoteMetadata(any(NotePageProperties.class), eq(null), eq(1L));
    verify(news, atLeastOnce()).setLang(null);
    // a summary-only change is refreshed by exactly one CONTENT_AND_TITLE write
    verify(newsService, times(1)).updateNews(any(News.class), eq(USER), eq(false), anyBoolean(), anyString(), anyString());
  }

  // a title/body change on the default version is written once: the refresh
  // adds no second CONTENT_AND_TITLE write
  @Test
  public void updateNewsWithoutLanguageShouldWriteTheArticleOnce() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    mockUserIdentity();

    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                        eq(currentIdentity),
                                        eq(false),
                                        anyString(),
                                        any())).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);
    when(newsService.updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString())).thenReturn(news);

    NewsModel result = runWithStaticMocks(() -> tool.updateNews(NEWS_ID, "Updated", "New summary", "Updated content", null));

    assertEquals(NEWS_ID, result.id());
    // the summary is saved first, so the single title/body write covers both
    InOrder order = inOrder(noteService, newsService);
    order.verify(noteService).saveNoteMetadata(any(NotePageProperties.class), eq(null), eq(1L));
    order.verify(newsService)
         .updateNews(news,
                     USER,
                     false,
                     true,
                     NewsObjectType.ARTICLE.name().toLowerCase(),
                     NewsUpdateType.CONTENT_AND_TITLE.name());
    verify(newsService, times(1)).updateNews(any(News.class), eq(USER), eq(false), anyBoolean(), anyString(), anyString());
  }

  // EXO-90294: NewsService#updateNews routes to addNewArticleVersionWithLang only
  // when news.getLang() is set. The tool never set it, so update_news with a
  // language wrote the translated title and body into the MAIN article.
  @Test
  public void updateNewsInLanguageShouldCarryThatLanguageIntoTheTitleAndBodyWrite() throws Exception { // NOSONAR
    News news = mockNews();
    // a distinct object, so the lang set on the refresh cannot stand in
    News refreshed = mockNews();
    Space space = mockSpace();
    mockUserIdentity();

    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                        eq(currentIdentity),
                                        eq(false),
                                        anyString(),
                                        any())).thenReturn(news, refreshed);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);
    when(newsService.updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString()))
                                                                                                       .thenReturn(news);
    // stubbed but not expected, so the mutant fails on times(1) not on an NPE
    lenient().when(newsService.updateNews(eq(refreshed), eq(USER), eq(false), anyBoolean(), anyString(), anyString()))
                                                                                                                     .thenReturn(refreshed);

    runWithStaticMocks(() -> tool.updateNews(NEWS_ID, "Titre FR", null, "Contenu FR", "fr"));

    verify(news).setTitle("Titre FR");
    verify(news).setBody("<p>Contenu FR</p>");
    // the object the title/body write is made from carries the language
    verify(news).setLang("fr");
    verify(newsService).updateNews(eq(news),
                                   eq(USER),
                                   eq(false),
                                   anyBoolean(),
                                   eq(NewsObjectType.ARTICLE.name().toLowerCase()),
                                   eq("CONTENT_AND_TITLE"));
    // EXO-90294: exactly ONE write -- every updateNews with a lang creates a page
    // version unconditionally, so a second would duplicate the translation's.
    verify(newsService, times(1)).updateNews(any(News.class),
                                             anyString(),
                                             anyBoolean(),
                                             anyBoolean(),
                                             anyString(),
                                             anyString());
    verify(newsService, never()).updateNews(eq(refreshed), anyString(), anyBoolean(), anyBoolean(), anyString(), anyString());
  }

  @Test
  public void getNewsByIdShouldExposeIllustrationUrl() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();

    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                    eq(currentIdentity),
                                    eq(false),
                                    anyString(),
                                    any())).thenReturn(news);
    when(newsService.canViewNews(news, USER)).thenReturn(true);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);

    NewsModel result = runWithStaticMocks(() -> tool.getNewsById(NEWS_ID, null));

    assertEquals("/portal/rest/notes/illustration/" + NEWS_ID, result.illustrationUrl());
  }

  @Test(expected = IllegalAccessException.class)
  public void setNewsIllustrationWhenUserCannotEditShouldThrowException() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString()))
                                                                                                           .thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(false);

    tool.setNewsIllustration(NEWS_ID, "https://meeds.test/cover.png", null, null, null, "alt", "en", null);
  }

  /**
   * A user who can't edit the article is refused before an upload id is
   * resolved, which leaves the user's upload in place.
   * Mutants: the image resolved before the edit right is checked.
   *
   * @throws Exception never
   */
  @Test
  public void setNewsIllustrationRefusedForANonEditorLeavesTheUploadInPlace() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString())).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(false);

    try (MockedStatic<UploadToolUtils> upload = mockStatic(UploadToolUtils.class)) {
      try {
        tool.setNewsIllustration(NEWS_ID, null, null, null, null, "alt", "en", "up-1");
        fail("a user who can't edit the article must be refused");
      } catch (Exception e) { // NOSONAR the tool throws it sneakily
        assertTrue(e.toString(), e instanceof IllegalAccessException);
      }
      upload.verify(() -> UploadToolUtils.resolveImage(any(), any(), any(), any(), any(), anyLong()), never());
    }
    org.mockito.Mockito.verifyNoInteractions(uploadService);
  }

  // EXO-90294: the refresh re-reads the article, and for a language with no page
  // version yet buildArticle falls back to the DEFAULT version -- handing those
  // properties to the lang write made it overwrite the summary just saved.
  @Test
  public void updateNewsSummaryOnlyInLanguageShouldNotBeRevertedByTheRefresh() throws Exception { // NOSONAR
    News news = mockNews();
    // a language with no version yet re-reads with the DEFAULT's properties
    News refreshed = mockNews();
    NotePageProperties defaultProperties = new NotePageProperties();
    defaultProperties.setSummary("default summary");
    lenient().when(refreshed.getProperties()).thenReturn(defaultProperties);
    Space space = mockSpace();
    mockUserIdentity();

    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                        eq(currentIdentity),
                                        eq(false),
                                        anyString(),
                                        any())).thenReturn(news, refreshed);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);
    when(newsService.updateNews(eq(refreshed), eq(USER), eq(false), anyBoolean(), anyString(), anyString()))
                                                                                                            .thenReturn(refreshed);

    ArgumentCaptor<NotePageProperties> captor = ArgumentCaptor.forClass(NotePageProperties.class);

    runWithStaticMocks(() -> tool.updateNews(NEWS_ID, null, "resume fr", null, "fr"));

    verify(noteService).saveNoteMetadata(any(NotePageProperties.class), eq("fr"), eq(1L));
    // the version write carries the summary just saved, not the default's
    verify(refreshed).setProperties(captor.capture());
    assertEquals("resume fr", captor.getValue().getSummary());
    // ACCEPTED by the PO: a metadata-only write for a language with no version
    // yet creates one, and its title/body are the default's until translated --
    // the version is what makes the metadata readable at all.
    verify(refreshed, never()).setTitle(anyString());
    verify(refreshed, never()).setBody(anyString());
  }

  // EXO-90294: a language with no version of its own inherits the default's cover
  // id; reusing it replaces the default article's binary in place.
  @Test
  public void setNewsIllustrationOnAnInheritedCoverShouldNotReuseTheDefaultsFileId() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    mockUserIdentity();
    NotePageProperties defaultProperties = news.getProperties();
    defaultProperties.setFeaturedImage(new NoteFeaturedImage(500L, null, null, 0L, 0L, null, null));
    // no "de" version: the returned page has no lang
    Page defaultPage = mock(Page.class);
    lenient().when(defaultPage.getLang()).thenReturn(null);
    lenient().when(defaultPage.getProperties()).thenReturn(defaultProperties);

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString()))
                                                                                                       .thenReturn(news);
    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                        eq(currentIdentity),
                                        eq(false),
                                        anyString(),
                                        any())).thenReturn(news);
    lenient().when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq("de")))
             .thenReturn(defaultPage);
    lenient().when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq(null)))
             .thenReturn(defaultPage);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);
    when(newsService.updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString()))
                                                                                                       .thenReturn(news);

    ArgumentCaptor<NotePageProperties> captor = ArgumentCaptor.forClass(NotePageProperties.class);

    runWithUploadMocks(() -> tool.setNewsIllustration(NEWS_ID, "https://meeds.test/cover.png", null, null, null, "alt", "de", null));

    verify(noteService).saveNoteMetadata(captor.capture(), eq("de"), eq(1L));
    assertNull(captor.getValue().getFeaturedImage().getId());
  }

  // EXO-90294: removing a translation's INHERITED illustration would call
  // removeNoteFeaturedImage(isDraft=false), whose file deletion is unguarded.
  @Test
  public void removeNewsIllustrationOnAnInheritedCoverShouldRefuse() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    mockUserIdentity();
    NotePageProperties defaultProperties = news.getProperties();
    defaultProperties.setFeaturedImage(new NoteFeaturedImage(500L, null, null, 0L, 0L, null, null));
    Page defaultPage = mock(Page.class);
    lenient().when(defaultPage.getLang()).thenReturn(null);
    lenient().when(defaultPage.getProperties()).thenReturn(defaultProperties);

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString()))
                                                                                                       .thenReturn(news);
    lenient().when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                                  eq(currentIdentity),
                                                  eq(false),
                                                  anyString(),
                                                  any())).thenReturn(news);
    lenient().when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq("de")))
             .thenReturn(defaultPage);
    lenient().when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq(null)))
             .thenReturn(defaultPage);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);
    // the unguarded path is stubbed so the mutant fails on the deletion
    lenient().when(newsService.updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString()))
                                                                                                                .thenReturn(news);

    try {
      runWithStaticMocks(() -> tool.removeNewsIllustration(NEWS_ID, "de"));
      fail("removing an inherited illustration must not be accepted");
    } catch (IllegalArgumentException e) {
      assertTrue(e.getMessage().contains("de"));
    }
    verify(noteService, never()).removeNoteFeaturedImage(anyLong(), anyLong(), anyString(), anyBoolean(), anyLong());
  }

  // EXO-90294: the code is normalized once at the tool boundary, so the metadata,
  // the ownership verdict and the write cannot resolve to different languages.
  @Test
  public void updateNewsWithAPaddedUpperCaseLanguageShouldTargetTheSameTranslation() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    mockUserIdentity();

    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                        eq(currentIdentity),
                                        eq(false),
                                        anyString(),
                                        any())).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);
    when(newsService.updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString()))
                                                                                                       .thenReturn(news);

    // decoys answering the raw and trimmed codes, so dropping the normalization
    // fails on the assertions below rather than on an unresolved language
    Page rawCodePage = mock(Page.class);
    lenient().when(rawCodePage.getLang()).thenReturn("FR");
    NotePageProperties rawCodeProperties = new NotePageProperties();
    rawCodeProperties.setFeaturedImage(new NoteFeaturedImage(700L, null, null, 0L, 0L, null, null));
    lenient().when(rawCodePage.getProperties()).thenReturn(rawCodeProperties);
    lenient().when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq("  FR  ")))
             .thenReturn(rawCodePage);
    lenient().when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq("FR")))
             .thenReturn(rawCodePage);
    Page frPage = mock(Page.class);
    lenient().when(frPage.getLang()).thenReturn("fr");
    NotePageProperties frPageProperties = new NotePageProperties();
    frPageProperties.setFeaturedImage(new NoteFeaturedImage(600L, null, null, 0L, 0L, null, null));
    lenient().when(frPage.getProperties()).thenReturn(frPageProperties);
    lenient().when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq("fr"))).thenReturn(frPage);
    // the default read, so a resolution/write disagreement shows which language
    // won instead of dying on an NPE
    Page defaultPage = mock(Page.class);
    NotePageProperties defaultPageProperties = new NotePageProperties();
    defaultPageProperties.setFeaturedImage(new NoteFeaturedImage(500L, null, null, 0L, 0L, null, null));
    lenient().when(defaultPage.getProperties()).thenReturn(defaultPageProperties);
    lenient().when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq(null))).thenReturn(defaultPage);

    ArgumentCaptor<NotePageProperties> captor = ArgumentCaptor.forClass(NotePageProperties.class);

    runWithStaticMocks(() -> tool.updateNews(NEWS_ID, null, "resume fr", null, "  FR  "));

    verify(noteService).saveNoteMetadata(captor.capture(), eq("fr"), eq(1L));
    verify(news, atLeastOnce()).setLang("fr");
    // and the metadata was resolved from THAT translation, not from the raw code
    assertEquals(Long.valueOf(600L), captor.getValue().getFeaturedImage().getId());
  }

  // EXO-90294: a translation may have a version of its OWN and still name the
  // default's file, so "does a version exist" is the wrong question; the id is.
  @Test
  public void setNewsIllustrationOnATranslationSharingTheDefaultsFileShouldNotReuseTheFileId() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    mockUserIdentity();
    Page defaultPage = mock(Page.class);
    NotePageProperties defaultPageProperties = new NotePageProperties();
    defaultPageProperties.setFeaturedImage(new NoteFeaturedImage(500L, null, null, 0L, 0L, null, null));
    lenient().when(defaultPage.getProperties()).thenReturn(defaultPageProperties);
    // the "fr" version exists but still points at the default's file
    Page frPage = mock(Page.class);
    lenient().when(frPage.getLang()).thenReturn("fr");
    NotePageProperties frPageProperties = new NotePageProperties();
    frPageProperties.setFeaturedImage(new NoteFeaturedImage(500L, null, null, 0L, 0L, null, null));
    lenient().when(frPage.getProperties()).thenReturn(frPageProperties);

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString()))
                                                                                                       .thenReturn(news);
    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                        eq(currentIdentity),
                                        eq(false),
                                        anyString(),
                                        any())).thenReturn(news);
    lenient().when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq("fr"))).thenReturn(frPage);
    lenient().when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq(null))).thenReturn(defaultPage);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);
    when(newsService.updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString()))
                                                                                                       .thenReturn(news);

    ArgumentCaptor<NotePageProperties> captor = ArgumentCaptor.forClass(NotePageProperties.class);

    runWithUploadMocks(() -> tool.setNewsIllustration(NEWS_ID, "https://meeds.test/cover.png", null, null, null, "alt", "fr", null));

    verify(noteService).saveNoteMetadata(captor.capture(), eq("fr"), eq(1L));
    assertNull(captor.getValue().getFeaturedImage().getId());
  }

  // Same sequence on the removal side: the fr version exists but shares the
  // default's file, so deleting it would destroy the default article's image.
  @Test
  public void removeNewsIllustrationOnATranslationSharingTheDefaultsFileShouldRefuse() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    mockUserIdentity();
    NotePageProperties loaded = news.getProperties();
    loaded.setFeaturedImage(new NoteFeaturedImage(500L, null, null, 0L, 0L, null, null));
    Page defaultPage = mock(Page.class);
    NotePageProperties defaultPageProperties = new NotePageProperties();
    defaultPageProperties.setFeaturedImage(new NoteFeaturedImage(500L, null, null, 0L, 0L, null, null));
    lenient().when(defaultPage.getProperties()).thenReturn(defaultPageProperties);
    Page frPage = mock(Page.class);
    lenient().when(frPage.getLang()).thenReturn("fr");
    NotePageProperties frPageProperties = new NotePageProperties();
    frPageProperties.setFeaturedImage(new NoteFeaturedImage(500L, null, null, 0L, 0L, null, null));
    lenient().when(frPage.getProperties()).thenReturn(frPageProperties);

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString()))
                                                                                                       .thenReturn(news);
    lenient().when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                                  eq(currentIdentity),
                                                  eq(false),
                                                  anyString(),
                                                  any())).thenReturn(news);
    lenient().when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq("fr"))).thenReturn(frPage);
    lenient().when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq(null))).thenReturn(defaultPage);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);
    lenient().when(newsService.updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString()))
                                                                                                                .thenReturn(news);

    try {
      runWithStaticMocks(() -> tool.removeNewsIllustration(NEWS_ID, "fr"));
      fail("removing an illustration shared with the default article must not be accepted");
    } catch (IllegalArgumentException e) {
      assertTrue(e.getMessage().contains("fr"));
    }
    verify(noteService, never()).removeNoteFeaturedImage(anyLong(), anyLong(), anyString(), anyBoolean(), anyLong());
  }

  // EXO-90294: without the default's metadata, ownership is unknowable and this
  // guard's callers delete or replace the file, so a failed read must refuse.
  @Test
  public void removeNewsIllustrationShouldRefuseWhenTheDefaultVersionCannotBeRead() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    mockUserIdentity();
    NotePageProperties loaded = news.getProperties();
    loaded.setFeaturedImage(new NoteFeaturedImage(500L, null, null, 0L, 0L, null, null));
    Page frPage = mock(Page.class);
    lenient().when(frPage.getLang()).thenReturn("fr");
    NotePageProperties frPageProperties = new NotePageProperties();
    frPageProperties.setFeaturedImage(new NoteFeaturedImage(500L, null, null, 0L, 0L, null, null));
    lenient().when(frPage.getProperties()).thenReturn(frPageProperties);

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString()))
                                                                                                       .thenReturn(news);
    lenient().when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                                  eq(currentIdentity),
                                                  eq(false),
                                                  anyString(),
                                                  any())).thenReturn(news);
    lenient().when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq("fr"))).thenReturn(frPage);
    when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq(null)))
                                                                                              .thenThrow(new WikiException("storage down"));
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);
    lenient().when(newsService.updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString()))
                                                                                                                .thenReturn(news);

    try {
      runWithStaticMocks(() -> tool.removeNewsIllustration(NEWS_ID, "fr"));
      fail("a cover whose ownership could not be established must not be deleted");
    } catch (IllegalStateException e) {
      assertTrue(e.getMessage().contains("fr"));
      // says what happened rather than blaming the default
      assertTrue(e.getMessage().contains("could not be read"));
      assertFalse(e.getMessage().contains("set_news_illustration"));
    }
    verify(noteService, never()).removeNoteFeaturedImage(anyLong(), anyLong(), anyString(), anyBoolean(), anyLong());
  }

  // EXO-90294: getNoteByIdAndLang returns null for a missing page rather than
  // throwing, so a null read is as blind as a throw and must refuse too.
  @Test
  public void removeNewsIllustrationShouldRefuseWhenTheDefaultVersionReadsNull() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    mockUserIdentity();
    NotePageProperties loaded = news.getProperties();
    loaded.setFeaturedImage(new NoteFeaturedImage(500L, null, null, 0L, 0L, null, null));
    Page frPage = mock(Page.class);
    lenient().when(frPage.getLang()).thenReturn("fr");
    NotePageProperties frPageProperties = new NotePageProperties();
    frPageProperties.setFeaturedImage(new NoteFeaturedImage(500L, null, null, 0L, 0L, null, null));
    lenient().when(frPage.getProperties()).thenReturn(frPageProperties);

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString()))
                                                                                                       .thenReturn(news);
    lenient().when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                                  eq(currentIdentity),
                                                  eq(false),
                                                  anyString(),
                                                  any())).thenReturn(news);
    lenient().when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq("fr"))).thenReturn(frPage);
    when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq(null))).thenReturn(null);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);
    // the unguarded path is stubbed so the mutant fails on the deletion
    lenient().when(newsService.updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString()))
                                                                                                                .thenReturn(news);

    try {
      runWithStaticMocks(() -> tool.removeNewsIllustration(NEWS_ID, "fr"));
      fail("a cover whose ownership could not be established must not be deleted");
    } catch (IllegalStateException e) {
      assertTrue(e.getMessage().contains("could not be read"));
    }
    verify(noteService, never()).removeNoteFeaturedImage(anyLong(), anyLong(), anyString(), anyBoolean(), anyLong());
  }

  // EXO-90294: both reads in refreshAndModel are contractually nullable --
  // getNewsByIdAndLang is documented so, and addNewArticleVersionWithLang (the
  // branch taken when lang is set) ends with an explicit `return null`. An NPE
  // here reaches the model as "check your Tool input types" AFTER the write
  // succeeded, which invites a retry that writes a second version.
  @Test
  public void setNewsIllustrationShouldReportAFailedReadBackRatherThanThrowNpe() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    mockUserIdentity();

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString()))
                                                                                                       .thenReturn(news);
    // the post-write re-read comes back null
    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                        eq(currentIdentity),
                                        eq(false),
                                        anyString(),
                                        any())).thenReturn(null);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);

    try {
      runWithUploadMocks(() -> tool.setNewsIllustration(NEWS_ID, "https://meeds.test/cover.png", null, null, null, "alt", null, null));
      fail("a failed read back must be reported, not dereferenced");
    } catch (ObjectNotFoundException e) {
      assertTrue(e.getMessage().contains("could not be read back"));
    }
  }

  // Same method, the other nullable: the re-read succeeds but the version write
  // returns null. A LANGUAGE is required for the fixture to be real -- only then
  // does updateNews route to addNewArticleVersionWithLang, the branch with the
  // `return null`; with no language it falls through to `return news`, which
  // cannot be null on a path that null-checked the argument one frame above.
  @Test
  public void setNewsIllustrationShouldReportAFailedVersionWriteRatherThanThrowNpe() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    mockUserIdentity();

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString()))
                                                                                                       .thenReturn(news);
    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                        eq(currentIdentity),
                                        eq(false),
                                        anyString(),
                                        any())).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);
    when(newsService.updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString())).thenReturn(null);

    try {
      runWithUploadMocks(() -> tool.setNewsIllustration(NEWS_ID, "https://meeds.test/cover.png", null, null, null, "alt", "fr", null));
      fail("a failed version write must be reported, not dereferenced");
    } catch (ObjectNotFoundException e) {
      assertTrue(e.getMessage().contains("could not be read back"));
    }
  }

  /**
   * Outside a run limited to a space, a cover is set on an article another member owns as before, on the edit right alone.
   * Mutant: the owner guard applied outside a run limited to a space.
   */
  @Test
  public void setNewsIllustrationShouldSaveMetadataAndRefresh() throws Exception { // NOSONAR
    actingIdentity = limitedTo(null);
    setIllustrationAndRefresh("someone");
  }

  /**
   * In a run limited to a space, a cover is set on the user's own article.
   * Mutant: the guard refusing the user's own article.
   */
  @Test
  public void setNewsIllustrationShouldSaveMetadataAndRefreshOnTheUsersOwnArticleInASpaceScopedRun() throws Exception { // NOSONAR
    actingIdentity = limitedTo(SPACE_ID);
    setIllustrationAndRefresh(USER);
  }

  /**
   * Runs the edit on an article of the given owner, which the current user
   * may edit, and checks it is written.
   *
   * @param owner the owner of the article
   * @throws Exception when the edit fails
   */
  private void setIllustrationAndRefresh(String owner) throws Exception {
    News news = mockNews();
    lenient().when(news.getOwner()).thenReturn(owner);
    Space space = mockSpace();
    mockUserIdentity();

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString()))
                                                                                                       .thenReturn(news);
    // the post-write refresh re-reads the article in the language it wrote
    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                        eq(currentIdentity),
                                        eq(false),
                                        anyString(),
                                        any())).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);
    when(newsService.updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString()))
                                                                                                       .thenReturn(news);

    NewsModel result = runWithUploadMocks(() -> tool.setNewsIllustration(NEWS_ID,
                                                                         "https://meeds.test/cover.png",
                                                                         null,
                                                                         null,
                                                                         null,
                                                                         "alt",
                                                                         "en",
                                                                         null));

    assertEquals(NEWS_ID, result.id());
    verify(noteService).saveNoteMetadata(any(NotePageProperties.class), eq("en"), eq(1L));
    verify(newsService).updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString());
  }

  /**
   * A cover sent through an upload link reaches mcp-server's shared resolver
   * with its upload id and the upload service, which reads it owner-checked
   * and consumes it; the image staged for the note's metadata is released
   * once the cover is set, and when setting it fails.
   * Mutants: the upload id not forwarded, the upload service not passed (the
   * overload that refuses an upload id), the staged image released only on
   * a failure, or not at all.
   *
   * @throws Exception never
   */
  @Test
  public void setNewsIllustrationFromAnUploadUsesTheSharedResolverAndReleasesTheStagedImage() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();
    mockUserIdentity();
    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString())).thenReturn(news);
    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString(), any()))
                                                                                                                     .thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);
    when(newsService.updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString())).thenReturn(news);

    try (MockedStatic<UploadToolUtils> upload = mockStatic(UploadToolUtils.class)) {
      UploadToolUtils.FetchedContent image = new UploadToolUtils.FetchedContent(new byte[] { 1, 2, 3 }, "image/png", "chart.png");
      upload.when(() -> UploadToolUtils.resolveImage(any(), any(), any(), any(), any(), anyLong())).thenReturn(image);
      upload.when(() -> UploadToolUtils.materialize(any(), any(), anyString(), anyString())).thenReturn("staged-1", "staged-2");

      runWithStaticMocks(() -> tool.setNewsIllustration(NEWS_ID, null, null, null, null, "alt", "en", "up-1"));

      upload.verify(() -> UploadToolUtils.resolveImage(org.mockito.ArgumentMatchers.same(attachmentService),
                                                       org.mockito.ArgumentMatchers.same(fileService),
                                                       org.mockito.ArgumentMatchers.same(uploadService),
                                                       any(),
                                                       eq(new UploadToolUtils.ImageSource(null, null, null, null, "up-1")),
                                                       eq(UploadToolUtils.DEFAULT_MAX_BYTES)));
      upload.verify(() -> UploadToolUtils.release(uploadService, "staged-1"));

      when(noteService.saveNoteMetadata(any(NotePageProperties.class), anyString(), anyLong())).thenThrow(new IllegalStateException("boom"));
      try {
        runWithStaticMocks(() -> tool.setNewsIllustration(NEWS_ID, null, null, null, null, "alt", "en", "up-2"));
        fail("a failed metadata write must be reported");
      } catch (IllegalStateException e) {
        assertTrue(e.getMessage().contains("Could not set the news cover image"));
      }
      upload.verify(() -> UploadToolUtils.release(uploadService, "staged-2"));
    }
  }

  @Test(expected = ObjectNotFoundException.class)
  public void removeNewsIllustrationWhenNoCoverShouldThrowException() throws Exception { // NOSONAR
    News news = mockNews();
    Space space = mockSpace();

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString()))
                                                                                                           .thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);

    tool.removeNewsIllustration(NEWS_ID, "en");
  }

  /**
   * Outside a run limited to a space, the cover of an article another member owns is removed as before, on the edit right alone.
   * Mutant: the owner guard applied outside a run limited to a space.
   */
  @Test
  public void removeNewsIllustrationShouldRemoveFeaturedImageAndRefresh() throws Exception { // NOSONAR
    actingIdentity = limitedTo(null);
    removeIllustrationAndRefresh("someone");
  }

  /**
   * In a run limited to a space, the cover of the user's own article is removed.
   * Mutant: the guard refusing the user's own article.
   */
  @Test
  public void removeNewsIllustrationShouldRemoveFeaturedImageAndRefreshOnTheUsersOwnArticleInASpaceScopedRun() throws Exception { // NOSONAR
    actingIdentity = limitedTo(SPACE_ID);
    removeIllustrationAndRefresh(USER);
  }

  /**
   * Runs the edit on an article of the given owner, which the current user
   * may edit, and checks it is written.
   *
   * @param owner the owner of the article
   * @throws Exception when the edit fails
   */
  private void removeIllustrationAndRefresh(String owner) throws Exception {
    News news = mockNews();
    lenient().when(news.getOwner()).thenReturn(owner);
    NotePageProperties ownProperties = news.getProperties();
    ownProperties.setFeaturedImage(new NoteFeaturedImage(500L, null, null, 0L, 0L, null, null));
    Space space = mockSpace();
    mockUserIdentity();
    // "en" has a version of its own, so removing its cover is legitimate
    Page ownPage = mock(Page.class);
    lenient().when(ownPage.getLang()).thenReturn("en");
    lenient().when(ownPage.getProperties()).thenReturn(ownProperties);
    when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq("en"))).thenReturn(ownPage);
    Page defaultPage = mock(Page.class);
    NotePageProperties defaultPageProperties = new NotePageProperties();
    defaultPageProperties.setFeaturedImage(new NoteFeaturedImage(700L, null, null, 0L, 0L, null, null));
    lenient().when(defaultPage.getProperties()).thenReturn(defaultPageProperties);
    lenient().when(noteService.getNoteByIdAndLang(eq(NEWS_ID), eq(currentIdentity), eq(null), eq(null))).thenReturn(defaultPage);

    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString()))
                                                                                                       .thenReturn(news);
    // the post-write refresh re-reads the article in the language it wrote
    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)),
                                        eq(currentIdentity),
                                        eq(false),
                                        anyString(),
                                        any())).thenReturn(news);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.canEditNews(news, USER)).thenReturn(true);
    when(newsService.updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString()))
                                                                                                       .thenReturn(news);

    NewsModel result = runWithStaticMocks(() -> tool.removeNewsIllustration(NEWS_ID, "en"));

    assertEquals(NEWS_ID, result.id());
    verify(noteService).removeNoteFeaturedImage(eq(NEWS_ID), eq(500L), eq("en"), eq(false), eq(1L));
    verify(newsService).updateNews(eq(news), eq(USER), eq(false), anyBoolean(), anyString(), anyString());
  }

  /**
   * In a run limited to a space, none of the three article edits, nor the
   * post to the space's stream, reaches an article another member owns, nor
   * one with no owner, though the current user's space role lets them write
   * it: each is refused before any write. A run whose identity can't be read
   * is taken for a limited one.
   * Mutants: the guard dropped from one of the tools, moved after the cover
   * is fetched and uploaded, moved after the stream post's setters and draft
   * read, the owner comparison inverted, or an unreadable identity taken for
   * an unlimited run.
   */
  @Test
  public void articleEditsInASpaceScopedRunRefuseAnArticleOfAnotherOwner() throws Exception { // NOSONAR
    for (String owner : new String[] { "someone", null }) {
      actingIdentity = limitedTo(SPACE_ID);
      assertEditsRefused(owner);
    }
    actingIdentity = null;
    actingIdentityUnreadable = true;
    assertEditsRefused("someone");
  }

  /**
   * @param owner the owner of the article, never the current user
   * @throws Exception when the setup fails
   */
  private void assertEditsRefused(String owner) throws Exception {
    News news = mockNews();
    lenient().when(news.getOwner()).thenReturn(owner);
    Space space = mockSpace();
    lenient().when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString(), any()))
             .thenReturn(news);
    lenient().when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString()))
             .thenReturn(news);
    lenient().when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    lenient().when(newsService.canEditNews(news, USER)).thenReturn(true);

    lenient().when(spaceService.canPublishOnSpace(space, USER)).thenReturn(true);

    List<CheckedSupplier<?>> edits = List.of(() -> tool.updateNews(NEWS_ID, "Updated", "Updated summary", "Updated content", "en"),
                                             () -> tool.publishNewsInActivityStream(NEWS_ID),
                                             () -> tool.setNewsIllustration(NEWS_ID, null, "iVBORw0KGgo=", null, null, "alt", "en", null),
                                             () -> tool.removeNewsIllustration(NEWS_ID, "en"));
    for (CheckedSupplier<?> edit : edits) {
      Exception refusal = null;
      try (MockedStatic<UploadToolUtils> upload = mockStatic(UploadToolUtils.class)) {
        try {
          runWithStaticMocks(edit);
        } catch (Exception e) {
          refusal = e;
        }
        // refused before the cover is fetched or uploaded, not only before it is saved
        upload.verifyNoInteractions();
      }
      // any other outcome, a later failure included, means the edit went past the guard
      assertTrue("The edit of an article of " + owner + " wasn't refused by the owner guard: " + refusal,
                 refusal instanceof IllegalAccessException
                     && refusal.getMessage().contains("only an article of the current user"));
    }
    verify(newsService, never()).updateNews(any(), anyString(), any(), anyBoolean(), anyString(), anyString());
    verify(noteService, never()).saveNoteMetadata(any(), any(), anyLong());
    verify(noteService, never()).removeNoteFeaturedImage(anyLong(), anyLong(), any(), anyBoolean(), anyLong());
    verify(newsService, never()).postNews(any(), anyString());
    verify(newsService, never()).getNewsById(anyString(), any(), anyBoolean(), eq(NewsObjectType.LATEST_DRAFT.name().toLowerCase()));
    verify(news, never()).setPublisher(anyString());
  }

  /**
   * In a run limited to a space, the user's own article is posted to its
   * space's stream.
   * Mutant: the owner guard refusing the user's own article.
   */
  @Test
  public void publishNewsInActivityStreamPostsTheUsersOwnArticleInASpaceScopedRun() throws Exception { // NOSONAR
    actingIdentity = limitedTo(SPACE_ID);
    postToStreamAnArticleOf(USER);
  }

  /**
   * Outside a run limited to a space, another member's article is posted to
   * its space's stream as before, on the publisher's right alone.
   * Mutant: the owner guard applied outside a run limited to a space.
   */
  @Test
  public void publishNewsInActivityStreamPostsAnotherMembersArticleOutsideASpaceScopedRun() throws Exception { // NOSONAR
    actingIdentity = limitedTo(null);
    postToStreamAnArticleOf("someone");
  }

  /**
   * Posts to the stream an article with no activity yet, of the given owner,
   * and checks it is posted.
   *
   * @param owner the owner of the article
   * @throws Exception when the post fails
   */
  private void postToStreamAnArticleOf(String owner) throws Exception {
    News article = mockNews();
    when(article.getActivityId()).thenReturn(null);
    lenient().when(article.getOwner()).thenReturn(owner);
    Space space = mockSpace();
    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.ARTICLE.name().toLowerCase()))).thenReturn(article);
    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.LATEST_DRAFT.name().toLowerCase()))).thenReturn(null);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(spaceService.canPublishOnSpace(space, USER)).thenReturn(true);
    when(newsService.updateNews(eq(article), eq(USER), eq(true), anyBoolean(), anyString(), anyString())).thenReturn(article);

    runWithStaticMocks(() -> tool.publishNewsInActivityStream(NEWS_ID));

    verify(newsService).postNews(article, USER);
  }

  /**
   * @param spaceScope the space the call is limited to, null for none
   * @return an acting identity carrying that space scope
   */
  private ActingIdentity limitedTo(Long spaceScope) {
    ActingIdentity identity = mock(ActingIdentity.class);
    lenient().when(identity.spaceScope()).thenReturn(spaceScope);
    return identity;
  }

  private void mockUserIdentity() {
    org.exoplatform.social.core.identity.model.Identity socialIdentity =
                                                                       mock(org.exoplatform.social.core.identity.model.Identity.class);
    lenient().when(socialIdentity.getId()).thenReturn("1");
    when(identityManager.getOrCreateUserIdentity(USER)).thenReturn(socialIdentity);
  }

  /**
   * @param news an article
   * @return the article, posted, not published to a target and not deleted,
   *         as the space scope keeps one
   */
  private News postedInItsSpace(News news) {
    lenient().when(news.isPublished()).thenReturn(false);
    lenient().when(news.isDeleted()).thenReturn(false);
    lenient().when(news.getPublicationState()).thenReturn(NewsService.POSTED);
    return news;
  }

  /**
   * @param news a mocked article
   * @param instant its publication instant, ISO-8601, null for none
   * @return the same article
   */
  private News publishedOn(News news, String instant) {
    lenient().when(news.getPublicationDate()).thenReturn(instant == null ? null : Date.from(Instant.parse(instant)));
    return news;
  }

  /**
   * @param state the stored publication state, or null
   * @param activityId the article's activity id, or null
   * @return an article with that state and activity, published to no target
   */
  private News withState(String state, String activityId) {
    News news = mockNews();
    lenient().when(news.isPublished()).thenReturn(false);
    lenient().when(news.getPublicationState()).thenReturn(state);
    lenient().when(news.getActivityId()).thenReturn(activityId);
    return news;
  }

  /**
   * An edit that leaves the body alone writes the stored one, with its
   * mentions, not the one it was read with, whose mentions are links; and the
   * agent reads a mention as {@code @username}.
   * Mutants: the stored body not used for a title edit, or for the refresh of
   * a summary edit; the links kept in the answer.
   */
  @Test
  public void updateNewsShouldKeepTheMentionsOfABodyItDoesNotChange() throws Exception { // NOSONAR
    actingIdentity = limitedTo(null);
    Space space = mockSpace();
    mockUserIdentity();
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString(), any()))
                                                                                                                          .thenAnswer(invocation -> articleMentioningMary(NEWS_ID));
    when(newsService.canEditNews(any(News.class), eq(USER))).thenReturn(true);
    List<String> written = new ArrayList<>();
    when(newsService.updateNews(any(News.class), eq(USER), eq(false), anyBoolean(), anyString(), anyString()))
                                                                                                               .thenAnswer(invocation -> {
                                                                                                                 News news = invocation.getArgument(0);
                                                                                                                 written.add(news.getBody());
                                                                                                                 return news;
                                                                                                               });

    NewsModel titleChanged = runWithStaticMocks(() -> tool.updateNews(NEWS_ID, "New title", null, null, null));
    NewsModel summaryChanged = runWithStaticMocks(() -> tool.updateNews(NEWS_ID, null, "New summary", null, null));

    assertEquals(List.of(STORED_BODY, STORED_BODY), written);
    assertEquals(STORED_BODY, titleChanged.content());
    assertEquals(STORED_BODY, summaryChanged.content());
  }

  /**
   * Publishing an article writes the stored body of its draft, with its
   * mentions.
   * Mutant: the body the draft was read with used instead.
   */
  @Test
  public void publishNewsInActivityStreamShouldKeepTheMentionsOfTheDraft() throws Exception { // NOSONAR
    actingIdentity = limitedTo(null);
    News article = articleMentioningMary(NEWS_ID);
    article.setBody("<p>Old</p>");
    article.setOriginalBody("<p>Old</p>");
    Space space = mockSpace();
    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.ARTICLE.name().toLowerCase()))).thenReturn(article);
    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 eq(NewsObjectType.LATEST_DRAFT.name().toLowerCase()))).thenReturn(articleMentioningMary(13L));
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(spaceService.canPublishOnSpace(space, USER)).thenReturn(true);
    when(newsService.updateNews(eq(article), eq(USER), eq(true), anyBoolean(), anyString(), anyString())).thenReturn(article);

    runWithStaticMocks(() -> tool.publishNewsInActivityStream(NEWS_ID));

    assertEquals(STORED_BODY, article.getBody());
  }

  /**
   * Publishing an article that has no draft writes its stored body, with its
   * mentions.
   * Mutant: the body the article was read with used instead.
   */
  @Test
  public void publishNewsInActivityStreamShouldKeepTheMentionsOfAnArticleWithoutDraft() throws Exception { // NOSONAR
    actingIdentity = limitedTo(null);
    News article = articleMentioningMary(NEWS_ID);
    Space space = mockSpace();
    when(newsService.getNewsById(eq(String.valueOf(NEWS_ID)),
                                 eq(currentIdentity),
                                 eq(false),
                                 anyString())).thenAnswer(invocation -> NewsObjectType.ARTICLE.name()
                                                                                              .equalsIgnoreCase(invocation.getArgument(3)) ? article
                                                                                                                                          : null);
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(spaceService.canPublishOnSpace(space, USER)).thenReturn(true);
    when(newsService.updateNews(eq(article), eq(USER), eq(true), anyBoolean(), anyString(), anyString())).thenReturn(article);

    runWithStaticMocks(() -> tool.publishNewsInActivityStream(NEWS_ID));

    assertEquals(STORED_BODY, article.getBody());
  }

  /**
   * The answer to a change of the summary alone gives the body as it is
   * displayed: the link of a role tells its name, the stored form doesn't.
   * Mutant: the stored body left in the answer.
   */
  @Test
  public void updateNewsSummaryShouldAnswerWithTheDisplayedBody() throws Exception { // NOSONAR
    actingIdentity = limitedTo(null);
    String displayedBody = "<p>Ask <a class=\"user-suggester\" data-role=\"member\" data-identity-id=\"5\">Members</a></p>";
    News article = articleMentioningMary(NEWS_ID);
    article.setBody(displayedBody);
    article.setOriginalBody("<p>Ask @member:5</p>");
    Space space = mockSpace();
    mockUserIdentity();
    when(spaceService.getSpaceById(String.valueOf(SPACE_ID))).thenReturn(space);
    when(newsService.getNewsByIdAndLang(eq(String.valueOf(NEWS_ID)), eq(currentIdentity), eq(false), anyString(), any()))
                                                                                                                          .thenAnswer(invocation -> {
                                                                                                                            article.setBody(displayedBody);
                                                                                                                            return article;
                                                                                                                          });
    when(newsService.canEditNews(any(News.class), eq(USER))).thenReturn(true);
    List<String> written = new ArrayList<>();
    when(newsService.updateNews(any(News.class), eq(USER), eq(false), anyBoolean(), anyString(), anyString()))
                                                                                                               .thenAnswer(invocation -> {
                                                                                                                 News news = invocation.getArgument(0);
                                                                                                                 written.add(news.getBody());
                                                                                                                 return news;
                                                                                                               });

    NewsModel summaryChanged = runWithStaticMocks(() -> tool.updateNews(NEWS_ID, null, "New summary", null, null));

    assertEquals(List.of("<p>Ask @member:5</p>"), written);
    assertEquals(displayedBody, summaryChanged.content());
  }

  /**
   * @param id the id of the article
   * @return an article as the service reads it: the link of its mention in its
   *         body, the mention in its stored body
   */
  private News articleMentioningMary(long id) {
    NotePageProperties properties = new NotePageProperties();
    properties.setSummary(SUMMARY);
    News news = new News();
    news.setId(String.valueOf(id));
    news.setSpaceId(String.valueOf(SPACE_ID));
    news.setTitle(TITLE);
    news.setProperties(properties);
    news.setBody(STORED_BODY.replace("@mary", MENTION_LINK));
    news.setOriginalBody(STORED_BODY);
    news.setActivityId("99");
    return news;
  }

  private News mockNews() {
    return mockNews(String.valueOf(NEWS_ID), SPACE_ID, TITLE);
  }

  private News mockNews(String id, long spaceId, String title) {
    News news = mock(News.class);
    NotePageProperties properties = new NotePageProperties();
    properties.setSummary(SUMMARY);

    lenient().when(news.getId()).thenReturn(id);
    lenient().when(news.getTitle()).thenReturn(title);
    lenient().when(news.getBody()).thenReturn("<p>Content</p>");
    lenient().when(news.getUrl()).thenReturn("/news/" + id);
    lenient().when(news.getSpaceId()).thenReturn(String.valueOf(spaceId));
    lenient().when(news.getProperties()).thenReturn(properties);
    lenient().when(news.getPublisher()).thenReturn(USER);
    lenient().when(news.getPublicationDate()).thenReturn(new Date());
    lenient().when(news.isPublished()).thenReturn(true);
    lenient().when(news.isActivityPosted()).thenReturn(true);
    lenient().when(news.getActivityId()).thenReturn("99");
    lenient().when(news.getViewsCount()).thenReturn(3L);
    lenient().when(news.getCommentsCount()).thenReturn(1);
    lenient().when(news.getLikesCount()).thenReturn(2);
    lenient().when(news.getIllustrationURL()).thenReturn("/portal/rest/notes/illustration/" + id);
    return news;
  }

  private Space mockSpace() {
    Space space = mock(Space.class);
    lenient().when(space.getSpaceId()).thenReturn(SPACE_ID);
    lenient().when(space.getDisplayName()).thenReturn("Space");
    lenient().when(space.getDescription()).thenReturn("Space description");
    lenient().when(space.getVisibility()).thenReturn("private");
    lenient().when(space.getRegistration()).thenReturn("closed");
    lenient().when(space.getAvatarUrl()).thenReturn("/avatar");
    lenient().when(space.getBannerUrl()).thenReturn("/banner");
    lenient().when(space.getMembers()).thenReturn(new String[] { USER });
    lenient().when(space.getManagers()).thenReturn(new String[] { USER });
    lenient().when(space.getCategoryIds()).thenReturn(Collections.emptyList());
    return space;
  }

  private <T> T runWithStaticMocks(CheckedSupplier<T> supplier) throws Exception { // NOSONAR
    try (MockedStatic<McpToolUtils> mcp = mockStatic(McpToolUtils.class);
        MockedStatic<CommonsUtils> commons = mockStatic(CommonsUtils.class);
        MockedStatic<UserToolUtils> users = mockStatic(UserToolUtils.class);
        MockedStatic<SpaceToolUtils> spaces = mockStatic(SpaceToolUtils.class)) {

      mcp.when(McpToolUtils::getUserTimeZone).thenReturn(TimeZone.getTimeZone("UTC"));
      if (actingIdentityUnreadable) {
        mcp.when(McpToolUtils::getCurrentActingIdentity).thenThrow(new IllegalStateException("unreadable"));
      } else {
        mcp.when(McpToolUtils::getCurrentActingIdentity).thenReturn(actingIdentity);
      }
      mcp.when(() -> McpToolUtils.formatDate(any(Date.class))).thenReturn("2024-01-01T00:00:00Z");
      mcp.when(() -> McpToolUtils.contentToHtml(anyString()))
         .thenAnswer(invocation -> "<p>" + invocation.getArgument(0) + "</p>");
      mcp.when(() -> McpToolUtils.userLinksToMentions(any())).thenAnswer(invocation -> {
        String body = invocation.getArgument(0);
        return body == null ? null : body.replace(MENTION_LINK, "@mary");
      });

      commons.when(CommonsUtils::getCurrentDomain).thenReturn("https://meeds.test");

      UserModel user = new UserModel();
      user.setUsername(USER);
      user.setDisplayName("Root User");

      users.when(() -> UserToolUtils.toUserModel(any(),
                                                 any(),
                                                 any(),
                                                 any(),
                                                 any(),
                                                 anyString(),
                                                 anyString(),
                                                 any(),
                                                 anyBoolean()))
           .thenReturn(user);

      SpaceModel spaceModel = new SpaceModel();
      spaceModel.setSpaceId(SPACE_ID);
      spaceModel.setName("Space");

      spaces.when(() -> SpaceToolUtils.toSpaceModel(any(), any(), anyString()))
            .thenReturn(spaceModel);

      return supplier.get();
    }
  }

  private <T> T runWithUploadMocks(CheckedSupplier<T> supplier) throws Exception { // NOSONAR
    try (MockedStatic<UploadToolUtils> upload = mockStatic(UploadToolUtils.class)) {
      UploadToolUtils.FetchedContent image = new UploadToolUtils.FetchedContent(new byte[] { 1, 2, 3 }, "image/png", "image.png");
      upload.when(() -> UploadToolUtils.resolveImage(any(),
                                                     any(),
                                                     any(),
                                                     any(),
                                                     any(),
                                                     anyLong()))
            .thenReturn(image);
      upload.when(() -> UploadToolUtils.materialize(any(), any(), anyString(), anyString())).thenReturn("upload-1");
      return runWithStaticMocks(supplier);
    }
  }

  private class TestableNewsMcpTool extends NewsMcpTool {

    TestableNewsMcpTool(PortalContainer container) {
      super(container, spaceScopeResolver);
    }

    @Override
    public Identity getCurrentUserAclIdentity() {
      return currentIdentity;
    }

    @Override
    public String getCurrentUserName() {
      return USER;
    }

    @Override
    public Locale getCurrentUserLocale() {
      return Locale.ENGLISH;
    }

    @Override
    public Locale getCurrentUserLocale(String username) {
      return Locale.ENGLISH;
    }
  }

  @FunctionalInterface
  private interface CheckedSupplier<T> {
    T get() throws Exception; // NOSONAR
  }

}
