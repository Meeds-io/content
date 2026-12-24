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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.env.MockEnvironment;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterComposition;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterDetails;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.model.NewsletterTest;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterDesignStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;
import io.meeds.layout.model.EmailPicture;

@ExtendWith(MockitoExtension.class)
class NewsletterCampaignServiceTest {

  private static final long           ID         = 3;

  private static final long           TEST_ID    = 30;

  private static final Newsletter     NEWSLETTER = new Newsletter(ID, "Weekly", "This week", "weekly", NewsletterAudienceType.ALL_USERS, 1, 0, 5,
                                                                  NewsletterStatus.DRAFT, false, Instant.EPOCH, Instant.EPOCH);

  @Mock
  private NewsletterService           newsletterService;

  @Mock
  private NewsletterRecipientsService newsletterRecipientsService;

  @Mock
  private NewsletterSiteService       newsletterSiteService;

  @Mock
  private NewsletterStorage           newsletterStorage;

  @Mock
  private NewsletterDesignStorage     newsletterDesignStorage;

  @Mock
  private NewsletterCampaignStorage   newsletterCampaignStorage;

  @Mock
  private NewsletterCampaignWriter    newsletterCampaignWriter;

  @Mock
  private NewsletterCampaignComposer  newsletterCampaignComposer;

  @Mock
  private NewsletterPictureService    newsletterPictureService;

  @Mock
  private NewsletterMailSender        newsletterMailSender;

  @Mock
  private NewsletterRequestRunner     newsletterRequestRunner;

  @Mock
  private IdentityManager             identityManager;

  /** The request running, counted from 1 */
  private int                         request;

  @Spy
  private MockEnvironment             environment = new MockEnvironment();

  @Spy
  @InjectMocks
  private NewsletterCampaignService   service;

  @BeforeEach
  void setUp() throws Exception {
    lenient().when(newsletterRequestRunner.call(any())).thenAnswer(call -> {
      request++;
      return call.<java.util.concurrent.Callable<?>> getArgument(0).call();
    });
    Identity requester = new Identity("organization", "requester");
    requester.setId("7");
    lenient().when(identityManager.getOrCreateUserIdentity("requester")).thenReturn(requester);
    lenient().when(identityManager.getIdentity(7L)).thenReturn(requester);
    lenient().when(newsletterService.getNewsletter(ID, "requester")).thenReturn(new NewsletterDetails(NEWSLETTER, List.of(), List.of()));
    lenient().when(newsletterRecipientsService.getLastEditor(NEWSLETTER, "requester")).thenReturn("editor");
    lenient().when(newsletterService.canManage(ID, "editor")).thenReturn(true);
    lenient().when(newsletterPictureService.newSecret()).thenReturn("secret");
    lenient().when(newsletterStorage.getNewsletter(ID)).thenReturn(NEWSLETTER);
    lenient().when(newsletterSiteService.getSiteName()).thenReturn("newsletters");
    lenient().when(newsletterDesignStorage.getDesign(ID)).thenReturn(new NewsletterDesign(ID, "nl3_abc", 1, 1, 2, 0, null, null, 0));
    lenient().when(newsletterDesignStorage.getDesignVersion(ID)).thenReturn(2);
    lenient().when(newsletterCampaignStorage.getTest(TEST_ID)).thenReturn(new NewsletterTest(TEST_ID, ID, 7, "secret", List.of("a@example.com", "b@example.com")));
    lenient().when(newsletterCampaignWriter.claim(eq(TEST_ID), eq(3), any())).thenReturn(1, 2, 3, 0);
    lenient().when(newsletterCampaignWriter.startSending(anyLong(), anyInt(), anyInt(), any(), anyList())).thenReturn(true);
    lenient().when(newsletterCampaignComposer.compose(any(), anyString(), nullable(io.meeds.layout.model.AudienceAccess.class), anyString(), any()))
             .thenReturn(new NewsletterComposition(new NewsletterEmailContent("This week", "<img src=\"ref-1\">", "text"),
                                                   List.of(new EmailPicture("ref-1", "image/png", null))));
    lenient().when(newsletterPictureService.copyPictures(anyList())).thenReturn(List.of(51L));
    lenient().when(newsletterPictureService.getPath(TEST_ID, "secret", 51)).thenReturn("/content/rest/newsletters/p/token");
  }

  @Test
  void testATestIsStoredThenPreparedOffTheRequest() throws Exception {
    doNothing().when(service).runTest(TEST_ID);
    when(newsletterCampaignWriter.createTest(ID, "click-1", 7, "secret", List.of("a@example.com", "b@example.com"))).thenReturn(TEST_ID);

    service.sendTest(ID, "click-1", List.of(" a@example.com ", "b@example.com", "A@Example.com"), "requester");

    verify(service, timeout(5000)).runTest(TEST_ID);
    service.shutdown();
  }

  @Test
  void testARetryOfTheSameClickSendsNothingMoreEvenWhenBothAreStoredAtOnce() throws Exception {
    when(newsletterCampaignStorage.isRequested(ID, "click-1")).thenReturn(true);
    service.sendTest(ID, "click-1", List.of("a@example.com"), "requester");
    verify(newsletterCampaignWriter, never()).createTest(anyLong(), anyString(), anyLong(), anyString(), anyList());

    when(newsletterCampaignStorage.isRequested(ID, "click-2")).thenReturn(false, true);
    when(newsletterCampaignWriter.createTest(eq(ID), eq("click-2"), anyLong(), anyString(), anyList())).thenThrow(new IllegalStateException("unique key"));
    service.sendTest(ID, "click-2", List.of("a@example.com"), "requester");
    verify(service, never()).runTest(anyLong());

    when(newsletterCampaignWriter.createTest(eq(ID), eq("click-3"), anyLong(), anyString(), anyList())).thenThrow(new IllegalStateException("database down"));
    List<String> addresses = List.of("a@example.com");
    assertThrows(IllegalStateException.class, () -> service.sendTest(ID, "click-3", addresses, "requester"));
  }

  @Test
  void testEachRefusalHasItsCodeAndStoresNothing() throws Exception {
    assertRefused("newsletter.test.noAddress", List.of());
    assertRefused("newsletter.test.noAddress", null);
    assertRefused("newsletter.invalidEmailAddress", List.of("a@example.com", "Name <b@example.com>"));
    assertRefused("newsletter.invalidEmailAddress", List.of("team: a@example.com, b@example.com;"));
    assertRefused("newsletter.test.tooManyAddresses", IntStream.range(0, 11).mapToObj(i -> i + "@example.com").toList());
    List<String> addresses = List.of("a@example.com");
    String longRequestId = "x".repeat(65);
    assertEquals("newsletter.test.invalidRequest",
                 assertThrows(IllegalArgumentException.class, () -> service.sendTest(ID, " ", addresses, "requester")).getMessage());
    assertThrows(IllegalArgumentException.class, () -> service.sendTest(ID, longRequestId, addresses, "requester"));

    when(newsletterService.canManage(ID, "editor")).thenReturn(false);
    assertThrows(NewsletterDesignConflictException.class, () -> service.sendTest(ID, "click-1", List.of("a@example.com"), "requester"));

    when(newsletterService.getNewsletter(ID, "stranger")).thenThrow(new ObjectNotFoundException("hidden"));
    assertThrows(ObjectNotFoundException.class, () -> service.sendTest(ID, "click-1", List.of("not an address"), "stranger"));
    verify(newsletterCampaignWriter, never()).createTest(anyLong(), anyString(), anyLong(), anyString(), anyList());
  }

  @Test
  void testTheLimitIsTheConfiguredOneAndABadValueKeepsTheDefault() throws Exception {
    environment.setProperty("meeds.newsletter.test.maxAddresses", "1");
    assertRefused("newsletter.test.tooManyAddresses", List.of("a@example.com", "b@example.com"));

    environment.setProperty("meeds.newsletter.test.maxAddresses", "0");
    assertRefused("newsletter.test.tooManyAddresses", IntStream.range(0, 11).mapToObj(i -> i + "@example.com").toList());
    when(newsletterCampaignWriter.createTest(anyLong(), anyString(), anyLong(), anyString(), anyList())).thenReturn(TEST_ID);
    doNothing().when(service).runTest(TEST_ID);
    service.sendTest(ID, "click-1", List.of("a@example.com", "b@example.com"), "requester");
    verify(service, timeout(5000)).runTest(TEST_ID);
    service.shutdown();
  }

  @Test
  void testThePreparedEmailIsFrozenWithItsPicturesThenSentToEachAddress() throws Exception {
    service.runTest(TEST_ID);

    ArgumentCaptor<NewsletterEmailContent> email = ArgumentCaptor.forClass(NewsletterEmailContent.class);
    verify(newsletterCampaignWriter).startSending(eq(TEST_ID), eq(1), eq(2), email.capture(), eq(List.of(51L)));
    assertTrue(email.getValue().html().endsWith("/content/rest/newsletters/p/token\">"), email.getValue().html());
    assertFalse(email.getValue().html().contains("ref-1"));
    verify(newsletterCampaignComposer).compose(eq(PageKey.parse("portal::newsletters::nl3_abc")), eq("This week"), any(), eq("editor"), any());
    verify(newsletterMailSender).send(email.getValue(), "a@example.com");
    verify(newsletterMailSender).send(email.getValue(), "b@example.com");
    verify(newsletterCampaignWriter).markSent(TEST_ID);
    verify(newsletterPictureService, never()).deleteCopies(anyList());
  }

  @Test
  void testAnAddressThatCantBeReachedKeepsTheTestFromNoOther() throws Exception {
    doThrow(new IllegalStateException("smtp")).when(newsletterMailSender).send(any(), eq("a@example.com"));
    service.runTest(TEST_ID);
    verify(newsletterMailSender).send(any(), eq("b@example.com"));
    verify(newsletterCampaignWriter).markSent(TEST_ID);
  }

  @Test
  void testATestThatReachesNoAddressIsSkippedAndNotTriedAgain() throws Exception {
    doThrow(new IllegalStateException("smtp")).when(newsletterMailSender).send(any(), anyString());
    service.runTest(TEST_ID);
    verify(newsletterCampaignWriter).skipFailed(TEST_ID);
    verify(newsletterCampaignWriter, never()).markSent(anyLong());
    verify(newsletterMailSender, times(2)).send(any(), anyString());
  }

  @Test
  void testACompositionThatFailsIsTriedThreeTimesThenSkipped() throws Exception {
    when(newsletterCampaignComposer.compose(any(), anyString(), any(), anyString(), any())).thenThrow(new IllegalStateException("page gone"));

    service.runTest(TEST_ID);

    verify(newsletterCampaignComposer, times(3)).compose(any(), anyString(), any(), anyString(), any());
    verify(newsletterCampaignWriter, times(3)).releaseClaim(eq(TEST_ID), anyInt());
    verify(newsletterCampaignWriter).skipSpent(eq(TEST_ID), eq(3), any());
    verify(newsletterMailSender, never()).send(any(), anyString());
  }

  @Test
  void testAnErrorOfARendererEndsTheTestAsAnyFailure() throws Exception {
    when(newsletterCampaignComposer.compose(any(), anyString(), any(), anyString(), any())).thenThrow(new NoSuchMethodError("older add-on"));

    service.runTest(TEST_ID);

    verify(newsletterCampaignWriter, times(3)).releaseClaim(eq(TEST_ID), anyInt());
    verify(newsletterCampaignWriter).skipSpent(eq(TEST_ID), eq(3), any());
  }

  /** Another node prepares it: skipping it here would end a test being sent there */
  @Test
  void testATestSomeoneElsePreparesIsLeftToThem() {
    when(newsletterCampaignWriter.claim(eq(TEST_ID), eq(3), any())).thenReturn(0);

    service.runTest(TEST_ID);

    verify(newsletterCampaignWriter, never()).skipFailed(anyLong());
    verify(newsletterCampaignWriter, never()).skipSpent(anyLong(), anyInt(), any());
  }

  @Test
  void testADesignSavedDuringTheCompositionIsComposedAgainAndItsCopiesDeleted() throws Exception {
    when(newsletterCampaignWriter.startSending(anyLong(), anyInt(), anyInt(), any(), anyList())).thenReturn(false, true);

    service.runTest(TEST_ID);

    verify(newsletterCampaignComposer, times(2)).compose(any(), anyString(), any(), anyString(), any());
    verify(newsletterPictureService, times(1)).deleteCopies(List.of(51L));
    verify(newsletterCampaignWriter).markSent(TEST_ID);
  }

  /** A page already loaded in a request is read as it was then, whatever was saved since */
  @Test
  void testEachAttemptReadsThePageAndTheVersionInARequestOfItsOwn() throws Exception {
    List<Integer> compositions = new java.util.ArrayList<>();
    List<Integer> versions = new java.util.ArrayList<>();
    NewsletterComposition composition = newsletterCampaignComposer.compose(PageKey.parse("portal::newsletters::nl3_abc"), "", null, "", null);
    when(newsletterCampaignComposer.compose(any(), anyString(), any(), anyString(), any())).thenAnswer(call -> {
      compositions.add(request);
      return composition;
    });
    when(newsletterDesignStorage.getDesignVersion(ID)).thenAnswer(call -> {
      versions.add(request);
      return 2;
    });
    when(newsletterCampaignWriter.startSending(anyLong(), anyInt(), anyInt(), any(), anyList())).thenReturn(false, true);

    service.runTest(TEST_ID);

    assertEquals(List.of(1, 3), compositions);
    assertEquals(List.of(1, 3), versions);
  }

  /** The mutant this kills removes the annotation: a step would then run with no container and no request */
  @Test
  void testAStepRunsInTheContainersRequest() throws Exception {
    assertTrue(NewsletterRequestRunner.class.getMethod("call", java.util.concurrent.Callable.class)
                                            .isAnnotationPresent(io.meeds.common.ContainerTransactional.class));
  }

  /** The pictures of an email that left are served while its test is not skipped */
  @Test
  void testATestWhoseEndCantBeRecordedIsNeitherSkippedNorSentAgain() throws Exception {
    when(newsletterCampaignWriter.markSent(TEST_ID)).thenThrow(new IllegalStateException("database down"));

    service.runTest(TEST_ID);

    verify(newsletterCampaignWriter, never()).skipFailed(anyLong());
    verify(newsletterCampaignWriter, never()).releaseClaim(anyLong(), anyInt());
    verify(newsletterMailSender, times(2)).send(any(), anyString());
  }

  @Test
  void testAnErrorAtOneAddressKeepsTheTestFromNoOtherAndNeverSkipsIt() throws Exception {
    when(newsletterCampaignWriter.claim(eq(TEST_ID), eq(3), any())).thenReturn(1, 0);
    lenient().doThrow(new NoClassDefFoundError("mail")).when(newsletterMailSender).send(any(), eq("b@example.com"));

    service.runTest(TEST_ID);

    verify(newsletterMailSender).send(any(), eq("a@example.com"));
    verify(newsletterCampaignWriter).markSent(TEST_ID);
    verify(newsletterCampaignWriter, never()).skipFailed(anyLong());
  }

  @Test
  void testAnErrorRecordingTheEndNeverSkipsTheTest() {
    when(newsletterCampaignWriter.claim(eq(TEST_ID), eq(3), any())).thenReturn(1, 0);
    when(newsletterCampaignWriter.markSent(TEST_ID)).thenThrow(new NoClassDefFoundError("persistence"));

    service.runTest(TEST_ID);

    verify(newsletterCampaignWriter, never()).skipFailed(anyLong());
  }

  @Test
  void testAPictureWithNoCopyLeavesTheEmailAlone() throws Exception {
    when(newsletterPictureService.copyPictures(anyList())).thenReturn(java.util.Collections.singletonList(null));

    service.runTest(TEST_ID);

    ArgumentCaptor<NewsletterEmailContent> email = ArgumentCaptor.forClass(NewsletterEmailContent.class);
    verify(newsletterCampaignWriter).startSending(eq(TEST_ID), eq(1), eq(2), email.capture(), eq(List.of()));
    assertFalse(email.getValue().html().contains("<img"), email.getValue().html());
    verify(newsletterCampaignWriter).markSent(TEST_ID);
  }

  @Test
  void testADesignBeingPublishedIsWaitedFor() throws Exception {
    doNothing().when(service).pause();
    when(newsletterDesignStorage.getDesignVersion(ID)).thenReturn(3, 3, 4, 4);

    service.runTest(TEST_ID);

    verify(service, times(2)).pause();
    verify(newsletterCampaignWriter).markSent(TEST_ID);
  }

  @Test
  void testAnEditorWhoStopsManagingBeforeTheSendingSendsNothing() throws Exception {
    when(newsletterService.canManage(ID, "editor")).thenReturn(true, false, true, false, true, false);

    service.runTest(TEST_ID);

    verify(newsletterCampaignWriter, never()).startSending(anyLong(), anyInt(), anyInt(), any(), anyList());
    verify(newsletterPictureService, never()).copyPictures(anyList());
    verify(newsletterCampaignWriter).skipSpent(eq(TEST_ID), eq(3), any());
  }

  @Test
  void testTheScheduleJobQueuesStoppedTestsEndsSpentOnesAndPurgesOldOnes() {
    doNothing().when(service).restartTransaction();
    doNothing().when(service).runTest(anyLong());
    when(newsletterCampaignStorage.getUnprepared(eq(CampaignKind.TEST), eq(3), any(), eq(100))).thenReturn(List.of(41L, 42L));
    when(newsletterCampaignStorage.getSpent(eq(CampaignKind.TEST), eq(3), any(), eq(100))).thenReturn(List.of(51L, 52L));
    when(newsletterCampaignStorage.getTestsCreatedBefore(any(), eq(100))).thenReturn(List.of(61L));
    when(newsletterCampaignWriter.skipSpent(eq(51L), eq(3), any())).thenThrow(new IllegalStateException("one turn fails"));
    when(newsletterCampaignWriter.delete(61L)).thenReturn(List.of(9L));
    Instant now = Instant.now();

    service.runScheduled();

    verify(service, timeout(5000)).runTest(41);
    verify(service, timeout(5000)).runTest(42);
    verify(newsletterCampaignWriter).skipSpent(eq(52L), eq(3), any());
    verify(newsletterPictureService).deleteCopies(List.of(9L));
    verify(service, times(4)).restartTransaction();
    ArgumentCaptor<Instant> stale = ArgumentCaptor.forClass(Instant.class);
    ArgumentCaptor<Instant> old = ArgumentCaptor.forClass(Instant.class);
    verify(newsletterCampaignStorage).getUnprepared(eq(CampaignKind.TEST), eq(3), stale.capture(), eq(100));
    verify(newsletterCampaignStorage).getTestsCreatedBefore(old.capture(), eq(100));
    assertEquals(720f, (float) java.time.Duration.between(stale.getValue(), now).toSeconds(), 5f);
    assertEquals(30, java.time.Duration.between(old.getValue(), now.plusSeconds(5)).toDays());
  }

  @Test
  void testEveryAttemptWaitsForTheIntroductionUntilOneDeadline() throws Exception {
    environment.setProperty("meeds.newsletter.ai.timeoutSeconds", "50");
    when(newsletterCampaignComposer.compose(any(), anyString(), any(), anyString(), any())).thenThrow(new IllegalStateException("page gone"));
    Instant now = Instant.now();

    service.runTest(TEST_ID);

    ArgumentCaptor<Instant> deadlines = ArgumentCaptor.forClass(Instant.class);
    verify(newsletterCampaignComposer, times(3)).compose(any(), anyString(), any(), anyString(), deadlines.capture());
    assertEquals(1, deadlines.getAllValues().stream().distinct().count());
    assertEquals(50f, (float) java.time.Duration.between(now, deadlines.getValue()).toSeconds(), 5f);
  }

  private void assertRefused(String code, List<String> addresses) {
    assertEquals(code,
                 assertThrows(IllegalArgumentException.class, () -> service.sendTest(ID, "click-1", addresses, "requester")).getMessage());
  }

}
