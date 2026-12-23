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
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterDesignLock;
import io.meeds.content.newsletter.model.NewsletterLiveSetting;
import io.meeds.content.newsletter.model.NewsletterPageSwap;
import io.meeds.content.newsletter.model.NewsletterPublication;
import io.meeds.content.newsletter.storage.NewsletterDesignStorage;

/**
 * Writes a newsletter's design records, each write in its own transaction,
 * the swap's statements in one.
 */
@Component
public class NewsletterDesignWriter {

  @Autowired
  private NewsletterDesignStorage newsletterDesignStorage;

  @ContainerTransactional(atomic = true)
  public void recordPendingPage(long newsletterId, String pageName) {
    newsletterDesignStorage.insertPendingPage(newsletterId, pageName, Instant.now());
  }

  @ContainerTransactional(atomic = true)
  public boolean deletePendingPage(String pageName) {
    return newsletterDesignStorage.deletePendingPage(pageName);
  }

  /**
   * @return whether the page was swapped in, every record of the swap written
   *         together, or none
   */
  @ContainerTransactional(atomic = true)
  public boolean swapPage(NewsletterPageSwap swap) {
    return newsletterDesignStorage.swapPage(swap);
  }

  @ContainerTransactional(atomic = true)
  public void setNodeId(long newsletterId, long nodeId) {
    newsletterDesignStorage.setNodeId(newsletterId, nodeId);
  }

  /**
   * @return whether the opening took the design lock, which then names it
   *         with the design version its draft is made from
   */
  @ContainerTransactional(atomic = true)
  public boolean openDesign(NewsletterDesignLock lock) {
    return newsletterDesignStorage.openDesign(lock);
  }

  /**
   * @return whether the design lock was released: only while it names that
   *         identity and that opening
   */
  @ContainerTransactional(atomic = true)
  public boolean releaseDesign(long newsletterId, long identityId, String opening) {
    return newsletterDesignStorage.releaseDesign(newsletterId, identityId, opening);
  }

  /**
   * @return whether the publication started: the design version odd, the lock
   *         renewed and the draft's names recorded as live together, or none
   */
  @ContainerTransactional(atomic = true)
  public boolean startPublication(NewsletterPublication publication) {
    return newsletterDesignStorage.startPublication(publication);
  }

  /**
   * @return whether the publication ended: the design version even, its last
   *         editor recorded, the lock released and the record of live names
   *         reduced together, or none
   */
  @ContainerTransactional(atomic = true)
  public boolean endPublication(NewsletterPublication publication) {
    return newsletterDesignStorage.endPublication(publication);
  }

  /**
   * @return whether the record of a page pending or retired since before
   *         that date was deleted
   */
  @ContainerTransactional(atomic = true)
  public boolean deletePageLeftSince(long recordId, Instant before) {
    return newsletterDesignStorage.deletePageLeftSince(recordId, before);
  }

  /**
   * @return whether the Sweep ended a publication that stopped, on the page
   *         and the version read: the version even and the record of live
   *         names rewritten together, or none
   */
  @ContainerTransactional(atomic = true)
  public boolean endStoppedPublication(NewsletterDesign read, Instant staleBefore, List<NewsletterLiveSetting> liveSettings) {
    return newsletterDesignStorage.endStoppedPublication(read, staleBefore, liveSettings);
  }

  /**
   * @return whether the Sweep took a design lock that is not in force, as read
   */
  @ContainerTransactional(atomic = true)
  public boolean sweepLock(NewsletterDesign read, Instant staleBefore, long sweeperId, String opening, Instant now) {
    return newsletterDesignStorage.sweepLock(read, staleBefore, sweeperId, opening, now);
  }

}
