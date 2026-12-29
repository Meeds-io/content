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
package io.meeds.content.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.AfterClass;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.commons.utils.PageList;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.metadata.MetadataService;
import org.exoplatform.social.metadata.model.Metadata;
import org.exoplatform.social.metadata.model.MetadataItem;
import org.exoplatform.wiki.model.DraftPage;
import org.exoplatform.wiki.model.Page;
import org.exoplatform.wiki.model.PermissionType;
import org.exoplatform.wiki.service.NoteService;
import org.exoplatform.wiki.service.search.SearchResult;
import org.exoplatform.wiki.utils.NoteConstants;

import io.meeds.content.model.ContentEntry;
import io.meeds.content.model.filter.ContentFilter;
import io.meeds.content.news.utils.NewsUtils;
import io.meeds.content.utils.ContentUtils;
import io.meeds.social.category.model.CategoryObject;
import io.meeds.social.category.service.CategoryLinkService;
import io.meeds.social.category.service.CategoryPluginService;

import tools.jackson.databind.ObjectMapper;

@RunWith(MockitoJUnitRunner.class)
public class NoteContentTypePluginTest {

  private static final String JOHN = "john";

  private static final MockedStatic<CommonsUtils> COMMONS_UTILS = mockStatic(CommonsUtils.class);

  private static final MockedStatic<NewsUtils>    NEWS_UTILS    = mockStatic(NewsUtils.class);

  @Mock
  private NoteService         noteService;

  @Mock
  private IdentityManager     identityManager;

  @Mock
  private MetadataService     metadataService;

  @Mock
  private CategoryLinkService categoryLinkService;

  @Mock
  private CategoryPluginService categoryPluginService;

  @Mock
  private SpaceService        spaceService;

  @InjectMocks
  private NoteContentTypePlugin plugin;

  private Identity currentIdentity;

  @Before
  public void setUp() {
    currentIdentity = new Identity(JOHN);
    // NoteCategoryPlugin.toCategoryObject(note) - called by toContentEntry -
    // reaches SpaceService via the static container lookup, not injection.
    lenient().when(CommonsUtils.getService(SpaceService.class)).thenReturn(spaceService);
    lenient().when(categoryPluginService.getObject(any())).thenAnswer(invocation -> invocation.getArgument(0));
    org.exoplatform.social.core.identity.model.Identity johnIdentity = mock(org.exoplatform.social.core.identity.model.Identity.class);
    lenient().when(johnIdentity.getId()).thenReturn("1");
    lenient().when(identityManager.getOrCreateUserIdentity(JOHN)).thenReturn(johnIdentity);
  }

  @AfterClass
  public static void afterRunBare() {
    COMMONS_UTILS.close();
    NEWS_UTILS.close();
  }

  @Test
  public void testGetTypeLabelKeyOrder() {
    assertEquals(ContentUtils.CONTENT_TYPE_NOTES, plugin.getType());
    assertEquals("content.list.filter.contentType.notes", plugin.getLabelKey());
    assertEquals(30, plugin.getOrder());
  }

  @Test
  public void testSearchReturnsEmptyForScheduledStatus() throws Exception {
    ContentFilter filter = new ContentFilter();
    filter.setStatus(ContentUtils.STATUS_SCHEDULED);
    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);
    assertTrue(entries.isEmpty());
  }

  @Test
  public void testSearchReturnsEmptyForDraftStatusWhenFilteringByCategory() throws Exception {
    ContentFilter filter = new ContentFilter();
    filter.setStatus(ContentUtils.STATUS_DRAFT);
    // Drafts are staged, unsaved edits: they can never be linked to a
    // category, so a category filter must exclude them entirely.
    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, Collections.singleton("1"));
    assertTrue(entries.isEmpty());
  }

  @Test
  public void testSearchDraftStatusReturnsOnlyCurrentUsersOwnDrafts() throws Exception {
    ContentFilter filter = new ContentFilter();
    filter.setStatus(ContentUtils.STATUS_DRAFT);

    Space space = mock(Space.class);
    when(space.getId()).thenReturn("1");
    when(space.getGroupId()).thenReturn("/spaces/space1");
    when(space.getDisplayName()).thenReturn("Space 1");
    NEWS_UTILS.when(() -> NewsUtils.getMyFilteredSpacesIds(currentIdentity, null)).thenReturn(Arrays.asList(1L));
    when(spaceService.getSpaceById("1")).thenReturn(space);

    DraftPage myDraft = new DraftPage();
    myDraft.setId("draft1");
    myDraft.setTitle("My Draft");
    myDraft.setAuthor(JOHN);
    DraftPage otherDraft = new DraftPage();
    otherDraft.setId("draft2");
    otherDraft.setTitle("Other Draft");
    otherDraft.setAuthor("someoneElse");
    when(noteService.getDraftsOfWiki("/spaces/space1", PortalConfig.GROUP_TYPE, NoteConstants.NOTE_HOME_NAME))
                                                                                                              .thenReturn(Arrays.asList(myDraft,
                                                                                                                                        otherDraft));

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);

    assertEquals(1, entries.size());
    ContentEntry entry = entries.get(0);
    assertEquals("draft1", entry.getId());
    assertEquals(ContentUtils.CONTENT_TYPE_NOTES, entry.getContentType());
    assertEquals("My Draft", entry.getTitle());
    assertTrue(entry.isDraft());
    assertFalse(entry.isPublished());
    assertTrue(entry.isCanEdit());
    assertTrue(entry.isCanDelete());
    assertFalse(entry.isCanPublish());
    assertEquals("1", entry.getSpaceId());
  }

  @Test
  public void testSearchDraftStatusSkipsSpaceWhenNoteServiceThrows() throws Exception {
    // A space whose wiki has no Home page yet (e.g. it never had a note
    // saved) makes NoteService throw instead of returning an empty list -
    // this must not take down drafts from the user's other spaces.
    ContentFilter filter = new ContentFilter();
    filter.setStatus(ContentUtils.STATUS_DRAFT);

    Space brokenSpace = mock(Space.class);
    when(brokenSpace.getId()).thenReturn("1");
    when(brokenSpace.getGroupId()).thenReturn("/spaces/broken");
    Space okSpace = mock(Space.class);
    when(okSpace.getId()).thenReturn("2");
    when(okSpace.getGroupId()).thenReturn("/spaces/ok");
    when(okSpace.getDisplayName()).thenReturn("Space 2");

    NEWS_UTILS.when(() -> NewsUtils.getMyFilteredSpacesIds(currentIdentity, null)).thenReturn(Arrays.asList(1L, 2L));
    when(spaceService.getSpaceById("1")).thenReturn(brokenSpace);
    when(spaceService.getSpaceById("2")).thenReturn(okSpace);
    when(noteService.getDraftsOfWiki("/spaces/broken", PortalConfig.GROUP_TYPE, NoteConstants.NOTE_HOME_NAME))
                                                                                                              .thenThrow(new NullPointerException());

    DraftPage draft = new DraftPage();
    draft.setId("draft1");
    draft.setTitle("My Draft");
    draft.setAuthor(JOHN);
    when(noteService.getDraftsOfWiki("/spaces/ok", PortalConfig.GROUP_TYPE, NoteConstants.NOTE_HOME_NAME))
                                                                                                          .thenReturn(Arrays.asList(draft));

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);

    assertEquals(1, entries.size());
    assertEquals("draft1", entries.get(0).getId());
  }

  @Test
  public void testSearchReturnsEmptyWhenCategoryLinkedIdsEmpty() throws Exception {
    ContentFilter filter = new ContentFilter();
    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, Collections.emptySet());
    assertTrue(entries.isEmpty());
  }

  @SuppressWarnings("unchecked")
  private void mockSearchResults(SearchResult... results) throws Exception {
    PageList<SearchResult> pageList = mock(PageList.class);
    when(pageList.getAll()).thenReturn(Arrays.asList(results));
    when(noteService.search(any())).thenReturn(pageList);
  }

  @Test
  public void testSearchMapsPublishedNoteToContentEntry() throws Exception {
    ContentFilter filter = new ContentFilter();
    SearchResult result = new SearchResult();
    result.setId(1L);
    mockSearchResults(result);

    Page note = new Page();
    note.setId("1");
    note.setTitle("Note Title");
    note.setAuthor(JOHN);
    note.setActivityId("activity1");
    note.setWikiType("group");
    note.setWikiOwner("space1GroupId");
    note.setParentPageId("parent1");
    when(noteService.getNoteById("1", currentIdentity)).thenReturn(note);
    when(noteService.hasPermissionOnPage(note, PermissionType.EDITPAGE, currentIdentity)).thenReturn(true);
    when(metadataService.getMetadataItemsByMetadataTypeAndObjectIds("attachments",
                                                                    note.getAttachmentObjectType(),
                                                                    List.of("1"))).thenReturn(List.of(attachment("1", "f1")));
    when(metadataService.getMetadataObjectIds("favorites", "1", "notes", 0, 0)).thenReturn(List.of("1"));

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);
    plugin.complete(entries, currentIdentity);

    assertEquals(1, entries.size());
    ContentEntry entry = entries.get(0);
    assertEquals("1", entry.getId());
    assertEquals(ContentUtils.CONTENT_TYPE_NOTES, entry.getContentType());
    assertEquals("Note Title", entry.getTitle());
    assertEquals(JOHN, entry.getAuthorUsername());
    assertEquals(1, entry.getAttachmentsCount());
    assertTrue(entry.isPublished());
    assertTrue(entry.isCanEdit());
    assertTrue(entry.isCanDelete());
    assertFalse(entry.isCanPublish());
    assertFalse(entry.isCanSchedule());
    assertEquals("space1GroupId", entry.getSpaceGroupId());
    assertEquals("parent1", entry.getParentId());
    assertTrue(entry.isFavorite());
  }

  @Test
  public void testSearchMarksSpaceNoteAsPublishableWhenEditable() throws Exception {
    ContentFilter filter = new ContentFilter();
    SearchResult result = new SearchResult();
    result.setId(1L);
    mockSearchResults(result);

    Page note = new Page();
    note.setId("1");
    note.setActivityId("activity1");
    note.setWikiType("group");
    note.setWikiOwner("/spaces/space1");
    when(noteService.getNoteById("1", currentIdentity)).thenReturn(note);
    when(noteService.hasPermissionOnPage(note, PermissionType.EDITPAGE, currentIdentity)).thenReturn(true);

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);

    assertTrue(entries.get(0).isCanPublish());
  }

  @Test
  public void testSearchMarksNoteNotPublishableWhenNotEditable() throws Exception {
    ContentFilter filter = new ContentFilter();
    SearchResult result = new SearchResult();
    result.setId(1L);
    mockSearchResults(result);

    Page note = new Page();
    note.setId("1");
    note.setActivityId("activity1");
    note.setWikiType("group");
    note.setWikiOwner("/spaces/space1");
    when(noteService.getNoteById("1", currentIdentity)).thenReturn(note);
    when(noteService.hasPermissionOnPage(note, PermissionType.EDITPAGE, currentIdentity)).thenReturn(false);

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);

    assertFalse(entries.get(0).isCanPublish());
  }

  @Test
  public void testSearchExcludesPersonalNotes() throws Exception {
    // Personal (non-space) notes are out of scope for the Content List app.
    ContentFilter filter = new ContentFilter();
    SearchResult result = new SearchResult();
    result.setId(1L);
    mockSearchResults(result);

    Page note = new Page();
    note.setId("1");
    note.setActivityId("activity1");
    note.setWikiType("portal");
    note.setWikiOwner("home");
    when(noteService.getNoteById("1", currentIdentity)).thenReturn(note);

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);

    assertTrue(entries.isEmpty());
  }

  @Test
  public void testCompleteReadsCategoryIdsOnTheObjectOfTheNoteCategoryPlugin() throws Exception {
    // Page.getCategoryIds() is never populated by NoteService itself; the
    // entry's categoryIds are read on the object NoteCategoryPlugin names - the
    // one the Notes application relies on - resolved by its category plugin.
    ContentFilter filter = new ContentFilter();
    SearchResult result = new SearchResult();
    result.setId(1L);
    mockSearchResults(result);

    Page note = new Page();
    note.setId("1");
    note.setActivityId("activity1");
    note.setWikiType("group");
    when(noteService.getNoteById("1", currentIdentity)).thenReturn(note);
    when(categoryPluginService.getObject(new CategoryObject("activity", "activity1", 0))).thenReturn(new CategoryObject("news",
                                                                                                                      "12",
                                                                                                                      0));
    when(categoryLinkService.getLinkedIds("news", List.of("12"))).thenReturn(Map.of("12", List.of(7L, 8L)));

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);
    plugin.complete(entries, currentIdentity);

    assertEquals(1, entries.size());
    assertEquals(Arrays.asList(7L, 8L), entries.get(0).getCategoryIds());
  }

  @Test
  public void testCompleteReadsCategoriesAttachmentsAndFavoritesOnceForAPageOfNotes() throws Exception {
    SearchResult published = new SearchResult();
    published.setId(1L);
    SearchResult plain = new SearchResult();
    plain.setId(2L);
    SearchResult other = new SearchResult();
    other.setId(3L);
    mockSearchResults(published, plain, other);
    Page publishedNote = spaceNote("1");
    publishedNote.setActivityId("activity1");
    Page plainNote = spaceNote("2");
    Page otherNote = spaceNote("3");
    otherNote.setAttachmentObjectType("otherPage");
    when(noteService.getNoteById("1", currentIdentity)).thenReturn(publishedNote);
    when(noteService.getNoteById("2", currentIdentity)).thenReturn(plainNote);
    when(noteService.getNoteById("3", currentIdentity)).thenReturn(otherNote);
    lenient().when(categoryPluginService.getObject(new CategoryObject("activity", "activity1", 0)))
             .thenReturn(new CategoryObject("news", "12", 0));
    lenient().when(categoryLinkService.getLinkedIds("news", List.of("12"))).thenReturn(Map.of("12", List.of(7L)));
    lenient().when(categoryLinkService.getLinkedIds("notes", List.of("2", "3"))).thenReturn(Map.of("2", List.of(8L, 9L)));
    lenient().when(metadataService.getMetadataItemsByMetadataTypeAndObjectIds("attachments", "wikiPage", List.of("1", "2")))
             .thenReturn(List.of(attachment("1", "f1"),
                                 attachment("1", "f2"),
                                 attachment("1", "f1"),
                                 attachment("2", "f3")));
    lenient().when(metadataService.getMetadataObjectIds("favorites", "1", "notes", 0, 0)).thenReturn(List.of("7", "2", "3"));

    List<ContentEntry> entries = plugin.search(new ContentFilter(), 20, currentIdentity, null);
    verifyNoInteractions(metadataService, categoryLinkService);
    plugin.complete(entries, currentIdentity);

    assertEquals(Arrays.asList(7L), entries.get(0).getCategoryIds());
    assertEquals(Arrays.asList(8L, 9L), entries.get(1).getCategoryIds());
    assertEquals(Collections.emptyList(), entries.get(2).getCategoryIds());
    assertEquals(2, entries.get(0).getAttachmentsCount());
    assertEquals(1, entries.get(1).getAttachmentsCount());
    assertEquals(0, entries.get(2).getAttachmentsCount());
    verify(categoryLinkService).getLinkedIds("news", List.of("12"));
    verify(categoryLinkService).getLinkedIds("notes", List.of("2", "3"));
    verify(categoryLinkService, times(2)).getLinkedIds(anyString(), anyList());
    verify(metadataService).getMetadataItemsByMetadataTypeAndObjectIds("attachments", "wikiPage", List.of("1", "2"));
    verify(metadataService).getMetadataItemsByMetadataTypeAndObjectIds("attachments", "otherPage", List.of("3"));
    verify(categoryLinkService, never()).getLinkedIds(any(CategoryObject.class));
    assertFalse(entries.get(0).isFavorite());
    assertTrue(entries.get(1).isFavorite());
    assertTrue(entries.get(2).isFavorite());
    verify(metadataService).getMetadataObjectIds(anyString(), anyString(), anyString(), anyLong(), anyLong());

    String json = new ObjectMapper().writeValueAsString(entries.get(0));
    assertFalse(json.contains("categoryObject"));
    assertFalse(json.contains("attachmentObjectType"));
  }

  @Test
  public void testCompleteLeavesDraftsWithoutCategoriesAttachmentsAndFavorites() throws Exception {
    ContentFilter filter = new ContentFilter();
    filter.setStatus(ContentUtils.STATUS_DRAFT);
    Space space = mock(Space.class);
    when(space.getId()).thenReturn("1");
    when(space.getGroupId()).thenReturn("/spaces/space1");
    NEWS_UTILS.when(() -> NewsUtils.getMyFilteredSpacesIds(currentIdentity, null)).thenReturn(Arrays.asList(1L));
    when(spaceService.getSpaceById("1")).thenReturn(space);
    DraftPage draft = new DraftPage();
    draft.setId("1");
    draft.setAuthor(JOHN);
    when(noteService.getDraftsOfWiki("/spaces/space1", PortalConfig.GROUP_TYPE, NoteConstants.NOTE_HOME_NAME))
                                                                                                              .thenReturn(Arrays.asList(draft));

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);
    plugin.complete(entries, currentIdentity);

    assertNull(entries.get(0).getCategoryIds());
    assertEquals(0, entries.get(0).getAttachmentsCount());
    assertFalse(entries.get(0).isFavorite());
    verifyNoInteractions(metadataService, categoryLinkService);
  }

  private Page spaceNote(String id) {
    Page note = new Page();
    note.setId(id);
    note.setWikiType("group");
    note.setWikiOwner("/spaces/space1");
    return note;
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
  public void testSearchIncludesNoteWithoutActivityWhenStatusPublished() throws Exception {
    // The default/"Saved" status lists every saved note, whether or not it
    // has ever been announced to a space feed - unlike News, a note without
    // an activityId is not excluded.
    ContentFilter filter = new ContentFilter();
    filter.setStatus(ContentUtils.STATUS_PUBLISHED);
    SearchResult result = new SearchResult();
    result.setId(1L);
    mockSearchResults(result);

    Page note = new Page();
    note.setId("1");
    note.setActivityId(null);
    note.setWikiType("group");
    when(noteService.getNoteById("1", currentIdentity)).thenReturn(note);

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);

    assertEquals(1, entries.size());
  }

  @Test
  public void testSearchMyContentFiltersByAuthor() throws Exception {
    ContentFilter filter = new ContentFilter();
    filter.setStatus(ContentUtils.STATUS_MY_CONTENT);
    SearchResult mine = new SearchResult();
    mine.setId(1L);
    SearchResult notMine = new SearchResult();
    notMine.setId(2L);
    mockSearchResults(mine, notMine);

    Page myNote = new Page();
    myNote.setId("1");
    myNote.setAuthor(JOHN);
    myNote.setWikiType("group");
    Page otherNote = new Page();
    otherNote.setId("2");
    otherNote.setAuthor("someoneElse");
    when(noteService.getNoteById("1", currentIdentity)).thenReturn(myNote);
    when(noteService.getNoteById("2", currentIdentity)).thenReturn(otherNote);

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);

    assertEquals(1, entries.size());
    assertEquals("1", entries.get(0).getId());
  }

  @Test
  public void testSearchFiltersOutNonAllowedCategoryLinkedIds() throws Exception {
    ContentFilter filter = new ContentFilter();
    SearchResult allowed = new SearchResult();
    allowed.setId(1L);
    SearchResult notAllowed = new SearchResult();
    notAllowed.setId(2L);
    mockSearchResults(allowed, notAllowed);

    Page note = new Page();
    note.setId("1");
    note.setActivityId("activity1");
    note.setWikiType("group");
    when(noteService.getNoteById("1", currentIdentity)).thenReturn(note);

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, Collections.singleton("1"));

    assertEquals(1, entries.size());
    verify(noteService, never()).getNoteById(eq("2"), any());
  }

  @Test
  public void testSearchSkipsNoteWhenAccessDenied() throws Exception {
    ContentFilter filter = new ContentFilter();
    SearchResult result = new SearchResult();
    result.setId(1L);
    mockSearchResults(result);
    when(noteService.getNoteById("1", currentIdentity)).thenThrow(new IllegalAccessException("no access"));

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);

    assertTrue(entries.isEmpty());
  }

  @Test
  public void testSearchReturnsEmptyWhenNoResults() throws Exception {
    ContentFilter filter = new ContentFilter();
    mockSearchResults();

    List<ContentEntry> entries = plugin.search(filter, 20, currentIdentity, null);

    assertTrue(entries.isEmpty());
  }

  @Test
  public void testDeleteThrowsWhenNoteNotFound() throws Exception {
    when(noteService.getNoteById("1", currentIdentity)).thenReturn(null);
    try {
      plugin.delete("1", ContentUtils.STATUS_PUBLISHED, currentIdentity);
      fail("Expected ObjectNotFoundException");
    } catch (ObjectNotFoundException e) {
      // expected
    }
  }

  @Test
  public void testDeleteThrowsWhenNoPermission() throws Exception {
    Page note = new Page();
    note.setId("1");
    when(noteService.getNoteById("1", currentIdentity)).thenReturn(note);
    when(noteService.hasPermissionOnPage(note, PermissionType.EDITPAGE, currentIdentity)).thenReturn(false);
    try {
      plugin.delete("1", ContentUtils.STATUS_PUBLISHED, currentIdentity);
      fail("Expected IllegalAccessException");
    } catch (IllegalAccessException e) {
      // expected
    }
  }

  @Test
  public void testDeleteSucceeds() throws Exception {
    Page note = new Page();
    note.setId("1");
    note.setWikiType("group");
    note.setWikiOwner("/spaces/space1");
    note.setName("myNote");
    when(noteService.getNoteById("1", currentIdentity)).thenReturn(note);
    when(noteService.hasPermissionOnPage(note, PermissionType.EDITPAGE, currentIdentity)).thenReturn(true);

    plugin.delete("1", ContentUtils.STATUS_PUBLISHED, currentIdentity);

    verify(noteService).deleteNote("group", "/spaces/space1", "myNote", currentIdentity);
  }

  @Test
  public void testDeleteDraftThrowsWhenDraftNotFound() throws Exception {
    when(noteService.getDraftNoteById("1", JOHN)).thenReturn(null);
    try {
      plugin.delete("1", ContentUtils.STATUS_DRAFT, currentIdentity);
      fail("Expected ObjectNotFoundException");
    } catch (ObjectNotFoundException e) {
      // expected
    }
  }

  @Test
  public void testDeleteDraftSucceeds() throws Exception {
    DraftPage draft = new DraftPage();
    draft.setId("1");
    when(noteService.getDraftNoteById("1", JOHN)).thenReturn(draft);

    plugin.delete("1", ContentUtils.STATUS_DRAFT, currentIdentity);

    verify(noteService).removeDraftById("1");
    verify(noteService, never()).deleteNote(anyString(), anyString(), anyString(), any());
  }

}
