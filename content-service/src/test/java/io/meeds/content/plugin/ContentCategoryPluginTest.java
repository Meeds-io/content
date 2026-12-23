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
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.IdentityRegistry;
import org.exoplatform.wiki.service.NoteService;

import io.meeds.content.utils.ContentUtils;
import io.meeds.social.activity.plugin.ActivityCategoryPlugin;
import io.meeds.social.category.model.CategoryObject;
import io.meeds.social.category.service.CategoryLinkService;
import io.meeds.social.category.service.CategoryPluginService;

@RunWith(MockitoJUnitRunner.class)
public class ContentCategoryPluginTest {

  private static final String   JOHN = "john";

  @Mock
  private CategoryLinkService   categoryLinkService;

  @Mock
  private NoteService           noteService;

  @Mock
  private CategoryPluginService categoryPluginService;

  @Mock
  private IdentityRegistry      identityRegistry;

  @InjectMocks
  private ContentCategoryPlugin plugin;

  private Identity              identity;

  @Before
  public void setUp() {
    identity = new Identity(JOHN);
    lenient().when(identityRegistry.getIdentity(JOHN)).thenReturn(identity);
  }

  @After
  public void tearDown() {
    ConversationState.setCurrent(null);
  }

  private List<Long> getCategoryIds() {
    return plugin.getCategoryIds(0, JOHN);
  }

  private void links(Map<Long, List<CategoryObject>> links) {
    when(categoryLinkService.getLinkedObjectsByCategory(anyList())).thenReturn(links);
  }

  private void viewable(long... noteIds) {
    when(noteService.getViewableNoteIds(anyCollection(), eq(JOHN))).thenAnswer(invocation -> {
      Set<Long> result = new HashSet<>();
      Collection<Long> asked = invocation.getArgument(0);
      for (long noteId : noteIds) {
        if (asked.contains(noteId)) {
          result.add(noteId);
        }
      }
      return result;
    });
  }

  private static CategoryObject news(long id) {
    return new CategoryObject(ContentUtils.CONTENT_TYPE_NEWS, String.valueOf(id), 0);
  }

  private static CategoryObject note(long id) {
    return new CategoryObject(ContentUtils.CONTENT_TYPE_NOTES, String.valueOf(id), 0);
  }

  private static CategoryObject activity(long id) {
    return new CategoryObject(ActivityCategoryPlugin.OBJECT_TYPE, String.valueOf(id), 0);
  }

  /** Twenty newest contents the user cannot view, then the given ones. */
  private static List<CategoryObject> behindTwenty(CategoryObject... older) {
    List<CategoryObject> objects = new ArrayList<>();
    for (long id = 1000; id < 1020; id++) {
      objects.add(note(id));
    }
    objects.addAll(Arrays.asList(older));
    return objects;
  }

  @SuppressWarnings("unchecked")
  private List<Collection<Long>> batches(int count) {
    ArgumentCaptor<Collection<Long>> captor = ArgumentCaptor.forClass(Collection.class);
    verify(noteService, times(count)).getViewableNoteIds(captor.capture(), eq(JOHN));
    return captor.getAllValues();
  }

  @Test
  public void testGetType() {
    assertEquals("content", plugin.getType());
  }

  @Test
  public void testCanAccessAndCanEditAlwaysDenied() {
    assertFalse(plugin.canAccess("1", "john"));
    assertFalse(plugin.canEdit("1", "john"));
  }

  @Test
  public void testGetCategoryIdsUnionsNewsNotesAndActivityWhenLinkedContentExists() {
    CategoryObject activityLink = activity(40);
    links(Map.of(1L, List.of(news(10)), 2L, List.of(note(20)), 3L, List.of(activityLink)));
    when(categoryPluginService.getObject(activityLink)).thenReturn(news(30));
    viewable(10, 20, 30);

    assertEquals(new HashSet<>(Arrays.asList(1L, 2L, 3L)), new HashSet<>(getCategoryIds()));
  }

  @Test
  public void testGetCategoryIdsReadsLinksAndBatchOnceWhateverTheNumberOfCategories() {
    Map<Long, List<CategoryObject>> links = new LinkedHashMap<>();
    long[] noteIds = new long[50];
    for (int i = 0; i < 50; i++) {
      noteIds[i] = 100L + i;
      links.put((long) i, List.of(news(100 + i)));
    }
    links(links);
    viewable(noteIds);

    assertEquals(50, getCategoryIds().size());
    verify(categoryLinkService, times(1)).getLinkedObjectsByCategory(anyList());
    assertEquals(50, batches(1).get(0).size());
  }

  @Test
  public void testGetCategoryIdsAsksTheOtherContentsOnlyForUndecidedCategories() {
    List<CategoryObject> decided = new ArrayList<>(List.of(news(1)));
    decided.addAll(behindTwenty(note(2)));
    links(Map.of(1L, decided, 2L, behindTwenty(note(3))));
    viewable(1, 2, 3);

    assertEquals(new HashSet<>(Arrays.asList(1L, 2L)), new HashSet<>(getCategoryIds()));
    List<Collection<Long>> batches = batches(2);
    // the first batch holds the 20 newest of each category, the second only the rest of the undecided one
    assertEquals(21, batches.get(0).size());
    assertEquals(List.of(3L), new ArrayList<>(batches.get(1)));
  }

  @Test
  public void testGetCategoryIdsKeepsCategoryWhoseVisibleContentIsBehindTwentyOthers() {
    links(Map.of(1L, behindTwenty(news(5))));
    viewable(5);

    assertEquals(Arrays.asList(1L), getCategoryIds());
  }

  @Test
  public void testGetCategoryIdsReadsOnlyTheLinksTheContentListReads() {
    List<CategoryObject> beyond = new ArrayList<>();
    List<CategoryObject> within = new ArrayList<>();
    for (long id = 1000; id < 1499; id++) {
      beyond.add(note(id));
      within.add(note(id));
    }
    beyond.add(note(1499));
    beyond.add(news(5));
    within.add(news(6));
    links(Map.of(1L, beyond, 2L, within));
    viewable(5, 6);

    assertEquals(Arrays.asList(2L), getCategoryIds());
  }

  @Test
  public void testGetCategoryIdsCountsTheNewestActivitiesAmongActivityLinks() {
    CategoryObject activityLink = activity(70);
    links(Map.of(1L, behindTwenty(activityLink)));
    when(categoryPluginService.getObject(activityLink)).thenReturn(news(7));
    viewable(7);

    assertEquals(Arrays.asList(1L), getCategoryIds());
  }

  @Test
  public void testGetCategoryIdsAnswersTheOtherCategoriesWhenAnActivityCannotBeResolved() {
    CategoryObject brokenLink = activity(80);
    CategoryObject activityLink = activity(81);
    links(Map.of(1L, List.of(brokenLink), 2L, List.of(activityLink)));
    when(categoryPluginService.getObject(brokenLink)).thenThrow(new IllegalStateException());
    when(categoryPluginService.getObject(activityLink)).thenReturn(news(8));
    viewable(8);

    assertEquals(Arrays.asList(2L), getCategoryIds());
  }

  @Test
  public void testGetCategoryIdsResolvesActivitiesOnlyForUndecidedCategories() {
    CategoryObject decidedActivity = activity(60);
    links(Map.of(1L, List.of(news(1), decidedActivity)));
    viewable(1);

    assertEquals(Arrays.asList(1L), getCategoryIds());
    verify(categoryPluginService, never()).getObject(decidedActivity);
  }

  @Test
  public void testGetCategoryIdsResolvesNoMoreThanTwentyActivitiesPerCategory() {
    List<CategoryObject> posts = new ArrayList<>();
    for (long id = 1; id <= 30; id++) {
      posts.add(activity(id));
    }
    links(Map.of(1L, posts));
    when(categoryPluginService.getObject(any())).thenAnswer(invocation -> invocation.getArgument(0));

    assertTrue(getCategoryIds().isEmpty());
    verify(categoryPluginService, times(20)).getObject(any());
  }

  @Test
  public void testGetCategoryIdsEmptyWhenNothingLinked() {
    links(Map.of());

    assertTrue(getCategoryIds().isEmpty());
    verify(noteService, never()).getViewableNoteIds(anyCollection(), eq(JOHN));
  }

  @Test
  public void testGetCategoryIdsExcludesCategoryWhenLinkedContentNotViewableOrDeleted() {
    // A deleted article, or one of a private space the user isn't a member of,
    // is not answered by the batch
    links(Map.of(1L, List.of(news(1))));
    viewable();

    assertTrue(getCategoryIds().isEmpty());
  }

  @Test
  public void testGetCategoryIdsSkipsNonNumericContentIds() {
    links(Map.of(1L, List.of(new CategoryObject(ContentUtils.CONTENT_TYPE_NEWS, "abc", 0)), 2L, List.of(news(2))));
    viewable(2);

    assertEquals(Arrays.asList(2L), getCategoryIds());
  }

  @Test
  public void testGetCategoryIdsFallsBackToConversationStateWhenIdentityRegistryMisses() {
    // IdentityRegistry is a per-node cache - a cluster node that didn't
    // handle the login (or an evicted entry) can miss for a genuinely
    // authenticated user, whose identity is still available from the
    // current request's own ConversationState.
    when(identityRegistry.getIdentity(JOHN)).thenReturn(null);
    ConversationState.setCurrent(new ConversationState(identity));
    links(Map.of(5L, List.of(note(1))));
    viewable(1);

    assertEquals(Arrays.asList(5L), getCategoryIds());
  }

  @Test
  public void testGetCategoryIdsExcludesEverythingWithoutThrowingWhenNoIdentityAvailable() {
    // Neither IdentityRegistry nor ConversationState can resolve who's
    // asking (e.g. a background/system call) - nothing is checked nor returned
    when(identityRegistry.getIdentity(JOHN)).thenReturn(null);
    ConversationState.setCurrent(null);

    assertTrue(getCategoryIds().isEmpty());
    verify(noteService, never()).getViewableNoteIds(anyCollection(), eq(JOHN));
  }

  @Test
  public void testGetCategoryIdsKeepsCategoryWhenActivityResolvesToViewableNews() {
    CategoryObject activityLink = activity(70);
    links(Map.of(6L, List.of(activityLink)));
    when(categoryPluginService.getObject(activityLink)).thenReturn(news(7));
    viewable(7);

    assertEquals(Arrays.asList(6L), getCategoryIds());
  }

  @Test
  public void testGetCategoryIdsExcludesCategoryWhenActivityIsUnrelatedToContent() {
    // A plain status update (or any other app's activity) tagged with a
    // category via the generic cross-app feature must not count as "content".
    CategoryObject activityLink = activity(70);
    links(Map.of(6L, List.of(activityLink)));
    when(categoryPluginService.getObject(activityLink)).thenReturn(activityLink);

    assertTrue(getCategoryIds().isEmpty());
  }

}
