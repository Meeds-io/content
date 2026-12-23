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
import io.meeds.content.newsletter.entity.NewsletterLiveSettingEntity;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterDesignLock;
import io.meeds.content.newsletter.model.NewsletterLiveSetting;
import io.meeds.content.newsletter.model.NewsletterPageSwap;
import io.meeds.content.newsletter.model.NewsletterPublication;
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
                                                                      now,
                                                                      null,
                                                                      null));
    restartTransaction();

    assertEquals(new NewsletterDesign(entity.getId(), "nl1_abc", 12L, 5L, 2, 9L, now, null, 0),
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
                                                                      null,
                                                                      null,
                                                                      null));
    restartTransaction();

    assertEquals(new NewsletterDesign(entity.getId(), null, 0L, 0L, 0, 0L, null, null, 0), newsletterDesignStorage.getDesign(entity.getId()));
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

  @Test
  public void testAnOpeningTakesAFreeLockAndNamesItsOpeningAndTheVersionDrafted() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long id = newsletter(4, "nl0_current", null, false);

    assertTrue(open(id, 7L, "opening-a", null, now));
    restartTransaction();
    NewsletterDesign design = newsletterDesignStorage.getDesign(id);
    assertEquals(7L, design.designLockedBy());
    assertEquals(now, design.designLockedAt());
    assertEquals("opening-a", design.designOpening());
    assertEquals(4, design.designDraftedVersion());
    assertEquals("the opening raises no version", 4, design.designVersion());
    assertEquals("nl0_current", design.pageName());
  }

  /**
   * Another manager's lock in force is taken only on a confirmed take-over,
   * the holder's own by each of their openings, and a lock no longer in
   * force by anyone
   */
  @Test
  public void testALockInForceIsTakenByItsHolderOrOnATakeOverAndAStaleOneByAnyone() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long locked = newsletter(2, "nl0_current", now.minusSeconds(60), false);
    long stale = newsletter(2, "nl0_current", now.minusSeconds(3 * 3600), false);

    assertFalse("another manager's lock in force", open(locked, 7L, "opening-a", null, now));
    restartTransaction();
    assertEquals(9L, newsletterDesignStorage.getDesign(locked).designLockedBy());
    assertNull(newsletterDesignStorage.getDesign(locked).designOpening());

    assertTrue("the holder's own lock", open(locked, 9L, "opening-b", null, now));
    assertTrue("the holder's next opening replaces the first", open(locked, 9L, "opening-c", null, now));
    restartTransaction();
    assertEquals("opening-c", newsletterDesignStorage.getDesign(locked).designOpening());

    assertFalse("a take-over confirmed for an opening the lock no longer names", open(locked, 7L, "opening-d", "opening-b", now));
    restartTransaction();
    assertEquals(9L, newsletterDesignStorage.getDesign(locked).designLockedBy());
    assertEquals("opening-c", newsletterDesignStorage.getDesign(locked).designOpening());

    assertTrue("a take-over confirmed for the opening the lock names", open(locked, 7L, "opening-d", "opening-c", now));
    restartTransaction();
    assertEquals(7L, newsletterDesignStorage.getDesign(locked).designLockedBy());
    assertEquals("opening-d", newsletterDesignStorage.getDesign(locked).designOpening());

    assertTrue("a lock no longer in force", open(stale, 7L, "opening-e", null, now));
    restartTransaction();
    assertEquals(7L, newsletterDesignStorage.getDesign(stale).designLockedBy());
  }

  /**
   * While a publication runs, the version is odd: no opening takes the lock,
   * free, the holder's own or on a take-over, until that lock is stale
   */
  @Test
  public void testNoOpeningTakesTheLockOnAnOddVersionUnlessItIsStale() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long free = newsletter(3, "nl0_current", null, false);
    long publishing = lockedNewsletter(3, 9L, "publishing", now.minusSeconds(60));
    long stale = newsletter(3, "nl0_current", now.minusSeconds(3 * 3600), false);

    assertFalse("a free lock on an odd version", open(free, 7L, "opening-a", null, now));
    assertFalse("the publisher's own lock", open(publishing, 9L, "opening-b", null, now));
    assertFalse("a take-over of the publisher's lock", open(publishing, 7L, "opening-c", "publishing", now));
    assertTrue("a stale lock on an odd version", open(stale, 7L, "opening-d", null, now));
    restartTransaction();
    assertEquals(0L, newsletterDesignStorage.getDesign(free).designLockedBy());
    assertEquals(9L, newsletterDesignStorage.getDesign(publishing).designLockedBy());
    assertEquals(7L, newsletterDesignStorage.getDesign(stale).designLockedBy());
    assertEquals(3, newsletterDesignStorage.getDesign(stale).designDraftedVersion());
  }

  /**
   * The lock is taken only on the page the opening read: a template pick that
   * swapped the page meanwhile refuses the opening
   */
  @Test
  public void testNoOpeningTakesTheLockOfAPageItDidNotRead() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long id = newsletter(0, "nl0_current", null, false);

    assertFalse("a page swapped since it was read", open(id, "nl0_previous", 7L, "opening-a", null, now));
    restartTransaction();
    assertEquals(0L, newsletterDesignStorage.getDesign(id).designLockedBy());

    assertTrue("the page read", open(id, "nl0_current", 7L, "opening-b", null, now));
    restartTransaction();
    assertEquals("opening-b", newsletterDesignStorage.getDesign(id).designOpening());
  }

  @Test
  public void testNoOpeningTakesTheLockOfANewsletterDeletedOrWithoutDesign() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long deleted = newsletter(0, "nl0_current", null, true);
    long withoutDesign = newsletter(0, null, null, false);

    assertFalse("a deleted newsletter", open(deleted, 7L, "opening-a", null, now));
    assertFalse("a newsletter with no page", open(withoutDesign, null, 7L, "opening-b", null, now));
    restartTransaction();
    assertEquals(0L, newsletterDesignStorage.getDesign(deleted).designLockedBy());
    assertEquals(0L, newsletterDesignStorage.getDesign(withoutDesign).designLockedBy());
  }

  /**
   * The lock is released for the opening that took it alone: neither for
   * another identity, nor once another opening replaced it
   */
  @Test
  public void testTheLockIsReleasedOnlyWhileItNamesThatIdentityAndThatOpening() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long id = newsletter(2, "nl0_current", null, false);
    assertTrue(open(id, 7L, "opening-a", null, now));

    assertFalse("another identity", newsletterDesignWriter.releaseDesign(id, 8L, "opening-a"));
    assertFalse("another opening", newsletterDesignWriter.releaseDesign(id, 7L, "opening-b"));
    restartTransaction();
    assertEquals("opening-a", newsletterDesignStorage.getDesign(id).designOpening());

    assertTrue(newsletterDesignWriter.releaseDesign(id, 7L, "opening-a"));
    restartTransaction();
    NewsletterDesign released = newsletterDesignStorage.getDesign(id);
    assertEquals(0L, released.designLockedBy());
    assertNull(released.designLockedAt());
    assertNull(released.designOpening());
    assertEquals(0, released.designDraftedVersion());
    assertEquals(2, released.designVersion());
    assertFalse("released once", newsletterDesignWriter.releaseDesign(id, 7L, "opening-a"));
  }

  /**
   * The writer opens the transaction the lock's statement needs: kills the
   * mutant removing {@code atomic = true} from
   * {@link NewsletterDesignWriter#openDesign}, under which no lock is taken
   * at all, its update statement refused outside a transaction.
   */
  @Test
  public void testTheWriterTakesTheLockInItsOwnTransaction() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long id = newsletter(0, "nl0_current", null, false);

    assertTrue(newsletterDesignWriter.openDesign(new NewsletterDesignLock(id, "nl0_current", 7L, "opening-a", null, now.minusSeconds(7200), now)));
    restartTransaction();
    assertEquals("opening-a", newsletterDesignStorage.getDesign(id).designOpening());
  }

  /**
   * Two managers open at once: the second asks for the lock while the first
   * has taken it and not committed; the first one's opening holds the lock,
   * the second is refused.
   */
  @Test
  public void testTwoRacingOpeningsLetOnlyTheFirstIn() throws Exception {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long id = newsletter(0, "nl0_current", null, false);
    CountDownLatch firstOpened = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    ExoContainer container = ExoContainerContext.getCurrentContainer();

    CompletableFuture<Boolean> first = CompletableFuture.supplyAsync(() -> {
      ExoContainerContext.setCurrentContainer(container);
      return new TransactionTemplate(transactionManager).execute(status -> {
        boolean opened = newsletterDesignStorage.openDesign(new NewsletterDesignLock(id, "nl0_current", 7L, "first", null, now.minusSeconds(7200), now));
        firstOpened.countDown();
        awaitRelease(release);
        return opened;
      });
    });
    assertTrue(firstOpened.await(30, TimeUnit.SECONDS));
    AtomicReference<Thread> secondThread = new AtomicReference<>();
    CompletableFuture<Boolean> second = CompletableFuture.supplyAsync(() -> {
      secondThread.set(Thread.currentThread());
      ExoContainerContext.setCurrentContainer(container);
      try {
        return newsletterDesignWriter.openDesign(new NewsletterDesignLock(id, "nl0_current", 8L, "second", null, now.minusSeconds(7200), now));
      } catch (RuntimeException _) {
        // A conflict the engine reports instead of waiting refuses the opening too
        return false;
      }
    });
    awaitBlocked(secondThread, second);
    release.countDown();

    assertTrue(first.get(60, TimeUnit.SECONDS));
    assertFalse(second.get(60, TimeUnit.SECONDS));
    restartTransaction();
    assertEquals(7L, newsletterDesignStorage.getDesign(id).designLockedBy());
    assertEquals("first", newsletterDesignStorage.getDesign(id).designOpening());
  }

  /**
   * Two windows of a draft that carry the same setting add one live name:
   * the engine refuses the same name twice
   */
  @Test
  public void testAPublicationRecordsOnceANameTwoWindowsOfItsDraftCarry() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long id = lockedNewsletter(4, 7L, "opening-a", now.minusSeconds(60));

    assertTrue(start(publication(id, 7L, "opening-a", 4, 5, now, "imagePortlet:twice" + id, "imagePortlet:twice" + id)));

    NewsletterLiveSetting twice = new NewsletterLiveSetting("imagePortlet", "twice" + id);
    assertEquals(1, newsletterDesignStorage.getLiveSettings(id).stream().filter(twice::equals).count());
    assertEquals(5, newsletterDesignStorage.getDesign(id).designVersion());
  }

  /**
   * A Save's first write: the version becomes odd and the lock's date is
   * renewed, the opening kept, and the draft's names join the record of live
   * names beside those the live page already uses
   */
  @Test
  public void testAPublicationStartsOnTheVersionReadUnderTheLockOfItsOpening() {
    Instant opened = Instant.now().truncatedTo(ChronoUnit.MILLIS).minusSeconds(600);
    Instant now = opened.plusSeconds(600);
    long id = lockedNewsletter(4, 7L, "opening-a", opened);
    liveSetting(id, "imagePortlet", "live" + id);

    assertTrue(start(publication(id, 7L, "opening-a", 4, 5, now, "imagePortlet:live" + id, "imagePortlet:copy" + id)));
    restartTransaction();
    NewsletterDesign design = newsletterDesignStorage.getDesign(id);
    assertEquals(5, design.designVersion());
    assertEquals(now, design.designLockedAt());
    assertEquals(7L, design.designLockedBy());
    assertEquals("opening-a", design.designOpening());
    assertEquals(4, design.designDraftedVersion());
    assertEquals(List.of(new NewsletterLiveSetting("imagePortlet", "live" + id), new NewsletterLiveSetting("imagePortlet", "copy" + id)),
                 newsletterDesignStorage.getLiveSettings(id));

    assertTrue("the next Save of the opening, on the odd version", start(publication(id, 7L, "opening-a", 5, 5, now, "imagePortlet:copy" + id)));
    restartTransaction();
    assertEquals(5, newsletterDesignStorage.getDesign(id).designVersion());
    assertEquals(2, newsletterDesignStorage.getLiveSettings(id).size());
  }

  @Test
  public void testAPublicationIsRefusedWhenTheDesignOrItsLockIsNoLongerAsRead() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long id = lockedNewsletter(4, 7L, "opening-a", now.minusSeconds(600));
    long stale = lockedNewsletter(4, 7L, "opening-a", now.minusSeconds(3 * 3600));
    long deleted = lockedNewsletter(4, 7L, "opening-a", now.minusSeconds(600));
    inTransaction(() -> newsletterDAO.markDeleted(deleted, now));
    restartTransaction();

    assertFalse("another version", start(publication(id, 7L, "opening-a", 2, 3, now, "imagePortlet:copy" + id)));
    assertFalse("another identity", start(publication(id, 8L, "opening-a", 4, 5, now, "imagePortlet:copy" + id)));
    assertFalse("another opening", start(publication(id, 7L, "opening-b", 4, 5, now, "imagePortlet:copy" + id)));
    assertFalse("a lock no longer in force", start(publication(stale, 7L, "opening-a", 4, 5, now, "imagePortlet:copy" + stale)));
    assertFalse("a deleted newsletter", start(publication(deleted, 7L, "opening-a", 4, 5, now, "imagePortlet:copy" + deleted)));
    restartTransaction();
    assertEquals(4, newsletterDesignStorage.getDesign(id).designVersion());
    assertEquals(now.minusSeconds(600), newsletterDesignStorage.getDesign(id).designLockedAt());
    assertEquals(List.of(), newsletterDesignStorage.getLiveSettings(id));
    assertEquals(4, newsletterDesignStorage.getDesign(stale).designVersion());
  }

  /**
   * A Save's last write: the version becomes even, the saver its last editor,
   * the lock is released and the record of live names keeps only the names
   * the published page uses
   */
  @Test
  public void testAPublicationEndsOnItsOddVersionAndReleasesTheLock() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long id = lockedNewsletter(5, 7L, "opening-a", now.minusSeconds(60));
    liveSetting(id, "imagePortlet", "old" + id);
    liveSetting(id, "imagePortlet", "copy" + id);

    assertTrue(end(publication(id, 7L, "opening-a", 5, 5, now, "imagePortlet:copy" + id, "notePage:block" + id)));
    restartTransaction();
    NewsletterDesign design = newsletterDesignStorage.getDesign(id);
    assertEquals(6, design.designVersion());
    assertEquals(0L, design.designLockedBy());
    assertNull(design.designLockedAt());
    assertNull(design.designOpening());
    assertEquals(0, design.designDraftedVersion());
    NewsletterEntity entity = newsletterDAO.findById(id).orElseThrow();
    assertEquals(Long.valueOf(7L), entity.getLastEditorId());
    assertEquals(now, entity.getUpdatedDate());
    assertEquals(List.of(new NewsletterLiveSetting("imagePortlet", "copy" + id), new NewsletterLiveSetting("notePage", "block" + id)),
                 newsletterDesignStorage.getLiveSettings(id));
    assertFalse("the replaced name", newsletterDesignStorage.isLiveSetting(id, "imagePortlet", "old" + id));
  }

  @Test
  public void testAPublicationEndsOnlyOnItsOddVersionForItsSaverAndOpening() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long id = lockedNewsletter(5, 7L, "opening-a", now.minusSeconds(60));
    liveSetting(id, "imagePortlet", "old" + id);

    assertFalse("another odd version", end(publication(id, 7L, "opening-a", 3, 3, now, "imagePortlet:copy" + id)));
    assertFalse("another identity", end(publication(id, 8L, "opening-a", 5, 5, now, "imagePortlet:copy" + id)));
    assertFalse("another opening", end(publication(id, 7L, "opening-b", 5, 5, now, "imagePortlet:copy" + id)));
    restartTransaction();
    assertEquals(5, newsletterDesignStorage.getDesign(id).designVersion());
    assertEquals(7L, newsletterDesignStorage.getDesign(id).designLockedBy());
    assertNull(newsletterDAO.findById(id).orElseThrow().getLastEditorId());
    assertEquals(List.of(new NewsletterLiveSetting("imagePortlet", "old" + id)), newsletterDesignStorage.getLiveSettings(id));
  }

  /**
   * Inside the writer's transaction, a record of live names the engine
   * refuses (a name another newsletter's live window holds) rolls the
   * deciding update back: the version stays as it was, even at the start,
   * odd with its lock at the end. Each fails once {@code atomic = true} is
   * removed from the writer's method, under which its statements are refused
   * outside a transaction.
   */
  @Test
  public void testAPublicationWriteFailingAfterItsDecidingUpdateLeavesTheDesignUnchanged() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long other = lockedNewsletter(0, 9L, "other", now);
    liveSetting(other, "imagePortlet", "taken" + other);
    long starting = lockedNewsletter(4, 7L, "opening-a", now.minusSeconds(60));
    long ending = lockedNewsletter(5, 7L, "opening-a", now.minusSeconds(60));

    var refusedStart = publication(starting, 7L, "opening-a", 4, 5, now, "imagePortlet:taken" + other);
    assertThrows(RuntimeException.class, () -> newsletterDesignWriter.startPublication(refusedStart));
    var refusedEnd = publication(ending, 7L, "opening-a", 5, 5, now, "imagePortlet:taken" + other);
    assertThrows(RuntimeException.class, () -> newsletterDesignWriter.endPublication(refusedEnd));
    restartTransaction();
    assertEquals(4, newsletterDesignStorage.getDesign(starting).designVersion());
    assertEquals(now.minusSeconds(60), newsletterDesignStorage.getDesign(starting).designLockedAt());
    assertEquals(5, newsletterDesignStorage.getDesign(ending).designVersion());
    assertEquals(7L, newsletterDesignStorage.getDesign(ending).designLockedBy());

    assertTrue(newsletterDesignWriter.startPublication(publication(starting, 7L, "opening-a", 4, 5, now, "imagePortlet:mine" + starting)));
    assertTrue(newsletterDesignWriter.endPublication(publication(ending, 7L, "opening-a", 5, 5, now, "imagePortlet:mine" + ending)));
    restartTransaction();
    assertEquals(5, newsletterDesignStorage.getDesign(starting).designVersion());
    assertEquals(6, newsletterDesignStorage.getDesign(ending).designVersion());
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

  private boolean open(long id, long identityId, String opening, String takeOverOpening, Instant now) {
    return open(id, "nl0_current", identityId, opening, takeOverOpening, now);
  }

  private boolean open(long id, String pageName, long identityId, String opening, String takeOverOpening, Instant now) {
    NewsletterDesignLock lock = new NewsletterDesignLock(id, pageName, identityId, opening, takeOverOpening, now.minusSeconds(7200), now);
    return new TransactionTemplate(transactionManager).execute(status -> newsletterDesignStorage.openDesign(lock));
  }

  private boolean start(NewsletterPublication publication) {
    return new TransactionTemplate(transactionManager).execute(status -> newsletterDesignStorage.startPublication(publication));
  }

  private boolean end(NewsletterPublication publication) {
    return new TransactionTemplate(transactionManager).execute(status -> newsletterDesignStorage.endPublication(publication));
  }

  /**
   * @param liveSettings the settings the draft's windows name, each as type:name
   */
  private NewsletterPublication publication(long id, long identityId, String opening, int version, int publishingVersion, Instant now,
                                            String... liveSettings) {
    return new NewsletterPublication(id,
                                     identityId,
                                     opening,
                                     version,
                                     publishingVersion,
                                     java.util.Arrays.stream(liveSettings)
                                                     .map(setting -> new NewsletterLiveSetting(setting.split(":")[0], setting.split(":")[1]))
                                                     .toList(),
                                     now.minusSeconds(7200),
                                     now);
  }

  private void liveSetting(long id, String type, String name) {
    newsletterLiveSettingDAO.saveAndFlush(new NewsletterLiveSettingEntity(null, id, type, name));
    restartTransaction();
  }

  /** A newsletter with a design, whose lock an opening holds on the version it drafted */
  private long lockedNewsletter(int version, long lockedBy, String opening, Instant lockedAt) {
    Instant created = Instant.now().truncatedTo(ChronoUnit.MILLIS).minusSeconds(86400);
    long id = newsletterDAO.save(new NewsletterEntity(null,
                                                      "Publication",
                                                      null,
                                                      "publication-" + System.nanoTime(),
                                                      NewsletterAudienceType.PUBLIC,
                                                      1L,
                                                      null,
                                                      null,
                                                      NewsletterStatus.DRAFT,
                                                      false,
                                                      created,
                                                      created,
                                                      "nl0_current",
                                                      12L,
                                                      null,
                                                      version,
                                                      lockedBy,
                                                      lockedAt,
                                                      opening,
                                                      version % 2 == 0 ? version : version - 1))
                           .getId();
    restartTransaction();
    return id;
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
                                                      lockedAt,
                                                      null,
                                                      null))
                           .getId();
    restartTransaction();
    return id;
  }

}
