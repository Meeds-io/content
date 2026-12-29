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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import org.exoplatform.commons.api.notification.model.UserSetting;
import org.exoplatform.commons.api.notification.service.setting.PluginSettingService;
import org.exoplatform.commons.api.notification.service.setting.UserSettingService;
import org.exoplatform.commons.notification.channel.MailChannel;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.content.activitylist.model.ActivityListAudience;
import io.meeds.content.activitylist.model.ActivityListItemAccess;
import io.meeds.content.activitylist.model.ActivityListItemNumbers;
import io.meeds.content.activitylist.model.ActivityListSelection;
import io.meeds.content.activitylist.service.ActivityListService;
import io.meeds.content.activitylist.util.ActivityListNumbersUtils;
import io.meeds.content.newsletter.constant.CampaignItemAccess;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.DeliveryRecipientType;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAddressedEmail;
import io.meeds.content.newsletter.model.NewsletterApprovalReading;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterCampaignItem;
import io.meeds.content.newsletter.model.NewsletterContentLinkReader;
import io.meeds.content.newsletter.model.NewsletterDelivery;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.model.NewsletterNarrowing;
import io.meeds.content.newsletter.model.NewsletterPreparation;
import io.meeds.content.newsletter.model.NewsletterRecipientCheck;
import io.meeds.content.newsletter.model.NewsletterSending;
import io.meeds.content.newsletter.plugin.NewsletterCampaignPlugin;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterDeliveryStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;
import io.meeds.content.newsletter.util.NewsletterAddressUtils;
import io.meeds.content.newsletter.util.NewsletterContentLinkUtils;
import io.meeds.content.newsletter.util.NewsletterEmailAddressUtils;
import io.meeds.content.newsletter.util.NewsletterEmailSlotUtils;
import io.meeds.layout.model.AudienceAccess;
import io.meeds.social.cms.model.ContentLinkReaders;
import io.meeds.social.cms.plugin.ContentLinkPlugin;
import io.meeds.social.cms.service.ContentLinkPluginService;

/**
 * Says, right before an email leaves, whether its recipient still gets it and
 * what it shows them, and, before a campaign that waits is approved, whether
 * each content it lists still exists, is no post hidden since, is still
 * open to its audience and, for user recipients, is as open as the campaign
 * stores it. It writes nothing. Who may open the contents is read
 * once for the emails of a batch: narrowed meanwhile, it reaches the next batch. All
 * the rest is read for each email: changed after that, it reaches that email
 * alone. The numbers a campaign's page shows follow the same reading of who
 * may open its contents.
 */
@Component
@Profile("layout")
public class NewsletterDeliveryChecker {

  private static final Log            LOG = ExoLogger.getLogger(NewsletterDeliveryChecker.class);

  @Autowired
  private NewsletterService           newsletterService;

  @Autowired
  private NewsletterRecipientsService newsletterRecipientsService;

  @Autowired
  private NewsletterStorage           newsletterStorage;

  @Autowired
  private NewsletterCampaignStorage   newsletterCampaignStorage;

  @Autowired
  private NewsletterDeliveryStorage   newsletterDeliveryStorage;

  @Autowired
  private ActivityListService         activityListService;

  @Autowired
  private ContentLinkPluginService    contentLinkPluginService;

  @Autowired
  private LocaleConfigService         localeConfigService;

  @Autowired
  private PluginSettingService        pluginSettingService;

  @Autowired
  private UserSettingService          userSettingService;

  @Autowired
  private IdentityManager             identityManager;

  @Autowired
  private SpaceService                spaceService;

  @Autowired
  private UserACL                     userAcl;

  /**
   * Reads again who may open a campaign's contents, once for all the
   * recipients of a turn. An item that no longer exists stays as it is.
   *
   * @return what is narrower than stored, nothing when the campaign or
   *         its newsletter is gone
   */
  public NewsletterNarrowing readNarrowing(long campaignId) {
    List<NewsletterCampaignItem> narrowed = new ArrayList<>();
    List<Long> closed = new ArrayList<>();
    List<NewsletterCampaignItem> items = newsletterDeliveryStorage.getItems(campaignId);
    AudienceAccess access = items.isEmpty() ? null : getAccess(campaignId);
    if (access == null && !items.isEmpty()) {
      return new NewsletterNarrowing(narrowed, closed, List.of());
    }
    for (NewsletterCampaignItem item : items) {
      NewsletterCampaignItem current = narrow(item, activityListService.getItemAccess(item.toSelection()));
      if (current != item) {
        narrowed.add(current);
      }
      if (!isOpenToAddresses(item, current, access) && !item.closedToAddresses()) {
        closed.add(item.id());
      }
    }
    return new NewsletterNarrowing(narrowed, closed, readClosedReaders(campaignId));
  }

  /**
   * Reads again what a campaign that waits for an approval lists: each
   * content is asked of the Activity List's rule for a content already
   * listed, which one that no longer exists, a post hidden since and a
   * content no longer open to the campaign's audience fail, the users'
   * memberships and the content's access being those of now. An article is
   * asked on its own state alone: one that was listed through its post, and
   * whose post was hidden since, passes. For user recipients a content must
   * also be as open as the campaign stores it. Its design is not read. It
   * writes nothing.
   *
   * @param  campaignId a campaign that waits
   * @param  editor     who answers for its content, and manages its
   *                      newsletter
   * @return            what its approval writes as its sending starts: the
   *                    numbers its emails show and the readers its content
   *                    links no longer admit; or that a content fails
   *                    what is asked of it
   */
  public NewsletterApprovalReading readApproval(long campaignId, String editor) {
    List<NewsletterCampaignItem> items = newsletterDeliveryStorage.getItems(campaignId);
    if (!items.isEmpty()) {
      AudienceAccess access = newsletterRecipientsService.getCampaignAccess(newsletterStorage.getCampaignAudience(campaignId), editor);
      ActivityListAudience audience = access.isEveryUserRecipient() ? ActivityListAudience.everyUserRecipient(access.recipientsAccess()::noUserRecipientOutside) :
                                                                    ActivityListAudience.lastEditor(access.editor());
      if (!items.stream().allMatch(item -> passesApproval(item, audience, access.isEveryUserRecipient()))) {
        return NewsletterApprovalReading.CONTENT_CHANGED;
      }
    }
    NewsletterEmailContent email = newsletterCampaignStorage.getEmail(campaignId);
    List<NewsletterCampaignItem> numbered = new ArrayList<>();
    for (NewsletterCampaignItem item : items) {
      ActivityListItemNumbers numbers = email != null && ActivityListNumbersUtils.hasSlot(email.html(), item.toSelection()) ?
                                                                                                                         activityListService.getItemNumbers(item.toSelection()) :
                                                                                                                         null;
      if (numbers != null) {
        numbered.add(item.withNumbers(numbers));
      }
    }
    return new NewsletterApprovalReading(false, numbered, readClosedReaders(campaignId));
  }

  /**
   * @return what the campaign's deliveries are checked against, null when it is
   *         no longer being sent or its newsletter was deleted
   */
  public NewsletterSending readSending(long campaignId) {
    NewsletterCampaign campaign = newsletterStorage.getCampaign(campaignId);
    Newsletter newsletter = campaign == null ? null : newsletterStorage.getNewsletter(campaign.newsletterId());
    if (!isSending(campaign, newsletter)) {
      return null;
    }
    return new NewsletterSending(newsletterStorage.getCampaignAudience(campaignId),
                                 newsletterCampaignStorage.getEmail(campaignId),
                                 newsletterDeliveryStorage.getItems(campaignId),
                                 newsletterDeliveryStorage.getLinkReaders(campaignId),
                                 newsletter.name(),
                                 StringUtils.removeEnd(CommonsUtils.getCurrentDomain(), "/"),
                                 NewsletterAddressUtils.toCampaignPath(newsletter.address(), campaign.campaignDate(), campaign.dateSuffix()),
                                 newsletterCampaignStorage.getLinksSecret(campaignId));
  }

  /**
   * @param  campaignId a campaign
   * @return            the numbers its page shows of each content it lists: the
   *                    current ones, those of its sending for a content that
   *                    fewer people may open since or that can't be read, none
   *                    for one that no longer exists
   */
  public Map<ActivityListSelection, ActivityListItemNumbers> readPageNumbers(long campaignId) {
    List<NewsletterCampaignItem> items = newsletterDeliveryStorage.getItems(campaignId).stream().filter(item -> item.numbers() != null).toList();
    Map<ActivityListSelection, ActivityListItemNumbers> numbers = new HashMap<>();
    AudienceAccess access = items.isEmpty() ? null : getAccess(campaignId);
    for (NewsletterCampaignItem item : items) {
      ActivityListItemNumbers shown = readPageNumbers(item, access);
      if (shown != null) {
        numbers.put(item.toSelection(), shown);
      }
    }
    return numbers;
  }

  /**
   * @return what the recipient gets, null when they are none any more or may
   *         no longer open what the campaign lists, when it is no longer being
   *         sent or when its newsletter was deleted. A user who gets no email
   *         is still notified onsite, where their own settings decide too
   */
  public NewsletterRecipientCheck check(NewsletterDelivery delivery, NewsletterSending sending) {
    if (!isSending(delivery.campaignId())) {
      return null;
    }
    return delivery.recipientType() == DeliveryRecipientType.USER ? checkUser(delivery, sending) : checkAddress(delivery, sending);
  }

  private boolean isSending(long campaignId) {
    NewsletterCampaign campaign = newsletterStorage.getCampaign(campaignId);
    return isSending(campaign, campaign == null ? null : newsletterStorage.getNewsletter(campaign.newsletterId()));
  }

  private static boolean isSending(NewsletterCampaign campaign, Newsletter newsletter) {
    return newsletter != null && !newsletter.deleted() && campaign.status() == CampaignStatus.SENDING;
  }

  private NewsletterRecipientCheck checkUser(NewsletterDelivery delivery, NewsletterSending sending) {
    Identity identity = identityManager.getIdentity(delivery.recipientId());
    if (identity == null || !identity.isEnable() || identity.isDeleted()) {
      return null;
    }
    String username = identity.getRemoteId();
    org.exoplatform.services.security.Identity aclIdentity = userAcl.getUserIdentity(username);
    if (aclIdentity == null
        || !newsletterService.isInAudience(sending.audience(), aclIdentity, username)
        || !sending.items().stream().allMatch(item -> admits(item, username))) {
      return null;
    }
    String address = identity.getProfile() == null ? null : identity.getProfile().getEmail();
    if (!NewsletterEmailAddressUtils.isValid(StringUtils.defaultString(address)) || !receivesEmails(username)) {
      return new NewsletterRecipientCheck(username, null);
    }
    NewsletterEmailContent email = NewsletterContentLinkUtils.toUserEmail(sending.email(), sending.linkReaders(), aclIdentity);
    return new NewsletterRecipientCheck(username, toEmail(delivery, sending, address, email, true));
  }

  private NewsletterRecipientCheck checkAddress(NewsletterDelivery delivery, NewsletterSending sending) {
    String address = newsletterStorage.getSubscribedAddress(delivery.recipientId());
    if (address == null || sending.items().stream().anyMatch(NewsletterCampaignItem::closedToAddresses)) {
      return null;
    }
    NewsletterEmailContent email = NewsletterContentLinkUtils.toAnyoneEmail(sending.email(), sending.linkReaders());
    return new NewsletterRecipientCheck(null, toEmail(delivery, sending, address, email, sending.isPublic()));
  }

  /** An address of a newsletter that is not Public opens no page: its email holds no link to it */
  private static NewsletterAddressedEmail toEmail(NewsletterDelivery delivery,
                                                  NewsletterSending sending,
                                                  String address,
                                                  NewsletterEmailContent email,
                                                  boolean opensPage) {
    String unsubscribeAddress = sending.domain() + NewsletterUnsubscribeService.getPath(delivery, sending.secret());
    NewsletterEmailContent linked = NewsletterEmailSlotUtils.withPageLink(NewsletterEmailSlotUtils.withNumbers(email, sending.items()),
                                                                          opensPage ? sending.pageAddress() : null);
    return new NewsletterAddressedEmail(NewsletterEmailSlotUtils.withUnsubscribeLink(linked,
                                                                                     unsubscribeAddress,
                                                                                     delivery.recipientType() == DeliveryRecipientType.USER),
                                        address,
                                        unsubscribeAddress);
  }

  /**
   * The platform's own rules for a notification it sends a user by email. The
   * type is read from the store: a user may have unsubscribed on another node,
   * whose change this one's cache doesn't hold yet.
   */
  private boolean receivesEmails(String username) {
    if (!pluginSettingService.isChannelActive(MailChannel.ID)
        || !pluginSettingService.isActive(MailChannel.ID, NewsletterCampaignPlugin.ID)) {
      return false;
    }
    UserSetting setting = userSettingService.get(username);
    if (setting == null) {
      // The platform's answer for a failed read: the delivery is tried again
      throw new IllegalStateException(String.format("The notification settings of user %s can't be read", username));
    }
    return setting.isEnabled()
           && setting.isChannelGloballyActive(MailChannel.ID)
           && userSettingService.isChannelPluginStoredActive(username, MailChannel.ID, NewsletterCampaignPlugin.ID);
  }

  private boolean admits(NewsletterCampaignItem item, String username) {
    if (item.access() != CampaignItemAccess.SPACE) {
      return item.access() == CampaignItemAccess.ALL_USERS;
    }
    Space space = spaceService.getSpaceById(item.spaceId());
    return space != null && (spaceService.isMember(space, username) || spaceService.isSuperManager(username));
  }

  /**
   * @return for whom the campaign's contents are read, its newsletter's last
   *         editor being the one of now, null when the campaign or its
   *         newsletter is gone
   */
  private AudienceAccess getAccess(long campaignId) {
    NewsletterPreparation preparation = newsletterCampaignStorage.getPreparation(campaignId);
    Newsletter newsletter = preparation == null ? null : newsletterStorage.getNewsletter(preparation.newsletterId());
    if (newsletter == null) {
      return null;
    }
    List<NewsletterAudience> audience = newsletterStorage.getCampaignAudience(campaignId);
    return newsletterRecipientsService.getCampaignAccess(audience,
                                                         newsletterRecipientsService.getCampaignEditor(newsletter, preparation.requesterId()));
  }

  private ActivityListItemNumbers readPageNumbers(NewsletterCampaignItem item, AudienceAccess access) {
    try {
      ActivityListItemNumbers current = activityListService.getItemNumbers(item.toSelection());
      if (current == null) {
        return null;
      }
      return access != null && !item.narrowed() && !item.closedToAddresses() && isUnchanged(item, access) ? current : item.numbers();
    } catch (RuntimeException e) {
      LOG.debug("The current numbers of {} {} can't be read, a campaign's page shows those of its sending", item.objectType(), item.objectId(), e);
      return item.numbers();
    }
  }

  private boolean isUnchanged(NewsletterCampaignItem item, AudienceAccess access) {
    NewsletterCampaignItem current = narrow(item, activityListService.getItemAccess(item.toSelection()));
    return current == item && isOpenToAddresses(item, current, access);
  }

  /** An address gets what every user recipient may open, or else what the last editor may */
  private boolean isOpenToAddresses(NewsletterCampaignItem item, NewsletterCampaignItem current, AudienceAccess access) {
    return access.isEveryUserRecipient() ? current == item
                                         : activityListService.isItemOpen(item.toSelection(), ActivityListAudience.lastEditor(access.editor()));
  }

  /**
   * For user recipients, a content that fewer people may open than the
   * campaign stores does not pass, though every one of them may still open
   * it: the sender, which narrows the stored access at its first turn, then
   * sends the campaign to none of its email addresses, and to no one when the
   * content went to another space, while a new preparation stores the access
   * of now and reaches them all
   */
  private boolean passesApproval(NewsletterCampaignItem item, ActivityListAudience audience, boolean toUsers) {
    ActivityListSelection selection = item.toSelection();
    return activityListService.isItemListed(selection, audience) && (!toUsers || narrow(item, activityListService.getItemAccess(selection)) == item);
  }

  /** @return the item itself unless its access is narrower now */
  private static NewsletterCampaignItem narrow(NewsletterCampaignItem item, ActivityListItemAccess access) {
    if (access == null || access.allUsers() || item.access() == CampaignItemAccess.NO_USER) {
      return item;
    } else if (access.spaceId() <= 0 || item.access() == CampaignItemAccess.SPACE && item.spaceId() != access.spaceId()) {
      return item.narrowedTo(CampaignItemAccess.NO_USER, 0);
    } else if (item.access() == CampaignItemAccess.SPACE) {
      return item;
    }
    return item.narrowedTo(CampaignItemAccess.SPACE, access.spaceId());
  }

  /** @return the stored readers a content no longer admits, all of them when it can't be read */
  private List<NewsletterContentLinkReader> readClosedReaders(long campaignId) {
    Map<String, ContentLinkReaders> answers = new HashMap<>();
    return newsletterDeliveryStorage.getLinkReaders(campaignId)
                                    .stream()
                                    .filter(reader -> !isStillAdmitted(reader,
                                                                       answers.computeIfAbsent(reader.objectType() + ":" + reader.objectId(),
                                                                                               _ -> readReaders(reader.objectType(), reader.objectId()))))
                                    .toList();
  }

  private ContentLinkReaders readReaders(String objectType, String objectId) {
    try {
      ContentLinkPlugin plugin = contentLinkPluginService.getPlugin(objectType);
      ContentLinkReaders readers = plugin == null ? null : plugin.getReaders(objectId, localeConfigService.getDefaultLocaleConfig().getLocale());
      return readers == null ? ContentLinkReaders.UNKNOWN : readers;
    } catch (Exception e) {
      LOG.debug("The readers of the content {}:{} can't be read, its link is shown as restricted", objectType, objectId, e);
      return ContentLinkReaders.UNKNOWN;
    }
  }

  private static boolean isStillAdmitted(NewsletterContentLinkReader reader, ContentLinkReaders readers) {
    return switch (reader.kind()) {
    case ALL_USERS -> readers.allUsers();
    case GROUP -> readers.allUsers() || readers.groups().contains(reader.reader());
    case ADDRESS -> StringUtils.isNotBlank(readers.address());
    };
  }

}
