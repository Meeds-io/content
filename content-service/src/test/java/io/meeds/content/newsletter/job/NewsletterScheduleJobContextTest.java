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

import static org.junit.Assert.assertNotNull;

import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import io.meeds.content.AbstractSpringConfigurationTest;

/**
 * The job is registered in the module's context, built with the kernel's
 * scheduling configuration as the add-on's application is: a cadence or a
 * scheduler name the cluster scheduler refuses stops this context's start,
 * and every test of the module with it.
 */
public class NewsletterScheduleJobContextTest extends AbstractSpringConfigurationTest { // NOSONAR

  @Autowired
  private NewsletterScheduleJob newsletterScheduleJob;

  @Autowired
  private NewsletterMailJob     newsletterMailJob;

  @Test
  public void testTheJobIsRegisteredWithTheClusterSchedulerInTheModulesContext() {
    assertNotNull(newsletterScheduleJob);
    assertNotNull(newsletterMailJob);
  }

}
