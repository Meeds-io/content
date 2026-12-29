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

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import io.meeds.content.activitylist.service.ActivityListService;
import io.meeds.content.newsletter.constant.NewsletterContentWarning;
import io.meeds.content.newsletter.constant.NewsletterMessages;
import io.meeds.content.newsletter.constant.NewsletterSendingMode;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterDetails;
import io.meeds.content.newsletter.model.NewsletterSave;
import io.meeds.content.newsletter.model.NewsletterSchedule;
import io.meeds.content.newsletter.model.NewsletterScheduledRun;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterDesignStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;
import io.meeds.content.newsletter.util.NewsletterPropertyUtils;
import io.meeds.content.newsletter.util.NewsletterScheduleUtils;

/**
 * A newsletter's recurring sending: its save from the stepper, and the two
 * works of the schedule job that follow its occurrences. One claims an
 * occurrence that is due and stores its campaign, which the job then hands to
 * the preparation as it hands any campaign: at most one campaign per
 * occurrence across a cluster, and of the occurrences missed while the
 * platform was stopped, only the latest makes one. The other, which the job
 * runs after that, tells the managers ahead of an occurrence, and warns them
 * when the newsletter is sent with no approval and its Activity Lists would
 * list nothing new or lack a selection.
 */
@Service
@Profile("layout")
public class NewsletterScheduleService {

  /** How long before an occurrence its managers are told, in minutes */
  public static final String          NOTICE_PROPERTY        = "meeds.newsletter.notice.minutes";

  /** The most newsletters one turn of the schedule job takes */
  static final int                    RUN_LIMIT              = 100;

  private static final int            DEFAULT_NOTICE_MINUTES = 60;

  private static final Log            LOG                    = ExoLogger.getLogger(NewsletterScheduleService.class);

  @Autowired
  private NewsletterService           newsletterService;

  @Autowired
  private NewsletterStorage           newsletterStorage;

  @Autowired
  private NewsletterDesignStorage     newsletterDesignStorage;

  @Autowired
  private NewsletterCampaignStorage   newsletterCampaignStorage;

  @Autowired
  private NewsletterScheduleWriter    newsletterScheduleWriter;

  @Autowired
  private NewsletterManagerNotifier   newsletterManagerNotifier;

  @Autowired
  private NewsletterCampaignService   newsletterCampaignService;

  @Autowired
  private NewsletterPictureService    newsletterPictureService;

  @Autowired
  private ActivityListService         activityListService;

  @Autowired
  private Environment                 environment;

  /**
   * Saves a newsletter and schedules it, or changes its schedule, in one
   * write. Its next occurrence is computed anew only when it had no schedule
   * or when the rule changes. Whether who answers for its content manages it
   * is checked in that write, on the newsletter as the save leaves it.
   *
   * @param  newsletterId                   the newsletter
   * @param  save                           the stepper's save
   * @param  schedule                       the schedule
   * @param  username                       the user
   * @return                                the saved newsletter, scheduled
   * @throws ObjectNotFoundException        when the user does not manage the
   *                                          newsletter
   * @throws IllegalAccessException         when the user may not save this
   *                                          audience
   * @throws NewsletterSendRefusedException when it can't be scheduled as it
   *                                          is, with its message code
   * @throws IllegalArgumentException       with the refused value's message
   *                                          code
   */
  public NewsletterDetails schedule(long newsletterId, NewsletterSave save, NewsletterSchedule schedule, String username) throws ObjectNotFoundException,
                                                                                                                      IllegalAccessException,
                                                                                                                      NewsletterSendRefusedException {
    newsletterService.getNewsletter(newsletterId, username);
    if (schedule == null || !schedule.isComplete()) {
      throw new IllegalArgumentException(NewsletterMessages.SCHEDULE_INVALID);
    }
    NewsletterDesign design = newsletterDesignStorage.getDesign(newsletterId);
    if (design == null || StringUtils.isBlank(design.pageName())) {
      throw new NewsletterSendRefusedException(NewsletterMessages.SCHEDULE_NO_DESIGN);
    }
    NewsletterSchedule rule = new NewsletterSchedule(schedule.frequency(),
                                                     schedule.day(),
                                                     schedule.time().truncatedTo(ChronoUnit.MINUTES),
                                                     schedule.mode());
    Instant firstRun = NewsletterScheduleUtils.getFirstRun(rule, Instant.now(), getZone());
    return newsletterService.scheduleNewsletter(newsletterId, save, rule, firstRun, username);
  }

  /**
   * @return the time zone the schedules' times are read in
   */
  public ZoneId getZone() {
    return activityListService.getZone();
  }

  /**
   * @return how many minutes before an occurrence its managers are told of
   *         it: the property's number, the default one when it is not a
   *         number accepted
   */
  public int getNoticeMinutes() {
    return NewsletterPropertyUtils.getNumber(environment, NOTICE_PROPERTY, DEFAULT_NOTICE_MINUTES, NewsletterPropertyUtils.MAX_NUMBER);
  }

  /**
   * The first work of a run of the schedule job: each occurrence that is due
   * is claimed with its campaign. Each has its own transaction, and a failing
   * one is left to the next run.
   */
  public void claimDueRuns() {
    Instant now = Instant.now();
    ZoneId zone = getZone();
    for (NewsletterScheduledRun due : newsletterStorage.getDueRuns(now, RUN_LIMIT)) {
      turn(() -> claim(due, now, zone), "the occurrence of newsletter " + due.newsletterId());
    }
  }

  /**
   * The managers of the newsletters whose next occurrence comes within the
   * notice's delay are told of it. Each has its own transaction, and a failing
   * one is left to the next run. A notice reads the newsletter's Activity
   * Lists, on the job's thread: the job runs it after {@link #claimDueRuns()}
   * and the hand-over of the campaigns to their preparation, so that the
   * campaigns that run claimed do not wait for it. An occurrence that run did
   * not claim (one past its bound, one whose claim failed, one that fell due
   * since) is claimed at the job's next run, after the notices and the Sweep:
   * the job never runs twice at once.
   */
  public void noticeComingRuns() {
    Instant now = Instant.now();
    Instant noticeUntil = now.plus(Duration.ofMinutes(getNoticeMinutes()));
    for (NewsletterScheduledRun planned : newsletterStorage.getRunsToNotice(now, noticeUntil, RUN_LIMIT)) {
      turn(() -> notice(planned), "the notice of newsletter " + planned.newsletterId());
    }
  }

  void restartTransaction() {
    RequestLifeCycle.restartTransaction();
  }

  /**
   * The notification leaves once the record that it does is committed, by the
   * one call that wrote it. What the Activity Lists of the newsletter would
   * list is read after that record, in no transaction, and the notification
   * carries what its managers are warned of.
   */
  private void notice(NewsletterScheduledRun planned) {
    if (newsletterScheduleWriter.markNoticed(planned.newsletterId(), planned.run())) {
      newsletterManagerNotifier.notifyRun(planned.newsletterId(), planned.run(), getContentWarning(planned));
    }
  }

  /**
   * Only a newsletter sent with no approval warns in its notice: the campaign
   * of one that waits for an approval warns the manager who approves it. The
   * mode is read at the notice's turn, as the occurrence's claim reads it: one
   * saved since the runs were listed keeps the occurrence that is planned. One
   * saved after this reading changes nothing of the notice, which is told
   * once: the claim reads the mode again for the campaign. A reading that
   * fails, the mode's included and with an Error as with an exception, leaves
   * the notice with no warning: the record that it is told is committed, and
   * nothing would tell its managers later.
   */
  private NewsletterContentWarning getContentWarning(NewsletterScheduledRun planned) {
    try {
      if (newsletterStorage.getScheduleMode(planned.newsletterId()) != NewsletterSendingMode.AUTOMATIC) {
        return null;
      }
      return newsletterCampaignService.getScheduledContentWarning(planned.newsletterId(), planned.run());
    } catch (Throwable e) { // NOSONAR an Error too must not cost its managers the notice whose record is committed
      LOG.warn("What the Activity Lists of newsletter {} would list can't be read: its managers are told of its occurrence with no warning",
               planned.newsletterId(),
               e);
      // The notification is written from a persistence context the failed reading did not touch
      restartTransaction();
      return null;
    }
  }

  /**
   * The campaign is the latest due occurrence's, dated the day it is made:
   * the day it is sent unless it waits for an approval
   */
  private void claim(NewsletterScheduledRun due, Instant now, ZoneId zone) {
    Newsletter newsletter = newsletterStorage.getNewsletter(due.newsletterId());
    if (newsletter == null) {
      return;
    }
    Instant run = NewsletterScheduleUtils.getLatestDueRun(due.schedule(), due.run(), now, zone);
    Instant nextRun = NewsletterScheduleUtils.getNextRun(due.schedule(), run, zone);
    LocalDate date = LocalDate.ofInstant(now, zone);
    long campaignId = newsletterScheduleWriter.claimRun(due.newsletterId(),
                                                        due.run(),
                                                        run,
                                                        nextRun,
                                                        newsletter.creatorId(),
                                                        newsletterPictureService.newSecret(),
                                                        date,
                                                        newsletterCampaignStorage.getNextSuffix(due.newsletterId(), date));
    if (campaignId > 0) {
      LOG.debug("Campaign {} of newsletter {} is made for its occurrence of {}", campaignId, due.newsletterId(), run);
    }
  }

  private void turn(Runnable work, String what) {
    try {
      work.run();
    } catch (RuntimeException e) {
      LOG.warn("The newsletters' schedule job left {} to its next run", what, e);
    } finally {
      restartTransaction();
    }
  }

}
