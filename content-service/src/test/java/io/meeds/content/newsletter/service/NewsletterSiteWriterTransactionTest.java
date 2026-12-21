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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.container.ExoContainer;
import org.exoplatform.container.ExoContainerContext;

import io.meeds.content.AbstractSpringConfigurationTest;

/**
 * The site's creation on the real database: the row and the site are written
 * in one transaction, so a site creation failing after the row's insert leaves
 * no row behind. Fails once {@code atomic = true} is removed from
 * {@link NewsletterSiteWriter#createSite()}: the row's insert then commits on
 * its own.
 */
public class NewsletterSiteWriterTransactionTest extends AbstractSpringConfigurationTest { // NOSONAR

  @Autowired
  private NewsletterSiteWriter  newsletterSiteWriter;

  @Autowired
  private NewsletterSiteService newsletterSiteService;

  /**
   * The site writes, mocked in the shared context's writer: a context of its
   * own would start a second container in the suite's JVM
   */
  private NewsletterSiteLayout  newsletterSiteLayout;

  private Object                realSiteLayout;

  @Before
  public void mockSiteLayout() {
    realSiteLayout = ReflectionTestUtils.getField(newsletterSiteWriter, "newsletterSiteLayout");
    newsletterSiteLayout = mock(NewsletterSiteLayout.class);
    ReflectionTestUtils.setField(newsletterSiteWriter, "newsletterSiteLayout", newsletterSiteLayout);
  }

  @After
  public void restoreSiteLayout() {
    ReflectionTestUtils.setField(newsletterSiteWriter, "newsletterSiteLayout", realSiteLayout);
    ReflectionTestUtils.setField(newsletterSiteService, "siteName", null);
  }

  @Test
  public void testASiteCreationFailingAfterTheRowLeavesNoRow() {
    when(newsletterSiteLayout.getFirstFreeSiteName("newsletters")).thenReturn("newsletters");
    doThrow(new IllegalStateException("taken name")).when(newsletterSiteLayout).createSite(anyString());

    assertThrows(IllegalStateException.class, () -> newsletterSiteWriter.createSite());
    restartTransaction();
    assertEquals(0, newsletterSiteDAO.count());
  }

  @Test
  public void testASiteCreatedKeepsItsRow() {
    when(newsletterSiteLayout.getFirstFreeSiteName("newsletters")).thenReturn("newsletters-1");

    assertEquals("newsletters-1", newsletterSiteWriter.createSite());
    restartTransaction();
    assertEquals("newsletters-1", newsletterSiteDAO.findById(1L).orElseThrow().getName());
  }

  /**
   * Two creations raced: the second reads no row while the first has inserted
   * its own and not committed (the first commits only once the second asks
   * for a free name, which it does after its read found no row), and writes
   * its own once the first one's is committed: its insert under the fixed key
   * is refused, and the service's next attempt reads the first one's row. One
   * row, one site, the same name for both. A save that merged the row would
   * update the first one's instead, and go on to create the site again.
   */
  @Test
  public void testTwoRacingCreationsEndWithOneRowAndOneSite() throws Exception {
    CountDownLatch firstInserted = new CountDownLatch(1);
    CountDownLatch secondRead = new CountDownLatch(1);
    CountDownLatch firstCommitted = new CountDownLatch(1);
    AtomicReference<Thread> firstThread = new AtomicReference<>();
    doAnswer(invocation -> {
      if (Thread.currentThread() != firstThread.get()) {
        secondRead.countDown();
        // The second one writes its row once the first one's is committed
        assertTrue(firstCommitted.await(30, TimeUnit.SECONDS));
      }
      return "newsletters";
    }).when(newsletterSiteLayout).getFirstFreeSiteName("newsletters");
    doAnswer(invocation -> {
      if (Thread.currentThread() == firstThread.get()) {
        firstInserted.countDown();
        assertTrue(secondRead.await(30, TimeUnit.SECONDS));
      }
      return null;
    }).when(newsletterSiteLayout).createSite("newsletters");
    ExoContainer container = ExoContainerContext.getCurrentContainer();

    CompletableFuture<String> first = CompletableFuture.supplyAsync(() -> {
      firstThread.set(Thread.currentThread());
      ExoContainerContext.setCurrentContainer(container);
      String name = newsletterSiteWriter.createSite();
      firstCommitted.countDown();
      return name;
    });
    assertTrue(firstInserted.await(30, TimeUnit.SECONDS));
    CompletableFuture<String> second = CompletableFuture.supplyAsync(() -> {
      ExoContainerContext.setCurrentContainer(container);
      return newsletterSiteService.getOrCreateSite();
    });

    assertEquals("newsletters", first.get(60, TimeUnit.SECONDS));
    assertEquals("newsletters", second.get(60, TimeUnit.SECONDS));
    restartTransaction();
    assertEquals(1, newsletterSiteDAO.count());
    assertNotNull(newsletterSiteDAO.findById(1L).orElse(null));
    verify(newsletterSiteLayout, times(1)).createSite("newsletters");
    verify(newsletterSiteLayout, atLeast(2)).getFirstFreeSiteName("newsletters");
  }

}
