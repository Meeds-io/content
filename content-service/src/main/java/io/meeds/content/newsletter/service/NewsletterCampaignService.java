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
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.content.activitylist.service.ActivityListService;
import io.meeds.content.activitylist.util.ActivityListNumbersUtils;
import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.NewsletterContentWarning;
import io.meeds.content.newsletter.constant.NewsletterMessages;
import io.meeds.content.newsletter.constant.NewsletterSendingMode;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAddressedEmail;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterCampaignItem;
import io.meeds.content.newsletter.model.NewsletterCampaignWrite;
import io.meeds.content.newsletter.model.NewsletterComposition;
import io.meeds.content.newsletter.model.NewsletterContentLinkReader;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.model.NewsletterPreparation;
import io.meeds.content.newsletter.model.NewsletterPreparedEmail;
import io.meeds.content.newsletter.model.NewsletterTest;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterDeliveryStorage;
import io.meeds.content.newsletter.storage.NewsletterDesignStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;
import io.meeds.content.newsletter.util.NewsletterContentLinkUtils;
import io.meeds.content.newsletter.util.NewsletterEmailAddressUtils;
import io.meeds.content.newsletter.util.NewsletterEmailHtmlUtils;
import io.meeds.content.newsletter.util.NewsletterEmailSlotUtils;
import io.meeds.content.newsletter.util.NewsletterPropertyUtils;

import io.meeds.layout.model.AudienceAccess;

import jakarta.annotation.PreDestroy;

/**
 * Prepares a newsletter's campaigns and tests. The request stores one and
 * queues it; it is composed from the design as last saved and frozen on this
 * node's own threads, which send a test at once. A campaign's recipients are
 * the sender's: {@link NewsletterSenderService}.
 */
@Service
@Profile("layout")
public class NewsletterCampaignService {

  public static final String        MAX_ADDRESSES_PROPERTY  = "meeds.newsletter.test.maxAddresses";

  public static final String        THREADS_PROPERTY        = "meeds.newsletter.prepare.threads";

  /** How long all the attempts of one preparation wait for the AI introduction */
  public static final String        AI_TIMEOUT_PROPERTY     = "meeds.newsletter.ai.timeoutSeconds";

  public static final String        RETENTION_PROPERTY      = "meeds.newsletter.deliveries.retentionDays";

  static final int                  MAX_ATTEMPTS            = 3;

  /** How many times a campaign's place among those of its day is asked for */
  private static final int          MAX_SUFFIX_ATTEMPTS     = 3;

  /** The most campaigns or tests one turn of the schedule job takes */
  static final int                  RUN_LIMIT               = 100;

  private static final int          DEFAULT_AI_TIMEOUT      = 120;

  private static final int          DEFAULT_RETENTION_DAYS  = 30;

  private static final Duration     STALE_MARGIN            = Duration.ofMinutes(10);

  private static final Log          LOG                     = ExoLogger.getLogger(NewsletterCampaignService.class);

  private static final int          DEFAULT_MAX_ADDRESSES   = 10;

  private static final int          MAX_REQUEST_ID_LENGTH   = 64;

  /** How many times, a second apart, a design being published is read again */
  private static final int          MAX_PUBLICATION_READS   = 60;

  private static final long         PUBLICATION_READ_PERIOD = 1000;

  private static final long         SHUTDOWN_GRACE_SECONDS  = 10;

  @Autowired
  private NewsletterService          newsletterService;

  @Autowired
  private NewsletterRecipientsService newsletterRecipientsService;

  @Autowired
  private NewsletterRecipientReader  newsletterRecipientReader;

  @Autowired
  private NewsletterSiteService      newsletterSiteService;

  @Autowired
  private NewsletterStorage          newsletterStorage;

  @Autowired
  private NewsletterDesignStorage    newsletterDesignStorage;

  @Autowired
  private NewsletterCampaignStorage  newsletterCampaignStorage;

  @Autowired
  private NewsletterCampaignWriter   newsletterCampaignWriter;

  @Autowired
  private NewsletterDeliveryStorage  newsletterDeliveryStorage;

  @Autowired
  private NewsletterDeliveryWriter   newsletterDeliveryWriter;

  @Autowired
  private NewsletterCampaignComposer newsletterCampaignComposer;

  @Autowired
  private NewsletterManagerNotifier  newsletterManagerNotifier;

  @Autowired
  private ActivityListService        activityListService;

  @Autowired
  private NewsletterPictureService   newsletterPictureService;

  @Autowired
  private NewsletterMailSender       newsletterMailSender;

  @Autowired
  private NewsletterRequestRunner    newsletterRequestRunner;

  @Autowired
  private IdentityManager            identityManager;

  @Autowired
  private Environment                environment;

  private final Set<Long>            queued                  = ConcurrentHashMap.newKeySet();

  private final AtomicInteger        threadNumber            = new AtomicInteger();

  private ThreadPoolExecutor         executor;

  /**
   * Stores a test and queues its preparation. A request already stored is a
   * retry: it stores and sends nothing more.
   *
   * @param  newsletterId                      the newsletter
   * @param  requestId                         names the click, chosen by the
   *                                             client
   * @param  emailAddresses                    who receives the test
   * @param  username                          the requester
   * @throws ObjectNotFoundException           when the requester does not manage
   *                                             the newsletter
   * @throws NewsletterDesignConflictException when who saved the design last no
   *                                             longer manages the newsletter
   * @throws IllegalArgumentException          with the refused value's message
   *                                             code
   */
  public void sendTest(long newsletterId, String requestId, List<String> emailAddresses, String username) throws ObjectNotFoundException,
                                                                                                          NewsletterDesignConflictException {
    Newsletter newsletter = newsletterService.getNewsletter(newsletterId, username).newsletter();
    if (StringUtils.isBlank(requestId) || requestId.length() > MAX_REQUEST_ID_LENGTH) {
      throw new IllegalArgumentException(NewsletterMessages.TEST_INVALID_REQUEST);
    } else if (newsletterCampaignStorage.isRequested(newsletterId, requestId)) {
      return;
    }
    List<String> addresses = toAddresses(emailAddresses);
    if (!newsletterService.canManage(newsletterId, newsletterRecipientsService.getLastEditor(newsletter, username))) {
      throw new NewsletterDesignConflictException(String.format("The last editor of newsletter %s no longer manages it", newsletterId));
    }
    long requesterId = Long.parseLong(identityManager.getOrCreateUserIdentity(username).getId());
    long testId;
    try {
      testId = newsletterCampaignWriter.createTest(newsletterId, requestId, requesterId, newsletterPictureService.newSecret(), addresses);
    } catch (RuntimeException e) {
      if (newsletterCampaignStorage.isRequested(newsletterId, requestId)) {
        // The same click, stored by another call in between: that one sends it
        return;
      }
      throw e;
    }
    queue(testId);
  }

  /**
   * Stores a campaign of today and queues its preparation. A request already
   * stored is a retry: it stores and sends nothing more.
   *
   * @param  newsletterId                   the newsletter
   * @param  requestId                      names the click, chosen by the
   *                                          client
   * @param  username                       the requester
   * @throws ObjectNotFoundException        when the requester does not manage
   *                                          the newsletter
   * @throws NewsletterSendRefusedException when it can't be sent as it is, with
   *                                          its message code
   * @throws IllegalArgumentException       with the refused value's message code
   */
  public void sendNow(long newsletterId, String requestId, String username) throws ObjectNotFoundException, NewsletterSendRefusedException {
    Newsletter newsletter = newsletterService.getNewsletter(newsletterId, username).newsletter();
    if (StringUtils.isBlank(requestId) || requestId.length() > MAX_REQUEST_ID_LENGTH) {
      throw new IllegalArgumentException(NewsletterMessages.SEND_INVALID_REQUEST);
    } else if (newsletterCampaignStorage.isRequested(newsletterId, requestId)) {
      return;
    }
    NewsletterDesign design = newsletterDesignStorage.getDesign(newsletterId);
    if (design == null || StringUtils.isBlank(design.pageName())) {
      throw new NewsletterSendRefusedException(NewsletterMessages.SEND_NO_DESIGN);
    } else if (!newsletterService.canManage(newsletterId, newsletterRecipientsService.getLastEditor(newsletter, username))) {
      throw new NewsletterSendRefusedException(NewsletterMessages.SEND_LAST_EDITOR_NO_LONGER_MANAGES);
    }
    long campaignId = createCampaign(newsletterId, requestId, Long.parseLong(identityManager.getOrCreateUserIdentity(username).getId()));
    if (campaignId > 0) {
      queue(campaignId);
    }
  }

  /**
   * @param  newsletterId            the newsletter
   * @param  username                the requester
   * @return                         how many users and email addresses a
   *                                 sending of it reaches now, as last saved
   * @throws ObjectNotFoundException when the requester does not manage the
   *                                 newsletter
   */
  public long countRecipients(long newsletterId, String username) throws ObjectNotFoundException {
    return newsletterRecipientReader.count(newsletterId, newsletterService.getNewsletter(newsletterId, username).audience());
  }

  /**
   * What a manager is warned of as they confirm a sending asked for now: the
   * Activity Lists of the newsletter's page are read as the preparation of
   * that campaign reads them, today. It writes nothing. A reading that
   * fails, with an Error as with an exception, warns of nothing: the
   * confirmation tells the recipients all the same.
   *
   * @param  newsletterId            the newsletter
   * @param  username                the requester
   * @return                         the warning; null for nothing, for a
   *                                 newsletter that has no design, and for
   *                                 one whose content nobody who manages it
   *                                 answers for: its sending is refused
   * @throws ObjectNotFoundException when the requester does not manage the
   *                                 newsletter
   */
  public NewsletterContentWarning getContentWarning(long newsletterId, String username) throws ObjectNotFoundException {
    Newsletter newsletter = newsletterService.getNewsletter(newsletterId, username).newsletter();
    try {
      long requesterId = Long.parseLong(identityManager.getOrCreateUserIdentity(username).getId());
      return readContentWarning(newsletter, requesterId, LocalDate.now(activityListService.getZone()));
    } catch (Throwable e) { // NOSONAR an Error too must not cost the manager the confirmation of their sending
      LOG.warn("What the Activity Lists of newsletter {} would list can't be read: its sending is confirmed with no warning", newsletterId, e);
      return null;
    }
  }

  /**
   * What the managers of a scheduled newsletter are warned of for the
   * campaign of an occurrence to come: its Activity Lists are read as its
   * preparation reads them, on the occurrence's day. It writes nothing.
   *
   * @param  newsletterId the newsletter
   * @param  run          the occurrence
   * @return              the warning; null for nothing, for a newsletter that
   *                      has no design, and for one whose content nobody who
   *                      manages it answers for: its campaign is not sent
   */
  public NewsletterContentWarning getScheduledContentWarning(long newsletterId, Instant run) {
    Newsletter newsletter = newsletterStorage.getNewsletter(newsletterId);
    return newsletter == null ? null : readContentWarning(newsletter, newsletter.creatorId(), LocalDate.ofInstant(run, activityListService.getZone()));
  }

  /**
   * One run of the schedule job: the campaigns and tests nobody prepares any
   * more are queued again on this node, those whose attempts are spent end
   * with the pictures an earlier composition left them, the pictures a
   * cancelled campaign would still record are deleted, records first, then
   * files, the old tests are deleted with their pictures and the deliveries
   * of the campaigns sent long ago too. Each has its own transaction.
   */
  public void runScheduled() {
    Instant staleBefore = getStaleBefore();
    for (CampaignKind kind : CampaignKind.values()) {
      turn(() -> newsletterCampaignStorage.getUnprepared(kind, MAX_ATTEMPTS, staleBefore, RUN_LIMIT).forEach(this::queue),
           "the preparations to take again of kind " + kind);
      for (Long id : newsletterCampaignStorage.getSpent(kind, MAX_ATTEMPTS, staleBefore, RUN_LIMIT)) {
        turn(() -> {
          if (endSpent(id, staleBefore)) {
            notifyFailed(id);
          }
        }, "the end of preparation " + id);
      }
    }
    // The writes that cancel a campaign delete the records of its pictures themselves: this turn finds some only when one of them did not
    for (Long id : newsletterCampaignStorage.getCancelledWithPictures(RUN_LIMIT)) {
      turn(() -> newsletterPictureService.deleteCopies(newsletterCampaignWriter.deleteFiles(id)), "the pictures of cancelled campaign " + id);
    }
    Instant purgeBefore = Instant.now().minus(NewsletterPropertyUtils.getNumber(environment, RETENTION_PROPERTY, DEFAULT_RETENTION_DAYS, NewsletterPropertyUtils.MAX_NUMBER), ChronoUnit.DAYS);
    for (Long id : newsletterCampaignStorage.getTestsCreatedBefore(purgeBefore, RUN_LIMIT)) {
      turn(() -> newsletterPictureService.deleteCopies(newsletterCampaignWriter.delete(id)), "the purge of test " + id);
    }
    for (Long id : newsletterDeliveryStorage.getCampaignsSentBefore(purgeBefore, RUN_LIMIT)) {
      turn(() -> newsletterDeliveryWriter.deleteDeliveries(id), "the purge of the deliveries of campaign " + id);
    }
  }

  void restartTransaction() {
    RequestLifeCycle.restartTransaction();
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

  /**
   * @return the campaign's id, 0 when another call of the same click stored it
   *         in between
   */
  private long createCampaign(long newsletterId, String requestId, long requesterId) throws NewsletterSendRefusedException {
    LocalDate date = LocalDate.now(activityListService.getZone());
    String secret = newsletterPictureService.newSecret();
    for (int attempt = 0; attempt < MAX_SUFFIX_ATTEMPTS; attempt++) {
      int suffix = newsletterCampaignStorage.getNextSuffix(newsletterId, date);
      try {
        return newsletterCampaignWriter.createCampaign(newsletterId, requestId, requesterId, secret, date, suffix);
      } catch (RuntimeException e) {
        if (newsletterCampaignStorage.isRequested(newsletterId, requestId)) {
          return 0;
        } else if (!newsletterCampaignStorage.isSuffixTaken(newsletterId, date, suffix)) {
          throw e;
        }
        LOG.debug("The place {} of newsletter {} on {} was taken in between", suffix, newsletterId, date, e);
      }
    }
    throw new NewsletterSendRefusedException(NewsletterMessages.SEND_TRY_AGAIN);
  }

  /**
   * Hands a campaign or a test to prepare to this node's threads, once at a
   * time: the job may find one this node has queued and not taken yet. Called
   * once the write that leaves it to prepare is committed.
   */
  void queue(long id) {
    if (queued.add(id)) {
      try {
        getExecutor().execute(() -> {
          queued.remove(id);
          prepare(id);
        });
      } catch (RuntimeException e) {
        queued.remove(id);
        throw e;
      }
    }
  }

  private int getAiTimeoutSeconds() {
    return NewsletterPropertyUtils.getNumber(environment, AI_TIMEOUT_PROPERTY, DEFAULT_AI_TIMEOUT, NewsletterPropertyUtils.MAX_NUMBER);
  }

  /** A preparation taken before that date has stopped: none lasts longer */
  private Instant getStaleBefore() {
    return Instant.now().minusSeconds(getAiTimeoutSeconds()).minus(STALE_MARGIN);
  }

  @PreDestroy
  public synchronized void shutdown() throws InterruptedException {
    if (executor != null) {
      executor.shutdown();
      if (!executor.awaitTermination(SHUTDOWN_GRACE_SECONDS, TimeUnit.SECONDS)) {
        executor.shutdownNow();
      }
    }
  }

  /**
   * Runs on a bare thread. Each step is a request of its own: an attempt reads
   * the page again rather than the one an earlier attempt loaded, and what is
   * checked before the email is frozen is read after the composition.
   */
  void prepare(long id) {
    Instant deadline = Instant.now().plusSeconds(getAiTimeoutSeconds());
    boolean taken = false;
    int attempt;
    while ((attempt = newsletterCampaignWriter.claim(id, MAX_ATTEMPTS, getStaleBefore())) > 0) {
      taken = true;
      int current = attempt;
      try {
        NewsletterPreparedEmail prepared = newsletterRequestRunner.call(() -> compose(id, current, deadline));
        NewsletterEmailContent email = newsletterRequestRunner.call(() -> freeze(prepared));
        if (prepared.preparation().kind() == CampaignKind.TEST) {
          sendOnce(id, email);
        }
        return;
      } catch (InterruptedException _) {
        Thread.currentThread().interrupt();
        newsletterCampaignWriter.releaseClaim(id, current);
        return;
      } catch (Throwable e) { // NOSONAR a renderer of another add-on may fail with an Error, which would leave the claim held
        LOG.warn("The newsletter campaign or test {} can't be prepared", id, e);
        newsletterCampaignWriter.releaseClaim(id, current);
      }
    }
    if (taken && endSpent(id, getStaleBefore())) {
      try {
        newsletterRequestRunner.call(() -> {
          notifyFailed(id);
          return null;
        });
      } catch (Throwable e) { // NOSONAR an Error too leaves the campaign ended as it is
        LOG.warn("The managers of the newsletter of campaign {} can't be told that it is not sent", id, e);
      }
    }
  }

  /**
   * Ends a campaign or a test whose attempts are spent. One a manager's
   * approval gave back to its preparation still held the pictures of its
   * earlier email: their files are deleted once its end is committed.
   *
   * @return whether it was ended
   */
  private boolean endSpent(long id, Instant staleBefore) {
    NewsletterCampaignWrite ended = newsletterCampaignWriter.skipSpent(id, MAX_ATTEMPTS, staleBefore);
    if (!ended.fileIds().isEmpty()) {
      newsletterPictureService.deleteCopies(ended.fileIds());
    }
    return ended.written();
  }

  /**
   * Nothing past this point prepares the test again or ends it as failed for
   * an error of its own: emails may have left, whose pictures stay served
   */
  private void sendOnce(long testId, NewsletterEmailContent email) {
    try {
      newsletterRequestRunner.call(() -> {
        send(newsletterCampaignStorage.getTest(testId), email);
        return null;
      });
    } catch (Throwable e) { // NOSONAR an Error too leaves the emails that left as they are
      LOG.warn("The end of the sending of newsletter test {} can't be recorded", testId, e);
    }
  }

  /**
   * Reads the Activity Lists of the newsletter's page as {@link #compose}
   * reads them for a campaign: as who answers for its content, and for its
   * audience, here the one last saved
   */
  private NewsletterContentWarning readContentWarning(Newsletter newsletter, long requesterId, LocalDate day) {
    NewsletterDesign design = newsletterDesignStorage.getDesign(newsletter.id());
    if (newsletter.deleted() || design == null || StringUtils.isBlank(design.pageName())) {
      return null;
    }
    String editor = newsletterRecipientsService.getCampaignEditor(newsletter, requesterId);
    if (!newsletterService.canManage(newsletter.id(), editor)) {
      return null;
    }
    PageKey livePage = new PageKey(SiteKey.portal(newsletterSiteService.getSiteName()), design.pageName());
    AudienceAccess access = newsletterRecipientsService.getCampaignAccess(newsletterStorage.getAudience(newsletter.id()), editor);
    return newsletterCampaignComposer.getContentWarning(livePage, access, editor, day);
  }

  /** Composes the design as last saved */
  private NewsletterPreparedEmail compose(long id, int attempt, Instant deadline) throws Exception {
    NewsletterPreparation preparation = newsletterCampaignStorage.getPreparation(id);
    if (preparation == null) {
      throw new IllegalStateException(String.format("Newsletter campaign or test %s was deleted meanwhile", id));
    }
    long newsletterId = preparation.newsletterId();
    int version = awaitPublishedDesign(newsletterId);
    Newsletter newsletter = newsletterStorage.getNewsletter(newsletterId);
    NewsletterDesign design = newsletterDesignStorage.getDesign(newsletterId);
    if (newsletter == null || newsletter.deleted() || design == null || StringUtils.isBlank(design.pageName())) {
      throw new IllegalStateException(String.format("Newsletter %s has no page to compose", newsletterId));
    }
    String editor = newsletterRecipientsService.getCampaignEditor(newsletter, preparation.requesterId());
    requireManager(newsletterId, editor);
    PageKey livePage = new PageKey(SiteKey.portal(newsletterSiteService.getSiteName()), design.pageName());
    AudienceAccess access;
    Predicate<List<String>> usersInside;
    if (preparation.kind() == CampaignKind.TEST) {
      // Read by whoever holds one of its addresses: no title is for users only
      access = newsletterRecipientsService.getPageAudienceAccess(livePage, editor);
      usersInside = _ -> false;
    } else {
      List<NewsletterAudience> audience = newsletterStorage.getCampaignAudience(id);
      access = newsletterRecipientsService.getCampaignAccess(audience, editor);
      usersInside = newsletterRecipientsService.getGroupsAccess(audience);
    }
    NewsletterComposition composition = newsletterCampaignComposer.compose(livePage, newsletter.emailSubject(), access, usersInside, editor, deadline);
    return new NewsletterPreparedEmail(preparation, attempt, version, editor, composition);
  }

  /**
   * Copies the pictures and freezes the email with them, or leaves no copy.
   * The email of a campaign composed again replaces its earlier one, whose
   * pictures are deleted once the new one is frozen.
   */
  private NewsletterEmailContent freeze(NewsletterPreparedEmail prepared) throws Exception {
    NewsletterPreparation preparation = prepared.preparation();
    NewsletterComposition composition = prepared.composition();
    requireManager(preparation.newsletterId(), prepared.editor());
    List<Long> fileIds = newsletterPictureService.copyPictures(composition.pictures());
    boolean frozen = false;
    try {
      List<Long> copies = fileIds.stream().filter(Objects::nonNull).toList();
      NewsletterEmailContent email = withPictureAddresses(preparation, composition, fileIds);
      NewsletterCampaignWrite write;
      if (preparation.kind() == CampaignKind.TEST) {
        email = NewsletterEmailSlotUtils.withNumbers(NewsletterContentLinkUtils.toPublicEmail(email, composition.links()), readNumbers(composition));
        email = NewsletterEmailSlotUtils.withUnsubscribeLink(NewsletterEmailSlotUtils.withPageLink(email, null), null, false);
        write = newsletterCampaignWriter.startSending(preparation.id(), prepared.attempt(), prepared.designVersion(), email, copies);
      } else {
        email = NewsletterContentLinkUtils.toStoredEmail(email, composition.links());
        List<NewsletterContentLinkReader> linkReaders = composition.links().stream().flatMap(link -> link.readers().stream()).toList();
        if (preparation.isScheduled() && preparation.mode() == NewsletterSendingMode.VALIDATION) {
          // The numbers an email shows are those of its sending: they are read when it is approved
          write = newsletterCampaignWriter.holdCampaign(preparation.id(),
                                                        prepared.attempt(),
                                                        prepared.designVersion(),
                                                        email,
                                                        copies,
                                                        composition.items(),
                                                        linkReaders,
                                                        composition.warning());
        } else {
          write = newsletterCampaignWriter.startCampaign(preparation.id(),
                                                         prepared.attempt(),
                                                         prepared.designVersion(),
                                                         email,
                                                         copies,
                                                         readNumbers(composition),
                                                         linkReaders,
                                                         composition.warning());
        }
      }
      frozen = write.written();
      if (!frozen) {
        throw new IllegalStateException(String.format("%s is no longer being prepared, or its design was saved meanwhile", preparation.id()));
      }
      if (!write.fileIds().isEmpty()) {
        // Committed: nothing serves the pictures of the email this one replaces
        newsletterPictureService.deleteCopies(write.fileIds());
      }
      return email;
    } finally {
      if (!frozen) {
        newsletterPictureService.deleteCopies(fileIds);
      }
    }
  }

  /** The managers of a scheduled newsletter are told that a campaign of it could not be prepared; nobody waits for one asked for, which its page shows */
  private void notifyFailed(long id) {
    NewsletterPreparation preparation = newsletterCampaignStorage.getPreparation(id);
    if (preparation != null && preparation.isScheduled()) {
      newsletterManagerNotifier.notifySkipped(preparation.newsletterId(), preparation.scheduledRun());
    }
  }

  /** The contents the email lists, with the numbers it shows of each */
  private List<NewsletterCampaignItem> readNumbers(NewsletterComposition composition) {
    return composition.items()
                      .stream()
                      .map(item -> ActivityListNumbersUtils.hasSlot(composition.email().html(), item.toSelection()) ?
                                                                                                                    item.withNumbers(activityListService.getItemNumbers(item.toSelection())) :
                                                                                                                    item)
                      .toList();
  }

  /** An address that can't be reached does not keep the test from the others */
  private void send(NewsletterTest test, NewsletterEmailContent email) {
    int sent = 0;
    for (String address : test.addresses()) {
      try {
        newsletterMailSender.send(new NewsletterAddressedEmail(email, address, null));
        sent++;
      } catch (Throwable e) { // NOSONAR an Error too leaves the emails that left as they are
        LOG.warn("The test {} of newsletter {} can't be sent to one of its addresses", test.id(), test.newsletterId(), e);
      }
    }
    if (sent > 0) {
      newsletterCampaignWriter.markSent(test.id());
    } else {
      newsletterCampaignWriter.skipFailed(test.id());
    }
  }

  /** A design's version is odd while a Save publishes it */
  private int awaitPublishedDesign(long newsletterId) throws InterruptedException {
    int version = newsletterDesignStorage.getDesignVersion(newsletterId);
    for (int read = 0; version > 0 && version % 2 != 0; read++) {
      if (read == MAX_PUBLICATION_READS) {
        throw new IllegalStateException(String.format("The design of newsletter %s is still being published", newsletterId));
      }
      pause();
      version = newsletterDesignStorage.getDesignVersion(newsletterId);
    }
    return version;
  }

  void pause() throws InterruptedException {
    Thread.sleep(PUBLICATION_READ_PERIOD);
  }

  private void requireManager(long newsletterId, String editor) {
    if (!newsletterService.canManage(newsletterId, editor)) {
      throw new IllegalStateException(String.format("The last editor of newsletter %s no longer manages it", newsletterId));
    }
  }

  private NewsletterEmailContent withPictureAddresses(NewsletterPreparation preparation, NewsletterComposition composition, List<Long> fileIds) {
    String baseUrl = StringUtils.removeEnd(CommonsUtils.getCurrentDomain(), "/");
    String html = composition.email().html();
    for (int i = 0; i < fileIds.size(); i++) {
      String reference = composition.pictures().get(i).reference();
      html = fileIds.get(i) == null ? NewsletterEmailHtmlUtils.withoutPicture(html, reference)
                                    : html.replace(reference,
                                                   baseUrl + newsletterPictureService.getPath(preparation.id(), preparation.secret(), fileIds.get(i)));
    }
    return new NewsletterEmailContent(composition.email().subject(), html, composition.email().text());
  }

  private List<String> toAddresses(List<String> values) {
    Map<String, String> addresses = new LinkedHashMap<>();
    if (values != null) {
      for (String value : values) {
        String address = StringUtils.trimToEmpty(value);
        if (!NewsletterEmailAddressUtils.isValid(address)) {
          throw new IllegalArgumentException(NewsletterMessages.INVALID_EMAIL_ADDRESS);
        }
        addresses.putIfAbsent(address.toLowerCase(Locale.ROOT), address);
      }
    }
    if (addresses.isEmpty()) {
      throw new IllegalArgumentException(NewsletterMessages.TEST_NO_ADDRESS);
    } else if (addresses.size() > NewsletterPropertyUtils.getNumber(environment, MAX_ADDRESSES_PROPERTY, DEFAULT_MAX_ADDRESSES, NewsletterPropertyUtils.MAX_NUMBER)) {
      throw new IllegalArgumentException(NewsletterMessages.TEST_TOO_MANY_ADDRESSES);
    }
    return List.copyOf(addresses.values());
  }

  private synchronized ThreadPoolExecutor getExecutor() {
    if (executor == null) {
      int threads = NewsletterPropertyUtils.getNumber(environment, THREADS_PROPERTY, 1, 64);
      executor = new ThreadPoolExecutor(threads, threads, 60, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), task -> {
        Thread thread = new Thread(task, "newsletter-prepare-" + threadNumber.incrementAndGet());
        thread.setDaemon(true);
        return thread;
      });
      executor.allowCoreThreadTimeOut(true);
    }
    return executor;
  }

}
