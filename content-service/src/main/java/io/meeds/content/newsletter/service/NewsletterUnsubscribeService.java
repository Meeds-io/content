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

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.api.notification.service.setting.UserSettingService;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.notification.channel.MailChannel;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.content.newsletter.constant.DeliveryRecipientType;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterDelivery;
import io.meeds.content.newsletter.model.NewsletterUnsubscription;
import io.meeds.content.newsletter.plugin.NewsletterCampaignPlugin;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;
import io.meeds.content.newsletter.util.NewsletterLinkUtils;

/**
 * The Unsubscribe link of a campaign's email, which acts for its recipient
 * with no sign-in: a user stops getting every newsletter by email and still
 * gets them onsite, an email address leaves that newsletter.
 */
@Service
@Profile("layout")
public class NewsletterUnsubscribeService {

  private static final Log          LOG           = ExoLogger.getLogger(NewsletterUnsubscribeService.class);

  private static final String       USER_PREFIX   = "u:";

  private static final String       ADDRESS_PREFIX = "e:";

  @Autowired
  private NewsletterStorage         newsletterStorage;

  @Autowired
  private NewsletterCampaignStorage newsletterCampaignStorage;

  @Autowired
  private NewsletterDeliveryWriter  newsletterDeliveryWriter;

  @Autowired
  private UserSettingService        userSettingService;

  @Autowired
  private IdentityManager           identityManager;

  /**
   * @param  delivery the delivery of a campaign's email
   * @param  secret   the campaign's secret
   * @return          the path where its recipient unsubscribes
   */
  public static String getPath(NewsletterDelivery delivery, String secret) {
    String recipient = (delivery.recipientType() == DeliveryRecipientType.USER ? USER_PREFIX : ADDRESS_PREFIX) + delivery.recipientId();
    return NewsletterLinkUtils.UNSUBSCRIBE_PATH
        + NewsletterLinkUtils.toToken(secret, delivery.campaignId() + ":" + recipient, NewsletterLinkUtils.UNSUBSCRIBE_PURPOSE);
  }

  /**
   * Changes nothing: a mail scanner opens the links of an email too
   *
   * @param  token                   the end of an unsubscribe path
   * @return                         what it is about
   * @throws ObjectNotFoundException for a token no campaign made, or whose
   *                                   campaign, user or email address no
   *                                   longer exists
   */
  public NewsletterUnsubscription getUnsubscription(String token) throws ObjectNotFoundException {
    return getUnsubscription(getDelivery(token));
  }

  /**
   * Unsubscribes the token's recipient, however many times it is asked for, and
   * counts it once for the campaign. When it fails the link still works. A
   * user's setting is turned off first, in a transaction of its own: failing
   * after it, they are unsubscribed and not counted.
   *
   * @param  token                   the end of an unsubscribe path
   * @return                         what it was about
   * @throws ObjectNotFoundException for a token no campaign made, or whose
   *                                   campaign, user or email address no
   *                                   longer exists
   */
  public NewsletterUnsubscription unsubscribe(String token) throws ObjectNotFoundException {
    NewsletterDelivery delivery = getDelivery(token);
    NewsletterUnsubscription unsubscription = getUnsubscription(delivery);
    if (unsubscription.username() != null) {
      userSettingService.disableChannelPlugin(unsubscription.username(), MailChannel.ID, NewsletterCampaignPlugin.ID);
    }
    if (!recordUnsubscription(delivery)) {
      throw notFound();
    }
    return unsubscription;
  }

  private boolean recordUnsubscription(NewsletterDelivery delivery) {
    try {
      return newsletterDeliveryWriter.unsubscribe(delivery.campaignId(), delivery.recipientType(), delivery.recipientId());
    } catch (RuntimeException e) {
      if (newsletterStorage.getCampaign(delivery.campaignId()) == null) {
        // Deleted since the token was read: its links answer nothing any more, this one included
        LOG.debug("An unsubscription from campaign {} was refused: the campaign was deleted meanwhile", delivery.campaignId(), e);
        return false;
      }
      LOG.debug("An unsubscription from campaign {} was refused, as when asked twice at once: it is recorded again", delivery.campaignId(), e);
      return newsletterDeliveryWriter.unsubscribe(delivery.campaignId(), delivery.recipientType(), delivery.recipientId());
    }
  }

  private NewsletterUnsubscription getUnsubscription(NewsletterDelivery delivery) throws ObjectNotFoundException {
    NewsletterCampaign campaign = newsletterStorage.getCampaign(delivery.campaignId());
    Newsletter newsletter = campaign == null ? null : newsletterStorage.getNewsletter(campaign.newsletterId());
    boolean address = delivery.recipientType() == DeliveryRecipientType.EMAIL;
    if (newsletter == null || address && !newsletterStorage.hasEmail(delivery.recipientId())) {
      throw notFound();
    } else if (address) {
      return new NewsletterUnsubscription(newsletter.name(), null);
    }
    Identity identity = identityManager.getIdentity(delivery.recipientId());
    if (identity == null || identity.isDeleted() || StringUtils.isBlank(identity.getRemoteId())) {
      throw notFound();
    }
    return new NewsletterUnsubscription(newsletter.name(), identity.getRemoteId());
  }

  /** @return the delivery the token was made for, whose row may be purged since: it has no id */
  private NewsletterDelivery getDelivery(String token) throws ObjectNotFoundException {
    String payload = NewsletterLinkUtils.readPayload(token);
    long campaignId = NumberUtils.toLong(StringUtils.substringBefore(payload, ":"));
    if (!NewsletterLinkUtils.isSigned(token, newsletterCampaignStorage.getLinksSecret(campaignId), NewsletterLinkUtils.UNSUBSCRIBE_PURPOSE)) {
      throw notFound();
    }
    String recipient = StringUtils.substringAfter(payload, ":");
    return new NewsletterDelivery(0,
                                  campaignId,
                                  recipient.startsWith(USER_PREFIX) ? DeliveryRecipientType.USER : DeliveryRecipientType.EMAIL,
                                  Long.parseLong(recipient.substring(USER_PREFIX.length())));
  }

  private static ObjectNotFoundException notFound() {
    return new ObjectNotFoundException("No newsletter recipient has that address");
  }

}
