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

import static io.meeds.content.news.service.NewsService.DRAFT;
import static io.meeds.content.news.service.NewsService.EXTERNAL_PAGE;
import static io.meeds.content.news.service.NewsService.NEWS_ACTIVITIES;
import static io.meeds.content.news.service.NewsService.NEWS_ACTIVITY_POSTED;
import static io.meeds.content.news.service.NewsService.NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME;
import static io.meeds.content.news.service.NewsService.NEWS_DELETED;
import static io.meeds.content.news.service.NewsService.NEWS_PUBLICATION_STATE;
import static io.meeds.content.news.service.NewsService.POSTED;
import static io.meeds.content.news.service.NewsService.PUBLISHED;
import static io.meeds.content.news.service.NewsService.SCHEDULE_POST_DATE;
import static io.meeds.content.news.service.NewsService.UNPUBLISH_SCHEDULED;
import static io.meeds.content.news.service.NewsService.UNPUBLISH_SCHEDULED_DATE;
import static io.meeds.content.news.utils.NewsUtils.NewsObjectType.ARTICLE;
import static io.meeds.content.news.utils.NewsUtils.NewsObjectType.LATEST_DRAFT;
import static io.meeds.content.news.utils.NewsUtils.NewsUpdateType.CATEGORIES;
import static io.meeds.content.news.utils.NewsUtils.NewsUpdateType.CONTENT_AND_TITLE;
import static io.meeds.content.news.utils.NewsUtils.NewsUpdateType.POSTING_AND_PUBLISHING;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.social.core.space.SpaceUtils;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.MockitoJUnitRunner;
import org.mockito.verification.VerificationMode;

import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.commons.search.index.IndexingService;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.manager.ActivityManager;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.core.utils.MentionUtils;
import org.exoplatform.social.metadata.MetadataFilter;
import org.exoplatform.social.metadata.MetadataService;
import org.exoplatform.social.metadata.model.MetadataItem;
import org.exoplatform.social.metadata.model.MetadataKey;
import org.exoplatform.social.metadata.model.MetadataObject;
import org.exoplatform.upload.UploadService;
import org.exoplatform.wiki.WikiException;
import org.exoplatform.wiki.jpa.search.WikiPageIndexingServiceConnector;
import org.exoplatform.wiki.model.DraftPage;
import org.exoplatform.wiki.model.Page;
import org.exoplatform.wiki.model.PageVersion;
import org.exoplatform.wiki.model.Wiki;
import org.exoplatform.wiki.service.NoteService;
import org.exoplatform.wiki.service.WikiService;

import io.meeds.content.news.exception.InvalidPublicationStateException;
import io.meeds.content.news.model.ArticleIdChange;
import io.meeds.content.news.model.ArticleRef;
import io.meeds.content.news.model.ArticleTarget;
import io.meeds.content.news.model.News;
import io.meeds.content.news.model.NewsDraftObject;
import io.meeds.content.news.model.NewsPageObject;
import io.meeds.content.news.model.NewsLatestDraftObject;
import io.meeds.content.news.model.filter.NewsFilter;
import io.meeds.content.news.plugin.NewsCategoryPlugin;
import io.meeds.content.news.plugin.NewsPageAttachmentPlugin;
import io.meeds.content.news.rest.model.NewsSearchResultEntity;
import io.meeds.content.news.search.NewsESSearchResult;
import io.meeds.content.news.search.NewsIndexingServiceConnector;
import io.meeds.content.news.search.NewsSearchConnector;
import io.meeds.content.news.utils.EntityBuilder;
import io.meeds.content.news.utils.NewsUtils;
import io.meeds.notes.model.NoteFeaturedImage;
import io.meeds.notes.model.NotePageProperties;
import io.meeds.social.category.model.CategoryObject;
import io.meeds.social.category.service.CategoryLinkService;
import io.meeds.social.report.service.ActivityReportService;
import io.meeds.social.search.model.SearchFieldMatch;
import io.meeds.social.search.model.SearchFieldMatches;
import io.meeds.social.search.model.SearchMatchRequest;
import io.meeds.social.search.model.SearchMatches;
import io.meeds.social.search.service.SearchMatchService;

@RunWith(MockitoJUnitRunner.Silent.class)
public class NewsServiceTest {

  @Mock
  private SpaceService                                 spaceService;

  @Mock
  private NoteService                                  noteService;

  @Mock
  private MetadataService                              metadataService;

  @Mock
  private FileService                                  fileService;

  @Mock
  private UploadService                                uploadService;

  @Mock
  private IndexingService                              indexingService;

  @Mock
  NewsTargetingService                                 newsTargetingService;

  @Mock
  IdentityManager                                      identityManager;

  @Mock
  ActivityManager                                      activityManager;

  @Mock
  WikiService                                          wikiService;

  @Mock
  private Identity                                     johnIdentity;

  @Mock
  private NewsSearchConnector                          newsSearchConnector;

  @Mock
  private UserACL                                      userAcl;

  @Mock
  private CategoryLinkService                          categoryLinkService;

  @Mock
  private ActivityReportService                        activityReportService;

  @Mock
  private SearchMatchService                           searchMatchService;

  @InjectMocks
  private NewsService                                  newsService;

  private static final MockedStatic<CommonsUtils>      COMMONS_UTILS      = mockStatic(CommonsUtils.class);

  private static final MockedStatic<PortalContainer>   PORTAL_CONTAINER   = mockStatic(PortalContainer.class);

  private static final MockedStatic<NewsUtils>         NEWS_UTILS         = mockStatic(NewsUtils.class);

  private static final MockedStatic<ConversationState> CONVERSATION_STATE = mockStatic(ConversationState.class);

  private static final MockedStatic<MentionUtils>      MENTION_UTILS      = mockStatic(MentionUtils.class);

  private static final MockedStatic<SpaceUtils>        SPACE_UTILS        = mockStatic(SpaceUtils.class);

  private static final String                          ACTIVITY_ID        = "55";

  private static final String                          LEGACY_ACTIVITY_ID = "54";

  private static final String                          KEPT_NOTE_DELETER  = "root";

  @Before
  public void setUp() {
    when(johnIdentity.getUserId()).thenReturn("john");
    ConversationState conversationState = mock(ConversationState.class);
    CONVERSATION_STATE.when(ConversationState::getCurrent).thenReturn(conversationState);
    CONVERSATION_STATE.when(() -> ConversationState.getCurrent().getIdentity()).thenReturn(johnIdentity);
    // updateNewsActivity() links categories on every update where a post/pin decision is
    // supplied (see updateNews()), regardless of newsUpdateType - so any such call reaches
    // CommonsUtils.getService(CategoryLinkService.class) and must find a stub here.
    COMMONS_UTILS.when(() -> CommonsUtils.getService(CategoryLinkService.class)).thenReturn(categoryLinkService);
    when(categoryLinkService.getLinkedIds(any(CategoryObject.class))).thenReturn(Collections.emptyList());
  }

  @AfterClass
  public static void afterRunBare() throws Exception { // NOSONAR
    COMMONS_UTILS.close();
    PORTAL_CONTAINER.close();
    NEWS_UTILS.close();
    CONVERSATION_STATE.close();
    MENTION_UTILS.close();
    SPACE_UTILS.close();
  }

  @Test
  public void testCreateDraftArticle() throws Exception {

    // Given
    News draftArticle = new News();
    draftArticle.setAuthor("john");
    draftArticle.setTitle("draft article for new page");
    draftArticle.setBody("draft body");
    draftArticle.setPublicationState("draft");

    Space space = mock(Space.class);
    when(spaceService.getSpaceById(draftArticle.getSpaceId())).thenReturn(space);
    when(spaceService.getSpaceByGroupId(anyString())).thenReturn(space);
    when(space.getGroupId()).thenReturn("/space/groupId");
    when(space.getId()).thenReturn("1");

    DraftPage draftPage = new DraftPage();
    draftPage.setContent(draftArticle.getBody());
    draftPage.setTitle(draftArticle.getTitle());
    draftPage.setId("1");
    draftPage.setAuthor("john");

    Identity identity = mock(Identity.class);
    when(identity.getUserId()).thenReturn("john");
    when(spaceService.getSpaceById(any())).thenReturn(space);
    when(spaceService.isSuperManager(anyString())).thenReturn(true);
    Wiki wiki = mock(Wiki.class);
    when(wikiService.getWikiByTypeAndOwner(anyString(), anyString())).thenReturn(wiki);
    org.exoplatform.wiki.model.Page rootPage = mock(org.exoplatform.wiki.model.Page.class);
    when(rootPage.getName()).thenReturn(NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME);

    // When
    News savedDraftArticle = newsService.createNews(draftArticle, identity);

    // Then
    assertNull(savedDraftArticle);

    // Given
    when(noteService.getNoteOfNoteBookByName("group",
                                             space.getGroupId(),
                                             NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME)).thenReturn(rootPage);
    when(noteService.createDraftForNewPage(any(DraftPage.class), anyLong(), anyLong())).thenReturn(draftPage);
    when(rootPage.getId()).thenReturn("1");
    org.exoplatform.social.core.identity.model.Identity identity1 =
                                                                  mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(identity1);
    when(identity1.getId()).thenReturn("1");
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(anyString(), any(Identity.class))).thenReturn(true);
    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);

    // When
    savedDraftArticle = newsService.createNews(draftArticle, identity);

    // Then
    assertNotNull(savedDraftArticle);
    verify(metadataService, times(1)).createMetadataItem(any(NewsDraftObject.class),
                                                         any(MetadataKey.class),
                                                         any(Map.class),
                                                         anyLong(),
                                                         anyBoolean());
    assertNotNull(savedDraftArticle.getId());
    assertEquals(draftPage.getId(), savedDraftArticle.getId());
    assertEquals(draftPage.getTitle(), savedDraftArticle.getTitle());
    assertEquals(draftPage.getContent(), savedDraftArticle.getBody());
    assertEquals(draftPage.getAuthor(), savedDraftArticle.getAuthor());
  }

  @Test
  public void testGetDraftArticleById() throws Exception {

    // Given
    DraftPage draftPage = new DraftPage();
    draftPage.setContent("draft body");
    draftPage.setTitle("draft article for new page");
    draftPage.setId("1");
    draftPage.setAuthor("john");
    draftPage.setOwner("john");
    draftPage.setWikiOwner("/space/groupId");

    Space space = mockSpace();
    // the author of a draft edits it: that is the right to view it
    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);

    when(noteService.getDraftNoteById(anyString(), anyString())).thenReturn(draftPage);
    MetadataItem metadataItem = mock(MetadataItem.class);
    List<MetadataItem> metadataItems = new ArrayList<>();
    metadataItems.add(metadataItem);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(metadataItems);
    Map<String, String> properties = new HashMap<>();
    when(metadataItem.getProperties()).thenReturn(properties);
    PORTAL_CONTAINER.when(PortalContainer::getCurrentPortalContainerName).thenReturn("portal");
    COMMONS_UTILS.when(CommonsUtils::getCurrentPortalOwner).thenReturn("dw");
    Identity identity = mock(Identity.class);
    when(identity.getUserId()).thenReturn("john");
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity(anyString())).thenReturn(identity);
    when(activityManager.getActivity(nullable(String.class))).thenReturn(null);
    when(newsTargetingService.getTargetsByNews(any(News.class))).thenReturn(null);
    NEWS_UTILS.when(() -> NewsUtils.buildDraftUrl(any())).thenReturn("url");
    MENTION_UTILS.when(() -> MentionUtils.substituteUsernames(anyString(), anyString())).thenReturn(draftPage.getContent());
    MENTION_UTILS.when(() -> MentionUtils.substituteRoleWithLocale(anyString(), any())).thenReturn(draftPage.getContent());

    // When
    News news = newsService.getNewsById("1", identity, false, NewsUtils.NewsObjectType.DRAFT.name().toLowerCase());

    // Then
    assertNotNull(news);
    assertEquals(draftPage.getId(), news.getId());
    assertEquals(draftPage.getAuthor(), news.getAuthor());
    assertEquals(draftPage.getContent(), news.getBody());
    assertEquals("draft", news.getPublicationState());
    assertEquals(space.getDisplayName(), news.getSpaceDisplayName());
    assertEquals(space.getAvatarUrl(), news.getSpaceAvatarUrl());
    assertEquals("url", news.getUrl());
  }

  /**
   * Unpublishing an article published to all users leaves its images and
   * attachments to its spaces only, as an article published to its space.
   */
  @Test
  public void testUnpublishAnArticlePublishedToAllGivesItsFilesToItsSpacesOnly() throws Exception {
    Space space = mockSpace();
    News article = new News();
    article.setId("1");
    article.setSpaceId(space.getId());
    article.setPublicationState("published");
    article.setLatestVersionId("5");
    article.setBody("body");
    article.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);
    NewsService service = spy(newsService);
    doReturn(article).when(service).getNewsArticleById("1");
    MetadataItem metadataItem = mock(MetadataItem.class);
    Map<String, String> properties = new HashMap<>(Map.of("published", "true", "audience", NewsUtils.ALL_NEWS_AUDIENCE));
    when(metadataItem.getProperties()).thenReturn(properties);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(metadataItem));
    org.exoplatform.social.core.identity.model.Identity publisher = mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(publisher.getId()).thenReturn("1");
    when(identityManager.getOrCreateUserIdentity("john")).thenReturn(publisher);
    when(noteService.getPageAvailableTranslationLanguages(1L, false)).thenReturn(List.of("fr"));
    PageVersion translation = mock(PageVersion.class);
    when(translation.getId()).thenReturn("7");
    when(translation.getContent()).thenReturn("corps");
    when(noteService.getPublishedVersionByPageIdAndLang(1L, "fr")).thenReturn(translation);
    NEWS_UTILS.clearInvocations();

    service.unpublishNews("1", "john", false);

    @SuppressWarnings("unchecked")
    ArgumentCaptor<Map<String, Object>> eventData = ArgumentCaptor.forClass(Map.class);
    NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.UPDATE_CONTENT_PERMISSIONS), any(), eventData.capture()),
                      times(2));
    Map<String, Object> original = eventData.getAllValues().get(0);
    assertEquals("5", original.get("entityId"));
    assertEquals("body", original.get("content"));
    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, original.get("audience"));
    assertEquals(List.of(space), original.get("spaces"));
    Map<String, Object> translated = eventData.getAllValues().get(1);
    assertEquals("7", translated.get("entityId"));
    assertEquals("corps", translated.get("content"));
    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, translated.get("audience"));
    assertEquals(List.of(space), translated.get("spaces"));
    assertEquals("false", properties.get("published"));
    assertFalse("an unpublished article stores no audience", properties.containsKey("audience"));
  }

  @Test
  public void testUnpublishAnArticleFromItsEditorGivesItsFilesToItsSpacesOnly() throws Exception {
    News news = mockUpdatableArticle();
    MetadataItem postedArticle = mock(MetadataItem.class);
    when(postedArticle.getProperties()).thenReturn(new HashMap<>(Map.of("activities", "1:38")));
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(postedArticle));
    news.setPublished(true);
    news.setCanPublish(true);
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(true);
    news.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);
    org.exoplatform.social.core.identity.model.Identity publisher = mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(publisher.getId()).thenReturn("1");
    when(publisher.getProfile()).thenReturn(mock(org.exoplatform.social.core.identity.model.Profile.class));
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(publisher);
    NewsService service = spy(newsService);
    doNothing().when(service).unpublishNews("1", "john", false);

    NEWS_UTILS.clearInvocations();

    service.updateNews(news, "john", null, false, ARTICLE.name().toLowerCase(), POSTING_AND_PUBLISHING.name());

    // the unpublish, which removes the stored audience, runs after the article update
    InOrder order = inOrder(metadataService, service);
    order.verify(metadataService).updateMetadataItem(eq(postedArticle), anyLong(), anyBoolean());
    order.verify(service).unpublishNews("1", "john", false);
    @SuppressWarnings("unchecked")
    ArgumentCaptor<Map<String, Object>> eventData = ArgumentCaptor.forClass(Map.class);
    NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.UPDATE_CONTENT_PERMISSIONS), any(), eventData.capture()));
    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, eventData.getValue().get("audience"));
  }

  @Test
  public void testNarrowAPublishedArticleToItsSpaceGivesItsTranslationsFilesToItsSpacesOnly() throws Exception {
    List<Map<String, Object>> events = updatePublishedArticleAudience(NewsUtils.ALL_NEWS_AUDIENCE, NewsUtils.SPACE_NEWS_AUDIENCE);

    Map<String, Object> translated = events.stream().filter(event -> "7".equals(event.get("entityId"))).findFirst().orElseThrow();
    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, translated.get("audience"));
    assertEquals("corps", translated.get("content"));
  }

  @Test
  public void testOpenAPublishedArticleToAllGivesItsTranslationsFilesToAll() throws Exception {
    List<Map<String, Object>> events = updatePublishedArticleAudience(NewsUtils.SPACE_NEWS_AUDIENCE, NewsUtils.ALL_NEWS_AUDIENCE);

    Map<String, Object> translated = events.stream().filter(event -> "7".equals(event.get("entityId"))).findFirst().orElseThrow();
    assertEquals(NewsUtils.ALL_NEWS_AUDIENCE, translated.get("audience"));
  }

  @Test
  public void testPublishAnArticleGivesItsTranslationsFilesItsAudience() throws Exception {
    Space space = mockSpace();
    News article = new News();
    article.setId("1");
    article.setSpaceId(space.getId());
    article.setPublicationState(POSTED);
    article.setLatestVersionId("5");
    article.setBody("body");
    NewsService service = spy(newsService);
    doReturn(article).when(service).getNewsArticleById("1");
    MetadataItem metadataItem = mock(MetadataItem.class);
    when(metadataItem.getProperties()).thenReturn(new HashMap<>());
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(metadataItem));
    Identity publisherIdentity = mock(Identity.class);
    when(publisherIdentity.getUserId()).thenReturn("john");
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity("john")).thenReturn(publisherIdentity);
    org.exoplatform.social.core.identity.model.Identity publisher = mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(publisher.getId()).thenReturn("1");
    when(identityManager.getOrCreateUserIdentity("john")).thenReturn(publisher);
    when(noteService.getPageAvailableTranslationLanguages(1L, false)).thenReturn(List.of("fr"));
    PageVersion translation = mock(PageVersion.class);
    when(translation.getId()).thenReturn("7");
    when(translation.getContent()).thenReturn("corps");
    when(noteService.getPublishedVersionByPageIdAndLang(1L, "fr")).thenReturn(translation);
    News toPublish = new News();
    toPublish.setId("1");
    toPublish.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);
    NEWS_UTILS.clearInvocations();

    service.publishNews(toPublish, "john");

    @SuppressWarnings("unchecked")
    ArgumentCaptor<Map<String, Object>> eventData = ArgumentCaptor.forClass(Map.class);
    NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.UPDATE_CONTENT_PERMISSIONS), any(), eventData.capture()),
                      times(2));
    Map<String, Object> translated = eventData.getAllValues().get(1);
    assertEquals("7", translated.get("entityId"));
    assertEquals("corps", translated.get("content"));
    assertEquals(NewsUtils.ALL_NEWS_AUDIENCE, translated.get("audience"));
  }

  @Test
  public void testUpdateAPublishedArticleWithItsAudienceLeavesItsTranslationsAsTheyAre() throws Exception {
    List<Map<String, Object>> events = updatePublishedArticleAudience(NewsUtils.ALL_NEWS_AUDIENCE, NewsUtils.ALL_NEWS_AUDIENCE);

    assertTrue(events.stream().noneMatch(event -> "7".equals(event.get("entityId"))));
  }

  @Test
  public void testPublishAnArticleFromItsEditorLeavesItsTranslationsToThePublication() throws Exception {
    List<Map<String, Object>> events = updatePublishedArticleAudience(null, NewsUtils.ALL_NEWS_AUDIENCE, false);

    // the publication gives the translations their access, once
    assertTrue(events.stream().noneMatch(event -> "7".equals(event.get("entityId"))));
  }

  @Test
  public void testEditAnUnpublishedArticleWithAnAudienceLeavesItsTranslationsAsTheyAre() throws Exception {
    List<Map<String, Object>> events = updatePublishedArticleAudience(NewsUtils.SPACE_NEWS_AUDIENCE,
                                                                      NewsUtils.ALL_NEWS_AUDIENCE,
                                                                      false,
                                                                      false);

    assertTrue(events.stream().noneMatch(event -> "7".equals(event.get("entityId"))));
  }

  @Test
  public void testPublishAnArticleTellsTheListenerWhoPublishesIt() throws Exception {
    Space space = mockSpace();
    News article = new News();
    article.setId("1");
    article.setAuthor("john");
    article.setSpaceId(space.getId());
    article.setPublicationState(POSTED);
    article.setLatestVersionId("5");
    article.setBody("body");
    NewsService service = spy(newsService);
    doReturn(article).when(service).getNewsArticleById("1");
    MetadataItem metadataItem = mock(MetadataItem.class);
    when(metadataItem.getProperties()).thenReturn(new HashMap<>());
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(metadataItem));
    Identity publisherIdentity = mock(Identity.class);
    when(publisherIdentity.getUserId()).thenReturn("mary");
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity("mary")).thenReturn(publisherIdentity);
    org.exoplatform.social.core.identity.model.Identity publisher = mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(publisher.getId()).thenReturn("1");
    when(identityManager.getOrCreateUserIdentity("mary")).thenReturn(publisher);
    mockPublishedFrenchTranslation();
    News toPublish = new News();
    toPublish.setId("1");
    toPublish.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);
    NEWS_UTILS.clearInvocations();

    service.publishNews(toPublish, "mary");

    List<Map<String, Object>> events = captureContentPermissionsEvents(times(2));
    assertEquals("5", events.get(0).get("entityId"));
    assertEquals("mary", events.get(0).get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
    assertEquals("7", events.get(1).get("entityId"));
    assertEquals("mary", events.get(1).get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
  }

  @Test
  public void testUnpublishAnArticleTellsTheListenerWhoUnpublishesIt() throws Exception {
    Space space = mockSpace();
    News article = new News();
    article.setId("1");
    article.setAuthor("john");
    article.setSpaceId(space.getId());
    article.setPublicationState("published");
    article.setLatestVersionId("5");
    article.setBody("body");
    article.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);
    NewsService service = spy(newsService);
    doReturn(article).when(service).getNewsArticleById("1");
    MetadataItem metadataItem = mock(MetadataItem.class);
    when(metadataItem.getProperties()).thenReturn(new HashMap<>(Map.of("published", "true")));
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(metadataItem));
    org.exoplatform.social.core.identity.model.Identity publisher = mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(publisher.getId()).thenReturn("1");
    when(identityManager.getOrCreateUserIdentity("mary")).thenReturn(publisher);
    mockPublishedFrenchTranslation();
    NEWS_UTILS.clearInvocations();

    service.unpublishNews("1", "mary", false);

    List<Map<String, Object>> events = captureContentPermissionsEvents(times(2));
    assertEquals("5", events.get(0).get("entityId"));
    assertEquals("mary", events.get(0).get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
    assertEquals("7", events.get(1).get("entityId"));
    assertEquals("mary", events.get(1).get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
  }

  @Test
  public void testShareAnArticleTellsTheListenerWhoSharesIt() throws Exception {
    List<Map<String, Object>> events = shareAnArticleAuthoredByJohnAs("mary");

    assertEquals(1, events.size());
    assertEquals("mary", events.get(0).get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
  }

  @Test
  public void testShareAnArticleWithoutASharerNameLeavesTheUserOutOfTheEvent() throws Exception {
    List<Map<String, Object>> events = shareAnArticleAuthoredByJohnAs("");

    assertEquals(1, events.size());
    assertFalse(events.get(0).containsKey(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
  }

  @Test
  public void testUpdateAnArticleTellsTheListenerWhoUpdatesIt() throws Exception {
    News news = mockUpdatableArticle();
    MetadataItem postedArticle = mock(MetadataItem.class);
    when(postedArticle.getProperties()).thenReturn(new HashMap<>(Map.of("activities", "1:38")));
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(postedArticle));
    news.setPublished(true);
    news.setCanPublish(true);
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(true);
    news.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);
    Identity updater = mock(Identity.class);
    when(updater.getUserId()).thenReturn("mary");
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity("mary")).thenReturn(updater);
    org.exoplatform.social.core.identity.model.Identity updaterSocialIdentity = mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(updaterSocialIdentity.getId()).thenReturn("1");
    when(updaterSocialIdentity.getProfile()).thenReturn(mock(org.exoplatform.social.core.identity.model.Profile.class));
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(updaterSocialIdentity);
    NewsService service = spy(newsService);
    doNothing().when(service).unpublishNews("1", "mary", false);
    NEWS_UTILS.clearInvocations();

    service.updateNews(news, "mary", null, false, ARTICLE.name().toLowerCase(), POSTING_AND_PUBLISHING.name());

    List<Map<String, Object>> events = captureContentPermissionsEvents(times(1));
    assertEquals("mary", events.get(0).get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
  }

  @Test
  public void testChangeTheAudienceOfAnArticleTellsTheListenerWhoChangesItForItsTranslations() throws Exception {
    News news = mockUpdatableArticle();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(true);
    news.setPublished(true);
    news.setCanPublish(true);
    news.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);
    News original = new News();
    original.setId("1");
    original.setSpaceId("1");
    original.setPublished(true);
    original.setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
    original.setOriginalBody("body");
    NewsService service = spy(newsService);
    doReturn(original).when(service).getNewsById(eq("1"), any(Identity.class), eq(false), anyString());
    doNothing().when(service).publishNews(any(News.class), anyString());
    org.exoplatform.social.core.identity.model.Identity updaterSocialIdentity = mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(updaterSocialIdentity.getId()).thenReturn("1");
    when(updaterSocialIdentity.getProfile()).thenReturn(mock(org.exoplatform.social.core.identity.model.Profile.class));
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(updaterSocialIdentity);
    mockPublishedFrenchTranslation();
    NEWS_UTILS.clearInvocations();

    service.updateNews(news, "mary", null, true, ARTICLE.name().toLowerCase(), POSTING_AND_PUBLISHING.name());

    List<Map<String, Object>> events = captureContentPermissionsEvents(atLeast(1));
    Map<String, Object> translated = events.stream().filter(event -> "7".equals(event.get("entityId"))).findFirst().orElseThrow();
    assertEquals("mary", translated.get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
  }

  @Test
  public void testUpdateDraftTellsTheListenerWhoUpdatesIt() throws Exception {
    News news = mockUpdatableArticle();
    DraftPage draftPage = new DraftPage();
    draftPage.setId("1");
    draftPage.setContent("body");
    when(noteService.getDraftNoteById(anyString(), anyString())).thenReturn(draftPage);
    when(noteService.updateDraftForNewPage(any(DraftPage.class), anyLong(), anyLong())).thenReturn(draftPage);
    News stored = new News();
    stored.setId("1");
    stored.setSpaceId("1");
    stored.setPublicationState(DRAFT);
    NewsService service = spy(newsService);
    doReturn(stored).when(service).getNewsById(eq("1"), any(), eq(false), eq("draft"));
    news.setPublicationState(DRAFT);
    NEWS_UTILS.clearInvocations();

    assertNotNull(service.updateNews(news, "mary", null, false, "draft", CONTENT_AND_TITLE.name()));

    List<Map<String, Object>> events = captureContentPermissionsEvents(times(1));
    assertEquals("WIKI_DRAFT_PAGES", events.get(0).get("entityType"));
    assertEquals("mary", events.get(0).get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
  }

  @Test
  public void testPostAScheduledArticleTellsTheListenerTheAuthorForItsFilesAndTheTranslatorForTheirs() throws Exception {
    News article = stagedPublishedArticle();
    NewsService service = spy(newsService);
    doReturn(article).when(service).getNewsArticleById("1");
    mockPublishedFrenchTranslation();
    NEWS_UTILS.clearInvocations();

    service.postNews(article, "john", null);

    List<Map<String, Object>> events = captureContentPermissionsEvents(times(2));
    assertEquals("5", events.get(0).get("entityId"));
    assertEquals("john", events.get(0).get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
    assertEquals("7", events.get(1).get("entityId"));
    assertEquals("translator", events.get(1).get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
  }

  @Test
  public void testPostAStagedArticleByAUserTellsTheListenerThatUserForAllItsFiles() throws Exception {
    News article = stagedPublishedArticle();
    NewsService service = spy(newsService);
    doReturn(article).when(service).getNewsArticleById("1");
    mockPublishedFrenchTranslation();
    NEWS_UTILS.clearInvocations();

    service.postNews(article, "mary");

    List<Map<String, Object>> events = captureContentPermissionsEvents(times(2));
    assertEquals("5", events.get(0).get("entityId"));
    assertEquals("mary", events.get(0).get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
    assertEquals("7", events.get(1).get("entityId"));
    assertEquals("mary", events.get(1).get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
  }

  @Test
  public void testUnscheduleAnArticleTellsTheListenerWhoUnschedulesItForAllItsFiles() throws Exception {
    News news = mockUpdatableArticle();
    News original = stagedPublishedArticle();
    NewsService service = spy(newsService);
    doReturn(original).when(service).getNewsArticleById("1");
    doReturn(true).when(service).canScheduleNews(anyString(), any(Identity.class), any(News.class));
    mockPublishedFrenchTranslation();
    Identity unscheduler = mock(Identity.class);
    when(unscheduler.getUserId()).thenReturn("mary");
    NEWS_UTILS.clearInvocations();

    service.scheduleNews(news, unscheduler, ARTICLE.name().toLowerCase());

    verify(service).postNews(original, "john", "mary");
    List<Map<String, Object>> events = captureContentPermissionsEvents(times(2));
    assertEquals("5", events.get(0).get("entityId"));
    assertEquals("mary", events.get(0).get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
    assertEquals("7", events.get(1).get("entityId"));
    assertEquals("mary", events.get(1).get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
  }

  @Test
  public void testUnpublishAScheduledArticleTellsTheListenerTheAuthorForItsFilesAndTheTranslatorForTheirs() throws Exception {
    Space space = mockSpace();
    News article = new News();
    article.setId("1");
    article.setAuthor("john");
    article.setSpaceId(space.getId());
    article.setPublicationState("published");
    article.setLatestVersionId("5");
    article.setBody("body");
    article.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);
    NewsService service = spy(newsService);
    doReturn(article).when(service).getNewsArticleById("1");
    MetadataItem metadataItem = mock(MetadataItem.class);
    when(metadataItem.getProperties()).thenReturn(new HashMap<>(Map.of("published", "true")));
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(metadataItem));
    org.exoplatform.social.core.identity.model.Identity author = mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(author.getId()).thenReturn("1");
    when(identityManager.getOrCreateUserIdentity("john")).thenReturn(author);
    mockPublishedFrenchTranslation();
    NEWS_UTILS.clearInvocations();

    service.unpublishNews("1", "john", true);

    List<Map<String, Object>> events = captureContentPermissionsEvents(times(2));
    assertEquals("5", events.get(0).get("entityId"));
    assertEquals("john", events.get(0).get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
    assertEquals("7", events.get(1).get("entityId"));
    assertEquals("translator", events.get(1).get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
  }

  @Test
  public void testCreateADraftForANewPageTellsTheListenerWhoCreatesIt() throws Exception {
    News draftArticle = new News();
    draftArticle.setAuthor("john");
    draftArticle.setTitle("draft article for new page");
    draftArticle.setBody("draft body");
    Space space = mockSpace();
    Wiki wiki = mock(Wiki.class);
    when(wikiService.getWikiByTypeAndOwner(anyString(), anyString())).thenReturn(wiki);
    org.exoplatform.wiki.model.Page rootPage = mock(org.exoplatform.wiki.model.Page.class);
    when(rootPage.getName()).thenReturn(NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME);
    when(rootPage.getId()).thenReturn("1");
    when(noteService.getNoteOfNoteBookByName("group",
                                             space.getGroupId(),
                                             NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME)).thenReturn(rootPage);
    DraftPage draftPage = new DraftPage();
    draftPage.setId("1");
    draftPage.setContent("draft body");
    when(noteService.createDraftForNewPage(any(DraftPage.class), anyLong(), anyLong())).thenReturn(draftPage);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(new org.exoplatform.social.core.identity.model.Identity("1"));
    NEWS_UTILS.clearInvocations();

    newsService.createDraftArticleForNewPage(draftArticle, space.getGroupId(), "mary", 1L);

    List<Map<String, Object>> events = captureContentPermissionsEvents(times(1));
    assertEquals("WIKI_DRAFT_PAGES", events.get(0).get("entityType"));
    assertEquals("mary", events.get(0).get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
  }

  @Test
  public void testCreateTheLatestDraftTellsTheListenerWhoCreatesIt() throws Exception {
    News draftArticle = new News();
    draftArticle.setAuthor("john");
    draftArticle.setSpaceId("1");
    draftArticle.setBody("draft body");
    draftArticle.setPublicationState(DRAFT);
    Space space = mockSpace();
    Page target = mock(Page.class);
    when(target.getId()).thenReturn("2");
    DraftPage draftPage = new DraftPage();
    draftPage.setId("3");
    draftPage.setContent("draft body");
    draftPage.setAuthor("john");
    when(noteService.createDraftForExistPage(any(DraftPage.class), any(Page.class), nullable(String.class), anyLong(), anyString()))
        .thenReturn(draftPage);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(new org.exoplatform.social.core.identity.model.Identity("1"));
    NEWS_UTILS.clearInvocations();

    newsService.createDraftForExistingPage(draftArticle, "mary", target, 1L, space);

    List<Map<String, Object>> events = captureContentPermissionsEvents(times(1));
    assertEquals("mary", events.get(0).get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
  }

  @Test
  public void testUpdateTheLatestDraftTellsTheListenerWhoUpdatesIt() throws Exception {
    News news = mockUpdatableArticle();
    NewsService service = mockLatestDraftSave(news, true, false);

    service.updateNews(news, "mary", false, false, LATEST_DRAFT.name().toLowerCase(), CONTENT_AND_TITLE.name());

    List<Map<String, Object>> events = captureContentPermissionsEvents(times(1));
    assertEquals("mary", events.get(0).get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
  }

  @Test
  public void testAddATranslationTellsTheListenerWhoAddsIt() throws Exception {
    News news = mockUpdatableArticle();
    mockUpdaterProfile();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(false);
    Identity versionCreator = mock(Identity.class);
    when(versionCreator.getUserId()).thenReturn("mary");
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity("mary")).thenReturn(versionCreator);
    PageVersion translation = mock(PageVersion.class);
    when(translation.getId()).thenReturn("7");
    when(translation.getContent()).thenReturn("corps");
    when(noteService.getPublishedVersionByPageIdAndLang(1L, "fr")).thenReturn(translation);
    News stored = new News();
    stored.setId("1");
    stored.setSpaceId("1");
    stored.setPublicationState(POSTED);
    stored.setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
    NewsService service = spy(newsService);
    doReturn(stored).when(service).getNewsById(eq("1"), any(), eq(false), eq(ARTICLE.name().toLowerCase()));
    doReturn(stored).when(service).getNewsArticleById("1");
    news.setLang("fr");
    news.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);
    NEWS_UTILS.clearInvocations();

    service.updateNews(news, "mary", null, false, ARTICLE.name().toLowerCase(), "CONTENT_AND_TITLE");

    List<Map<String, Object>> events = captureContentPermissionsEvents(times(1));
    assertEquals("mary", events.get(0).get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
  }

  private News stagedPublishedArticle() throws Exception {
    News article = mockUpdatableArticle();
    article.setAuthor("john");
    article.setPublicationState(NewsService.STAGED);
    article.setPublished(true);
    article.setLatestVersionId("5");
    article.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);
    return article;
  }

  private List<Map<String, Object>> shareAnArticleAuthoredByJohnAs(String sharerName) throws Exception {
    Space space = mockSpace();
    when(spaceService.isSuperManager(any(Space.class), eq(sharerName))).thenReturn(true);
    News article = new News();
    article.setId("1");
    article.setAuthor("john");
    article.setSpaceId(space.getId());
    article.setPublicationState(POSTED);
    article.setLatestVersionId("5");
    article.setBody("body");
    MetadataItem metadataItem = mock(MetadataItem.class);
    when(metadataItem.getProperties()).thenReturn(new HashMap<>());
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(metadataItem));
    org.exoplatform.social.core.identity.model.Identity sharer = mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(sharer.getId()).thenReturn("2");
    when(sharer.getRemoteId()).thenReturn(sharerName);
    NEWS_UTILS.clearInvocations();

    newsService.shareNews(article, space, sharer, "7");

    return captureContentPermissionsEvents(times(1));
  }

  private void mockPublishedFrenchTranslation() {
    when(noteService.getPageAvailableTranslationLanguages(1L, false)).thenReturn(List.of("fr"));
    PageVersion translation = mock(PageVersion.class);
    when(translation.getId()).thenReturn("7");
    when(translation.getContent()).thenReturn("corps");
    when(translation.getAuthor()).thenReturn("translator");
    when(noteService.getPublishedVersionByPageIdAndLang(1L, "fr")).thenReturn(translation);
  }

  private List<Map<String, Object>> captureContentPermissionsEvents(VerificationMode count) {
    @SuppressWarnings("unchecked")
    ArgumentCaptor<Map<String, Object>> eventData = ArgumentCaptor.forClass(Map.class);
    NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.UPDATE_CONTENT_PERMISSIONS), any(), eventData.capture()),
                      count);
    return eventData.getAllValues();
  }

  private List<Map<String, Object>> updatePublishedArticleAudience(String audience, String newAudience) throws Exception {
    return updatePublishedArticleAudience(audience, newAudience, true);
  }

  private List<Map<String, Object>> updatePublishedArticleAudience(String audience,
                                                                   String newAudience,
                                                                   boolean published) throws Exception {
    return updatePublishedArticleAudience(audience, newAudience, published, true);
  }

  private List<Map<String, Object>> updatePublishedArticleAudience(String audience,
                                                                   String newAudience,
                                                                   boolean published,
                                                                   boolean publish) throws Exception {
    News news = mockUpdatableArticle();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(true);
    news.setPublished(published);
    news.setCanPublish(true);
    news.setAudience(newAudience);
    News original = new News();
    original.setId("1");
    original.setSpaceId("1");
    original.setPublished(published);
    original.setAudience(audience);
    original.setOriginalBody("body");
    org.exoplatform.social.core.identity.model.Identity publisher = mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(publisher.getId()).thenReturn("1");
    when(publisher.getProfile()).thenReturn(mock(org.exoplatform.social.core.identity.model.Profile.class));
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(publisher);
    NewsService service = spy(newsService);
    doReturn(original).when(service).getNewsById(eq("1"), any(Identity.class), eq(false), anyString());
    doNothing().when(service).publishNews(any(News.class), anyString());
    when(noteService.getPageAvailableTranslationLanguages(1L, false)).thenReturn(List.of("fr"));
    PageVersion translation = mock(PageVersion.class);
    when(translation.getId()).thenReturn("7");
    when(translation.getContent()).thenReturn("corps");
    when(noteService.getPublishedVersionByPageIdAndLang(1L, "fr")).thenReturn(translation);
    NEWS_UTILS.clearInvocations();

    service.updateNews(news, "john", null, publish, ARTICLE.name().toLowerCase(), POSTING_AND_PUBLISHING.name());

    @SuppressWarnings("unchecked")
    ArgumentCaptor<Map<String, Object>> eventData = ArgumentCaptor.forClass(Map.class);
    NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.UPDATE_CONTENT_PERMISSIONS), any(), eventData.capture()),
                      atLeast(0));
    return eventData.getAllValues();
  }

  @Test
  public void testUpdateDraftArticle() throws Exception {

    // Given
    DraftPage draftPage = new DraftPage();
    draftPage.setContent("draft body");
    draftPage.setTitle("draft article for new page");
    draftPage.setId("1");
    draftPage.setAuthor("john");
    draftPage.setWikiOwner("/space/groupId");

    Space space = mockSpace();

    when(noteService.getDraftNoteById(anyString(), anyString())).thenReturn(draftPage);
    MetadataItem metadataItem = mock(MetadataItem.class);
    List<MetadataItem> metadataItems = new ArrayList<>();
    metadataItems.add(metadataItem);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(metadataItems);
    Map<String, String> properties = new HashMap<>();
    when(metadataItem.getProperties()).thenReturn(properties);
    PORTAL_CONTAINER.when(() -> PortalContainer.getCurrentPortalContainerName()).thenReturn("portal");
    COMMONS_UTILS.when(() -> CommonsUtils.getCurrentPortalOwner()).thenReturn("dw");
    Identity identity = mock(Identity.class);
    when(identity.getUserId()).thenReturn("john");
    when(activityManager.getActivity(nullable(String.class))).thenReturn(null);
    when(newsTargetingService.getTargetsByNews(any(News.class))).thenReturn(null);
    org.exoplatform.wiki.model.Page rootPage = mock(org.exoplatform.wiki.model.Page.class);
    when(rootPage.getName()).thenReturn(NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME);
    when(noteService.getDraftNoteById(anyString(), anyString())).thenReturn(draftPage);
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity(anyString())).thenReturn(identity);
    News news = new News();
    news.setAuthor("john");
    news.setTitle("new draft title");
    news.setBody("draft body");
    news.setId("1");
    news.setPublicationState("draft");
    news.setSpaceId(space.getId());

    DraftPage expecteddraftPage = new DraftPage();
    expecteddraftPage.setTitle(news.getTitle());
    expecteddraftPage.setAuthor(news.getAuthor());
    expecteddraftPage.setContent(news.getBody());
    expecteddraftPage.setId(news.getId());
    expecteddraftPage.setWikiOwner("/space/groupId");

    // When, Then
    assertThrows(IllegalAccessException.class,
                 () -> newsService.updateNews(news,
                                              "john",
                                              false,
                                              false,
                                              NewsUtils.NewsObjectType.DRAFT.name().toLowerCase(),
                                              CONTENT_AND_TITLE.name()));

    // Given
    when(spaceService.isSuperManager(any(Space.class), anyString())).thenReturn(true);
    org.exoplatform.social.core.identity.model.Identity identity1 =
                                                                  mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(identity1);
    when(identity1.getId()).thenReturn("1");
    when(noteService.updateDraftForNewPage(any(DraftPage.class), anyLong(), anyLong())).thenReturn(expecteddraftPage);

    // When
    newsService.updateNews(news,
                           "john",
                           false,
                           false,
                           NewsUtils.NewsObjectType.DRAFT.name().toLowerCase(),
                           CONTENT_AND_TITLE.name());

    // Then
    verify(noteService, times(1)).updateDraftForNewPage(eq(expecteddraftPage), anyLong(), anyLong());
  }

  @Test
  public void testDeleteDraftArticle() throws Exception {

    // Given
    DraftPage draftPage = new DraftPage();
    draftPage.setContent("draft body");
    draftPage.setTitle("draft article for new page");
    draftPage.setId("1");
    draftPage.setAuthor("john");
    draftPage.setWikiOwner("/space/groupId");

    mockSpace();

    when(noteService.getDraftNoteById(anyString(), anyString())).thenReturn(draftPage);
    MetadataItem metadataItem = mock(MetadataItem.class);
    List<MetadataItem> metadataItems = new ArrayList<>();
    metadataItems.add(metadataItem);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(metadataItems);
    Map<String, String> properties = new HashMap<>();
    when(metadataItem.getProperties()).thenReturn(properties);
    PORTAL_CONTAINER.when(() -> PortalContainer.getCurrentPortalContainerName()).thenReturn("portal");
    COMMONS_UTILS.when(() -> CommonsUtils.getCurrentPortalOwner()).thenReturn("dw");
    Identity identity = mock(Identity.class);
    when(identity.getUserId()).thenReturn("john");
    when(activityManager.getActivity(nullable(String.class))).thenReturn(null);
    when(newsTargetingService.getTargetsByNews(any(News.class))).thenReturn(null);
    org.exoplatform.wiki.model.Page rootPage = mock(org.exoplatform.wiki.model.Page.class);
    when(rootPage.getName()).thenReturn(NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME);
    when(noteService.getDraftNoteById(anyString(), anyString())).thenReturn(draftPage);
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity(anyString())).thenReturn(identity);

    //
    assertThrows(IllegalAccessException.class,
                 () -> newsService.deleteNews(draftPage.getId(), identity, NewsUtils.NewsObjectType.DRAFT.name().toLowerCase()));

    // When
    when(spaceService.isSuperManager(any(Space.class), anyString())).thenReturn(true);

    newsService.deleteNews(draftPage.getId(), identity, NewsUtils.NewsObjectType.DRAFT.name().toLowerCase());

    // Then
    verify(noteService, times(1)).removeDraftById(draftPage.getId());
    verify(metadataService, times(1)).deleteMetadataItem(any(Long.class), anyBoolean());

    // delete draft for existing page case
    Page existingPage = mock(Page.class);
    when(existingPage.getId()).thenReturn("1");
    when(noteService.getNoteById(anyString())).thenReturn(existingPage);
    when(noteService.getLatestDraftPageByUserAndTargetPageAndLang(anyLong(), anyString(), any())).thenReturn(draftPage);
    PageVersion pageVersion = mock(PageVersion.class);
    when(noteService.getPublishedVersionByPageIdAndLang(1L, null)).thenReturn(pageVersion);
    // When
    newsService.deleteNews(draftPage.getId(), identity, LATEST_DRAFT.name().toLowerCase());

    // Then
    verify(noteService, atLeast(1)).removeDraftById(draftPage.getId());
    verify(metadataService, atLeast(1)).deleteMetadataItem(any(Long.class), anyBoolean());
  }

  @Test
  public void testGetPublishedArticles() throws Exception {
    NewsFilter newsFilter = new NewsFilter();
    newsFilter.setPublishedNews(true);
    Map<String, String> properties = new HashMap<>();
    properties.put(PUBLISHED, "true");
    MetadataItem metadataItem = mock(MetadataItem.class);
    List<MetadataItem> metadataItems = List.of(metadataItem);
    when(metadataItem.getObjectId()).thenReturn("1");
    when(metadataItem.getProperties()).thenReturn(properties);

    mockBuildArticle(metadataItems);

    List<News> newsList = newsService.getNews(newsFilter, johnIdentity);
    assertNotNull(newsList);
    assertEquals(newsList.size(), 1);
  }

  @Test
  public void testGetPostedArticles() throws Exception {
    NewsFilter newsFilter = new NewsFilter();
    newsFilter.setSpaces(List.of("1"));
    Map<String, String> properties = new HashMap<>();
    properties.put(NEWS_PUBLICATION_STATE, POSTED);
    MetadataItem metadataItem = mock(MetadataItem.class);
    List<MetadataItem> metadataItems = List.of(metadataItem);
    when(metadataItem.getObjectId()).thenReturn("1");
    when(metadataItem.getProperties()).thenReturn(properties);

    mockBuildArticle(metadataItems);
    when(spaceService.canViewSpace(any(Space.class), eq("john"))).thenReturn(true);

    List<News> newsList = newsService.getNews(newsFilter, johnIdentity);
    assertNotNull(newsList);
    assertEquals(newsList.size(), 1);

    ArgumentCaptor<MetadataFilter> filterCaptor = ArgumentCaptor.forClass(MetadataFilter.class);
    verify(metadataService).getMetadataItemsByFilter(filterCaptor.capture(), anyLong(), anyLong());
    MetadataFilter capturedFilter = filterCaptor.getValue();
    assertFalse(capturedFilter.getMetadataProperties().containsKey(NEWS_ACTIVITY_POSTED));
    assertFalse(capturedFilter.getCombinedMetadataProperties().containsKey(NEWS_ACTIVITY_POSTED));
  }

  @Test
  public void testGetPostedArticlesOnlyBuildsFilteredNewsIds() throws Exception {
    NewsFilter newsFilter = new NewsFilter();
    newsFilter.setNewsIds(Set.of("1"));
    MetadataItem matchingItem = mock(MetadataItem.class);
    when(matchingItem.getObjectId()).thenReturn("1");
    when(matchingItem.getProperties()).thenReturn(Map.of(NEWS_PUBLICATION_STATE, POSTED));
    MetadataItem excludedItem = mock(MetadataItem.class);
    when(excludedItem.getObjectId()).thenReturn("2");

    mockBuildArticle(List.of(matchingItem, excludedItem));

    List<News> newsList = newsService.getNews(newsFilter, johnIdentity);
    assertNotNull(newsList);
    assertEquals(1, newsList.size());
    verify(noteService, never()).getNoteById("2");
  }

  @Test
  public void testGetMyPostedArticles() throws Exception {
    NewsFilter newsFilter = new NewsFilter();
    newsFilter.setSpaces(List.of("1"));
    newsFilter.setAuthor("john");
    Map<String, String> properties = new HashMap<>();
    properties.put(NEWS_PUBLICATION_STATE, POSTED);
    MetadataItem metadataItem = mock(MetadataItem.class);
    List<MetadataItem> metadataItems = List.of(metadataItem);
    when(metadataItem.getObjectId()).thenReturn("1");
    when(metadataItem.getProperties()).thenReturn(properties);

    org.exoplatform.social.core.identity.model.Identity identity =
                                                                 mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(identity.getId()).thenReturn("1");
    when(identityManager.getOrCreateUserIdentity(newsFilter.getAuthor())).thenReturn(identity);
    mockBuildArticle(metadataItems);
    when(spaceService.canViewSpace(any(Space.class), eq("john"))).thenReturn(true);

    List<News> newsList = newsService.getNews(newsFilter, johnIdentity);
    assertNotNull(newsList);
    assertEquals(newsList.size(), 1);

    ArgumentCaptor<MetadataFilter> filterCaptor = ArgumentCaptor.forClass(MetadataFilter.class);
    verify(metadataService).getMetadataItemsByFilter(filterCaptor.capture(), anyLong(), anyLong());
    MetadataFilter capturedFilter = filterCaptor.getValue();
    assertFalse(capturedFilter.getMetadataProperties().containsKey(NEWS_ACTIVITY_POSTED));
    assertFalse(capturedFilter.getCombinedMetadataProperties().containsKey(NEWS_ACTIVITY_POSTED));
  }

  @Test
  public void testGetDraftArticles() throws Exception {

    // Given
    DraftPage draftPage = new DraftPage();
    draftPage.setContent("draft body");
    draftPage.setTitle("draft article for new page");
    draftPage.setId("1");
    draftPage.setOwner("john");
    draftPage.setWikiOwner("/space/groupId");

    when(noteService.getDraftNoteById(anyString(), anyString())).thenReturn(draftPage);

    Map<String, String> properties = new HashMap<>();
    MetadataItem metadataItem = mock(MetadataItem.class);
    List<MetadataItem> metadataItems = Arrays.asList(metadataItem);
    when(metadataItem.getObjectId()).thenReturn("1");
    when(metadataItem.getProperties()).thenReturn(properties);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(metadataItems);
    Identity identity = mock(Identity.class);
    when(identity.getUserId()).thenReturn("john");
    Space space1 = mockSpace();
    List<Space> myFilteredSpaces = Arrays.asList(space1);
    NEWS_UTILS.when(() -> NewsUtils.getMyFilteredSpacesIds(identity, new ArrayList<>())).thenReturn(myFilteredSpaces);
    when(metadataService.getMetadataItemsByFilter(any(), anyLong(), anyLong())).thenReturn(metadataItems);
    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity(anyString())).thenReturn(identity);

    // When
    NewsFilter newsFilter = new NewsFilter();
    newsFilter.setDraftNews(true);
    newsFilter.setOffset(0);
    newsFilter.setLimit(10);
    List<News> newsList = newsService.getNews(newsFilter, identity);

    // Then
    assertNotNull(newsList);
    assertEquals(newsList.size(), 1);
  }

  @Test
  public void testGetDraftArticlesWithOrphanedMetadata() throws Exception {

    // Given
    DraftPage draftPage1 = new DraftPage();
    draftPage1.setContent("draft body 1");
    draftPage1.setTitle("draft article 1");
    draftPage1.setId("1");
    draftPage1.setOwner("john");
    draftPage1.setWikiOwner("/space/groupId");

    DraftPage draftPage2 = new DraftPage();
    draftPage2.setContent("draft body 2");
    draftPage2.setTitle("draft article 2");
    draftPage2.setId("2");
    draftPage2.setOwner("john");
    draftPage2.setWikiOwner("/space/groupId");

    when(noteService.getDraftNoteById(eq("1"), anyString())).thenReturn(draftPage1);
    when(noteService.getDraftNoteById(eq("2"), anyString())).thenReturn(draftPage2);
    // "orphan" simulates a metadata row whose underlying draft note was deleted
    // without cleaning up its metadata item
    when(noteService.getDraftNoteById(eq("orphan"), anyString())).thenReturn(null);

    Map<String, String> properties = new HashMap<>();
    MetadataItem orphanMetadataItem = mock(MetadataItem.class);
    when(orphanMetadataItem.getObjectId()).thenReturn("orphan");
    when(orphanMetadataItem.getProperties()).thenReturn(properties);
    MetadataItem metadataItem1 = mock(MetadataItem.class);
    when(metadataItem1.getObjectId()).thenReturn("1");
    when(metadataItem1.getProperties()).thenReturn(properties);
    MetadataItem metadataItem2 = mock(MetadataItem.class);
    when(metadataItem2.getObjectId()).thenReturn("2");
    when(metadataItem2.getProperties()).thenReturn(properties);

    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(metadataItem1));
    Identity identity = mock(Identity.class);
    when(identity.getUserId()).thenReturn("john");
    Space space1 = mockSpace();
    List<Space> myFilteredSpaces = Arrays.asList(space1);
    NEWS_UTILS.when(() -> NewsUtils.getMyFilteredSpacesIds(identity, new ArrayList<>())).thenReturn(myFilteredSpaces);
    // First page (offset=0, limit=2) returns the orphan alongside one real draft,
    // so only 1 real draft is resolved out of a full page of 2 metadata rows.
    when(metadataService.getMetadataItemsByFilter(any(), eq(0L), eq(2L)))
                                                                          .thenReturn(List.of(orphanMetadataItem, metadataItem1));
    // Second page (offset=2, limit=2) returns the remaining real draft.
    when(metadataService.getMetadataItemsByFilter(any(), eq(2L), eq(2L))).thenReturn(List.of(metadataItem2));
    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity(anyString())).thenReturn(identity);

    // When
    NewsFilter newsFilter = new NewsFilter();
    newsFilter.setDraftNews(true);
    newsFilter.setOffset(0);
    newsFilter.setLimit(2);
    List<News> newsList = newsService.getNews(newsFilter, identity);

    // Then
    assertNotNull(newsList);
    assertEquals(newsList.size(), 2);
  }

  @Test
  public void testPostNews() throws Exception {

    // Given
    News newsArticle = new News();
    newsArticle.setAuthor("john");
    newsArticle.setTitle("news article for new page");
    newsArticle.setBody("news body");
    newsArticle.setPublicationState(POSTED);
    newsArticle.setId("1");
    newsArticle.setActivities("1:2;3:4");

    Identity identity = mockIdentity();

    Space space = mockSpace();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(anyString(), any(Identity.class))).thenReturn(true);
    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);

    Wiki wiki = mock(Wiki.class);
    when(wikiService.getWikiByTypeAndOwner(anyString(), anyString())).thenReturn(wiki);
    org.exoplatform.wiki.model.Page rootPage = mock(org.exoplatform.wiki.model.Page.class);
    when(rootPage.getName()).thenReturn(NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME);
    when(rootPage.getId()).thenReturn("1");
    when(noteService.getNoteOfNoteBookByName("group",
                                             space.getGroupId(),
                                             NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME)).thenReturn(rootPage);

    Page newsArticlePage = new Page();
    newsArticlePage.setTitle(newsArticle.getTitle());
    newsArticlePage.setContent(newsArticle.getBody());
    newsArticlePage.setParentPageId(rootPage.getId());
    newsArticlePage.setAuthor(newsArticle.getAuthor());
    newsArticlePage.setProperties(new NotePageProperties(Long.parseLong(newsArticle.getId()), null, null, false, false, true));
    newsArticlePage.setLang(null);
    newsArticlePage.setAttachmentObjectType(NewsPageAttachmentPlugin.OBJECT_TYPE);

    Page createdPage = mock(Page.class);
    when(createdPage.getId()).thenReturn("1");
    when(noteService.createNote(wiki, rootPage.getName(), newsArticlePage, identity, false)).thenReturn(createdPage);
    PageVersion pageVersion = mock(PageVersion.class);
    when(noteService.getPublishedVersionByPageIdAndLang(1L, null)).thenReturn(pageVersion);
    when(pageVersion.getAuthor()).thenReturn("john");
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(new org.exoplatform.social.core.identity.model.Identity("1"));

    // When
    newsService.createNews(newsArticle, identity);

    // Then
    verify(noteService, times(1)).createNote(wiki, rootPage.getName(), newsArticlePage, identity, false);
    verify(noteService, times(1)).getPublishedVersionByPageIdAndLang(1L, null);
    verify(metadataService, atLeast(1)).createMetadataItem(any(MetadataObject.class),
                                                           any(MetadataKey.class),
                                                           anyMap(),
                                                           anyLong(),
                                                           anyBoolean());
    // A brand-new (non-referred) article page must be unindexed from the
    // notes index right away, not only on its first later update - otherwise
    // it shows up twice in the merged Content List until then.
    verify(indexingService, times(1)).unindex(eq(WikiPageIndexingServiceConnector.TYPE), eq("1"));
    Page note = new Page();
    note.setId("1");
    note.setTitle(newsArticle.getTitle());
    note.setContent(newsArticle.getBody());
    note.setParentPageId(rootPage.getId());
    note.setAuthor(newsArticle.getAuthor());
    when(noteService.getNoteById(anyString())).thenReturn(note);
    clearInvocations(noteService, metadataService);
    newsService.createNews(newsArticle, identity);
    verify(noteService, times(0)).createNote(wiki, rootPage.getName(), newsArticlePage, identity, false);
    verify(noteService, times(1)).getPublishedVersionByPageIdAndLang(1L, null);
    verify(metadataService, atLeast(1)).createMetadataItem(any(MetadataObject.class),
                                                           any(MetadataKey.class),
                                                           anyMap(),
                                                           anyLong(),
                                                           anyBoolean());

    clearInvocations(activityManager);
    newsArticlePage.setAuthor(null);
    newsService.createNews(newsArticle, identity);
    verify(activityManager, times(1)).saveActivityNoReturn(any(), any());
  }

  @Test
  public void testPostNewsWithPropertiesAndWithoutIdStillCreatesThePage() throws Exception {
    News newsArticle = new News();
    newsArticle.setAuthor("john");
    newsArticle.setTitle("news article with properties");
    newsArticle.setBody("news body");
    newsArticle.setSpaceId("1");
    newsArticle.setPublicationState(POSTED);
    newsArticle.setProperties(new NotePageProperties());
    Identity identity = mockIdentity();
    Space space = mockSpace();
    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);
    Wiki wiki = mock(Wiki.class);
    when(wikiService.getWikiByTypeAndOwner(anyString(), anyString())).thenReturn(wiki);
    org.exoplatform.wiki.model.Page rootPage = mock(org.exoplatform.wiki.model.Page.class);
    when(rootPage.getName()).thenReturn(NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME);
    when(rootPage.getId()).thenReturn("1");
    when(noteService.getNoteOfNoteBookByName("group",
                                             space.getGroupId(),
                                             NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME)).thenReturn(rootPage);

    newsService.createNews(newsArticle, identity);

    verify(noteService, times(1)).createNote(eq(wiki), eq(NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME), any(Page.class), any(), eq(false));
  }

  @Test
  public void testPostNewsWithoutDraftIdIsRefusedBeforeAnythingIsCreated() throws Exception {
    News newsArticle = new News();
    newsArticle.setAuthor("john");
    newsArticle.setTitle("news article without draft");
    newsArticle.setBody("news body");
    newsArticle.setSpaceId("1");
    newsArticle.setPublicationState(POSTED);
    Identity identity = mockIdentity();
    mockSpace();
    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);

    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> newsService.createNews(newsArticle, identity));
    assertEquals("news.create.missingDraftId", exception.getMessage());

    verify(noteService, never()).createNote(any(), anyString(), any(Page.class), any(), anyBoolean());
    verify(wikiService, never()).createWiki(anyString(), anyString());
  }

  @Test
  public void testPostNewsWithANonNumericDraftIdIsRefusedBeforeAnythingIsCreated() throws Exception {
    News newsArticle = new News();
    newsArticle.setAuthor("john");
    newsArticle.setTitle("news article with a wrong draft id");
    newsArticle.setBody("news body");
    newsArticle.setSpaceId("1");
    newsArticle.setId("abc");
    newsArticle.setPublicationState(POSTED);
    Identity identity = mockIdentity();
    mockSpace();
    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);

    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> newsService.createNews(newsArticle, identity));
    assertEquals("news.create.missingDraftId", exception.getMessage());

    verify(noteService, never()).createNote(any(), anyString(), any(Page.class), any(), anyBoolean());
    verify(wikiService, never()).createWiki(anyString(), anyString());
  }

  @Test
  public void testPostNewsWithADraftIdBeyondALongIsRefusedBeforeAnythingIsCreated() throws Exception {
    News newsArticle = new News();
    newsArticle.setAuthor("john");
    newsArticle.setTitle("news article with a draft id too large");
    newsArticle.setBody("news body");
    newsArticle.setSpaceId("1");
    newsArticle.setId("99999999999999999999");
    newsArticle.setPublicationState(POSTED);
    Identity identity = mockIdentity();
    mockSpace();
    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);

    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> newsService.createNews(newsArticle, identity));
    assertEquals("news.create.missingDraftId", exception.getMessage());

    verify(noteService, never()).createNote(any(), anyString(), any(Page.class), any(), anyBoolean());
    verify(wikiService, never()).createWiki(anyString(), anyString());
  }

  @Test
  public void testCreateNewsWithoutPublicationStateIsRefusedBeforeAnythingIsCreated() throws Exception {
    News newsArticle = new News();
    newsArticle.setAuthor("john");
    newsArticle.setTitle("news article without state");
    newsArticle.setBody("news body");
    newsArticle.setSpaceId("1");
    Identity identity = mockIdentity();
    mockSpace();
    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);

    // a blank state is refused with its own code, never as an unknown state
    for (String state : new String[] { null, "" }) {
      newsArticle.setPublicationState(state);
      IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                        () -> newsService.createNews(newsArticle, identity));
      assertEquals("news.create.missingPublicationState", exception.getMessage());
    }

    verify(noteService, never()).createNote(any(), nullable(String.class), nullable(Page.class), any(), anyBoolean());
    verify(noteService, never()).createDraftForNewPage(nullable(DraftPage.class), anyLong(), anyLong());
    verify(metadataService, never()).createMetadataItem(nullable(MetadataObject.class),
                                                        nullable(MetadataKey.class),
                                                        nullable(Map.class),
                                                        anyLong(),
                                                        anyBoolean());
    verify(wikiService, never()).createWiki(nullable(String.class), nullable(String.class));
  }

  /**
   * An update of a draft that leaves the publication state out (absent) writes
   * a draft, so the permissions of the draft are updated as those of a draft
   */
  @Test
  public void testUpdateDraftWithoutPublicationStateIsADraft() throws Exception {
    News news = mockUpdatableArticle();
    DraftPage draftPage = new DraftPage();
    draftPage.setId("1");
    draftPage.setContent("body");
    when(noteService.getDraftNoteById(anyString(), anyString())).thenReturn(draftPage);
    when(noteService.updateDraftForNewPage(any(DraftPage.class), anyLong(), anyLong())).thenReturn(draftPage);
    News stored = new News();
    stored.setId("1");
    stored.setSpaceId("1");
    stored.setPublicationState(DRAFT);
    NewsService service = spy(newsService);
    doReturn(stored).when(service).getNewsById(eq("1"), any(), eq(false), eq("draft"));

    news.setPublicationState(null);
    NEWS_UTILS.clearInvocations();

    assertNotNull(service.updateNews(news, "john", null, false, "draft", CONTENT_AND_TITLE.name()));

    assertEquals(DRAFT, news.getPublicationState());
    NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.UPDATE_CONTENT_PERMISSIONS),
                                                     any(),
                                                     argThat((Object data) -> data instanceof Map<?, ?> event
                                                         && "WIKI_DRAFT_PAGES".equals(event.get("entityType"))
                                                         && "1".equals(event.get("entityId")))));
  }

  /**
   * A blank publication state, the one the composer's autosave sends, keeps
   * its own path: it is not replaced by the stored state.
   */
  @Test
  public void testUpdateDraftWithBlankPublicationStateKeepsItsOwnPath() throws Exception {
    News news = mockUpdatableArticle();
    DraftPage draftPage = new DraftPage();
    draftPage.setId("1");
    draftPage.setContent("body");
    when(noteService.getDraftNoteById(anyString(), anyString())).thenReturn(draftPage);
    when(noteService.updateDraftForNewPage(any(DraftPage.class), anyLong(), anyLong())).thenReturn(draftPage);
    News stored = new News();
    stored.setId("1");
    stored.setSpaceId("1");
    stored.setPublicationState(DRAFT);
    NewsService service = spy(newsService);
    doReturn(stored).when(service).getNewsById(eq("1"), any(), eq(false), eq("draft"));
    news.setPublicationState("");
    NEWS_UTILS.clearInvocations();

    assertNotNull(service.updateNews(news, "john", null, false, "draft", CONTENT_AND_TITLE.name()));

    assertEquals("", news.getPublicationState());
    NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.UPDATE_CONTENT_PERMISSIONS), any(), any()));
  }

  /**
   * An update of the latest draft that leaves the publication state out writes
   * a draft: the state is not the one of the article it is a draft of, which
   * is what the latest draft lookup returns when the user has no draft yet.
   */
  @Test
  public void testUpdateLatestDraftWithoutPublicationStateIsADraftWhateverTheArticleHolds() throws Exception {
    News news = mockUpdatableArticle();
    News stored = new News();
    stored.setId("1");
    stored.setSpaceId("1");
    stored.setPublicationState(POSTED);
    NewsService service = spy(newsService);
    doReturn(stored).when(service).getNewsById(eq("1"), any(), eq(false), eq("latest_draft"));
    news.setPublicationState(null);

    service.updateNews(news, "john", null, false, LATEST_DRAFT.name().toLowerCase(), CONTENT_AND_TITLE.name());

    assertEquals(DRAFT, news.getPublicationState());
  }

  /**
   * An article stored with no publication state keeps none when an update
   * leaves the state out: the update completes and stores no state, so
   * canViewNews reads the article as it did before the update.
   */
  @Test
  public void testUpdateArticleWithoutPublicationStateAndWithoutStoredOneStoresNoState() throws Exception {
    News news = mockUpdatableArticle();
    Map<String, String> storedProperties = new HashMap<>();
    MetadataItem metadataItem = mock(MetadataItem.class);
    when(metadataItem.getProperties()).thenReturn(storedProperties);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(metadataItem));
    News stored = new News();
    stored.setId("1");
    stored.setSpaceId("1");
    NewsService service = spy(newsService);
    doReturn(stored).when(service).getNewsById(eq("1"), any(), eq(false), eq("article"));
    news.setPublicationState(null);

    assertNotNull(service.updateNews(news, "john", null, false, ARTICLE.name().toLowerCase(), CONTENT_AND_TITLE.name()));

    assertEquals("", news.getPublicationState());
    assertFalse(storedProperties.containsKey(NEWS_PUBLICATION_STATE));
  }

  @Test
  public void testCreateDraftArticleForExistingPage() throws Exception {
    // Given
    Page existingPage = mock(Page.class);
    when(noteService.getNoteById(anyString())).thenReturn(existingPage);
    when(existingPage.getId()).thenReturn("1");
    when(existingPage.getWikiOwner()).thenReturn("/space/groupId");
    when(existingPage.getWikiType()).thenReturn(PortalConfig.GROUP_TYPE);

    MetadataItem metadataItem = mock(MetadataItem.class);
    List<MetadataItem> metadataItems = new ArrayList<>();
    metadataItems.add(metadataItem);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(metadataItems);
    Map<String, String> properties = new HashMap<>();
    when(metadataItem.getProperties()).thenReturn(properties);

    PageVersion pageVersion = mock(PageVersion.class);
    when(noteService.getPublishedVersionByPageIdAndLang(1L, null)).thenReturn(pageVersion);

    when(existingPage.getAuthor()).thenReturn("john");
    when(pageVersion.getTitle()).thenReturn("title");
    when(pageVersion.getContent()).thenReturn("content");
    when(pageVersion.getUpdatedDate()).thenReturn(new Date());
    when(pageVersion.getAuthorFullName()).thenReturn("full name");

    mockSpace();
    mockIdentity();

    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(anyString(), any(Identity.class))).thenReturn(false);
    NEWS_UTILS.when(() -> NewsUtils.processMentions(anyString(), any())).thenReturn(new HashSet<>());

    when(activityManager.getActivity(nullable(String.class))).thenReturn(null);
    when(newsTargetingService.getTargetsByNews(any(News.class))).thenReturn(null);

    when(noteService.getLatestDraftPageByUserAndTargetPageAndLang(anyLong(), anyString(), anyString())).thenReturn(null);

    News news = new News();
    news.setAuthor("john");
    news.setTitle("new draft title");
    news.setBody("draft body");
    news.setId("1");
    news.setPublicationState("draft");
    news.setSpaceId("1");
    news.setOriginalBody("body");

    // When, Then
    assertThrows(IllegalAccessException.class,
                 () -> newsService.updateNews(news,
                                              "john",
                                              false,
                                              false,
                                              NewsUtils.NewsObjectType.DRAFT.name().toLowerCase(),
                                              CONTENT_AND_TITLE.name()));

    // Given
    when(spaceService.isSuperManager(any(Space.class), anyString())).thenReturn(true);
    org.exoplatform.social.core.identity.model.Identity identity1 =
                                                                  mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(identity1);
    when(identity1.getId()).thenReturn("1");

    DraftPage draftPage = mock(DraftPage.class);
    when(draftPage.getUpdatedDate()).thenReturn(new Date());
    when(draftPage.getCreatedDate()).thenReturn(new Date());
    when(draftPage.getAuthor()).thenReturn("john");
    when(draftPage.getId()).thenReturn("1");
    when(draftPage.getContent()).thenReturn("content");
    when(noteService.createDraftForExistPage(any(DraftPage.class),
                                             any(Page.class),
                                             nullable(String.class),
                                             anyLong(),
                                             anyString())).thenReturn(draftPage);

    // When
    newsService.updateNews(news, "john", false, false, LATEST_DRAFT.name().toLowerCase(), CONTENT_AND_TITLE.name());

    // Then
    verify(noteService, times(1)).createDraftForExistPage(any(DraftPage.class),
                                                          eq(existingPage),
                                                          nullable(String.class),
                                                          anyLong(),
                                                          anyString());
    verify(metadataService, times(1)).createMetadataItem(any(NewsLatestDraftObject.class),
                                                         any(MetadataKey.class),
                                                         any(Map.class),
                                                         anyLong(),
                                                         anyBoolean());

  }

  @Test
  public void testUpdateDraftArticleForExistingPage() throws Exception {
    // Given
    Page existingPage = mock(Page.class);
    when(noteService.getNoteById(anyString())).thenReturn(existingPage);
    when(existingPage.getId()).thenReturn("1");
    when(existingPage.getWikiOwner()).thenReturn("/space/groupId");

    MetadataItem metadataItem = mock(MetadataItem.class);
    List<MetadataItem> metadataItems = new ArrayList<>();
    metadataItems.add(metadataItem);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(metadataItems);
    Map<String, String> properties = new HashMap<>();
    when(metadataItem.getProperties()).thenReturn(properties);

    mockSpace();
    mockIdentity();

    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(anyString(), any(Identity.class))).thenReturn(false);
    NEWS_UTILS.when(() -> NewsUtils.processMentions(anyString(), any())).thenReturn(new HashSet<>());
    when(newsTargetingService.getTargetsByNews(any(News.class))).thenReturn(null);

    DraftPage draftPage = mock(DraftPage.class);
    when(draftPage.getUpdatedDate()).thenReturn(new Date());
    when(draftPage.getCreatedDate()).thenReturn(new Date());
    when(draftPage.getAuthor()).thenReturn("john");
    when(draftPage.getId()).thenReturn("1");
    when(draftPage.getContent()).thenReturn("body");
    when(draftPage.getWikiOwner()).thenReturn("/space/groupId");
    when(noteService.getDraftNoteById(anyString(), anyString())).thenReturn(draftPage);
    when(noteService.getLatestDraftPageByUserAndTargetPageAndLang(anyLong(),
                                                                  anyString(),
                                                                  nullable(String.class))).thenReturn(draftPage);

    News news = new News();
    news.setAuthor("john");
    news.setTitle("new draft title");
    news.setBody("draft body");
    news.setId("1");
    news.setPublicationState("draft");
    news.setSpaceId("1");
    news.setOriginalBody("body");

    // When, Then
    assertThrows(IllegalAccessException.class,
                 () -> newsService.updateNews(news,
                                              "john",
                                              false,
                                              false,
                                              NewsUtils.NewsObjectType.DRAFT.name().toLowerCase(),
                                              CONTENT_AND_TITLE.name()));

    // Given
    when(spaceService.isSuperManager(any(Space.class), anyString())).thenReturn(true);
    org.exoplatform.social.core.identity.model.Identity identity1 =
                                                                  mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(identity1);
    when(identity1.getId()).thenReturn("1");

    when(noteService.updateDraftForExistPage(any(DraftPage.class),
                                             any(Page.class),
                                             nullable(String.class),
                                             anyLong(),
                                             anyString())).thenReturn(draftPage);

    PageVersion pageVersion = mock(PageVersion.class);
    when(noteService.getPublishedVersionByPageIdAndLang(1L, null)).thenReturn(pageVersion);
    // When
    newsService.updateNews(news, "john", false, false, LATEST_DRAFT.name().toLowerCase(), CONTENT_AND_TITLE.name());

    // Then
    verify(noteService, times(1)).updateDraftForExistPage(any(DraftPage.class),
                                                          eq(existingPage),
                                                          nullable(String.class),
                                                          anyLong(),
                                                          anyString());
    verify(metadataService, times(1)).updateMetadataItem(any(MetadataItem.class), anyLong(), anyBoolean());
  }

  @Test
  public void testUpdateNewsArticle() throws Exception {
    // Given
    Page existingPage = mock(Page.class);
    when(noteService.getNoteById(anyString())).thenReturn(existingPage);
    when(existingPage.getId()).thenReturn("1");
    when(existingPage.getWikiOwner()).thenReturn("/space/groupId");
    when(existingPage.getWikiType()).thenReturn(PortalConfig.GROUP_TYPE);

    MetadataItem metadataItem = mock(MetadataItem.class);
    List<MetadataItem> metadataItems = new ArrayList<>();
    metadataItems.add(metadataItem);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(metadataItems);
    Map<String, String> properties = new HashMap<>();
    when(metadataItem.getProperties()).thenReturn(properties);

    mockSpace();

    Identity identity = mockIdentity();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(anyString(), any(Identity.class))).thenReturn(false);
    NEWS_UTILS.when(() -> NewsUtils.processMentions(anyString(), any())).thenReturn(new HashSet<>());
    when(newsTargetingService.getTargetsByNews(any(News.class))).thenReturn(null);

    DraftPage draftPage = mock(DraftPage.class);

    when(draftPage.getId()).thenReturn("1");

    PageVersion pageVersion = mock(PageVersion.class);
    when(noteService.getPublishedVersionByPageIdAndLang(1L, null)).thenReturn(pageVersion);
    when(noteService.getLatestDraftPageByUserAndTargetPageAndLang(anyLong(),
                                                                  anyString(),
                                                                  nullable(String.class))).thenReturn(draftPage);

    when(existingPage.getAuthor()).thenReturn("john");
    when(pageVersion.getAuthor()).thenReturn("john");
    when(pageVersion.getUpdatedDate()).thenReturn(new Date());
    when(pageVersion.getAuthorFullName()).thenReturn("full name");

    News news = new News();
    news.setAuthor("john");
    news.setTitle("new draft title");
    news.setBody("draft body");
    news.setId("1");
    news.setPublicationState(POSTED);
    news.setSpaceId("1");
    news.setOriginalBody("body");

    // When, Then
    assertThrows(IllegalAccessException.class,
                 () -> newsService.updateNews(news,
                                              "john",
                                              false,
                                              false,
                                              NewsUtils.NewsObjectType.DRAFT.name().toLowerCase(),
                                              CONTENT_AND_TITLE.name()));

    // Given
    when(spaceService.isSuperManager(any(Space.class), anyString())).thenReturn(true);
    org.exoplatform.social.core.identity.model.Identity identity1 =
                                                                  mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(identity1);
    when(identity1.getId()).thenReturn("1");

    when(noteService.updateNote(any(Page.class), any(), any(), anyBoolean())).thenReturn(existingPage);

    // When
    newsService.updateNews(news, "john", false, false, ARTICLE.name().toLowerCase(), CONTENT_AND_TITLE.name());

    // Then
    verify(noteService, times(1)).updateNote(any(Page.class), any(), any(), anyBoolean());
    verify(noteService, times(1)).createVersionOfNote(existingPage, identity.getUserId());
    verify(noteService, times(2)).getPublishedVersionByPageIdAndLang(1L, null);
  }

  @Test
  public void testContentEditMarksArticleReportsStale() throws Exception {
    News news = mockUpdatableArticle();
    org.exoplatform.social.core.activity.model.ExoSocialActivity activity =
                                                                          mock(org.exoplatform.social.core.activity.model.ExoSocialActivity.class);
    when(activityManager.getActivity("38")).thenReturn(activity);

    newsService.updateNews(news, "john", false, false, ARTICLE.name().toLowerCase(), CONTENT_AND_TITLE.name());

    verify(activityReportService, times(1)).markReportsStale(activity);
  }

  @Test
  public void testNonContentEditKeepsArticleReportsActive() throws Exception {
    News news = mockUpdatableArticle();
    org.exoplatform.social.core.activity.model.ExoSocialActivity activity =
                                                                          mock(org.exoplatform.social.core.activity.model.ExoSocialActivity.class);
    when(activityManager.getActivity("38")).thenReturn(activity);

    newsService.updateNews(news, "john", false, false, ARTICLE.name().toLowerCase(), CATEGORIES.name());

    verify(activityReportService, never()).markReportsStale(any());
  }

  @Test
  public void testUpdateNewsOfAnyUpdateTypeIsRefusedToAUserWhoCannotEdit() throws Exception {
    for (String updateType : new String[] { "content", "SCHEDULE", "other", null, CONTENT_AND_TITLE.name(),
        NewsUtils.NewsUpdateType.POSTING_AND_PUBLISHING.name(), CATEGORIES.name(),
        NewsUtils.NewsUpdateType.PAGE_REFERENCE.name() }) {
      News news = mockUpdatableArticle();
      when(spaceService.isSuperManager(any(Space.class), anyString())).thenReturn(false);
      // a viewer of the article: only the edit right is missing
      when(spaceService.canViewSpace(any(Space.class), anyString())).thenReturn(true);

      assertThrows("update type " + updateType,
                   IllegalAccessException.class,
                   () -> newsService.updateNews(news, "john", false, false, ARTICLE.name().toLowerCase(), updateType));
    }

    verify(noteService, never()).updateNote(any(Page.class), any(), any(), anyBoolean());
    verify(metadataService, never()).updateMetadataItem(any(), anyLong(), anyBoolean());
  }

  @Test
  public void testUpdateNewsIsRefusedToAMemberWhoCannotEditTheStoredArticleWhateverTheRequestCarries() throws Exception {
    for (String updateType : new String[] { "content", "SCHEDULE", "other", CONTENT_AND_TITLE.name(),
        NewsUtils.NewsUpdateType.POSTING_AND_PUBLISHING.name(), CATEGORIES.name(),
        NewsUtils.NewsUpdateType.PAGE_REFERENCE.name() }) {
      News news = mockUpdatableArticle();
      when(spaceService.isSuperManager(any(Space.class), anyString())).thenReturn(false);
      when(spaceService.canViewSpace(any(Space.class), anyString())).thenReturn(true);
      when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);
      news.setReferred(true);

      assertThrows("update type " + updateType,
                   IllegalAccessException.class,
                   () -> newsService.updateNews(news, "mary", false, false, ARTICLE.name().toLowerCase(), updateType));
    }

    verify(noteService, never()).updateNote(any(Page.class), any(), any(), anyBoolean());
    verify(metadataService, never()).updateMetadataItem(any(), anyLong(), anyBoolean());
  }

  @Test
  public void testUpdateNewsPostingAndPublishingIsAllowedToAPublisherOnly() throws Exception {
    News news = mockUpdatableArticle();
    when(spaceService.isSuperManager(any(Space.class), anyString())).thenReturn(false);
    when(spaceService.canViewSpace(any(Space.class), anyString())).thenReturn(true);
    when(spaceService.canPublishOnSpace(any(Space.class), eq("mary"))).thenReturn(true);
    org.exoplatform.social.core.identity.model.Identity publisherIdentity =
                                                                         mock(org.exoplatform.social.core.identity.model.Identity.class);
    org.exoplatform.social.core.identity.model.Profile publisherProfile =
                                                                       mock(org.exoplatform.social.core.identity.model.Profile.class);
    when(publisherIdentity.getId()).thenReturn("1");
    when(publisherIdentity.getProfile()).thenReturn(publisherProfile);
    when(publisherProfile.getFullName()).thenReturn("Mary");
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(publisherIdentity);

    assertNotNull(newsService.updateNews(news,
                                         "mary",
                                         false,
                                         false,
                                         ARTICLE.name().toLowerCase(),
                                         NewsUtils.NewsUpdateType.POSTING_AND_PUBLISHING.name()));
  }

  @Test
  public void testUpdateNewsOfAnyUpdateTypeIsAllowedToAnEditor() throws Exception {
    for (String updateType : new String[] { "content", "SCHEDULE", "other", CATEGORIES.name() }) {
      News news = mockUpdatableArticle();

      assertNotNull("update type " + updateType,
                    newsService.updateNews(news, "john", false, false, ARTICLE.name().toLowerCase(), updateType));
    }
  }

  @Test
  public void testUpdateNewsWithUnknownPublicationStateIsRefused() throws Exception {
    News news = mockUpdatableArticle();
    news.setPublicationState("archived");

    assertThrows(InvalidPublicationStateException.class,
                 () -> newsService.updateNews(news, "john", false, false, ARTICLE.name().toLowerCase(), CONTENT_AND_TITLE.name()));

    verify(noteService, never()).updateNote(any(Page.class), any(), any(), anyBoolean());
    verify(metadataService, never()).updateMetadataItem(any(), anyLong(), anyBoolean());
  }

  @Test
  public void testUpdateNewsWithKnownPublicationStateIsAccepted() throws Exception {
    News news = mockUpdatableArticle();
    news.setPublicationState(DRAFT);

    newsService.updateNews(news, "john", false, false, ARTICLE.name().toLowerCase(), CATEGORIES.name());

    verify(noteService, atLeast(1)).getNoteById(anyString());
  }

  @Test
  public void testCreateNewsWithUnknownPublicationStateIsRefused() throws Exception {
    News news = new News();
    news.setAuthor("john");
    news.setTitle("title");
    news.setSpaceId("1");
    news.setPublicationState("archived");
    Identity identity = mock(Identity.class);

    assertThrows(InvalidPublicationStateException.class, () -> newsService.createNews(news, identity));

    verifyNoInteractions(noteService, metadataService, spaceService);
  }

  @Test
  public void testCreateNewsWithKnownPublicationStateIsAccepted() throws Exception {
    Identity identity = mock(Identity.class);
    for (String state : new String[] { DRAFT, POSTED, NewsService.STAGED }) {
      News news = new News();
      news.setAuthor("john");
      news.setId("1");
      news.setTitle("title");
      news.setSpaceId("1");
      news.setPublicationState(state);

      newsService.createNews(news, identity);
    }

    verify(spaceService, times(3)).getSpaceById("1");
  }

  @Test
  public void testScheduleNewsWithUnknownPublicationStateIsRefused() throws Exception {
    News news = new News();
    news.setId("1");
    news.setSpaceId("1");
    news.setPublicationState("archived");
    Identity identity = mock(Identity.class);

    assertThrows(InvalidPublicationStateException.class,
                 () -> newsService.scheduleNews(news, identity, ARTICLE.name().toLowerCase()));

    verifyNoInteractions(noteService, metadataService);
  }

  @Test
  public void testUpdateNewsSendingBackTheStoredUnknownPublicationStateIsAccepted() throws Exception {
    News news = mockUpdatableArticle();
    news.setPublicationState("archived");
    Map<String, String> storedProperties = new HashMap<>();
    storedProperties.put(NEWS_PUBLICATION_STATE, "archived");
    MetadataItem storedItem = mock(MetadataItem.class);
    when(storedItem.getProperties()).thenReturn(storedProperties);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(storedItem));

    newsService.updateNews(news, "john", false, false, ARTICLE.name().toLowerCase(), CONTENT_AND_TITLE.name());

    verify(noteService, times(1)).updateNote(any(Page.class), any(), any(), anyBoolean());
    assertEquals("archived", storedProperties.get(NEWS_PUBLICATION_STATE));
  }

  @Test
  public void testUpdateNewsChangingToAnUnknownPublicationStateIsRefusedWhenAnotherIsStored() throws Exception {
    News news = mockUpdatableArticle();
    news.setPublicationState("archived");
    Map<String, String> storedProperties = new HashMap<>();
    storedProperties.put(NEWS_PUBLICATION_STATE, "retired");
    MetadataItem storedItem = mock(MetadataItem.class);
    when(storedItem.getProperties()).thenReturn(storedProperties);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(storedItem));

    assertThrows(InvalidPublicationStateException.class,
                 () -> newsService.updateNews(news, "john", false, false, ARTICLE.name().toLowerCase(), CONTENT_AND_TITLE.name()));

    verify(noteService, never()).updateNote(any(Page.class), any(), any(), anyBoolean());
  }

  @Test
  public void testPostNewsStoresTheArticlePublicationState() throws Exception {
    Map<String, String> stored = postNewsAndGetStoredProperties(POSTED, "archived");

    assertEquals(POSTED, stored.get(NEWS_PUBLICATION_STATE));
  }

  @Test
  public void testPostNewsWithoutStateKeepsAKnownStoredState() throws Exception {
    Map<String, String> stored = postNewsAndGetStoredProperties(null, DRAFT);

    assertEquals(DRAFT, stored.get(NEWS_PUBLICATION_STATE));
  }

  @Test
  public void testPostNewsWithoutStateStoresNoUnknownStateAndStoresPosted() throws Exception {
    Map<String, String> stored = postNewsAndGetStoredProperties(null, "archived");

    assertEquals(POSTED, stored.get(NEWS_PUBLICATION_STATE));
  }

  @Test
  public void testPostNewsWithoutAnyStateStoresPosted() throws Exception {
    Map<String, String> stored = postNewsAndGetStoredProperties(null, null);

    assertEquals(POSTED, stored.get(NEWS_PUBLICATION_STATE));
  }

  @Test
  public void testPostNewsWithoutStateAndWithASchedulePostDateStoresStaged() throws Exception {
    Map<String, String> stored = postNewsAndGetStoredProperties(null, null, "2030-05-30T08:00:00.000Z");

    assertEquals(NewsService.STAGED, stored.get(NEWS_PUBLICATION_STATE));
  }

  @Test
  public void testCreateArticleFromExistingPageWithoutStateStoresPosted() throws Exception {
    News news = new News();
    news.setId("1");
    news.setSpaceId("1");
    mockSpace();
    Page page = mock(Page.class);
    when(page.getId()).thenReturn("1");
    when(noteService.getNoteById("1")).thenReturn(page);
    PageVersion pageVersion = mock(PageVersion.class);
    when(pageVersion.getAuthor()).thenReturn("john");
    when(pageVersion.getId()).thenReturn("5");
    when(noteService.getPublishedVersionByPageIdAndLang(1L, null)).thenReturn(pageVersion);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(new org.exoplatform.social.core.identity.model.Identity("1"));

    News created = newsService.createArticleFromExistingPage(news, "john");

    assertEquals(POSTED, created.getPublicationState());
    ArgumentCaptor<Map<String, String>> properties = ArgumentCaptor.forClass(Map.class);
    verify(metadataService, atLeast(1)).createMetadataItem(any(MetadataObject.class),
                                                           any(MetadataKey.class),
                                                           properties.capture(),
                                                           anyLong(),
                                                           anyBoolean());
    assertTrue(properties.getAllValues().stream().anyMatch(m -> POSTED.equals(m.get(NEWS_PUBLICATION_STATE))));
  }

  @Test
  public void testCreateDraftArticleForNewPageStoresDraft() throws Exception {
    News draftArticle = new News();
    draftArticle.setAuthor("john");
    draftArticle.setTitle("draft article for new page");
    draftArticle.setBody("draft body");
    Space space = mockSpace();
    Identity identity = mockIdentity();
    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);
    Wiki wiki = mock(Wiki.class);
    when(wikiService.getWikiByTypeAndOwner(anyString(), anyString())).thenReturn(wiki);
    org.exoplatform.wiki.model.Page rootPage = mock(org.exoplatform.wiki.model.Page.class);
    when(rootPage.getName()).thenReturn(NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME);
    when(rootPage.getId()).thenReturn("1");
    when(noteService.getNoteOfNoteBookByName("group",
                                             space.getGroupId(),
                                             NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME)).thenReturn(rootPage);
    DraftPage draftPage = new DraftPage();
    draftPage.setId("1");
    draftPage.setContent("draft body");
    when(noteService.createDraftForNewPage(any(DraftPage.class), anyLong(), anyLong())).thenReturn(draftPage);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(new org.exoplatform.social.core.identity.model.Identity("1"));

    News created = newsService.createDraftArticleForNewPage(draftArticle, space.getGroupId(), identity.getUserId(), 1L);

    assertEquals(DRAFT, created.getPublicationState());
    ArgumentCaptor<Map<String, String>> properties = ArgumentCaptor.forClass(Map.class);
    verify(metadataService).createMetadataItem(any(NewsDraftObject.class),
                                               any(MetadataKey.class),
                                               properties.capture(),
                                               anyLong(),
                                               anyBoolean());
    assertEquals(DRAFT, properties.getValue().get(NEWS_PUBLICATION_STATE));
  }

  @Test
  public void testCreateLatestDraftStoresDraft() throws Exception {
    News draftArticle = new News();
    draftArticle.setSpaceId("1");
    draftArticle.setBody("draft body");
    draftArticle.setPublicationState(DRAFT);
    Space space = mockSpace();
    Page target = mock(Page.class);
    when(target.getId()).thenReturn("2");
    DraftPage draftPage = new DraftPage();
    draftPage.setId("3");
    draftPage.setContent("draft body");
    draftPage.setAuthor("john");
    when(noteService.createDraftForExistPage(any(DraftPage.class), any(Page.class), nullable(String.class), anyLong(), anyString()))
        .thenReturn(draftPage);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(new org.exoplatform.social.core.identity.model.Identity("1"));

    newsService.createDraftForExistingPage(draftArticle, "john", target, 1L, space);

    ArgumentCaptor<Map<String, String>> properties = ArgumentCaptor.forClass(Map.class);
    verify(metadataService).createMetadataItem(any(NewsLatestDraftObject.class),
                                               any(MetadataKey.class),
                                               properties.capture(),
                                               anyLong(),
                                               anyBoolean());
    assertEquals(DRAFT, properties.getValue().get(NEWS_PUBLICATION_STATE));
  }

  private Map<String, String> postNewsAndGetStoredProperties(String articleState, String otherState) throws Exception {
    return postNewsAndGetStoredProperties(articleState, otherState, null);
  }

  private Map<String, String> postNewsAndGetStoredProperties(String articleState,
                                                             String otherState,
                                                             String schedulePostDate) throws Exception {
    News news = new News();
    news.setSchedulePostDate(schedulePostDate);
    news.setAuthor("john");
    news.setTitle("title");
    news.setBody("body");
    news.setId("1");
    news.setPublicationState(articleState);
    if (otherState != null) {
      news.setParameters(Map.of(NEWS_PUBLICATION_STATE, otherState));
    }
    Identity identity = mockIdentity();
    Space space = mockSpace();
    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);
    Wiki wiki = mock(Wiki.class);
    when(wikiService.getWikiByTypeAndOwner(anyString(), anyString())).thenReturn(wiki);
    org.exoplatform.wiki.model.Page rootPage = mock(org.exoplatform.wiki.model.Page.class);
    when(rootPage.getName()).thenReturn(NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME);
    when(rootPage.getId()).thenReturn("1");
    when(noteService.getNoteOfNoteBookByName("group",
                                             space.getGroupId(),
                                             NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME)).thenReturn(rootPage);
    Page createdPage = mock(Page.class);
    when(createdPage.getId()).thenReturn("1");
    when(noteService.createNote(any(), anyString(), any(Page.class), any(), anyBoolean())).thenReturn(createdPage);
    PageVersion pageVersion = mock(PageVersion.class);
    when(noteService.getPublishedVersionByPageIdAndLang(1L, null)).thenReturn(pageVersion);
    when(pageVersion.getAuthor()).thenReturn("john");
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(new org.exoplatform.social.core.identity.model.Identity("1"));

    if (schedulePostDate == null) {
      newsService.postNews(news, identity.getUserId());
    } else {
      newsService.createNewsArticlePage(news, identity.getUserId());
    }

    ArgumentCaptor<Map<String, String>> properties = ArgumentCaptor.forClass(Map.class);
    verify(metadataService, atLeast(1)).createMetadataItem(any(MetadataObject.class),
                                                           any(MetadataKey.class),
                                                           properties.capture(),
                                                           anyLong(),
                                                           anyBoolean());
    return properties.getAllValues().stream().filter(m -> m.containsKey(NEWS_ACTIVITY_POSTED)).findFirst().orElseThrow();
  }

  @Test
  public void testScheduleNewsOfAnArticleIsRefusedToAUserWhoCannotEditTheStoredOne() throws Exception {
    Space space = space();
    when(spaceService.getSpaceById("3")).thenReturn(space);
    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);
    Identity identity = mock(Identity.class);
    when(identity.getUserId()).thenReturn("mary");
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity(anyString())).thenReturn(identity);
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(anyString(), any(Identity.class))).thenReturn(false);
    NewsService service = spy(newsService);
    doReturn(existingArticle(POSTED, true)).when(service).getNewsArticleById("12");
    News request = existingArticle(NewsService.STAGED, true);
    request.setOwner("mary");
    request.setReferred(true);

    assertThrows(IllegalAccessException.class, () -> service.scheduleNews(request, identity, ARTICLE.name().toLowerCase()));

    verify(noteService, never()).updateNote(any(Page.class), any(), any(), anyBoolean());
    verify(metadataService, never()).updateMetadataItem(any(), anyLong(), anyBoolean());
  }

  @Test
  public void testScheduleNewsOfAnArticleIsRefusedWhenTheWrittenArticleIsNotTheOneTheUserCanEdit() throws Exception {
    Space space = space();
    Space otherSpace = new Space();
    otherSpace.setId("5");
    when(spaceService.getSpaceById("3")).thenReturn(space);
    when(spaceService.getSpaceById("5")).thenReturn(otherSpace);
    when(spaceService.isManager(space, "mary")).thenReturn(true);
    Identity identity = mock(Identity.class);
    when(identity.getUserId()).thenReturn("mary");
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity(anyString())).thenReturn(identity);
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(anyString(), any(Identity.class))).thenReturn(false);
    NewsService service = spy(newsService);
    doReturn(existingArticle(POSTED, true)).when(service).getNewsArticleById("12");
    News other = existingArticle(POSTED, true);
    other.setId("99");
    other.setSpaceId("5");
    doReturn(other).when(service).getNewsArticleById("99");
    News request = existingArticle(NewsService.STAGED, true);
    request.setId("99");
    request.setTargetPageId("12");

    assertThrows(IllegalAccessException.class, () -> service.scheduleNews(request, identity, ARTICLE.name().toLowerCase()));

    verify(noteService, never()).updateNote(any(Page.class), any(), any(), anyBoolean());
    verify(metadataService, never()).updateMetadataItem(any(), anyLong(), anyBoolean());
  }

  @Test
  public void testScheduleNewsNeverPublishesOrUnpublishesOnThePublishRightOfAnotherSpace() throws Exception {
    Space space = space();
    Space otherSpace = new Space();
    otherSpace.setId("5");
    when(spaceService.getSpaceById("3")).thenReturn(space);
    when(spaceService.getSpaceById("5")).thenReturn(otherSpace);
    when(spaceService.isManager(space, "mary")).thenReturn(true);
    Identity identity = mock(Identity.class);
    when(identity.getUserId()).thenReturn("mary");
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity(anyString())).thenReturn(identity);
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(anyString(), any(Identity.class))).thenReturn(false);
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(eq("5"), any(Identity.class))).thenReturn(true);
    NewsService service = spy(newsService);
    doReturn(existingArticle(POSTED, true)).when(service).getNewsArticleById("12");
    for (boolean published : new boolean[] { true, false }) {
      News request = existingArticle(NewsService.STAGED, true);
      request.setSpaceId("5");
      request.setPublished(published);

      service.scheduleNews(request, identity, LATEST_DRAFT.name().toLowerCase());
    }

    verify(service, never()).publishNews(any(News.class), anyString());
    verify(service, never()).unpublishNews(anyString(), anyString(), anyBoolean());
  }

  @Test
  public void testScheduleNewsPublishesWithThePublishRightOfTheStoredArticleSpace() throws Exception {
    Space space = space();
    when(spaceService.getSpaceById("3")).thenReturn(space);
    when(spaceService.canPublishOnSpace(space, "mary")).thenReturn(true);
    Identity identity = mock(Identity.class);
    when(identity.getUserId()).thenReturn("mary");
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity(anyString())).thenReturn(identity);
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(anyString(), any(Identity.class))).thenReturn(false);
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(eq("3"), any(Identity.class))).thenReturn(true);
    NewsService service = spy(newsService);
    doReturn(existingArticle(POSTED, true)).when(service).getNewsArticleById("12");
    doNothing().when(service).publishNews(any(News.class), anyString());
    News request = existingArticle(NewsService.STAGED, true);
    request.setPublished(true);

    service.scheduleNews(request, identity, LATEST_DRAFT.name().toLowerCase());

    verify(service).publishNews(request, "mary");
  }

  @Test
  public void testPostNewsDeletesThePostersOwnDraftOfTheSpace() throws Exception {
    DraftPage draft = draftOf("john", "/space/groupId");

    postNewsFromDraft(draft);

    verify(noteService, times(1)).removeDraftById("1");
  }

  @Test
  public void testPostNewsKeepsTheDraftOfAnotherUser() throws Exception {
    DraftPage draft = draftOf("mary", "/space/groupId");

    postNewsFromDraft(draft);

    verify(noteService, never()).removeDraftById(anyString());
  }

  @Test
  public void testPostNewsKeepsTheDraftOfAnotherSpace() throws Exception {
    DraftPage draft = draftOf("john", "/space/otherGroupId");
    Space otherSpace = mock(Space.class);
    when(otherSpace.getId()).thenReturn("2");
    postNewsFromDraft(draft, otherSpace);

    verify(noteService, never()).removeDraftById(anyString());
  }

  @Test
  public void testPostNewsDeletesTheDraftOfAnotherUserWhenThePosterManagesTheSpace() throws Exception {
    DraftPage draft = draftOf("mary", "/space/groupId");
    when(spaceService.isManager(any(Space.class), eq("john"))).thenReturn(true);

    postNewsFromDraft(draft);

    verify(noteService, times(1)).removeDraftById("1");
  }

  @Test
  public void testPostNewsCompletesAndKeepsTheDraftThePosterCannotRead() throws Exception {
    DraftPage draft = draftOf("mary", "/space/groupId");

    News posted = postNewsFromDraft(draft, null, true);

    assertNotNull(posted);
    verify(noteService, never()).removeDraftById(anyString());
  }

  @Test
  public void testPostNewsKeepsADraftOutsideAnySpace() throws Exception {
    DraftPage draft = draftOf("john", "john");

    News posted = postNewsFromDraft(draft, null, false, () -> when(spaceService.getSpaceByGroupId("john")).thenReturn(null));

    assertNotNull(posted);
    verify(noteService, never()).removeDraftById(anyString());
  }

  private DraftPage draftOf(String owner, String wikiOwner) {
    DraftPage draft = new DraftPage();
    draft.setId("1");
    draft.setOwner(owner);
    draft.setAuthor(owner);
    draft.setWikiOwner(wikiOwner);
    return draft;
  }

  private void postNewsFromDraft(DraftPage draft) throws Exception {
    postNewsFromDraft(draft, null, false);
  }

  private void postNewsFromDraft(DraftPage draft, Space draftSpace) throws Exception {
    postNewsFromDraft(draft, draftSpace, false);
  }

  private News postNewsFromDraft(DraftPage draft, Space draftSpace, boolean unreadable) throws Exception {
    return postNewsFromDraft(draft, draftSpace, unreadable, () -> {
    });
  }

  private News postNewsFromDraft(DraftPage draft, Space draftSpace, boolean unreadable, Runnable extraStubs) throws Exception {
    News news = new News();
    news.setAuthor("john");
    news.setTitle("title");
    news.setBody("body");
    news.setId("1");
    Identity identity = mockIdentity();
    Space space = mockSpace();
    extraStubs.run();
    if (draftSpace != null) {
      when(spaceService.getSpaceByGroupId(draft.getWikiOwner())).thenReturn(draftSpace);
    }
    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);
    Wiki wiki = mock(Wiki.class);
    when(wikiService.getWikiByTypeAndOwner(anyString(), anyString())).thenReturn(wiki);
    org.exoplatform.wiki.model.Page rootPage = mock(org.exoplatform.wiki.model.Page.class);
    when(rootPage.getName()).thenReturn(NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME);
    when(rootPage.getId()).thenReturn("1");
    when(noteService.getNoteOfNoteBookByName("group",
                                             space.getGroupId(),
                                             NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME)).thenReturn(rootPage);
    Page createdPage = mock(Page.class);
    when(createdPage.getId()).thenReturn("1");
    when(noteService.createNote(any(), anyString(), any(Page.class), any(), anyBoolean())).thenReturn(createdPage);
    PageVersion pageVersion = mock(PageVersion.class);
    when(noteService.getPublishedVersionByPageIdAndLang(1L, null)).thenReturn(pageVersion);
    when(pageVersion.getAuthor()).thenReturn("john");
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(new org.exoplatform.social.core.identity.model.Identity("1"));
    if (unreadable) {
      when(noteService.getDraftNoteById(anyString(), anyString())).thenThrow(new IllegalAccessException());
    } else {
      when(noteService.getDraftNoteById(anyString(), anyString())).thenReturn(draft);
    }
    MetadataItem draftItem = mock(MetadataItem.class);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(draftItem));

    return newsService.postNews(news, identity.getUserId());
  }

  @Test
  public void testScheduleNewsOfALatestDraftPublishesWhateverSpaceTheRequestNames() throws Exception {
    Space space = space();
    when(spaceService.getSpaceById("3")).thenReturn(space);
    when(spaceService.canPublishOnSpace(space, "mary")).thenReturn(true);
    Identity identity = mock(Identity.class);
    when(identity.getUserId()).thenReturn("mary");
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity(anyString())).thenReturn(identity);
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(anyString(), any(Identity.class))).thenReturn(false);
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(eq("3"), any(Identity.class))).thenReturn(true);
    NewsService service = spy(newsService);
    doReturn(existingArticle(POSTED, true)).when(service).getNewsArticleById("12");
    doNothing().when(service).publishNews(any(News.class), anyString());
    News request = existingArticle(NewsService.STAGED, true);
    request.setSpaceId("5");
    request.setPublished(true);

    service.scheduleNews(request, identity, LATEST_DRAFT.name().toLowerCase());

    verify(service).publishNews(request, "mary");
    verify(service, never()).unpublishNews(anyString(), anyString(), anyBoolean());
  }

  @Test
  public void testRescheduleNewsOfAnArticleWithAnUnknownStoredStateSucceeds() throws Exception {
    News news = mockUpdatableArticle();
    news.setPublicationState(NewsService.STAGED);
    news.setParameters(Map.of(NEWS_PUBLICATION_STATE, "archived"));
    NewsService service = spy(newsService);
    doReturn(true).when(service).canScheduleNews(anyString(), any(Identity.class), any(News.class));
    doReturn(existingArticle("archived", true)).when(service).getNewsArticleById("1");
    NEWS_UTILS.when(() -> NewsUtils.buildNewsArticleUrl(any(), any())).thenReturn("url");

    News result = service.scheduleNews(news, mockIdentity(), ARTICLE.name().toLowerCase());

    assertNotNull(result);
    assertEquals(NewsService.STAGED, result.getPublicationState());
  }

  @Test
  public void testUpdateMetadataPropertiesWithUnknownPublicationStateIsRefused() throws Exception {
    NewsService service = spaceNoteService(List.of());
    allowMetadataEdit(service);
    allowMetadataPublish(true);
    MetadataItem item = metadataItemWithState(POSTED);
    doReturn(existingArticle(POSTED, true)).when(service).getNewsArticleById("12");
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(item));

    assertThrows(InvalidPublicationStateException.class,
                 () -> service.updateMetadataProperties("12", Map.of(NEWS_PUBLICATION_STATE, "archived"), 1L));

    verify(metadataService, never()).updateMetadataItem(any(), anyLong(), anyBoolean());
  }

  @Test
  public void testUpdateMetadataPropertiesWithoutOrWithKnownPublicationStateIsUnchanged() throws Exception {
    NewsService service = spaceNoteService(List.of());
    allowMetadataEdit(service);
    MetadataItem item = metadataItemWithState(POSTED);
    allowMetadataPublish(true);
    doReturn(existingArticle(POSTED, true)).when(service).getNewsArticleById("12");
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(item));

    Map<String, String> result = service.updateMetadataProperties("12", Map.of("other", "value"), 1L);
    assertEquals("value", result.get("other"));
    result = service.updateMetadataProperties("12", Map.of(NEWS_PUBLICATION_STATE, DRAFT), 1L);
    assertEquals(DRAFT, result.get(NEWS_PUBLICATION_STATE));

    verify(metadataService, times(2)).updateMetadataItem(any(), anyLong(), anyBoolean());
  }

  @Test
  public void testUpdateMetadataPropertiesRefusesPublicationKeysToAnEditorWhoCannotPublish() throws Exception {
    NewsService service = spaceNoteService(List.of());
    allowMetadataEdit(service);
    allowMetadataPublish(false);
    MetadataItem item = metadataItemWithState(POSTED);
    doReturn(existingArticle(POSTED, true)).when(service).getNewsArticleById("12");
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(item));

    for (String key : List.of(PUBLISHED, "audience", NEWS_PUBLICATION_STATE, SCHEDULE_POST_DATE, UNPUBLISH_SCHEDULED,
                              "unpublishScheduledDate")) {
      Map<String, String> properties = Map.of("other", "value", key, "changed");
      assertThrows(key, IllegalAccessException.class, () -> service.updateMetadataProperties("12", properties, 1L));
    }

    verify(metadataService, never()).updateMetadataItem(any(), anyLong(), anyBoolean());
  }

  @Test
  public void testUpdateMetadataPropertiesStoresPublicationKeysForAUserWhoCanPublish() throws Exception {
    NewsService service = spaceNoteService(List.of());
    allowMetadataEdit(service);
    allowMetadataPublish(true);
    MetadataItem item = metadataItemWithState(POSTED);
    doReturn(existingArticle(POSTED, true)).when(service).getNewsArticleById("12");
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(item));

    Map<String, String> result = service.updateMetadataProperties("12", Map.of(PUBLISHED, "true", "audience", "all"), 1L);

    assertEquals("true", result.get(PUBLISHED));
    assertEquals("all", result.get("audience"));
    verify(metadataService, times(1)).updateMetadataItem(any(), anyLong(), anyBoolean());
  }

  @Test
  public void testUpdateMetadataPropertiesAcceptsAnUnchangedPublicationKeyFromAnEditorWhoCannotPublish() throws Exception {
    NewsService service = spaceNoteService(List.of());
    allowMetadataEdit(service);
    allowMetadataPublish(false);
    MetadataItem item = metadataItemWithState(POSTED);
    doReturn(existingArticle(POSTED, true)).when(service).getNewsArticleById("12");
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(item));

    Map<String, String> result = service.updateMetadataProperties("12",
                                                                  Map.of(NEWS_PUBLICATION_STATE, POSTED, "other", "value"),
                                                                  1L);

    assertEquals("value", result.get("other"));
    verify(metadataService, times(1)).updateMetadataItem(any(), anyLong(), anyBoolean());
  }

  @Test
  public void testUpdateMetadataPropertiesIgnoresTheComputedKeysWhateverTheRightsOfTheCaller() throws Exception {
    for (boolean canPublish : new boolean[] { false, true }) {
      NewsService service = spaceNoteService(List.of());
      allowMetadataEdit(service);
      allowMetadataPublish(canPublish);
      MetadataItem item = metadataItemWithState(POSTED);
      item.getProperties().put("activityPosted", "true");
      item.getProperties().put("publisher", "Mary");
      item.getProperties().put("activities", "1:2");
      item.getProperties().put("viewers", "mary");
      item.getProperties().put("viewsCount", "1");
      doReturn(existingArticle(POSTED, true)).when(service).getNewsArticleById("12");
      when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                               any(MetadataObject.class))).thenReturn(List.of(item));

      Map<String, String> properties = new HashMap<>();
      properties.put("other", "value");
      for (String key : List.of("activityPosted", "activityCategories", EXTERNAL_PAGE, NEWS_DELETED, "publisher",
                                "pageReferred", "deReferPageId", "activities", "viewers", "viewsCount")) {
        properties.put(key, "forged");
      }
      Map<String, String> result = service.updateMetadataProperties("12", properties, 1L);

      assertEquals("value", result.get("other"));
      assertEquals("true", result.get("activityPosted"));
      assertEquals("Mary", result.get("publisher"));
      assertEquals("1:2", result.get("activities"));
      assertEquals("mary", result.get("viewers"));
      assertEquals("1", result.get("viewsCount"));
      for (String key : List.of("activityCategories", EXTERNAL_PAGE, NEWS_DELETED, "pageReferred", "deReferPageId")) {
        assertFalse(key, result.containsKey(key));
      }
    }
  }

  private void allowMetadataPublish(boolean canPublish) {
    Identity publisherIdentity = mock(Identity.class);
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity("john")).thenReturn(publisherIdentity);
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), eq(publisherIdentity))).thenReturn(canPublish);
  }

  @Test
  public void testUpdateMetadataPropertiesIsRefusedWithoutTheRightToEditTheArticle() throws Exception {
    NewsService service = spaceNoteService(List.of());
    MetadataItem item = metadataItemWithState(POSTED);
    doReturn(existingArticle(POSTED, true)).when(service).getNewsArticleById("12");
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(item));
    org.exoplatform.social.core.identity.model.Identity updaterIdentity = mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(updaterIdentity.getRemoteId()).thenReturn("mary");
    when(identityManager.getIdentity("1")).thenReturn(updaterIdentity);
    doReturn(false).when(service).canEditNews(any(News.class), eq("mary"));
    doReturn(true).when(service).canViewNews(any(News.class), eq("mary"));

    Map<String, String> properties = Map.of("other", "value");
    assertThrows(IllegalAccessException.class, () -> service.updateMetadataProperties("12", properties, 1L));

    verify(metadataService, never()).updateMetadataItem(any(), anyLong(), anyBoolean());
  }

  @Test
  public void testUpdateMetadataPropertiesAnswersNotFoundToACallerWhoCannotViewTheArticle() throws Exception {
    NewsService service = spaceNoteService(List.of());
    doReturn(existingArticle(POSTED, true)).when(service).getNewsArticleById("12");
    org.exoplatform.social.core.identity.model.Identity updaterIdentity = mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(updaterIdentity.getRemoteId()).thenReturn("mary");
    when(identityManager.getIdentity("1")).thenReturn(updaterIdentity);
    doReturn(false).when(service).canEditNews(any(News.class), eq("mary"));
    doReturn(false).when(service).canViewNews(any(News.class), eq("mary"));

    Map<String, String> properties = Map.of("other", "value");
    assertThrows(ObjectNotFoundException.class, () -> service.updateMetadataProperties("12", properties, 1L));

    verify(metadataService, never()).updateMetadataItem(any(), anyLong(), anyBoolean());
  }

  @Test
  public void testUpdateMetadataPropertiesIsRefusedWhenTheUpdaterIdentityIsUnknown() throws Exception {
    NewsService service = spaceNoteService(List.of());
    doReturn(existingArticle(POSTED, true)).when(service).getNewsArticleById("12");
    when(identityManager.getIdentity("1")).thenReturn(null);

    Map<String, String> properties = Map.of("other", "value");
    assertThrows(IllegalAccessException.class, () -> service.updateMetadataProperties("12", properties, 1L));

    verify(metadataService, never()).updateMetadataItem(any(), anyLong(), anyBoolean());
  }

  private void allowMetadataEdit(NewsService service) {
    org.exoplatform.social.core.identity.model.Identity updaterIdentity = mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(updaterIdentity.getRemoteId()).thenReturn("john");
    when(identityManager.getIdentity("1")).thenReturn(updaterIdentity);
    doReturn(true).when(service).canEditNews(any(News.class), eq("john"));
  }

  private MetadataItem metadataItemWithState(String state) {
    MetadataItem item = mock(MetadataItem.class);
    Map<String, String> properties = new HashMap<>();
    properties.put(NEWS_PUBLICATION_STATE, state);
    when(item.getProperties()).thenReturn(properties);
    return item;
  }

  @Test
  public void testCanViewNewsWithUnknownPublicationStateIsRefusedToANonEditor() {
    Space space = space();
    when(spaceService.getSpaceById("3")).thenReturn(space);
    when(spaceService.canViewSpace(space, "mary")).thenReturn(true);
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity("mary")).thenReturn(mock(Identity.class));

    assertFalse(newsService.canViewNews(existingArticle("archived", true), "mary"));
  }

  @Test
  public void testCanViewNewsWithUnknownPublicationStateIsAllowedToAnEditor() {
    Space space = space();
    when(spaceService.getSpaceById("3")).thenReturn(space);
    when(spaceService.isManager(space, "mary")).thenReturn(true);
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity("mary")).thenReturn(mock(Identity.class));

    assertTrue(newsService.canViewNews(existingArticle("archived", true), "mary"));
  }

  @Test
  public void testCanViewNewsWithoutPublicationStateIsRefusedToAnOutsider() {
    Space space = space();
    when(spaceService.getSpaceById("3")).thenReturn(space);

    assertFalse(newsService.canViewNews(existingArticle(null, false), "outsider"));
    assertFalse(newsService.canViewNews(existingArticle("", false), "outsider"));
    assertFalse(newsService.canViewNews(existingArticle(null, true), "outsider"));
  }

  @Test
  public void testCanViewNewsWithoutPublicationStateIsRefusedWhenPublishedForAllUsers() {
    Space space = space();
    when(spaceService.getSpaceById("3")).thenReturn(space);
    News article = existingArticle(null, false);
    article.setPublished(true);
    article.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);

    assertFalse(newsService.canViewNews(article, "outsider"));
  }

  @Test
  public void testCanViewNewsOfAnArticlePageInDraftStateIsRefusedToANonEditor() {
    Space space = space();
    when(spaceService.getSpaceById("3")).thenReturn(space);
    when(spaceService.canViewSpace(space, "mary")).thenReturn(true);
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity(anyString())).thenReturn(mock(Identity.class));

    assertFalse(newsService.canViewNews(existingArticle(DRAFT, false), "outsider"));
    assertFalse(newsService.canViewNews(existingArticle(DRAFT, false), "mary"));
  }

  @Test
  public void testCanViewNewsOfAnArticlePageInDraftStateIsAllowedToAnEditor() {
    Space space = space();
    when(spaceService.getSpaceById("3")).thenReturn(space);
    when(spaceService.isManager(space, "mary")).thenReturn(true);
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity(anyString())).thenReturn(mock(Identity.class));

    assertTrue(newsService.canViewNews(existingArticle(DRAFT, false), "mary"));
  }

  @Test
  public void testCanViewNewsWithoutPublicationStateIsAllowedToASpaceViewer() {
    Space space = space();
    when(spaceService.getSpaceById("3")).thenReturn(space);
    when(spaceService.canViewSpace(space, "mary")).thenReturn(true);

    assertTrue(newsService.canViewNews(existingArticle(null, false), "mary"));
  }

  @Test
  public void testCanViewNewsWithoutPublicationStateIsAllowedToAViewerOfASharedSpace() {
    Space space = space();
    Space sharedSpace = new Space();
    sharedSpace.setId("4");
    when(spaceService.getSpaceById("3")).thenReturn(space);
    when(spaceService.getSpaceById("4")).thenReturn(sharedSpace);
    when(spaceService.canViewSpace(sharedSpace, "mary")).thenReturn(true);
    News article = existingArticle(null, false);
    article.setSharedInSpacesList(List.of("4"));

    assertTrue(newsService.canViewNews(article, "mary"));
  }

  private News mockUpdatableArticle() throws Exception {
    Page existingPage = mock(Page.class);
    when(noteService.getNoteById(anyString())).thenReturn(existingPage);
    when(existingPage.getId()).thenReturn("1");
    when(existingPage.getWikiOwner()).thenReturn("/space/groupId");
    when(existingPage.getWikiType()).thenReturn(PortalConfig.GROUP_TYPE);
    when(existingPage.getAuthor()).thenReturn("john");

    MetadataItem metadataItem = mock(MetadataItem.class);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(metadataItem));
    when(metadataItem.getProperties()).thenReturn(new HashMap<>());

    mockSpace();
    mockIdentity();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(anyString(), any(Identity.class))).thenReturn(false);
    NEWS_UTILS.when(() -> NewsUtils.processMentions(anyString(), any())).thenReturn(new HashSet<>());
    when(newsTargetingService.getTargetsByNews(any(News.class))).thenReturn(null);
    when(spaceService.isSuperManager(any(Space.class), anyString())).thenReturn(true);
    org.exoplatform.social.core.identity.model.Identity updaterIdentity =
                                                                        mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(updaterIdentity);
    when(updaterIdentity.getId()).thenReturn("1");

    PageVersion pageVersion = mock(PageVersion.class);
    when(noteService.getPublishedVersionByPageIdAndLang(1L, null)).thenReturn(pageVersion);
    DraftPage draftPage = mock(DraftPage.class);
    when(draftPage.getId()).thenReturn("1");
    when(noteService.getLatestDraftPageByUserAndTargetPageAndLang(anyLong(),
                                                                  anyString(),
                                                                  nullable(String.class))).thenReturn(draftPage);
    when(pageVersion.getAuthor()).thenReturn("john");
    when(pageVersion.getUpdatedDate()).thenReturn(new Date());
    when(pageVersion.getAuthorFullName()).thenReturn("full name");
    when(noteService.updateNote(any(Page.class), any(), any(), anyBoolean())).thenReturn(existingPage);

    News news = new News();
    news.setAuthor("john");
    news.setTitle("new title");
    news.setBody("new body");
    news.setId("1");
    news.setPublicationState(POSTED);
    news.setSpaceId("1");
    news.setOriginalBody("body");
    news.setActivityId("38");
    return news;
  }

  @Test
  public void testUpdateNewsCategoriesWithoutActivity() throws Exception {
    // Given: an article that was never posted to the activity stream (no activityId) - the
    // exact scenario where updateNewsActivity() must fall back to linking categories directly
    // on the article instead of silently no-op'ing because there's no Activity to link on.
    Page existingPage = mock(Page.class);
    when(noteService.getNoteById(anyString())).thenReturn(existingPage);
    when(existingPage.getId()).thenReturn("1");
    when(existingPage.getWikiOwner()).thenReturn("/space/groupId");
    when(existingPage.getWikiType()).thenReturn(PortalConfig.GROUP_TYPE);
    when(existingPage.getAuthor()).thenReturn("john");

    MetadataItem metadataItem = mock(MetadataItem.class);
    List<MetadataItem> metadataItems = new ArrayList<>();
    metadataItems.add(metadataItem);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(metadataItems);
    Map<String, String> properties = new HashMap<>();
    when(metadataItem.getProperties()).thenReturn(properties);

    mockSpace();
    mockIdentity();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(anyString(), any(Identity.class))).thenReturn(false);
    NEWS_UTILS.when(() -> NewsUtils.processMentions(anyString(), any())).thenReturn(new HashSet<>());
    when(newsTargetingService.getTargetsByNews(any(News.class))).thenReturn(null);
    when(activityManager.getActivity(nullable(String.class))).thenReturn(null);

    PageVersion pageVersion = mock(PageVersion.class);
    when(noteService.getPublishedVersionByPageIdAndLang(1L, null)).thenReturn(pageVersion);
    when(pageVersion.getAuthor()).thenReturn("john");
    when(pageVersion.getUpdatedDate()).thenReturn(new Date());
    when(pageVersion.getAuthorFullName()).thenReturn("full name");
    DraftPage draftPage = mock(DraftPage.class);
    when(draftPage.getId()).thenReturn("1");
    when(noteService.getLatestDraftPageByUserAndTargetPageAndLang(anyLong(),
                                                                  anyString(),
                                                                  nullable(String.class))).thenReturn(draftPage);

    when(spaceService.isSuperManager(any(Space.class), anyString())).thenReturn(true);
    when(noteService.updateNote(any(Page.class), any(), any(), anyBoolean())).thenReturn(existingPage);
    org.exoplatform.social.core.identity.model.Identity socialIdentity =
                                                                        mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(socialIdentity);
    when(socialIdentity.getId()).thenReturn("1");

    News news = new News();
    news.setAuthor("john");
    news.setTitle("new draft title");
    news.setBody("draft body");
    news.setId("1");
    news.setPublicationState(POSTED);
    news.setSpaceId("1");
    news.setOriginalBody("body");
    news.setCategories(Arrays.asList(3L, 5L));

    // When
    newsService.updateNews(news, "john", false, false, ARTICLE.name().toLowerCase(), CATEGORIES.name());

    // Then: categories are linked directly on the article (CategoryObject("news", "1", ...)),
    // not silently dropped for lack of an activityId.
    CategoryObject expectedObject = NewsCategoryPlugin.toCategoryObject(news);
    verify(categoryLinkService, times(1)).link(3L, expectedObject);
    verify(categoryLinkService, times(1)).link(5L, expectedObject);
    verify(categoryLinkService, never()).unlink(anyLong(), any());
    verify(indexingService, times(1)).unindex(eq(WikiPageIndexingServiceConnector.TYPE), eq("1"));
  }

  @Test
  public void testDeleteNewsArticle() throws Exception {
    // Given
    Page existingPage = mock(Page.class);
    when(noteService.getNoteById(anyString())).thenReturn(existingPage);
    when(existingPage.getId()).thenReturn("1");
    when(existingPage.getWikiOwner()).thenReturn("/space/groupId");
    when(existingPage.getWikiType()).thenReturn("group");
    when(existingPage.getName()).thenReturn("news");

    MetadataItem metadataItem = mock(MetadataItem.class);
    List<MetadataItem> metadataItems = new ArrayList<>();
    metadataItems.add(metadataItem);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(metadataItems);
    Map<String, String> properties = new HashMap<>();
    properties.put(NEWS_ACTIVITIES, "1:1;");
    when(metadataItem.getProperties()).thenReturn(properties);
    mockSpace();
    Identity identity = mockIdentity();
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(new org.exoplatform.social.core.identity.model.Identity("1"));
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(anyString(), any(Identity.class))).thenReturn(false);
    when(newsTargetingService.getTargetsByNews(any(News.class))).thenReturn(null);

    PageVersion pageVersion = mock(PageVersion.class);
    when(noteService.getPublishedVersionByPageIdAndLang(1L, null)).thenReturn(pageVersion);

    when(existingPage.getOwner()).thenReturn("john");
    when(pageVersion.getAuthor()).thenReturn("john");
    when(pageVersion.getUpdatedDate()).thenReturn(new Date());
    when(pageVersion.getAuthorFullName()).thenReturn("full name");
    //
    assertThrows(IllegalAccessException.class,
                 () -> newsService.deleteNews(existingPage.getId(), identity, ARTICLE.name().toLowerCase()));

    // when
    when(spaceService.isSuperManager(any(Space.class), anyString())).thenReturn(true);
    when(spaceService.isRedactor(any(Space.class), anyString())).thenReturn(false);
    when(spaceService.isManager(any(Space.class), anyString())).thenReturn(false);
    when(spaceService.isMember(anyString(), anyString())).thenReturn(true);

    when(noteService.deleteNote(existingPage.getWikiType(),
                                existingPage.getWikiOwner(),
                                existingPage.getName())).thenReturn(true);
    DraftPage draftPage = mock(DraftPage.class);
    NotePageProperties draftProperties = new NotePageProperties();
    NoteFeaturedImage noteFeaturedImage = new NoteFeaturedImage();
    noteFeaturedImage.setId(123L);
    draftProperties.setFeaturedImage(noteFeaturedImage);
    when(draftPage.getId()).thenReturn("1");
    when(draftPage.getProperties()).thenReturn(draftProperties);
    when(noteService.getDraftNoteById(anyString(), anyString())).thenReturn(draftPage);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(new org.exoplatform.social.core.identity.model.Identity("1"));
    doNothing().when(noteService).removeNoteFeaturedImage(anyLong(), anyLong(), anyString(), anyBoolean(), anyLong());

    when(existingPage.isDeleted()).thenReturn(false);
    newsService.deleteNews(existingPage.getId(), identity, ARTICLE.name().toLowerCase());

    // Then
    verify(noteService, times(1)).deleteNote(existingPage.getWikiType(), existingPage.getWikiOwner(), existingPage.getName());
    verify(activityManager, times(1)).deleteActivity("1");
    verify(metadataService, times(1)).updateMetadataItem(any(MetadataItem.class), anyLong(), anyBoolean());

    clearInvocations(noteService, activityManager, metadataService);
    when(existingPage.isDeleted()).thenReturn(true);

    newsService.deleteNews(existingPage.getId(), identity, ARTICLE.name().toLowerCase());

    verify(noteService, times(0)).deleteNote(existingPage.getWikiType(), existingPage.getWikiOwner(), existingPage.getName());
    verify(noteService, times(0)).removeDraftById("1");
    verify(activityManager, times(1)).deleteActivity("1");
    verify(metadataService, times(1)).updateMetadataItem(any(MetadataItem.class), anyLong(), anyBoolean());
  }

  @Test
  public void testDeleteArticlePublishedFromNoteKeepsTheNote() throws Exception {
    Identity identity = mockDeletableArticle(Map.of(EXTERNAL_PAGE, "true"));

    newsService.deleteNews("1", identity, ARTICLE.name(), true);

    assertNoteKeptAndArticleDeleted();
  }

  @Test
  public void testDeleteReferredArticleKeepsTheNote() throws Exception {
    Identity identity = mockDeletableArticle(Map.of(NewsService.PAGE_REFERRED, "true"));

    newsService.deleteNews("1", identity, ARTICLE.name(), true);

    assertNoteKeptAndArticleDeleted();
  }

  @Test
  public void testDeleteArticlePublishedFromNoteWithoutKeepNoteDeletesTheNote() throws Exception {
    Identity identity = mockDeletableArticle(Map.of(EXTERNAL_PAGE, "true"));

    newsService.deleteNews("1", identity, ARTICLE.name(), false);

    assertNoteDeletedWithArticle();
  }

  @Test
  public void testDeleteArticleLinkedToNoNoteIgnoresKeepNote() throws Exception {
    Identity identity = mockDeletableArticle(Map.of());

    newsService.deleteNews("1", identity, ARTICLE.name(), true);

    assertNoteDeletedWithArticle();
  }

  @Test
  public void testDeleteLatestDraftIgnoresKeepNote() throws Exception {
    Identity identity = mockDeletableArticle(Map.of(EXTERNAL_PAGE, "true"));

    newsService.deleteNews("1", identity, NewsUtils.NewsObjectType.LATEST_DRAFT.name(), true);

    assertNoteDeletedWithArticle();
  }

  @Test
  public void testDeleteArticleKeepingTheNoteRemovesItsItemsAndCategories() throws Exception {
    Identity identity = mockDeletableArticle(Map.of(EXTERNAL_PAGE, "true"));
    when(categoryLinkService.getLinkedIds(org.mockito.ArgumentMatchers.argThat((CategoryObject object) -> object != null
        && NewsCategoryPlugin.OBJECT_TYPE.equals(object.getType()) && "1".equals(object.getId())))).thenReturn(List.of(3L));

    newsService.deleteNews("1", identity, ARTICLE.name(), true);

    verify(categoryLinkService).unlink(eq(3L),
                                       org.mockito.ArgumentMatchers.argThat((CategoryObject object) -> object != null
                                           && NewsCategoryPlugin.OBJECT_TYPE.equals(object.getType())
                                           && "1".equals(object.getId())));
    verify(metadataService).deleteMetadataItemsByObject(org.mockito.ArgumentMatchers.argThat(object -> object != null
        && NewsUtils.NEWS_METADATA_OBJECT_TYPE.equals(object.getType()) && "1".equals(object.getId())));
  }

  @Test
  public void testDeleteTranslatedArticleKeepingTheNoteRemovesTheTranslationMetadata() throws Exception {
    Identity identity = mockDeletableArticle(Map.of(EXTERNAL_PAGE, "true"));
    when(noteService.getPageAvailableTranslationLanguages(1L, false)).thenReturn(List.of("fr"));
    PageVersion frenchVersion = mock(PageVersion.class);
    when(frenchVersion.getId()).thenReturn("11");
    when(frenchVersion.getContent()).thenReturn("corps");
    when(noteService.getPublishedVersionByPageIdAndLang(1L, "fr")).thenReturn(frenchVersion);

    newsService.deleteNews("1", identity, ARTICLE.name(), true);

    verify(metadataService).deleteMetadataItemsByObject(org.mockito.ArgumentMatchers.argThat(object -> object != null
        && NewsService.NEWS_METADATA_PAGE_VERSION_OBJECT_TYPE.equals(object.getType()) && "11".equals(object.getId())));
    verify(indexingService).unindex(NewsIndexingServiceConnector.TYPE, "1-fr");
    // A translation's favorites are items on ("news", <page id>-<lang>)
    verify(metadataService).deleteMetadataItemsByObject(org.mockito.ArgumentMatchers.argThat(object -> object != null
        && NewsUtils.NEWS_METADATA_OBJECT_TYPE.equals(object.getType()) && "1-fr".equals(object.getId())));
    verify(noteService, never()).deleteNote(anyString(), anyString(), anyString());
  }

  /**
   * An article published to all users, deleted while its note is kept: the
   * all-users read right is taken away from the files of the note's latest
   * version and of the published version of each translation, by the update of
   * the space audience that the unpublication of an article sends.
   */
  @Test
  public void testDeleteArticlePublishedToAllKeepingTheNoteTakesAwayTheAllUsersReadRightOfItsFiles() throws Exception {
    Identity identity = mockDeletableArticle(Map.of(EXTERNAL_PAGE, "true", NewsService.NEWS_AUDIENCE, NewsUtils.ALL_NEWS_AUDIENCE));
    mockFrenchTranslation();
    // the user who deletes is neither the page's owner nor its version's author
    when(identity.getUserId()).thenReturn(KEPT_NOTE_DELETER);
    NEWS_UTILS.clearInvocations();

    newsService.deleteNews("1", identity, ARTICLE.name(), true);

    assertSpaceAudienceSentForTheKeptNoteFiles(KEPT_NOTE_DELETER);
  }

  @Test
  public void testDeleteReferredArticlePublishedToAllKeepingTheNoteTakesAwayTheAllUsersReadRightOfItsFiles() throws Exception {
    Identity identity = mockDeletableArticle(Map.of(NewsService.PAGE_REFERRED, "true",
                                                    NewsService.NEWS_AUDIENCE, NewsUtils.ALL_NEWS_AUDIENCE));
    mockFrenchTranslation();
    // the user who deletes is neither the page's owner nor its version's author
    when(identity.getUserId()).thenReturn(KEPT_NOTE_DELETER);
    NEWS_UTILS.clearInvocations();

    newsService.deleteNews("1", identity, ARTICLE.name(), true);

    assertSpaceAudienceSentForTheKeptNoteFiles(KEPT_NOTE_DELETER);
  }

  @Test
  public void testDeleteArticlePublishedToItsSpaceKeepingTheNoteSendsTheSpaceAudienceForItsFiles() throws Exception {
    Identity identity = mockDeletableArticle(Map.of(EXTERNAL_PAGE, "true",
                                                    NewsService.NEWS_AUDIENCE, NewsUtils.SPACE_NEWS_AUDIENCE));
    mockFrenchTranslation();
    // the user who deletes is neither the page's owner nor its version's author
    when(identity.getUserId()).thenReturn(KEPT_NOTE_DELETER);
    NEWS_UTILS.clearInvocations();

    newsService.deleteNews("1", identity, ARTICLE.name(), true);

    assertSpaceAudienceSentForTheKeptNoteFiles(KEPT_NOTE_DELETER);
  }

  private void mockFrenchTranslation() {
    when(noteService.getPageAvailableTranslationLanguages(1L, false)).thenReturn(List.of("fr"));
    PageVersion frenchVersion = mock(PageVersion.class);
    when(frenchVersion.getId()).thenReturn("11");
    when(frenchVersion.getContent()).thenReturn("corps");
    // the translation's own author, who must not decide for its files when a user deletes the article
    when(frenchVersion.getAuthor()).thenReturn("mary");
    when(noteService.getPublishedVersionByPageIdAndLang(1L, "fr")).thenReturn(frenchVersion);
  }

  private void assertSpaceAudienceSentForTheKeptNoteFiles(String deleter) {
    @SuppressWarnings("unchecked")
    ArgumentCaptor<Map<String, Object>> eventData = ArgumentCaptor.forClass(Map.class);
    NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.UPDATE_CONTENT_PERMISSIONS), any(), eventData.capture()),
                      atLeast(0));
    assertEquals("one update for the note and one for its translation", 2, eventData.getAllValues().size());
    Space space = spaceService.getSpaceById("1");
    Map<String, Object> note = eventData.getAllValues().get(0);
    assertEquals("WIKI_PAGE_VERSIONS", note.get("entityType"));
    assertEquals("10", note.get("entityId"));
    assertEquals("content", note.get("content"));
    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, note.get("audience"));
    assertEquals(List.of(space), note.get("spaces"));
    assertEquals("the update for the note's files carries the deleting user",
                 deleter,
                 note.get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
    Map<String, Object> translation = eventData.getAllValues().get(1);
    assertEquals("WIKI_PAGE_VERSIONS", translation.get("entityType"));
    assertEquals("11", translation.get("entityId"));
    assertEquals("corps", translation.get("content"));
    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, translation.get("audience"));
    assertEquals(List.of(space), translation.get("spaces"));
    assertEquals("the update for the translation's files carries the deleting user",
                 deleter,
                 translation.get(NewsUtils.UPDATE_CONTENT_PERMISSIONS_USER));
    // the note is kept, not deleted
    verify(noteService, never()).deleteNote(anyString(), anyString(), anyString());
  }

  @Test
  public void testIsArticlePage() {
    when(metadataService.getMetadataItemsByMetadataAndObject(eq(NewsService.NEWS_METADATA_KEY),
                                                             org.mockito.ArgumentMatchers.argThat(object -> object != null
                                                                 && NewsService.NEWS_METADATA_PAGE_OBJECT_TYPE.equals(object.getType())
                                                                 && "1".equals(object.getId()))))
                                                                                                   .thenReturn(List.of(mock(MetadataItem.class)));
    assertTrue(newsService.isArticlePage("1"));
    assertFalse(newsService.isArticlePage("2"));
    assertFalse(newsService.isArticlePage("draft"));
  }

  private void assertNoteKeptAndArticleDeleted() throws Exception {
    verify(noteService, never()).deleteNote(anyString(), anyString(), anyString());
    verify(noteService, never()).getLatestDraftOfPage(any(Page.class));
    verify(activityManager).deleteActivity("1");
    verify(metadataService).deleteMetadataItemsByObject(org.mockito.ArgumentMatchers.argThat(object -> object != null
        && NewsService.NEWS_METADATA_PAGE_OBJECT_TYPE.equals(object.getType()) && "1".equals(object.getId())));
    verify(metadataService).deleteMetadataItemsByObject(org.mockito.ArgumentMatchers.argThat(object -> object != null
        && NewsService.NEWS_METADATA_PAGE_VERSION_OBJECT_TYPE.equals(object.getType()) && "10".equals(object.getId())));
    verify(indexingService).unindex(NewsIndexingServiceConnector.TYPE, "1");
    verify(indexingService).reindex(WikiPageIndexingServiceConnector.TYPE, "1");
    // Targets, favorites and tags are all items on ("news", <page id>)
    verify(metadataService).deleteMetadataItemsByObject(org.mockito.ArgumentMatchers.argThat(object -> object != null
        && NewsUtils.NEWS_METADATA_OBJECT_TYPE.equals(object.getType()) && "1".equals(object.getId())));
    // The article's unsaved edits stay as the note's drafts, without their
    // latest-draft items, which the Drafts list reads with the article
    verify(metadataService).deleteMetadataItemsByParentObject(org.mockito.ArgumentMatchers.argThat(object -> object != null
        && NewsService.NEWS_METADATA_LATEST_DRAFT_OBJECT_TYPE.equals(object.getType()) && "1".equals(object.getParentId())));
    verify(noteService, never()).removeDraftById(anyString());
  }

  private void assertNoteDeletedWithArticle() {
    verify(noteService).deleteNote("group", "/space/groupId", "news");
    verify(activityManager).deleteActivity("1");
    verify(indexingService).unindex(NewsIndexingServiceConnector.TYPE, "1");
    verify(indexingService, never()).reindex(eq(WikiPageIndexingServiceConnector.TYPE), anyString());
  }

  private Identity mockDeletableArticle(Map<String, String> linkProperties) throws Exception {
    Page existingPage = mock(Page.class);
    when(noteService.getNoteById(anyString())).thenReturn(existingPage);
    when(existingPage.getId()).thenReturn("1");
    when(existingPage.getWikiOwner()).thenReturn("/space/groupId");
    when(existingPage.getWikiType()).thenReturn("group");
    when(existingPage.getName()).thenReturn("news");
    when(existingPage.getOwner()).thenReturn("john");
    when(existingPage.isDeleted()).thenReturn(false);

    MetadataItem metadataItem = mock(MetadataItem.class);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(metadataItem));
    Map<String, String> properties = new HashMap<>(linkProperties);
    properties.put(NEWS_ACTIVITIES, "1:1;");
    when(metadataItem.getProperties()).thenReturn(properties);
    mockSpace();
    Identity identity = mockIdentity();
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(new org.exoplatform.social.core.identity.model.Identity("1"));
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(anyString(), any(Identity.class))).thenReturn(false);
    when(newsTargetingService.getTargetsByNews(any(News.class))).thenReturn(null);
    when(spaceService.isSuperManager(any(Space.class), anyString())).thenReturn(true);
    when(spaceService.isMember(anyString(), anyString())).thenReturn(true);

    PageVersion pageVersion = mock(PageVersion.class);
    when(pageVersion.getId()).thenReturn("10");
    when(pageVersion.getAuthor()).thenReturn("john");
    when(pageVersion.getUpdatedDate()).thenReturn(new Date());
    when(pageVersion.getAuthorFullName()).thenReturn("full name");
    when(pageVersion.getContent()).thenReturn("content");
    COMMONS_UTILS.when(CommonsUtils::getCurrentPortalOwner).thenReturn("dw");
    MENTION_UTILS.when(() -> MentionUtils.substituteUsernames(anyString(), anyString())).thenReturn("content");
    MENTION_UTILS.when(() -> MentionUtils.substituteRoleWithLocale(anyString(), any())).thenReturn("content");
    when(noteService.getPublishedVersionByPageIdAndLang(1L, null)).thenReturn(pageVersion);
    when(noteService.deleteNote("group", "/space/groupId", "news")).thenReturn(true);
    return identity;
  }

  @Test
  public void testScheduleNews() throws Exception {
    Space space = mockSpace();
    Identity identity = mockIdentity();
    when(spaceService.isMember(space, identity.getUserId())).thenReturn(true);
    when(spaceService.isManager(space, identity.getUserId())).thenReturn(true);
    MetadataItem metadataItem = mock(MetadataItem.class);
    List<MetadataItem> metadataItems = new ArrayList<>();
    metadataItems.add(metadataItem);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(metadataItems);
    Map<String, String> properties = new HashMap<>();
    when(metadataItem.getProperties()).thenReturn(properties);

    Wiki wiki = mock(Wiki.class);
    when(wikiService.getWikiByTypeAndOwner(anyString(), anyString())).thenReturn(wiki);
    org.exoplatform.wiki.model.Page rootPage = mock(org.exoplatform.wiki.model.Page.class);
    when(rootPage.getName()).thenReturn(NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME);
    when(rootPage.getId()).thenReturn("1");
    when(noteService.getNoteOfNoteBookByName("group",
                                             space.getGroupId(),
                                             NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME)).thenReturn(rootPage);

    News newsArticle = new News();
    newsArticle.setOwner("john");
    newsArticle.setTitle("news article");
    newsArticle.setBody("news body");
    newsArticle.setPublicationState("staged");
    newsArticle.setId("1");
    newsArticle.setSpaceId("1");
    newsArticle.setPublished(false);
    newsArticle.setSchedulePostDate("30/05/2024 08:00:00");

    org.exoplatform.social.core.identity.model.Identity identity1 =
                                                                  mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(identity1);
    when(identity1.getId()).thenReturn("1");

    newsService.scheduleNews(newsArticle, identity, DRAFT);
    verify(noteService, times(1)).createNote(any(Wiki.class), anyString(), any(Page.class), any(Identity.class), anyBoolean());
  }

  /**
   * Every schedule is broadcast, with the scheduled article: the Forms index
   * refreshes a staged article's keys on it. Mutant: the broadcast removed
   * fails it.
   */
  @Test
  public void testScheduleNewsBroadcastsTheSchedule() throws Exception {
    NEWS_UTILS.clearInvocations();
    Space space = mockSpace();
    Identity identity = mockIdentity();
    when(spaceService.isManager(space, "john")).thenReturn(true);
    mockArticlePageCreation(space, "11");
    News article = newArticle("5");
    article.setPublicationState(NewsService.STAGED);

    newsService.scheduleNews(article, identity, DRAFT);

    ArgumentCaptor<News> scheduled = ArgumentCaptor.forClass(News.class);
    NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.SCHEDULE_NEWS), eq("john"), scheduled.capture()));
    assertEquals("11", scheduled.getValue().getId());
  }

  @Test
  public void testGetScheduledArticles() throws Exception {
    mockUserWhoCanSchedule(johnIdentity);
    NewsFilter newsFilter = new NewsFilter();
    newsFilter.setScheduledNews(true);
    Map<String, String> properties = new HashMap<>();
    Map<String, String> properties2 = new HashMap<>();
    properties.put(NEWS_PUBLICATION_STATE, "staged");
    properties.put(NEWS_DELETED, String.valueOf(false));
    MetadataItem metadataItem = mock(MetadataItem.class);
    MetadataItem metadataItem2 = mock(MetadataItem.class);
    properties2.put(UNPUBLISH_SCHEDULED, "true");
    properties2.put(NEWS_DELETED, String.valueOf(false));
    List<MetadataItem> metadataItems = List.of(metadataItem, metadataItem2);
    when(metadataItem.getObjectId()).thenReturn("1");
    when(metadataItem.getProperties()).thenReturn(properties);
    when(metadataItem2.getObjectId()).thenReturn("2");
    when(metadataItem2.getProperties()).thenReturn(properties2);

    mockBuildArticle(metadataItems);
    when(spaceService.isMember(any(Space.class), anyString())).thenReturn(true);
    when(spaceService.isManager(any(Space.class), anyString())).thenReturn(true);

    List<News> newsList = newsService.getNews(newsFilter, johnIdentity);
    assertNotNull(newsList);
    assertEquals(newsList.size(), 2);
  }

  @Test
  public void searchNews() throws Exception {
    List<NewsESSearchResult> results = new ArrayList<>();
    NewsESSearchResult newsESSearchResult = new NewsESSearchResult();
    newsESSearchResult.setId("1");
    results.add(newsESSearchResult);
    when(newsSearchConnector.search(any(), any())).thenReturn(results);
    Map<String, String> properties = new HashMap<>();
    properties.put(NEWS_PUBLICATION_STATE, "staged");
    properties.put(NEWS_DELETED, String.valueOf(false));
    MetadataItem metadataItem = mock(MetadataItem.class);
    List<MetadataItem> metadataItems = List.of(metadataItem);
    when(metadataItem.getObjectId()).thenReturn("1");
    when(metadataItem.getProperties()).thenReturn(properties);
    mockBuildArticle(metadataItems);
    org.exoplatform.social.core.identity.model.Identity currentIdentity =
                                                                        mock(org.exoplatform.social.core.identity.model.Identity.class);
    List<News> news = newsService.searchNews(new NewsFilter(), currentIdentity);
    assertNotNull(news);
    assertEquals(news.size(), 1);
  }

  /**
   * EXO-93812: under the scheduled filter a text search lists only the scheduled
   * articles (staged, or with a scheduled unpublish); without it a posted article stays listed.
   */
  @Test
  public void searchNewsUnderScheduledFilterKeepsOnlyScheduledArticles() throws Exception {
    NewsESSearchResult result = new NewsESSearchResult();
    result.setId("1");
    when(newsSearchConnector.search(any(), any())).thenReturn(List.of(result));
    MetadataItem metadataItem = mock(MetadataItem.class);
    when(metadataItem.getObjectId()).thenReturn("1");
    when(metadataItem.getProperties()).thenReturn(Map.of(NEWS_PUBLICATION_STATE, "posted", NEWS_DELETED, String.valueOf(false)));
    mockBuildArticle(List.of(metadataItem));
    // after mockBuildArticle, whose stub answers john for any name
    org.exoplatform.social.core.identity.model.Identity currentIdentity = mockSearcherWhoCanSchedule();

    NewsFilter scheduledFilter = new NewsFilter();
    scheduledFilter.setScheduledNews(true);
    assertEquals(0, newsService.searchNews(scheduledFilter, currentIdentity).size());
    assertEquals(1, newsService.searchNews(new NewsFilter(), currentIdentity).size());
  }

  @Test
  public void searchNewsUnderScheduledFilterListsPostedArticleWithScheduledUnpublish() throws Exception {
    NewsESSearchResult result = new NewsESSearchResult();
    result.setId("1");
    when(newsSearchConnector.search(any(), any())).thenReturn(List.of(result));
    MetadataItem metadataItem = mock(MetadataItem.class);
    when(metadataItem.getObjectId()).thenReturn("1");
    when(metadataItem.getProperties()).thenReturn(Map.of(NEWS_PUBLICATION_STATE,
                                                         "posted",
                                                         NEWS_DELETED,
                                                         String.valueOf(false),
                                                         UNPUBLISH_SCHEDULED_DATE,
                                                         "2026-12-01 08:00:00"));
    mockBuildArticle(List.of(metadataItem));
    // after mockBuildArticle, whose stub answers john for any name
    org.exoplatform.social.core.identity.model.Identity currentIdentity = mockSearcherWhoCanSchedule();

    NewsFilter scheduledFilter = new NewsFilter();
    scheduledFilter.setScheduledNews(true);
    assertEquals(1, newsService.searchNews(scheduledFilter, currentIdentity).size());
  }

  @Test
  public void searchNewsUnderScheduledFilterListsStagedArticle() throws Exception {
    NewsESSearchResult result = new NewsESSearchResult();
    result.setId("1");
    when(newsSearchConnector.search(any(), any())).thenReturn(List.of(result));
    MetadataItem metadataItem = mock(MetadataItem.class);
    when(metadataItem.getObjectId()).thenReturn("1");
    when(metadataItem.getProperties()).thenReturn(Map.of(NEWS_PUBLICATION_STATE, "staged", NEWS_DELETED, String.valueOf(false)));
    mockBuildArticle(List.of(metadataItem));
    // after mockBuildArticle, whose stub answers john for any name
    org.exoplatform.social.core.identity.model.Identity currentIdentity = mockSearcherWhoCanSchedule();

    NewsFilter scheduledFilter = new NewsFilter();
    scheduledFilter.setScheduledNews(true);
    assertEquals(1, newsService.searchNews(scheduledFilter, currentIdentity).size());
  }

  @Test
  public void searchNewsUnderScheduledFilterDropsArticlesTheUserCannotSchedule() throws Exception {
    NewsESSearchResult result = new NewsESSearchResult();
    result.setId("1");
    when(newsSearchConnector.search(any(), any())).thenReturn(List.of(result));
    MetadataItem metadataItem = mock(MetadataItem.class);
    when(metadataItem.getObjectId()).thenReturn("1");
    when(metadataItem.getProperties()).thenReturn(Map.of(NEWS_PUBLICATION_STATE, "staged", NEWS_DELETED, String.valueOf(false)));
    mockBuildArticle(List.of(metadataItem));
    when(spaceService.isSuperManager(anyString())).thenReturn(false);
    // the searcher, mary, cannot schedule, while the articles' author, john, can
    Identity searcher = mock(Identity.class);
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity("mary")).thenReturn(searcher);
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(nullable(String.class), eq(searcher))).thenReturn(false);
    Identity author = mock(Identity.class);
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity("john")).thenReturn(author);
    mockUserWhoCanSchedule(author);
    org.exoplatform.social.core.identity.model.Identity currentIdentity =
                                                                        mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(currentIdentity.getRemoteId()).thenReturn("mary");

    NewsFilter scheduledFilter = new NewsFilter();
    scheduledFilter.setScheduledNews(true);
    assertEquals(0, newsService.searchNews(scheduledFilter, currentIdentity).size());
  }

  @Test
  public void searchNewsOnlyBuildsFilteredNewsIds() throws Exception {
    NewsESSearchResult matchingResult = new NewsESSearchResult();
    matchingResult.setId("1");
    NewsESSearchResult excludedResult = new NewsESSearchResult();
    excludedResult.setId("2");
    when(newsSearchConnector.search(any(), any())).thenReturn(List.of(matchingResult, excludedResult));
    MetadataItem metadataItem = mock(MetadataItem.class);
    when(metadataItem.getObjectId()).thenReturn("1");
    when(metadataItem.getProperties()).thenReturn(Map.of(NEWS_PUBLICATION_STATE, "staged", NEWS_DELETED, String.valueOf(false)));
    mockBuildArticle(List.of(metadataItem));
    org.exoplatform.social.core.identity.model.Identity currentIdentity =
                                                                        mock(org.exoplatform.social.core.identity.model.Identity.class);

    NewsFilter newsFilter = new NewsFilter();
    newsFilter.setNewsIds(Set.of("1"));
    List<News> news = newsService.searchNews(newsFilter, currentIdentity);

    assertNotNull(news);
    assertEquals(1, news.size());
    verify(noteService, never()).getNoteById("2");
  }

  @Test
  public void testUnScheduleNews() throws Exception {
    NewsFilter newsFilter = new NewsFilter();
    newsFilter.setScheduledNews(true);
    Map<String, String> properties = new HashMap<>();
    properties.put(SCHEDULE_POST_DATE, "05/05/2024 08:00:00 +0100");
    MetadataItem metadataItem = mock(MetadataItem.class);
    List<MetadataItem> metadataItems = List.of(metadataItem);
    when(metadataItem.getProperties()).thenReturn(properties);

    mockBuildArticle(metadataItems);
    Space space = mockSpace();
    when(space.getGroupId()).thenReturn("/spaces/test");
    Wiki wiki = mock(Wiki.class);
    when(wikiService.getWikiByTypeAndOwner(anyString(), anyString())).thenReturn(wiki);
    org.exoplatform.wiki.model.Page rootPage = mock(org.exoplatform.wiki.model.Page.class);
    when(rootPage.getName()).thenReturn(NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME);
    when(rootPage.getId()).thenReturn("1");
    when(noteService.getNoteOfNoteBookByName("group",
                                             space.getGroupId(),
                                             NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME)).thenReturn(rootPage);

    News newsArticle = mock(News.class);
    when(newsArticle.getId()).thenReturn("1");
    when(newsArticle.getBody()).thenReturn("body");
    when(newsArticle.getPublicationState()).thenReturn("staged");
    when(newsArticle.getProperties()).thenReturn(new NotePageProperties());

    DraftPage draftPage = mock(DraftPage.class);
    when(draftPage.getUpdatedDate()).thenReturn(new Date());
    when(draftPage.getCreatedDate()).thenReturn(new Date());
    when(draftPage.getAuthor()).thenReturn("john");
    when(draftPage.getId()).thenReturn("1");
    when(noteService.createDraftForNewPage(any(DraftPage.class), anyLong(), anyLong())).thenReturn(draftPage);

    org.exoplatform.social.core.identity.model.Identity identity1 =
                                                                  mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(identity1);
    when(identity1.getId()).thenReturn("1");

    newsService.unScheduleNews(newsArticle, space, "john");

    verify(noteService, times(1)).createDraftForNewPage(any(DraftPage.class), anyLong(), anyLong());
    verify(noteService, times(1)).deleteNote(anyString(), anyString(), anyString());

    clearInvocations(noteService);
    properties.put(EXTERNAL_PAGE, "true");
    newsService.unScheduleNews(newsArticle, space, "john");
    verify(noteService, times(0)).createDraftForNewPage(any(DraftPage.class), anyLong(), anyLong());
    verify(noteService, times(0)).deleteNote(anyString(), anyString(), anyString());
    verify(metadataService, times(2)).deleteMetadataItemsByObject(any());
  }

  @Test
  public void testUnScheduleNewsKeepsTheStoredMentions() throws Exception {
    NewsFilter newsFilter = new NewsFilter();
    newsFilter.setScheduledNews(true);
    Map<String, String> properties = new HashMap<>();
    properties.put(SCHEDULE_POST_DATE, "05/05/2024 08:00:00 +0100");
    MetadataItem metadataItem = mock(MetadataItem.class);
    List<MetadataItem> metadataItems = List.of(metadataItem);
    when(metadataItem.getProperties()).thenReturn(properties);

    mockBuildArticle(metadataItems);
    Space space = mockSpace();
    when(space.getGroupId()).thenReturn("/spaces/test");
    Wiki wiki = mock(Wiki.class);
    when(wikiService.getWikiByTypeAndOwner(anyString(), anyString())).thenReturn(wiki);
    org.exoplatform.wiki.model.Page rootPage = mock(org.exoplatform.wiki.model.Page.class);
    when(rootPage.getName()).thenReturn(NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME);
    when(rootPage.getId()).thenReturn("1");
    when(noteService.getNoteOfNoteBookByName("group",
                                             space.getGroupId(),
                                             NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME)).thenReturn(rootPage);

    News newsArticle = new News();
    newsArticle.setId("1");
    newsArticle.setSpaceId("1");
    newsArticle.setPublicationState("staged");
    newsArticle.setProperties(new NotePageProperties());

    DraftPage draftPage = mock(DraftPage.class);
    when(draftPage.getUpdatedDate()).thenReturn(new Date());
    when(draftPage.getCreatedDate()).thenReturn(new Date());
    when(draftPage.getAuthor()).thenReturn("john");
    when(draftPage.getContent()).thenReturn("created draft");
    when(draftPage.getId()).thenReturn("1");
    when(noteService.createDraftForNewPage(any(DraftPage.class), anyLong(), anyLong())).thenReturn(draftPage);

    org.exoplatform.social.core.identity.model.Identity identity1 =
                                                                  mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(identity1);
    when(identity1.getId()).thenReturn("1");

    // as the article is read: its links in the body, its mentions in the
    // original body
    News storedArticle = new News();
    storedArticle.setId("1");
    storedArticle.setSpaceId("1");
    storedArticle.setAuthor("john");
    storedArticle.setTitle("title");
    storedArticle.setBody("hello <a href=\"/profile/demo\" class=\"user-suggester\">Demo</a>");
    storedArticle.setOriginalBody("hello @demo");
    storedArticle.setPublicationState("staged");
    NewsService service = spy(newsService);
    doReturn(storedArticle).when(service).getNewsArticleById("1");
    doNothing().when(service).deleteArticle(any(News.class), anyString());

    service.unScheduleNews(newsArticle, space, "john");

    ArgumentCaptor<DraftPage> createdDraft = ArgumentCaptor.forClass(DraftPage.class);
    verify(noteService).createDraftForNewPage(createdDraft.capture(), anyLong(), anyLong());
    assertEquals("The draft keeps the mentions of the article", "hello @demo", createdDraft.getValue().getContent());
  }

  @Test
  public void testCreateNewsUnschedulingRefusesAnArticleOfAnotherSpace() throws Exception {
    Identity identity = scheduleRequestIdentity(true);
    NewsService service = spyReadingStoredArticle(storedScheduledArticle("2", "john"));

    assertScheduleRequestRefused(service, identity, scheduleRequest(DRAFT));
  }

  @Test
  public void testCreateNewsUnschedulingRefusesAnArticleTheUserCannotSchedule() throws Exception {
    Identity identity = scheduleRequestIdentity(false);
    NewsService service = spyReadingStoredArticle(storedScheduledArticle("1", "mary"));

    assertScheduleRequestRefused(service, identity, scheduleRequest(DRAFT));
  }

  @Test
  public void testCreateNewsUnschedulingRefusesAnIdThatNamesNoArticle() throws Exception {
    Identity identity = scheduleRequestIdentity(true);
    NewsService service = spyReadingStoredArticle(null);

    assertScheduleRequestRefused(service, identity, scheduleRequest(DRAFT));
  }

  @Test
  public void testCreateNewsUnschedulingActsOnAnArticleItsEditorCanSchedule() throws Exception {
    Identity identity = scheduleRequestIdentity(false);
    NewsService service = spyReadingStoredArticle(storedScheduledArticle("1", "john"));
    News draft = new News();
    doReturn(draft).when(service).unScheduleNews(any(News.class), any(Space.class), eq("john"));

    assertSame(draft, service.createNews(scheduleRequest(DRAFT), identity));
    verify(service, times(1)).unScheduleNews(any(News.class), any(Space.class), eq("john"));
  }

  @Test
  public void testCreateNewsUnschedulingActsOnAnArticleItsSpacePublisherCanSchedule() throws Exception {
    Identity identity = scheduleRequestIdentity(true);
    NewsService service = spyReadingStoredArticle(storedScheduledArticle("1", "mary"));
    News draft = new News();
    doReturn(draft).when(service).unScheduleNews(any(News.class), any(Space.class), eq("john"));

    assertSame(draft, service.createNews(scheduleRequest(DRAFT), identity));
    verify(service, times(1)).unScheduleNews(any(News.class), any(Space.class), eq("john"));
  }

  @Test
  public void testCreateNewsUnschedulingActsOnAnExternalPageArticleItsRedactorCanSchedule() throws Exception {
    Identity identity = scheduleRequestIdentity(false);
    News stored = storedScheduledArticle("1", "mary");
    stored.setFromExternalPage(true);
    NewsService service = spyReadingStoredArticle(stored);
    News draft = new News();
    doReturn(draft).when(service).unScheduleNews(any(News.class), any(Space.class), eq("john"));

    assertSame(draft, service.createNews(scheduleRequest(DRAFT), identity));
    verify(service, times(1)).unScheduleNews(any(News.class), any(Space.class), eq("john"));
  }

  @Test
  public void testCreateNewsUnschedulingRefusesAnArticleThatIsNotScheduled() throws Exception {
    Identity identity = scheduleRequestIdentity(true);
    News stored = storedScheduledArticle("1", "john");
    stored.setPublicationState(POSTED);
    NewsService service = spyReadingStoredArticle(stored);

    assertScheduleRequestRefused(service, identity, scheduleRequest(DRAFT));
  }

  @Test
  public void testCreateNewsPostingNowRefusesAnArticleOfAnotherSpace() throws Exception {
    Identity identity = scheduleRequestIdentity(true);
    NewsService service = spyReadingStoredArticle(storedScheduledArticle("2", "john"));

    assertScheduleRequestRefused(service, identity, scheduleRequest(POSTED));
  }

  @Test
  public void testCreateNewsPostingNowRefusesAnArticleTheUserCannotSchedule() throws Exception {
    Identity identity = scheduleRequestIdentity(false);
    NewsService service = spyReadingStoredArticle(storedScheduledArticle("1", "mary"));

    assertScheduleRequestRefused(service, identity, scheduleRequest(POSTED));
  }

  @Test
  public void testCreateNewsPostingNowRefusesAnIdThatNamesNoArticle() throws Exception {
    Identity identity = scheduleRequestIdentity(true);
    NewsService service = spyReadingStoredArticle(null);

    assertScheduleRequestRefused(service, identity, scheduleRequest(POSTED));
  }

  @Test
  public void testCreateNewsPostingNowActsOnAnArticleItsEditorCanSchedule() throws Exception {
    Identity identity = scheduleRequestIdentity(false);
    NewsService service = spyReadingStoredArticle(storedScheduledArticle("1", "john"));
    News posted = new News();
    doReturn(posted).when(service).postNews(any(News.class), eq("john"));

    assertSame(posted, service.createNews(scheduleRequest(POSTED), identity));
    verify(service, times(1)).postNews(any(News.class), eq("john"));
  }

  @Test
  public void testCreateNewsPostingNowRefusesAnArticleThatIsNotScheduled() throws Exception {
    Identity identity = scheduleRequestIdentity(true);
    News stored = storedScheduledArticle("1", "john");
    stored.setPublicationState(POSTED);
    NewsService service = spyReadingStoredArticle(stored);

    assertScheduleRequestRefused(service, identity, scheduleRequest(POSTED));
  }

  @Test
  public void testCreateNewsByAUserWhoCannotCreateNeverReadsTheArticleItsIdNames() throws Exception {
    mockSpace();
    Identity identity = mockIdentity();
    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(false);
    NewsService service = spyReadingStoredArticle(storedScheduledArticle("1", "john"));

    assertNull(service.createNews(scheduleRequest(DRAFT), identity));

    verify(service, never()).getNewsArticleById(nullable(String.class));
    verify(service, never()).unScheduleNews(any(News.class), any(Space.class), anyString());
  }

  @Test
  public void testCreateNewsUnschedulingMakesTheDraftOfTheStoredArticleWhateverTheRequestCarries() throws Exception {
    Identity identity = scheduleRequestIdentity(false);
    News stored = storedScheduledArticle("1", "john");
    stored.setAuthor("mary");
    stored.setTitle("stored title");
    stored.setBody("displayed body");
    stored.setOriginalBody("stored body");
    NewsService service = spyReadingStoredArticle(stored);
    News draft = new News();
    draft.setId("50");
    doReturn(draft).when(service)
                   .createDraftArticleForNewPage(any(News.class), anyString(), eq("john"), anyLong(), nullable(String.class));
    doNothing().when(service).deleteArticle(any(News.class), eq("john"));
    PageVersion pageVersion = mock(PageVersion.class);
    when(pageVersion.getId()).thenReturn("70");
    when(noteService.getPublishedVersionByPageIdAndLang(9L, null)).thenReturn(pageVersion);
    News request = scheduleRequest(DRAFT);
    request.setAuthor("mallory");

    service.createNews(request, identity);

    ArgumentCaptor<News> madeDraft = ArgumentCaptor.forClass(News.class);
    verify(service, times(1)).createDraftArticleForNewPage(madeDraft.capture(),
                                                           anyString(),
                                                           eq("john"),
                                                           anyLong(),
                                                           nullable(String.class));
    assertEquals("mary", madeDraft.getValue().getAuthor());
    assertEquals("stored title", madeDraft.getValue().getTitle());
    assertEquals("stored body", madeDraft.getValue().getBody());
    // The stored scheduled article is the one that is replaced by the draft
    verify(service, times(1)).deleteArticle(stored, "john");
  }

  @Test
  public void testCreateNewsPostingNowPostsTheStoredArticleWithTheRequestPublicationSettings() throws Exception {
    Identity identity = scheduleRequestIdentity(true);
    News stored = storedScheduledArticle("1", "john");
    stored.setAuthor("mary");
    stored.setTitle("stored title");
    stored.setBody("stored body");
    NewsService service = spyReadingStoredArticle(stored);
    News posted = new News();
    doReturn(posted).when(service).postNews(any(News.class), eq("john"));
    News request = scheduleRequest(POSTED);
    request.setAuthor("mallory");
    request.setTargetPageId("77");
    request.setPublished(true);
    request.setActivityPosted(true);
    request.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);
    request.setCategories(List.of(3L, 4L));
    List<ArticleTarget> targets = List.of(new ArticleTarget("sliderNews", 0L));
    request.setTargets(targets);

    assertSame(posted, service.createNews(request, identity));

    ArgumentCaptor<News> postedArticle = ArgumentCaptor.forClass(News.class);
    verify(service, times(1)).postNews(postedArticle.capture(), eq("john"));
    assertSame(stored, postedArticle.getValue());
    // What identifies and fills the article is the stored one
    assertEquals("mary", postedArticle.getValue().getAuthor());
    assertEquals("stored title", postedArticle.getValue().getTitle());
    assertEquals("stored body", postedArticle.getValue().getBody());
    assertNull(postedArticle.getValue().getTargetPageId());
    // Only the publication settings come from the request
    assertTrue(postedArticle.getValue().isPublished());
    assertTrue(postedArticle.getValue().isActivityPosted());
    assertEquals(NewsUtils.ALL_NEWS_AUDIENCE, postedArticle.getValue().getAudience());
    assertEquals(List.of(3L, 4L), postedArticle.getValue().getCategories());
    assertEquals(targets, postedArticle.getValue().getTargets());
  }

  @Test
  public void testCreateNewsPostingNowAttributesTheActivityAndTheEventToTheStoredArticle() throws Exception {
    Identity identity = scheduleRequestIdentity(false);
    News stored = storedScheduledArticle("1", "john");
    stored.setAuthor("mary");
    stored.setTitle("stored title");
    stored.setBody("stored body");
    NewsService service = spyReadingStoredArticle(stored);
    Map<String, String> metadataProperties = new HashMap<>();
    metadataProperties.put(NEWS_PUBLICATION_STATE, "staged");
    metadataProperties.put(SCHEDULE_POST_DATE, "2030-01-01T10:00:00.000Z");
    MetadataItem metadataItem = mock(MetadataItem.class);
    when(metadataItem.getProperties()).thenReturn(metadataProperties);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(NewsPageObject.class))).thenReturn(List.of(metadataItem));
    when(identityManager.getOrCreateUserIdentity("mary")).thenReturn(new org.exoplatform.social.core.identity.model.Identity("20"));
    when(identityManager.getOrCreateUserIdentity("mallory")).thenReturn(new org.exoplatform.social.core.identity.model.Identity("30"));
    News request = scheduleRequest(POSTED);
    request.setAuthor("mallory");
    request.setActivityPosted(true);
    NEWS_UTILS.clearInvocations();

    News posted = service.createNews(request, identity);

    assertSame(stored, posted);
    assertEquals(POSTED, posted.getPublicationState());
    assertEquals("mary", posted.getAuthor());
    assertEquals("stored title", posted.getTitle());
    assertEquals(POSTED, metadataProperties.get(NEWS_PUBLICATION_STATE));
    assertFalse(metadataProperties.containsKey(SCHEDULE_POST_DATE));
    verify(metadataService, times(1)).updateMetadataItem(metadataItem, 20L, false);
    ArgumentCaptor<ExoSocialActivity> activity = ArgumentCaptor.forClass(ExoSocialActivity.class);
    verify(activityManager, times(1)).saveActivityNoReturn(any(), activity.capture());
    assertEquals("stored title", activity.getValue().getTitle());
    assertEquals("20", activity.getValue().getUserId());
    assertEquals("9", activity.getValue().getTemplateParams().get(NewsService.NEWS_ID));
    // The request's setting of the stream post still applies
    assertFalse(activity.getValue().isHidden());
    NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.POST_NEWS), eq("mary"), same(posted)), times(1));
    NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.POST_NEWS), eq("mallory"), any()), never());
    // The user who posts it is the one the poster-based notifications and events name
    NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.CREATE_PUBLISH_CONTENT), eq("john"), any()), times(1));
  }

  private Identity scheduleRequestIdentity(boolean canPublish) {
    mockSpace();
    Identity identity = mockIdentity();
    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(nullable(String.class), any())).thenReturn(canPublish);
    return identity;
  }

  private NewsService spyReadingStoredArticle(News storedArticle) {
    NewsService service = spy(newsService);
    doReturn(storedArticle).when(service).getNewsArticleById("9");
    return service;
  }

  private News storedScheduledArticle(String spaceId, String owner) {
    News stored = new News();
    stored.setId("9");
    stored.setSpaceId(spaceId);
    stored.setOwner(owner);
    stored.setPublicationState("staged");
    return stored;
  }

  private News scheduleRequest(String publicationState) {
    News request = new News();
    request.setId("9");
    request.setSpaceId("1");
    request.setAuthor("john");
    request.setTitle("request title");
    request.setBody("request body");
    request.setPublicationState(publicationState);
    request.setSchedulePostDate("0");
    return request;
  }

  private void assertScheduleRequestRefused(NewsService service, Identity identity, News request) throws Exception {
    assertThrows(IllegalAccessException.class, () -> service.createNews(request, identity));

    verify(service, never()).unScheduleNews(any(News.class), any(Space.class), anyString());
    verify(service, never()).postNews(any(News.class), anyString());
    verify(noteService, never()).deleteNote(anyString(), anyString(), anyString());
    verify(noteService, never()).createDraftForNewPage(any(DraftPage.class), anyLong(), anyLong());
    verify(metadataService, never()).updateMetadataItem(any(MetadataItem.class), anyLong(), anyBoolean());
  }

  @Test
  public void testAddNewsArticleTranslation() throws Exception {
    // Given
    Page existingPage = mock(Page.class);
    when(noteService.getNoteById(anyString())).thenReturn(existingPage);
    when(existingPage.getId()).thenReturn("1");
    when(existingPage.getWikiOwner()).thenReturn("/space/groupId");

    MetadataItem metadataItem = mock(MetadataItem.class);
    List<MetadataItem> metadataItems = new ArrayList<>();
    metadataItems.add(metadataItem);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(metadataItems);
    Map<String, String> properties = new HashMap<>();
    when(metadataItem.getProperties()).thenReturn(properties);
    mockBuildArticle(metadataItems);

    mockSpace();

    Identity identity = mockIdentity();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(anyString(), any(Identity.class))).thenReturn(false);
    NEWS_UTILS.when(() -> NewsUtils.processMentions(anyString(), any())).thenReturn(new HashSet<>());
    when(newsTargetingService.getTargetsByNews(any(News.class))).thenReturn(null);

    DraftPage draftPage = mock(DraftPage.class);

    when(draftPage.getId()).thenReturn("1");

    PageVersion pageVersion = mock(PageVersion.class);
    when(noteService.getPublishedVersionByPageIdAndLang(1L, "fr")).thenReturn(pageVersion);
    when(noteService.getLatestDraftPageByUserAndTargetPageAndLang(anyLong(),
                                                                  anyString(),
                                                                  anyString())).thenReturn(draftPage);

    when(existingPage.getAuthor()).thenReturn("john");
    when(pageVersion.getAuthor()).thenReturn("john");
    when(pageVersion.getUpdatedDate()).thenReturn(new Date());
    when(pageVersion.getAuthorFullName()).thenReturn("full name");
    when(pageVersion.getContent()).thenReturn("content");

    News news = new News();
    news.setAuthor("john");
    news.setTitle("new draft title");
    news.setBody("draft body");
    news.setId("1");
    news.setPublicationState(POSTED);
    news.setSpaceId("1");
    news.setOriginalBody("body");
    news.setLang("fr");

    // When, Then
    assertThrows(IllegalAccessException.class,
                 () -> newsService.updateNews(news,
                                              "john",
                                              false,
                                              false,
                                              NewsUtils.NewsObjectType.DRAFT.name().toLowerCase(),
                                              CONTENT_AND_TITLE.name()));

    // Given
    when(spaceService.isSuperManager(any(Space.class), anyString())).thenReturn(true);
    org.exoplatform.social.core.identity.model.Identity identity1 =
                                                                  mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(identity1);
    when(identity1.getId()).thenReturn("1");

    when(noteService.updateNote(any(Page.class), any(), any(), anyBoolean())).thenReturn(existingPage);
    // When
    newsService.updateNews(news, "john", false, false, ARTICLE.name().toLowerCase(), CONTENT_AND_TITLE.name());

    // Then
    verify(noteService, times(1)).updateNote(any(Page.class), any(), any(), anyBoolean());
    verify(noteService, times(1)).createVersionOfNote(existingPage, identity.getUserId());
    verify(noteService, times(2)).getPublishedVersionByPageIdAndLang(1L, null);
    NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.ADD_ARTICLE_TRANSLATION), any(), any()), times(1));
  }

  @Test
  public void testSearchNewsOfOneSpace() {
    NewsFilter filter = new NewsFilter();
    String spaceId = "1";
    long spaceIdentityId = 10L;
    filter.setSpaces(Arrays.asList(spaceId));
    filter.setAuthor("john");
    filter.setSearchText("test");
    org.exoplatform.social.core.identity.model.Identity userIdentity =
                                                                     mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(userIdentity.getRemoteId()).thenReturn("root");
    SPACE_UTILS.when(() -> SpaceUtils.getSpaceIdentityIds(anyString(), anyList())).thenReturn(Arrays.asList(String.valueOf(spaceIdentityId)));



    newsService.search(userIdentity, filter);
    assertEquals(1, filter.getSpaces().size());
    assertEquals(Long.toString(spaceIdentityId), filter.getSpaces().getFirst());
    verify(newsSearchConnector, times(1)).search(userIdentity, filter);

  }

  /**
   * A field-match search asks the contributors once with the social space ids
   * the REST layer received, before they become identity ids for the query,
   * with the viewer's identity, the searched text, the number of results
   * wanted and the locale; the connector then gets the identity ids and the
   * contributed ids.
   */
  @Test
  public void testSearchAsksTheContributorsWithTheSocialSpaceIds() {
    NewsFilter filter = new NewsFilter();
    filter.setSpaces(new ArrayList<>(List.of("1", "2")));
    filter.setSearchText(" acme ");
    filter.setFieldMatches(true);
    filter.setLocale(Locale.FRENCH);
    filter.setOffset(10);
    filter.setLimit(20);
    org.exoplatform.social.core.identity.model.Identity userIdentity =
                                                                     mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(userIdentity.getRemoteId()).thenReturn("john");
    when(userAcl.getUserIdentity("john")).thenReturn(johnIdentity);
    SPACE_UTILS.when(() -> SpaceUtils.getSpaceIdentityIds(anyString(), anyList())).thenReturn(List.of("10", "20"));
    ArgumentCaptor<SearchMatchRequest> request = ArgumentCaptor.forClass(SearchMatchRequest.class);
    when(searchMatchService.collect(eq("news"), request.capture(), eq(List.of()))).thenReturn(new SearchMatches(List.of("5"),
                                                                                                                   Map.of()));
    when(newsSearchConnector.search(any(), any())).thenAnswer(invocation -> {
      NewsFilter searched = invocation.getArgument(1);
      assertEquals(List.of("10", "20"), searched.getSpaces());
      assertEquals(List.of("5"), searched.getContributedIds());
      return List.of();
    });

    newsService.search(userIdentity, filter);

    verify(newsSearchConnector).search(any(), any());
    assertEquals(List.of(1L, 2L), request.getValue().spaceIds());
    assertSame(johnIdentity, request.getValue().viewer());
    assertEquals("acme", request.getValue().term());
    assertEquals(30, request.getValue().limit());
    assertEquals(Locale.FRENCH, request.getValue().locale());
  }

  /**
   * A large offset never sizes the contributors' search, even one whose sum
   * with the limit would wrap an int: they are asked for at most the most ids
   * the service keeps.
   */
  @Test
  public void testALargeOffsetNeverSizesTheContributorsSearch() {
    NewsFilter filter = new NewsFilter();
    filter.setSearchText("acme");
    filter.setFieldMatches(true);
    filter.setOffset(Integer.MAX_VALUE);
    filter.setLimit(10);
    org.exoplatform.social.core.identity.model.Identity userIdentity =
                                                                     mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(userIdentity.getRemoteId()).thenReturn("john");
    when(userAcl.getUserIdentity("john")).thenReturn(johnIdentity);
    ArgumentCaptor<SearchMatchRequest> request = ArgumentCaptor.forClass(SearchMatchRequest.class);
    when(searchMatchService.collect(eq("news"), request.capture(), eq(List.of()))).thenReturn(SearchMatches.EMPTY);

    newsService.collectFieldMatches(userIdentity, filter);

    assertEquals(SearchMatchService.MAX_CONTRIBUTED, request.getValue().limit());
  }

  /**
   * An empty page (offset and limit 0) still asks the contributors for one id,
   * never for none.
   */
  @Test
  public void testAnEmptyPageAsksTheContributorsForOneId() {
    NewsFilter filter = new NewsFilter();
    filter.setSearchText("acme");
    filter.setFieldMatches(true);
    filter.setOffset(0);
    filter.setLimit(0);
    org.exoplatform.social.core.identity.model.Identity userIdentity =
                                                                     mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(userIdentity.getRemoteId()).thenReturn("john");
    when(userAcl.getUserIdentity("john")).thenReturn(johnIdentity);
    ArgumentCaptor<SearchMatchRequest> request = ArgumentCaptor.forClass(SearchMatchRequest.class);
    when(searchMatchService.collect(eq("news"), request.capture(), eq(List.of()))).thenReturn(SearchMatches.EMPTY);

    newsService.collectFieldMatches(userIdentity, filter);

    assertEquals(1, request.getValue().limit());
  }

  /**
   * A field-match search returns the contributed article with what matched,
   * its original language's document being the one the contributed id names,
   * and its translation found by its text without it. Its mutant is the line
   * not attached to the returned article.
   */
  @Test
  public void testSearchAttachesTheLineToTheContributedArticle() {
    SearchFieldMatches line = new SearchFieldMatches("fas fa-list", "Form values",
                                                     List.of(new SearchFieldMatch("Product", "<mark>X</mark>")), 0, null);
    NewsFilter filter = new NewsFilter();
    filter.setSearchText("acme");
    filter.setFieldMatches(true);
    filter.setLimit(10);
    org.exoplatform.social.core.identity.model.Identity userIdentity =
                                                                     mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(userIdentity.getRemoteId()).thenReturn("john");
    when(userAcl.getUserIdentity("john")).thenReturn(johnIdentity);
    when(searchMatchService.collect(eq("news"), any(), anyList())).thenReturn(new SearchMatches(List.of("5"),
                                                                                                 Map.of("5", line)));
    NewsESSearchResult original = new NewsESSearchResult();
    original.setId("5");
    original.setDocumentId("5");
    NewsESSearchResult translation = new NewsESSearchResult();
    translation.setId("5");
    translation.setLang("fr");
    translation.setDocumentId("5-fr");
    when(newsSearchConnector.search(any(), any())).thenReturn(List.of(original, translation));
    NewsService service = spy(newsService);
    News article = new News();
    article.setId("5");
    doReturn(article).when(service).getNewsArticleByIdAndLang("5", null);
    doReturn(article).when(service).getNewsArticleByIdAndLang("5", "fr");

    try (MockedStatic<EntityBuilder> entityBuilder = mockStatic(EntityBuilder.class)) {
      entityBuilder.when(() -> EntityBuilder.toSearchResultEntity(any(), any(), any()))
                   .thenAnswer(invocation -> new NewsSearchResultEntity());

      List<NewsSearchResultEntity> results = service.search(userIdentity, filter);

      assertEquals(2, results.size());
      assertSame(line, results.get(0).getFieldMatches());
      assertNull(results.get(1).getFieldMatches());
    }
  }

  /**
   * Nothing is asked of the contributors when the search does not ask for
   * field matches or has no searched text, and the filter then carries no
   * contributed id.
   */
  @Test
  public void testSearchDoesNotAskTheContributorsOutsideAFieldMatchSearch() {
    org.exoplatform.social.core.identity.model.Identity userIdentity =
                                                                     mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(userIdentity.getRemoteId()).thenReturn("john");
    when(userAcl.getUserIdentity("john")).thenReturn(johnIdentity);
    NewsFilter noFieldMatches = new NewsFilter();
    noFieldMatches.setSearchText("acme");
    NewsFilter blankText = new NewsFilter();
    blankText.setFieldMatches(true);
    blankText.setTagNames(List.of("tag"));

    newsService.search(userIdentity, noFieldMatches);
    newsService.search(userIdentity, blankText);

    verify(searchMatchService, never()).collect(anyString(), any(), anyList());
    assertNull(noFieldMatches.getContributedIds());
    assertNull(blankText.getContributedIds());
  }

  /**
   * A line is attached to the returned article whose index document is the
   * one a contributed id names, never to a translation's document.
   */
  @Test
  public void testFieldMatchesAreAttachedByIndexDocumentId() {
    SearchFieldMatches line = new SearchFieldMatches("fas fa-list", "Form values",
                                                     List.of(new SearchFieldMatch("Product", "<mark>X</mark>")), 0, null);
    SearchMatches searchMatches = new SearchMatches(List.of("5"), Map.of("5", line));
    NewsESSearchResult original = new NewsESSearchResult();
    original.setId("5");
    original.setDocumentId("5");
    NewsESSearchResult translation = new NewsESSearchResult();
    translation.setId("5");
    translation.setLang("fr");
    translation.setDocumentId("5-fr");

    assertSame(line, NewsService.fieldMatchesOf(original, searchMatches));
    assertNull(NewsService.fieldMatchesOf(translation, searchMatches));
    assertNull(NewsService.fieldMatchesOf(original, SearchMatches.EMPTY));
  }

  @Test
  public void testUpdateMetadataProperties() throws Exception {

    // Given - article not found (noteService returns null)
    when(noteService.getNoteById(eq("99"))).thenReturn(null);

    Map<String, String> inputProperties = new HashMap<>();
    inputProperties.put("key1", "value1");
    NewsService service = spy(newsService);
    allowMetadataEdit(service);

    // When, Then
    assertThrows(ObjectNotFoundException.class,
                 () -> service.updateMetadataProperties("99", inputProperties, 1L));

    Page existingPage = mock(Page.class);
    when(existingPage.getId()).thenReturn("1");
    when(existingPage.getWikiOwner()).thenReturn("/space/groupId");
    when(existingPage.getWikiType()).thenReturn(PortalConfig.GROUP_TYPE);
    when(existingPage.getAuthor()).thenReturn("john");
    when(noteService.getNoteById(eq("1"))).thenReturn(existingPage);

    Space space = mock(Space.class);
    when(space.getId()).thenReturn("1");
    when(space.getGroupId()).thenReturn("/space/groupId");
    when(space.getAvatarUrl()).thenReturn("space/avatar/url");
    when(space.getDisplayName()).thenReturn("spaceDisplayName");
    when(space.getVisibility()).thenReturn("public");
    when(spaceService.getSpaceByGroupId(anyString())).thenReturn(space);

    PageVersion pageVersion = mock(PageVersion.class);
    when(pageVersion.getAuthor()).thenReturn("john");
    when(pageVersion.getTitle()).thenReturn("title");
    when(pageVersion.getContent()).thenReturn("content");
    when(pageVersion.getUpdatedDate()).thenReturn(new Date());
    when(pageVersion.getAuthorFullName()).thenReturn("John Doe");
    when(noteService.getPublishedVersionByPageIdAndLang(1L, null)).thenReturn(pageVersion);

    when(newsTargetingService.getTargetsByNews(any(News.class))).thenReturn(null);
    PORTAL_CONTAINER.when(PortalContainer::getCurrentPortalContainerName).thenReturn("portal");
    COMMONS_UTILS.when(CommonsUtils::getCurrentPortalOwner).thenReturn("dw");
    NEWS_UTILS.when(() -> NewsUtils.buildNewsArticleUrl(any(), any())).thenReturn("url");

    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class)))
        .thenReturn(new ArrayList<>());

    assertThrows(ObjectNotFoundException.class,
                 () -> service.updateMetadataProperties("1", inputProperties, 1L));

    MetadataItem existingMetadataItem = mock(MetadataItem.class);
    Map<String, String> existingProperties = new HashMap<>();
    existingProperties.put("existingKey", "existingValue");
    existingProperties.put("key1", "oldValue");

    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class)))
        .thenReturn(List.of(existingMetadataItem));
    when(existingMetadataItem.getProperties()).thenReturn(existingProperties);
    when(existingMetadataItem.getId()).thenReturn(1L);

    Map<String, String> newProperties = new HashMap<>();
    newProperties.put("key1", "newValue");
    newProperties.put("key2", "value2");
    // computed keys a caller sends are ignored. Mutant: the filter removed
    // fails it.
    newProperties.put(NewsService.ORIGIN_CHAIN, "draft:1");

    // When
    Map<String, String> mergedResult = service.updateMetadataProperties("1", newProperties, 1L);

    // Then
    verify(metadataService, times(1)).updateMetadataItem(eq(existingMetadataItem), eq(1L), eq(false));
    assertNotNull(mergedResult);
    assertEquals("newValue", mergedResult.get("key1"));
    assertEquals("value2", mergedResult.get("key2"));
    assertEquals("existingValue", mergedResult.get("existingKey"));
    assertNull(mergedResult.get(NewsService.ORIGIN_CHAIN));
  }

  /**
   * A computed key is never removed through the add-ons' property removal,
   * and nothing is read for it. Mutant: the guard removed fails it.
   */
  @Test
  public void testRemoveArticleMetadataPropertyKeepsComputedKeys() {
    newsService.removeArticleMetadataProperty("1", NEWS_DELETED, 1L);
    newsService.removeArticleMetadataProperty("1", NewsService.ORIGIN_CHAIN, 1L);
    verify(noteService, never()).getNoteById(anyString());
    verify(metadataService, never()).updateMetadataItem(any(MetadataItem.class), anyLong(), anyBoolean());
  }

  @Test
  public void testRemoveArticleMetadataProperty() throws Exception {
    Page existingPage = mock(Page.class);
    when(existingPage.getId()).thenReturn("1");
    when(existingPage.getWikiOwner()).thenReturn("/space/groupId");
    when(existingPage.getWikiType()).thenReturn(PortalConfig.GROUP_TYPE);
    when(existingPage.getAuthor()).thenReturn("john");
    when(noteService.getNoteById(eq("1"))).thenReturn(existingPage);
    when(spaceService.getSpaceByGroupId(anyString())).thenReturn(mock(Space.class));

    Space space = mock(Space.class);
    when(space.getId()).thenReturn("1");
    when(space.getGroupId()).thenReturn("/space/groupId");
    when(space.getVisibility()).thenReturn("public");
    when(spaceService.getSpaceByGroupId(anyString())).thenReturn(space);

    PageVersion pageVersion = mock(PageVersion.class);
    when(pageVersion.getAuthor()).thenReturn("john");
    when(pageVersion.getUpdatedDate()).thenReturn(new Date());
    when(pageVersion.getAuthorFullName()).thenReturn("John Doe");
    when(noteService.getPublishedVersionByPageIdAndLang(1L, null)).thenReturn(pageVersion);
    when(newsTargetingService.getTargetsByNews(any(News.class))).thenReturn(null);
    PORTAL_CONTAINER.when(PortalContainer::getCurrentPortalContainerName).thenReturn("portal");
    COMMONS_UTILS.when(CommonsUtils::getCurrentPortalOwner).thenReturn("dw");
    NEWS_UTILS.when(() -> NewsUtils.buildNewsArticleUrl(any(), any())).thenReturn("url");

    MetadataItem articleMetadataItem = mock(MetadataItem.class);
    when(articleMetadataItem.getProperties()).thenReturn(new HashMap<>());

    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class), any(MetadataObject.class)))
        .thenReturn(new ArrayList<>());

    newsService.removeArticleMetadataProperty("1", "key1", 1L);
    verify(metadataService, times(0)).updateMetadataItem(any(MetadataItem.class), anyLong(), anyBoolean());

    MetadataItem pageMetadataItem = mock(MetadataItem.class);
    Map<String, String> props = new HashMap<>();
    props.put("key1", "value1");
    props.put("key2", "value2");
    when(pageMetadataItem.getProperties()).thenReturn(props);

    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class), any(MetadataObject.class)))
        .thenReturn(List.of(articleMetadataItem))
        .thenReturn(List.of(pageMetadataItem));

    newsService.removeArticleMetadataProperty("1", "key1", 1L);

    verify(metadataService, times(1)).updateMetadataItem(eq(pageMetadataItem), eq(1L), eq(false));
    assertFalse(props.containsKey("key1"));
    assertEquals("value2", props.get("key2"));
  }

  private void mockUserWhoCanSchedule(Identity scheduler) {
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(nullable(String.class), eq(scheduler))).thenReturn(true);
  }

  /**
   * A searching user, mary, who is not the articles' author, john, and whose right
   * to schedule is checked: only the identity resolved from mary's name may
   * schedule, so a check made for another user, the author included, fails.
   */
  private org.exoplatform.social.core.identity.model.Identity mockSearcherWhoCanSchedule() {
    Identity scheduler = mock(Identity.class);
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity("mary")).thenReturn(scheduler);
    mockUserWhoCanSchedule(scheduler);
    org.exoplatform.social.core.identity.model.Identity currentIdentity =
                                                                        mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(currentIdentity.getRemoteId()).thenReturn("mary");
    return currentIdentity;
  }

  private void mockBuildArticle(List<MetadataItem> metadataItems) throws WikiException {
    when(metadataService.getMetadataItemsByFilter(any(), anyLong(), anyLong())).thenReturn(metadataItems);
    Page page = new Page();
    page.setContent("article body");
    page.setTitle("article");
    page.setId("1");
    page.setOwner("john");
    page.setWikiOwner("/space/groupId");
    page.setName("article name");
    page.setWikiType("group");
    Space space = mock(Space.class);
    when(space.getId()).thenReturn("1");
    when(space.getGroupId()).thenReturn("/space/groupId");
    when(space.getAvatarUrl()).thenReturn("space/avatar/url");
    when(space.getDisplayName()).thenReturn("spaceDisplayName");
    when(space.getVisibility()).thenReturn("public");
    when(spaceService.isSuperManager(anyString())).thenReturn(true);
    when(spaceService.getSpaceById(any())).thenReturn(space);
    when(spaceService.getSpaceByGroupId(anyString())).thenReturn(space);

    when(noteService.getNoteById(anyString())).thenReturn(page);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(metadataItems);
    PORTAL_CONTAINER.when(PortalContainer::getCurrentPortalContainerName).thenReturn("portal");
    COMMONS_UTILS.when(CommonsUtils::getCurrentPortalOwner).thenReturn("dw");
    when(activityManager.getActivity(nullable(String.class))).thenReturn(null);
    when(newsTargetingService.getTargetsByNews(any(News.class))).thenReturn(null);
    org.exoplatform.wiki.model.Page rootPage = mock(org.exoplatform.wiki.model.Page.class);
    when(rootPage.getName()).thenReturn(NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME);
    when(noteService.getNoteById(anyString())).thenReturn(page);
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity(anyString())).thenReturn(johnIdentity);

    PageVersion pageVersion = mock(PageVersion.class);

    when(pageVersion.getTitle()).thenReturn("title");
    when(pageVersion.getAuthor()).thenReturn("john");
    when(pageVersion.getContent()).thenReturn("content");
    when(pageVersion.getUpdatedDate()).thenReturn(new Date());
    when(pageVersion.getAuthorFullName()).thenReturn("full name");

    when(noteService.getPublishedVersionByPageIdAndLang(1L, null)).thenReturn(pageVersion);
    MENTION_UTILS.when(() -> MentionUtils.substituteUsernames(anyString(), anyString())).thenReturn("content");
  }

  /**
   * A caller's parameters never set a key the service computes, whether the
   * article gives a value for it or not, and their other keys are kept.
   * Mutants: the parameters merged after the computed keys, or any one key
   * left out of {@code COMPUTED_PAGE_PROPERTIES}, fail it: the keys
   * are spelled out in the test, never read from the set.
   */
  @Test
  public void testCreateArticleKeepsComputedKeysOverParameters() throws Exception {
    mockSpace();
    Page articlePage = new Page();
    articlePage.setId("7");
    articlePage.setParentPageId("1");
    when(noteService.getNoteById("7")).thenReturn(articlePage);
    PageVersion pageVersion = mock(PageVersion.class);
    when(pageVersion.getId()).thenReturn("70");
    when(pageVersion.getAuthor()).thenReturn("john");
    when(noteService.getPublishedVersionByPageIdAndLang(7L, null)).thenReturn(pageVersion);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(new org.exoplatform.social.core.identity.model.Identity("1"));

    News article = new News();
    article.setId("7");
    article.setSpaceId("1");
    article.setPublicationState(POSTED);
    article.setPublished(false);
    // Spelled out here, never read from the set under test: a key dropped
    // from the set must still be sent, and seen refused.
    List<String> serviceKeys = List.of("audience",
                                       "schedulePostDate",
                                       "unpublishScheduled",
                                       "unpublishScheduledDate",
                                       "publicationState",
                                       "externalPage",
                                       "activityPosted",
                                       "activityCategories",
                                       "published",
                                       "deleted",
                                       "publisher",
                                       "pageReferred",
                                       "deReferPageId",
                                       "originChain",
                                       "activities",
                                       "viewers",
                                       "viewsCount");
    Map<String, String> parameters = new HashMap<>();
    serviceKeys.forEach(key -> parameters.put(key, "callerValue"));
    parameters.put("eventId", "12");
    article.setParameters(parameters);

    newsService.createArticleFromExistingPage(article, "john");

    ArgumentCaptor<Map<String, String>> properties = ArgumentCaptor.forClass(Map.class);
    verify(metadataService).createMetadataItem(any(NewsPageObject.class), any(MetadataKey.class), properties.capture(), anyLong(), anyBoolean());
    Map<String, String> stored = properties.getValue();
    for (String key : serviceKeys) {
      assertNotEquals("Computed key " + key + " set by the caller", "callerValue", stored.get(key));
    }
    assertEquals(new java.util.HashSet<>(serviceKeys), NewsService.COMPUTED_PAGE_PROPERTIES);
    assertEquals(POSTED, stored.get(NEWS_PUBLICATION_STATE));
    assertEquals("false", stored.get(PUBLISHED));
    assertEquals("true", stored.get(EXTERNAL_PAGE));
    assertEquals("12", stored.get("eventId"));
    // The activities an article is shared with are written by its share
    // flow only, never at creation. Mutant: NEWS_ACTIVITIES left out of the
    // set fails it.
    assertNull(stored.get(NEWS_ACTIVITIES));
  }

  /**
   * Posting the draft of a new article names the draft on the page's item and
   * broadcasts the id change once the draft is deleted. Mutants: no origin
   * property, the event broadcast before the deletion, or not at all, fail it.
   */
  @Test
  public void testCreateArticlePageFromDraftBroadcastsIdChangeAfterDraftDeletion() throws Exception {
    NEWS_UTILS.clearInvocations();
    Space space = mockSpace();
    mockIdentity();
    mockArticlePageCreation(space, "11");
    DraftPage draft = new DraftPage();
    draft.setId("5");
    draft.setWikiOwner(space.getGroupId());
    when(noteService.getDraftNoteById("5", "john")).thenReturn(draft);
    when(noteService.getDraftNoteById("5")).thenReturn(draft);
    when(spaceService.isManager(any(Space.class), eq("john"))).thenReturn(true);
    MetadataItem draftItem = mock(MetadataItem.class);
    when(draftItem.getProperties()).thenReturn(Map.of(NewsService.ORIGIN_CHAIN, "page:3;draft:2"));
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(draftItem));
    AtomicBoolean draftDeleted = new AtomicBoolean();
    doAnswer(invocation -> {
      draftDeleted.set(true);
      return null;
    }).when(noteService).removeDraftById("5");
    AtomicBoolean deletedAtBroadcast = new AtomicBoolean();
    NEWS_UTILS.when(() -> NewsUtils.broadcastEvent(eq(NewsUtils.ARTICLE_ID_CHANGED), any(), any())).thenAnswer(invocation -> {
      deletedAtBroadcast.set(draftDeleted.get());
      return null;
    });

    newsService.createNewsArticlePage(newArticle("5"), "john");

    ArgumentCaptor<Object> change = ArgumentCaptor.forClass(Object.class);
    NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.ARTICLE_ID_CHANGED), eq("john"), change.capture()));
    assertEquals(new ArticleIdChange("5", true, "11", false, "1"), change.getValue());
    assertTrue("The draft must be deleted before the id change is broadcast", deletedAtBroadcast.get());
    assertEquals("The page's chain is its draft, then the draft's own chain",
                 "draft:5;page:3;draft:2",
                 capturePageProperties().get(NewsService.ORIGIN_CHAIN));
  }

  /**
   * An article created with no draft (the MCP {@code create_news} tool), or
   * from the draft of an existing article, broadcasts no id change and names
   * no origin. Mutant: the latest-draft guard removed fails it.
   */
  @Test
  public void testCreateArticlePageWithoutNewArticleDraftBroadcastsNothing() throws Exception {
    Space space = mockSpace();
    mockIdentity();
    mockArticlePageCreation(space, "11");
    DraftPage latestDraft = new DraftPage();
    latestDraft.setId("6");
    latestDraft.setTargetPageId("9");
    latestDraft.setWikiOwner(space.getGroupId());
    when(noteService.getDraftNoteById("6", "john")).thenReturn(latestDraft);
    when(noteService.getDraftNoteById("6")).thenReturn(latestDraft);
    when(spaceService.isManager(any(Space.class), eq("john"))).thenReturn(true);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(mock(MetadataItem.class)));

    for (String draftId : Arrays.asList("6", "40")) {
      NEWS_UTILS.clearInvocations();
      clearInvocations(metadataService);
      newsService.createNewsArticlePage(newArticle(draftId), "john");

      NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.ARTICLE_ID_CHANGED), any(), any()), never());
      assertNull(capturePageProperties().get(NewsService.ORIGIN_CHAIN));
    }
  }

  /**
   * A draft of another space, or one the poster may not edit, is never the
   * origin of the article posted with its id: no origin is recorded and no
   * id change broadcast. Mutants: the space check or the edit check removed
   * fail it.
   */
  @Test
  public void testCreateArticlePageNamesOnlyAnEditableDraftOfItsSpaceAsOrigin() throws Exception {
    Space space = mockSpace();
    mockIdentity();
    mockArticlePageCreation(space, "11");
    Space otherSpace = mock(Space.class);
    when(otherSpace.getId()).thenReturn("2");
    when(otherSpace.getGroupId()).thenReturn("/spaces/other");
    when(spaceService.getSpaceByGroupId("/spaces/other")).thenReturn(otherSpace);
    when(spaceService.getSpaceById("2")).thenReturn(otherSpace);
    DraftPage otherSpaceDraft = new DraftPage();
    otherSpaceDraft.setId("21");
    otherSpaceDraft.setWikiOwner("/spaces/other");
    when(noteService.getDraftNoteById("21")).thenReturn(otherSpaceDraft);
    DraftPage someoneElsesDraft = new DraftPage();
    someoneElsesDraft.setId("22");
    someoneElsesDraft.setOwner("mary");
    someoneElsesDraft.setWikiOwner(space.getGroupId());
    when(noteService.getDraftNoteById("22")).thenReturn(someoneElsesDraft);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(List.of(mock(MetadataItem.class)));
    // john may edit in space 2 only: draft 22, owned by mary in space 1, is not his to edit
    when(spaceService.isManager(otherSpace, "john")).thenReturn(true);

    for (String draftId : List.of("21", "22")) {
      NEWS_UTILS.clearInvocations();
      clearInvocations(metadataService);
      newsService.createNewsArticlePage(newArticle(draftId), "john");

      NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.ARTICLE_ID_CHANGED), any(), any()), never());
      assertNull(draftId, capturePageProperties().get(NewsService.ORIGIN_CHAIN));
    }
  }

  /**
   * Unscheduling a staged article names its page on the new draft's item and
   * broadcasts the id change once the page is deleted. Mutants: no origin
   * property, the event broadcast before the deletion, or not at all, fail it.
   */
  @Test
  public void testUnscheduleArticleBroadcastsIdChangeAfterPageDeletion() throws Exception {
    NEWS_UTILS.clearInvocations();
    Space space = mockSpace();
    mockIdentity();
    mockArticlesRoot(space);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(new org.exoplatform.social.core.identity.model.Identity("1"));
    DraftPage createdDraft = new DraftPage();
    createdDraft.setId("8");
    createdDraft.setContent("body");
    when(noteService.createDraftForNewPage(any(DraftPage.class), anyLong(), anyLong())).thenReturn(createdDraft);
    PageVersion pageVersion = mock(PageVersion.class);
    when(pageVersion.getId()).thenReturn("70");
    when(noteService.getPublishedVersionByPageIdAndLang(7L, null)).thenReturn(pageVersion);

    MetadataItem pageItem = mock(MetadataItem.class);
    when(pageItem.getProperties()).thenReturn(Map.of(NewsService.ORIGIN_CHAIN, "draft:5"));
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class), any(MetadataObject.class))).thenReturn(List.of(pageItem));
    News existingArticle = new News();
    existingArticle.setId("7");
    existingArticle.setSpaceId("1");
    existingArticle.setPublicationState(NewsService.STAGED);
    when(spaceService.isManager(space, "john")).thenReturn(true);
    NewsService service = spy(newsService);
    doReturn(existingArticle).when(service).getNewsArticleById("7");
    AtomicBoolean pageDeleted = new AtomicBoolean();
    doAnswer(invocation -> {
      pageDeleted.set(true);
      return null;
    }).when(service).deleteArticle(any(News.class), anyString());
    AtomicBoolean deletedAtBroadcast = new AtomicBoolean();
    NEWS_UTILS.when(() -> NewsUtils.broadcastEvent(eq(NewsUtils.ARTICLE_ID_CHANGED), any(), any())).thenAnswer(invocation -> {
      deletedAtBroadcast.set(pageDeleted.get());
      return null;
    });
    News staged = new News();
    staged.setId("7");
    staged.setTitle("staged");
    staged.setBody("body");
    staged.setAuthor("john");
    staged.setPublicationState(NewsService.STAGED);

    service.unScheduleNews(staged, space, "john");

    ArgumentCaptor<Object> change = ArgumentCaptor.forClass(Object.class);
    NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.ARTICLE_ID_CHANGED), eq("john"), change.capture()));
    assertEquals(new ArticleIdChange("7", false, "8", true, "1"), change.getValue());
    assertTrue("The page must be deleted before the id change is broadcast", deletedAtBroadcast.get());
    ArgumentCaptor<Map<String, String>> properties = ArgumentCaptor.forClass(Map.class);
    verify(metadataService).createMetadataItem(any(NewsDraftObject.class), any(MetadataKey.class), properties.capture(), anyLong(), anyBoolean());
    assertEquals("page:7;draft:5", properties.getValue().get(NewsService.ORIGIN_CHAIN));
    Map<String, Object> permissions = capturePermissionsData();
    assertEquals("8", permissions.get(NewsService.ARTICLE_ID));
    assertEquals(Boolean.TRUE, permissions.get(NewsService.ARTICLE_DRAFT));
    // A REST or MCP caller unscheduling with the staged state (the UI sends
    // draft): the event names the draft all the same. Mutant: entityType read
    // from the state alone.
    assertEquals("WIKI_DRAFT_PAGES", permissions.get("entityType"));
    assertEquals("8", permissions.get("entityId"));
  }

  /**
   * Unscheduling an article of another space, one that is not staged, or one
   * its unscheduler may not schedule, names no origin on the new draft and
   * broadcasts no id change. Mutants: any one of the three checks removed
   * fails it.
   */
  @Test
  public void testUnscheduleNamesOnlyAStagedArticleOfItsSpaceAsOrigin() throws Exception {
    Space space = mockSpace();
    mockIdentity();
    mockArticlesRoot(space);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(new org.exoplatform.social.core.identity.model.Identity("1"));
    DraftPage createdDraft = new DraftPage();
    createdDraft.setId("8");
    createdDraft.setContent("body");
    when(noteService.createDraftForNewPage(any(DraftPage.class), anyLong(), anyLong())).thenReturn(createdDraft);
    PageVersion pageVersion = mock(PageVersion.class);
    when(pageVersion.getId()).thenReturn("70");
    when(noteService.getPublishedVersionByPageIdAndLang(7L, null)).thenReturn(pageVersion);

    News otherSpace = new News();
    otherSpace.setId("7");
    otherSpace.setSpaceId("2");
    otherSpace.setPublicationState(NewsService.STAGED);
    News posted = new News();
    posted.setId("7");
    posted.setSpaceId("1");
    posted.setPublicationState(POSTED);
    News notSchedulable = new News();
    notSchedulable.setId("7");
    notSchedulable.setSpaceId("1");
    notSchedulable.setPublicationState(NewsService.STAGED);
    for (News existing : List.of(otherSpace, posted, notSchedulable)) {
      // john schedules in space 1 for the first two cases only
      when(spaceService.isManager(space, "john")).thenReturn(existing != notSchedulable);
      NEWS_UTILS.clearInvocations();
      clearInvocations(metadataService);
      NewsService service = spy(newsService);
      doReturn(existing).when(service).getNewsArticleById("7");
      doNothing().when(service).deleteArticle(any(News.class), anyString());
      News staged = new News();
      staged.setId("7");
      staged.setBody("body");
      staged.setPublicationState(NewsService.STAGED);

      service.unScheduleNews(staged, space, "john");

      NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.ARTICLE_ID_CHANGED), any(), any()), never());
      ArgumentCaptor<Map<String, String>> properties = ArgumentCaptor.forClass(Map.class);
      verify(metadataService).createMetadataItem(any(NewsDraftObject.class), any(MetadataKey.class), properties.capture(), anyLong(), anyBoolean());
      assertNull(properties.getValue().get(NewsService.ORIGIN_CHAIN));
    }
  }

  /**
   * The permissions update of the draft of an existing article names the
   * article's page, not the draft. Mutant: the draft's own id sent fails it.
   */
  @Test
  public void testLatestDraftPermissionsUpdateNamesTheArticlePage() throws Exception {
    NEWS_UTILS.clearInvocations();
    Space space = mockSpace();
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(new org.exoplatform.social.core.identity.model.Identity("1"));
    Page articlePage = new Page();
    articlePage.setId("9");
    DraftPage latestDraft = new DraftPage();
    latestDraft.setId("12");
    latestDraft.setTargetPageId("9");
    latestDraft.setContent("body");
    when(noteService.createDraftForExistPage(any(DraftPage.class), eq(articlePage), nullable(String.class), anyLong(), anyString())).thenReturn(latestDraft);
    News draft = newArticle("9");
    draft.setPublicationState(DRAFT);

    newsService.createDraftForExistingPage(draft, "john", articlePage, 1L, space);

    Map<String, Object> permissions = capturePermissionsData();
    assertEquals("9", permissions.get(NewsService.ARTICLE_ID));
    assertEquals(Boolean.FALSE, permissions.get(NewsService.ARTICLE_DRAFT));
  }

  /**
   * A space's articles are its live article pages, then the drafts of its new
   * articles, each by numeric id, counted exactly: a soft-deleted page, a note
   * posted as an article and the draft of an existing article are left out.
   * A page and a draft sharing a number are both walked across a page
   * boundary, neither skipped nor repeated. Mutants: the deleted or the
   * external filter removed, the latest draft type accepted, or the cursor
   * compared on the id alone, fail it.
   */
  @Test
  public void testArticleRefsWalkPagesThenDraftsByKeyset() {
    List<MetadataItem> items = List.of(articleItem(NewsService.NEWS_METADATA_PAGE_OBJECT_TYPE, "42", Map.of(NEWS_DELETED, "false")),
                                       articleItem(NewsService.NEWS_METADATA_PAGE_OBJECT_TYPE, "43", Map.of(NEWS_DELETED, "true")),
                                       articleItem(NewsService.NEWS_METADATA_PAGE_OBJECT_TYPE, "44", Map.of(EXTERNAL_PAGE, "true")),
                                       articleItem(NewsService.NEWS_METADATA_PAGE_OBJECT_TYPE, "7", Map.of()),
                                       articleItem(NewsService.NEWS_METADATA_DRAFT_OBJECT_TYPE, "42", Map.of()),
                                       articleItem(NewsService.NEWS_METADATA_LATEST_DRAFT_OBJECT_TYPE, "45", Map.of()),
                                       articleItem(NewsService.NEWS_METADATA_DRAFT_OBJECT_TYPE, "5", Map.of()));
    when(metadataService.getMetadataItemsByFilter(any(MetadataFilter.class), eq(0L), eq(0L))).thenReturn(items);

    assertEquals(4, newsService.countArticles("3"));
    List<ArticleRef> first = newsService.getArticleRefs("3", null, 2);
    assertEquals(List.of(new ArticleRef("7", false), new ArticleRef("42", false)), first);
    List<ArticleRef> second = newsService.getArticleRefs("3", first.get(1), 2);
    assertEquals(List.of(new ArticleRef("5", true), new ArticleRef("42", true)), second);
    assertEquals(List.of(), newsService.getArticleRefs("3", second.get(1), 2));
    assertEquals(List.of(new ArticleRef("42", true)), newsService.getArticleRefs("3", new ArticleRef("5", true), 5));

    ArgumentCaptor<MetadataFilter> filter = ArgumentCaptor.forClass(MetadataFilter.class);
    verify(metadataService, atLeast(1)).getMetadataItemsByFilter(filter.capture(), eq(0L), eq(0L));
    assertEquals(List.of(3L), filter.getValue().getMetadataSpaceIds());
    assertFalse(filter.getValue().getMetadataObjectTypes().contains(NewsService.NEWS_METADATA_LATEST_DRAFT_OBJECT_TYPE));
    assertEquals(0, newsService.countArticles("not-a-number"));
  }

  /**
   * A chain keeps the most recent {@code ORIGIN_CHAIN_MAX} entries, the
   * replaced object first, and a stored entry that is not a typed numeric id
   * is dropped. Mutants: the cap removed, the oldest kept instead of the
   * newest, or the type prefix ignored, fail it.
   */
  @Test
  public void testOriginChainKeepsTheMostRecentEntries() {
    String longChain = java.util.stream.IntStream.rangeClosed(1, 25)
                                                 .mapToObj(index -> (index % 2 == 0 ? "draft:" : "page:") + index)
                                                 .collect(java.util.stream.Collectors.joining(";"));
    List<ArticleRef> chain = NewsService.parseOriginChain(NewsService.extendOriginChain(new ArticleRef("100", true), longChain));
    assertEquals(NewsService.ORIGIN_CHAIN_MAX, chain.size());
    assertEquals(new ArticleRef("100", true), chain.get(0));
    assertEquals(new ArticleRef("1", false), chain.get(1));
    assertEquals(new ArticleRef("19", false), chain.get(19));

    assertEquals(List.of(new ArticleRef("4", false), new ArticleRef("6", true)),
                 NewsService.parseOriginChain("page:4;x:5;draft:6;draft:abc;7"));
    assertEquals(List.of(), NewsService.parseOriginChain(null));
  }

  /**
   * Each live article of a space comes with its past objects, read from its
   * own item, in the keyset order; a deleted page's chain is not offered.
   * Mutant: the chain read from another item, or a deleted page listed, fail
   * it.
   */
  @Test
  public void testArticleOriginsMapEachLiveArticleToItsPast() {
    List<MetadataItem> items = List.of(articleItem(NewsService.NEWS_METADATA_PAGE_OBJECT_TYPE,
                                                   "12",
                                                   Map.of(NewsService.ORIGIN_CHAIN, "draft:8;page:7;draft:5")),
                                       articleItem(NewsService.NEWS_METADATA_PAGE_OBJECT_TYPE,
                                                   "7",
                                                   Map.of(NEWS_DELETED, "true", NewsService.ORIGIN_CHAIN, "draft:5")),
                                       articleItem(NewsService.NEWS_METADATA_DRAFT_OBJECT_TYPE, "9", Map.of()));
    when(metadataService.getMetadataItemsByFilter(any(MetadataFilter.class), eq(0L), eq(0L))).thenReturn(items);

    Map<ArticleRef, List<ArticleRef>> origins = newsService.getArticleOrigins("3");

    assertEquals(List.of(new ArticleRef("12", false), new ArticleRef("9", true)), List.copyOf(origins.keySet()));
    assertEquals(List.of(new ArticleRef("8", true), new ArticleRef("7", false), new ArticleRef("5", true)),
                 origins.get(new ArticleRef("12", false)));
    assertEquals(List.of(), origins.get(new ArticleRef("9", true)));
  }

  /**
   * The draft of a new article is read whoever asks; a notes draft with no
   * article item, the draft of an existing article and an unknown or
   * malformed id read nothing. Mutants: the item check or the target page
   * check removed fail it.
   */
  @Test
  public void testDraftArticleIsReadOnlyForTheDraftOfANewArticle() {
    Space space = mockSpace();
    DraftPage draft = new DraftPage();
    draft.setId("5");
    draft.setTitle("draft title");
    draft.setOwner("mary");
    draft.setWikiOwner(space.getGroupId());
    when(noteService.getDraftNoteById("5")).thenReturn(draft);
    DraftPage notesDraft = new DraftPage();
    notesDraft.setId("6");
    notesDraft.setWikiOwner(space.getGroupId());
    when(noteService.getDraftNoteById("6")).thenReturn(notesDraft);
    DraftPage latestDraft = new DraftPage();
    latestDraft.setId("7");
    latestDraft.setTargetPageId("9");
    latestDraft.setWikiOwner(space.getGroupId());
    when(noteService.getDraftNoteById("7")).thenReturn(latestDraft);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class), any(MetadataObject.class))).thenAnswer(invocation -> {
      MetadataObject object = invocation.getArgument(1);
      return NewsService.NEWS_METADATA_DRAFT_OBJECT_TYPE.equals(object.getType()) && !"6".equals(object.getId()) ? List.of(mock(MetadataItem.class))
                                                                                                                 : List.of();
    });

    News article = newsService.getDraftArticleById("5");

    assertEquals("5", article.getId());
    assertEquals("draft title", article.getTitle());
    assertEquals("mary", article.getOwner());
    assertEquals("1", article.getSpaceId());
    assertEquals(DRAFT, article.getPublicationState());
    assertNull(newsService.getDraftArticleById("6"));
    assertNull(newsService.getDraftArticleById("7"));
    assertNull(newsService.getDraftArticleById("40"));
    assertNull(newsService.getDraftArticleById("draft-5"));
    assertNull(newsService.getDraftArticleById(null));
  }

  /**
   * @param objectType the item's object type
   * @param objectId the item's object id
   * @param properties its properties
   * @return a news metadata item of space 3
   */
  private static MetadataItem articleItem(String objectType, String objectId, Map<String, String> properties) {
    MetadataItem item = new MetadataItem();
    item.setObjectType(objectType);
    item.setObjectId(objectId);
    item.setProperties(properties);
    return item;
  }

  /**
   * @return the data of the last {@code content.update.permissions} broadcast
   */
  @SuppressWarnings("unchecked")
  private Map<String, Object> capturePermissionsData() {
    ArgumentCaptor<Object> data = ArgumentCaptor.forClass(Object.class);
    NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.UPDATE_CONTENT_PERMISSIONS), any(), data.capture()), atLeast(1));
    return (Map<String, Object>) data.getValue();
  }

  /**
   * @param draftId the id the article is posted with
   * @return an article of space 1 posted with that id
   */
  private News newArticle(String draftId) {
    News article = new News();
    article.setId(draftId);
    article.setSpaceId("1");
    article.setTitle("title");
    article.setBody("body");
    article.setAuthor("john");
    article.setPublicationState(POSTED);
    return article;
  }

  /**
   * Stubs the space's wiki and its « Articles » root page.
   *
   * @param space the article's space
   */
  private void mockArticlesRoot(Space space) {
    Wiki wiki = mock(Wiki.class);
    when(wikiService.getWikiByTypeAndOwner(anyString(), anyString())).thenReturn(wiki);
    Page rootPage = mock(Page.class);
    when(rootPage.getName()).thenReturn(NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME);
    when(rootPage.getId()).thenReturn("1");
    when(noteService.getNoteOfNoteBookByName("group", space.getGroupId(), NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME)).thenReturn(rootPage);
  }

  /**
   * Stubs the creation of an article page.
   *
   * @param space the article's space
   * @param pageId the id of the page created
   */
  private void mockArticlePageCreation(Space space, String pageId) throws Exception {
    mockArticlesRoot(space);
    Page createdPage = new Page();
    createdPage.setId(pageId);
    when(noteService.createNote(any(Wiki.class), anyString(), any(Page.class), any(Identity.class), anyBoolean())).thenReturn(createdPage);
    PageVersion pageVersion = mock(PageVersion.class);
    when(pageVersion.getId()).thenReturn(pageId + "0");
    when(noteService.getPublishedVersionByPageIdAndLang(Long.parseLong(pageId), null)).thenReturn(pageVersion);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(new org.exoplatform.social.core.identity.model.Identity("1"));
  }

  /**
   * @return the properties the last created {@code newsPage} item was stored
   *         with
   */
  private Map<String, String> capturePageProperties() throws Exception {
    ArgumentCaptor<Map<String, String>> properties = ArgumentCaptor.forClass(Map.class);
    verify(metadataService, atLeast(1)).createMetadataItem(any(NewsPageObject.class),
                                                           any(MetadataKey.class),
                                                           properties.capture(),
                                                           anyLong(),
                                                           anyBoolean());
    return properties.getValue();
  }

  private Space mockSpace() {
    Space space = mock(Space.class);
    when(space.getId()).thenReturn("1");
    when(space.getGroupId()).thenReturn("/space/groupId");
    when(space.getAvatarUrl()).thenReturn("space/avatar/url");
    when(space.getDisplayName()).thenReturn("spaceDisplayName");
    when(space.getVisibility()).thenReturn("public");
    when(spaceService.isSuperManager(anyString())).thenReturn(true);
    when(spaceService.getSpaceById(any())).thenReturn(space);
    when(spaceService.getSpaceByGroupId(nullable(String.class))).thenReturn(space);
    return space;
  }

  private Identity mockIdentity() {
    Identity identity = mock(Identity.class);
    when(identity.getUserId()).thenReturn("john");
    NEWS_UTILS.when(() -> NewsUtils.getUserIdentity(anyString())).thenReturn(identity);
    return identity;
  }

  @Test
  public void testGetNewsActivityIdFromPage() throws Exception {
    assertNull(newsService.getNewsActivityId("1"));

    Page newsPage = new Page();
    newsPage.setId("1");
    newsPage.setActivityId("11");
    when(noteService.getNoteById("1")).thenReturn(newsPage);

    assertEquals("11", newsService.getNewsActivityId("1"));
    verify(metadataService, never()).getMetadataItemsByMetadataAndObject(any(), any(NewsPageObject.class));
  }

  @Test
  public void testGetNewsActivityIdFromLegacyPageMetadata() throws Exception {
    // Pages created before the activity id was persisted on the page carry it
    // only in the news metadata item 'activities' property
    Page newsPage = new Page();
    newsPage.setId("1");
    when(noteService.getNoteById("1")).thenReturn(newsPage);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(), any(NewsPageObject.class))).thenReturn(new ArrayList<>());

    assertNull(newsService.getNewsActivityId("1"));

    MetadataItem metadataItem = mock(MetadataItem.class);
    Map<String, String> properties = new HashMap<>();
    properties.put("activities", "4:11; 5:12");
    when(metadataItem.getProperties()).thenReturn(properties);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(),
                                                             any(NewsPageObject.class))).thenReturn(List.of(metadataItem));

    assertEquals("11", newsService.getNewsActivityId("1"));
  }

  @Test
  public void testPostNoteArticleShouldPostTheSpaceNoteAsANewsArticle() throws Exception {
    Page note = spaceNote();
    note.setActivityId(LEGACY_ACTIVITY_ID);
    NewsService service = spaceNoteService(Collections.emptyList());
    Page storedNote = spaceNote();
    storedNote.setActivityId(LEGACY_ACTIVITY_ID);
    when(noteService.getNoteById("12")).thenReturn(storedNote);
    News postedArticle = new News();
    doAnswer(invocation -> {
      storedNote.setActivityId(ACTIVITY_ID);
      return postedArticle;
    }).when(service).postNews(any(News.class), eq("john"));

    News result = service.postNoteArticle(note, johnIdentity);

    assertEquals(postedArticle, result);
    assertEquals(ACTIVITY_ID, result.getActivityId());
    ArgumentCaptor<News> articleCaptor = ArgumentCaptor.forClass(News.class);
    verify(service).postNews(articleCaptor.capture(), eq("john"));
    News article = articleCaptor.getValue();
    assertEquals("12", article.getId());
    assertEquals("3", article.getSpaceId());
    assertEquals("Note title", article.getTitle());
    assertEquals("<p>Note content</p>", article.getBody());
    assertEquals(NewsService.POSTED, article.getPublicationState());
    assertTrue(article.isActivityPosted());
    assertTrue(article.isFromExternalPage());
    assertFalse(article.isFromDraft());
    assertFalse(article.isPublished());
    ArgumentCaptor<NewsPageObject> pageObjectCaptor = ArgumentCaptor.forClass(NewsPageObject.class);
    verify(metadataService, atLeast(1)).getMetadataItemsByMetadataAndObject(eq(NewsService.NEWS_METADATA_KEY),
                                                                           pageObjectCaptor.capture());
    assertEquals("12", pageObjectCaptor.getAllValues().get(0).getId());
    assertEquals(3L, pageObjectCaptor.getAllValues().get(0).getSpaceId());
  }

  @Test
  public void testPostNoteArticleShouldReturnADisplayedArticleWithoutPostingItTwice() throws Exception {
    Page note = spaceNote();
    NewsService service = spaceNoteService(List.of(new MetadataItem()));
    News existingArticle = existingArticle(NewsService.POSTED, true);
    doReturn(existingArticle).when(service).getNewsArticleById("12");
    doReturn(new News()).when(service).postNews(any(News.class), anyString());
    doReturn(new News()).when(service).updateNews(any(News.class), anyString(), any(), anyBoolean(), anyString(), anyString());

    News result = service.postNoteArticle(note, johnIdentity);

    assertEquals(existingArticle, result);
    assertEquals(ACTIVITY_ID, result.getActivityId());
    verify(service, never()).postNews(any(News.class), anyString());
    verify(service, never()).updateNews(any(News.class), anyString(), any(), anyBoolean(), anyString(), anyString());
  }

  @Test
  public void testPostNoteArticleShouldPostAScheduledArticleNow() throws Exception {
    Page note = spaceNote();
    NewsService service = spaceNoteService(List.of(new MetadataItem()));
    News scheduledArticle = existingArticle(NewsService.STAGED, true);
    News postedArticle = existingArticle(NewsService.POSTED, true);
    doReturn(scheduledArticle).when(service).getNewsArticleById("12");
    doReturn(postedArticle).when(service).postNews(scheduledArticle, "john");
    doReturn(new News()).when(service).updateNews(any(News.class), anyString(), any(), anyBoolean(), anyString(), anyString());

    News result = service.postNoteArticle(note, johnIdentity);

    assertEquals(postedArticle, result);
    assertEquals(ACTIVITY_ID, result.getActivityId());
    verify(service).postNews(scheduledArticle, "john");
    verify(service, never()).updateNews(any(News.class), anyString(), any(), anyBoolean(), anyString(), anyString());
  }

  @Test
  public void testPostNoteArticleShouldDisplayInTheStreamAnArticlePostedWithoutActivity() throws Exception {
    Page note = spaceNote();
    NewsService service = spaceNoteService(List.of(new MetadataItem()));
    News hiddenArticle = existingArticle(NewsService.POSTED, false);
    News displayedArticle = existingArticle(NewsService.POSTED, true);
    doReturn(hiddenArticle).when(service).getNewsArticleById("12");
    doReturn(new News()).when(service).postNews(any(News.class), anyString());
    doReturn(displayedArticle).when(service)
                              .updateNews(hiddenArticle, "john", true, false, "article", "POSTING_AND_PUBLISHING");

    News result = service.postNoteArticle(note, johnIdentity);

    assertEquals(displayedArticle, result);
    assertEquals(ACTIVITY_ID, result.getActivityId());
    assertTrue(hiddenArticle.isActivityPosted());
    verify(service).updateNews(hiddenArticle, "john", true, false, "article", "POSTING_AND_PUBLISHING");
    verify(service, never()).postNews(any(News.class), anyString());
  }

  @Test(expected = IllegalStateException.class)
  public void testPostNoteArticleShouldFailWhenThePostedArticleHasNoActivity() throws Exception {
    Page note = spaceNote();
    note.setActivityId(null);
    NewsService service = spaceNoteService(Collections.emptyList());
    when(noteService.getNoteById("12")).thenReturn(note);
    doReturn(new News()).when(service).postNews(any(News.class), eq("john"));

    service.postNoteArticle(note, johnIdentity);
  }

  @Test(expected = IllegalAccessException.class)
  public void testPostNoteArticleShouldRefuseAUserWhoCannotCreateNewsInTheSpace() throws Exception {
    Page note = spaceNote();
    Space space = space();
    NewsService service = spy(newsService);
    when(spaceService.getSpaceByGroupId("/spaces/engineering")).thenReturn(space);
    when(spaceService.canRedactOnSpace(space, johnIdentity)).thenReturn(false);

    try {
      service.postNoteArticle(note, johnIdentity);
    } finally {
      verify(service, never()).postNews(any(News.class), anyString());
    }
  }

  @Test
  public void testPostNoteArticleShouldNotHandleANoteOutsideASpace() throws Exception {
    NewsService service = spy(newsService);
    Page personalNote = spaceNote();
    personalNote.setWikiType("user");
    personalNote.setWikiOwner("john");
    Page orphanSpaceNote = spaceNote();

    assertNull(service.postNoteArticle(personalNote, johnIdentity));
    assertNull(service.postNoteArticle(orphanSpaceNote, johnIdentity));
    assertNull(service.postNoteArticle(null, johnIdentity));
    verify(service, never()).postNews(any(News.class), anyString());
  }

  private NewsService spaceNoteService(List<MetadataItem> newsPageItems) {
    Space space = space();
    when(noteService.getNoteById("12")).thenReturn(spaceNote());
    when(spaceService.getSpaceByGroupId("/spaces/engineering")).thenReturn(space);
    when(spaceService.canRedactOnSpace(space, johnIdentity)).thenReturn(true);
    when(metadataService.getMetadataItemsByMetadataAndObject(eq(NewsService.NEWS_METADATA_KEY),
                                                             any(NewsPageObject.class))).thenReturn(newsPageItems);
    return spy(newsService);
  }

  private News existingArticle(String publicationState, boolean activityPosted) {
    News article = new News();
    article.setId("12");
    article.setSpaceId("3");
    article.setPublicationState(publicationState);
    article.setActivityPosted(activityPosted);
    article.setSharedInSpacesList(new ArrayList<>());
    return article;
  }

  private Page spaceNote() {
    Page note = new Page("note");
    note.setId("12");
    note.setWikiType("group");
    note.setWikiOwner("/spaces/engineering");
    note.setTitle("Note title");
    note.setContent("<p>Note content</p>");
    note.setActivityId(ACTIVITY_ID);
    return note;
  }

  @Test
  public void testDeleteTranslationRemovesItsFavorites() throws Exception {
    NewsService spiedService = spy(newsService);
    News article = new News();
    article.setId("1");
    doReturn(article).when(spiedService).getNewsArticleByIdAndLang("1", "fr");

    spiedService.deleteVersionsByArticleIdAndLang("1", "fr");

    verify(noteService).deleteVersionsByNoteIdAndLang(1L, "fr");
    verify(indexingService).unindex(NewsIndexingServiceConnector.TYPE, "1-fr");
    // A translation's favorites are items on ("news", <page id>-<lang>)
    verify(metadataService).deleteMetadataItemsByObject(org.mockito.ArgumentMatchers.argThat(object -> object != null
        && NewsUtils.NEWS_METADATA_OBJECT_TYPE.equals(object.getType()) && "1-fr".equals(object.getId())));
    verify(metadataService, never()).deleteMetadataItemsByObject(org.mockito.ArgumentMatchers.argThat(object -> object != null
        && NewsUtils.NEWS_METADATA_OBJECT_TYPE.equals(object.getType()) && "1".equals(object.getId())));
  }

  @Test
  public void testGetArticleLanguagesIsNotFoundForMissingOrHiddenArticle() throws Exception {
    NewsService spiedService = spy(newsService);
    News article = new News();
    article.setId("5");
    doReturn(null).when(spiedService).getNewsArticleByIdAndLang("4", null);
    doReturn(article).when(spiedService).getNewsArticleByIdAndLang("5", null);
    doReturn(false).when(spiedService).canViewNews(article, "john");

    ObjectNotFoundException missing = assertThrows(ObjectNotFoundException.class,
                                                   () -> spiedService.getArticleLanguages("4", true, "john"));
    ObjectNotFoundException hidden = assertThrows(ObjectNotFoundException.class,
                                                  () -> spiedService.getArticleLanguages("5", true, "john"));
    assertEquals(missing.getClass(), hidden.getClass());
    verify(noteService, never()).getPageAvailableTranslationLanguages(anyLong(), anyBoolean());
  }

  @Test
  public void testGetArticleLanguagesIsNotFoundForDeletedArticle() throws Exception {
    NewsService spiedService = spy(newsService);
    News article = new News();
    article.setId("6");
    article.setDeleted(true);
    doReturn(article).when(spiedService).getNewsArticleByIdAndLang("6", null);
    doReturn(true).when(spiedService).canViewNews(article, "john");

    assertThrows(ObjectNotFoundException.class, () -> spiedService.getArticleLanguages("6", true, "john"));
    verify(noteService, never()).getPageAvailableTranslationLanguages(anyLong(), anyBoolean());
  }

  @Test
  public void testGetArticleLanguagesIsNotFoundForPageThatIsNotAnArticle() throws Exception {
    Page notePage = new Page();
    notePage.setId("7");
    notePage.setWikiType(PortalConfig.USER_TYPE);
    notePage.setWikiOwner("john");
    when(noteService.getNoteById("7")).thenReturn(notePage);
    when(metadataService.getMetadataItemsByMetadataAndObject(any(MetadataKey.class),
                                                             any(MetadataObject.class))).thenReturn(Collections.emptyList());

    assertThrows(ObjectNotFoundException.class, () -> newsService.getArticleLanguages("7", true, "john"));
    verify(noteService).getNoteById("7");
    verify(noteService, never()).getPageAvailableTranslationLanguages(anyLong(), anyBoolean());
  }

  @Test
  public void testGetArticleLanguagesIsNotFoundForMalformedId() throws Exception {
    assertThrows(ObjectNotFoundException.class, () -> newsService.getArticleLanguages("abc", false, "john"));
    verify(noteService, never()).getPageAvailableTranslationLanguages(anyLong(), anyBoolean());
  }

  @Test
  public void testGetArticleLanguagesWithoutDraftsForViewerOnly() throws Exception {
    NewsService spiedService = spy(newsService);
    News article = new News();
    article.setId("5");
    doReturn(article).when(spiedService).getNewsArticleByIdAndLang("5", null);
    doReturn(true).when(spiedService).canViewNews(article, "john");
    doReturn(false).when(spiedService).canEditNews(article, "john");
    when(noteService.getPageAvailableTranslationLanguages(5L, false)).thenReturn(List.of("fr"));
    when(noteService.getPageAvailableTranslationLanguages(5L, true)).thenReturn(List.of("fr", "de"));

    assertEquals(List.of("fr"), spiedService.getArticleLanguages("5", true, "john"));
    verify(noteService, never()).getPageAvailableTranslationLanguages(5L, true);
  }

  @Test
  public void testGetArticleLanguagesWithDraftsForEditorOnlyWhenRequested() throws Exception {
    NewsService spiedService = spy(newsService);
    News article = new News();
    article.setId("5");
    doReturn(article).when(spiedService).getNewsArticleByIdAndLang("5", null);
    doReturn(true).when(spiedService).canViewNews(article, "john");
    doReturn(true).when(spiedService).canEditNews(article, "john");
    when(noteService.getPageAvailableTranslationLanguages(5L, false)).thenReturn(List.of("fr"));
    when(noteService.getPageAvailableTranslationLanguages(5L, true)).thenReturn(List.of("fr", "de"));

    assertEquals(List.of("fr", "de"), spiedService.getArticleLanguages("5", true, "john"));
    assertEquals(List.of("fr"), spiedService.getArticleLanguages("5", false, "john"));
  }

  private Space space() {
    Space space = new Space();
    space.setId("3");
    space.setGroupId("/spaces/engineering");
    return space;
  }

  @Test
  public void testGetNewsKeepsOnlyTheSpacesTheUserCanView() throws Exception {
    Identity identity = spaceViewer("mary");
    NewsFilter filter = spacesFilter("1", "2");

    newsService.getNews(filter, identity);

    NEWS_UTILS.verify(() -> NewsUtils.getMyFilteredSpacesIds(identity, List.of("1")));
    verify(metadataService).getMetadataItemsByFilter(any(), anyLong(), anyLong());
  }

  @Test
  public void testGetNewsOfASpaceTheUserCanViewQueriesThatSpace() throws Exception {
    Identity identity = spaceViewer("mary");
    NewsFilter filter = spacesFilter("1");

    newsService.getNews(filter, identity);

    assertEquals(List.of("1"), filter.getSpaces());
    NEWS_UTILS.verify(() -> NewsUtils.getMyFilteredSpacesIds(identity, List.of("1")));
    verify(metadataService).getMetadataItemsByFilter(any(), anyLong(), anyLong());
  }

  @Test
  public void testGetNewsOfOnlySpacesTheUserCannotViewGivesNoNews() throws Exception {
    Identity identity = spaceViewer("mary");
    List<NewsFilter> filters = new ArrayList<>();
    filters.add(spacesFilter("2"));
    filters.add(spacesFilter("2", "404", "notANumber"));
    NewsFilter pinned = spacesFilter("2");
    pinned.setPublishedNews(true);
    filters.add(pinned);
    NewsFilter drafts = spacesFilter("2");
    drafts.setDraftNews(true);
    filters.add(drafts);
    NewsFilter scheduled = spacesFilter("2");
    scheduled.setScheduledNews(true);
    filters.add(scheduled);
    NewsFilter authored = spacesFilter("2");
    authored.setAuthor("mary");
    filters.add(authored);

    for (NewsFilter filter : filters) {
      assertTrue(newsService.getNews(filter, identity).isEmpty());
    }

    NEWS_UTILS.verify(() -> NewsUtils.getMyFilteredSpacesIds(eq(identity), any()), never());
    verify(metadataService, never()).getMetadataItemsByFilter(any(), anyLong(), anyLong());
  }

  @Test
  public void testGetNewsWithSearchTextKeepsTheSpaceIdentities() throws Exception {
    Identity identity = spaceViewer("mary");
    NewsFilter filter = spacesFilter("10");
    filter.setSearchText("roadmap");

    newsService.getNews(filter, identity);

    assertEquals(List.of("10"), filter.getSpaces());
    verify(newsSearchConnector).search(any(), eq(filter));
    verify(spaceService, never()).getSpaceById(nullable(String.class));
  }

  /**
   * @param username the user name of the returned identity, who can view the
   *          space "1" and not the space "2"
   * @return the identity
   */
  private Identity spaceViewer(String username) {
    Identity identity = mock(Identity.class);
    when(identity.getUserId()).thenReturn(username);
    org.exoplatform.social.core.identity.model.Identity userIdentity =
                                                                     mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(userIdentity.getId()).thenReturn("7");
    when(identityManager.getOrCreateUserIdentity(username)).thenReturn(userIdentity);
    Space viewableSpace = mock(Space.class);
    Space otherSpace = mock(Space.class);
    when(spaceService.getSpaceById("1")).thenReturn(viewableSpace);
    when(spaceService.getSpaceById("2")).thenReturn(otherSpace);
    when(spaceService.canViewSpace(viewableSpace, username)).thenReturn(true);
    when(spaceService.canViewSpace(otherSpace, username)).thenReturn(false);
    return identity;
  }

  private NewsFilter spacesFilter(String... spaceIds) {
    NewsFilter filter = new NewsFilter();
    filter.setSpaces(new ArrayList<>(List.of(spaceIds)));
    filter.setOffset(0);
    filter.setLimit(10);
    return filter;
  }

  @Test
  public void testCreateNewsPostedByANonPublisherGetsTheSpaceAudience() throws Exception {
    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, audienceOfCreatedPostedNews(false, NewsUtils.ALL_NEWS_AUDIENCE));
  }

  @Test
  public void testCreateNewsPostedByAPublisherKeepsItsAudience() throws Exception {
    assertEquals(NewsUtils.ALL_NEWS_AUDIENCE, audienceOfCreatedPostedNews(true, NewsUtils.ALL_NEWS_AUDIENCE));
  }

  @Test
  public void testScheduleNewsFromDraftByANonPublisherGetsTheSpaceAudience() throws Exception {
    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, audienceOfScheduledNews(false, DRAFT));
  }

  @Test
  public void testScheduleNewsFromDraftByAPublisherKeepsItsAudience() throws Exception {
    assertEquals(NewsUtils.ALL_NEWS_AUDIENCE, audienceOfScheduledNews(true, DRAFT));
  }

  @Test
  public void testScheduleNewsFromAnExistingPageByANonPublisherGetsTheSpaceAudience() throws Exception {
    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, audienceOfScheduledNews(false, "EXISTING_PAGE"));
  }

  @Test
  public void testScheduleNewsFromAnExistingPageByAPublisherKeepsItsAudience() throws Exception {
    assertEquals(NewsUtils.ALL_NEWS_AUDIENCE, audienceOfScheduledNews(true, "EXISTING_PAGE"));
  }

  @Test
  public void testCreateDraftArticleByANonPublisherGetsTheSpaceAudience() throws Exception {
    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, audienceOfCreatedDraft(false));
  }

  @Test
  public void testCreateDraftArticleByAPublisherKeepsItsAudience() throws Exception {
    assertEquals(NewsUtils.ALL_NEWS_AUDIENCE, audienceOfCreatedDraft(true));
  }

  @Test
  public void testCreateDraftForAnExistingPageByANonPublisherGetsTheSpaceAudience() throws Exception {
    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, audienceOfDraftForExistingPage(false));
  }

  @Test
  public void testCreateDraftForAnExistingPageByAPublisherKeepsItsAudience() throws Exception {
    assertEquals(NewsUtils.ALL_NEWS_AUDIENCE, audienceOfDraftForExistingPage(true));
  }

  @Test
  public void testCreateNewsArticlePageDirectlyKeepsTheAudienceItIsGiven() throws Exception {
    Space space = mockSpace();
    mockIdentity();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(false);
    mockNewArticlePage(space);
    News article = new News();
    article.setAuthor("john");
    article.setTitle("news article");
    article.setBody("news body");
    article.setPublicationState(POSTED);
    article.setId("1");
    article.setSpaceId("1");
    article.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);

    newsService.createNewsArticlePage(article, "john");

    assertEquals(NewsUtils.ALL_NEWS_AUDIENCE, storedAudience());
  }

  private String audienceOfCreatedPostedNews(boolean canPublish, String requestedAudience) throws Exception {
    return propertiesOfCreatedPostedNews(canPublish, requestedAudience, false).get("audience");
  }

  private Map<String, String> propertiesOfCreatedPostedNews(boolean canPublish,
                                                            String requestedAudience,
                                                            boolean requestedPublished) throws Exception {
    Space space = mockSpace();
    Identity identity = mockIdentity();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(canPublish);
    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);
    mockNewArticlePage(space);
    News article = new News();
    article.setAuthor("john");
    article.setTitle("news article");
    article.setBody("news body");
    article.setPublicationState(POSTED);
    article.setId("1");
    article.setSpaceId("1");
    article.setAudience(requestedAudience);
    article.setPublished(requestedPublished);

    newsService.createNews(article, identity);

    return storedPageProperties();
  }

  private String audienceOfScheduledNews(boolean canPublish, String newsObjectType) throws Exception {
    return propertiesOfScheduledNews(canPublish, newsObjectType, NewsUtils.ALL_NEWS_AUDIENCE, false).get("audience");
  }

  private Map<String, String> propertiesOfScheduledNews(boolean canPublish,
                                                        String newsObjectType,
                                                        String requestedAudience,
                                                        boolean requestedPublished) throws Exception {
    Space space = mockSpace();
    Identity identity = mockIdentity();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(canPublish);
    when(spaceService.isRedactor(any(Space.class), anyString())).thenReturn(true);
    mockNewArticlePage(space);
    Page existingPage = mock(Page.class);
    when(existingPage.getId()).thenReturn("1");
    when(noteService.getNoteById("1")).thenReturn(existingPage);
    News article = new News();
    article.setAuthor("john");
    article.setTitle("news article");
    article.setBody("news body");
    article.setPublicationState("staged");
    article.setId("1");
    article.setSpaceId("1");
    article.setAudience(requestedAudience);
    article.setPublished(requestedPublished);
    article.setSchedulePostDate("2030-05-30T08:00:00Z");

    newsService.scheduleNews(article, identity, newsObjectType);

    return storedPageProperties();
  }

  private String audienceOfCreatedDraft(boolean canPublish) throws Exception {
    Space space = mockSpace();
    mockIdentity();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(canPublish);
    mockNewArticlePage(space);
    DraftPage draftPage = new DraftPage();
    draftPage.setId("1");
    draftPage.setContent("body");
    draftPage.setAuthor("john");
    when(noteService.createDraftForNewPage(any(DraftPage.class), anyLong(), anyLong())).thenReturn(draftPage);
    News draft = new News();
    draft.setAuthor("john");
    draft.setTitle("draft");
    draft.setBody("body");
    draft.setPublicationState("draft");
    draft.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);

    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);
    draft.setSpaceId("1");

    NEWS_UTILS.clearInvocations();
    newsService.createNews(draft, mockIdentity());

    return permissionsAudience();
  }

  private String audienceOfDraftForExistingPage(boolean canPublish) throws Exception {
    Space space = mockSpace();
    mockIdentity();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(canPublish);
    org.exoplatform.social.core.identity.model.Identity creator = mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(creator.getId()).thenReturn("1");
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(creator);
    Page existingPage = mock(Page.class);
    when(existingPage.getId()).thenReturn("1");
    DraftPage draftPage = new DraftPage();
    draftPage.setId("2");
    draftPage.setContent("body");
    draftPage.setAuthor("john");
    when(noteService.createDraftForExistPage(any(DraftPage.class),
                                             any(Page.class),
                                             nullable(String.class),
                                             anyLong(),
                                             anyString())).thenReturn(draftPage);
    News draft = new News();
    draft.setAuthor("john");
    draft.setTitle("draft");
    draft.setBody("body");
    draft.setSpaceId("1");
    draft.setPublicationState("draft");
    draft.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);

    when(noteService.getNoteById("1")).thenReturn(existingPage);
    when(spaceService.isRedactor(any(Space.class), anyString())).thenReturn(true);
    News stored = new News();
    stored.setId("1");
    stored.setSpaceId("1");
    NewsService service = spy(newsService);
    doReturn(stored).when(service).getNewsById(eq("1"), any(), eq(false), eq("latest_draft"));
    draft.setId("1");

    NEWS_UTILS.clearInvocations();
    service.updateNews(draft, "john", null, false, "latest_draft", "CONTENT_AND_TITLE");

    return permissionsAudience();
  }

  private void mockNewArticlePage(Space space) throws Exception {
    Wiki wiki = mock(Wiki.class);
    when(wikiService.getWikiByTypeAndOwner(anyString(), anyString())).thenReturn(wiki);
    org.exoplatform.wiki.model.Page rootPage = mock(org.exoplatform.wiki.model.Page.class);
    when(rootPage.getName()).thenReturn(NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME);
    when(rootPage.getId()).thenReturn("1");
    when(noteService.getNoteOfNoteBookByName("group",
                                             space.getGroupId(),
                                             NEWS_ARTICLES_ROOT_NOTE_PAGE_NAME)).thenReturn(rootPage);
    Page createdPage = mock(Page.class);
    when(createdPage.getId()).thenReturn("1");
    when(noteService.createNote(any(Wiki.class), anyString(), any(Page.class), any(Identity.class), anyBoolean())).thenReturn(createdPage);
    PageVersion pageVersion = mock(PageVersion.class);
    when(pageVersion.getId()).thenReturn("5");
    when(noteService.getPublishedVersionByPageIdAndLang(1L, null)).thenReturn(pageVersion);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(new org.exoplatform.social.core.identity.model.Identity("1"));
  }

  @Test
  public void testCreateNewsPostedByANonPublisherIsNotPublished() throws Exception {
    Map<String, String> stored = propertiesOfCreatedPostedNews(false, NewsUtils.ALL_NEWS_AUDIENCE, true);

    assertEquals("false", stored.get("published"));
    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, stored.get("audience"));
    verify(metadataService, never()).updateMetadataItem(any(MetadataItem.class), anyLong(), anyBoolean());
  }

  @Test
  public void testCreateNewsPostedByAPublisherKeepsItsPublication() throws Exception {
    assertEquals("true", propertiesOfCreatedPostedNews(true, NewsUtils.ALL_NEWS_AUDIENCE, true).get("published"));
  }

  @Test
  public void testCreateNewsPostedByANonPublisherWithoutAudienceGetsTheSpaceAudience() throws Exception {
    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, audienceOfCreatedPostedNews(false, ""));
  }

  @Test
  public void testScheduleNewsFromDraftByANonPublisherIsNotPublishedAndHasTheSpaceAudienceWhenNoneIsGiven() throws Exception {
    Map<String, String> stored = propertiesOfScheduledNews(false, DRAFT, "", true);

    assertEquals("false", stored.get("published"));
    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, stored.get("audience"));
  }

  @Test
  public void testScheduleNewsFromAnExistingPageByANonPublisherIsNotPublishedAndHasTheSpaceAudienceWhenNoneIsGiven() throws Exception {
    Map<String, String> stored = propertiesOfScheduledNews(false, "EXISTING_PAGE", "", true);

    assertEquals("false", stored.get("published"));
    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, stored.get("audience"));
  }

  @Test
  public void testUpdateNewsByANonPublisherKeepsTheStoredAudience() throws Exception {
    News news = mockUpdatableArticle();
    mockUpdaterProfile();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(false);
    News stored = new News();
    stored.setId("1");
    stored.setSpaceId("1");
    stored.setPublicationState(POSTED);
    stored.setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
    NewsService service = spy(newsService);
    doReturn(stored).when(service).getNewsById(eq("1"), any(), eq(false), eq(ARTICLE.name().toLowerCase()));
    news.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);

    service.updateNews(news, "john", null, false, ARTICLE.name().toLowerCase(), POSTING_AND_PUBLISHING.name());

    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, news.getAudience());
    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, storedItemAudience());
  }

  @Test
  public void testUpdateNewsByAPublisherChangesTheAudience() throws Exception {
    News news = mockUpdatableArticle();
    mockUpdaterProfile();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(true);
    News stored = new News();
    stored.setId("1");
    stored.setSpaceId("1");
    stored.setPublicationState(POSTED);
    stored.setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
    NewsService service = spy(newsService);
    doReturn(stored).when(service).getNewsById(eq("1"), any(), eq(false), eq(ARTICLE.name().toLowerCase()));
    news.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);

    service.updateNews(news, "john", null, false, ARTICLE.name().toLowerCase(), POSTING_AND_PUBLISHING.name());

    assertEquals(NewsUtils.ALL_NEWS_AUDIENCE, storedItemAudience());
  }

  @Test
  public void testScheduleNewsOfAnArticleByANonPublisherKeepsTheStoredAudience() throws Exception {
    News news = mockUpdatableArticle();
    mockUpdaterProfile();
    Identity identity = mockIdentity();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(false);
    News stored = new News();
    stored.setId("1");
    stored.setSpaceId("1");
    stored.setPublicationState(POSTED);
    stored.setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
    NewsService service = spy(newsService);
    doReturn(stored).when(service).getNewsArticleById("1");
    news.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);
    news.setSchedulePostDate("2030-05-30T08:00:00Z");

    service.scheduleNews(news, identity, ARTICLE.name());

    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, storedItemAudience());
  }

  @Test
  public void testUpdateLatestDraftStoresTheDraftInTheStoredSpace() throws Exception {
    mockSpace();
    mockIdentity();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(false);
    when(spaceService.isRedactor(any(Space.class), anyString())).thenReturn(true);
    org.exoplatform.social.core.identity.model.Identity creator = mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(creator.getId()).thenReturn("1");
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(creator);
    Page existingPage = mock(Page.class);
    when(existingPage.getId()).thenReturn("1");
    when(noteService.getNoteById("1")).thenReturn(existingPage);
    DraftPage draftPage = new DraftPage();
    draftPage.setId("2");
    draftPage.setContent("body");
    draftPage.setAuthor("john");
    when(noteService.createDraftForExistPage(any(DraftPage.class),
                                             any(Page.class),
                                             nullable(String.class),
                                             anyLong(),
                                             anyString())).thenReturn(draftPage);
    News stored = new News();
    stored.setId("1");
    stored.setSpaceId("1");
    NewsService service = spy(newsService);
    doReturn(stored).when(service).getNewsById(eq("1"), any(), eq(false), eq("latest_draft"));
    News request = new News();
    request.setId("1");
    request.setSpaceId("2");
    request.setTitle("draft");
    request.setBody("body");
    request.setPublicationState("draft");

    service.updateNews(request, "john", null, false, "latest_draft", "CONTENT_AND_TITLE");

    ArgumentCaptor<MetadataObject> object = ArgumentCaptor.forClass(MetadataObject.class);
    verify(metadataService).createMetadataItem(object.capture(), any(MetadataKey.class), any(), anyLong(), anyBoolean());
    assertEquals(1L, object.getValue().getSpaceId());
    assertEquals("1", request.getSpaceId());
  }

  @Test
  public void testReferToNoteByANonPublisherKeepsTheStoredAudience() throws Exception {
    News news = mockUpdatableArticle();
    mockUpdaterProfile();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(false);
    News stored = new News();
    stored.setId("1");
    stored.setSpaceId("1");
    stored.setPublicationState(POSTED);
    stored.setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
    NewsService service = spy(newsService);
    doReturn(stored).when(service).getNewsById(eq("1"), any(), eq(false), eq(ARTICLE.name().toLowerCase()));
    news.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);

    service.updateNews(news, "john", null, false, ARTICLE.name().toLowerCase(), "PAGE_REFERENCE");

    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, storedItemAudience());
  }

  @Test
  public void testAddATranslationByANonPublisherGivesItsFilesTheStoredAudience() throws Exception {
    News news = mockUpdatableArticle();
    mockUpdaterProfile();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(false);
    PageVersion translation = mock(PageVersion.class);
    when(translation.getId()).thenReturn("7");
    when(translation.getContent()).thenReturn("corps");
    when(noteService.getPublishedVersionByPageIdAndLang(1L, "fr")).thenReturn(translation);
    News stored = new News();
    stored.setId("1");
    stored.setSpaceId("1");
    stored.setPublicationState(POSTED);
    stored.setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
    NewsService service = spy(newsService);
    doReturn(stored).when(service).getNewsById(eq("1"), any(), eq(false), eq(ARTICLE.name().toLowerCase()));
    doReturn(stored).when(service).getNewsArticleById("1");
    news.setLang("fr");
    news.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);

    NEWS_UTILS.clearInvocations();
    service.updateNews(news, "john", null, false, ARTICLE.name().toLowerCase(), "CONTENT_AND_TITLE");

    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, permissionsAudience());
  }

  @Test
  public void testUpdateDraftByANonPublisherTakesTheSpaceAudienceWhenNoneIsStored() throws Exception {
    News news = mockUpdatableArticle();
    mockUpdaterProfile();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(false);
    DraftPage draftPage = new DraftPage();
    draftPage.setId("1");
    draftPage.setContent("body");
    when(noteService.getDraftNoteById(anyString(), anyString())).thenReturn(draftPage);
    when(noteService.updateDraftForNewPage(any(DraftPage.class), anyLong(), anyLong())).thenReturn(draftPage);
    News stored = new News();
    stored.setId("1");
    stored.setSpaceId("1");
    NewsService service = spy(newsService);
    doReturn(stored).when(service).getNewsById(eq("1"), any(), eq(false), eq("draft"));
    news.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);

    NEWS_UTILS.clearInvocations();
    service.updateNews(news, "john", null, false, "draft", "CONTENT_AND_TITLE");

    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, permissionsAudience());
  }

  @Test
  public void testCreateNewsDoesNotStoreTheKeysTheServiceOwnsFromTheParameters() throws Exception {
    Space space = mockSpace();
    Identity identity = mockIdentity();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(true);
    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);
    mockNewArticlePage(space);
    News article = new News();
    article.setAuthor("john");
    article.setTitle("news article");
    article.setBody("news body");
    article.setPublicationState(POSTED);
    article.setId("1");
    article.setSpaceId("1");
    article.setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
    article.setParameters(new HashMap<>(Map.of("activities", "1:99", "viewers", "3", "viewsCount", "50", "eventId", "12")));

    newsService.createNews(article, identity);

    Map<String, String> stored = storedPageProperties();
    assertFalse(stored.containsKey("activities"));
    assertFalse(stored.containsKey("viewers"));
    assertFalse(stored.containsKey("viewsCount"));
    assertEquals("12", stored.get("eventId"));
  }

  @Test
  public void testCreateNewsStoresNoneOfTheKeysTheServiceOwnsFromTheParameters() throws Exception {
    Space space = mockSpace();
    Identity identity = mockIdentity();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(true);
    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);
    mockNewArticlePage(space);
    News article = new News();
    article.setAuthor("john");
    article.setTitle("news article");
    article.setBody("news body");
    article.setPublicationState(POSTED);
    article.setId("1");
    article.setSpaceId("1");
    article.setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
    Map<String, String> parameters = new HashMap<>();
    for (String key : List.of(NewsService.NEWS_AUDIENCE, NewsService.PUBLISHED, NewsService.NEWS_PUBLICATION_STATE,
                              NewsService.NEWS_ACTIVITY_POSTED, NewsService.NEWS_ACTIVITY_CATEGORIES, NewsService.NEWS_DELETED,
                              NewsService.PUBLISHER, NewsService.EXTERNAL_PAGE, NewsService.SCHEDULE_POST_DATE,
                              NewsService.UNPUBLISH_SCHEDULED, NewsService.UNPUBLISH_SCHEDULED_DATE, NewsService.PAGE_REFERRED,
                              NewsService.DE_REFER_PAGE_ID, NewsService.NEWS_ACTIVITIES, NewsService.NEWS_VIEWERS,
                              NewsService.NEWS_VIEWS)) {
      parameters.put(key, "injected");
    }
    article.setParameters(parameters);

    newsService.createNews(article, identity);

    Map<String, String> stored = storedPageProperties();
    parameters.keySet().forEach(key -> assertNotEquals(key, "injected", stored.get(key)));
  }

  private String storedItemAudience() {
    return metadataService.getMetadataItemsByMetadataAndObject(mock(MetadataKey.class), mock(MetadataObject.class))
                          .get(0)
                          .getProperties()
                          .get("audience");
  }

  private Map<String, String> storedPageProperties() throws Exception {
    ArgumentCaptor<MetadataObject> object = ArgumentCaptor.forClass(MetadataObject.class);
    @SuppressWarnings("unchecked")
    ArgumentCaptor<Map<String, String>> properties = ArgumentCaptor.forClass(Map.class);
    verify(metadataService, atLeast(1)).createMetadataItem(object.capture(),
                                                           any(MetadataKey.class),
                                                           properties.capture(),
                                                           anyLong(),
                                                           anyBoolean());
    for (int i = 0; i < object.getAllValues().size(); i++) {
      if (object.getAllValues().get(i) instanceof NewsPageObject) {
        return properties.getAllValues().get(i);
      }
    }
    throw new AssertionError("The article page metadata is not created");
  }

  @Test
  public void testCreateNewsKeepsTheComputedMetadataWhateverTheParametersCarry() throws Exception {
    Space space = mockSpace();
    Identity identity = mockIdentity();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(false);
    when(spaceService.canRedactOnSpace(any(Space.class), any(Identity.class))).thenReturn(true);
    mockNewArticlePage(space);
    News article = new News();
    article.setAuthor("john");
    article.setTitle("news article");
    article.setBody("news body");
    article.setPublicationState(POSTED);
    article.setId("1");
    article.setSpaceId("1");
    article.setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
    article.setParameters(new HashMap<>(Map.of("audience", NewsUtils.ALL_NEWS_AUDIENCE,
                                               "published", "true",
                                               "publicationState", "draft",
                                               "eventId", "12")));

    newsService.createNews(article, identity);

    Map<String, String> stored = storedPageProperties();
    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, stored.get("audience"));
    assertEquals("false", stored.get("published"));
    assertEquals(POSTED, stored.get("publicationState"));
    assertEquals("12", stored.get("eventId"));
  }

  private String storedAudience() throws Exception {
    ArgumentCaptor<MetadataObject> object = ArgumentCaptor.forClass(MetadataObject.class);
    @SuppressWarnings("unchecked")
    ArgumentCaptor<Map<String, String>> properties = ArgumentCaptor.forClass(Map.class);
    verify(metadataService, atLeast(1)).createMetadataItem(object.capture(),
                                                           any(MetadataKey.class),
                                                           properties.capture(),
                                                           anyLong(),
                                                           anyBoolean());
    for (int i = 0; i < object.getAllValues().size(); i++) {
      if (object.getAllValues().get(i) instanceof NewsPageObject) {
        return properties.getAllValues().get(i).get("audience");
      }
    }
    throw new AssertionError("The article page metadata is not created");
  }

  private String permissionsAudience() {
    @SuppressWarnings("unchecked")
    ArgumentCaptor<Map<String, Object>> eventData = ArgumentCaptor.forClass(Map.class);
    NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.UPDATE_CONTENT_PERMISSIONS), any(), eventData.capture()));
    return (String) eventData.getValue().get("audience");
  }

  @Test
  public void testScheduleNewsChecksTheStoredSpaceOfTheArticle() throws Exception {
    mockSpace();
    Identity identity = mockIdentity();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenAnswer(invocation -> "2".equals(invocation.getArgument(0)));
    News stored = new News();
    stored.setId("1");
    stored.setSpaceId("1");
    stored.setPublicationState(POSTED);
    NewsService service = spy(newsService);
    doReturn(stored).when(service).getNewsArticleById("1");
    News request = new News();
    request.setId("1");
    request.setSpaceId("2");
    request.setPublicationState(POSTED);
    NEWS_UTILS.clearInvocations();

    assertThrows(IllegalAccessException.class, () -> service.scheduleNews(request, identity, ARTICLE.name()));

    assertEquals("1", request.getSpaceId());
    NEWS_UTILS.verify(() -> NewsUtils.canPublishNews(eq("2"), any()), never());
    NEWS_UTILS.verify(() -> NewsUtils.broadcastEvent(eq(NewsUtils.UPDATE_PUBLISH_CONTENT), any(), any()), never());
  }

  @Test
  public void testScheduleNewsWritesTheScheduleToTheArticleTheRequestNames() throws Exception {
    News news = mockUpdatableArticle();
    mockUpdaterProfile();
    Identity identity = mockIdentity();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(false);
    News stored = new News();
    stored.setId("1");
    stored.setSpaceId("1");
    stored.setPublicationState(POSTED);
    stored.setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
    NewsService service = spy(newsService);
    doReturn(stored).when(service).getNewsArticleById("1");
    news.setTargetPageId("9");
    news.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);
    news.setSchedulePostDate("2030-05-30T08:00:00Z");

    service.scheduleNews(news, identity, ARTICLE.name());

    verify(noteService).getNoteById("1");
    verify(noteService, never()).getNoteById("9");
    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, storedItemAudience());
  }

  @Test
  public void testAnUpdaterWhoCannotPublishKeepsTheStoredAudienceWhenSavingALatestDraftWithADraft() throws Exception {
    assertEquals(NewsUtils.ALL_NEWS_AUDIENCE, saveLatestDraftWithAnAudience(true, false));
  }

  @Test
  public void testAnUpdaterWhoCanPublishSetsTheAudienceWhenSavingALatestDraft() throws Exception {
    assertEquals(NewsUtils.SPACE_NEWS_AUDIENCE, saveLatestDraftWithAnAudience(false, true));
  }

  @Test
  public void testAnUpdaterWhoCannotPublishKeepsTheStoredAudienceWhenSavingALatestDraftWithoutDraft() throws Exception {
    News news = mockUpdatableArticle();
    NewsService service = mockLatestDraftSave(news, false, false);

    service.updateNews(news, "john", false, false, LATEST_DRAFT.name().toLowerCase(), CONTENT_AND_TITLE.name());

    assertEquals(NewsUtils.ALL_NEWS_AUDIENCE, permissionsAudience());
  }

  private String saveLatestDraftWithAnAudience(boolean existingDraft, boolean canPublish) throws Exception {
    News news = mockUpdatableArticle();
    NewsService service = mockLatestDraftSave(news, existingDraft, canPublish);

    service.updateNews(news, "john", false, false, LATEST_DRAFT.name().toLowerCase(), CONTENT_AND_TITLE.name());

    return permissionsAudience();
  }

  private NewsService mockLatestDraftSave(News news, boolean existingDraft, boolean canPublish) throws Exception {
    mockUpdaterProfile();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(canPublish);
    news.setAudience(NewsUtils.SPACE_NEWS_AUDIENCE);
    news.setBody("corps");
    News stored = new News();
    stored.setId("1");
    stored.setSpaceId("1");
    stored.setOriginalBody("body");
    stored.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);
    DraftPage draft = mock(DraftPage.class);
    when(draft.getId()).thenReturn("5");
    when(draft.getTargetPageId()).thenReturn("1");
    when(draft.getContent()).thenReturn("corps");
    when(noteService.getLatestDraftPageByUserAndTargetPageAndLang(anyLong(),
                                                                  anyString(),
                                                                  nullable(String.class))).thenReturn(existingDraft ? draft : null);
    when(noteService.updateDraftForExistPage(any(DraftPage.class), any(Page.class), any(), anyLong(), anyString())).thenReturn(draft);
    when(noteService.createDraftForExistPage(any(DraftPage.class), any(Page.class), any(), anyLong(), anyString())).thenReturn(draft);
    NewsService service = spy(newsService);
    doReturn(stored).when(service).getNewsById(eq("1"), any(), eq(false), eq(LATEST_DRAFT.name().toLowerCase()));
    NEWS_UTILS.clearInvocations();
    return service;
  }

  @Test
  public void testUpdateNewsChecksAndUpdatesTheStoredSpace() throws Exception {
    mockSpace();
    mockIdentity();
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenAnswer(invocation -> "2".equals(invocation.getArgument(0)));
    News stored = new News();
    stored.setId("1");
    stored.setSpaceId("1");
    stored.setPublicationState(POSTED);
    NewsService service = spy(newsService);
    doReturn(stored).when(service).getNewsById(eq("1"), any(), eq(false), eq(ARTICLE.name().toLowerCase()));
    News request = new News();
    request.setId("1");
    request.setSpaceId("2");
    request.setPublicationState(POSTED);
    request.setCanPublish(true);
    NEWS_UTILS.clearInvocations();

    assertThrows(IllegalAccessException.class,
                 () -> service.updateNews(request,
                                          "john",
                                          true,
                                          true,
                                          ARTICLE.name().toLowerCase(),
                                          POSTING_AND_PUBLISHING.name()));

    assertEquals("1", request.getSpaceId());
    verify(service, never()).publishNews(any(News.class), anyString());
    NEWS_UTILS.verify(() -> NewsUtils.canPublishNews(eq("2"), any()), never());
  }

  /**
   * Regression guard of the capability gate the update already had: an article
   * the viewer has no capability to publish stays published, whatever the
   * right on its stored space.
   */
  @Test
  public void testUpdateNewsOfAnArticleThatCannotBePublishedLeavesAPublishedArticlePublished() throws Exception {
    News news = mockUpdatableArticle();
    mockUpdaterProfile();
    news.setPublished(true);
    news.setCanPublish(false);
    news.setAudience(NewsUtils.ALL_NEWS_AUDIENCE);
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(true);
    NewsService service = spy(newsService);
    doNothing().when(service).unpublishNews(anyString(), anyString(), anyBoolean());

    service.updateNews(news, "john", false, false, ARTICLE.name().toLowerCase(), POSTING_AND_PUBLISHING.name());

    assertTrue(news.isPublished());
    verify(service, never()).unpublishNews(anyString(), anyString(), anyBoolean());
  }

  @Test
  public void testUpdateNewsByAnEditorWithoutThePublishRightOnTheStoredSpaceDoesNotUnpublish() throws Exception {
    News news = mockUpdatableArticle();
    mockUpdaterProfile();
    news.setPublished(true);
    news.setCanPublish(true);
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(false);
    NewsService service = spy(newsService);
    doNothing().when(service).unpublishNews(anyString(), anyString(), anyBoolean());

    service.updateNews(news, "john", false, false, ARTICLE.name().toLowerCase(), POSTING_AND_PUBLISHING.name());

    assertTrue(news.isPublished());
    verify(service, never()).unpublishNews(anyString(), anyString(), anyBoolean());
  }

  @Test
  public void testUpdateNewsByAnEditorWithoutThePublishRightOnTheStoredSpaceDoesNotPublish() throws Exception {
    News news = mockUpdatableArticle();
    mockUpdaterProfile();
    news.setPublished(false);
    news.setCanPublish(true);
    NEWS_UTILS.when(() -> NewsUtils.canPublishNews(any(), any())).thenReturn(false);
    NewsService service = spy(newsService);
    doNothing().when(service).publishNews(any(News.class), anyString());

    service.updateNews(news, "john", false, true, ARTICLE.name().toLowerCase(), POSTING_AND_PUBLISHING.name());

    assertFalse(news.isPublished());
    verify(service, never()).publishNews(any(News.class), anyString());
  }

  private void mockUpdaterProfile() {
    org.exoplatform.social.core.identity.model.Identity updater = mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(updater.getId()).thenReturn("1");
    when(updater.getProfile()).thenReturn(mock(org.exoplatform.social.core.identity.model.Profile.class));
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(updater);
  }
}
