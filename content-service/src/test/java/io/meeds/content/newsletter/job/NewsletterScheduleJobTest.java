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
package io.meeds.content.newsletter.job;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.LocalDateTime;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;

import io.meeds.common.ContainerTransactional;
import io.meeds.content.newsletter.service.NewsletterCampaignService;
import io.meeds.content.newsletter.service.NewsletterScheduleService;
import io.meeds.content.newsletter.service.NewsletterSweepService;
import io.meeds.spring.kernel.ClusterTaskScheduler;

@ExtendWith(MockitoExtension.class)
class NewsletterScheduleJobTest {

  @Mock
  private NewsletterSweepService                 newsletterSweepService;

  @Mock
  private ObjectProvider<NewsletterSweepService> sweepProvider;

  @Mock
  private ObjectProvider<NewsletterCampaignService> campaignProvider;

  @Mock
  private ObjectProvider<NewsletterScheduleService> scheduleProvider;

  @InjectMocks
  private NewsletterScheduleJob                  job;

  @Test
  void aRunOfTheJobRunsTheSweepWhereItExists() {
    doAnswer(invocation -> {
      invocation.<Consumer<NewsletterSweepService>> getArgument(0).accept(newsletterSweepService);
      return null;
    }).when(sweepProvider).ifAvailable(any());

    job.runSweep();

    verify(newsletterSweepService).sweep();
  }

  @Test
  void aRunOfTheJobTakesTheTestsThenTheSweepEvenWhenTheTestsFail() {
    NewsletterCampaignService campaignService = mock(NewsletterCampaignService.class);
    doAnswer(invocation -> {
      invocation.<Consumer<NewsletterCampaignService>> getArgument(0).accept(campaignService);
      throw new IllegalStateException("a read fails");
    }).when(campaignProvider).ifAvailable(any());

    job.runSweep();

    verify(campaignService).runScheduled();
    verify(sweepProvider).ifAvailable(any());
  }

  /**
   * The occurrences that are due make their campaigns before the campaigns
   * left unprepared are taken, in the same run. The managers are told of the
   * coming occurrences after both: a notice reads its newsletter's Activity
   * Lists, and the campaigns this run claimed do not wait for it. Each step
   * runs though the one before it failed.
   */
  @Test
  void aRunOfTheJobClaimsTheOccurrencesTakesTheCampaignsThenTellsOfTheComingOnesEvenWhenTheyFail() {
    NewsletterScheduleService scheduleService = mock(NewsletterScheduleService.class);
    NewsletterCampaignService campaignService = mock(NewsletterCampaignService.class);
    doAnswer(invocation -> {
      invocation.<Consumer<NewsletterScheduleService>> getArgument(0).accept(scheduleService);
      throw new IllegalStateException("a read fails");
    }).when(scheduleProvider).ifAvailable(any());
    doAnswer(invocation -> {
      invocation.<Consumer<NewsletterCampaignService>> getArgument(0).accept(campaignService);
      return null;
    }).when(campaignProvider).ifAvailable(any());

    job.runSweep();

    InOrder order = inOrder(scheduleService, campaignService, sweepProvider);
    order.verify(scheduleService).claimDueRuns();
    order.verify(campaignService).runScheduled();
    order.verify(scheduleService).noticeComingRuns();
    order.verify(sweepProvider).ifAvailable(any());
  }

  /**
   * The framework calls the method: kills the mutants removing
   * {@code @Scheduled}, naming no scheduler (every node would run it) or
   * removing {@code @ContainerTransactional}, under which a turn's restart has
   * no request life cycle to restart
   */
  @Test
  void theJobRunsOnOneNodeOfAClusterAtTheCadenceItsPropertySets() throws Exception {
    Scheduled scheduled = NewsletterScheduleJob.class.getMethod("run").getAnnotation(Scheduled.class);
    assertNotNull(scheduled);
    assertEquals(ClusterTaskScheduler.NAME, scheduled.scheduler());
    assertEquals("${meeds.newsletter.schedule.cron:30 * * * * ?}", scheduled.cron());
    assertTrue(NewsletterScheduleJob.class.getMethod("run").isAnnotationPresent(ContainerTransactional.class));
  }

  /**
   * The default cadence is one the scheduler takes and that fires: a cron it
   * refuses would stop the start of the module's context
   */
  @Test
  void theDefaultCadenceFiresEveryMinute() {
    CronExpression cron = CronExpression.parse("30 * * * * ?");
    LocalDateTime next = cron.next(LocalDateTime.of(2026, 12, 23, 10, 0, 0));
    assertEquals(LocalDateTime.of(2026, 12, 23, 10, 0, 30), next);
    assertEquals(LocalDateTime.of(2026, 12, 23, 10, 1, 30), cron.next(next));
  }

}
