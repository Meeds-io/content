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

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import io.meeds.common.ContainerTransactional;
import io.meeds.content.newsletter.constant.CampaignSkipReason;
import io.meeds.content.newsletter.constant.NewsletterContentWarning;
import io.meeds.content.newsletter.model.NewsletterCampaignItem;
import io.meeds.content.newsletter.model.NewsletterCampaignWrite;
import io.meeds.content.newsletter.model.NewsletterContentLinkReader;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;

/**
 * Moves a campaign through its preparation, its approval and its sending,
 * each move one transaction whose first statement decides it. No
 * composition, no read of what a campaign lists and no mail runs in one.
 */
@Component
public class NewsletterCampaignWriter {

  @Autowired
  private NewsletterCampaignStorage newsletterCampaignStorage;

  @Autowired
  private NewsletterStorage         newsletterStorage;

  /**
   * Stores a test with every one of its addresses, or nothing
   *
   * @return its id
   */
  @ContainerTransactional(atomic = true)
  public long createTest(long newsletterId, String requestId, long requesterId, String secret, List<String> addresses) {
    return newsletterCampaignStorage.createTest(newsletterId, requestId, requesterId, secret, addresses, Instant.now());
  }

  /**
   * Stores a campaign a manager asked for with its audience, and ends the
   * newsletter's schedule when it has one, or writes nothing
   *
   * @return its id
   */
  @ContainerTransactional(atomic = true)
  public long createCampaign(long newsletterId, String requestId, long requesterId, String secret, LocalDate date, int suffix) {
    return createRequestedCampaign(newsletterId, requestId, requesterId, secret, date, suffix, Instant.now());
  }

  @ContainerTransactional(atomic = true)
  public int claim(long id, int maxAttempts, Instant staleBefore) {
    return newsletterCampaignStorage.claim(id, maxAttempts, Instant.now(), staleBefore);
  }

  @ContainerTransactional(atomic = true)
  public void releaseClaim(long id, int attempt) {
    newsletterCampaignStorage.releaseClaim(id, attempt);
  }

  /**
   * Ends a campaign whose attempts are spent with the records of the
   * pictures an earlier composition left it, or writes nothing
   *
   * @return whether it was ended, with the pictures' files, which nothing
   *         serves any more
   */
  @ContainerTransactional(atomic = true)
  public NewsletterCampaignWrite skipSpent(long id, int maxAttempts, Instant staleBefore) {
    return newsletterCampaignStorage.skipSpent(id, maxAttempts, staleBefore);
  }

  /**
   * @return the files of its pictures, which nothing serves any more
   */
  @ContainerTransactional(atomic = true)
  public List<Long> delete(long id) {
    return newsletterCampaignStorage.delete(id);
  }

  /**
   * Freezes the composed email with its pictures and starts the sending, or
   * writes nothing
   */
  @ContainerTransactional(atomic = true)
  public NewsletterCampaignWrite startSending(long id, int attempt, int designVersion, NewsletterEmailContent email, List<Long> fileIds) {
    return newsletterCampaignStorage.startSending(id, attempt, designVersion, email, fileIds);
  }

  /**
   * Freezes the composed campaign with everything its deliveries check, or
   * writes nothing
   */
  @ContainerTransactional(atomic = true)
  public NewsletterCampaignWrite startCampaign(long id, // NOSONAR what a campaign is frozen with
                                               int attempt,
                                               int designVersion,
                                               NewsletterEmailContent email,
                                               List<Long> fileIds,
                                               List<NewsletterCampaignItem> items,
                                               List<NewsletterContentLinkReader> linkReaders,
                                               NewsletterContentWarning warning) {
    return newsletterCampaignStorage.startCampaign(id, attempt, designVersion, email, fileIds, items, linkReaders, warning);
  }

  /**
   * Freezes a scheduled campaign that waits for an approval with everything
   * its deliveries check, in place of what an earlier composition of it
   * wrote, or writes nothing
   *
   * @return whether it was frozen, with the files of the pictures of that
   *         earlier composition, which nothing serves any more
   */
  @ContainerTransactional(atomic = true)
  public NewsletterCampaignWrite holdCampaign(long id, // NOSONAR what a campaign is frozen with
                                              int attempt,
                                              int designVersion,
                                              NewsletterEmailContent email,
                                              List<Long> fileIds,
                                              List<NewsletterCampaignItem> items,
                                              List<NewsletterContentLinkReader> linkReaders,
                                              NewsletterContentWarning warning) {
    return newsletterCampaignStorage.holdCampaign(id, attempt, designVersion, email, fileIds, items, linkReaders, warning);
  }

  /**
   * Starts the sending of a campaign that waits for an approval, on the day
   * it is approved, with the numbers its emails show and without the readers
   * its content links no longer admit, or writes nothing
   *
   * @param  date          the day of the approval
   * @param  suffix        its place among the newsletter's campaigns of that
   *                         day: taken in between, the write is refused by
   *                         the database and nothing is written
   * @param  numbered      the contents its emails show numbers of, with
   *                         those numbers
   * @param  closedReaders the readers a content link's title is no longer
   *                         for
   * @return               whether it was waiting
   */
  @ContainerTransactional(atomic = true)
  public boolean approve(long id, LocalDate date, int suffix, List<NewsletterCampaignItem> numbered, List<NewsletterContentLinkReader> closedReaders) {
    return newsletterCampaignStorage.approve(id, date, suffix, numbered, closedReaders);
  }

  /**
   * Gives a campaign that waits for an approval back to its preparation
   *
   * @return whether it was waiting
   */
  @ContainerTransactional(atomic = true)
  public boolean prepareAgain(long id) {
    return newsletterCampaignStorage.prepareAgain(id);
  }

  /**
   * Cancels a campaign that waits for an approval with the records of its
   * pictures, or writes nothing
   *
   * @return whether it was waiting, with the pictures' files, which nothing
   *         serves any more
   */
  @ContainerTransactional(atomic = true)
  public NewsletterCampaignWrite cancel(long id) {
    return newsletterCampaignStorage.cancel(id);
  }

  /**
   * Deletes a sent campaign with all it holds, or writes nothing
   *
   * @return whether it was a sent campaign, with the pictures' files, which
   *         nothing serves any more
   */
  @ContainerTransactional(atomic = true)
  public NewsletterCampaignWrite deleteSent(long id) {
    return newsletterCampaignStorage.deleteSent(id);
  }

  /**
   * Ends unsent a campaign that waits for an approval nobody can give it,
   * with the records of its pictures, or writes nothing
   *
   * @return whether it was waiting, with the pictures' files, which nothing
   *         serves any more
   */
  @ContainerTransactional(atomic = true)
  public NewsletterCampaignWrite skipWaiting(long id) {
    return newsletterCampaignStorage.skipWaiting(id);
  }

  @ContainerTransactional(atomic = true)
  public boolean markSent(long id) {
    return newsletterCampaignStorage.markSent(id, Instant.now());
  }

  @ContainerTransactional(atomic = true)
  public boolean skipFailed(long id) {
    return newsletterCampaignStorage.skip(id, CampaignSkipReason.FAILED);
  }

  /**
   * Sending a scheduled newsletter now ends its schedule: its row is a draft
   * again, as its campaign is stored. The newsletter's row is written first,
   * as a schedule's claim and a deletion do: the campaign's insert reads that
   * row through its foreign key, and two sendings that both held that read
   * before asking for the write would wait on each other
   */
  long createRequestedCampaign(long newsletterId, // NOSONAR what a campaign not prepared yet is made of
                               String requestId,
                               long requesterId,
                               String secret,
                               LocalDate date,
                               int suffix,
                               Instant now) {
    newsletterStorage.unschedule(newsletterId);
    return newsletterCampaignStorage.createCampaign(newsletterId, requestId, requesterId, secret, date, suffix, now);
  }

}
