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
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import io.meeds.common.ContainerTransactional;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterCampaignWrite;
import io.meeds.content.newsletter.model.NewsletterSchedule;
import io.meeds.content.newsletter.model.NewsletterWrite;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;
import io.meeds.content.newsletter.util.NewsletterAddressUtils;

/**
 * Writes a newsletter in one transaction: every row of a save is written, or
 * none. It is a bean of its own so that {@link NewsletterService} runs a
 * refused creation, or a refused deletion with its campaigns, again in a new
 * transaction.
 */
@Component
public class NewsletterWriter {

  /** How many addresses made from one name are read before giving up. */
  static final int          MAX_ADDRESS_RANK = 1000;

  @Autowired
  private NewsletterCampaignStorage newsletterCampaignStorage;

  @Autowired
  private NewsletterStorage newsletterStorage;

  /**
   * @param  write the checked save
   * @return       the created newsletter, null when the name's first thousand
   *               addresses are all taken
   */
  @ContainerTransactional(atomic = true)
  public Newsletter create(NewsletterWrite write) {
    return createNewsletter(write, Instant.now());
  }

  /**
   * @param  newsletterId the newsletter
   * @param  write        the checked save
   * @return              the updated newsletter, null when it does not exist
   *                      or is deleted
   */
  @ContainerTransactional(atomic = true)
  public Newsletter update(long newsletterId, NewsletterWrite write) {
    return updateNewsletter(newsletterId, write, Instant.now());
  }

  /**
   * Saves a newsletter and its schedule together, or writes nothing
   *
   * @param  newsletterId                      the newsletter
   * @param  write                             the checked save
   * @param  schedule                          the schedule, its time to the
   *                                             minute
   * @param  firstRun                          the first occurrence of that
   *                                             schedule saved now
   * @param  schedulable                       whether the newsletter can be
   *                                             scheduled, asked of it as
   *                                             this save leaves it
   * @return                                   the scheduled newsletter, null
   *                                           when it does not exist or is
   *                                           deleted
   * @throws NewsletterNotSchedulableException when the saved newsletter can't
   *                                             be scheduled: nothing of the
   *                                             save is kept
   */
  @ContainerTransactional(atomic = true)
  public Newsletter updateAndSchedule(long newsletterId,
                                      NewsletterWrite write,
                                      NewsletterSchedule schedule,
                                      Instant firstRun,
                                      Predicate<Newsletter> schedulable) {
    return updateAndScheduleNewsletter(newsletterId, write, schedule, firstRun, schedulable, Instant.now());
  }

  /**
   * Deletes a newsletter and cancels its campaigns being prepared or waiting
   * for an approval, with the records of their pictures, or writes nothing
   *
   * @param  newsletterId    the newsletter
   * @param  deleteCampaigns whether the campaigns it has sent are deleted
   *                           with it; one still being sent is kept either
   *                           way
   * @return                 whether it was deleted, false when it does not
   *                         exist or was deleted already, with the pictures'
   *                         files, which nothing serves any more
   */
  @ContainerTransactional(atomic = true)
  public NewsletterCampaignWrite delete(long newsletterId, boolean deleteCampaigns) {
    return deleteNewsletter(newsletterId, deleteCampaigns, Instant.now());
  }

  /**
   * The newsletter takes the first address made from its name that is neither
   * reserved nor held by a newsletter, a deleted one included. The read comes
   * before the insert, in its transaction: an address taken in between is
   * refused by the insert.
   */
  Newsletter createNewsletter(NewsletterWrite write, Instant now) {
    String baseAddress = NewsletterAddressUtils.toBaseAddress(write.name(), now);
    for (int rank = 1; rank <= MAX_ADDRESS_RANK; rank++) {
      String address = NewsletterAddressUtils.toCandidate(baseAddress, rank);
      if (!NewsletterAddressUtils.isReserved(address) && !newsletterStorage.isAddressTaken(address)) {
        return newsletterStorage.createNewsletter(write, address, now);
      }
    }
    return null;
  }

  Newsletter updateNewsletter(long newsletterId, NewsletterWrite write, Instant now) {
    return newsletterStorage.updateNewsletter(newsletterId, write, now);
  }

  /** The save may change who manages the newsletter: whether it can be scheduled is asked once the save is written, before the schedule is */
  Newsletter updateAndScheduleNewsletter(long newsletterId, // NOSONAR a save, a schedule and what decides between them
                                         NewsletterWrite write,
                                         NewsletterSchedule schedule,
                                         Instant firstRun,
                                         Predicate<Newsletter> schedulable,
                                         Instant now) {
    Newsletter updated = newsletterStorage.updateNewsletter(newsletterId, write, now);
    if (updated == null) {
      return null;
    } else if (!schedulable.test(updated)) {
      throw new NewsletterNotSchedulableException(String.format("Newsletter %s can't be scheduled as its save leaves it", newsletterId));
    }
    return newsletterStorage.schedule(newsletterId, schedule, firstRun, now);
  }

  /** A deleted newsletter sends nothing more: its campaigns being prepared or waiting for an approval are cancelled with it */
  NewsletterCampaignWrite deleteNewsletter(long newsletterId, boolean deleteCampaigns, Instant now) {
    if (!newsletterStorage.markDeleted(newsletterId, now)) {
      return NewsletterCampaignWrite.REFUSED;
    }
    List<Long> fileIds = new ArrayList<>(newsletterCampaignStorage.cancelUnsent(newsletterId));
    if (deleteCampaigns) {
      fileIds.addAll(newsletterCampaignStorage.deleteSentOfNewsletter(newsletterId));
    }
    return NewsletterCampaignWrite.of(fileIds);
  }

}
