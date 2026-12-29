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

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import io.meeds.common.ContainerTransactional;
import io.meeds.content.newsletter.service.NewsletterCampaignService;
import io.meeds.content.newsletter.service.NewsletterScheduleService;
import io.meeds.content.newsletter.service.NewsletterSweepService;
import io.meeds.spring.kernel.ClusterTaskScheduler;

/**
 * The newsletter module's schedule job: on one node of a cluster at a time,
 * at the cadence {@value #CRON_PROPERTY} sets. A cron the scheduler refuses
 * stops the start of the module's context, as every refused scheduled cron
 * does; no default replaces it. It claims the occurrences that are due, takes
 * the campaigns and tests left unprepared or old, tells the managers of the
 * occurrences to come, then runs the Sweep, all of which exist only where the
 * layout add-on runs: the job is registered whether it runs or not, so that
 * its cadence is checked at every start.
 */
@Component
public class NewsletterScheduleJob {

  private static final Log LOG = ExoLogger.getLogger(NewsletterScheduleJob.class);

  /** The property setting the job's cadence */
  public static final String                     CRON_PROPERTY = "meeds.newsletter.schedule.cron";

  @Autowired
  private ObjectProvider<NewsletterSweepService> newsletterSweepService;

  @Autowired
  private ObjectProvider<NewsletterCampaignService> newsletterCampaignService;

  @Autowired
  private ObjectProvider<NewsletterScheduleService> newsletterScheduleService;

  /**
   * One run of the job; each of its turns has its own transaction
   */
  @Scheduled(cron = "${" + CRON_PROPERTY + ":30 * * * * ?}", scheduler = ClusterTaskScheduler.NAME)
  @ContainerTransactional
  public void run() {
    runSweep();
  }

  /**
   * The run's work: {@link #run()} runs it inside its transaction; the tests
   * call it directly, so that no container is built for them
   */
  void runSweep() {
    try {
      newsletterScheduleService.ifAvailable(NewsletterScheduleService::claimDueRuns);
    } catch (RuntimeException e) {
      LOG.warn("The newsletters' occurrences are left to the next run", e);
    }
    try {
      newsletterCampaignService.ifAvailable(NewsletterCampaignService::runScheduled);
    } catch (RuntimeException e) {
      LOG.warn("The newsletters' tests are left to the next run", e);
    }
    // After them: within a run, what a notice reads of a newsletter's Activity Lists delays neither the claims nor the hand-over
    try {
      newsletterScheduleService.ifAvailable(NewsletterScheduleService::noticeComingRuns);
    } catch (RuntimeException e) {
      LOG.warn("The notices of the newsletters' coming occurrences are left to the next run", e);
    }
    newsletterSweepService.ifAvailable(NewsletterSweepService::sweep);
  }

}
