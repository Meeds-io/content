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
package io.meeds.content.newsletter.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.content.newsletter.constant.DeliveryRecipientType;
import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterRecipientPage;
import io.meeds.content.newsletter.storage.NewsletterStorage;

@ExtendWith(MockitoExtension.class)
class NewsletterRecipientReaderTest {

  private static final long                    ID        = 3;

  private static final int                     PAGE      = NewsletterRecipientReader.PAGE_SIZE;

  private static final long                    LAST      = 1000;

  private static final NewsletterAudience      SPACE     = new NewsletterAudience(NewsletterAudienceKind.SPACE, "5");

  private static final NewsletterAudience      GROUP     = new NewsletterAudience(NewsletterAudienceKind.GROUP, "/g");

  private static final NewsletterAudience      ALL_USERS = new NewsletterAudience(NewsletterAudienceKind.ALL_USERS, null);

  @Mock
  private NewsletterRecipientsService          newsletterRecipientsService;

  @Mock
  private NewsletterStorage                    newsletterStorage;

  @Mock
  private IdentityManager                      identityManager;

  @InjectMocks
  private NewsletterRecipientReader            reader;

  private final Map<String, SortedSet<String>> members   = new HashMap<>();

  @BeforeEach
  void setUp() {
    lenient().when(identityManager.getOrCreateUserIdentity(anyString())).thenAnswer(call -> {
      String username = call.getArgument(0);
      if (username.equals("unknown")) {
        return null;
      }
      Identity identity = new Identity("organization", username);
      identity.setId(username.replaceAll("\\D", ""));
      identity.setEnable(!username.startsWith("disabled"));
      identity.setDeleted(username.startsWith("deleted"));
      return identity;
    });
  }

  @Test
  void testEachEntryIsListedThenTheAddresses() {
    when(newsletterRecipientsService.getEnabledMembers(SPACE)).thenReturn(new TreeSet<>(List.of("u2", "u1", "disabled3", "deleted4", "unknown")));
    when(newsletterRecipientsService.getEnabledMembers(GROUP)).thenReturn(new TreeSet<>());
    when(newsletterStorage.getSubscribedEmailIds(ID, 0, LAST, PAGE)).thenReturn(List.of(7L, 9L));

    assertEquals(new NewsletterRecipientPage("1:", DeliveryRecipientType.USER, List.of(1L, 2L), false), read("", SPACE, GROUP));
    assertEquals(new NewsletterRecipientPage("e:", DeliveryRecipientType.USER, List.of(), false), read("1:", SPACE, GROUP));
    assertEquals(new NewsletterRecipientPage("e:9", DeliveryRecipientType.EMAIL, List.of(7L, 9L), true), read("e:", SPACE, GROUP));
  }

  @Test
  void testALargeGroupIsReadOnceAndListedByPages() {
    when(newsletterRecipientsService.getEnabledMembers(GROUP)).thenReturn(IntStream.range(0, PAGE + 1)
                                                                                   .mapToObj(i -> String.format("u%04d", i))
                                                                                   .collect(Collectors.toCollection(TreeSet::new)));
    NewsletterRecipientPage first = read("", GROUP);
    assertEquals(PAGE, first.recipientIds().size());
    assertEquals("0:u0499", first.next());
    NewsletterRecipientPage second = read(first.next(), GROUP);
    assertEquals(List.of(500L), second.recipientIds());
    assertEquals("e:", second.next());
    verify(newsletterRecipientsService, times(1)).getEnabledMembers(GROUP);
  }

  @Test
  void testAllUsersAreListedFromTheLastOneStored() {
    when(identityManager.getEnabledUsernames(false, "u1", PAGE)).thenReturn(List.of("u2"));
    assertEquals(new NewsletterRecipientPage("e:", DeliveryRecipientType.USER, List.of(2L), false), read("0:u1", ALL_USERS));
    when(identityManager.getEnabledUsernames(true, null, PAGE)).thenReturn(List.of("u3"));
    assertEquals(List.of(3L), read("", new NewsletterAudience(NewsletterAudienceKind.INTERNAL, null)).recipientIds());
  }

  @Test
  void testTheAddressesOfANewsletterAreListedByPages() {
    List<Long> page = LongStream.rangeClosed(1, PAGE).boxed().toList();
    when(newsletterStorage.getSubscribedEmailIds(ID, 0, LAST, PAGE)).thenReturn(page);
    when(newsletterStorage.getSubscribedEmailIds(ID, PAGE, LAST, PAGE)).thenReturn(List.of());
    NewsletterAudience everyone = new NewsletterAudience(NewsletterAudienceKind.PUBLIC, null);

    assertEquals("e:", read("", everyone).next());
    NewsletterRecipientPage first = read("e:", everyone);
    assertFalse(first.last());
    assertEquals("e:" + PAGE, first.next());
    NewsletterRecipientPage second = read(first.next(), everyone);
    assertTrue(second.last() && second.recipientIds().isEmpty());
    assertEquals("e:" + PAGE, second.next());
  }

  @Test
  void testAUserTwoEntriesNameIsCountedOnceAndTheSubscribedAddressesAreAdded() {
    when(newsletterRecipientsService.getEnabledMembers(SPACE)).thenReturn(new TreeSet<>(List.of("u1", "u2")));
    when(newsletterRecipientsService.getEnabledMembers(GROUP)).thenReturn(new TreeSet<>(List.of("u2", "u3")));
    when(newsletterStorage.countEmails(List.of(ID))).thenReturn(Map.of(ID, 4L), Map.of());
    assertEquals(7, reader.count(ID, List.of(SPACE, GROUP)));
    assertEquals(0, reader.count(ID, List.of(new NewsletterAudience(NewsletterAudienceKind.PUBLIC, null))));
  }

  /**
   * A campaign's recipients are counted as its sending lists them: its own
   * audience, each user once, and the addresses up to the last one it was
   * stored with, never those added since
   */
  @Test
  void testTheRecipientsOfACampaignAreCountedUpToItsLastAddress() {
    when(newsletterRecipientsService.getEnabledMembers(SPACE)).thenReturn(new TreeSet<>(List.of("u1", "u2")));
    when(newsletterRecipientsService.getEnabledMembers(GROUP)).thenReturn(new TreeSet<>(List.of("u2", "u3")));
    when(newsletterStorage.countEmails(ID, 44L)).thenReturn(2L);
    // Every address the newsletter holds now, those added since included
    lenient().when(newsletterStorage.countEmails(List.of(ID))).thenReturn(Map.of(ID, 9L));

    assertEquals(5, reader.count(ID, List.of(SPACE, GROUP), 44L));
    assertEquals(2, reader.count(ID, List.of(new NewsletterAudience(NewsletterAudienceKind.PUBLIC, null)), 44L));
    verify(newsletterStorage, never()).countEmails(anyCollection());
  }

  @Test
  void testAllUsersAreCountedPageByPage() {
    List<String> page = IntStream.range(0, 5000).mapToObj(i -> String.format("u%04d", i)).toList();
    when(identityManager.getEnabledUsernames(false, null, 5000)).thenReturn(page);
    when(identityManager.getEnabledUsernames(false, "u4999", 5000)).thenReturn(List.of("v"));
    when(newsletterStorage.countEmails(List.of(ID))).thenReturn(Map.of());
    assertEquals(5001, reader.count(ID, List.of(ALL_USERS)));
  }

  private NewsletterRecipientPage read(String from, NewsletterAudience... audience) {
    return reader.read(ID, List.of(audience), LAST, from, members);
  }

}
