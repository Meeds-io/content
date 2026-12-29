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
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;

import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import io.meeds.content.AbstractSpringConfigurationTest;
import io.meeds.content.newsletter.constant.CampaignItemAccess;
import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.entity.NewsletterCampaignAudienceEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignItemEntity;
import io.meeds.content.newsletter.entity.NewsletterEntity;
import io.meeds.content.newsletter.entity.NewsletterManagingSpaceEntity;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterReader;

/**
 * Who is listed which newsletters and which sent campaigns, on the test
 * database the changelog created.
 */
public class NewsletterListsStorageTest extends AbstractSpringConfigurationTest {

  private static final LocalDate              DATE     = LocalDate.of(2026, 12, 24);

  private static final long                   MANAGER  = 7;

  private static final List<NewsletterAudienceKind> INTERNAL = List.of(NewsletterAudienceKind.INTERNAL, NewsletterAudienceKind.ALL_USERS);

  /** Someone the platform knows and nothing more */
  private static final NewsletterReader       ANYONE   = new NewsletterReader(false, List.of(), 0, INTERNAL, List.of(), List.of(), false);

  @Autowired
  private NewsletterStorage                   newsletterStorage;

  private int                                 suffix;

  @Test
  public void testACampaignIsReadByWhomItsAudienceNames() {
    long id = newsletter("Weekly", 0);
    long all = campaign(id, NewsletterAudienceKind.ALL_USERS, null);
    long internal = campaign(id, NewsletterAudienceKind.INTERNAL, null);
    long guests = campaign(id, NewsletterAudienceKind.GUESTS, null);
    long group = campaign(id, NewsletterAudienceKind.GROUP, "/platform/finance");
    long space = campaign(id, NewsletterAudienceKind.SPACE, "5");
    long open = campaign(id, NewsletterAudienceKind.PUBLIC, null);

    assertRead(ANYONE, open, internal, all);
    assertRead(new NewsletterReader(false, List.of(), 0, List.of(NewsletterAudienceKind.GUESTS), List.of(), List.of(), false), open, guests);
    assertRead(new NewsletterReader(false, List.of(), 0, INTERNAL, List.of("/platform/finance"), List.of(5L), false), open, space, group, internal, all);
    assertRead(new NewsletterReader(false, List.of(), 0, INTERNAL, List.of("5"), List.of(55L), true), open, internal, all);
    assertRead(new NewsletterReader(true, List.of(), 0, List.of(NewsletterAudienceKind.PUBLIC), List.of(), List.of(), false),
               open, space, group, guests, internal, all);
    assertEquals(Map.of(id, 3L), newsletterStorage.countReadableCampaigns(ANYONE, List.of(id, id + 1000)));
    assertTrue(newsletterStorage.countReadableCampaigns(ANYONE, List.of()).isEmpty());
  }

  /** The email was not sent to them either: the list names no campaign whose content they can't open */
  @Test
  public void testACampaignThatListsAContentAReaderCantOpenIsNotListedToThem() {
    long id = newsletter("Weekly", 0);
    long open = campaign(id, NewsletterAudienceKind.ALL_USERS, null);
    item(open, CampaignItemAccess.ALL_USERS, 0);
    long inSpace = campaign(id, NewsletterAudienceKind.ALL_USERS, null);
    item(inSpace, CampaignItemAccess.ALL_USERS, 0);
    item(inSpace, CampaignItemAccess.SPACE, 5);
    long closed = campaign(id, NewsletterAudienceKind.ALL_USERS, null);
    item(closed, CampaignItemAccess.NO_USER, 0);
    long publicOne = campaign(id, NewsletterAudienceKind.PUBLIC, null);
    item(publicOne, CampaignItemAccess.NO_USER, 0);

    assertRead(ANYONE, publicOne, open);
    assertRead(new NewsletterReader(false, List.of(), 0, INTERNAL, List.of(), List.of(5L), false), publicOne, inSpace, open);
    assertRead(new NewsletterReader(false, List.of(), 0, INTERNAL, List.of(), List.of(), true), publicOne, inSpace, open);
    assertRead(new NewsletterReader(true, List.of(), 0, List.of(NewsletterAudienceKind.PUBLIC), List.of(), List.of(), true),
               publicOne, closed, inSpace, open);
  }

  @Test
  public void testAManagerReadsTheCampaignsOfTheirNewslettersEvenDeleted() {
    long ofSpaces = newsletter("Of spaces", 0, 4, 5);
    long ofNone = newsletter("Of none", 0);
    long ofManager = newsletter("Public", MANAGER);
    long sent = campaign(ofSpaces, NewsletterAudienceKind.GUESTS, null);
    campaign(ofNone, NewsletterAudienceKind.GUESTS, null);
    long ofPublic = campaign(ofManager, NewsletterAudienceKind.GUESTS, null);

    NewsletterReader spacesManager = new NewsletterReader(false, List.of(4L, 5L), 0, INTERNAL, List.of(), List.of(), false);
    assertRead(spacesManager, sent);
    assertRead(new NewsletterReader(false, List.of(4L), MANAGER, INTERNAL, List.of(), List.of(), false), ofPublic);
    assertEquals(List.of(4L, 5L), newsletterStorage.getManagingSpaceIdsOfCampaigns().stream().sorted().toList());
    List<Long> ids = List.of(ofSpaces, ofNone, ofManager);
    assertEquals(List.of(ofSpaces), newsletterStorage.getManagedNewsletterIds(ids, List.of(4L, 5L), 0));
    assertEquals(List.of(ofManager), newsletterStorage.getManagedNewsletterIds(ids, List.of(), MANAGER));
    assertTrue(newsletterStorage.getManagedNewsletterIds(List.of(), List.of(4L), MANAGER).isEmpty());

    NewsletterEntity deleted = newsletterDAO.findById(ofSpaces).orElseThrow();
    deleted.setDeleted(true);
    newsletterDAO.save(deleted);
    restartTransaction();
    assertRead(spacesManager, sent);
    // Still theirs: they delete the campaigns it keeps
    assertEquals(List.of(ofSpaces), newsletterStorage.getManagedNewsletterIds(ids, List.of(4L, 5L), 0));
    assertTrue(newsletterStorage.getNewslettersById(ids).get(ofSpaces).deleted());
  }

  @Test
  public void testOnlySentCampaignsAreListedNewestFirstByPages() {
    long id = newsletter("Weekly", 0);
    long second = campaign(id, CampaignKind.CAMPAIGN, CampaignStatus.SENT, DATE, NewsletterAudienceKind.ALL_USERS, null);
    long oldest = campaign(id, CampaignKind.CAMPAIGN, CampaignStatus.SENT, DATE.minusDays(1), NewsletterAudienceKind.ALL_USERS, null);
    long first = campaign(id, CampaignKind.CAMPAIGN, CampaignStatus.SENT, DATE, NewsletterAudienceKind.ALL_USERS, null);
    for (CampaignStatus status : CampaignStatus.values()) {
      if (status != CampaignStatus.SENT) {
        campaign(id, CampaignKind.CAMPAIGN, status, DATE, NewsletterAudienceKind.ALL_USERS, null);
      }
    }
    campaign(id, CampaignKind.TEST, CampaignStatus.SENT, null, NewsletterAudienceKind.ALL_USERS, null);

    assertRead(ANYONE, first, second, oldest);
    assertEquals(List.of(second), ids(newsletterStorage.getReadableCampaigns(ANYONE, "", 1, 1)));
    assertEquals(Map.of(first, List.of(new NewsletterAudience(NewsletterAudienceKind.ALL_USERS, null))),
                 newsletterStorage.getCampaignAudiences(List.of(first)));
    assertTrue(newsletterStorage.getCampaignAudiences(List.of()).isEmpty());
  }

  /** A typed %, _ or ! is a character of the name, never a joker */
  @Test
  public void testTheSearchReadsTheNameAsTypedWhateverItsCase() {
    long percent = newsletter("Sales 100% \u00c9t\u00e9", 0, 4);
    long underscore = newsletter("sales_report!", 0, 4);
    long backslash = newsletter("Sales\\Report", 0, 4);
    long sentPercent = campaign(newsletter("Sent 100%", 0), NewsletterAudienceKind.ALL_USERS, null);
    campaign(newsletter("Sent 100", 0), NewsletterAudienceKind.ALL_USERS, null);

    assertSearch("SALES", backslash, underscore, percent);
    assertSearch(" 0% \u00e9T", percent);
    assertSearch("s_r", underscore);
    assertSearch("t!", underscore);
    assertSearch("s\\r", backslash);
    assertSearch("nothing");
    assertEquals(List.of(sentPercent), ids(newsletterStorage.getReadableCampaigns(ANYONE, "0%", 0, 10)));
  }

  @Test
  public void testANewsletterLeavesDraftsOnceItIsSentAndComesBackWhenNothingWas() {
    long id = newsletter("Weekly", 0, 4);
    campaign(id, CampaignKind.TEST, CampaignStatus.SENT, null, NewsletterAudienceKind.ALL_USERS, null);
    campaign(id, CampaignKind.CAMPAIGN, CampaignStatus.SKIPPED, DATE, NewsletterAudienceKind.ALL_USERS, null);
    campaign(id, CampaignKind.CAMPAIGN, CampaignStatus.CANCELLED, DATE, NewsletterAudienceKind.ALL_USERS, null);
    assertSearch(null, id);

    for (CampaignStatus status : List.of(CampaignStatus.PREPARING, CampaignStatus.SENDING, CampaignStatus.SENT)) {
      long campaignId = campaign(id, CampaignKind.CAMPAIGN, status, DATE, NewsletterAudienceKind.ALL_USERS, null);
      assertSearch(null);
      newsletterCampaignAudienceDAO.deleteAll();
      newsletterCampaignDAO.deleteById(campaignId);
      restartTransaction();
      assertSearch(null, id);
    }

    campaign(id, NewsletterAudienceKind.ALL_USERS, null);
    NewsletterEntity scheduled = newsletterDAO.findById(id).orElseThrow();
    scheduled.setStatus(NewsletterStatus.SCHEDULED);
    newsletterDAO.save(scheduled);
    restartTransaction();
    assertEquals(1, newsletterStorage.getNewsletters(NewsletterStatus.SCHEDULED, "week", 0, 10).size());
    assertEquals(1, newsletterStorage.getManagedNewsletters(NewsletterStatus.SCHEDULED, "week", List.of(4L), 0, 0, 10).size());
  }

  /** The first campaign of a newsletter is the only one that names its managers */
  @Test
  public void testAManagerOutsideTheAudienceReadsTheFirstCampaignWhileItIsSent() {
    long id = newsletter("Starting", 0, 7);
    String address = newsletterDAO.findById(id).orElseThrow().getAddress();
    campaign(id, CampaignKind.CAMPAIGN, CampaignStatus.PREPARING, DATE.minusDays(1), NewsletterAudienceKind.GUESTS, null);
    assertTrue(newsletterStorage.getManagingSpaceIdsOfCampaigns().isEmpty());

    long sending = campaign(id, CampaignKind.CAMPAIGN, CampaignStatus.SENDING, DATE, NewsletterAudienceKind.GUESTS, null);
    assertEquals(List.of(7L), newsletterStorage.getManagingSpaceIdsOfCampaigns());
    NewsletterReader manager = new NewsletterReader(false, List.of(7L), 0, INTERNAL, List.of(), List.of(), false);
    assertEquals(List.of(sending), ids(newsletterStorage.getReadableCampaigns(manager, address)));
    assertTrue(newsletterStorage.getReadableCampaigns(ANYONE, address).isEmpty());
    assertRead(manager);
  }

  /** Its first emails link to the page while the others leave */
  @Test
  public void testTheCampaignsOfAnAddressAreReadFromTheStartOfTheirSendingByTheSameRule() {
    long id = newsletter("Weekly", 0);
    String address = newsletterDAO.findById(id).orElseThrow().getAddress();
    long open = campaign(id, NewsletterAudienceKind.PUBLIC, null);
    long inSpace = campaign(id, NewsletterAudienceKind.ALL_USERS, null);
    item(inSpace, CampaignItemAccess.SPACE, 5);
    long latest = campaign(id, CampaignKind.CAMPAIGN, CampaignStatus.SENDING, DATE.plusDays(1), NewsletterAudienceKind.ALL_USERS, null);
    long oldest = campaign(id, CampaignKind.CAMPAIGN, CampaignStatus.SENT, DATE.minusDays(1), NewsletterAudienceKind.ALL_USERS, null);
    for (CampaignStatus status : CampaignStatus.values()) {
      if (status != CampaignStatus.SENT && status != CampaignStatus.SENDING) {
        campaign(id, CampaignKind.CAMPAIGN, status, DATE, NewsletterAudienceKind.PUBLIC, null);
      }
    }
    campaign(id, CampaignKind.TEST, CampaignStatus.SENT, null, NewsletterAudienceKind.PUBLIC, null);
    campaign(newsletter("Other", 0), NewsletterAudienceKind.PUBLIC, null);

    NewsletterReader visitor = new NewsletterReader(false, List.of(), 0, List.of(NewsletterAudienceKind.PUBLIC), List.of(), List.of(), false);
    assertEquals(List.of(open), ids(newsletterStorage.getReadableCampaigns(visitor, address)));
    assertEquals(List.of(latest, open, oldest), ids(newsletterStorage.getReadableCampaigns(ANYONE, address)));
    NewsletterReader member = new NewsletterReader(false, List.of(), 0, INTERNAL, List.of(), List.of(5L), false);
    assertEquals(List.of(latest, inSpace, open, oldest), ids(newsletterStorage.getReadableCampaigns(member, address)));
    assertTrue(newsletterStorage.getReadableCampaigns(ANYONE, "unknown").isEmpty());
  }

  private void assertSearch(String query, long... ids) {
    List<Long> expected = LongStream.of(ids).boxed().sorted().toList();
    assertEquals(expected, newsletterStorage.getNewsletters(NewsletterStatus.DRAFT, query, 0, 10).stream().map(Newsletter::id).sorted().toList());
    assertEquals(expected,
                 newsletterStorage.getManagedNewsletters(NewsletterStatus.DRAFT, query, List.of(4L), 0, 0, 10).stream().map(Newsletter::id).sorted().toList());
  }

  private void assertRead(NewsletterReader reader, Long... ids) {
    assertEquals(List.of(ids), ids(newsletterStorage.getReadableCampaigns(reader, null, 0, 20)));
  }

  private static List<Long> ids(List<NewsletterCampaign> campaigns) {
    return campaigns.stream().map(NewsletterCampaign::id).toList();
  }

  private long newsletter(String name, long publicManagerId, long... managingSpaceIds) {
    NewsletterEntity newsletter = new NewsletterEntity();
    newsletter.setName(name);
    newsletter.setEmailSubject("Weekly");
    newsletter.setAddress("lists-" + ++suffix);
    newsletter.setAudienceType(publicManagerId > 0 ? NewsletterAudienceType.PUBLIC : NewsletterAudienceType.SPACES);
    newsletter.setPublicManagerId(publicManagerId > 0 ? publicManagerId : null);
    newsletter.setCreatorId(1L);
    newsletter.setStatus(NewsletterStatus.DRAFT);
    newsletter.setCreatedDate(Instant.now());
    newsletter.setUpdatedDate(Instant.now());
    long id = newsletterDAO.save(newsletter).getId();
    for (long spaceId : managingSpaceIds) {
      newsletterManagingSpaceDAO.save(new NewsletterManagingSpaceEntity(null, id, spaceId));
    }
    restartTransaction();
    return id;
  }

  private long campaign(long newsletterId, NewsletterAudienceKind kind, String reference) {
    return campaign(newsletterId, CampaignKind.CAMPAIGN, CampaignStatus.SENT, DATE, kind, reference);
  }

  private long campaign(long newsletterId, CampaignKind campaignKind, CampaignStatus status, LocalDate date, NewsletterAudienceKind kind, String reference) {
    NewsletterCampaignEntity campaign = new NewsletterCampaignEntity();
    campaign.setNewsletterId(newsletterId);
    campaign.setKind(campaignKind);
    campaign.setCampaignDate(date);
    campaign.setDateSuffix(++suffix);
    campaign.setRequestId("request-" + suffix);
    campaign.setStatus(status);
    campaign.setCreatedDate(Instant.now());
    long id = newsletterCampaignDAO.save(campaign).getId();
    newsletterCampaignAudienceDAO.save(new NewsletterCampaignAudienceEntity(null, id, kind, reference));
    restartTransaction();
    return id;
  }

  private void item(long campaignId, CampaignItemAccess access, long spaceId) {
    newsletterCampaignItemDAO.save(new NewsletterCampaignItemEntity(null, campaignId, "news", "item-" + ++suffix, access.ordinal(), spaceId, false, null, null, false));
    restartTransaction();
  }

}
