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
package io.meeds.content.newsletter.storage;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import org.exoplatform.container.ExoContainer;
import org.exoplatform.container.ExoContainerContext;

import io.meeds.content.AbstractSpringConfigurationTest;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterPageState;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.entity.NewsletterEntity;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterLiveSetting;
import io.meeds.content.newsletter.model.NewsletterPageSwap;
import io.meeds.content.newsletter.service.NewsletterDesignWriter;

/**
 * A newsletter's design read through the real repository, on HSQLDB.
 */
public class NewsletterDesignStorageTest extends AbstractSpringConfigurationTest { // NOSONAR

  @Autowired
  private NewsletterDesignStorage    newsletterDesignStorage;

  @Autowired
  private PlatformTransactionManager transactionManager;

  @Autowired
  private NewsletterDesignWriter     newsletterDesignWriter;

  @Test
  public void testDesignIsReadWithItsPageNodeTemplateVersionAndLock() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    NewsletterEntity entity = newsletterDAO.save(new NewsletterEntity(null,
                                                                      "Design",
                                                                      null,
                                                                      "design-" + System.nanoTime(),
                                                                      NewsletterAudienceType.PUBLIC,
                                                                      1L,
                                                                      null,
                                                                      null,
                                                                      NewsletterStatus.DRAFT,
                                                                      false,
                                                                      now,
                                                                      now,
                                                                      "nl1_abc",
                                                                      12L,
                                                                      5L,
                                                                      2,
                                                                      9L,
                                                                      now));
    restartTransaction();

    assertEquals(new NewsletterDesign(entity.getId(), "nl1_abc", 12L, 5L, 2, 9L, now),
                 newsletterDesignStorage.getDesign(entity.getId()));
  }

  @Test
  public void testDesignOfANewsletterNeverPickedHasNoPage() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    NewsletterEntity entity = newsletterDAO.save(new NewsletterEntity(null,
                                                                      "No design",
                                                                      null,
                                                                      "no-design-" + System.nanoTime(),
                                                                      NewsletterAudienceType.PUBLIC,
                                                                      1L,
                                                                      null,
                                                                      null,
                                                                      NewsletterStatus.DRAFT,
                                                                      false,
                                                                      now,
                                                                      now,
                                                                      null,
                                                                      null,
                                                                      null,
                                                                      0,
                                                                      null,
                                                                      null));
    restartTransaction();

    assertEquals(new NewsletterDesign(entity.getId(), null, 0L, 0L, 0, 0L, null), newsletterDesignStorage.getDesign(entity.getId()));
    assertNull(newsletterDesignStorage.getDesign(-1L));
  }

  @Test
  public void testSwapTakesThePageWhenTheDesignIsAsReadThenReplacesIt() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long id = newsletter(2, null, null, false);
    String first = "nl" + id + "_first";
    String second = "nl" + id + "_second";
    inTransaction(() -> newsletterDesignStorage.insertPendingPage(id, first, now));

    assertTrue(swap(new NewsletterPageSwap(id, null, 2, now.minusSeconds(7200), first, 5L,
                                           List.of(new NewsletterLiveSetting("imagePortlet", "a" + id)), now)));
    restartTransaction();
    assertEquals(first, newsletterDesignStorage.getDesign(id).pageName());
    assertEquals(5L, newsletterDesignStorage.getDesign(id).templateId());
    assertEquals(List.of(first), newsletterDesignStorage.getPageNames(id, NewsletterPageState.CURRENT));
    assertEquals(List.of(new NewsletterLiveSetting("imagePortlet", "a" + id)), newsletterDesignStorage.getLiveSettings(id));
    assertTrue(newsletterDesignStorage.isLiveSetting(id, "imagePortlet", "a" + id));
    assertFalse("another type's setting of that name", newsletterDesignStorage.isLiveSetting(id, "notePage", "a" + id));
    assertFalse("another name", newsletterDesignStorage.isLiveSetting(id, "imagePortlet", "b" + id));
    assertFalse("another newsletter", newsletterDesignStorage.isLiveSetting(id + 1000, "imagePortlet", "a" + id));

    inTransaction(() -> newsletterDesignStorage.insertPendingPage(id, second, now));
    assertTrue(swap(new NewsletterPageSwap(id, first, 2, now.minusSeconds(7200), second, 6L,
                                           List.of(new NewsletterLiveSetting("notePage", "b" + id)), now)));
    restartTransaction();
    assertEquals(second, newsletterDesignStorage.getDesign(id).pageName());
    assertEquals(List.of(second), newsletterDesignStorage.getPageNames(id, NewsletterPageState.CURRENT));
    assertEquals(List.of(first), newsletterDesignStorage.getPageNames(id, NewsletterPageState.RETIRED));
    assertEquals(List.of(new NewsletterLiveSetting("notePage", "b" + id)), newsletterDesignStorage.getLiveSettings(id));
    assertTrue(newsletterDesignStorage.isLiveSetting(id, "notePage", "b" + id));
    assertFalse("the replaced page's setting", newsletterDesignStorage.isLiveSetting(id, "imagePortlet", "a" + id));
  }

  @Test
  public void testSwapIsRefusedWhenTheDesignChangedOrALockIsInForce() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long changed = newsletter(4, "nl0_current", null, false);
    long locked = newsletter(0, null, now.minusSeconds(60), false);
    long stale = newsletter(0, null, now.minusSeconds(3 * 3600), false);
    long deleted = newsletter(0, null, null, true);
    for (long id : new long[] { changed, locked, stale, deleted }) {
      inTransaction(() -> newsletterDesignStorage.insertPendingPage(id, "nl" + id + "_p", now));
    }

    assertFalse("another version", swap(swapOf(changed, "nl0_current", 2, now)));
    assertFalse("another current page", swap(swapOf(changed, null, 4, now)));
    assertFalse("a lock in force", swap(swapOf(locked, null, 0, now)));
    assertFalse("a deleted newsletter", swap(swapOf(deleted, null, 0, now)));
    assertTrue("a stale lock", swap(swapOf(stale, null, 0, now)));
    restartTransaction();
    assertEquals("nl0_current", newsletterDesignStorage.getDesign(changed).pageName());
    assertEquals(List.of("nl" + changed + "_p"), newsletterDesignStorage.getPageNames(changed, NewsletterPageState.PENDING));
    assertNull(newsletterDesignStorage.getDesign(locked).pageName());
  }

  @Test
  public void testSwapOfAPageWithoutPendingRecordIsRefusedInItsTransaction() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long id = newsletter(0, null, null, false);

    var refused = swapOf(id, null, 0, now);
    assertThrows(IllegalStateException.class, () -> swap(refused));
    restartTransaction();
    assertNull(newsletterDesignStorage.getDesign(id).pageName());
  }

  @Test
  public void testTheNodeIsRecordedAndAPendingPageRecordDeletedOnTheEngine() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long id = newsletter(0, null, null, false);
    inTransaction(() -> newsletterDesignStorage.insertPendingPage(id, "nl" + id + "_p", now));
    inTransaction(() -> newsletterDesignStorage.insertPendingPage(id, "nl" + id + "_q", now));
    assertTrue(swap(swapOf(id, null, 0, now)));

    newsletterDesignWriter.setNodeId(id, 77L);
    assertTrue(newsletterDesignWriter.deletePendingPage("nl" + id + "_q"));
    assertFalse(newsletterDesignWriter.deletePendingPage("nl" + id + "_q"));
    assertFalse("a current page is no pending one", newsletterDesignWriter.deletePendingPage("nl" + id + "_p"));
    restartTransaction();
    assertEquals(77L, newsletterDesignStorage.getDesign(id).nodeId());
    assertEquals(List.of("nl" + id + "_p"), newsletterDesignStorage.getPageNames(id, NewsletterPageState.CURRENT));
    assertEquals(List.of(), newsletterDesignStorage.getPageNames(id, NewsletterPageState.PENDING));
  }

  /**
   * Inside the writer's transaction, a failure after the swap's deciding
   * update rolls that update back: the newsletter keeps its page.
   */
  @Test
  public void testASwapFailingAfterItsDecidingUpdateLeavesTheDesignUnchanged() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long id = newsletter(0, null, null, false);

    var unrecorded = swapOf(id, null, 0, now);
    IllegalStateException failure = assertThrows(IllegalStateException.class, () -> newsletterDesignWriter.swapPage(unrecorded));
    assertTrue(failure.getMessage(), failure.getMessage().contains("has no record"));
    restartTransaction();
    assertNull(newsletterDesignStorage.getDesign(id).pageName());
  }

  /**
   * The writer opens the transaction the swap's statements need: kills the
   * mutant removing {@code atomic = true} from
   * {@link NewsletterDesignWriter#swapPage}, under which no swap is made at
   * all, its update statements refused outside a transaction.
   */
  @Test
  public void testTheWriterSwapsThePageInItsOwnTransaction() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long id = newsletter(0, null, null, false);
    inTransaction(() -> newsletterDesignStorage.insertPendingPage(id, "nl" + id + "_p", now));

    assertTrue(newsletterDesignWriter.swapPage(swapOf(id, null, 0, now)));
    restartTransaction();
    assertEquals("nl" + id + "_p", newsletterDesignStorage.getDesign(id).pageName());
  }

  /**
   * Two picks raced: both read the newsletter with no page, the second swaps
   * while the first has swapped and not committed (the first commits only
   * once the second waits on the row the first holds); the first one's page
   * is taken, the second refused.
   */
  @Test
  public void testTwoRacingSwapsLetOnlyTheFirstIn() throws Exception {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long id = newsletter(0, null, null, false);
    String firstPage = "nl" + id + "_first";
    String secondPage = "nl" + id + "_second";
    inTransaction(() -> newsletterDesignStorage.insertPendingPage(id, firstPage, now));
    inTransaction(() -> newsletterDesignStorage.insertPendingPage(id, secondPage, now));
    CountDownLatch firstSwapped = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    ExoContainer container = ExoContainerContext.getCurrentContainer();

    CompletableFuture<Boolean> first = CompletableFuture.supplyAsync(() -> {
      ExoContainerContext.setCurrentContainer(container);
      return new TransactionTemplate(transactionManager).execute(status -> {
        boolean swapped = newsletterDesignStorage.swapPage(new NewsletterPageSwap(id, null, 0, now.minusSeconds(7200), firstPage, 1L, List.of(), now));
        firstSwapped.countDown();
        awaitRelease(release);
        return swapped;
      });
    });
    assertTrue(firstSwapped.await(30, TimeUnit.SECONDS));
    AtomicReference<Thread> secondThread = new AtomicReference<>();
    CompletableFuture<Boolean> second = CompletableFuture.supplyAsync(() -> {
      secondThread.set(Thread.currentThread());
      ExoContainerContext.setCurrentContainer(container);
      try {
        return newsletterDesignWriter.swapPage(new NewsletterPageSwap(id, null, 0, now.minusSeconds(7200), secondPage, 2L, List.of(), now));
      } catch (RuntimeException _) {
        // A conflict the engine reports instead of waiting refuses the swap too
        return false;
      }
    });
    awaitBlocked(secondThread, second);
    release.countDown();

    assertTrue(first.get(60, TimeUnit.SECONDS));
    assertFalse(second.get(60, TimeUnit.SECONDS));
    restartTransaction();
    assertEquals(firstPage, newsletterDesignStorage.getDesign(id).pageName());
    assertEquals(List.of(secondPage), newsletterDesignStorage.getPageNames(id, NewsletterPageState.PENDING));
  }

  /**
   * Waits until the second swap waits on the row the first one holds, or has
   * ended (an engine reporting the conflict instead of waiting)
   */
  private static void awaitBlocked(AtomicReference<Thread> secondThread, CompletableFuture<Boolean> second) throws InterruptedException {
    long deadline = System.currentTimeMillis() + 30000;
    while (!second.isDone() && System.currentTimeMillis() < deadline) {
      Thread thread = secondThread.get();
      if (thread != null && (thread.getState() == Thread.State.WAITING || thread.getState() == Thread.State.TIMED_WAITING
          || thread.getState() == Thread.State.BLOCKED)) {
        return;
      }
      Thread.sleep(10); // NOSONAR polls the second swap's state
    }
    assertTrue("the second swap neither waited nor ended", second.isDone());
  }

  private static void awaitRelease(CountDownLatch release) {
    try {
      assertTrue(release.await(30, TimeUnit.SECONDS));
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }

  private NewsletterPageSwap swapOf(long id, String readPageName, int version, Instant now) {
    return new NewsletterPageSwap(id, readPageName, version, now.minusSeconds(7200), "nl" + id + "_p", 1L, List.of(), now);
  }

  private boolean swap(NewsletterPageSwap swap) {
    return new TransactionTemplate(transactionManager).execute(status -> newsletterDesignStorage.swapPage(swap));
  }

  private void inTransaction(Runnable write) {
    new TransactionTemplate(transactionManager).executeWithoutResult(status -> write.run());
  }

  private long newsletter(int version, String pageName, Instant lockedAt, boolean deleted) {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long id = newsletterDAO.save(new NewsletterEntity(null,
                                                      "Swap",
                                                      null,
                                                      "swap-" + System.nanoTime(),
                                                      NewsletterAudienceType.PUBLIC,
                                                      1L,
                                                      null,
                                                      null,
                                                      NewsletterStatus.DRAFT,
                                                      deleted,
                                                      now,
                                                      now,
                                                      pageName,
                                                      null,
                                                      null,
                                                      version,
                                                      lockedAt == null ? null : 9L,
                                                      lockedAt))
                           .getId();
    restartTransaction();
    return id;
  }

}
