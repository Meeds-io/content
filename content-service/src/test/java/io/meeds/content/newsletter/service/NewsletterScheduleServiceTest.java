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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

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

import io.meeds.content.activitylist.service.ActivityListService;
import io.meeds.content.newsletter.constant.NewsletterContentWarning;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterFrequency;
import io.meeds.content.newsletter.constant.NewsletterSendingMode;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterDetails;
import io.meeds.content.newsletter.model.NewsletterSave;
import io.meeds.content.newsletter.model.NewsletterSchedule;
import io.meeds.content.newsletter.model.NewsletterScheduledRun;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterDesignStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;

@ExtendWith(MockitoExtension.class)
class NewsletterScheduleServiceTest {

  private static final long               ID         = 3;

  private static final ZoneId             ZONE       = ZoneId.of("Europe/Paris");

  private static final NewsletterSchedule WEEKLY     = new NewsletterSchedule(NewsletterFrequency.WEEKLY,
                                                                              DayOfWeek.FRIDAY.getValue(),
                                                                              LocalTime.of(18, 0),
                                                                              NewsletterSendingMode.VALIDATION);

  private static final NewsletterSchedule AUTOMATIC  = new NewsletterSchedule(NewsletterFrequency.WEEKLY,
                                                                              DayOfWeek.FRIDAY.getValue(),
                                                                              LocalTime.of(18, 0),
                                                                              NewsletterSendingMode.AUTOMATIC);

  private static final NewsletterSave     SAVE       = new NewsletterSave("Weekly", "This week", NewsletterAudienceType.ALL_USERS, List.of(), List.of());

  /** Created by the identity 1, its design last saved by the identity 5 */
  private static final Newsletter         NEWSLETTER = new Newsletter(ID, "Weekly", "This week", "weekly", NewsletterAudienceType.ALL_USERS, 1, 0, 5,
                                                                      NewsletterStatus.DRAFT, false, Instant.EPOCH, Instant.EPOCH, null);

  @Mock
  private NewsletterService               newsletterService;

  @Mock
  private NewsletterRecipientsService     newsletterRecipientsService;

  @Mock
  private NewsletterStorage               newsletterStorage;

  @Mock
  private NewsletterDesignStorage         newsletterDesignStorage;

  @Mock
  private NewsletterCampaignStorage       newsletterCampaignStorage;

  @Mock
  private NewsletterScheduleWriter        newsletterScheduleWriter;

  @Mock
  private NewsletterManagerNotifier       newsletterManagerNotifier;

  @Mock
  private NewsletterCampaignService       newsletterCampaignService;

  @Mock
  private NewsletterPictureService        newsletterPictureService;

  @Mock
  private ActivityListService             activityListService;

  @Spy
  private MockEnvironment                 environment = new MockEnvironment();

  @Spy
  @InjectMocks
  private NewsletterScheduleService       service;

  @BeforeEach
  void setUp() throws Exception {
    lenient().when(activityListService.getZone()).thenReturn(ZONE);
    lenient().when(newsletterService.getNewsletter(ID, "mary")).thenReturn(new NewsletterDetails(NEWSLETTER, List.of(), List.of()));
    lenient().when(newsletterDesignStorage.getDesign(ID)).thenReturn(design("newsletter-3"));
    lenient().when(newsletterRecipientsService.getCampaignEditor(NEWSLETTER, 1)).thenReturn("john");
    lenient().when(newsletterService.canManage(ID, "john")).thenReturn(true);
    lenient().when(newsletterStorage.getNewsletter(ID)).thenReturn(NEWSLETTER);
    lenient().doNothing().when(service).restartTransaction();
  }

  @Test
  void aManagerSavesANewsletterAndSchedulesItAtTheFirstRunOfItsRuleInOneWrite() throws Exception {
    Newsletter scheduled = new Newsletter(ID, "Weekly", "This week", "weekly", NewsletterAudienceType.ALL_USERS, 1, 0, 5,
                                          NewsletterStatus.SCHEDULED, false, Instant.EPOCH, Instant.EPOCH, WEEKLY);
    NewsletterDetails details = new NewsletterDetails(scheduled, List.of(), List.of(), false);
    when(newsletterService.scheduleNewsletter(eq(ID), eq(SAVE), any(), any(), eq("mary"))).thenReturn(details);
    Instant before = Instant.now();

    // The seconds a client sends are not part of a schedule
    NewsletterSchedule typed = new NewsletterSchedule(NewsletterFrequency.WEEKLY, DayOfWeek.FRIDAY.getValue(), LocalTime.of(18, 0, 45), NewsletterSendingMode.VALIDATION);
    assertSame(details, service.schedule(ID, SAVE, typed, "mary"));

    ArgumentCaptor<Instant> firstRun = ArgumentCaptor.forClass(Instant.class);
    verify(newsletterService).scheduleNewsletter(eq(ID), eq(SAVE), eq(WEEKLY), firstRun.capture(), eq("mary"));
    ZonedDateTime run = firstRun.getValue().atZone(ZONE);
    assertEquals(DayOfWeek.FRIDAY, run.getDayOfWeek());
    assertEquals(LocalTime.of(18, 0), run.toLocalTime());
    assertTrue(firstRun.getValue().isAfter(before));
    assertTrue(Duration.between(before, firstRun.getValue()).compareTo(Duration.ofDays(7)) <= 0);
  }

  @Test
  void aScheduleIsRefusedWithItsCodeBeforeAnythingIsWritten() throws Exception {
    for (NewsletterSchedule incomplete : new NewsletterSchedule[] { null,
                                                                    new NewsletterSchedule(null, DayOfWeek.FRIDAY.getValue(), LocalTime.NOON, NewsletterSendingMode.AUTOMATIC),
                                                                    new NewsletterSchedule(NewsletterFrequency.WEEKLY, 0, LocalTime.NOON, NewsletterSendingMode.AUTOMATIC),
                                                                    new NewsletterSchedule(NewsletterFrequency.WEEKLY, 8, LocalTime.NOON, NewsletterSendingMode.AUTOMATIC),
                                                                    new NewsletterSchedule(NewsletterFrequency.MONTHLY, 32, LocalTime.NOON, NewsletterSendingMode.AUTOMATIC),
                                                                    new NewsletterSchedule(NewsletterFrequency.WEEKLY, DayOfWeek.FRIDAY.getValue(), null, NewsletterSendingMode.AUTOMATIC),
                                                                    new NewsletterSchedule(NewsletterFrequency.WEEKLY, DayOfWeek.FRIDAY.getValue(), LocalTime.NOON, null) }) {
      IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class, () -> service.schedule(ID, SAVE, incomplete, "mary"));
      assertEquals("newsletter.schedule.invalid", refusal.getMessage());
    }

    when(newsletterDesignStorage.getDesign(ID)).thenReturn(null);
    assertEquals("newsletter.schedule.noDesign",
                 assertThrows(NewsletterSendRefusedException.class, () -> service.schedule(ID, SAVE, WEEKLY, "mary")).getMessage());
    when(newsletterDesignStorage.getDesign(ID)).thenReturn(design(" "));
    assertEquals("newsletter.schedule.noDesign",
                 assertThrows(NewsletterSendRefusedException.class, () -> service.schedule(ID, SAVE, WEEKLY, "mary")).getMessage());

    when(newsletterService.getNewsletter(ID, "paul")).thenThrow(new ObjectNotFoundException("not a manager"));
    assertThrows(ObjectNotFoundException.class, () -> service.schedule(ID, SAVE, WEEKLY, "paul"));
    verify(newsletterService, never()).scheduleNewsletter(anyLong(), any(), any(), any(), any());
  }

  /** Who answers for its content is checked in the write, on the newsletter as the save leaves it: its refusal comes back as it is */
  @Test
  void aSaveThatLeavesTheNewsletterUnschedulableIsRefusedByItsWrite() throws Exception {
    when(newsletterService.scheduleNewsletter(eq(ID), eq(SAVE), any(), any(), eq("mary")))
                                                                                           .thenThrow(new NewsletterSendRefusedException("newsletter.schedule.notManaged"));

    assertEquals("newsletter.schedule.notManaged",
                 assertThrows(NewsletterSendRefusedException.class, () -> service.schedule(ID, SAVE, WEEKLY, "mary")).getMessage());
  }

  /** The record that they are told commits first, and only the call that wrote it tells them */
  @Test
  void theManagersAreToldOfTheRunsWithinTheDelayByTheCallThatRecordedIt() {
    Instant run = Instant.parse("2026-12-25T17:00:00Z");
    when(newsletterStorage.getRunsToNotice(any(), any(), eq(100))).thenReturn(List.of(new NewsletterScheduledRun(ID, WEEKLY, run),
                                                                                    new NewsletterScheduledRun(4, WEEKLY, run)));
    when(newsletterScheduleWriter.markNoticed(ID, run)).thenReturn(true);
    when(newsletterScheduleWriter.markNoticed(4, run)).thenReturn(false);

    service.noticeComingRuns();

    verify(newsletterManagerNotifier).notifyRun(ID, run, null);
    verify(newsletterManagerNotifier, never()).notifyRun(eq(4L), any(), any());
    ArgumentCaptor<Instant> now = ArgumentCaptor.forClass(Instant.class);
    ArgumentCaptor<Instant> until = ArgumentCaptor.forClass(Instant.class);
    verify(newsletterStorage).getRunsToNotice(now.capture(), until.capture(), eq(100));
    assertEquals(Duration.ofMinutes(60), Duration.between(now.getValue(), until.getValue()));
    verify(service, times(2)).restartTransaction();
    // No occurrence is claimed by this work: the job claims those that are due before it
    verify(newsletterStorage, never()).getDueRuns(any(), anyInt());
  }

  @Test
  void theDelayOfTheNoticeIsItsPropertyAndTheDefaultOneWhenItIsNotANumberAccepted() {
    environment.setProperty("meeds.newsletter.notice.minutes", "90");
    service.noticeComingRuns();
    environment.setProperty("meeds.newsletter.notice.minutes", "0");
    service.noticeComingRuns();
    environment.setProperty("meeds.newsletter.notice.minutes", "soon");
    service.noticeComingRuns();

    ArgumentCaptor<Instant> now = ArgumentCaptor.forClass(Instant.class);
    ArgumentCaptor<Instant> until = ArgumentCaptor.forClass(Instant.class);
    verify(newsletterStorage, times(3)).getRunsToNotice(now.capture(), until.capture(), eq(100));
    assertEquals(Duration.ofMinutes(90), Duration.between(now.getAllValues().get(0), until.getAllValues().get(0)));
    assertEquals(Duration.ofMinutes(60), Duration.between(now.getAllValues().get(1), until.getAllValues().get(1)));
    assertEquals(Duration.ofMinutes(60), Duration.between(now.getAllValues().get(2), until.getAllValues().get(2)));
  }

  /** Three weeks of stop: the campaign is the last missed occurrence's, and the next run the one that follows it */
  @Test
  void anOccurrenceThatIsDueIsClaimedForItsLatestRunWithItsCampaign() {
    ZonedDateTime lastFriday = ZonedDateTime.now(ZONE)
                                            .with(java.time.temporal.TemporalAdjusters.previous(DayOfWeek.FRIDAY))
                                            .with(LocalTime.of(18, 0));
    Instant due = lastFriday.minusWeeks(2).toInstant();
    when(newsletterStorage.getDueRuns(any(), eq(100))).thenReturn(List.of(new NewsletterScheduledRun(ID, WEEKLY, due)));
    when(newsletterPictureService.newSecret()).thenReturn("secret");
    LocalDate today = LocalDate.now(ZONE);
    when(newsletterCampaignStorage.getNextSuffix(eq(ID), any())).thenReturn(2);
    when(newsletterScheduleWriter.claimRun(anyLong(), any(), any(), any(), anyLong(), any(), any(), anyInt())).thenReturn(90L);

    service.claimDueRuns();

    ArgumentCaptor<LocalDate> date = ArgumentCaptor.forClass(LocalDate.class);
    verify(newsletterScheduleWriter).claimRun(eq(ID),
                                              eq(due),
                                              eq(lastFriday.toInstant()),
                                              eq(lastFriday.plusWeeks(1).toInstant()),
                                              eq(1L),
                                              eq("secret"),
                                              date.capture(),
                                              eq(2));
    // Dated the day it is made, in the module's zone
    assertTrue(!date.getValue().isBefore(today) && !date.getValue().isAfter(today.plusDays(1)));
    verify(newsletterCampaignStorage).getNextSuffix(ID, date.getValue());
    // The coming occurrences are told of in a work of their own, which the job runs after the campaigns are handed over
    verify(newsletterStorage, never()).getRunsToNotice(any(), any(), anyInt());
    verify(newsletterManagerNotifier, never()).notifyRun(anyLong(), any(), any());
  }

  /**
   * Read once the record that they are told is committed, for the occurrence
   * itself, and told with it. The mode is the one read at the notice's turn:
   * the run was listed while the newsletter still waited for an approval.
   */
  @Test
  void theNoticeOfANewsletterSentWithNoApprovalCarriesWhatItsManagersAreWarnedOf() {
    Instant run = Instant.parse("2026-12-25T17:00:00Z");
    when(newsletterStorage.getRunsToNotice(any(), any(), eq(100))).thenReturn(List.of(new NewsletterScheduledRun(ID, WEEKLY, run),
                                                                                    new NewsletterScheduledRun(4, AUTOMATIC, run)));
    when(newsletterScheduleWriter.markNoticed(ID, run)).thenReturn(true);
    when(newsletterScheduleWriter.markNoticed(4, run)).thenReturn(false);
    when(newsletterStorage.getScheduleMode(ID)).thenReturn(NewsletterSendingMode.AUTOMATIC);
    when(newsletterCampaignService.getScheduledContentWarning(ID, run)).thenReturn(NewsletterContentWarning.NO_SELECTION);

    service.noticeComingRuns();

    InOrder order = inOrder(newsletterScheduleWriter, newsletterCampaignService, newsletterManagerNotifier);
    order.verify(newsletterScheduleWriter).markNoticed(ID, run);
    order.verify(newsletterCampaignService).getScheduledContentWarning(ID, run);
    order.verify(newsletterManagerNotifier).notifyRun(ID, run, NewsletterContentWarning.NO_SELECTION);
    // Another call recorded the notice of the other newsletter: nothing of it is read
    verify(newsletterCampaignService, never()).getScheduledContentWarning(eq(4L), any());
  }

  /**
   * Its campaign waits for an approval, and warns the manager who approves it:
   * the notice reads nothing and warns of nothing. The mode is the one read at
   * the notice's turn: the run was listed while the newsletter was still sent
   * with no approval.
   */
  @Test
  void theNoticeOfANewsletterSentAfterAnApprovalCarriesNoWarning() {
    Instant run = Instant.parse("2026-12-25T17:00:00Z");
    when(newsletterStorage.getRunsToNotice(any(), any(), eq(100))).thenReturn(List.of(new NewsletterScheduledRun(ID, AUTOMATIC, run)));
    when(newsletterScheduleWriter.markNoticed(ID, run)).thenReturn(true);
    when(newsletterStorage.getScheduleMode(ID)).thenReturn(NewsletterSendingMode.VALIDATION);
    lenient().when(newsletterCampaignService.getScheduledContentWarning(ID, run)).thenReturn(NewsletterContentWarning.NOTHING_NEW);

    service.noticeComingRuns();

    verify(newsletterManagerNotifier).notifyRun(ID, run, null);
    verify(newsletterCampaignService, never()).getScheduledContentWarning(anyLong(), any());
  }

  /** Its managers are told of the occurrence all the same, by a notification written apart from the reading that failed */
  @Test
  void aWarningThatCantBeReadLeavesTheNoticeWithNone() {
    Instant run = Instant.parse("2026-12-25T17:00:00Z");
    when(newsletterStorage.getRunsToNotice(any(), any(), eq(100))).thenReturn(List.of(new NewsletterScheduledRun(ID, AUTOMATIC, run)));
    when(newsletterScheduleWriter.markNoticed(ID, run)).thenReturn(true);
    when(newsletterStorage.getScheduleMode(ID)).thenReturn(NewsletterSendingMode.AUTOMATIC);
    when(newsletterCampaignService.getScheduledContentWarning(ID, run)).thenThrow(new IllegalStateException("its page can't be read"));

    service.noticeComingRuns();

    InOrder order = inOrder(newsletterCampaignService, service, newsletterManagerNotifier);
    order.verify(newsletterCampaignService).getScheduledContentWarning(ID, run);
    order.verify(service).restartTransaction();
    order.verify(newsletterManagerNotifier).notifyRun(ID, run, null);
    order.verify(service).restartTransaction();
  }

  /** As an exception does: the record that they are told is committed, and no later run tells them */
  @Test
  void anErrorWhileTheWarningIsReadLeavesTheNoticeWithNone() {
    Instant run = Instant.parse("2026-12-25T17:00:00Z");
    when(newsletterStorage.getRunsToNotice(any(), any(), eq(100))).thenReturn(List.of(new NewsletterScheduledRun(ID, AUTOMATIC, run)));
    when(newsletterScheduleWriter.markNoticed(ID, run)).thenReturn(true);
    when(newsletterStorage.getScheduleMode(ID)).thenReturn(NewsletterSendingMode.AUTOMATIC);
    when(newsletterCampaignService.getScheduledContentWarning(ID, run)).thenThrow(new LinkageError("a class of a renderer is missing"));

    service.noticeComingRuns();

    InOrder order = inOrder(newsletterCampaignService, service, newsletterManagerNotifier);
    order.verify(newsletterCampaignService).getScheduledContentWarning(ID, run);
    order.verify(service).restartTransaction();
    order.verify(newsletterManagerNotifier).notifyRun(ID, run, null);
    order.verify(service).restartTransaction();
  }

  /** The record that they are told is committed: a mode that can't be read must not cost its managers the notice */
  @Test
  void aModeThatCantBeReadAtTheNoticesTurnLeavesTheNoticeWithNoWarning() {
    Instant run = Instant.parse("2026-12-25T17:00:00Z");
    when(newsletterStorage.getRunsToNotice(any(), any(), eq(100))).thenReturn(List.of(new NewsletterScheduledRun(ID, AUTOMATIC, run)));
    when(newsletterScheduleWriter.markNoticed(ID, run)).thenReturn(true);
    when(newsletterStorage.getScheduleMode(ID)).thenThrow(new IllegalStateException("the newsletter can't be read"));

    service.noticeComingRuns();

    InOrder order = inOrder(newsletterStorage, service, newsletterManagerNotifier);
    order.verify(newsletterStorage).getScheduleMode(ID);
    order.verify(service).restartTransaction();
    order.verify(newsletterManagerNotifier).notifyRun(ID, run, null);
    order.verify(service).restartTransaction();
    verify(newsletterCampaignService, never()).getScheduledContentWarning(anyLong(), any());
  }

  @Test
  void aTurnThatFailsLeavesTheOthersTheirOwn() {
    Instant due = Instant.parse("2020-01-03T17:00:00Z");
    when(newsletterStorage.getDueRuns(any(), eq(100))).thenReturn(List.of(new NewsletterScheduledRun(ID, WEEKLY, due),
                                                                         new NewsletterScheduledRun(4, WEEKLY, due),
                                                                         new NewsletterScheduledRun(5, WEEKLY, due)));
    when(newsletterStorage.getNewsletter(4)).thenReturn(NEWSLETTER);
    // Deleted with its row between the read and its turn
    when(newsletterStorage.getNewsletter(5)).thenReturn(null);
    doThrow(new IllegalStateException("its place of the day was taken")).when(newsletterScheduleWriter)
                                                                         .claimRun(eq(ID), any(), any(), any(), anyLong(), any(), any(), anyInt());

    service.claimDueRuns();

    verify(newsletterScheduleWriter).claimRun(eq(4L), eq(due), any(), any(), anyLong(), any(), any(), anyInt());
    verify(newsletterScheduleWriter, never()).claimRun(eq(5L), any(), any(), any(), anyLong(), any(), any(), anyInt());
    verify(service, times(3)).restartTransaction();
  }

  @Test
  void theSchedulesAreReadInTheModulesTimeZone() {
    assertEquals(ZONE, service.getZone());
  }

  private static NewsletterDesign design(String pageName) {
    return new NewsletterDesign(ID, pageName, 8, 9, 2, 0, null, null, 0);
  }

}
