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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import org.exoplatform.container.PortalContainer;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.IdentityRegistry;
import org.exoplatform.wiki.service.NoteService;

import io.meeds.content.service.ContentService;
import io.meeds.content.utils.ContentUtils;
import io.meeds.social.activity.plugin.ActivityCategoryPlugin;
import io.meeds.social.category.model.CategoryObject;
import io.meeds.social.category.plugin.CategoryPlugin;
import io.meeds.social.category.service.CategoryLinkService;
import io.meeds.social.category.service.CategoryPluginService;

import jakarta.annotation.PostConstruct;

/**
 * Registers the Content List app as an aggregate, tree-restriction-only
 * Category objectType ("content"), so that its categories filter only ever
 * lists categories actually linked to a still-existing News article or Note -
 * not the whole org-wide category tree, not a category whose only links are
 * metadata left behind by content that was since deleted, and not a category
 * that only happens to be linked to some unrelated Activity (e.g. a plain
 * status update, via the generic cross-app category-on-activity feature).
 * Category links on posted content are recorded under "news"/"notes" (or
 * "activity" once posted to a feed, see
 * {@link io.meeds.content.service.ContentService#resolveCategoryLinkedIds}),
 * so this plugin unions all three, resolving each Activity-typed link back to
 * the News/Note it actually represents (or discarding it, if it represents
 * neither) via {@link CategoryPluginService#getObject(CategoryObject)}.
 */
@Component
public class ContentCategoryPlugin implements CategoryPlugin {

  private static final Log      LOG                      = ExoLogger.getLogger(ContentCategoryPlugin.class);

  // Newest linked objects of each category checked in the first batch, and
  // upper bound on the Activity links resolved for a category
  private static final int      LINKED_OBJECTS_FETCH_CAP = 20;

  public static final String    OBJECT_TYPE              = "content";

  @Autowired
  private PortalContainer       container;

  @Autowired
  private CategoryLinkService   categoryLinkService;

  @Autowired
  private CategoryPluginService categoryPluginService;

  @Autowired
  private NoteService           noteService;

  @Autowired
  private IdentityRegistry      identityRegistry;

  @PostConstruct
  public void init() {
    container.getComponentInstanceOfType(CategoryPluginService.class).addPlugin(this);
  }

  @Override
  public String getType() {
    return OBJECT_TYPE;
  }

  @Override
  public boolean canAccess(String objectId, String username) {
    // A raw id alone can't be resolved back to a News article or a Note
    // (this aggregate type has no objects of its own): per-object access
    // isn't meaningful here, only getCategoryIds() (tree restriction) is.
    return false;
  }

  @Override
  public boolean canEdit(String objectId, String username) {
    return false;
  }

  /**
   * The categories holding at least one News article or Note the user may view.
   * The links are read at once and, per category, only the window the content
   * list reads is kept. The notes are then checked in batches: first the
   * newest linked objects of each category, then, for the categories still
   * undecided, their other News and Notes and their newest Activity links.
   */
  @Override
  public List<Long> getCategoryIds(long spaceId, String username) {
    Identity identity = resolveIdentity(username);
    if (identity == null) {
      // Neither IdentityRegistry nor ConversationState could resolve who's
      // asking (e.g. a background/system call): nothing can be shown
      LOG.debug("No identity available to resolve the content categories of user '{}'", username);
      return new ArrayList<>();
    }
    Map<Long, List<CategoryObject>> linkedObjects = getContentListLinks();
    String userId = identity.getUserId();
    List<Long> categoryIds = new ArrayList<>();
    Set<Long> undecidedIds = new HashSet<>(linkedObjects.keySet());

    keepCategoriesWithViewableContent(categoryIds,
                                      undecidedIds,
                                      categoryId -> linkedObjects.get(categoryId).stream().limit(LINKED_OBJECTS_FETCH_CAP),
                                      userId);
    keepCategoriesWithViewableContent(categoryIds,
                                      undecidedIds,
                                      categoryId -> linkedObjects.get(categoryId).stream().skip(LINKED_OBJECTS_FETCH_CAP),
                                      userId);
    // Resolving an Activity costs a read each and a category can hold thousands
    // of plain posts, hence the cap
    keepCategoriesWithViewableContent(categoryIds,
                                      undecidedIds,
                                      categoryId -> linkedObjects.get(categoryId)
                                                                 .stream()
                                                                 .filter(this::isActivity)
                                                                 .limit(LINKED_OBJECTS_FETCH_CAP)
                                                                 .map(this::resolveActivity),
                                      userId);
    return categoryIds;
  }

  /**
   * The newest links of each category, up to the number the content list reads:
   * the list doesn't show an older one when no content type is selected, so it
   * must not keep its category.
   */
  private Map<Long, List<CategoryObject>> getContentListLinks() {
    Map<Long, List<CategoryObject>> links =
                                          categoryLinkService.getLinkedObjectsByCategory(Arrays.asList(ContentUtils.CONTENT_TYPE_NEWS,
                                                                                                       ContentUtils.CONTENT_TYPE_NOTES,
                                                                                                       ActivityCategoryPlugin.OBJECT_TYPE));
    return links.entrySet()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey,
                                          entry -> entry.getValue()
                                                        .stream()
                                                        .limit(ContentService.CATEGORY_LINKS_FETCH_CAP)
                                                        .toList()));
  }

  private Identity resolveIdentity(String username) {
    Identity identity = identityRegistry.getIdentity(username);
    if (identity != null) {
      return identity;
    }
    // IdentityRegistry is an in-memory, per-node cache: a cluster node that
    // didn't handle the login, or an evicted entry, can miss even for a
    // genuinely authenticated user - fall back to the request's own
    // identity (set once per request, unaffected by that cache) before
    // giving up.
    ConversationState conversationState = ConversationState.getCurrent();
    return conversationState == null ? null : conversationState.getIdentity();
  }

  /**
   * Moves from the undecided categories to the kept ones those having a News
   * article or a Note, among the given objects, that the user may view, checking
   * all the categories' notes in one batch.
   */
  private void keepCategoriesWithViewableContent(List<Long> categoryIds,
                                                 Set<Long> undecidedIds,
                                                 Function<Long, Stream<CategoryObject>> objects,
                                                 String userId) {
    Map<Long, List<Long>> noteIdsByCategory = new HashMap<>();
    Set<Long> noteIds = new HashSet<>();
    for (Long categoryId : undecidedIds) {
      List<Long> ids = objects.apply(categoryId)
                              .filter(this::isNewsOrNote)
                              .map(this::toNoteId)
                              .filter(Objects::nonNull)
                              .toList();
      noteIdsByCategory.put(categoryId, ids);
      noteIds.addAll(ids);
    }
    if (noteIds.isEmpty()) {
      return;
    }
    Set<Long> viewableIds = noteService.getViewableNoteIds(noteIds, userId);
    noteIdsByCategory.forEach((categoryId, ids) -> {
      if (ids.stream().anyMatch(viewableIds::contains)) {
        categoryIds.add(categoryId);
        undecidedIds.remove(categoryId);
      }
    });
  }

  private boolean isActivity(CategoryObject object) {
    return StringUtils.equals(object.getType(), ActivityCategoryPlugin.OBJECT_TYPE);
  }

  private boolean isNewsOrNote(CategoryObject object) {
    return StringUtils.equals(object.getType(), ContentUtils.CONTENT_TYPE_NEWS)
        || StringUtils.equals(object.getType(), ContentUtils.CONTENT_TYPE_NOTES);
  }

  /**
   * An Activity-typed link is generic (any app can tag an activity with a
   * category, e.g. a plain status update) - it only counts as "content" once
   * resolved to what it actually represents: the News article or Note of a
   * posted content, or the Activity itself for anything unrelated to this app.
   */
  private CategoryObject resolveActivity(CategoryObject object) {
    try {
      return categoryPluginService.getObject(object);
    } catch (Exception e) {
      // A dangling link must not surface its category, keep a trace so that a
      // filter that looks empty for the wrong reason is diagnosable
      LOG.debug("Unable to resolve the content of {}:{}", object.getType(), object.getId(), e);
      return object;
    }
  }

  /**
   * A News article is itself a wiki Page, so its id is a note id.
   */
  private Long toNoteId(CategoryObject object) {
    try {
      return Long.parseLong(object.getId());
    } catch (NumberFormatException e) {
      LOG.debug("Linked {} has a non numeric id '{}'", object.getType(), object.getId(), e);
      return null;
    }
  }

}
