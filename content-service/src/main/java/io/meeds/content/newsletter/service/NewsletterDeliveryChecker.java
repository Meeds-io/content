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
import java.util.function.Function;
import java.util.function.Predicate;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import org.exoplatform.commons.api.notification.model.UserSetting;
import org.exoplatform.commons.api.notification.service.setting.PluginSettingService;
import org.exoplatform.commons.api.notification.service.setting.UserSettingService;
import org.exoplatform.commons.notification.channel.MailChannel;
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
import io.meeds.content.activitylist.model.ActivityListSelection;
import io.meeds.content.activitylist.service.ActivityListService;
import io.meeds.content.newsletter.constant.CampaignItemAccess;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.ContentLinkReaderKind;
import io.meeds.content.newsletter.constant.DeliveryRecipientType;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAddressedEmail;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterCampaignItem;
import io.meeds.content.newsletter.model.NewsletterContentLink;
import io.meeds.content.newsletter.model.NewsletterContentLinkReader;
import io.meeds.content.newsletter.model.NewsletterContentLinkVersions;
import io.meeds.content.newsletter.model.NewsletterDelivery;
import io.meeds.content.newsletter.model.NewsletterNarrowing;
import io.meeds.content.newsletter.model.NewsletterPreparation;
import io.meeds.content.newsletter.model.NewsletterSending;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterDeliveryStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;
import io.meeds.content.newsletter.util.NewsletterContentLinkUtils;
import io.meeds.content.newsletter.util.NewsletterEmailAddressUtils;
import io.meeds.layout.model.AudienceAccess;
import io.meeds.social.cms.model.ContentLinkReaders;
import io.meeds.social.cms.plugin.ContentLinkPlugin;
import io.meeds.social.cms.service.ContentLinkPluginService;

/**
 * Says, right before an email leaves, whether its recipient still gets it and
 * what it shows them. It writes nothing. Who may open the contents is read once
 * for the emails of a batch: narrowed meanwhile, it reaches the next batch. All
 * the rest is read for each email: changed after that, it reaches that email
 * alone.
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
      ActivityListSelection selection = new ActivityListSelection(item.objectType(), item.objectId());
      NewsletterCampaignItem current = narrow(item, activityListService.getItemAccess(selection));
      if (current != item) {
        narrowed.add(current);
      }
      boolean openToAddresses = access.isEveryUserRecipient() ? current == item
                                                              : activityListService.isItemOpen(selection, ActivityListAudience.lastEditor(access.editor()));
      if (!openToAddresses && !item.closedToAddresses()) {
        closed.add(item.id());
      }
    }
    return new NewsletterNarrowing(narrowed, closed, readClosedReaders(campaignId));
  }

  /**
   * @return what the campaign's deliveries are checked against, null when it is
   *         no longer being sent or its newsletter was deleted
   */
  public NewsletterSending readSending(long campaignId) {
    if (!isSending(campaignId)) {
      return null;
    }
    return new NewsletterSending(newsletterStorage.getCampaignAudience(campaignId),
                                 newsletterCampaignStorage.getEmail(campaignId),
                                 newsletterDeliveryStorage.getItems(campaignId),
                                 newsletterDeliveryStorage.getLinkReaders(campaignId));
  }

  /**
   * @return the email as the recipient gets it, null when they no longer do,
   *         when the campaign is no longer being sent or when its newsletter
   *         was deleted
   */
  public NewsletterAddressedEmail getEmail(NewsletterDelivery delivery, NewsletterSending sending) {
    if (!isSending(delivery.campaignId())) {
      return null;
    }
    return delivery.recipientType() == DeliveryRecipientType.USER ? getUserEmail(delivery.recipientId(), sending)
                                                                  : getAddressEmail(delivery.recipientId(), sending);
  }

  private boolean isSending(long campaignId) {
    NewsletterCampaign campaign = newsletterStorage.getCampaign(campaignId);
    Newsletter newsletter = campaign == null ? null : newsletterStorage.getNewsletter(campaign.newsletterId());
    return newsletter != null && !newsletter.deleted() && campaign.status() == CampaignStatus.SENDING;
  }

  private NewsletterAddressedEmail getUserEmail(long identityId, NewsletterSending sending) {
    Identity identity = identityManager.getIdentity(identityId);
    if (identity == null || !identity.isEnable() || identity.isDeleted()) {
      return null;
    }
    String username = identity.getRemoteId();
    org.exoplatform.services.security.Identity aclIdentity = userAcl.getUserIdentity(username);
    if (aclIdentity == null
        || !newsletterService.isInAudience(sending.audience(), aclIdentity, username)
        || !receivesEmails(username)
        || !sending.items().stream().allMatch(item -> admits(item, username))) {
      return null;
    }
    String address = identity.getProfile() == null ? null : identity.getProfile().getEmail();
    if (!NewsletterEmailAddressUtils.isValid(StringUtils.defaultString(address))) {
      return null;
    }
    return toEmail(sending,
                   address,
                   reader -> reader.kind() == ContentLinkReaderKind.ALL_USERS
                             || reader.kind() == ContentLinkReaderKind.GROUP && aclIdentity.isMemberOf(reader.reader()),
                   NewsletterContentLinkVersions::toUsersLink);
  }

  private NewsletterAddressedEmail getAddressEmail(long emailId, NewsletterSending sending) {
    String address = newsletterStorage.getSubscribedAddress(emailId);
    if (address == null || sending.items().stream().anyMatch(NewsletterCampaignItem::closedToAddresses)) {
      return null;
    }
    return toEmail(sending, address, reader -> reader.kind() == ContentLinkReaderKind.ADDRESS, NewsletterContentLinkVersions::toPublicLink);
  }

  /** Each content link shows its title when a stored reader admits the recipient, else its mark */
  private NewsletterAddressedEmail toEmail(NewsletterSending sending,
                                           String address,
                                           Predicate<NewsletterContentLinkReader> admitted,
                                           Function<NewsletterContentLinkVersions, NewsletterContentLink> title) {
    List<NewsletterContentLinkReader> readers = sending.linkReaders().stream().filter(admitted).toList();
    return new NewsletterAddressedEmail(NewsletterContentLinkUtils.toReaderEmail(sending.email(),
                                                                                 link -> readers.stream().anyMatch(reader -> isOf(reader, link)) ? title.apply(link)
                                                                                                                                                 : link.toMark()),
                                        address);
  }

  private static boolean isOf(NewsletterContentLinkReader reader, NewsletterContentLinkVersions link) {
    return reader.objectType().equals(link.objectType()) && reader.objectId().equals(link.objectId());
  }

  /** The platform's own rules for an email it sends a user */
  private boolean receivesEmails(String username) {
    if (!pluginSettingService.isChannelActive(MailChannel.ID)) {
      return false;
    }
    UserSetting setting = userSettingService.get(username);
    return setting != null && setting.isEnabled() && setting.isChannelGloballyActive(MailChannel.ID);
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

  /** @return the item itself unless its access is narrower now */
  private static NewsletterCampaignItem narrow(NewsletterCampaignItem item, ActivityListItemAccess access) {
    if (access == null || access.allUsers() || item.access() == CampaignItemAccess.NO_USER) {
      return item;
    } else if (access.spaceId() <= 0 || item.access() == CampaignItemAccess.SPACE && item.spaceId() != access.spaceId()) {
      return new NewsletterCampaignItem(item.id(), item.objectType(), item.objectId(), CampaignItemAccess.NO_USER, 0, item.closedToAddresses());
    } else if (item.access() == CampaignItemAccess.SPACE) {
      return item;
    }
    return new NewsletterCampaignItem(item.id(),
                                      item.objectType(),
                                      item.objectId(),
                                      CampaignItemAccess.SPACE,
                                      access.spaceId(),
                                      item.closedToAddresses());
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
