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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import org.exoplatform.commons.api.notification.NotificationContext;
import org.exoplatform.commons.api.notification.model.PluginKey;
import org.exoplatform.commons.notification.impl.NotificationContextImpl;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.content.activitylist.service.ActivityListService;
import io.meeds.content.newsletter.constant.NewsletterContentWarning;
import io.meeds.content.newsletter.constant.NewsletterSkipNotice;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.plugin.NewsletterManagerPlugin;
import io.meeds.content.newsletter.plugin.NewsletterNoticePlugin;
import io.meeds.content.newsletter.plugin.NewsletterSkippedPlugin;
import io.meeds.content.newsletter.storage.NewsletterStorage;

/**
 * Tells a scheduled newsletter's managers of its occurrences: its creator and
 * the last manager who saved its design while they manage it and, when neither
 * does any more, its managers, {@value #MAX_MANAGERS} at most. The platform's
 * rules and each one's settings decide where a notification shows.
 */
@Component
@Profile("layout")
public class NewsletterManagerNotifier {

  /** The most managers one notification is addressed to */
  static final int                    MAX_MANAGERS = 100;

  @Autowired
  private NewsletterStorage           newsletterStorage;

  @Autowired
  private NewsletterService           newsletterService;

  @Autowired
  private NewsletterRecipientsService newsletterRecipientsService;

  @Autowired
  private IdentityManager             identityManager;

  @Autowired
  private ActivityListService         activityListService;

  /**
   * Tells the managers that the campaign of an occurrence is about to be
   * prepared
   *
   * @param newsletterId the newsletter
   * @param run          the occurrence
   * @param warning      what they are warned of, null for nothing
   */
  public void notifyRun(long newsletterId, Instant run, NewsletterContentWarning warning) {
    Newsletter newsletter = newsletterStorage.getNewsletter(newsletterId);
    if (newsletter != null && !newsletter.deleted()) {
      notify(NewsletterNoticePlugin.ID, newsletter, run, null, warning);
    }
  }

  /**
   * Tells the managers that the campaign of an occurrence could not be sent
   *
   * @param newsletterId the newsletter
   * @param run          the occurrence
   */
  public void notifySkipped(long newsletterId, Instant run) {
    Newsletter newsletter = newsletterStorage.getNewsletter(newsletterId);
    if (newsletter != null && !newsletter.deleted()) {
      String editor = newsletterRecipientsService.getCampaignEditor(newsletter, newsletter.creatorId());
      notify(NewsletterSkippedPlugin.ID, newsletter, run, NewsletterSkipNotice.of(newsletterService.canManage(newsletterId, editor)), null);
    }
  }

  /**
   * Tells the managers that the campaign of an occurrence was not sent as
   * one of them approved it: a content it lists no longer exists, is hidden
   * or is no longer open to its audience, so it is prepared again and waits
   * for a new approval
   *
   * @param newsletterId the newsletter
   * @param run          the occurrence
   */
  public void notifyChanged(long newsletterId, Instant run) {
    Newsletter newsletter = newsletterStorage.getNewsletter(newsletterId);
    if (newsletter != null && !newsletter.deleted()) {
      notify(NewsletterSkippedPlugin.ID, newsletter, run, NewsletterSkipNotice.CONTENT_CHANGED, null);
    }
  }

  /**
   * @param  newsletter the newsletter
   * @return            whom to tell: its creator and its last editor while
   *                    they manage it, else its managers, the most one
   *                    notification is addressed to
   */
  List<String> getManagersToTell(Newsletter newsletter) {
    Set<String> managers = new LinkedHashSet<>();
    for (long identityId : new long[] { newsletter.creatorId(), newsletter.lastEditorId() }) {
      Identity identity = identityId > 0 ? identityManager.getIdentity(identityId) : null;
      String username = identity == null ? null : identity.getRemoteId();
      if (StringUtils.isNotBlank(username) && newsletterService.canManage(newsletter.id(), username)) {
        managers.add(username);
      }
    }
    return managers.isEmpty() ? newsletterService.getManagers(newsletter.id(), MAX_MANAGERS) : List.copyOf(managers);
  }

  private void notify(String pluginId, Newsletter newsletter, Instant run, NewsletterSkipNotice notice, NewsletterContentWarning warning) {
    List<String> managers = getManagersToTell(newsletter);
    if (managers.isEmpty()) {
      return;
    }
    NotificationContext context = fill(NotificationContextImpl.cloneInstance(), managers, newsletter, run, activityListService.getZone().getId(), notice, warning);
    context.getNotificationExecutor().with(context.makeCommand(PluginKey.key(pluginId))).execute(context);
  }

  /**
   * A notification context refuses a null value: the notice of an occurrence
   * to come names no reason, and holds a warning only when there is one
   */
  static NotificationContext fill(NotificationContext context, // NOSONAR what a manager's notification is made of
                                  List<String> managers,
                                  Newsletter newsletter,
                                  Instant run,
                                  String zone,
                                  NewsletterSkipNotice notice,
                                  NewsletterContentWarning warning) {
    context.append(NewsletterManagerPlugin.RECIPIENTS, managers)
           .append(NewsletterManagerPlugin.NEWSLETTER_ID, String.valueOf(newsletter.id()))
           .append(NewsletterManagerPlugin.NEWSLETTER_NAME, newsletter.name())
           .append(NewsletterManagerPlugin.RUN, String.valueOf(run.toEpochMilli()))
           .append(NewsletterManagerPlugin.ZONE, zone);
    if (notice != null) {
      context.append(NewsletterManagerPlugin.REASON, notice.name());
    }
    return warning == null ? context : context.append(NewsletterManagerPlugin.WARNING, warning.name());
  }

}
