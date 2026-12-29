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
package io.meeds.content.news.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.metadata.MetadataService;
import org.exoplatform.social.metadata.model.Metadata;
import org.exoplatform.social.metadata.model.MetadataItem;

import io.meeds.content.model.ContentEntry;
import io.meeds.content.model.filter.ContentFilter;
import io.meeds.content.news.model.News;
import io.meeds.content.news.model.filter.NewsFilter;
import io.meeds.content.news.service.NewsService;
import io.meeds.content.news.utils.NewsUtils;
import io.meeds.content.utils.ContentUtils;

@RunWith(MockitoJUnitRunner.class)
public class NewsContentTypePluginTest {

  private static final String JOHN = "john";

  @Mock
  private NewsService         newsService;

  @Mock
  private SpaceService        spaceService;

  @Mock
  private IdentityManager     identityManager;

  @Mock
  private MetadataService     metadataService;

  @InjectMocks
  private NewsContentTypePlugin plugin;

  private Identity currentIdentity;

  @Before
  public void setUp() {
    currentIdentity = new Identity(JOHN);
    org.exoplatform.social.core.identity.model.Identity johnIdentity = mock(org.exoplatform.social.core.identity.model.Identity.class);
    lenient().when(johnIdentity.getId()).thenReturn("1");
    lenient().when(identityManager.getOrCreateUserIdentity(JOHN)).thenReturn(johnIdentity);
  }

  @Test
  public void testGetTypeLabelKeyOrder() {
    assertEquals(ContentUtils.CONTENT_TYPE_NEWS, plugin.getType());
    assertEquals("content.list.filter.contentType.news", plugin.getLabelKey());
    assertEquals(10, plugin.getOrder());
  }

  @Test
  public void testSearchReturnsEmptyWhenCategoryLinkedIdsEmpty() throws Exception {
    ContentFilter filter = new ContentFilter();
    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, Collections.emptySet());
    assertTrue(entries.isEmpty());
  }

  @Test
  public void testSearchReturnsEmptyWhenNewsServiceReturnsNull() throws Exception {
    ContentFilter filter = new ContentFilter();
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(null);
    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);
    assertTrue(entries.isEmpty());
  }

  @Test
  public void testSearchMapsNewsToContentEntry() throws Exception {
    ContentFilter filter = new ContentFilter();
    News news = new News();
    news.setId("1");
    news.setTitle("Article Title");
    news.setUrl("/article/1");
    news.setAuthor(JOHN);
    news.setAuthorDisplayName("John Doe");
    news.setSpaceId("space1");
    news.setUpdateDate(new java.util.Date());
    news.setViewsCount(5L);
    news.setCategories(Arrays.asList(1L, 2L));
    news.setCanEdit(true);
    news.setCanDelete(true);
    news.setActivityId("activity1");
    news.setSpaceUrl("/portal/g/:spaces:space1/space-1");
    news.setLang("fr");
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(Arrays.asList(news));
    when(metadataService.getMetadataItemsByMetadataTypeAndObjectIds("attachments",
                                                                    NewsPageAttachmentPlugin.OBJECT_TYPE,
                                                                    List.of("1"))).thenReturn(List.of(attachment("1", "f1"),
                                                                                                      attachment("1", "f2")));
    when(metadataService.getMetadataObjectIds("favorites", "1", "news", 0, 0)).thenReturn(List.of("1"));

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);
    plugin.complete(entries, currentIdentity);

    assertEquals(1, entries.size());
    ContentEntry entry = entries.get(0);
    assertEquals("1", entry.getId());
    assertEquals(ContentUtils.CONTENT_TYPE_NEWS, entry.getContentType());
    assertEquals("Article Title", entry.getTitle());
    assertEquals(JOHN, entry.getAuthorUsername());
    assertEquals(2, entry.getAttachmentsCount());
    assertTrue(entry.isPublished());
    assertTrue(entry.isCanEdit());
    assertEquals("activity1", entry.getActivityId());
    assertEquals("/portal/g/:spaces:space1/space-1", entry.getSpaceUrl());
    assertEquals("fr", entry.getLang());
    assertTrue(entry.isFavorite());
  }

  @Test
  public void testSearchFallsBackToBodyWhenSummaryBlank() throws Exception {
    // No properties/summary set on this article - the summary must fall
    // back to the raw body content, the same way NoteContentTypePlugin
    // already does for notes, instead of showing nothing.
    ContentFilter filter = new ContentFilter();
    News news = new News();
    news.setId("1");
    news.setBody("<p>Some <b>rich</b> article content.</p>");
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(Arrays.asList(news));

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);

    assertEquals(1, entries.size());
    assertEquals("Some rich article content.", entries.get(0).getSummary());
  }

  @Test
  public void testSearchFiltersOutNonAllowedCategoryLinkedIds() throws Exception {
    ContentFilter filter = new ContentFilter();
    News allowed = new News();
    allowed.setId("1");
    News notAllowed = new News();
    notAllowed.setId("2");
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(Arrays.asList(allowed, notAllowed));

    Set<String> categoryLinkedIds = Collections.singleton("1");
    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, categoryLinkedIds);

    assertEquals(1, entries.size());
    assertEquals("1", entries.get(0).getId());
  }

  @Test
  public void testSearchPushesCategoryLinkedIdsDownToNewsFilter() throws Exception {
    ContentFilter filter = new ContentFilter();
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(Collections.emptyList());

    Set<String> categoryLinkedIds = Collections.singleton("1");
    plugin.search(filter, 20, currentIdentity, categoryLinkedIds);

    ArgumentCaptor<NewsFilter> newsFilterCaptor = ArgumentCaptor.forClass(NewsFilter.class);
    verify(newsService).getNews(newsFilterCaptor.capture(), eq(currentIdentity));
    assertEquals(categoryLinkedIds, newsFilterCaptor.getValue().getNewsIds());
  }

  @Test
  public void testSearchUsesSearchNewsWhenTextProvided() throws Exception {
    ContentFilter filter = new ContentFilter();
    filter.setSearchText("keyword");
    org.exoplatform.social.core.identity.model.Identity socialIdentity =
                                                                        new org.exoplatform.social.core.identity.model.Identity("1",
                                                                                                                                JOHN,
                                                                                                                                OrganizationIdentityProvider.NAME,
                                                                                                                                false,
                                                                                                                                true,
                                                                                                                                null,
                                                                                                                                null,
                                                                                                                                null);
    when(identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, JOHN)).thenReturn(socialIdentity);
    when(newsService.searchNews(any(NewsFilter.class), eq(socialIdentity))).thenReturn(Collections.emptyList());

    plugin.search(filter, 20, currentIdentity, null);

    verify(newsService).searchNews(any(NewsFilter.class), eq(socialIdentity));
    verify(newsService, never()).getNews(any(NewsFilter.class), any());
  }

  @Test
  public void testSearchWithTextResolvesSpaceIdentityIds() throws Exception {
    ContentFilter filter = new ContentFilter();
    filter.setSearchText("keyword");
    filter.setSpaces(Arrays.asList("space1"));
    Space space = new Space();
    space.setPrettyName("space1PrettyName");
    when(spaceService.getSpaceById("space1")).thenReturn(space);
    org.exoplatform.social.core.identity.model.Identity spaceIdentity =
                                                                       mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(spaceIdentity.getIdentityId()).thenReturn(42L);
    when(identityManager.getOrCreateSpaceIdentity(anyString())).thenReturn(spaceIdentity);
    when(newsService.searchNews(any(NewsFilter.class), any())).thenAnswer(invocation -> {
      NewsFilter usedFilter = invocation.getArgument(0);
      assertEquals(Arrays.asList("42"), usedFilter.getSpaces());
      return Collections.emptyList();
    });

    plugin.search(filter, 20, currentIdentity, null);

    verify(newsService).searchNews(any(NewsFilter.class), any());
  }

  @Test
  public void testSearchWithMyContentStatusSetsAuthor() throws Exception {
    ContentFilter filter = new ContentFilter();
    filter.setStatus(ContentUtils.STATUS_MY_CONTENT);
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenAnswer(invocation -> {
      NewsFilter usedFilter = invocation.getArgument(0);
      assertEquals(JOHN, usedFilter.getAuthor());
      return Collections.emptyList();
    });

    plugin.search(filter, 20, currentIdentity, null);
  }

  /**
   * EXO-93812: the plain Scheduled listing marks its scheduled articles (staged,
   * or posted with a scheduled unpublish); an article with neither is never
   * marked, whatever the status filter.
   */
  @Test
  public void testScheduledFlagComesFromTheScheduledState() throws Exception {
    ContentFilter filter = new ContentFilter();
    filter.setStatus(ContentUtils.STATUS_SCHEDULED);
    News staged = new News();
    staged.setId("5");
    staged.setPublicationState(NewsService.STAGED);
    News posted = new News();
    posted.setId("6");
    posted.setPublicationState(NewsService.POSTED);
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(Arrays.asList(staged, posted));

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);

    assertEquals(2, entries.size());
    assertTrue(entries.get(0).isScheduled());
    assertFalse(entries.get(1).isScheduled());
  }

  /**
   * EXO-93812: a posted article with a scheduled unpublish is in the
   * Scheduled listing and stays flagged scheduled.
   */
  @Test
  public void testScheduledFlagKeptForPostedArticleWithScheduledUnpublish() throws Exception {
    ContentFilter filter = new ContentFilter();
    filter.setStatus(ContentUtils.STATUS_SCHEDULED);
    News unpublishScheduled = new News();
    unpublishScheduled.setId("8");
    unpublishScheduled.setPublicationState(NewsService.POSTED);
    unpublishScheduled.setScheduleUnpublishDate("2026-12-01 08:00:00");
    News posted = new News();
    posted.setId("9");
    posted.setPublicationState(NewsService.POSTED);
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(Arrays.asList(unpublishScheduled, posted));

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);

    assertTrue(entries.get(0).isScheduled());
    assertFalse(entries.get(1).isScheduled());
  }

  /**
   * EXO-93812: a text search under the Scheduled status asks the service for
   * the scheduled news, and marks scheduled only the scheduled articles.
   */
  @Test
  public void testSearchScheduledWithTextMarksOnlyScheduledArticles() throws Exception {
    ContentFilter filter = new ContentFilter();
    filter.setStatus(ContentUtils.STATUS_SCHEDULED);
    filter.setSearchText("article");
    News posted = new News();
    posted.setId("7");
    posted.setPublicationState(NewsService.POSTED);
    when(newsService.searchNews(any(NewsFilter.class), any())).thenAnswer(invocation -> {
      assertTrue(((NewsFilter) invocation.getArgument(0)).isScheduledNews());
      return Arrays.asList(posted);
    });

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);

    assertEquals(1, entries.size());
    assertFalse(entries.get(0).isScheduled());
  }

  @Test
  public void testSearchWithScheduledStatus() throws Exception {
    ContentFilter filter = new ContentFilter();
    filter.setStatus(ContentUtils.STATUS_SCHEDULED);
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenAnswer(invocation -> {
      NewsFilter usedFilter = invocation.getArgument(0);
      assertTrue(usedFilter.isScheduledNews());
      assertEquals(JOHN, usedFilter.getAuthor());
      return Collections.emptyList();
    });

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);
    assertTrue(entries.isEmpty());
  }

  @Test
  public void testSearchWithDraftStatus() throws Exception {
    ContentFilter filter = new ContentFilter();
    filter.setStatus(ContentUtils.STATUS_DRAFT);
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenAnswer(invocation -> {
      NewsFilter usedFilter = invocation.getArgument(0);
      assertTrue(usedFilter.isDraftNews());
      return Collections.emptyList();
    });

    plugin.search(filter, 20, currentIdentity, null);
  }

  /**
   * EXO-93764: the Content List opens a draft in the news editor, which loads
   * the draft of a published article by that article's id, not the draft's.
   */
  @Test
  public void testSearchDraftsMapsTargetPageId() throws Exception {
    ContentFilter filter = new ContentFilter();
    filter.setStatus(ContentUtils.STATUS_DRAFT);
    News latestDraft = new News();
    latestDraft.setId("12");
    latestDraft.setTargetPageId("3");
    latestDraft.setActivityId("activity3");
    latestDraft.setPublicationState(NewsService.DRAFT);
    News newDraft = new News();
    newDraft.setId("13");
    newDraft.setPublicationState(NewsService.DRAFT);
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(Arrays.asList(latestDraft, newDraft));

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);

    assertEquals(2, entries.size());
    ContentEntry latestDraftEntry = entries.get(0);
    assertEquals("12", latestDraftEntry.getId());
    assertTrue(latestDraftEntry.isDraft());
    assertEquals("3", latestDraftEntry.getTargetPageId());
    assertEquals("activity3", latestDraftEntry.getActivityId());
    ContentEntry newDraftEntry = entries.get(1);
    assertEquals("13", newDraftEntry.getId());
    assertTrue(newDraftEntry.isDraft());
    assertNull(newDraftEntry.getTargetPageId());
  }

  /**
   * EXO-93764: a text search under the drafts status answers published
   * articles, which the Content List must keep opening on their view page,
   * not in the editor.
   */
  @Test
  public void testSearchDraftsWithTextKeepsPublishedArticlesNotDraft() throws Exception {
    ContentFilter filter = new ContentFilter();
    filter.setStatus(ContentUtils.STATUS_DRAFT);
    filter.setSearchText("article");
    News article = new News();
    article.setId("4");
    article.setActivityId("activity4");
    article.setPublicationState(NewsService.POSTED);
    when(newsService.searchNews(any(NewsFilter.class), any())).thenReturn(Arrays.asList(article));

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);

    assertEquals(1, entries.size());
    assertFalse(entries.get(0).isDraft());
  }

  /**
   * EXO-93764: outside the drafts status no entry is a draft, whatever
   * publication state the news carries. This pins the status half of the
   * draft flag; whether an article read under another status can carry the
   * draft state is not established, so this is a guard.
   */
  @Test
  public void testSearchOutsideDraftsNeverFlagsDraft() throws Exception {
    ContentFilter filter = new ContentFilter();
    filter.setStatus(ContentUtils.STATUS_PUBLISHED);
    News article = new News();
    article.setId("5");
    article.setPublicationState(NewsService.DRAFT);
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(Arrays.asList(article));

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);

    assertEquals(1, entries.size());
    assertFalse(entries.get(0).isDraft());
  }

  @Test
  public void testDeleteArticle() throws Exception {
    plugin.delete("1", ContentUtils.STATUS_PUBLISHED, currentIdentity);
    verify(newsService).deleteNews("1", currentIdentity, NewsUtils.NewsObjectType.ARTICLE.name(), false);
  }

  @Test
  public void testDeleteArticleKeepingItsNote() throws Exception {
    plugin.delete("1", ContentUtils.STATUS_PUBLISHED, true, currentIdentity);
    verify(newsService).deleteNews("1", currentIdentity, NewsUtils.NewsObjectType.ARTICLE.name(), true);
  }

  @Test
  public void testSearchFlagsAnArticleLinkedToANote() throws Exception {
    when(newsService.isLinkedToNote(any())).thenCallRealMethod();
    ContentFilter filter = new ContentFilter();
    filter.setStatus(ContentUtils.STATUS_PUBLISHED);
    News publishedFromNote = new News();
    publishedFromNote.setId("6");
    publishedFromNote.setFromExternalPage(true);
    News referred = new News();
    referred.setId("7");
    referred.setReferred(true);
    News notLinked = new News();
    notLinked.setId("8");
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(Arrays.asList(publishedFromNote,
                                                                                                    referred,
                                                                                                    notLinked));

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);

    assertEquals(3, entries.size());
    assertTrue(entries.get(0).isLinkedToNote());
    assertTrue(entries.get(1).isLinkedToNote());
    assertFalse(entries.get(2).isLinkedToNote());
  }

  /**
   * The stub answers as the service does, so that removing the draft guard
   * flags this draft: unused while the guard holds, hence lenient.
   */
  @Test
  public void testSearchNeverFlagsADraftAsLinkedToANote() throws Exception {
    lenient().when(newsService.isLinkedToNote(any())).thenCallRealMethod();
    ContentFilter filter = new ContentFilter();
    filter.setStatus(ContentUtils.STATUS_DRAFT);
    News draft = new News();
    draft.setId("9");
    draft.setPublicationState(NewsService.DRAFT);
    draft.setFromExternalPage(true);
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(Arrays.asList(draft));

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);

    assertEquals(1, entries.size());
    assertTrue(entries.get(0).isDraft());
    assertFalse(entries.get(0).isLinkedToNote());
  }

  @Test
  public void testCompleteReadsTheAttachmentsAndTheFavoritesOfAllArticlesAtOnce() throws Exception {
    News first = new News();
    first.setId("1");
    News second = new News();
    second.setId("2");
    when(newsService.getNews(any(NewsFilter.class), eq(currentIdentity))).thenReturn(Arrays.asList(first, second));
    when(metadataService.getMetadataItemsByMetadataTypeAndObjectIds("attachments",
                                                                    NewsPageAttachmentPlugin.OBJECT_TYPE,
                                                                    List.of("1", "2"))).thenReturn(List.of(attachment("1", "f1"),
                                                                                                          attachment("1", "f2"),
                                                                                                          attachment("1", "f1")));
    when(metadataService.getMetadataObjectIds("favorites", "1", "news", 0, 0)).thenReturn(List.of("7", "2"));

    List<ContentEntry> entries = plugin.search(new ContentFilter(), 20, currentIdentity, null);
    verifyNoInteractions(metadataService);
    plugin.complete(entries, currentIdentity);

    assertEquals(2, entries.get(0).getAttachmentsCount());
    assertEquals(0, entries.get(1).getAttachmentsCount());
    assertFalse(entries.get(0).isFavorite());
    assertTrue(entries.get(1).isFavorite());
    verify(metadataService).getMetadataObjectIds(anyString(), anyString(), anyString(), anyLong(), anyLong());
  }

  private MetadataItem attachment(String objectId, String fileId) {
    Metadata metadata = new Metadata();
    metadata.setName(fileId);
    MetadataItem item = new MetadataItem();
    item.setMetadata(metadata);
    item.setObjectId(objectId);
    return item;
  }

  @Test
  public void testDeleteDraft() throws Exception {
    plugin.delete("1", ContentUtils.STATUS_DRAFT, currentIdentity);
    verify(newsService).deleteNews("1", currentIdentity, NewsUtils.NewsObjectType.LATEST_DRAFT.name(), false);
  }

}
