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
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import io.meeds.content.newsletter.constant.DeliveryStatus;
import io.meeds.content.newsletter.model.NewsletterAddressedEmail;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterDelivery;
import io.meeds.content.newsletter.model.NewsletterDeliveryBatch;
import io.meeds.content.newsletter.model.NewsletterNarrowing;
import io.meeds.content.newsletter.model.NewsletterRecipientPage;
import io.meeds.content.newsletter.model.NewsletterRecipientCheck;
import io.meeds.content.newsletter.model.NewsletterResolution;
import io.meeds.content.newsletter.model.NewsletterSending;
import io.meeds.content.newsletter.storage.NewsletterDeliveryStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;
import io.meeds.content.newsletter.util.NewsletterPropertyUtils;

import jakarta.annotation.PreDestroy;

/**
 * Sends the campaigns: their recipients are listed page by page, then their
 * emails leave batch by batch, one batch at a time across the cluster. The
 * mail job claims the work, and this node's one sender thread does it: the
 * job never waits on the mail server.
 */
@Service
@Profile("layout")
public class NewsletterSenderService {

  /** How many emails leave at most at each run of the mail job */
  public static final String        BATCH_SIZE_PROPERTY   = "meeds.newsletter.mail.batchSize";

  /** How many times an email that can't be sent is tried */
  public static final String        MAX_ATTEMPTS_PROPERTY = "meeds.newsletter.mail.maxAttempts";

  /** A claim older than that is a stopped node's */
  static final Duration             CLAIM_LIFE            = Duration.ofMinutes(10);

  private static final int          DEFAULT_BATCH_SIZE    = 300;

  private static final int          DEFAULT_MAX_ATTEMPTS  = 3;

  /** The most campaigns or interrupted deliveries one run ends */
  private static final int          RUN_LIMIT             = 1000;

  /** How long one turn lists recipients: the batches of other campaigns wait meanwhile */
  private static final Duration     LISTING_TURN          = Duration.ofMinutes(5);

  private static final long         SHUTDOWN_GRACE        = 10;

  private static final Log          LOG                   = ExoLogger.getLogger(NewsletterSenderService.class);

  @Autowired
  private NewsletterStorage         newsletterStorage;

  @Autowired
  private NewsletterDeliveryStorage newsletterDeliveryStorage;

  @Autowired
  private NewsletterDeliveryWriter  newsletterDeliveryWriter;

  @Autowired
  private NewsletterCampaignWriter  newsletterCampaignWriter;

  @Autowired
  private NewsletterRecipientReader newsletterRecipientReader;

  @Autowired
  private NewsletterDeliveryChecker newsletterDeliveryChecker;

  @Autowired
  private NewsletterMailSender      newsletterMailSender;

  @Autowired
  private NewsletterNotificationService newsletterNotificationService;

  @Autowired
  private NewsletterRequestRunner   newsletterRequestRunner;

  @Autowired
  private Environment               environment;

  /** Whether this node's sender thread has a turn to do */
  private final AtomicBoolean       busy                  = new AtomicBoolean();

  private ThreadPoolExecutor        executor;

  /**
   * One run of the mail job: what a stopped node held is taken back, the
   * campaigns whose recipients are all done with are ended, then one turn is
   * claimed and handed to this node's sender thread, unless it has one.
   */
  public void runScheduled() {
    Instant claim = now();
    Instant staleBefore = claim.minus(CLAIM_LIFE);
    turn(() -> newsletterDeliveryWriter.recover(staleBefore, RUN_LIMIT), "the deliveries of stopped nodes");
    turn(this::endDeliveredCampaigns, "the end of the campaigns sent");
    if (busy.compareAndSet(false, true)) {
      boolean[] handed = new boolean[1];
      try {
        turn(() -> handed[0] = handOver(claim, staleBefore), "the next recipients or emails");
      } finally {
        if (!handed[0]) {
          busy.set(false);
        }
      }
    }
  }

  @PreDestroy
  public synchronized void shutdown() throws InterruptedException {
    if (executor != null) {
      executor.shutdown();
      if (!executor.awaitTermination(SHUTDOWN_GRACE, TimeUnit.SECONDS)) {
        executor.shutdownNow();
      }
    }
  }

  void restartTransaction() {
    RequestLifeCycle.restartTransaction();
  }

  Instant now() {
    // A database may keep a date to the second: a claim is found by its own
    return Instant.now().truncatedTo(ChronoUnit.SECONDS);
  }

  /**
   * Lists a campaign's recipients from where its listing stands. A listing
   * that fails keeps its claim until it is stale, so that it holds back no
   * other campaign.
   */
  void list(NewsletterResolution resolution) {
    Instant end = now().plus(LISTING_TURN);
    Map<String, SortedSet<String>> members = new HashMap<>();
    try {
      List<NewsletterAudience> audience = newsletterRequestRunner.call(() -> newsletterStorage.getCampaignAudience(resolution.campaignId()));
      NewsletterResolution current = resolution;
      while (now().isBefore(end)) {
        String from = current.resolvedUntil();
        NewsletterRecipientPage page = newsletterRequestRunner.call(() -> newsletterRecipientReader.read(resolution.newsletterId(), audience, resolution.lastEmailId(), from, members));
        if (!newsletterDeliveryWriter.addRecipients(current, page.next(), page.type(), page.recipientIds(), page.last()) || page.last()) {
          return;
        }
        current = new NewsletterResolution(resolution.campaignId(), resolution.newsletterId(), resolution.lastEmailId(), page.next(), resolution.claim());
      }
      newsletterDeliveryWriter.releaseResolution(current);
    } catch (Throwable e) { // NOSONAR an Error too leaves the listing to a next turn
      LOG.warn("The recipients of newsletter campaign {} can't be listed, they will be again", resolution.campaignId(), e);
    }
  }

  void send(NewsletterDeliveryBatch batch) {
    batch.deliveries()
         .stream()
         .collect(Collectors.groupingBy(NewsletterDelivery::campaignId, LinkedHashMap::new, Collectors.toList()))
         .forEach((campaignId, deliveries) -> send(campaignId, deliveries, batch.claim()));
  }

  private void send(long campaignId, List<NewsletterDelivery> deliveries, Instant claim) {
    NewsletterSending sending;
    try {
      NewsletterNarrowing narrowing = newsletterRequestRunner.call(() -> newsletterDeliveryChecker.readNarrowing(campaignId));
      if (!narrowing.isEmpty()) {
        newsletterDeliveryWriter.narrow(campaignId, narrowing.items(), narrowing.closed(), narrowing.readers());
      }
      sending = newsletterRequestRunner.call(() -> newsletterDeliveryChecker.readSending(campaignId));
    } catch (Throwable e) { // NOSONAR an Error too leaves the deliveries to a next attempt
      LOG.warn("The contents of newsletter campaign {} can't be read again, its emails will be tried again", campaignId, e);
      failAttempts(deliveries, DeliveryStatus.CLAIMED, claim);
      return;
    }
    deliveries.forEach(delivery -> send(delivery, sending, claim));
  }

  private void send(NewsletterDelivery delivery, NewsletterSending sending, Instant claim) {
    DeliveryStatus status = DeliveryStatus.CLAIMED;
    Instant held = claim;
    try {
      NewsletterRecipientCheck check = sending == null ? null
                                                       : newsletterRequestRunner.call(() -> newsletterDeliveryChecker.check(delivery, sending));
      if (check != null && check.username() != null && newsletterDeliveryWriter.markNotified(delivery.id(), claim)) {
        notifyOnsite(delivery, check.username(), sending);
      }
      NewsletterAddressedEmail email = check == null ? null : check.email();
      if (email == null) {
        newsletterDeliveryWriter.skip(delivery, claim);
        return;
      }
      Instant start = now();
      if (!newsletterDeliveryWriter.startSending(delivery.id(), claim, start)) {
        // Taken back meanwhile: whoever holds it now sends it
        return;
      }
      status = DeliveryStatus.SENDING;
      held = start;
      newsletterRequestRunner.call(() -> {
        newsletterMailSender.send(email);
        return null;
      });
    } catch (Throwable e) { // NOSONAR an Error too keeps the campaign from no other recipient
      LOG.warn("The email of newsletter delivery {} can't be sent", delivery.id(), e);
      failAttempts(List.of(delivery), status, held);
      return;
    }
    markSent(delivery, held);
  }

  /** Handed once: a notification that can't be is lost, and never keeps the email from leaving */
  private void notifyOnsite(NewsletterDelivery delivery, String username, NewsletterSending sending) {
    try {
      newsletterRequestRunner.call(() -> {
        newsletterNotificationService.notifyCampaign(username, sending.name(), sending.pagePath());
        return null;
      });
    } catch (Throwable e) { // NOSONAR an Error too leaves the email to its sending
      LOG.warn("The user of newsletter delivery {} can't be notified onsite", delivery.id(), e);
    }
  }

  /** The email left: an end that can't be recorded never sends it again */
  private void markSent(NewsletterDelivery delivery, Instant start) {
    try {
      newsletterDeliveryWriter.markSent(delivery, start);
    } catch (RuntimeException e) {
      LOG.warn("Newsletter delivery {} was sent and can't be recorded as such", delivery.id(), e);
    }
  }

  private void failAttempts(List<NewsletterDelivery> deliveries, DeliveryStatus from, Instant claim) {
    try {
      newsletterDeliveryWriter.failAttempts(deliveries,
                                            from,
                                            claim,
                                            NewsletterPropertyUtils.getNumber(environment,
                                                                              MAX_ATTEMPTS_PROPERTY,
                                                                              DEFAULT_MAX_ATTEMPTS,
                                                                              NewsletterPropertyUtils.MAX_NUMBER));
    } catch (RuntimeException e) {
      LOG.warn("The failed attempts of {} newsletter deliveries can't be recorded, their claim ends in {}", deliveries.size(), CLAIM_LIFE, e);
    }
  }

  private void endDeliveredCampaigns() {
    newsletterDeliveryStorage.getDeliveredCampaigns(RUN_LIMIT).forEach(newsletterCampaignWriter::markSent);
  }

  /**
   * @return whether this node's sender thread took a turn: recipients to list
   *         first, else emails to send
   */
  private boolean handOver(Instant claim, Instant staleBefore) {
    NewsletterResolution resolution = newsletterDeliveryWriter.takeResolution(claim, staleBefore);
    if (resolution != null) {
      return execute(() -> list(resolution), () -> newsletterDeliveryWriter.releaseResolution(resolution));
    }
    int batchSize = NewsletterPropertyUtils.getNumber(environment, BATCH_SIZE_PROPERTY, DEFAULT_BATCH_SIZE, NewsletterPropertyUtils.MAX_NUMBER);
    NewsletterDeliveryBatch batch = newsletterDeliveryWriter.claimBatch(batchSize, claim, staleBefore);
    return !batch.deliveries().isEmpty() && execute(() -> send(batch), () -> newsletterDeliveryWriter.release(batch.deliveries(), claim));
  }

  /** @param giveBack what is run when this node stops and takes no turn any more */
  private boolean execute(Runnable work, Runnable giveBack) {
    try {
      getExecutor().execute(() -> {
        try {
          work.run();
          newsletterRequestRunner.call(() -> {
            endDeliveredCampaigns();
            return null;
          });
        } catch (Throwable e) { // NOSONAR an Error too ends this turn only
          LOG.warn("A turn of the newsletters' sender ended early, the next one goes on", e);
        } finally {
          busy.set(false);
        }
      });
      return true;
    } catch (RuntimeException e) {
      LOG.debug("This node's newsletter sender takes no turn any more", e);
      giveBack.run();
      return false;
    }
  }

  private void turn(Runnable work, String what) {
    try {
      work.run();
    } catch (RuntimeException e) {
      LOG.warn("The newsletters' mail job left {} to its next run", what, e);
    } finally {
      restartTransaction();
    }
  }

  private synchronized ThreadPoolExecutor getExecutor() {
    if (executor == null) {
      executor = new ThreadPoolExecutor(1, 1, 60, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), task -> {
        Thread thread = new Thread(task, "newsletter-sender");
        thread.setDaemon(true);
        return thread;
      });
      executor.allowCoreThreadTimeOut(true);
    }
    return executor;
  }

}
