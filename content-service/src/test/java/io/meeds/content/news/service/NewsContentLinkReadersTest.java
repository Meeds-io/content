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
package io.meeds.content.news.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.lenient;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.content.news.model.News;
import io.meeds.social.cms.model.ContentLinkReaders;

@ExtendWith(MockitoExtension.class)
class NewsContentLinkReadersTest {

  @Mock
  private SpaceService spaceService;

  @InjectMocks
  private NewsService  newsService;

  @Test
  void testOnlyAnArticlePublishedForEveryoneOpensWithNoSignIn() {
    assertEquals(new ContentLinkReaders(true, null, "Title", "/portal/news-detail?newsId=7&type=article"), readers("posted", true, "all"));
    assertEquals(new ContentLinkReaders(true, null, "Title", null), readers("posted", true, null));
  }

  @Test
  void testAnArticleOfItsSpaceOrNotPublishedIsItsSpacesAndThoseItIsSharedIn() {
    ContentLinkReaders spaces = new ContentLinkReaders(false, List.of("/spaces/s5", "/spaces/s6"), "Title", null);

    assertEquals(spaces, readers("posted", true, "space"));
    assertEquals(spaces, readers("posted", false, "all"));
    assertEquals(spaces, readers("", true, "all"));
    assertEquals(spaces, readers(null, false, null));
  }

  @Test
  void testADraftAScheduledOneOneOfAnotherStateAndAMissingOneAreUnknown() {
    for (String state : new String[] { "draft", "staged", "archived" }) {
      assertEquals(ContentLinkReaders.UNKNOWN, readers(state, true, "all"), state);
    }
    assertEquals(ContentLinkReaders.UNKNOWN, newsService.getContentLinkReaders(null, "Title"));
  }

  private ContentLinkReaders readers(String state, boolean published, String audience) {
    for (String id : new String[] { "5", "6" }) {
      Space space = new Space();
      space.setGroupId("/spaces/s" + id);
      lenient().when(spaceService.getSpaceById(id)).thenReturn(space);
    }
    News news = new News();
    news.setId("7");
    news.setSpaceId("5");
    news.setSharedInSpacesList(List.of("6", "404"));
    news.setPublicationState(state);
    news.setPublished(published);
    news.setAudience(audience);
    return newsService.getContentLinkReaders(news, "Title");
  }

  @Test
  void testADeletedArticleAndOneWhoseSpaceIsGoneAreUnknown() {
    readers("posted", true, "all");
    News news = new News();
    news.setId("7");
    news.setPublicationState("posted");
    news.setPublished(true);
    news.setAudience("all");
    assertEquals(ContentLinkReaders.UNKNOWN, newsService.getContentLinkReaders(news, "Title"));
    news.setSpaceId("404");
    assertEquals(ContentLinkReaders.UNKNOWN, newsService.getContentLinkReaders(news, "Title"));
    news.setSpaceId("5");
    news.setDeleted(true);
    assertEquals(ContentLinkReaders.UNKNOWN, newsService.getContentLinkReaders(news, "Title"));
  }

}
