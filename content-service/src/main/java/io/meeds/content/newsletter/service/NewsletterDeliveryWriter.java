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
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import io.meeds.common.ContainerTransactional;
import io.meeds.content.newsletter.constant.DeliveryRecipientType;
import io.meeds.content.newsletter.constant.DeliveryStatus;
import io.meeds.content.newsletter.model.NewsletterCampaignItem;
import io.meeds.content.newsletter.model.NewsletterContentLinkReader;
import io.meeds.content.newsletter.model.NewsletterDelivery;
import io.meeds.content.newsletter.model.NewsletterDeliveryBatch;
import io.meeds.content.newsletter.model.NewsletterResolution;
import io.meeds.content.newsletter.storage.NewsletterDeliveryStorage;

/**
 * Lists a campaign's recipients and moves their deliveries, each move one
 * transaction. No read of the recipients and no mail runs in one.
 */
@Component
public class NewsletterDeliveryWriter {

  @Autowired
  private NewsletterDeliveryStorage newsletterDeliveryStorage;

  @ContainerTransactional(atomic = true)
  public NewsletterResolution takeResolution(Instant claim, Instant staleBefore) {
    return newsletterDeliveryStorage.takeResolution(claim, staleBefore);
  }

  @ContainerTransactional(atomic = true)
  public void releaseResolution(NewsletterResolution resolution) {
    newsletterDeliveryStorage.releaseResolution(resolution);
  }

  /**
   * Stores a page of recipients and where the listing stands, or nothing
   *
   * @param  last whether no recipient follows: the campaign's count is then
   *                stored too
   * @return      whether the listing was still the caller's
   */
  @ContainerTransactional(atomic = true)
  public boolean addRecipients(NewsletterResolution resolution, String next, DeliveryRecipientType type, List<Long> recipientIds, boolean last) {
    return storeRecipients(resolution, next, type, recipientIds, last);
  }

  @ContainerTransactional(atomic = true)
  public NewsletterDeliveryBatch claimBatch(int limit, Instant claim, Instant staleBefore) {
    return newsletterDeliveryStorage.claimBatch(limit, claim, staleBefore);
  }

  @ContainerTransactional(atomic = true)
  public void release(List<NewsletterDelivery> deliveries, Instant claim) {
    deliveries.forEach(delivery -> newsletterDeliveryStorage.release(delivery.id(), claim));
  }

  @ContainerTransactional(atomic = true)
  public boolean markNotified(long deliveryId, Instant claim) {
    return newsletterDeliveryStorage.markNotified(deliveryId, claim);
  }

  /**
   * Records and counts an unsubscription, and marks its address, or writes nothing
   *
   * @return false when the recipient is an address its newsletter no longer
   *         holds: nothing is written
   */
  @ContainerTransactional(atomic = true)
  public boolean unsubscribe(long campaignId, DeliveryRecipientType type, long recipientId) {
    return newsletterDeliveryStorage.unsubscribe(campaignId, type, recipientId, Instant.now());
  }

  @ContainerTransactional(atomic = true)
  public boolean startSending(long deliveryId, Instant claim, Instant sending) {
    return newsletterDeliveryStorage.startSending(deliveryId, claim, sending);
  }

  @ContainerTransactional(atomic = true)
  public void markSent(NewsletterDelivery delivery, Instant sending) {
    newsletterDeliveryStorage.markSent(delivery, sending);
  }

  @ContainerTransactional(atomic = true)
  public void skip(NewsletterDelivery delivery, Instant claim) {
    newsletterDeliveryStorage.skip(delivery, claim);
  }

  @ContainerTransactional(atomic = true)
  public void failAttempts(List<NewsletterDelivery> deliveries, DeliveryStatus from, Instant claim, int maxAttempts) {
    deliveries.forEach(delivery -> newsletterDeliveryStorage.failAttempt(delivery, from, claim, maxAttempts));
  }

  @ContainerTransactional(atomic = true)
  public void recover(Instant staleBefore, int limit) {
    newsletterDeliveryStorage.recover(staleBefore, limit);
  }

  /**
   * Stores what a turn read again of a campaign's contents, only narrower
   *
   * @param items   the items whose access is narrower, as read
   * @param closed  the items its email addresses no longer receive
   * @param readers the readers a content link's title is no longer for
   */
  @ContainerTransactional(atomic = true)
  public void narrow(long campaignId, List<NewsletterCampaignItem> items, List<Long> closed, List<NewsletterContentLinkReader> readers) {
    items.forEach(item -> newsletterDeliveryStorage.narrowItem(item.id(), item.access(), item.spaceId()));
    closed.forEach(newsletterDeliveryStorage::closeItemToAddresses);
    readers.forEach(reader -> newsletterDeliveryStorage.deleteLinkReader(campaignId, reader));
  }

  @ContainerTransactional(atomic = true)
  public void deleteDeliveries(long campaignId) {
    newsletterDeliveryStorage.deleteDeliveries(campaignId);
  }

  boolean storeRecipients(NewsletterResolution resolution, String next, DeliveryRecipientType type, List<Long> recipientIds, boolean last) {
    if (!newsletterDeliveryStorage.addRecipients(resolution, next, type, recipientIds)) {
      return false;
    }
    if (last) {
      newsletterDeliveryStorage.endResolution(resolution);
    }
    return true;
  }

}
