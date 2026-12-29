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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.env.MockEnvironment;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.content.activitylist.model.ActivityListItemNumbers;
import io.meeds.content.activitylist.service.ActivityListService;
import io.meeds.content.activitylist.util.ActivityListNumbersUtils;
import io.meeds.content.newsletter.constant.NewsletterContentWarning;
import io.meeds.content.newsletter.constant.NewsletterSendingMode;
import io.meeds.content.newsletter.constant.CampaignItemAccess;
import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.ContentLinkReaderKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAddressedEmail;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterCampaignItem;
import io.meeds.content.newsletter.model.NewsletterCampaignWrite;
import io.meeds.content.newsletter.model.NewsletterComposedLink;
import io.meeds.content.newsletter.model.NewsletterComposition;
import io.meeds.content.newsletter.model.NewsletterContentLinkReader;
import io.meeds.content.newsletter.model.NewsletterContentLinkVersions;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterDetails;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.model.NewsletterPreparation;
import io.meeds.content.newsletter.model.NewsletterTest;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterDeliveryStorage;
import io.meeds.content.newsletter.storage.NewsletterDesignStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;
import io.meeds.content.newsletter.util.NewsletterEmailSlotUtils;
import io.meeds.layout.model.EmailPicture;

@ExtendWith(MockitoExtension.class)
class NewsletterCampaignServiceTest {

  private static final long           ID         = 3;

  private static final long           TEST_ID    = 30;

  private static final long           CAMPAIGN_ID = 90;

  /** A campaign the newsletter's schedule made, for the occurrence {@link #RUN} */
  private static final long           SCHEDULED_ID = 91;

  private static final Instant        RUN        = Instant.parse("2026-12-25T17:00:00Z");

  /** A day ahead of the server's most of the time */
  private static final ZoneId         ZONE       = ZoneId.of("Pacific/Kiritimati");

  private static final NewsletterCampaignItem ITEM = new NewsletterCampaignItem(0, "news", "7", CampaignItemAccess.ALL_USERS, 0, false);

  /** A write that was made, and that replaced or ended nothing that held pictures */
  private static final NewsletterCampaignWrite WRITTEN = NewsletterCampaignWrite.of(List.of());

  private static final NewsletterContentLinkReader READER = new NewsletterContentLinkReader("notes", "9", ContentLinkReaderKind.GROUP, "/spaces/a");

  private static final NewsletterComposedLink LINK = new NewsletterComposedLink("link-1",
                                                                              new NewsletterContentLinkVersions("notes", "9", "(mark)", "Secret", "https://x.example/9", null),
                                                                              List.of(READER));

  private static final Newsletter     NEWSLETTER = new Newsletter(ID, "Weekly", "This week", "weekly", NewsletterAudienceType.ALL_USERS, 1, 0, 5,
                                                                  NewsletterStatus.DRAFT, false, Instant.EPOCH, Instant.EPOCH, null);

  @Mock
  private NewsletterService           newsletterService;

  @Mock
  private NewsletterRecipientsService newsletterRecipientsService;

  @Mock
  private NewsletterRecipientReader   newsletterRecipientReader;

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
  private NewsletterDeliveryStorage   newsletterDeliveryStorage;

  @Mock
  private NewsletterDeliveryWriter    newsletterDeliveryWriter;

  @Mock
  private ActivityListService         activityListService;

  @Mock
  private NewsletterCampaignComposer  newsletterCampaignComposer;

  @Mock
  private NewsletterManagerNotifier   newsletterManagerNotifier;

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
    lenient().when(newsletterRecipientsService.getCampaignEditor(NEWSLETTER, 7)).thenReturn("editor");
    lenient().when(newsletterService.canManage(ID, "editor")).thenReturn(true);
    lenient().when(newsletterPictureService.newSecret()).thenReturn("secret");
    lenient().when(newsletterStorage.getNewsletter(ID)).thenReturn(NEWSLETTER);
    lenient().when(newsletterSiteService.getSiteName()).thenReturn("newsletters");
    lenient().when(newsletterDesignStorage.getDesign(ID)).thenReturn(new NewsletterDesign(ID, "nl3_abc", 1, 1, 2, 0, null, null, 0));
    lenient().when(newsletterDesignStorage.getDesignVersion(ID)).thenReturn(2);
    lenient().when(newsletterCampaignStorage.getTest(TEST_ID)).thenReturn(new NewsletterTest(TEST_ID, ID, 7, "secret", List.of("a@example.com", "b@example.com")));
    lenient().when(newsletterCampaignStorage.getPreparation(TEST_ID)).thenReturn(new NewsletterPreparation(TEST_ID, ID, CampaignKind.TEST, 7, "secret", null, null));
    lenient().when(newsletterCampaignStorage.getPreparation(CAMPAIGN_ID)).thenReturn(new NewsletterPreparation(CAMPAIGN_ID, ID, CampaignKind.CAMPAIGN, 7, "secret", null, null));
    lenient().when(newsletterCampaignWriter.claim(eq(CAMPAIGN_ID), eq(3), any())).thenReturn(1, 2, 3, 0);
    // A write no test names is refused, as one that finds its campaign moved meanwhile
    lenient().when(newsletterCampaignWriter.skipSpent(anyLong(), anyInt(), any())).thenReturn(NewsletterCampaignWrite.REFUSED);
    lenient().when(newsletterCampaignWriter.holdCampaign(anyLong(), anyInt(), anyInt(), any(), anyList(), anyList(), anyList(), any()))
             .thenReturn(NewsletterCampaignWrite.REFUSED);
    lenient().when(newsletterCampaignWriter.startCampaign(anyLong(), anyInt(), anyInt(), any(), anyList(), anyList(), anyList(), any())).thenReturn(WRITTEN);
    lenient().when(newsletterPictureService.getPath(CAMPAIGN_ID, "secret", 51)).thenReturn("/content/rest/newsletters/p/campaign-token");
    lenient().when(activityListService.getZone()).thenReturn(ZONE);
    lenient().when(newsletterCampaignWriter.claim(eq(TEST_ID), eq(3), any())).thenReturn(1, 2, 3, 0);
    lenient().when(newsletterCampaignWriter.startSending(anyLong(), anyInt(), anyInt(), any(), anyList())).thenReturn(WRITTEN);
    lenient().when(newsletterCampaignComposer.compose(any(), anyString(), nullable(io.meeds.layout.model.AudienceAccess.class), any(), anyString(), any()))
             .thenReturn(new NewsletterComposition(new NewsletterEmailContent("This week", "<img src=\"ref-1\">link-1", "text link-1"),
                                                   List.of(new EmailPicture("ref-1", "image/png", null)),
                                                   List.of(ITEM),
                                                   List.of(LINK), null));
    lenient().when(newsletterPictureService.copyPictures(anyList())).thenReturn(List.of(51L));
    lenient().when(newsletterPictureService.getPath(TEST_ID, "secret", 51)).thenReturn("/content/rest/newsletters/p/token");
  }

  @Test
  void testATestIsStoredThenPreparedOffTheRequest() throws Exception {
    doNothing().when(service).prepare(TEST_ID);
    when(newsletterCampaignWriter.createTest(ID, "click-1", 7, "secret", List.of("a@example.com", "b@example.com"))).thenReturn(TEST_ID);

    service.sendTest(ID, "click-1", List.of(" a@example.com ", "b@example.com", "A@Example.com"), "requester");

    verify(service, timeout(5000)).prepare(TEST_ID);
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
    verify(service, never()).prepare(anyLong());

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
    doNothing().when(service).prepare(TEST_ID);
    service.sendTest(ID, "click-1", List.of("a@example.com", "b@example.com"), "requester");
    verify(service, timeout(5000)).prepare(TEST_ID);
    service.shutdown();
  }

  @Test
  void testThePreparedEmailIsFrozenWithItsPicturesThenSentToEachAddress() throws Exception {
    service.prepare(TEST_ID);

    ArgumentCaptor<NewsletterEmailContent> email = ArgumentCaptor.forClass(NewsletterEmailContent.class);
    verify(newsletterCampaignWriter).startSending(eq(TEST_ID), eq(1), eq(2), email.capture(), eq(List.of(51L)));
    assertTrue(email.getValue().html().endsWith("/content/rest/newsletters/p/token\">(mark)"), email.getValue().html());
    assertFalse(email.getValue().html().contains("ref-1"));
    assertEquals("text (mark)", email.getValue().text());
    verify(newsletterCampaignComposer).compose(eq(PageKey.parse("portal::newsletters::nl3_abc")), eq("This week"), any(), any(), eq("editor"), any());
    verify(newsletterMailSender).send(new NewsletterAddressedEmail(email.getValue(), "a@example.com", null));
    verify(newsletterMailSender).send(new NewsletterAddressedEmail(email.getValue(), "b@example.com", null));
    verify(newsletterCampaignWriter).markSent(TEST_ID);
    verify(newsletterPictureService, never()).deleteCopies(anyList());
  }

  @Test
  void testAnAddressThatCantBeReachedKeepsTheTestFromNoOther() throws Exception {
    doThrow(new IllegalStateException("smtp")).when(newsletterMailSender).send(to("a@example.com"));
    service.prepare(TEST_ID);
    verify(newsletterMailSender).send(to("b@example.com"));
    verify(newsletterCampaignWriter).markSent(TEST_ID);
  }

  @Test
  void testATestThatReachesNoAddressIsSkippedAndNotTriedAgain() throws Exception {
    doThrow(new IllegalStateException("smtp")).when(newsletterMailSender).send(any());
    service.prepare(TEST_ID);
    verify(newsletterCampaignWriter).skipFailed(TEST_ID);
    verify(newsletterCampaignWriter, never()).markSent(anyLong());
    verify(newsletterMailSender, times(2)).send(any());
  }

  @Test
  void testACompositionThatFailsIsTriedThreeTimesThenSkipped() throws Exception {
    when(newsletterCampaignComposer.compose(any(), anyString(), any(), any(), anyString(), any())).thenThrow(new IllegalStateException("page gone"));

    service.prepare(TEST_ID);

    verify(newsletterCampaignComposer, times(3)).compose(any(), anyString(), any(), any(), anyString(), any());
    verify(newsletterCampaignWriter, times(3)).releaseClaim(eq(TEST_ID), anyInt());
    verify(newsletterCampaignWriter).skipSpent(eq(TEST_ID), eq(3), any());
    verify(newsletterMailSender, never()).send(any());
  }

  @Test
  void testAnErrorOfARendererEndsTheTestAsAnyFailure() throws Exception {
    when(newsletterCampaignComposer.compose(any(), anyString(), any(), any(), anyString(), any())).thenThrow(new NoSuchMethodError("older add-on"));

    service.prepare(TEST_ID);

    verify(newsletterCampaignWriter, times(3)).releaseClaim(eq(TEST_ID), anyInt());
    verify(newsletterCampaignWriter).skipSpent(eq(TEST_ID), eq(3), any());
  }

  /** Another node prepares it: skipping it here would end a test being sent there */
  @Test
  void testATestSomeoneElsePreparesIsLeftToThem() {
    when(newsletterCampaignWriter.claim(eq(TEST_ID), eq(3), any())).thenReturn(0);

    service.prepare(TEST_ID);

    verify(newsletterCampaignWriter, never()).skipFailed(anyLong());
    verify(newsletterCampaignWriter, never()).skipSpent(anyLong(), anyInt(), any());
  }

  @Test
  void testADesignSavedDuringTheCompositionIsComposedAgainAndItsCopiesDeleted() throws Exception {
    when(newsletterCampaignWriter.startSending(anyLong(), anyInt(), anyInt(), any(), anyList())).thenReturn(NewsletterCampaignWrite.REFUSED, WRITTEN);

    service.prepare(TEST_ID);

    verify(newsletterCampaignComposer, times(2)).compose(any(), anyString(), any(), any(), anyString(), any());
    verify(newsletterPictureService, times(1)).deleteCopies(List.of(51L));
    verify(newsletterCampaignWriter).markSent(TEST_ID);
  }

  /** A page already loaded in a request is read as it was then, whatever was saved since */
  @Test
  void testEachAttemptReadsThePageAndTheVersionInARequestOfItsOwn() throws Exception {
    List<Integer> compositions = new java.util.ArrayList<>();
    List<Integer> versions = new java.util.ArrayList<>();
    NewsletterComposition composition = newsletterCampaignComposer.compose(PageKey.parse("portal::newsletters::nl3_abc"), "", null, null, "", null);
    when(newsletterCampaignComposer.compose(any(), anyString(), any(), any(), anyString(), any())).thenAnswer(call -> {
      compositions.add(request);
      return composition;
    });
    when(newsletterDesignStorage.getDesignVersion(ID)).thenAnswer(call -> {
      versions.add(request);
      return 2;
    });
    when(newsletterCampaignWriter.startSending(anyLong(), anyInt(), anyInt(), any(), anyList())).thenReturn(NewsletterCampaignWrite.REFUSED, WRITTEN);

    service.prepare(TEST_ID);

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

    service.prepare(TEST_ID);

    verify(newsletterCampaignWriter, never()).skipFailed(anyLong());
    verify(newsletterCampaignWriter, never()).releaseClaim(anyLong(), anyInt());
    verify(newsletterMailSender, times(2)).send(any());
  }

  @Test
  void testAnErrorAtOneAddressKeepsTheTestFromNoOtherAndNeverSkipsIt() throws Exception {
    when(newsletterCampaignWriter.claim(eq(TEST_ID), eq(3), any())).thenReturn(1, 0);
    lenient().doThrow(new NoClassDefFoundError("mail")).when(newsletterMailSender).send(to("b@example.com"));

    service.prepare(TEST_ID);

    verify(newsletterMailSender).send(to("a@example.com"));
    verify(newsletterCampaignWriter).markSent(TEST_ID);
    verify(newsletterCampaignWriter, never()).skipFailed(anyLong());
  }

  @Test
  void testAnErrorRecordingTheEndNeverSkipsTheTest() {
    when(newsletterCampaignWriter.claim(eq(TEST_ID), eq(3), any())).thenReturn(1, 0);
    when(newsletterCampaignWriter.markSent(TEST_ID)).thenThrow(new NoClassDefFoundError("persistence"));

    service.prepare(TEST_ID);

    verify(newsletterCampaignWriter, never()).skipFailed(anyLong());
  }

  @Test
  void testAPictureWithNoCopyLeavesTheEmailAlone() throws Exception {
    when(newsletterPictureService.copyPictures(anyList())).thenReturn(java.util.Collections.singletonList(null));

    service.prepare(TEST_ID);

    ArgumentCaptor<NewsletterEmailContent> email = ArgumentCaptor.forClass(NewsletterEmailContent.class);
    verify(newsletterCampaignWriter).startSending(eq(TEST_ID), eq(1), eq(2), email.capture(), eq(List.of()));
    assertFalse(email.getValue().html().contains("<img"), email.getValue().html());
    verify(newsletterCampaignWriter).markSent(TEST_ID);
  }

  @Test
  void testADesignBeingPublishedIsWaitedFor() throws Exception {
    doNothing().when(service).pause();
    when(newsletterDesignStorage.getDesignVersion(ID)).thenReturn(3, 3, 4, 4);

    service.prepare(TEST_ID);

    verify(service, times(2)).pause();
    verify(newsletterCampaignWriter).markSent(TEST_ID);
  }

  @Test
  void testAnEditorWhoStopsManagingBeforeTheSendingSendsNothing() throws Exception {
    when(newsletterService.canManage(ID, "editor")).thenReturn(true, false, true, false, true, false);

    service.prepare(TEST_ID);

    verify(newsletterCampaignWriter, never()).startSending(anyLong(), anyInt(), anyInt(), any(), anyList());
    verify(newsletterPictureService, never()).copyPictures(anyList());
    verify(newsletterCampaignWriter).skipSpent(eq(TEST_ID), eq(3), any());
  }

  @Test
  void testTheScheduleJobQueuesStoppedTestsEndsSpentOnesAndPurgesOldOnes() {
    doNothing().when(service).restartTransaction();
    doNothing().when(service).prepare(anyLong());
    when(newsletterCampaignStorage.getUnprepared(eq(CampaignKind.TEST), eq(3), any(), eq(100))).thenReturn(List.of(41L, 42L));
    when(newsletterCampaignStorage.getSpent(eq(CampaignKind.TEST), eq(3), any(), eq(100))).thenReturn(List.of(51L, 52L));
    when(newsletterCampaignStorage.getUnprepared(eq(CampaignKind.CAMPAIGN), eq(3), any(), eq(100))).thenReturn(List.of(43L));
    when(newsletterCampaignStorage.getSpent(eq(CampaignKind.CAMPAIGN), eq(3), any(), eq(100))).thenReturn(List.of(53L));
    when(newsletterDeliveryStorage.getCampaignsSentBefore(any(), eq(100))).thenReturn(List.of(71L));
    when(newsletterCampaignStorage.getTestsCreatedBefore(any(), eq(100))).thenReturn(List.of(61L));
    when(newsletterCampaignWriter.skipSpent(eq(51L), eq(3), any())).thenThrow(new IllegalStateException("one turn fails"));
    when(newsletterCampaignWriter.delete(61L)).thenReturn(List.of(9L));
    Instant now = Instant.now();

    service.runScheduled();

    verify(service, timeout(5000)).prepare(41);
    verify(service, timeout(5000)).prepare(42);
    verify(newsletterCampaignWriter).skipSpent(eq(52L), eq(3), any());
    verify(newsletterPictureService).deleteCopies(List.of(9L));
    verify(newsletterCampaignWriter).skipSpent(eq(53L), eq(3), any());
    verify(service, timeout(5000)).prepare(43);
    verify(newsletterDeliveryWriter).deleteDeliveries(71);
    verify(service, times(7)).restartTransaction();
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
    when(newsletterCampaignComposer.compose(any(), anyString(), any(), any(), anyString(), any())).thenThrow(new IllegalStateException("page gone"));
    Instant now = Instant.now();

    service.prepare(TEST_ID);

    ArgumentCaptor<Instant> deadlines = ArgumentCaptor.forClass(Instant.class);
    verify(newsletterCampaignComposer, times(3)).compose(any(), anyString(), any(), any(), anyString(), deadlines.capture());
    assertEquals(1, deadlines.getAllValues().stream().distinct().count());
    assertEquals(50f, (float) java.time.Duration.between(now, deadlines.getValue()).toSeconds(), 5f);
  }

  @Test
  void testACampaignIsFrozenForItsOwnAudienceAndLeftToTheSender() throws Exception {
    List<NewsletterAudience> audience = List.of(new NewsletterAudience(NewsletterAudienceKind.SPACE, "5"));
    java.util.function.Predicate<List<String>> usersInside = _ -> true;
    io.meeds.layout.model.AudienceAccess access = io.meeds.layout.model.AudienceAccess.editor("campaign");
    when(newsletterStorage.getCampaignAudience(CAMPAIGN_ID)).thenReturn(audience);
    when(newsletterRecipientsService.getCampaignAccess(audience, "editor")).thenReturn(access);
    when(newsletterRecipientsService.getGroupsAccess(audience)).thenReturn(usersInside);

    service.prepare(CAMPAIGN_ID);

    verify(newsletterCampaignComposer).compose(any(), eq("This week"), eq(access), eq(usersInside), eq("editor"), any());
    ArgumentCaptor<NewsletterEmailContent> email = ArgumentCaptor.forClass(NewsletterEmailContent.class);
    verify(newsletterCampaignWriter).startCampaign(eq(CAMPAIGN_ID), eq(1), eq(2), email.capture(), eq(List.of(51L)), eq(List.of(ITEM)), eq(List.of(READER)), isNull());
    assertTrue(email.getValue().html().contains("p/campaign-token"), email.getValue().html());
    assertFalse(email.getValue().html().contains("Secret") || email.getValue().html().contains("link-1"), email.getValue().html());
    verify(newsletterMailSender, never()).send(any());
    verify(newsletterCampaignWriter, never()).markSent(anyLong());
  }

  @Test
  void testACampaignOfTheModulesDayIsStoredThenPreparedOffTheRequest() throws Exception {
    doNothing().when(service).prepare(CAMPAIGN_ID);
    LocalDate today = LocalDate.now(ZONE);
    when(newsletterCampaignStorage.getNextSuffix(ID, today)).thenReturn(3);
    when(newsletterCampaignWriter.createCampaign(ID, "click-1", 7, "secret", today, 3)).thenReturn(CAMPAIGN_ID);

    service.sendNow(ID, "click-1", "requester");
    verify(service, timeout(5000)).prepare(CAMPAIGN_ID);
    service.shutdown();

    when(newsletterCampaignStorage.isRequested(ID, "click-1")).thenReturn(true);
    service.sendNow(ID, "click-1", "requester");
    verify(newsletterCampaignWriter, times(1)).createCampaign(anyLong(), anyString(), anyLong(), anyString(), any(), anyInt());
  }

  @Test
  void testAPlaceTakenInBetweenIsAskedForThreeTimes() throws Exception {
    doNothing().when(service).prepare(CAMPAIGN_ID);
    when(newsletterCampaignStorage.getNextSuffix(eq(ID), any())).thenReturn(1, 2, 3);
    when(newsletterCampaignStorage.isSuffixTaken(eq(ID), any(), anyInt())).thenReturn(true);
    when(newsletterCampaignWriter.createCampaign(anyLong(), anyString(), anyLong(), anyString(), any(), anyInt())).thenThrow(new IllegalStateException("unique key"))
                                                                                                               .thenThrow(new IllegalStateException("unique key"))
                                                                                                               .thenReturn(CAMPAIGN_ID)
                                                                                                               .thenThrow(new IllegalStateException("unique key"));
    service.sendNow(ID, "click-1", "requester");
    verify(service, timeout(5000)).prepare(CAMPAIGN_ID);
    service.shutdown();

    assertEquals("newsletter.send.tryAgain",
                 assertThrows(NewsletterSendRefusedException.class, () -> service.sendNow(ID, "click-2", "requester")).getMessage());
    verify(newsletterCampaignWriter, times(6)).createCampaign(anyLong(), anyString(), anyLong(), anyString(), any(), anyInt());
  }

  @Test
  void testACampaignRefusedForAnotherReasonIsNotAskedForAgain() throws Exception {
    when(newsletterCampaignWriter.createCampaign(anyLong(), anyString(), anyLong(), anyString(), any(), anyInt())).thenThrow(new IllegalStateException("database down"));
    assertThrows(IllegalStateException.class, () -> service.sendNow(ID, "click-1", "requester"));

    // The same click, stored by another call in between
    when(newsletterCampaignStorage.isRequested(ID, "click-1")).thenReturn(false, true);
    service.sendNow(ID, "click-1", "requester");
    verify(service, never()).prepare(anyLong());
  }

  @Test
  void testEachRefusalOfASendingHasItsCodeAndStoresNothing() throws Exception {
    assertEquals("newsletter.send.invalidRequest",
                 assertThrows(IllegalArgumentException.class, () -> service.sendNow(ID, " ", "requester")).getMessage());
    String longRequestId = "x".repeat(65);
    assertThrows(IllegalArgumentException.class, () -> service.sendNow(ID, longRequestId, "requester"));

    when(newsletterService.canManage(ID, "editor")).thenReturn(false);
    assertEquals("newsletter.send.lastEditorNoLongerManages",
                 assertThrows(NewsletterSendRefusedException.class, () -> service.sendNow(ID, "click-1", "requester")).getMessage());

    when(newsletterDesignStorage.getDesign(ID)).thenReturn(null);
    assertEquals("newsletter.send.noDesign",
                 assertThrows(NewsletterSendRefusedException.class, () -> service.sendNow(ID, "click-1", "requester")).getMessage());

    when(newsletterService.getNewsletter(ID, "stranger")).thenThrow(new ObjectNotFoundException("hidden"));
    assertThrows(ObjectNotFoundException.class, () -> service.sendNow(ID, " ", "stranger"));
    verify(newsletterCampaignWriter, never()).createCampaign(anyLong(), anyString(), anyLong(), anyString(), any(), anyInt());
  }

  /** Read once as the email is frozen, and only for a list that shows them */
  @Test
  void testTheNumbersOfTheListedItemsAreStoredWithACampaignAndWrittenInATest() throws Exception {
    String slot = ActivityListNumbersUtils.toSlot("news", "7", "{0} reactions");
    // A campaign keeps the places of its recipients' links, a test has none
    String page = NewsletterEmailSlotUtils.toPageLinkSlot("Read") + NewsletterEmailSlotUtils.toUnsubscribeSlot("Unsubscribe", "{0} by email", "{0} this one");
    NewsletterCampaignItem other = new NewsletterCampaignItem(0, "news", "8", CampaignItemAccess.ALL_USERS, 0, false);
    when(newsletterCampaignComposer.compose(any(), anyString(), nullable(io.meeds.layout.model.AudienceAccess.class), any(), anyString(), any()))
         .thenReturn(new NewsletterComposition(new NewsletterEmailContent("This week", slot + page, slot), List.of(), List.of(ITEM, other), List.of(), null));
    when(newsletterPictureService.copyPictures(anyList())).thenReturn(List.of());
    when(activityListService.getItemNumbers(ITEM.toSelection())).thenReturn(new ActivityListItemNumbers(24, 8));
    ArgumentCaptor<NewsletterEmailContent> email = ArgumentCaptor.forClass(NewsletterEmailContent.class);

    service.prepare(CAMPAIGN_ID);
    verify(newsletterCampaignWriter).startCampaign(anyLong(),
                                                   anyInt(),
                                                   anyInt(),
                                                   email.capture(),
                                                   anyList(),
                                                   eq(List.of(ITEM.withNumbers(new ActivityListItemNumbers(24, 8)), other)),
                                                   anyList(),
                                                   isNull());
    assertEquals(new NewsletterEmailContent("This week", slot + page, slot), email.getValue());

    service.prepare(TEST_ID);
    verify(newsletterCampaignWriter).startSending(anyLong(), anyInt(), anyInt(), email.capture(), anyList());
    assertEquals(new NewsletterEmailContent("This week", "24 reactions", "24 reactions"), email.getValue());
    verify(activityListService, never()).getItemNumbers(other.toSelection());
  }

  /** Never skipped for what its Activity Lists list: sent as any other, its warning kept with it, and nobody told that it is not sent */
  @Test
  void testAnAutomaticScheduledCampaignIsSentWhateverItsListsListWithItsWarning() throws Exception {
    for (NewsletterContentWarning warning : NewsletterContentWarning.values()) {
      scheduled(NewsletterSendingMode.AUTOMATIC);
      composed(warning);

      service.prepare(SCHEDULED_ID);

      verify(newsletterCampaignWriter).startCampaign(eq(SCHEDULED_ID), eq(1), eq(2), any(), eq(List.of(51L)), anyList(), anyList(), eq(warning));
    }
    verify(newsletterPictureService, times(NewsletterContentWarning.values().length)).copyPictures(anyList());
    verify(newsletterCampaignWriter, never()).holdCampaign(anyLong(), anyInt(), anyInt(), any(), anyList(), anyList(), anyList(), any());
    verify(newsletterCampaignWriter, never()).skipSpent(anyLong(), anyInt(), any());
    verify(newsletterManagerNotifier, never()).notifySkipped(anyLong(), any());
  }

  /** One that waits for an approval waits with its warning: the manager who approves it is told then */
  @Test
  void testAScheduledCampaignToValidateWaitsWhateverItsListsListWithItsWarning() throws Exception {
    for (NewsletterContentWarning warning : NewsletterContentWarning.values()) {
      scheduled(NewsletterSendingMode.VALIDATION);
      composed(warning);
      when(newsletterCampaignWriter.holdCampaign(anyLong(), anyInt(), anyInt(), any(), anyList(), anyList(), anyList(), any())).thenReturn(WRITTEN);

      service.prepare(SCHEDULED_ID);

      verify(newsletterCampaignWriter).holdCampaign(eq(SCHEDULED_ID), eq(1), eq(2), any(), eq(List.of(51L)), anyList(), anyList(), eq(warning));
    }
    verify(newsletterCampaignWriter, never()).startCampaign(anyLong(), anyInt(), anyInt(), any(), anyList(), anyList(), anyList(), any());
    verify(newsletterCampaignWriter, never()).skipSpent(anyLong(), anyInt(), any());
    verify(newsletterManagerNotifier, never()).notifySkipped(anyLong(), any());
  }

  /** A manager asked for this sending and was warned as they confirmed it: the campaign keeps the warning as any other */
  @Test
  void testACampaignAskedForIsSentWithItsWarning() throws Exception {
    composed(NewsletterContentWarning.NOTHING_NEW);

    service.prepare(CAMPAIGN_ID);

    verify(newsletterCampaignWriter).startCampaign(eq(CAMPAIGN_ID), eq(1), eq(2), any(), anyList(), anyList(), anyList(), eq(NewsletterContentWarning.NOTHING_NEW));
    verify(newsletterManagerNotifier, never()).notifySkipped(anyLong(), any());
  }

  @Test
  void testAScheduledCampaignThatListsSomethingNewIsSentWithNoWarning() throws Exception {
    scheduled(NewsletterSendingMode.AUTOMATIC);

    service.prepare(SCHEDULED_ID);

    verify(newsletterCampaignWriter).startCampaign(eq(SCHEDULED_ID), eq(1), eq(2), any(), eq(List.of(51L)), eq(List.of(ITEM)), eq(List.of(READER)), isNull());
    verify(newsletterCampaignWriter, never()).holdCampaign(anyLong(), anyInt(), anyInt(), any(), anyList(), anyList(), anyList(), any());
    verify(newsletterManagerNotifier, never()).notifySkipped(anyLong(), any());
  }

  /** Nothing leaves before a manager approves it, and the numbers its email shows are those of its sending: none is read yet */
  @Test
  void testAScheduledCampaignToValidateIsFrozenToWaitWithNoNumber() throws Exception {
    scheduled(NewsletterSendingMode.VALIDATION);
    String slot = ActivityListNumbersUtils.toSlot("news", "7", "{0} reactions");
    when(newsletterCampaignComposer.compose(any(), anyString(), nullable(io.meeds.layout.model.AudienceAccess.class), any(), anyString(), any()))
         .thenReturn(new NewsletterComposition(new NewsletterEmailContent("This week", slot, slot), List.of(), List.of(ITEM), List.of(LINK), null));
    when(newsletterPictureService.copyPictures(anyList())).thenReturn(List.of());
    when(newsletterCampaignWriter.holdCampaign(anyLong(), anyInt(), anyInt(), any(), anyList(), anyList(), anyList(), any())).thenReturn(WRITTEN);

    service.prepare(SCHEDULED_ID);

    verify(newsletterCampaignWriter).holdCampaign(eq(SCHEDULED_ID), eq(1), eq(2), any(), eq(List.of()), eq(List.of(ITEM)), eq(List.of(READER)), isNull());
    verify(newsletterCampaignWriter, never()).startCampaign(anyLong(), anyInt(), anyInt(), any(), anyList(), anyList(), anyList(), any());
    verify(activityListService, never()).getItemNumbers(any());
    verify(newsletterMailSender, never()).send(any());
  }

  /** A campaign that waits but can't be frozen is composed again, as one that is sent */
  @Test
  void testAScheduledCampaignToValidateWhoseDesignWasSavedMeanwhileIsComposedAgainAndItsCopiesDeleted() throws Exception {
    scheduled(NewsletterSendingMode.VALIDATION);
    when(newsletterCampaignWriter.holdCampaign(anyLong(), anyInt(), anyInt(), any(), anyList(), anyList(), anyList(), any())).thenReturn(NewsletterCampaignWrite.REFUSED, WRITTEN);

    service.prepare(SCHEDULED_ID);

    verify(newsletterCampaignWriter, times(2)).holdCampaign(eq(SCHEDULED_ID), anyInt(), eq(2), any(), anyList(), anyList(), anyList(), any());
    verify(newsletterPictureService, times(1)).deleteCopies(List.of(51L));
  }

  /**
   * A campaign a manager's approval gave back to its preparation is composed
   * again: once its new email is frozen, the pictures of the one it replaces
   * are deleted, and those of the new one are kept
   */
  @Test
  void testACampaignComposedAgainLosesThePicturesOfItsEarlierEmailOnceTheNewOneIsFrozen() throws Exception {
    scheduled(NewsletterSendingMode.VALIDATION);
    when(newsletterCampaignWriter.holdCampaign(anyLong(), anyInt(), anyInt(), any(), anyList(), anyList(), anyList(), any()))
                                                                                                                         .thenReturn(NewsletterCampaignWrite.of(List.of(41L, 42L)));

    service.prepare(SCHEDULED_ID);

    InOrder order = inOrder(newsletterCampaignWriter, newsletterPictureService);
    order.verify(newsletterCampaignWriter).holdCampaign(eq(SCHEDULED_ID), eq(1), eq(2), any(), eq(List.of(51L)), anyList(), anyList(), any());
    order.verify(newsletterPictureService).deleteCopies(List.of(41L, 42L));
    verify(newsletterPictureService, never()).deleteCopies(List.of(51L));
  }

  /**
   * A campaign given back to its preparation that can't be composed ends
   * with the pictures of its earlier email, deleted once its end is written,
   * by its own preparation as by the schedule job; an end another node wrote
   * deletes nothing here
   */
  @Test
  void testACampaignWhoseNewPreparationIsSpentLosesThePicturesOfItsEarlierEmail() throws Exception {
    scheduled(NewsletterSendingMode.VALIDATION);
    when(newsletterCampaignComposer.compose(any(), anyString(), any(), any(), anyString(), any())).thenThrow(new IllegalStateException("page gone"));
    when(newsletterCampaignWriter.skipSpent(eq(SCHEDULED_ID), eq(3), any())).thenReturn(NewsletterCampaignWrite.of(List.of(41L, 42L)));

    service.prepare(SCHEDULED_ID);

    InOrder order = inOrder(newsletterCampaignWriter, newsletterPictureService, newsletterManagerNotifier);
    order.verify(newsletterCampaignWriter).skipSpent(eq(SCHEDULED_ID), eq(3), any());
    order.verify(newsletterPictureService).deleteCopies(List.of(41L, 42L));
    order.verify(newsletterManagerNotifier).notifySkipped(ID, RUN);

    doNothing().when(service).restartTransaction();
    when(newsletterCampaignStorage.getSpent(eq(CampaignKind.CAMPAIGN), eq(3), any(), eq(100))).thenReturn(List.of(93L, 94L));
    when(newsletterCampaignWriter.skipSpent(eq(93L), eq(3), any())).thenReturn(NewsletterCampaignWrite.of(List.of(43L)));
    when(newsletterCampaignWriter.skipSpent(eq(94L), eq(3), any())).thenReturn(NewsletterCampaignWrite.REFUSED);

    service.runScheduled();

    verify(newsletterPictureService).deleteCopies(List.of(43L));
    verify(newsletterPictureService, times(2)).deleteCopies(anyList());
  }

  /** Its managers wait for it; a campaign a manager asked for tells nobody, nor does one another node ended */
  @Test
  void testTheManagersOfAScheduledCampaignThatCantBePreparedAreTold() throws Exception {
    scheduled(NewsletterSendingMode.AUTOMATIC);
    when(newsletterCampaignComposer.compose(any(), anyString(), any(), any(), anyString(), any())).thenThrow(new IllegalStateException("page gone"));
    when(newsletterCampaignWriter.skipSpent(eq(SCHEDULED_ID), eq(3), any())).thenReturn(WRITTEN);
    when(newsletterCampaignWriter.skipSpent(eq(CAMPAIGN_ID), eq(3), any())).thenReturn(WRITTEN);

    service.prepare(SCHEDULED_ID);
    service.prepare(CAMPAIGN_ID);

    verify(newsletterManagerNotifier, times(1)).notifySkipped(ID, RUN);

    when(newsletterCampaignWriter.claim(eq(SCHEDULED_ID), eq(3), any())).thenReturn(1, 2, 3, 0);
    when(newsletterCampaignWriter.skipSpent(eq(SCHEDULED_ID), eq(3), any())).thenReturn(NewsletterCampaignWrite.REFUSED);
    service.prepare(SCHEDULED_ID);
    verify(newsletterManagerNotifier, times(1)).notifySkipped(anyLong(), any());
  }

  /**
   * Read as the campaign the manager asks for would read them: as who answers
   * for its content, for the audience as last saved, today in the lists'
   * zone
   */
  @Test
  void testTheWarningOfASendingAskedForReadsTheListsAsItsCampaignWouldToday() throws Exception {
    List<NewsletterAudience> audience = List.of(new NewsletterAudience(NewsletterAudienceKind.SPACE, "5"));
    io.meeds.layout.model.AudienceAccess access = io.meeds.layout.model.AudienceAccess.editor("saved");
    lenient().when(newsletterStorage.getAudience(ID)).thenReturn(audience);
    lenient().when(newsletterRecipientsService.getCampaignAccess(audience, "editor")).thenReturn(access);
    ArgumentCaptor<LocalDate> day = ArgumentCaptor.forClass(LocalDate.class);
    lenient().when(newsletterCampaignComposer.getContentWarning(eq(PageKey.parse("portal::newsletters::nl3_abc")), eq(access), eq("editor"), day.capture()))
             .thenReturn(NewsletterContentWarning.NO_SELECTION);
    LocalDate before = LocalDate.now(ZONE);

    assertEquals(NewsletterContentWarning.NO_SELECTION, service.getContentWarning(ID, "requester"));

    assertTrue(day.getValue().equals(before) || day.getValue().equals(LocalDate.now(ZONE)), day.getValue().toString());
    // The requester's own campaign: read as whoever answers for the content of a sending they ask for
    verify(newsletterRecipientsService).getCampaignEditor(NEWSLETTER, 7);
    verify(newsletterStorage, never()).getCampaignAudience(anyLong());
  }

  /** The confirmation tells the recipients all the same: a reading that fails, with an exception or an Error, is logged and warns of nothing */
  @Test
  void testAWarningThatCantBeReadForASendingAskedForWarnsOfNothing() throws Exception {
    when(newsletterCampaignComposer.getContentWarning(any(), any(), anyString(), any())).thenThrow(new IllegalStateException("its page can't be read"))
                                                                                         .thenThrow(new LinkageError("a class of a renderer is missing"));

    assertNull(service.getContentWarning(ID, "requester"));
    assertNull(service.getContentWarning(ID, "requester"));
    verify(newsletterCampaignComposer, times(2)).getContentWarning(any(), any(), anyString(), any());
  }

  @Test
  void testTheWarningOfASendingIsReadForAManagerOnly() throws Exception {
    when(newsletterService.getNewsletter(ID, "stranger")).thenThrow(new ObjectNotFoundException("hidden"));

    assertThrows(ObjectNotFoundException.class, () -> service.getContentWarning(ID, "stranger"));
    verify(newsletterCampaignComposer, never()).getContentWarning(any(), any(), anyString(), any());
  }

  /**
   * Read as its preparation reads them: as who answers for the content of an
   * occurrence's campaign, for the audience as last saved, on the occurrence's
   * day in the lists' zone. Told the day before, an occurrence just after
   * midnight reads the period its own day holds.
   */
  @Test
  void testTheWarningOfAnOccurrenceReadsTheListsAsItsCampaignWouldOnItsDay() {
    Instant afterMidnight = java.time.ZonedDateTime.of(2026, 12, 28, 0, 30, 0, 0, ZONE).toInstant();
    List<NewsletterAudience> audience = List.of(new NewsletterAudience(NewsletterAudienceKind.SPACE, "5"));
    io.meeds.layout.model.AudienceAccess access = io.meeds.layout.model.AudienceAccess.editor("saved");
    // The campaign of an occurrence is asked for by nobody: its newsletter's creator stands for its requester
    lenient().when(newsletterRecipientsService.getCampaignEditor(NEWSLETTER, 1)).thenReturn("editor");
    lenient().when(newsletterStorage.getAudience(ID)).thenReturn(audience);
    lenient().when(newsletterRecipientsService.getCampaignAccess(audience, "editor")).thenReturn(access);
    lenient().when(newsletterCampaignComposer.getContentWarning(PageKey.parse("portal::newsletters::nl3_abc"), access, "editor", LocalDate.of(2026, 12, 28)))
             .thenReturn(NewsletterContentWarning.NOTHING_NEW);

    assertEquals(NewsletterContentWarning.NOTHING_NEW, service.getScheduledContentWarning(ID, afterMidnight));
    verify(newsletterStorage, never()).getCampaignAudience(anyLong());
  }

  /** Its campaign is not sent, or it has none to compose: there is nothing to read, and nothing is */
  @Test
  void testAnOccurrenceWhoseCampaignCantBeSentWarnsOfNothing() {
    lenient().when(newsletterCampaignComposer.getContentWarning(any(), any(), anyString(), any())).thenReturn(NewsletterContentWarning.NOTHING_NEW);
    lenient().when(newsletterRecipientsService.getCampaignEditor(NEWSLETTER, 1)).thenReturn("editor");

    when(newsletterDesignStorage.getDesign(ID)).thenReturn(new NewsletterDesign(ID, " ", 1, 1, 2, 0, null, null, 0));
    assertNull(service.getScheduledContentWarning(ID, RUN));
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(null);
    assertNull(service.getScheduledContentWarning(ID, RUN));

    when(newsletterDesignStorage.getDesign(ID)).thenReturn(new NewsletterDesign(ID, "nl3_abc", 1, 1, 2, 0, null, null, 0));
    Newsletter deleted = new Newsletter(ID, "Weekly", "This week", "weekly", NewsletterAudienceType.ALL_USERS, 1, 0, 5, NEWSLETTER.status(), true, Instant.EPOCH,
                                        Instant.EPOCH, null);
    when(newsletterStorage.getNewsletter(ID)).thenReturn(deleted);
    // Someone who manages it still answers for its content: it is not read because it is deleted
    lenient().when(newsletterRecipientsService.getCampaignEditor(deleted, 1)).thenReturn("editor");
    assertNull(service.getScheduledContentWarning(ID, RUN));
    when(newsletterStorage.getNewsletter(ID)).thenReturn(null);
    assertNull(service.getScheduledContentWarning(ID, RUN));

    // Who answers for its content no longer manages it
    when(newsletterStorage.getNewsletter(ID)).thenReturn(NEWSLETTER);
    when(newsletterService.canManage(ID, "editor")).thenReturn(false);
    assertNull(service.getScheduledContentWarning(ID, RUN));

    verify(newsletterCampaignComposer, never()).getContentWarning(any(), any(), anyString(), any());
  }

  @Test
  void testTheScheduleJobTellsTheManagersOfAScheduledCampaignItEnds() {
    doNothing().when(service).restartTransaction();
    when(newsletterCampaignStorage.getPreparation(SCHEDULED_ID)).thenReturn(new NewsletterPreparation(SCHEDULED_ID, ID, CampaignKind.CAMPAIGN, 7, "secret", RUN,
                                                                                                    NewsletterSendingMode.AUTOMATIC));
    when(newsletterCampaignStorage.getSpent(eq(CampaignKind.CAMPAIGN), eq(3), any(), eq(100))).thenReturn(List.of(SCHEDULED_ID, CAMPAIGN_ID, 92L));
    when(newsletterCampaignWriter.skipSpent(eq(SCHEDULED_ID), eq(3), any())).thenReturn(WRITTEN);
    when(newsletterCampaignWriter.skipSpent(eq(CAMPAIGN_ID), eq(3), any())).thenReturn(WRITTEN);
    // Ended by its own preparation in between
    when(newsletterCampaignWriter.skipSpent(eq(92L), eq(3), any())).thenReturn(NewsletterCampaignWrite.REFUSED);

    service.runScheduled();

    verify(newsletterManagerNotifier, times(1)).notifySkipped(ID, RUN);
    verify(newsletterCampaignStorage, never()).getPreparation(92L);
  }

  /** Their records are deleted in a transaction, their files once it is committed */
  @Test
  void testTheScheduleJobDeletesThePicturesOfTheCancelledCampaigns() {
    doNothing().when(service).restartTransaction();
    when(newsletterCampaignStorage.getCancelledWithPictures(100)).thenReturn(List.of(95L));
    when(newsletterCampaignWriter.deleteFiles(95)).thenReturn(List.of(51L, 52L));

    service.runScheduled();

    verify(newsletterPictureService).deleteCopies(List.of(51L, 52L));
  }

  private void scheduled(NewsletterSendingMode mode) {
    lenient().when(newsletterCampaignStorage.getPreparation(SCHEDULED_ID)).thenReturn(new NewsletterPreparation(SCHEDULED_ID, ID, CampaignKind.CAMPAIGN, 7, "secret", RUN, mode));
    lenient().when(newsletterCampaignWriter.claim(eq(SCHEDULED_ID), eq(3), any())).thenReturn(1, 2, 3, 0);
    lenient().when(newsletterPictureService.getPath(SCHEDULED_ID, "secret", 51)).thenReturn("/content/rest/newsletters/p/scheduled-token");
  }

  private void composed(NewsletterContentWarning warning) throws Exception {
    when(newsletterCampaignComposer.compose(any(), anyString(), nullable(io.meeds.layout.model.AudienceAccess.class), any(), anyString(), any()))
         .thenReturn(new NewsletterComposition(new NewsletterEmailContent("This week", "<img src=\"ref-1\">", "text"),
                                               List.of(new EmailPicture("ref-1", "image/png", null)),
                                               List.of(),
                                               List.of(),
                                               warning));
  }

  private void assertRefused(String code, List<String> addresses) {
    assertEquals(code,
                 assertThrows(IllegalArgumentException.class, () -> service.sendTest(ID, "click-1", addresses, "requester")).getMessage());
  }

  private static NewsletterAddressedEmail to(String address) {
    return org.mockito.ArgumentMatchers.argThat(email -> email != null && address.equals(email.address()));
  }

}
