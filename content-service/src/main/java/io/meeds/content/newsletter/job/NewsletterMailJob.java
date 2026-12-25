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

import io.meeds.common.ContainerTransactional;
import io.meeds.content.newsletter.service.NewsletterSenderService;
import io.meeds.spring.kernel.ClusterTaskScheduler;

/**
 * The newsletter module's mail job: on one node of a cluster at a time, at the
 * cadence {@value #CRON_PROPERTY} sets, it hands the next recipients to list
 * or emails to send to that node's sender. The sender exists only where the
 * layout add-on runs: the job is registered whether it runs or not, so that
 * its cadence is checked at every start.
 */
@Component
public class NewsletterMailJob {

  /** The property setting the job's cadence, hence how many emails leave a minute */
  public static final String                      CRON_PROPERTY = "meeds.newsletter.mail.cron";

  @Autowired
  private ObjectProvider<NewsletterSenderService> newsletterSenderService;

  @Scheduled(cron = "${" + CRON_PROPERTY + ":0 * * * * ?}", scheduler = ClusterTaskScheduler.NAME)
  @ContainerTransactional
  public void run() {
    send();
  }

  /**
   * The run's work: {@link #run()} runs it inside its transaction; the tests
   * call it directly, so that no container is built for them
   */
  void send() {
    newsletterSenderService.ifAvailable(NewsletterSenderService::runScheduled);
  }

}
