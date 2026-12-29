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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import io.meeds.content.AbstractSpringConfigurationTest;
import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.entity.NewsletterCampaignEntity;
import io.meeds.content.newsletter.entity.NewsletterEmailEntity;
import io.meeds.content.newsletter.entity.NewsletterEntity;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterEmail;
import io.meeds.content.newsletter.model.NewsletterWrite;
import io.meeds.content.newsletter.service.NewsletterWriter;

/**
 * What a save writes and what the managers' list reads, on the test database
 * the changelog created: each statement runs on its engine, each save in the
 * transaction the application gives it.
 */
public class NewsletterStorageWriteTest extends AbstractSpringConfigurationTest { // NOSONAR

  private static final long          SAVER_ID = 7;

  @Autowired
  private NewsletterStorage          newsletterStorage;

  @Autowired
  private NewsletterWriter           newsletterWriter;

  @Autowired
  private PlatformTransactionManager transactionManager;

  @Test
  public void testCreationWritesADraftWithItsAudienceManagingSpacesAndEmailAddresses() {
    Instant before = Instant.now().minusSeconds(1);
    Newsletter created = newsletterWriter.create(write("Weekly News", NewsletterAudienceType.SPACES, false, List.of(5L, 4L), "John@Example.com", "mary@example.com"));
    restartTransaction();

    Newsletter stored = newsletterStorage.getNewsletter(created.id());
    assertEquals("Weekly News", stored.name());
    assertEquals("Subject", stored.emailSubject());
    assertEquals("weekly-news", stored.address());
    assertEquals(NewsletterAudienceType.SPACES, stored.audienceType());
    assertEquals(SAVER_ID, stored.creatorId());
    assertEquals(0, stored.publicManagerId());
    assertEquals(0, stored.lastEditorId());
    assertEquals(NewsletterStatus.DRAFT, stored.status());
    assertFalse(stored.deleted());
    assertTrue(stored.createdDate().isAfter(before));
    assertEquals(stored.createdDate(), stored.updatedDate());
    assertEquals(List.of(new NewsletterAudience(NewsletterAudienceKind.SPACE, "5"), new NewsletterAudience(NewsletterAudienceKind.SPACE, "4")),
                 newsletterStorage.getAudience(created.id()));
    assertEquals(List.of(4L, 5L), newsletterStorage.getManagingSpaceIds(created.id()));
    List<NewsletterEmailEntity> emails = newsletterEmailDAO.findByNewsletterIdOrderByIdAsc(created.id());
    assertEquals(List.of("John@Example.com", "mary@example.com"), emails.stream().map(NewsletterEmailEntity::getAddress).toList());
    assertEquals(List.of("john@example.com", "mary@example.com"), emails.stream().map(NewsletterEmailEntity::getAddressLower).toList());
    assertTrue(emails.stream().noneMatch(NewsletterEmailEntity::isUnsubscribed));
  }

  @Test
  public void testASaverWhoBecomesThePublicManagerIsStoredAtCreation() {
    Newsletter created = newsletterWriter.create(write("Public news", NewsletterAudienceType.PUBLIC, true, List.of()));
    restartTransaction();

    assertEquals(SAVER_ID, newsletterStorage.getNewsletter(created.id()).publicManagerId());
  }

  @Test
  public void testASecondNewsletterOfTheSameNameTakesTheSuffixedAddressEvenAfterTheFirstIsDeleted() {
    Newsletter first = newsletterWriter.create(write("Weekly News", NewsletterAudienceType.ALL_USERS, false, List.of()));
    assertTrue(newsletterWriter.delete(first.id(), false).written());
    Newsletter second = newsletterWriter.create(write("Weekly News", NewsletterAudienceType.ALL_USERS, false, List.of()));
    Newsletter third = newsletterWriter.create(write("weekly news!", NewsletterAudienceType.ALL_USERS, false, List.of()));
    restartTransaction();

    assertEquals("weekly-news", first.address());
    assertEquals("weekly-news-2", second.address());
    assertEquals("weekly-news-3", third.address());
    assertTrue(newsletterStorage.isAddressTaken("weekly-news"));
    assertFalse(newsletterStorage.isAddressTaken("weekly-news-4"));
  }

  /**
   * The insert reaches the database inside the storage call: an address
   * another newsletter took after the read is refused there, in the
   * transaction, and not when it ends.
   */
  @Test
  public void testAnInsertOfATakenAddressIsRefusedByTheStorageCall() {
    newsletterWriter.create(write("Weekly News", NewsletterAudienceType.ALL_USERS, false, List.of()));
    NewsletterWrite write = write("Another name", NewsletterAudienceType.ALL_USERS, false, List.of());
    TransactionTemplate transaction = new TransactionTemplate(transactionManager);

    RuntimeException refusal = assertThrows(RuntimeException.class,
                                            () -> transaction.executeWithoutResult(status -> newsletterStorage.createNewsletter(write,
                                                                                                                                "weekly-news",
                                                                                                                                Instant.now())));
    assertTrue(hasConstraintViolation(refusal));
    restartTransaction();
    assertEquals(1, newsletterDAO.count());
  }

  /**
   * A save writes several rows: the newsletter, then its audience and managing
   * spaces anew, then its email addresses. One refused midway, by a reference
   * longer than its column, rolls back every row written before it, through
   * the writer's own transaction.
   */
  @Test
  public void testASaveRefusedMidwayWritesNothing() {
    Newsletter created = newsletterWriter.create(write("Weekly News", NewsletterAudienceType.SPACES, false, List.of(4L), "john@example.com"));
    restartTransaction();
    NewsletterWrite refused = new NewsletterWrite("Renamed",
                                                  "Other subject",
                                                  NewsletterAudienceType.GROUPS,
                                                  List.of(new NewsletterAudience(NewsletterAudienceKind.GROUP, "/" + "g".repeat(250))),
                                                  List.of(),
                                                  List.of("mary@example.com"),
                                                  SAVER_ID,
                                                  false);

    long createdId = created.id();
    assertThrows(RuntimeException.class, () -> newsletterWriter.update(createdId, refused));
    restartTransaction();

    Newsletter stored = newsletterStorage.getNewsletter(created.id());
    assertEquals("Weekly News", stored.name());
    assertEquals(NewsletterAudienceType.SPACES, stored.audienceType());
    assertEquals(List.of(new NewsletterAudience(NewsletterAudienceKind.SPACE, "4")), newsletterStorage.getAudience(created.id()));
    assertEquals(List.of(4L), newsletterStorage.getManagingSpaceIds(created.id()));
    assertEquals(List.of("john@example.com"), newsletterStorage.getEmails(created.id()).stream().map(NewsletterEmail::address).toList());

    NewsletterWrite refusedAtCreation = new NewsletterWrite("Refused at creation",
                                                            "Subject",
                                                            NewsletterAudienceType.GROUPS,
                                                            refused.audience(),
                                                            List.of(),
                                                            List.of(),
                                                            SAVER_ID,
                                                            false);
    assertThrows(RuntimeException.class, () -> newsletterWriter.create(refusedAtCreation));
    restartTransaction();
    assertFalse(newsletterStorage.isAddressTaken("refused-at-creation"));
  }

  @Test
  public void testASaveRewritesTheAudienceAndManagingSpacesAndKeepsWhatItDoesNotState() {
    Newsletter created = newsletterWriter.create(write("Weekly News", NewsletterAudienceType.PUBLIC, true, List.of()));
    restartTransaction();

    NewsletterWrite save = new NewsletterWrite("Monthly news",
                                               "This month",
                                               NewsletterAudienceType.SPACES,
                                               List.of(new NewsletterAudience(NewsletterAudienceKind.SPACE, "5")),
                                               List.of(5L),
                                               List.of(),
                                               99,
                                               false);
    Newsletter updated = newsletterWriter.update(created.id(), save);
    restartTransaction();

    Newsletter stored = newsletterStorage.getNewsletter(created.id());
    assertEquals(updated.id(), stored.id());
    assertEquals("Monthly news", stored.name());
    assertEquals("This month", stored.emailSubject());
    assertEquals(NewsletterAudienceType.SPACES, stored.audienceType());
    // Frozen at creation
    assertEquals("weekly-news", stored.address());
    assertEquals(SAVER_ID, stored.creatorId());
    assertEquals(created.createdDate().truncatedTo(ChronoUnit.MILLIS), stored.createdDate().truncatedTo(ChronoUnit.MILLIS));
    // Kept by a save that does not set it
    assertEquals(SAVER_ID, stored.publicManagerId());
    assertEquals(List.of(new NewsletterAudience(NewsletterAudienceKind.SPACE, "5")), newsletterStorage.getAudience(created.id()));
    assertEquals(List.of(5L), newsletterStorage.getManagingSpaceIds(created.id()));

    // The same space saved again: its row is written anew, not refused as a duplicate
    newsletterWriter.update(created.id(), save);
    newsletterWriter.update(created.id(), write("Monthly news", NewsletterAudienceType.PUBLIC, true, List.of()));
    restartTransaction();
    assertEquals(SAVER_ID, newsletterStorage.getNewsletter(created.id()).publicManagerId());
    assertTrue(newsletterStorage.getManagingSpaceIds(created.id()).isEmpty());
    assertEquals(List.of(new NewsletterAudience(NewsletterAudienceKind.PUBLIC, null)), newsletterStorage.getAudience(created.id()));
  }

  @Test
  public void testASaveKeepsTheRowOfAnAddressItStillHoldsAndNeverRemovesAnUnsubscribedOne() {
    Newsletter created = newsletterWriter.create(write("Weekly News", NewsletterAudienceType.PUBLIC, false, List.of(), "john@example.com", "mary@example.com", "paul@example.com"));
    restartTransaction();
    List<NewsletterEmail> emails = newsletterStorage.getEmails(created.id());
    long johnId = emails.get(0).id();
    NewsletterEmailEntity paul = newsletterEmailDAO.findById(emails.get(2).id()).orElseThrow();
    paul.setUnsubscribed(true);
    newsletterEmailDAO.save(paul);
    restartTransaction();

    // John kept in another case, Mary removed, Paul removed though unsubscribed, Anna added
    newsletterWriter.update(created.id(), write("Weekly News", NewsletterAudienceType.PUBLIC, false, List.of(), "JOHN@example.com", "anna@example.com"));
    restartTransaction();

    emails = newsletterStorage.getEmails(created.id());
    assertEquals(List.of("john@example.com", "paul@example.com", "anna@example.com"), emails.stream().map(NewsletterEmail::address).toList());
    assertEquals(johnId, emails.get(0).id());
    assertTrue(emails.get(1).unsubscribed());
    assertFalse(emails.get(2).unsubscribed());

    // Paul added again stays unsubscribed, on the same row
    newsletterWriter.update(created.id(), write("Weekly News", NewsletterAudienceType.PUBLIC, false, List.of(), "Paul@example.com"));
    restartTransaction();
    emails = newsletterStorage.getEmails(created.id());
    assertEquals(List.of("paul@example.com"), emails.stream().map(NewsletterEmail::address).toList());
    assertEquals(paul.getId().longValue(), emails.get(0).id());
    assertTrue(emails.get(0).unsubscribed());
    assertEquals(Map.of(), newsletterStorage.countEmails(List.of(created.id())));
  }

  /**
   * The row has several writers. A save that read the newsletter before
   * another writer committed writes its own columns only: the other writer's
   * column keeps what it committed.
   */
  @Test
  public void testAnUpdateWritesOnlyTheColumnsItChanged() {
    Newsletter created = newsletterWriter.create(write("Weekly News", NewsletterAudienceType.ALL_USERS, false, List.of()));
    restartTransaction();

    new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
      NewsletterEntity read = newsletterDAO.findById(created.id()).orElseThrow();
      assertEquals(1, newsletterDAO.markDeleted(created.id(), Instant.now()));
      read.setName("Renamed");
      newsletterDAO.saveAndFlush(read);
    });
    restartTransaction();

    Newsletter stored = newsletterStorage.getNewsletter(created.id());
    assertEquals("Renamed", stored.name());
    assertTrue(stored.deleted());
  }

  @Test
  public void testADeletionMarksTheNewsletterOnceAndASaveNoLongerFindsIt() {
    Newsletter created = newsletterWriter.create(write("Weekly News", NewsletterAudienceType.ALL_USERS, false, List.of()));
    // Each call below is a request of its own, as in the application
    restartTransaction();

    assertTrue(newsletterWriter.delete(created.id(), false).written());
    restartTransaction();
    assertFalse(newsletterWriter.delete(created.id(), false).written());
    assertFalse(newsletterWriter.delete(created.id() + 1000, false).written());
    assertNull(newsletterWriter.update(created.id(), write("Other", NewsletterAudienceType.ALL_USERS, false, List.of())));
    assertNull(newsletterWriter.update(created.id() + 1000, write("Other", NewsletterAudienceType.ALL_USERS, false, List.of())));
    restartTransaction();

    Newsletter stored = newsletterStorage.getNewsletter(created.id());
    assertNotNull(stored);
    assertTrue(stored.deleted());
    assertEquals("Weekly News", stored.name());
  }

  @Test
  public void testEveryNewsletterOfAStatusIsListedButADeletedOneTheLastChangedFirst() {
    long first = newsletterWriter.create(write("First", NewsletterAudienceType.ALL_USERS, false, List.of())).id();
    long second = newsletterWriter.create(write("Second", NewsletterAudienceType.ALL_USERS, false, List.of())).id();
    long third = newsletterWriter.create(write("Third", NewsletterAudienceType.ALL_USERS, false, List.of())).id();
    long deleted = newsletterWriter.create(write("Deleted", NewsletterAudienceType.ALL_USERS, false, List.of())).id();
    newsletterWriter.delete(deleted, false);
    setUpdatedDate(first, Instant.parse("2026-12-03T10:00:00Z"));
    setUpdatedDate(second, Instant.parse("2026-12-01T10:00:00Z"));
    setUpdatedDate(third, Instant.parse("2026-12-03T10:00:00Z"));
    restartTransaction();

    assertEquals(List.of(third, first, second), ids(newsletterStorage.getNewsletters(NewsletterStatus.DRAFT, null, 0, 10)));
    assertEquals(List.of(first, second), ids(newsletterStorage.getNewsletters(NewsletterStatus.DRAFT, null, 1, 2)));
    assertEquals(List.of(third), ids(newsletterStorage.getNewsletters(NewsletterStatus.DRAFT, null, 0, 1)));
    assertTrue(newsletterStorage.getNewsletters(NewsletterStatus.DRAFT, null, 3, 10).isEmpty());
    assertTrue(newsletterStorage.getNewsletters(NewsletterStatus.SCHEDULED, null, 0, 10).isEmpty());
  }

  @Test
  public void testAManagerIsListedTheNewslettersWhoseEveryManagingSpaceTheyManage() {
    long ofSpace4 = newsletterWriter.create(write("Of space 4", NewsletterAudienceType.SPACES, false, List.of(4L))).id();
    long ofSpaces4And5 = newsletterWriter.create(write("Of spaces 4 and 5", NewsletterAudienceType.SPACES, false, List.of(4L, 5L))).id();
    long ofSpace6 = newsletterWriter.create(write("Of space 6", NewsletterAudienceType.SPACES, false, List.of(6L))).id();
    long ofNoSpace = newsletterWriter.create(write("Of all users", NewsletterAudienceType.ALL_USERS, false, List.of())).id();
    long deleted = newsletterWriter.create(write("Deleted", NewsletterAudienceType.SPACES, false, List.of(4L))).id();
    newsletterWriter.delete(deleted, false);
    restartTransaction();

    assertEquals(List.of(ofSpace4), ids(newsletterStorage.getManagedNewsletters(NewsletterStatus.DRAFT, null, List.of(4L), 0, 0, 10)));
    assertEquals(List.of(ofSpaces4And5, ofSpace4),
                 ids(newsletterStorage.getManagedNewsletters(NewsletterStatus.DRAFT, null, List.of(4L, 5L, 9L), 0, 0, 10)));
    assertEquals(List.of(ofSpace4), ids(newsletterStorage.getManagedNewsletters(NewsletterStatus.DRAFT, null, List.of(4L, 5L), 0, 1, 10)));
    assertTrue(newsletterStorage.getManagedNewsletters(NewsletterStatus.DRAFT, null, List.of(5L), 0, 0, 10).isEmpty());
    assertTrue(newsletterStorage.getManagedNewsletters(NewsletterStatus.DRAFT, null, List.of(), 0, 0, 10).isEmpty());
    assertTrue(newsletterStorage.getManagedNewsletters(NewsletterStatus.SCHEDULED, null, List.of(4L, 5L, 6L), 0, 0, 10).isEmpty());
    assertEquals(List.of(4L, 5L, 6L), newsletterStorage.getManagingSpaceIds(NewsletterStatus.DRAFT));
    assertTrue(newsletterStorage.getManagingSpaceIds(NewsletterStatus.SCHEDULED).isEmpty());
    assertNotNull(newsletterStorage.getNewsletter(ofSpace6));
    assertNotNull(newsletterStorage.getNewsletter(ofNoSpace));
  }

  @Test
  public void testAPublicManagerIsListedTheirPublicNewslettersOnly() {
    long ofSpace4 = newsletterWriter.create(write("Of space 4", NewsletterAudienceType.SPACES, false, List.of(4L))).id();
    long publicOfSaver = newsletterWriter.create(write("Public of the saver", NewsletterAudienceType.PUBLIC, true, List.of())).id();
    newsletterWriter.create(write("Public of no one", NewsletterAudienceType.PUBLIC, false, List.of()));
    // A Public manager kept by a save to another audience counts no longer
    long noLongerPublic = newsletterWriter.create(write("No longer public", NewsletterAudienceType.PUBLIC, true, List.of())).id();
    newsletterWriter.update(noLongerPublic, write("No longer public", NewsletterAudienceType.ALL_USERS, false, List.of()));
    restartTransaction();

    assertEquals(List.of(publicOfSaver), ids(newsletterStorage.getManagedNewsletters(NewsletterStatus.DRAFT, null, List.of(), SAVER_ID, 0, 10)));
    assertEquals(List.of(publicOfSaver, ofSpace4),
                 ids(newsletterStorage.getManagedNewsletters(NewsletterStatus.DRAFT, null, List.of(4L), SAVER_ID, 0, 10)));
    assertTrue(newsletterStorage.getManagedNewsletters(NewsletterStatus.DRAFT, null, List.of(), SAVER_ID + 1, 0, 10).isEmpty());
    assertEquals(List.of(ofSpace4), ids(newsletterStorage.getManagedNewsletters(NewsletterStatus.DRAFT, null, List.of(4L), 0, 0, 10)));
  }

  @Test
  public void testAudiencesAndCountsAreReadForAPageOfNewsletters() {
    long first = newsletterWriter.create(write("First", NewsletterAudienceType.SPACES, false, List.of(4L, 5L), "john@example.com", "mary@example.com")).id();
    long second = newsletterWriter.create(write("Second", NewsletterAudienceType.ALL_USERS, false, List.of())).id();
    Instant now = Instant.now();
    newsletterCampaignDAO.save(new NewsletterCampaignEntity(null, first, CampaignKind.CAMPAIGN, LocalDate.of(2026, 12, 14), 1, "r1", CampaignStatus.SENT, now, now));
    newsletterCampaignDAO.save(new NewsletterCampaignEntity(null, first, CampaignKind.CAMPAIGN, LocalDate.of(2026, 12, 15), 1, "r2", CampaignStatus.SENT, now, now));
    newsletterCampaignDAO.save(new NewsletterCampaignEntity(null, first, CampaignKind.CAMPAIGN, LocalDate.of(2026, 12, 16), 1, "r3", CampaignStatus.PREPARING, null, now));
    newsletterCampaignDAO.save(new NewsletterCampaignEntity(null, first, CampaignKind.TEST, null, 1, "r4", CampaignStatus.SENT, now, now));
    restartTransaction();

    Map<Long, List<NewsletterAudience>> audiences = newsletterStorage.getAudiences(List.of(first, second));
    assertEquals(2, audiences.get(first).size());
    assertEquals(List.of(new NewsletterAudience(NewsletterAudienceKind.ALL_USERS, null)), audiences.get(second));
    assertEquals(Map.of(first, 2L), newsletterStorage.countEmails(List.of(first, second)));
    assertEquals(Map.of(first, 2L), newsletterStorage.countSentCampaigns(List.of(first, second)));
    assertTrue(newsletterStorage.getAudiences(List.of()).isEmpty());
    assertTrue(newsletterStorage.countEmails(List.of()).isEmpty());
    assertTrue(newsletterStorage.countSentCampaigns(List.of()).isEmpty());
  }

  private NewsletterWrite write(String name,
                                NewsletterAudienceType audienceType,
                                boolean publicManagerIsSaver,
                                List<Long> managingSpaceIds,
                                String... emailAddresses) {
    List<NewsletterAudience> audience = managingSpaceIds.isEmpty() ?
                                                                   List.of(new NewsletterAudience(NewsletterAudienceKind.valueOf(audienceType.name()), null)) :
                                                                   managingSpaceIds.stream()
                                                                                   .map(spaceId -> new NewsletterAudience(NewsletterAudienceKind.SPACE,
                                                                                                                          String.valueOf(spaceId)))
                                                                                   .toList();
    return new NewsletterWrite(name, "Subject", audienceType, audience, managingSpaceIds, List.of(emailAddresses), SAVER_ID, publicManagerIsSaver);
  }

  private boolean hasConstraintViolation(Throwable failure) {
    for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
      if (cause instanceof ConstraintViolationException) {
        return true;
      }
    }
    return false;
  }

  private void setUpdatedDate(long newsletterId, Instant updatedDate) {
    NewsletterEntity entity = newsletterDAO.findById(newsletterId).orElseThrow();
    entity.setUpdatedDate(updatedDate);
    newsletterDAO.save(entity);
  }

  private List<Long> ids(List<Newsletter> newsletters) {
    return newsletters.stream().map(Newsletter::id).toList();
  }

}
