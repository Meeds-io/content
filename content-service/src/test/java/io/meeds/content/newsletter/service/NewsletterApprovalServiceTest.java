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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.exception.ObjectNotFoundException;

import io.meeds.content.activitylist.model.ActivityListItemNumbers;
import io.meeds.content.activitylist.service.ActivityListService;
import io.meeds.content.newsletter.constant.CampaignItemAccess;
import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.ContentLinkReaderKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterContentWarning;
import io.meeds.content.newsletter.constant.NewsletterSendingMode;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterApprovalReading;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterCampaignItem;
import io.meeds.content.newsletter.model.NewsletterCampaignWrite;
import io.meeds.content.newsletter.model.NewsletterContentLinkReader;
import io.meeds.content.newsletter.model.NewsletterPreparation;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;

/**
 * What a manager's approval or cancellation of a campaign that waits does,
 * its writes being the writer's, tested on the database apart: who may decide
 * of it, what is read again before it is sent, which write follows each
 * reading, and what comes only once that write is made.
 */
@ExtendWith(MockitoExtension.class)
class NewsletterApprovalServiceTest {

  private static final long                        NEWSLETTER_ID = 3;

  private static final long                        CAMPAIGN_ID   = 91;

  private static final Instant                     RUN           = Instant.parse("2026-12-25T17:00:00Z");

  /** A day ahead of the server's most of the time */
  private static final ZoneId                      ZONE          = ZoneId.of("Pacific/Kiritimati");

  private static final NewsletterCampaignItem      NUMBERED      = new NewsletterCampaignItem(7,
                                                                                              "news",
                                                                                              "7",
                                                                                              CampaignItemAccess.ALL_USERS,
                                                                                              0,
                                                                                              false,
                                                                                              new ActivityListItemNumbers(24, 8),
                                                                                              false);

  private static final NewsletterContentLinkReader CLOSED        = new NewsletterContentLinkReader("notes", "9", ContentLinkReaderKind.GROUP, "/spaces/a");

  private static final NewsletterApprovalReading   UNCHANGED     = new NewsletterApprovalReading(false, List.of(NUMBERED), List.of(CLOSED));

  private static final List<NewsletterAudience>    AUDIENCE      = List.of(new NewsletterAudience(NewsletterAudienceKind.SPACE, "4"));

  @Mock
  private NewsletterService                        newsletterService;

  @Mock
  private NewsletterRecipientsService              newsletterRecipientsService;

  @Mock
  private NewsletterRecipientReader                newsletterRecipientReader;

  @Mock
  private NewsletterStorage                        newsletterStorage;

  @Mock
  private NewsletterCampaignStorage                newsletterCampaignStorage;

  @Mock
  private NewsletterCampaignWriter                 newsletterCampaignWriter;

  @Mock
  private NewsletterCampaignService                newsletterCampaignService;

  @Mock
  private NewsletterDeliveryChecker                newsletterDeliveryChecker;

  @Mock
  private NewsletterManagerNotifier                newsletterManagerNotifier;

  @Mock
  private NewsletterPictureService                 newsletterPictureService;

  @Mock
  private ActivityListService                      activityListService;

  @InjectMocks
  private NewsletterApprovalService                service;

  private LocalDate                                today;

  @BeforeEach
  void setUp() {
    today = LocalDate.now(ZONE);
    lenient().when(activityListService.getZone()).thenReturn(ZONE);
    lenient().when(newsletterStorage.getNewsletter(NEWSLETTER_ID)).thenReturn(newsletter(false));
    lenient().when(newsletterService.canManage(NEWSLETTER_ID, "manager")).thenReturn(true);
    lenient().when(newsletterService.canManage(NEWSLETTER_ID, "editor")).thenReturn(true);
    lenient().when(newsletterCampaignStorage.getPreparation(CAMPAIGN_ID))
             .thenReturn(new NewsletterPreparation(CAMPAIGN_ID, NEWSLETTER_ID, CampaignKind.CAMPAIGN, 5, "secret", RUN, NewsletterSendingMode.VALIDATION));
    lenient().when(newsletterRecipientsService.getCampaignEditor(newsletter(false), 5)).thenReturn("editor");
    lenient().when(newsletterDeliveryChecker.readApproval(CAMPAIGN_ID, "editor")).thenReturn(UNCHANGED);
    // A write no test names is refused, as one that finds the campaign moved meanwhile
    lenient().when(newsletterCampaignWriter.cancel(anyLong())).thenReturn(NewsletterCampaignWrite.REFUSED);
    lenient().when(newsletterCampaignWriter.skipWaiting(anyLong())).thenReturn(NewsletterCampaignWrite.REFUSED);
    waiting(today.minusDays(3), 2);
  }

  /** Approved on another day than its own, it is sent on the day of its approval, at the first free place of that day */
  @Test
  void testACampaignApprovedLaterIsSentOnTheDayOfItsApprovalWithWhatWasReadAgain() throws Exception {
    when(newsletterCampaignStorage.getNextSuffix(NEWSLETTER_ID, today)).thenReturn(4);
    approvedAt(today, 4);

    service.approve(CAMPAIGN_ID, "manager");

    verify(newsletterCampaignStorage).getNextSuffix(NEWSLETTER_ID, today);
    InOrder order = inOrder(newsletterDeliveryChecker, newsletterCampaignWriter);
    order.verify(newsletterDeliveryChecker).readApproval(CAMPAIGN_ID, "editor");
    order.verify(newsletterCampaignWriter).approve(CAMPAIGN_ID, today, 4, List.of(NUMBERED), List.of(CLOSED));
    verify(newsletterCampaignWriter, never()).prepareAgain(anyLong());
    verify(newsletterCampaignWriter, never()).skipWaiting(anyLong());
    verifyNoInteractions(newsletterManagerNotifier, newsletterPictureService, newsletterCampaignService);
  }

  /** Approved on its own day, it keeps its date and its place: none is asked for */
  @Test
  void testACampaignApprovedOnItsOwnDayKeepsItsPlace() throws Exception {
    waiting(today, 2);
    lenient().when(newsletterCampaignStorage.getNextSuffix(NEWSLETTER_ID, today)).thenReturn(4);
    approvedAt(today, 2);

    service.approve(CAMPAIGN_ID, "manager");

    verify(newsletterCampaignWriter).approve(CAMPAIGN_ID, today, 2, List.of(NUMBERED), List.of(CLOSED));
    verify(newsletterCampaignWriter, times(1)).approve(anyLong(), any(), anyInt(), anyList(), anyList());
    verify(newsletterCampaignStorage, never()).getNextSuffix(anyLong(), any());
  }

  /** The write found it moved since it was read as waiting: approved or cancelled by another manager meanwhile */
  @Test
  void testAnApprovalThatFindsTheCampaignMovedMeanwhileIsRefused() {
    when(newsletterCampaignStorage.getNextSuffix(NEWSLETTER_ID, today)).thenReturn(1);
    when(newsletterCampaignWriter.approve(eq(CAMPAIGN_ID), any(), anyInt(), anyList(), anyList())).thenReturn(false);

    assertRefused("newsletter.campaign.notWaiting", () -> service.approve(CAMPAIGN_ID, "manager"));

    verify(newsletterCampaignWriter).approve(eq(CAMPAIGN_ID), any(), anyInt(), anyList(), anyList());
  }

  /** The place read was taken before the write: the database refused it, and the next place is asked for */
  @Test
  void testAnApprovalWhosePlaceWasTakenInBetweenIsMadeAgainAtTheNextOne() throws Exception {
    when(newsletterCampaignStorage.getNextSuffix(NEWSLETTER_ID, today)).thenReturn(4, 5);
    when(newsletterCampaignWriter.approve(CAMPAIGN_ID, today, 4, List.of(NUMBERED), List.of(CLOSED))).thenThrow(new IllegalStateException("place taken"));
    when(newsletterCampaignStorage.isSuffixTaken(NEWSLETTER_ID, today, 4)).thenReturn(true);
    when(newsletterCampaignWriter.approve(CAMPAIGN_ID, today, 5, List.of(NUMBERED), List.of(CLOSED))).thenReturn(true);

    service.approve(CAMPAIGN_ID, "manager");

    verify(newsletterCampaignWriter).approve(CAMPAIGN_ID, today, 5, List.of(NUMBERED), List.of(CLOSED));
  }

  /** Three places taken in a row: the manager is asked to try again, and the campaign waits on */
  @Test
  void testAnApprovalWhosePlaceIsTakenThreeTimesAsksToTryAgain() {
    when(newsletterCampaignStorage.getNextSuffix(NEWSLETTER_ID, today)).thenReturn(4, 5, 6, 7);
    when(newsletterCampaignWriter.approve(eq(CAMPAIGN_ID), any(), anyInt(), anyList(), anyList())).thenThrow(new IllegalStateException("place taken"));
    when(newsletterCampaignStorage.isSuffixTaken(eq(NEWSLETTER_ID), eq(today), anyInt())).thenReturn(true);

    assertRefused("newsletter.send.tryAgain", () -> service.approve(CAMPAIGN_ID, "manager"));

    verify(newsletterCampaignWriter, times(NewsletterApprovalService.MAX_SUFFIX_ATTEMPTS)).approve(eq(CAMPAIGN_ID), any(), anyInt(), anyList(), anyList());
    verify(newsletterCampaignWriter).approve(CAMPAIGN_ID, today, 6, List.of(NUMBERED), List.of(CLOSED));
    verify(newsletterCampaignWriter, never()).approve(CAMPAIGN_ID, today, 7, List.of(NUMBERED), List.of(CLOSED));
  }

  /** A write that fails for another reason than its place is the request's failure: it is not made again */
  @Test
  void testAnApprovalThatFailsWhileItsPlaceIsFreeFails() {
    IllegalStateException failure = new IllegalStateException("the database is away");
    when(newsletterCampaignStorage.getNextSuffix(NEWSLETTER_ID, today)).thenReturn(4);
    when(newsletterCampaignWriter.approve(eq(CAMPAIGN_ID), any(), anyInt(), anyList(), anyList())).thenThrow(failure);
    when(newsletterCampaignStorage.isSuffixTaken(NEWSLETTER_ID, today, 4)).thenReturn(false);

    assertSame(failure, assertThrows(IllegalStateException.class, () -> service.approve(CAMPAIGN_ID, "manager")));

    verify(newsletterCampaignWriter, times(1)).approve(eq(CAMPAIGN_ID), any(), anyInt(), anyList(), anyList());

    // On its own day it asks for no place: none can have been taken
    waiting(today, 2);
    assertSame(failure, assertThrows(IllegalStateException.class, () -> service.approve(CAMPAIGN_ID, "manager")));
    verify(newsletterCampaignStorage, never()).isSuffixTaken(NEWSLETTER_ID, today, 2);
  }

  /**
   * A content it lists changed: it is given back to its preparation, handed
   * to this node's threads and its managers told, each once that write is
   * made, and the approver is answered why it is not sent
   */
  @Test
  void testACampaignWhoseContentChangedIsPreparedAgainAndItsManagersTold() {
    when(newsletterDeliveryChecker.readApproval(CAMPAIGN_ID, "editor")).thenReturn(NewsletterApprovalReading.CONTENT_CHANGED);
    when(newsletterCampaignWriter.prepareAgain(CAMPAIGN_ID)).thenReturn(true);

    assertRefused("newsletter.contentChanged", () -> service.approve(CAMPAIGN_ID, "manager"));

    InOrder order = inOrder(newsletterCampaignWriter, newsletterCampaignService, newsletterManagerNotifier);
    order.verify(newsletterCampaignWriter).prepareAgain(CAMPAIGN_ID);
    order.verify(newsletterCampaignService).queue(CAMPAIGN_ID);
    order.verify(newsletterManagerNotifier).notifyChanged(NEWSLETTER_ID, RUN);
    verify(newsletterCampaignWriter, never()).approve(anyLong(), any(), anyInt(), anyList(), anyList());
    verify(newsletterManagerNotifier, never()).notifySkipped(anyLong(), any());
  }

  /** Moved meanwhile, it is neither handed to a preparation nor told of */
  @Test
  void testAChangedCampaignMovedMeanwhileIsNeitherPreparedNorToldOf() {
    when(newsletterDeliveryChecker.readApproval(CAMPAIGN_ID, "editor")).thenReturn(NewsletterApprovalReading.CONTENT_CHANGED);
    when(newsletterCampaignWriter.prepareAgain(CAMPAIGN_ID)).thenReturn(false);

    assertRefused("newsletter.campaign.notWaiting", () -> service.approve(CAMPAIGN_ID, "manager"));

    verifyNoInteractions(newsletterCampaignService, newsletterManagerNotifier);
  }

  /**
   * The write is made: a hand-over or a notification that fails changes
   * neither what the approver is answered nor the other of the two
   */
  @Test
  void testAHandOverOrANotificationThatFailsKeepsTheAnswerOfAChangedCampaign() {
    when(newsletterDeliveryChecker.readApproval(CAMPAIGN_ID, "editor")).thenReturn(NewsletterApprovalReading.CONTENT_CHANGED);
    when(newsletterCampaignWriter.prepareAgain(CAMPAIGN_ID)).thenReturn(true);
    doThrow(new IllegalStateException("the node is stopping")).when(newsletterCampaignService).queue(CAMPAIGN_ID);
    doThrow(new IllegalStateException("no notification")).when(newsletterManagerNotifier).notifyChanged(NEWSLETTER_ID, RUN);

    assertRefused("newsletter.contentChanged", () -> service.approve(CAMPAIGN_ID, "manager"));

    verify(newsletterCampaignService).queue(CAMPAIGN_ID);
    verify(newsletterManagerNotifier).notifyChanged(NEWSLETTER_ID, RUN);
  }

  /**
   * Who answers for its content no longer manages the newsletter: nothing of
   * it is read again as them, it ends unsent, its pictures are deleted and
   * its managers told once that end is written
   */
  @Test
  void testACampaignWhoseEditorNoLongerManagesEndsUnsentAndItsManagersAreTold() {
    when(newsletterService.canManage(NEWSLETTER_ID, "editor")).thenReturn(false);
    when(newsletterCampaignWriter.skipWaiting(CAMPAIGN_ID)).thenReturn(NewsletterCampaignWrite.of(List.of(51L, 52L)));

    assertRefused("newsletter.campaign.lastEditorNoLongerManages", () -> service.approve(CAMPAIGN_ID, "manager"));

    InOrder order = inOrder(newsletterCampaignWriter, newsletterPictureService, newsletterManagerNotifier);
    order.verify(newsletterCampaignWriter).skipWaiting(CAMPAIGN_ID);
    order.verify(newsletterPictureService).deleteCopies(List.of(51L, 52L));
    order.verify(newsletterManagerNotifier).notifySkipped(NEWSLETTER_ID, RUN);
    verifyNoInteractions(newsletterDeliveryChecker, newsletterCampaignService);
    verify(newsletterCampaignWriter, never()).approve(anyLong(), any(), anyInt(), anyList(), anyList());
    verify(newsletterCampaignWriter, never()).prepareAgain(anyLong());
    verify(newsletterManagerNotifier, never()).notifyChanged(anyLong(), any());
  }

  /** Moved meanwhile, nothing of it is deleted and nobody is told; told or not, the approver is answered the same */
  @Test
  void testAnUnmanagedCampaignMovedMeanwhileKeepsItsPicturesAndANotificationThatFailsKeepsTheAnswer() {
    when(newsletterService.canManage(NEWSLETTER_ID, "editor")).thenReturn(false);

    assertRefused("newsletter.campaign.notWaiting", () -> service.approve(CAMPAIGN_ID, "manager"));
    verifyNoInteractions(newsletterPictureService, newsletterManagerNotifier);

    when(newsletterCampaignWriter.skipWaiting(CAMPAIGN_ID)).thenReturn(NewsletterCampaignWrite.of(List.of()));
    doThrow(new IllegalStateException("no notification")).when(newsletterManagerNotifier).notifySkipped(NEWSLETTER_ID, RUN);
    assertRefused("newsletter.campaign.lastEditorNoLongerManages", () -> service.approve(CAMPAIGN_ID, "manager"));
  }

  /** Cancelled, its pictures are deleted once the cancellation is written, and nobody is told */
  @Test
  void testACancelledCampaignLosesItsPicturesOnceItIsCancelled() throws Exception {
    when(newsletterCampaignWriter.cancel(CAMPAIGN_ID)).thenReturn(NewsletterCampaignWrite.of(List.of(51L)));

    service.cancel(CAMPAIGN_ID, "manager");

    InOrder order = inOrder(newsletterCampaignWriter, newsletterPictureService);
    order.verify(newsletterCampaignWriter).cancel(CAMPAIGN_ID);
    order.verify(newsletterPictureService).deleteCopies(List.of(51L));
    verifyNoInteractions(newsletterManagerNotifier, newsletterDeliveryChecker, newsletterCampaignService);
  }

  /** The write found it moved since it was read as waiting: nothing of it is deleted */
  @Test
  void testACancellationThatFindsTheCampaignMovedMeanwhileIsRefused() {
    assertRefused("newsletter.campaign.notWaiting", () -> service.cancel(CAMPAIGN_ID, "manager"));

    verify(newsletterCampaignWriter).cancel(CAMPAIGN_ID);
    verifyNoInteractions(newsletterPictureService);
  }

  /** Only a campaign that waits is approved, cancelled or counted: any other is read as it is, and nothing is written */
  @Test
  void testACampaignThatNoLongerWaitsIsNeitherApprovedNorCancelledNorCounted() {
    for (CampaignStatus status : List.of(CampaignStatus.PREPARING, CampaignStatus.SENDING, CampaignStatus.SENT, CampaignStatus.CANCELLED, CampaignStatus.SKIPPED)) {
      when(newsletterStorage.getCampaign(CAMPAIGN_ID)).thenReturn(campaign(CampaignKind.CAMPAIGN, status, today, 1));

      assertRefused("newsletter.campaign.notWaiting", () -> service.approve(CAMPAIGN_ID, "manager"));
      assertRefused("newsletter.campaign.notWaiting", () -> service.cancel(CAMPAIGN_ID, "manager"));
      assertRefused("newsletter.campaign.notWaiting", () -> service.countRecipients(CAMPAIGN_ID, "manager"));
      assertRefused("newsletter.campaign.notWaiting", () -> service.getContentWarning(CAMPAIGN_ID, "manager"));
      assertRefused("newsletter.campaign.notWaiting", () -> service.isPublic(CAMPAIGN_ID, "manager"));
    }
    verifyNoInteractions(newsletterCampaignWriter, newsletterDeliveryChecker, newsletterRecipientReader, newsletterPictureService);
  }

  /**
   * A campaign is none to who does not manage its newsletter, and a test, an
   * unknown id and a deleted newsletter's campaign are none to anyone: the
   * answer never tells which, and nothing is read of it nor written
   */
  @Test
  void testACampaignIsNotFoundByWhoDoesNotManageItsNewsletter() {
    assertNotFound("stranger");

    when(newsletterStorage.getCampaign(CAMPAIGN_ID)).thenReturn(campaign(CampaignKind.TEST, CampaignStatus.WAITING, null, 1));
    assertNotFound("manager");

    when(newsletterStorage.getCampaign(CAMPAIGN_ID)).thenReturn(null);
    assertNotFound("manager");

    waiting(today, 1);
    when(newsletterStorage.getNewsletter(NEWSLETTER_ID)).thenReturn(newsletter(true));
    assertNotFound("manager");

    when(newsletterStorage.getNewsletter(NEWSLETTER_ID)).thenReturn(null);
    assertNotFound("manager");

    verifyNoInteractions(newsletterCampaignWriter, newsletterDeliveryChecker, newsletterRecipientReader, newsletterPictureService, newsletterManagerNotifier);
  }

  /** The recipients its approval reaches are those of the audience it was prepared for, up to the last address it was stored with */
  @Test
  void testTheRecipientsOfAWaitingCampaignAreCountedOnTheAudienceItWasPreparedFor() throws Exception {
    when(newsletterStorage.getCampaignAudience(CAMPAIGN_ID)).thenReturn(AUDIENCE);
    when(newsletterCampaignStorage.getLastEmailId(CAMPAIGN_ID)).thenReturn(44L);
    // Counted on another audience, the newsletter's of now, or past the campaign's last address, they would be more
    lenient().when(newsletterStorage.getAudience(NEWSLETTER_ID)).thenReturn(List.of(new NewsletterAudience(NewsletterAudienceKind.ALL_USERS, null)));
    lenient().when(newsletterRecipientReader.count(eq(NEWSLETTER_ID), anyList(), anyLong())).thenReturn(99L);
    when(newsletterRecipientReader.count(NEWSLETTER_ID, AUDIENCE, 44L)).thenReturn(12L);

    assertEquals(12L, service.countRecipients(CAMPAIGN_ID, "manager"));

    verify(newsletterRecipientReader, never()).count(anyLong(), anyList());
    verify(newsletterStorage, never()).getAudience(anyLong());
  }

  /** Whether it is published rather than sent is said of the audience it was prepared for, never of its newsletter's of now */
  @Test
  void testAWaitingCampaignIsPublicWhenTheAudienceItWasPreparedForIs() throws Exception {
    when(newsletterStorage.getCampaignAudience(CAMPAIGN_ID)).thenReturn(AUDIENCE, List.of(new NewsletterAudience(NewsletterAudienceKind.PUBLIC, null)));

    assertFalse(service.isPublic(CAMPAIGN_ID, "manager"));
    assertTrue(service.isPublic(CAMPAIGN_ID, "manager"));
    verify(newsletterStorage, never()).getAudience(anyLong());
  }

  /** What its approver is warned of is what its preparation found, read as stored: nothing is read again of its page */
  @Test
  void testTheWarningOfAWaitingCampaignIsTheOneItsPreparationStored() throws Exception {
    when(newsletterCampaignStorage.getContentWarning(CAMPAIGN_ID)).thenReturn(NewsletterContentWarning.NO_SELECTION, (NewsletterContentWarning) null);

    assertEquals(NewsletterContentWarning.NO_SELECTION, service.getContentWarning(CAMPAIGN_ID, "manager"));
    assertNull(service.getContentWarning(CAMPAIGN_ID, "manager"));

    verifyNoInteractions(newsletterDeliveryChecker, newsletterCampaignWriter);
  }

  private void assertNotFound(String username) {
    assertThrows(ObjectNotFoundException.class, () -> service.approve(CAMPAIGN_ID, username));
    assertThrows(ObjectNotFoundException.class, () -> service.cancel(CAMPAIGN_ID, username));
    assertThrows(ObjectNotFoundException.class, () -> service.countRecipients(CAMPAIGN_ID, username));
    assertThrows(ObjectNotFoundException.class, () -> service.getContentWarning(CAMPAIGN_ID, username));
    assertThrows(ObjectNotFoundException.class, () -> service.isPublic(CAMPAIGN_ID, username));
  }

  private static void assertRefused(String messageCode, org.junit.jupiter.api.function.Executable call) {
    assertEquals(messageCode, assertThrows(NewsletterCampaignRefusedException.class, call).getMessage());
  }

  /** The write is made at that day and place alone: asked for another, it finds nothing to approve */
  private void approvedAt(LocalDate date, int suffix) {
    lenient().when(newsletterCampaignWriter.approve(eq(CAMPAIGN_ID), any(), anyInt(), anyList(), anyList())).thenReturn(false);
    lenient().when(newsletterCampaignWriter.approve(CAMPAIGN_ID, date, suffix, List.of(NUMBERED), List.of(CLOSED))).thenReturn(true);
  }

  private void waiting(LocalDate date, int suffix) {
    lenient().when(newsletterStorage.getCampaign(CAMPAIGN_ID)).thenReturn(campaign(CampaignKind.CAMPAIGN, CampaignStatus.WAITING, date, suffix));
  }

  private static NewsletterCampaign campaign(CampaignKind kind, CampaignStatus status, LocalDate date, int suffix) {
    return new NewsletterCampaign(CAMPAIGN_ID, NEWSLETTER_ID, kind, date, suffix, null, status, null, RUN);
  }

  private static Newsletter newsletter(boolean deleted) {
    return new Newsletter(NEWSLETTER_ID, "Weekly", "This week", "weekly", NewsletterAudienceType.SPACES, 1, 0, 5, NewsletterStatus.SCHEDULED, deleted,
                          Instant.EPOCH, Instant.EPOCH, null);
  }

}
