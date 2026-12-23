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

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import io.meeds.content.newsletter.constant.NewsletterPageState;
import io.meeds.content.newsletter.dao.NewsletterDAO;
import io.meeds.content.newsletter.dao.NewsletterLiveSettingDAO;
import io.meeds.content.newsletter.dao.NewsletterPageDAO;
import io.meeds.content.newsletter.entity.NewsletterEntity;
import io.meeds.content.newsletter.entity.NewsletterLiveSettingEntity;
import io.meeds.content.newsletter.entity.NewsletterPageEntity;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterDesignLock;
import io.meeds.content.newsletter.model.NewsletterLiveSetting;
import io.meeds.content.newsletter.model.NewsletterPageRecord;
import io.meeds.content.newsletter.model.NewsletterPageSwap;
import io.meeds.content.newsletter.model.NewsletterPublication;

/**
 * Reads and writes a newsletter's design: its pages, the settings its live
 * page names, its design version and lock.
 */
@Component
public class NewsletterDesignStorage {

  /** How many page names one read of their records names at most */
  static final int                              RECORDED_PAGES_CHUNK = 500;

  /** The states of a page the Sweep deletes once they are a day old */
  private static final Set<NewsletterPageState> LEFT_PAGE_STATES = Set.of(NewsletterPageState.PENDING, NewsletterPageState.RETIRED);

  @Autowired
  private NewsletterDAO            newsletterDAO;

  @Autowired
  private NewsletterPageDAO        newsletterPageDAO;

  @Autowired
  private NewsletterLiveSettingDAO newsletterLiveSettingDAO;

  /**
   * @param  newsletterId the newsletter
   * @return              its design, null when it does not exist
   */
  public NewsletterDesign getDesign(long newsletterId) {
    return newsletterDAO.findById(newsletterId).map(NewsletterDesignStorage::toDesign).orElse(null);
  }

  /**
   * @param  newsletterId the newsletter
   * @return              its design's version as stored now, odd while a Save
   *                      publishes, -1 when it does not exist
   */
  public int getDesignVersion(long newsletterId) {
    Integer version = newsletterDAO.findDesignVersion(newsletterId);
    return version == null ? -1 : version;
  }

  /**
   * @param  newsletterId the newsletter
   * @param  state        a page state
   * @return              the names of its pages in that state, oldest first
   */
  public List<String> getPageNames(long newsletterId, NewsletterPageState state) {
    return newsletterPageDAO.findByNewsletterIdAndStateOrderByIdAsc(newsletterId, state)
                            .stream()
                            .map(NewsletterPageEntity::getPageName)
                            .toList();
  }

  /**
   * @param  newsletterId the newsletter
   * @return              the settings its live page's windows name
   */
  public List<NewsletterLiveSetting> getLiveSettings(long newsletterId) {
    return newsletterLiveSettingDAO.findByNewsletterIdOrderByIdAsc(newsletterId)
                                   .stream()
                                   .map(entity -> new NewsletterLiveSetting(entity.getSettingType(), entity.getSettingName()))
                                   .toList();
  }

  /**
   * @param  newsletterId a newsletter
   * @param  settingType  a setting's type
   * @param  settingName  a setting's name
   * @return              whether a window of the newsletter's live page names
   *                      that setting
   */
  public boolean isLiveSetting(long newsletterId, String settingType, String settingName) {
    return newsletterLiveSettingDAO.existsByNewsletterIdAndSettingTypeAndSettingName(newsletterId, settingType, settingName);
  }

  public void insertPendingPage(long newsletterId, String pageName, Instant now) {
    newsletterPageDAO.saveAndFlush(new NewsletterPageEntity(null, newsletterId, pageName, NewsletterPageState.PENDING, now));
  }

  /**
   * @return whether the pending page's record was there to delete
   */
  public boolean deletePendingPage(String pageName) {
    return newsletterPageDAO.deleteInState(pageName, NewsletterPageState.PENDING) > 0;
  }

  /**
   * A template pick's swap, in the caller's transaction: the deciding
   * conditional update first, then the pages' states and the record of live
   * names, replaced
   *
   * @return whether the page was swapped in: false when the design is not as
   *         the pick read it, or a lock is in force
   */
  public boolean swapPage(NewsletterPageSwap swap) {
    int swapped = newsletterDAO.swapPage(swap.newsletterId(),
                                         swap.pageName(),
                                         swap.templateId(),
                                         swap.readDesignVersion(),
                                         swap.readPageName() == null ? "" : swap.readPageName(),
                                         swap.lockStaleBefore(),
                                         swap.now());
    if (swapped == 0) {
      return false;
    }
    newsletterPageDAO.changeStateOfNewsletter(swap.newsletterId(), NewsletterPageState.CURRENT, NewsletterPageState.RETIRED, swap.now());
    if (newsletterPageDAO.changeStateOfPage(swap.pageName(), NewsletterPageState.PENDING, NewsletterPageState.CURRENT, swap.now()) != 1) {
      throw new IllegalStateException(String.format("The pending page %s has no record", swap.pageName()));
    }
    newsletterLiveSettingDAO.deleteOfNewsletter(swap.newsletterId());
    newsletterLiveSettingDAO.saveAllAndFlush(swap.liveSettings()
                                                 .stream()
                                                 .map(setting -> new NewsletterLiveSettingEntity(null,
                                                                                                swap.newsletterId(),
                                                                                                setting.settingType(),
                                                                                                setting.settingName()))
                                                 .toList());
    return true;
  }

  public void setNodeId(long newsletterId, long nodeId) {
    newsletterDAO.setNodeId(newsletterId, nodeId);
  }

  /**
   * An opening's lock, in the caller's transaction
   *
   * @return whether the lock was taken: false when another manager's lock is
   *         in force and its take-over is not confirmed for its opening, when
   *         a publication runs, when the newsletter is deleted or has no
   *         design, or when its design is no longer the page the opening read
   */
  public boolean openDesign(NewsletterDesignLock lock) {
    return newsletterDAO.openDesign(lock.newsletterId(),
                                    lock.pageName(),
                                    lock.identityId(),
                                    lock.opening(),
                                    lock.takeOverOpening(),
                                    lock.staleBefore(),
                                    lock.now()) > 0;
  }

  /**
   * @return whether the lock was released: false when it no longer names that
   *         identity and that opening
   */
  public boolean releaseDesign(long newsletterId, long identityId, String opening) {
    return newsletterDAO.releaseDesign(newsletterId, identityId, opening) > 0;
  }

  /**
   * @param  before a date
   * @param  limit  the most records returned
   * @return        the records of pages pending or retired since before that
   *                date, oldest first
   */
  public List<NewsletterPageRecord> getPagesLeftSince(Instant before, int limit) {
    return newsletterPageDAO.findInStatesSince(LEFT_PAGE_STATES, before, PageRequest.of(0, limit))
                            .stream()
                            .map(entity -> new NewsletterPageRecord(entity.getId(),
                                                                    entity.getNewsletterId(),
                                                                    entity.getPageName(),
                                                                    entity.getState(),
                                                                    entity.getSince()))
                            .toList();
  }

  /**
   * @return whether the record was deleted: only while its page is still
   *         pending or retired since before that date
   */
  public boolean deletePageLeftSince(long recordId, Instant before) {
    return newsletterPageDAO.deleteInStatesSince(recordId, LEFT_PAGE_STATES, before) > 0;
  }

  /**
   * @param  pageName a page of the module's site
   * @return          whether a newsletter records that page, in any state
   */
  public boolean isRecordedPage(String pageName) {
    return newsletterPageDAO.existsByPageName(pageName);
  }

  /**
   * @param  pageNames pages of the module's site
   * @return           those a newsletter records, in any state, read by
   *                   chunks of {@value #RECORDED_PAGES_CHUNK} names
   */
  public Set<String> getRecordedPageNames(List<String> pageNames) {
    Set<String> recorded = new HashSet<>();
    for (int i = 0; i < pageNames.size(); i += RECORDED_PAGES_CHUNK) {
      recorded.addAll(newsletterPageDAO.findRecordedPageNames(pageNames.subList(i, Math.min(pageNames.size(), i + RECORDED_PAGES_CHUNK))));
    }
    return recorded;
  }

  /**
   * @param  staleBefore a lock taken or renewed before this date is no longer
   *                       in force
   * @param  limit       the most designs returned
   * @return             the designs whose version is odd while no lock is in
   *                     force: a publication that stopped
   */
  public List<NewsletterDesign> getStoppedPublications(Instant staleBefore, int limit) {
    return newsletterDAO.findStoppedPublications(staleBefore, PageRequest.of(0, limit))
                        .stream()
                        .map(NewsletterDesignStorage::toDesign)
                        .toList();
  }

  /**
   * Ends a publication that stopped, in the caller's transaction: the design
   * version made even while it is still the odd one read, on the page read,
   * and no lock is in force, then the record of live names rewritten with
   * the given ones
   *
   * @param  read         the design as read: its page and its odd version
   * @param  liveSettings the settings the page's windows name, as stored
   * @return              whether the publication was ended
   */
  public boolean endStoppedPublication(NewsletterDesign read, Instant staleBefore, List<NewsletterLiveSetting> liveSettings) {
    long newsletterId = read.newsletterId();
    int oddVersion = read.designVersion();
    if (newsletterDAO.endStoppedPublication(newsletterId, read.pageName(), oddVersion, oddVersion + 1, staleBefore) == 0) {
      return false;
    }
    newsletterLiveSettingDAO.deleteOfNewsletter(newsletterId);
    newsletterLiveSettingDAO.saveAllAndFlush(liveSettings.stream().distinct().map(setting -> toEntity(newsletterId, setting)).toList());
    return true;
  }

  /**
   * Takes a design lock that is not in force for the Sweep, under its own
   * opening, while it is still as read: free, or naming the holder, the
   * opening and the date read
   *
   * @param  read        the design as read
   * @param  staleBefore a lock taken or renewed before this date is no longer
   *                       in force
   * @param  sweeperId   the identity the Sweep takes the lock as
   * @param  opening     the Sweep's opening
   * @param  now         the Sweep's date
   * @return             whether the Sweep took the lock
   */
  public boolean sweepLock(NewsletterDesign read, Instant staleBefore, long sweeperId, String opening, Instant now) {
    if (read.designLockedBy() == 0 && read.designLockedAt() == null && read.designOpening() == null) {
      return newsletterDAO.sweepFreeLock(read.newsletterId(), sweeperId, opening, now) > 0;
    }
    // A lock read neither free nor whole matches no stored lock
    return newsletterDAO.sweepStaleLock(read.newsletterId(),
                                        read.designLockedBy(),
                                        read.designOpening(),
                                        read.designLockedAt(),
                                        staleBefore,
                                        sweeperId,
                                        opening,
                                        now) > 0;
  }

  /**
   * A Save's first write, in the caller's transaction: the deciding
   * conditional update first, then the draft's names added to the record of
   * live names, so that none stays writable once a live window names it
   *
   * @return whether the publication started: false when the design or its
   *         lock is no longer as the Save read them
   */
  public boolean startPublication(NewsletterPublication publication) {
    int started = newsletterDAO.startPublication(publication.newsletterId(),
                                                 publication.identityId(),
                                                 publication.opening(),
                                                 publication.version(),
                                                 publication.publishingVersion(),
                                                 publication.staleBefore(),
                                                 publication.now());
    if (started == 0) {
      return false;
    }
    List<NewsletterLiveSettingEntity> added =
                                            publication.liveSettings()
                                                       .stream()
                                                       .filter(setting -> !isLiveSetting(publication.newsletterId(),
                                                                                         setting.settingType(),
                                                                                         setting.settingName()))
                                                       .distinct()
                                                       .map(setting -> toEntity(publication.newsletterId(), setting))
                                                       .toList();
    newsletterLiveSettingDAO.saveAllAndFlush(added);
    return true;
  }

  /**
   * A Save's last write, in the caller's transaction: the deciding
   * conditional update first, then the record of live names reduced to the
   * names the published page uses
   *
   * @return whether the publication ended: false when the design is not on
   *         the odd version the publication ran under, or the lock no longer
   *         names the saver and the opening
   */
  public boolean endPublication(NewsletterPublication publication) {
    int ended = newsletterDAO.endPublication(publication.newsletterId(),
                                             publication.identityId(),
                                             publication.opening(),
                                             publication.publishingVersion(),
                                             publication.publishingVersion() + 1,
                                             publication.now());
    if (ended == 0) {
      return false;
    }
    newsletterLiveSettingDAO.deleteOfNewsletter(publication.newsletterId());
    newsletterLiveSettingDAO.saveAllAndFlush(publication.liveSettings()
                                                        .stream()
                                                        .distinct()
                                                        .map(setting -> toEntity(publication.newsletterId(), setting))
                                                        .toList());
    return true;
  }

  private static NewsletterLiveSettingEntity toEntity(long newsletterId, NewsletterLiveSetting setting) {
    return new NewsletterLiveSettingEntity(null, newsletterId, setting.settingType(), setting.settingName());
  }

  private static NewsletterDesign toDesign(NewsletterEntity entity) {
    return new NewsletterDesign(entity.getId(),
                                entity.getPageName(),
                                toId(entity.getNodeId()),
                                toId(entity.getTemplateId()),
                                entity.getDesignVersion(),
                                toId(entity.getDesignLockedBy()),
                                entity.getDesignLockedAt(),
                                entity.getDesignOpening(),
                                entity.getDesignDraftedVersion() == null ? 0 : entity.getDesignDraftedVersion());
  }

  private static long toId(Long id) {
    return id == null ? 0 : id;
  }

}
