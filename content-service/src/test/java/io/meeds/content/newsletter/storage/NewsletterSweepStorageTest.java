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
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import io.meeds.content.AbstractSpringConfigurationTest;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterPageState;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.entity.NewsletterEntity;
import io.meeds.content.newsletter.entity.NewsletterLiveSettingEntity;
import io.meeds.content.newsletter.entity.NewsletterPageEntity;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterDesignLock;
import io.meeds.content.newsletter.model.NewsletterLiveSetting;
import io.meeds.content.newsletter.model.NewsletterPageRecord;
import io.meeds.content.newsletter.service.NewsletterDesignWriter;

/**
 * The Sweep's statements, run by the engine: each decides in one conditional
 * statement restating what the Sweep read. The writer's methods are called
 * outside any transaction, so that each opens its own: a statement that
 * modifies is refused outside one.
 */
public class NewsletterSweepStorageTest extends AbstractSpringConfigurationTest { // NOSONAR

  private static final long          SWEEPER = 99L;

  @Autowired
  private NewsletterDesignStorage    newsletterDesignStorage;

  @Autowired
  private NewsletterDesignWriter     newsletterDesignWriter;

  @Test
  public void testThePagesPendingOrRetiredSinceBeforeTheDateAreListedOldestFirst() {
    long n1 = newsletter(2, 0L, null, null);
    long n2 = newsletter(2, 0L, null, null);
    long n3 = newsletter(2, 0L, null, null);
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    Instant dayAgo = now.minus(1, ChronoUnit.DAYS);
    long retired = page(n1, "nl1_retired", NewsletterPageState.RETIRED, dayAgo.minusSeconds(60));
    long pending = page(n1, "nl1_pending", NewsletterPageState.PENDING, dayAgo.minusSeconds(1));
    page(n1, "nl1_current", NewsletterPageState.CURRENT, dayAgo.minusSeconds(3600));
    page(n2, "nl2_young", NewsletterPageState.RETIRED, dayAgo.plusSeconds(60));
    page(n3, "nl3_now", NewsletterPageState.PENDING, dayAgo);

    List<NewsletterPageRecord> left = newsletterDesignStorage.getPagesLeftSince(dayAgo, 10);
    assertEquals(List.of(retired, pending), left.stream().map(NewsletterPageRecord::id).toList());
    assertEquals(new NewsletterPageRecord(retired, n1, "nl1_retired", NewsletterPageState.RETIRED, dayAgo.minusSeconds(60)), left.get(0));
    assertEquals("the limit", 1, newsletterDesignStorage.getPagesLeftSince(dayAgo, 1).size());
  }

  @Test
  public void testARecordLeftSinceBeforeTheDateIsDeletedOnlyWhileItStillIs() {
    long n1 = newsletter(2, 0L, null, null);
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    Instant dayAgo = now.minus(1, ChronoUnit.DAYS);
    long retired = page(n1, "nl1_retired", NewsletterPageState.RETIRED, dayAgo.minusSeconds(60));
    long current = page(n1, "nl1_current", NewsletterPageState.CURRENT, dayAgo.minusSeconds(60));
    long young = page(n1, "nl1_young", NewsletterPageState.PENDING, dayAgo.plusSeconds(60));
    long atTheDate = page(n1, "nl1_at", NewsletterPageState.PENDING, dayAgo);

    assertFalse("a current page", newsletterDesignWriter.deletePageLeftSince(current, dayAgo));
    assertFalse("a page left since after the date", newsletterDesignWriter.deletePageLeftSince(young, dayAgo));
    assertFalse("a page left at the date", newsletterDesignWriter.deletePageLeftSince(atTheDate, dayAgo));
    assertTrue(newsletterDesignWriter.deletePageLeftSince(retired, dayAgo));
    assertFalse("deleted once", newsletterDesignWriter.deletePageLeftSince(retired, dayAgo));
    restartTransaction();
    assertEquals(List.of(current, young, atTheDate), newsletterPageDAO.findAll().stream().map(NewsletterPageEntity::getId).sorted().toList());
  }

  @Test
  public void testAPageIsRecordedInAnyStateUntilItsRecordIsDeleted() {
    long n1 = newsletter(2, 0L, null, null);
    page(n1, "nl1_retired", NewsletterPageState.RETIRED, Instant.now());
    page(n1, "nl1_current", NewsletterPageState.CURRENT, Instant.now());

    assertTrue(newsletterDesignStorage.isRecordedPage("nl1_retired"));
    assertTrue(newsletterDesignStorage.isRecordedPage("nl1_current"));
    assertFalse(newsletterDesignStorage.isRecordedPage("nl1_gone"));
  }

  @Test
  public void testTheRecordedPagesAmongNamesAreReadByChunks() {
    long n1 = newsletter(2, 0L, null, null);
    page(n1, "nl1_current", NewsletterPageState.CURRENT, Instant.now());
    page(n1, "nl1_retired", NewsletterPageState.RETIRED, Instant.now());
    page(n1, "nl1_not_asked", NewsletterPageState.PENDING, Instant.now());
    List<String> names = new ArrayList<>();
    for (int i = 0; i < NewsletterDesignStorage.RECORDED_PAGES_CHUNK + 50; i++) {
      names.add("nl1_unrecorded" + i);
    }
    names.add(3, "nl1_current");
    names.add("nl1_retired");

    assertEquals(Set.of("nl1_current", "nl1_retired"), newsletterDesignStorage.getRecordedPageNames(names));
    assertTrue(newsletterDesignStorage.getRecordedPageNames(List.of()).isEmpty());
  }

  @Test
  public void testTheStoppedPublicationsAreTheOddVersionsWithNoLockInForce() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    Instant staleBefore = now.minusSeconds(7200);
    long free = newsletter(3, 0L, null, null);
    long stale = newsletter(5, 7L, "opening-a", staleBefore.minusSeconds(1));
    newsletter(3, 7L, "opening-b", staleBefore);
    newsletter(2, 0L, null, null);
    newsletter(4, 7L, "opening-c", staleBefore.minusSeconds(1));

    List<NewsletterDesign> stopped = newsletterDesignStorage.getStoppedPublications(staleBefore, 10);
    assertEquals(List.of(free, stale), stopped.stream().map(NewsletterDesign::newsletterId).toList());
    assertEquals(5, stopped.get(1).designVersion());
    assertEquals(1, newsletterDesignStorage.getStoppedPublications(staleBefore, 1).size());
  }

  @Test
  public void testAStoppedPublicationEndsOnTheOddVersionReadWithTheLiveNamesRewritten() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    Instant staleBefore = now.minusSeconds(7200);
    long id = newsletter(5, 7L, "opening-a", staleBefore.minusSeconds(1));
    newsletterLiveSettingDAO.saveAndFlush(new NewsletterLiveSettingEntity(null, id, "imagePortlet", "previous"));
    newsletterLiveSettingDAO.saveAndFlush(new NewsletterLiveSettingEntity(null, id, "imagePortlet", "drafted"));
    restartTransaction();
    List<NewsletterLiveSetting> live = List.of(new NewsletterLiveSetting("imagePortlet", "previous"),
                                               new NewsletterLiveSetting("contentBlock", "block"),
                                               new NewsletterLiveSetting("contentBlock", "block"));

    assertFalse("another version than the one read", newsletterDesignWriter.endStoppedPublication(read(id, 3), staleBefore, live));
    assertFalse("another page than the one read",
                newsletterDesignWriter.endStoppedPublication(onPage(read(id, 5), "nl0_picked"), staleBefore, live));
    assertTrue(newsletterDesignWriter.endStoppedPublication(read(id, 5), staleBefore, live));
    restartTransaction();
    assertEquals(6, newsletterDesignStorage.getDesign(id).designVersion());
    assertEquals(List.of(new NewsletterLiveSetting("imagePortlet", "previous"), new NewsletterLiveSetting("contentBlock", "block")),
                 newsletterDesignStorage.getLiveSettings(id));
    assertFalse("ended once", newsletterDesignWriter.endStoppedPublication(read(id, 5), staleBefore, live));
  }

  @Test
  public void testAPublicationIsNotEndedByTheSweepWhileALockIsInForceOrOnAnEvenVersion() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    Instant staleBefore = now.minusSeconds(7200);
    long held = newsletter(5, 7L, "opening-a", staleBefore);
    long even = newsletter(4, 0L, null, null);
    newsletterLiveSettingDAO.saveAndFlush(new NewsletterLiveSettingEntity(null, held, "imagePortlet", "kept"));
    restartTransaction();

    assertFalse("a lock in force", newsletterDesignWriter.endStoppedPublication(read(held, 5), staleBefore, List.of()));
    assertFalse("an even version", newsletterDesignWriter.endStoppedPublication(read(even, 4), staleBefore, List.of()));
    restartTransaction();
    assertEquals(5, newsletterDesignStorage.getDesign(held).designVersion());
    assertEquals(4, newsletterDesignStorage.getDesign(even).designVersion());
    assertEquals(List.of(new NewsletterLiveSetting("imagePortlet", "kept")), newsletterDesignStorage.getLiveSettings(held));
  }

  @Test
  public void testTheSweepTakesAFreeLockWhileItIsStillFree() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    Instant staleBefore = now.minusSeconds(7200);
    long id = newsletter(2, 0L, null, null);
    NewsletterDesign read = newsletterDesignStorage.getDesign(id);

    assertTrue(newsletterDesignWriter.sweepLock(read, staleBefore, SWEEPER, "sweep-a", now));
    restartTransaction();
    NewsletterDesign swept = newsletterDesignStorage.getDesign(id);
    assertEquals(SWEEPER, swept.designLockedBy());
    assertEquals("sweep-a", swept.designOpening());
    assertEquals(now, swept.designLockedAt());
    assertFalse("no longer free", newsletterDesignWriter.sweepLock(read, staleBefore, SWEEPER, "sweep-b", now));
  }

  @Test
  public void testTheSweepTakesAStaleLockOnlyAsRead() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    Instant staleBefore = now.minusSeconds(7200);
    Instant lockedAt = staleBefore.minusSeconds(1);
    long id = newsletter(2, 7L, "opening-a", lockedAt);
    NewsletterDesign read = newsletterDesignStorage.getDesign(id);

    assertFalse("another holder",
                newsletterDesignWriter.sweepLock(withLock(read, 8L, "opening-a", lockedAt), staleBefore, SWEEPER, "sweep-a", now));
    assertFalse("another opening",
                newsletterDesignWriter.sweepLock(withLock(read, 7L, "opening-b", lockedAt), staleBefore, SWEEPER, "sweep-a", now));
    assertFalse("another date",
                newsletterDesignWriter.sweepLock(withLock(read, 7L, "opening-a", lockedAt.minusSeconds(1)), staleBefore, SWEEPER, "sweep-a", now));
    assertFalse("read as free", newsletterDesignWriter.sweepLock(withLock(read, 0L, null, null), staleBefore, SWEEPER, "sweep-a", now));
    assertFalse("a lock neither free nor whole",
                newsletterDesignWriter.sweepLock(withLock(read, 7L, null, lockedAt), staleBefore, SWEEPER, "sweep-a", now));
    restartTransaction();
    assertEquals("opening-a", newsletterDesignStorage.getDesign(id).designOpening());

    assertTrue(newsletterDesignWriter.sweepLock(read, staleBefore, SWEEPER, "sweep-a", now));
    restartTransaction();
    NewsletterDesign swept = newsletterDesignStorage.getDesign(id);
    assertEquals(SWEEPER, swept.designLockedBy());
    assertEquals("sweep-a", swept.designOpening());
    assertTrue(swept.isLockedBySweep(staleBefore));
  }

  /**
   * The opening the Sweep builds fits the lock's column, as stored by the
   * engine: kills the mutant building it from the whole UUID, which the
   * column refuses, so that no draft would ever be swept
   */
  @Test
  public void testTheSweepsOwnOpeningFitsTheLocksColumn() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long id = newsletter(2, 0L, null, null);
    String opening = NewsletterDesign.newSweepOpening();

    assertEquals(NewsletterDesign.OPENING_LENGTH, opening.length());
    assertTrue(newsletterDesignWriter.sweepLock(newsletterDesignStorage.getDesign(id), now.minusSeconds(7200), SWEEPER, opening, now));
    restartTransaction();
    assertEquals(opening, newsletterDesignStorage.getDesign(id).designOpening());
    assertTrue(newsletterDesignStorage.getDesign(id).isLockedBySweep(now.minusSeconds(7200)));
    assertTrue(newsletterDesignWriter.releaseDesign(id, SWEEPER, opening));
  }

  @Test
  public void testTheSweepNeverTakesALockInForce() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    Instant staleBefore = now.minusSeconds(7200);
    long id = newsletter(2, 7L, "opening-a", staleBefore);
    NewsletterDesign read = newsletterDesignStorage.getDesign(id);

    assertFalse(newsletterDesignWriter.sweepLock(read, staleBefore, SWEEPER, "sweep-a", now));
    restartTransaction();
    assertEquals(7L, newsletterDesignStorage.getDesign(id).designLockedBy());
  }

  @Test
  public void testTheSweepReleasesTheLockItTookOnItsOwnOpening() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    long id = newsletter(2, 0L, null, null);
    assertTrue(newsletterDesignWriter.sweepLock(newsletterDesignStorage.getDesign(id), now.minusSeconds(7200), SWEEPER, "sweep-a", now));

    assertTrue(newsletterDesignWriter.releaseDesign(id, SWEEPER, "sweep-a"));
    restartTransaction();
    assertNull(newsletterDesignStorage.getDesign(id).designOpening());
  }

  @Test
  public void testNoOpeningTakesTheSweepsLockInForceEvenAsTheIdentityTheSweepHoldsItAs() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    Instant staleBefore = now.minusSeconds(7200);
    long id = newsletter(2, 0L, null, null);
    assertTrue(newsletterDesignWriter.sweepLock(newsletterDesignStorage.getDesign(id), staleBefore, SWEEPER, "sweep-a", now));

    assertFalse(newsletterDesignWriter.openDesign(new NewsletterDesignLock(id, "nl0_current", SWEEPER, "opening-x", null, staleBefore, now)));
    restartTransaction();
    assertEquals("sweep-a", newsletterDesignStorage.getDesign(id).designOpening());

    // Its own lock under an opening of its own, any identity takes again
    long own = newsletter(2, SWEEPER, "opening-y", now);
    assertTrue(newsletterDesignWriter.openDesign(new NewsletterDesignLock(own, "nl0_current", SWEEPER, "opening-z", null, staleBefore, now)));
    // The Sweep's lock once stale, anyone takes
    long stale = newsletter(2, SWEEPER, "sweep-b", staleBefore.minusSeconds(1));
    assertTrue(newsletterDesignWriter.openDesign(new NewsletterDesignLock(stale, "nl0_current", SWEEPER, "opening-w", null, staleBefore, now)));
  }

  private NewsletterDesign read(long id, int version) {
    return withVersion(newsletterDesignStorage.getDesign(id), version);
  }

  private NewsletterDesign withVersion(NewsletterDesign design, int version) {
    return new NewsletterDesign(design.newsletterId(),
                                design.pageName(),
                                design.nodeId(),
                                design.templateId(),
                                version,
                                design.designLockedBy(),
                                design.designLockedAt(),
                                design.designOpening(),
                                design.designDraftedVersion());
  }

  private NewsletterDesign onPage(NewsletterDesign design, String pageName) {
    return new NewsletterDesign(design.newsletterId(),
                                pageName,
                                design.nodeId(),
                                design.templateId(),
                                design.designVersion(),
                                design.designLockedBy(),
                                design.designLockedAt(),
                                design.designOpening(),
                                design.designDraftedVersion());
  }

  private NewsletterDesign withLock(NewsletterDesign design, long lockedBy, String opening, Instant lockedAt) {
    return new NewsletterDesign(design.newsletterId(),
                                design.pageName(),
                                design.nodeId(),
                                design.templateId(),
                                design.designVersion(),
                                lockedBy,
                                lockedAt,
                                opening,
                                design.designDraftedVersion());
  }

  private long page(long newsletterId, String pageName, NewsletterPageState state, Instant since) {
    long id = newsletterPageDAO.saveAndFlush(new NewsletterPageEntity(null, newsletterId, pageName, state, since)).getId();
    restartTransaction();
    return id;
  }

  private long newsletter(int version, long lockedBy, String opening, Instant lockedAt) {
    Instant created = Instant.now().truncatedTo(ChronoUnit.MILLIS).minusSeconds(86400);
    long id = newsletterDAO.save(new NewsletterEntity(null,
                                                      "Sweep",
                                                      null,
                                                      "sweep-" + System.nanoTime(),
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
                                                      lockedBy == 0 ? null : lockedBy,
                                                      lockedAt,
                                                      opening,
                                                      lockedBy == 0 ? null : version - version % 2))
                           .getId();
    restartTransaction();
    return id;
  }

}
