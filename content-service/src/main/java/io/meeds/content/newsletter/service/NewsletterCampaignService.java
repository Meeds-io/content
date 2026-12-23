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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.content.newsletter.constant.CampaignSkipReason;
import io.meeds.content.newsletter.constant.NewsletterMessages;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterComposition;
import io.meeds.content.newsletter.model.NewsletterDesign;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.model.NewsletterPreparedTest;
import io.meeds.content.newsletter.model.NewsletterTest;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterDesignStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;
import io.meeds.content.newsletter.util.NewsletterEmailAddressUtils;
import io.meeds.content.newsletter.util.NewsletterEmailHtmlUtils;

import jakarta.annotation.PreDestroy;

/**
 * Prepares and sends a newsletter's test. The request stores the test and
 * queues it; it is composed from the design as last saved, frozen, then sent
 * on this node's own threads.
 */
@Service
@Profile("layout")
public class NewsletterCampaignService {

  public static final String        MAX_ADDRESSES_PROPERTY  = "meeds.newsletter.test.maxAddresses";

  public static final String        THREADS_PROPERTY        = "meeds.newsletter.prepare.threads";

  static final int                  MAX_ATTEMPTS            = 3;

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
  private NewsletterCampaignComposer newsletterCampaignComposer;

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
    getExecutor().execute(() -> runTest(testId));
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
  void runTest(long testId) {
    boolean taken = false;
    while (newsletterCampaignWriter.claim(testId, MAX_ATTEMPTS)) {
      taken = true;
      try {
        NewsletterPreparedTest prepared = newsletterRequestRunner.call(() -> prepare(testId));
        NewsletterEmailContent email = newsletterRequestRunner.call(() -> freeze(prepared));
        sendOnce(prepared.test(), email);
        return;
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        newsletterCampaignWriter.releaseClaim(testId);
        return;
      } catch (Throwable e) { // NOSONAR a renderer of another add-on may fail with an Error, which would leave the test claimed
        LOG.warn("The newsletter test {} can't be prepared", testId, e);
        newsletterCampaignWriter.releaseClaim(testId);
      }
    }
    if (taken) {
      newsletterCampaignWriter.skip(testId, CampaignSkipReason.FAILED);
    }
  }

  /**
   * Nothing past this point prepares the test again or ends it as failed for
   * an error of its own: emails may have left, whose pictures stay served
   */
  private void sendOnce(NewsletterTest test, NewsletterEmailContent email) {
    try {
      newsletterRequestRunner.call(() -> {
        send(test, email);
        return null;
      });
    } catch (Throwable e) { // NOSONAR an Error too leaves the emails that left as they are
      LOG.warn("The end of the sending of newsletter test {} can't be recorded", test.id(), e);
    }
  }

  /** Composes the design as last saved */
  private NewsletterPreparedTest prepare(long testId) throws Exception {
    NewsletterTest test = newsletterCampaignStorage.getTest(testId);
    int version = awaitPublishedDesign(test.newsletterId());
    Newsletter newsletter = newsletterStorage.getNewsletter(test.newsletterId());
    NewsletterDesign design = newsletterDesignStorage.getDesign(test.newsletterId());
    if (newsletter == null || newsletter.deleted() || design == null || StringUtils.isBlank(design.pageName())) {
      throw new IllegalStateException(String.format("Newsletter %s has no page to compose", test.newsletterId()));
    }
    String editor = newsletterRecipientsService.getLastEditor(newsletter, getUsername(test.requesterId()));
    requireManager(test.newsletterId(), editor);
    PageKey livePage = new PageKey(SiteKey.portal(newsletterSiteService.getSiteName()), design.pageName());
    NewsletterComposition composition =
                                      newsletterCampaignComposer.compose(livePage,
                                                                         newsletter.emailSubject(),
                                                                         newsletterRecipientsService.getPageAudienceAccess(livePage, editor),
                                                                         editor);
    return new NewsletterPreparedTest(test, version, editor, composition);
  }

  /** Copies the pictures and freezes the email with them, or leaves no copy */
  private NewsletterEmailContent freeze(NewsletterPreparedTest prepared) throws Exception {
    NewsletterTest test = prepared.test();
    requireManager(test.newsletterId(), prepared.editor());
    List<Long> fileIds = newsletterPictureService.copyPictures(prepared.composition().pictures());
    boolean frozen = false;
    try {
      NewsletterEmailContent email = withPictureAddresses(test, prepared.composition(), fileIds);
      frozen = newsletterCampaignWriter.startSending(test.id(),
                                                     prepared.designVersion(),
                                                     email,
                                                     fileIds.stream().filter(Objects::nonNull).toList());
      if (!frozen) {
        throw new IllegalStateException(String.format("Test %s is no longer being prepared, or its design was saved meanwhile", test.id()));
      }
      return email;
    } finally {
      if (!frozen) {
        newsletterPictureService.deleteCopies(fileIds);
      }
    }
  }

  /** An address that can't be reached does not keep the test from the others */
  private void send(NewsletterTest test, NewsletterEmailContent email) {
    int sent = 0;
    for (String address : test.addresses()) {
      try {
        newsletterMailSender.send(email, address);
        sent++;
      } catch (Throwable e) { // NOSONAR an Error too leaves the emails that left as they are
        LOG.warn("The test {} of newsletter {} can't be sent to one of its addresses", test.id(), test.newsletterId(), e);
      }
    }
    if (sent > 0) {
      newsletterCampaignWriter.markSent(test.id());
    } else {
      newsletterCampaignWriter.skip(test.id(), CampaignSkipReason.FAILED);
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

  private NewsletterEmailContent withPictureAddresses(NewsletterTest test, NewsletterComposition composition, List<Long> fileIds) {
    String baseUrl = StringUtils.removeEnd(CommonsUtils.getCurrentDomain(), "/");
    String html = composition.email().html();
    for (int i = 0; i < fileIds.size(); i++) {
      String reference = composition.pictures().get(i).reference();
      html = fileIds.get(i) == null ? NewsletterEmailHtmlUtils.withoutPicture(html, reference)
                                    : html.replace(reference,
                                                   baseUrl + newsletterPictureService.getPath(test.id(), test.secret(), fileIds.get(i)));
    }
    return new NewsletterEmailContent(composition.email().subject(), html, composition.email().text());
  }

  private String getUsername(long identityId) {
    Identity identity = identityManager.getIdentity(String.valueOf(identityId));
    return identity == null ? null : identity.getRemoteId();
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
    } else if (addresses.size() > getIntProperty(MAX_ADDRESSES_PROPERTY, DEFAULT_MAX_ADDRESSES, 100000)) {
      throw new IllegalArgumentException(NewsletterMessages.TEST_TOO_MANY_ADDRESSES);
    }
    return List.copyOf(addresses.values());
  }

  private synchronized ThreadPoolExecutor getExecutor() {
    if (executor == null) {
      int threads = getIntProperty(THREADS_PROPERTY, 1, 64);
      executor = new ThreadPoolExecutor(threads, threads, 60, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), task -> {
        Thread thread = new Thread(task, "newsletter-prepare-" + threadNumber.incrementAndGet());
        thread.setDaemon(true);
        return thread;
      });
      executor.allowCoreThreadTimeOut(true);
    }
    return executor;
  }

  /** A value out of its bounds is reported and never fails a call */
  private int getIntProperty(String name, int defaultValue, int max) {
    String value = environment.getProperty(name);
    if (StringUtils.isBlank(value)) {
      return defaultValue;
    }
    try {
      int number = Integer.parseInt(value.trim());
      if (number >= 1 && number <= max) {
        return number;
      }
    } catch (NumberFormatException e) {
      LOG.debug("{} is not a number", name, e);
    }
    LOG.error("{}={} is not a number from 1 to {}, {} is used", name, value, max, defaultValue);
    return defaultValue;
  }

}
