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
package io.meeds.content.newsletter.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import io.meeds.content.newsletter.dao.NewsletterDAO;
import io.meeds.content.newsletter.dao.NewsletterLiveSettingDAO;
import io.meeds.content.newsletter.dao.NewsletterPageDAO;

@ExtendWith(MockitoExtension.class)
class NewsletterRecordedPagesTest {

  @Mock
  private NewsletterPageDAO        newsletterPageDAO;

  @Mock
  private NewsletterDAO            newsletterDAO;

  @Mock
  private NewsletterLiveSettingDAO newsletterLiveSettingDAO;

  @InjectMocks
  private NewsletterDesignStorage  newsletterDesignStorage;

  /** The names are read by chunks, each one query naming at most a chunk */
  @Test
  void theRecordsOfManyPagesAreReadByChunks() {
    List<String> names = new ArrayList<>();
    for (int i = 0; i < NewsletterDesignStorage.RECORDED_PAGES_CHUNK + 52; i++) {
      names.add("nl1_page" + i);
    }
    when(newsletterPageDAO.findRecordedPageNames(anyCollection())).thenReturn(List.of("nl1_page3"), List.of("nl1_page510"));

    assertEquals(Set.of("nl1_page3", "nl1_page510"), newsletterDesignStorage.getRecordedPageNames(names));

    @SuppressWarnings("unchecked")
    ArgumentCaptor<Collection<String>> chunks = ArgumentCaptor.forClass(Collection.class);
    verify(newsletterPageDAO, times(2)).findRecordedPageNames(chunks.capture());
    assertEquals(List.of(NewsletterDesignStorage.RECORDED_PAGES_CHUNK, 52), chunks.getAllValues().stream().map(Collection::size).toList());
  }

}
