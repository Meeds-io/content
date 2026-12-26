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
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.metadata.MetadataService;
import org.exoplatform.social.metadata.favorite.FavoriteService;
import org.exoplatform.social.metadata.favorite.model.Favorite;
import org.exoplatform.wiki.model.DraftPage;
import org.exoplatform.wiki.model.Page;
import org.exoplatform.wiki.model.PermissionType;
import org.exoplatform.wiki.service.NoteService;
import org.exoplatform.wiki.service.search.SearchResult;
import org.exoplatform.wiki.service.search.WikiSearchData;
import org.exoplatform.wiki.utils.NoteConstants;

import io.meeds.content.model.ContentEntry;
import io.meeds.content.model.filter.ContentFilter;
import io.meeds.content.news.utils.NewsUtils;
import io.meeds.content.service.ContentService;
import io.meeds.content.utils.ContentUtils;
import io.meeds.notes.plugin.NoteCategoryPlugin;
import io.meeds.social.category.model.CategoryObject;
import io.meeds.social.category.service.CategoryLinkService;
import io.meeds.social.category.service.CategoryPluginService;

import jakarta.annotation.PostConstruct;

@Component
public class NoteContentTypePlugin implements ContentTypePlugin {

  private static final Log LOG = ExoLogger.getLogger(NoteContentTypePlugin.class);

  @Autowired
  private NoteService     noteService;

  @Autowired
  private SpaceService    spaceService;

  @Autowired
  private IdentityManager identityManager;

  @Autowired
  private MetadataService metadataService;

  @Autowired
  private CategoryLinkService categoryLinkService;

  @Autowired
  private CategoryPluginService categoryPluginService;

  @Autowired
  private FavoriteService favoriteService;

  @Autowired
  private ContentService  contentService;

  @PostConstruct
  public void init() {
    contentService.addPlugin(this);
  }

  @Override
  public String getType() {
    return ContentUtils.CONTENT_TYPE_NOTES;
  }

  @Override
  public String getLabelKey() {
    return "content.list.filter.contentType.notes";
  }

  @Override
  public int getOrder() {
    return 30;
  }

  @Override
  public List<ContentEntry> search(ContentFilter filter,
                                   int fetchLimit,
                                   Identity currentIdentity,
                                   Set<String> categoryLinkedIds) throws Exception {
    String status = effectiveStatus(filter.getStatus());
    if (StringUtils.equals(status, ContentUtils.STATUS_SCHEDULED)) {
      // Regular notes have no scheduled-publish workflow.
      return Collections.emptyList();
    }
    if (categoryLinkedIds != null && CollectionUtils.isEmpty(categoryLinkedIds)) {
      return Collections.emptyList();
    }
    if (StringUtils.equals(status, ContentUtils.STATUS_DRAFT)) {
      // Drafts are staged, unsaved edits (DraftPage), not linkable to a
      // category, so a category filter can never match one.
      return categoryLinkedIds != null ? Collections.emptyList() : searchDraftNotes(filter, fetchLimit, currentIdentity);
    }

    WikiSearchData searchData = new WikiSearchData(null, null, null, null, null);
    if (StringUtils.isNotBlank(filter.getSearchText())) {
      searchData.setTitle(filter.getSearchText());
      searchData.setContent(filter.getSearchText());
    }
    // Required on every call, regardless of status: the ES connector uses it
    // to resolve the searching user's own space memberships for ACL-based
    // result filtering (WikiElasticSearchServiceConnector.getUserSpaceIds) -
    // it is not an author filter, hence the separate author check below.
    searchData.setUserId(currentIdentity.getUserId());
    if (CollectionUtils.isNotEmpty(filter.getSpaces())) {
      searchData.setSpaceIds(filter.getSpaces());
    }
    searchData.setOffset(0);
    searchData.setLimit(fetchLimit);
    searchData.setSortField("updatedDate");
    searchData.setSortDirection("desc");

    List<SearchResult> results = noteService.search(searchData).getAll();
    if (CollectionUtils.isEmpty(results)) {
      return Collections.emptyList();
    }
    // Resolved once for the whole page rather than once per item: the
    // viewer's own identity id never changes across the loop.
    long userIdentityId = Long.parseLong(identityManager.getOrCreateUserIdentity(currentIdentity.getUserId()).getId());
    List<ContentEntry> entries = new ArrayList<>();
    for (SearchResult result : results) {
      String noteId = String.valueOf(result.getId());
      if (categoryLinkedIds != null && !categoryLinkedIds.contains(noteId)) {
        continue;
      }
      try {
        Page note = noteService.getNoteById(noteId, currentIdentity);
        if (note != null
            && StringUtils.equals(PortalConfig.GROUP_TYPE, note.getWikiType())
            && (!StringUtils.equals(status, ContentUtils.STATUS_MY_CONTENT)
                || StringUtils.equals(note.getAuthor(), currentIdentity.getUserId()))) {
          entries.add(toContentEntry(note, currentIdentity, userIdentityId));
        }
      } catch (IllegalAccessException e) {
        // Current user cannot view this note, skip it.
      }
    }
    return entries;
  }

  @Override
  public void complete(List<ContentEntry> entries) {
    // A draft carries no category object nor attachment object type: it keeps
    // neither value
    List<ContentEntry> notes = entries.stream()
                                      .filter(entry -> entry.getCategoryObject() != null)
                                      .toList();
    setCategoryIds(notes);
    notes.stream()
         .collect(Collectors.groupingBy(ContentEntry::getAttachmentObjectType))
         .forEach((objectType, ofType) -> ContentUtils.setAttachmentsCounts(metadataService, objectType, ofType));
  }

  @Override
  public void delete(String id, String status, Identity currentIdentity) throws Exception {
    if (StringUtils.equals(status, ContentUtils.STATUS_DRAFT)) {
      DraftPage draft = noteService.getDraftNoteById(id, currentIdentity.getUserId());
      if (draft == null) {
        throw new ObjectNotFoundException("Content with id " + id + " was not found");
      }
      noteService.removeDraftById(id);
      return;
    }
    Page note = noteService.getNoteById(id, currentIdentity);
    if (note == null) {
      throw new ObjectNotFoundException("Content with id " + id + " was not found");
    }
    if (!noteService.hasPermissionOnPage(note, PermissionType.EDITPAGE, currentIdentity)) {
      throw new IllegalAccessException("User " + currentIdentity.getUserId() + " is not authorized to delete note " + id);
    }
    noteService.deleteNote(note.getWikiType(), note.getWikiOwner(), note.getName(), currentIdentity);
  }

  private String effectiveStatus(String status) {
    return StringUtils.isBlank(status) ? ContentUtils.STATUS_PUBLISHED : status;
  }

  private List<ContentEntry> searchDraftNotes(ContentFilter filter, int fetchLimit, Identity currentIdentity) throws Exception {
    List<Long> spaceIds = NewsUtils.getMyFilteredSpacesIds(currentIdentity, filter.getSpaces());
    List<ContentEntry> entries = new ArrayList<>();
    for (Long spaceId : spaceIds) {
      Space space = spaceService.getSpaceById(String.valueOf(spaceId));
      if (space == null) {
        continue;
      }
      List<DraftPage> drafts;
      try {
        drafts = noteService.getDraftsOfWiki(space.getGroupId(), PortalConfig.GROUP_TYPE, NoteConstants.NOTE_HOME_NAME);
      } catch (Exception e) {
        // A space whose wiki has no Home page yet (e.g. it never had a note
        // saved) makes NoteService fail instead of returning an empty list -
        // skip it rather than failing the whole content list.
        LOG.debug("Unable to retrieve draft notes of space {}", space.getId(), e);
        continue;
      }
      for (DraftPage draft : drafts) {
        // Drafts are personal staging data: only the current user's own
        // drafts are ever shown, regardless of space membership.
        if (StringUtils.equals(draft.getAuthor(), currentIdentity.getUserId())) {
          entries.add(toDraftContentEntry(draft, space));
        }
      }
    }
    entries.sort(Comparator.comparing(ContentEntry::getDate, Comparator.nullsLast(Comparator.reverseOrder())));
    return entries.size() > fetchLimit ? entries.subList(0, fetchLimit) : entries;
  }

  private ContentEntry toDraftContentEntry(DraftPage draft, Space space) {
    ContentEntry entry = new ContentEntry();
    entry.setId(draft.getId());
    entry.setContentType(ContentUtils.CONTENT_TYPE_NOTES);
    entry.setIcon("fa-clipboard");
    entry.setTitle(draft.getTitle());
    entry.setSummary(resolveNoteSummary(draft));
    entry.setAuthorUsername(draft.getAuthor());
    entry.setAuthorDisplayName(draft.getAuthorFullName());
    if (StringUtils.isNotBlank(draft.getAuthor())) {
      org.exoplatform.social.core.identity.model.Identity authorIdentity = identityManager.getOrCreateUserIdentity(draft.getAuthor());
      if (authorIdentity != null && authorIdentity.getProfile() != null) {
        entry.setAuthorAvatarUrl(authorIdentity.getProfile().getAvatarUrl());
      }
    }
    entry.setSpaceId(space.getId());
    entry.setSpaceDisplayName(space.getDisplayName());
    entry.setSpaceAvatarUrl(space.getAvatarUrl());
    entry.setSpaceGroupId(space.getGroupId());
    entry.setParentId(draft.getParentPageId());
    entry.setDate(draft.getUpdatedDate());
    entry.setPublished(false);
    entry.setDraft(true);
    entry.setScheduled(false);
    entry.setCanEdit(true);
    entry.setCanDelete(true);
    entry.setCanPublish(false);
    entry.setCanSchedule(false);
    return entry;
  }

  private ContentEntry toContentEntry(Page note, Identity currentIdentity, long userIdentityId) {
    ContentEntry entry = new ContentEntry();
    entry.setId(note.getId());
    entry.setContentType(ContentUtils.CONTENT_TYPE_NOTES);
    entry.setIcon("fa-clipboard");
    entry.setTitle(note.getTitle());
    entry.setSummary(resolveNoteSummary(note));
    entry.setUrl(note.getUrl());
    entry.setAuthorUsername(note.getAuthor());
    entry.setAuthorDisplayName(note.getAuthorFullName());
    if (StringUtils.isNotBlank(note.getAuthor())) {
      org.exoplatform.social.core.identity.model.Identity authorIdentity = identityManager.getOrCreateUserIdentity(note.getAuthor());
      if (authorIdentity != null && authorIdentity.getProfile() != null) {
        entry.setAuthorAvatarUrl(authorIdentity.getProfile().getAvatarUrl());
      }
    }
    Space space = StringUtils.isBlank(note.getWikiOwner()) ? null : spaceService.getSpaceByGroupId(note.getWikiOwner());
    if (space != null) {
      entry.setSpaceId(space.getId());
      entry.setSpaceDisplayName(space.getDisplayName());
      entry.setSpaceAvatarUrl(space.getAvatarUrl());
    }
    entry.setSpaceGroupId(note.getWikiOwner());
    entry.setParentId(note.getParentPageId());
    entry.setDate(note.getUpdatedDate());
    // The number of attachments and the categories are read for all the
    // entries at once, in complete(). Page.getCategoryIds() is never populated
    // by NoteService itself: the object the links are read on is the one
    // NoteCategoryPlugin names, as the Notes application reads them.
    entry.setAttachmentObjectType(note.getAttachmentObjectType());
    entry.setCategoryObject(NoteCategoryPlugin.toCategoryObject(note));
    entry.setPublished(true);
    entry.setDraft(false);
    entry.setScheduled(false);
    entry.setCanEdit(noteService.hasPermissionOnPage(note, PermissionType.EDITPAGE, currentIdentity));
    entry.setCanDelete(entry.isCanEdit());
    entry.setCanPublish(canPublishNote(note, entry.isCanEdit()));
    entry.setCanSchedule(false);
    entry.setFavorite(isFavorite(note.getId(), userIdentityId));
    return entry;
  }

  private void setCategoryIds(List<ContentEntry> notes) {
    // Each object goes through its category plugin first, as when the links of
    // one object are read: those of a note posted to a feed are on the object
    // of its activity
    List<CategoryObject> objects = notes.stream()
                                        .map(note -> categoryPluginService.getObject(note.getCategoryObject()))
                                        .toList();
    Map<String, List<String>> objectIdsByType =
        objects.stream()
               .collect(Collectors.groupingBy(CategoryObject::getType,
                                              Collectors.mapping(CategoryObject::getId, Collectors.toList())));
    Map<String, Map<String, List<Long>>> categoryIdsByType = new HashMap<>();
    objectIdsByType.forEach((type, ids) -> categoryIdsByType.put(type, categoryLinkService.getLinkedIds(type, ids)));
    for (int i = 0; i < notes.size(); i++) {
      CategoryObject object = objects.get(i);
      notes.get(i)
           .setCategoryIds(categoryIdsByType.get(object.getType()).getOrDefault(object.getId(), Collections.emptyList()));
    }
  }

  private boolean isFavorite(String noteId, long userIdentityId) {
    return favoriteService.isFavorite(new Favorite(ContentUtils.CONTENT_TYPE_NOTES, noteId, null, userIdentityId));
  }

  private boolean canPublishNote(Page note, boolean canEdit) {
    return canEdit
        && StringUtils.equals(PortalConfig.GROUP_TYPE, note.getWikiType())
        && StringUtils.isNotBlank(note.getWikiOwner())
        && note.getWikiOwner().startsWith("/spaces/");
  }

  private String resolveNoteSummary(Page note) {
    String summary = note.getProperties() != null ? note.getProperties().getSummary() : null;
    return ContentUtils.resolveSummary(summary, note.getContent());
  }

}
