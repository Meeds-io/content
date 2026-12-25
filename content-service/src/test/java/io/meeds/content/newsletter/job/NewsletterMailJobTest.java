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
import static org.mockito.Mockito.verify;

import java.time.LocalDateTime;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;

import io.meeds.common.ContainerTransactional;
import io.meeds.content.newsletter.service.NewsletterSenderService;
import io.meeds.spring.kernel.ClusterTaskScheduler;

@ExtendWith(MockitoExtension.class)
class NewsletterMailJobTest {

  @Mock
  private NewsletterSenderService                 newsletterSenderService;

  @Mock
  private ObjectProvider<NewsletterSenderService> senderProvider;

  @InjectMocks
  private NewsletterMailJob                       job;

  @Test
  void aRunOfTheJobRunsTheSenderWhereItExists() {
    doAnswer(invocation -> {
      invocation.<Consumer<NewsletterSenderService>> getArgument(0).accept(newsletterSenderService);
      return null;
    }).when(senderProvider).ifAvailable(any());

    job.send();

    verify(newsletterSenderService).runScheduled();
  }

  /** With no transaction of its own the job would claim nothing another thread sees, and on every node at once */
  @Test
  void theJobRunsOnOneNodeOfAClusterAtTheCadenceItsPropertySets() throws Exception {
    Scheduled scheduled = NewsletterMailJob.class.getMethod("run").getAnnotation(Scheduled.class);
    assertNotNull(scheduled);
    assertEquals(ClusterTaskScheduler.NAME, scheduled.scheduler());
    assertEquals("${meeds.newsletter.mail.cron:0 * * * * ?}", scheduled.cron());
    assertTrue(NewsletterMailJob.class.getMethod("run").isAnnotationPresent(ContainerTransactional.class));
    assertEquals(LocalDateTime.of(2026, 12, 23, 10, 1, 0), CronExpression.parse("0 * * * * ?").next(LocalDateTime.of(2026, 12, 23, 10, 0, 5)));
  }

}
