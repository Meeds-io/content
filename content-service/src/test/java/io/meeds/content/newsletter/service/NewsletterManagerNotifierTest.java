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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.api.notification.NotificationContext;
import org.exoplatform.commons.api.notification.command.NotificationExecutor;
import org.exoplatform.commons.api.notification.model.ArgumentLiteral;
import org.exoplatform.commons.api.notification.model.PluginKey;
import org.exoplatform.commons.notification.impl.NotificationContextImpl;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.content.activitylist.service.ActivityListService;
import io.meeds.content.newsletter.constant.NewsletterContentWarning;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterSkipNotice;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.plugin.NewsletterManagerPlugin;
import io.meeds.content.newsletter.plugin.NewsletterSkippedPlugin;
import io.meeds.content.newsletter.storage.NewsletterStorage;

/**
 * Whom a scheduled newsletter's occurrences are told to, and what a skipped
 * campaign tells them
 */
@ExtendWith(MockitoExtension.class)
class NewsletterManagerNotifierTest {

  private static final long           ID = 3;

  @Mock
  private NewsletterStorage           newsletterStorage;

  @Mock
  private NewsletterService           newsletterService;

  @Mock
  private NewsletterRecipientsService newsletterRecipientsService;

  @Mock
  private IdentityManager             identityManager;

  @Mock
  private ActivityListService         activityListService;

  @InjectMocks
  private NewsletterManagerNotifier   notifier;

  @BeforeEach
  void setUp() {
    identity(1, "mary");
    identity(5, "john");
  }

  @Test
  void theCreatorAndTheLastEditorAreToldWhileTheyManageTheNewsletter() {
    when(newsletterService.canManage(ID, "mary")).thenReturn(true);
    when(newsletterService.canManage(ID, "john")).thenReturn(true);

    assertEquals(List.of("mary", "john"), notifier.getManagersToTell(newsletter(1, 5)));
    // One person in both roles is told once
    assertEquals(List.of("mary"), notifier.getManagersToTell(newsletter(1, 1)));
    // A design no manager saved in the page builder has no last editor
    assertEquals(List.of("mary"), notifier.getManagersToTell(newsletter(1, 0)));
    verify(newsletterService, never()).getManagers(anyLong(), anyInt());
  }

  @Test
  void theOneOfThemWhoStillManagesItIsToldAlone() {
    when(newsletterService.canManage(ID, "mary")).thenReturn(false);
    when(newsletterService.canManage(ID, "john")).thenReturn(true);

    assertEquals(List.of("john"), notifier.getManagersToTell(newsletter(1, 5)));
    verify(newsletterService, never()).getManagers(anyLong(), anyInt());
  }

  @Test
  void everyManagerIsToldOnceNeitherOfThemManagesIt() {
    when(newsletterService.getManagers(ID, 100)).thenReturn(List.of("root", "paul"));

    assertEquals(List.of("root", "paul"), notifier.getManagersToTell(newsletter(1, 5)));
    // An identity that no longer exists manages nothing
    assertEquals(List.of("root", "paul"), notifier.getManagersToTell(newsletter(77, 0)));
  }

  @Test
  void aCampaignThatCouldNotBeSentTellsWhoNoLongerManagesBeforeAFailure() {
    assertEquals(NewsletterSkipNotice.FAILED, NewsletterSkipNotice.of(true));
    assertEquals(NewsletterSkipNotice.NOT_MANAGED, NewsletterSkipNotice.of(false));
  }

  /**
   * The platform's context keeps its values in a map that refuses a null one:
   * the notice of an occurrence to come names no reason, and hands none. The
   * context is the interface, mocked: what is handed is read from its calls,
   * by each argument's key
   */
  @Test
  void theNoticeOfAnOccurrenceToComeHandsNoReasonAndASkippedOneItsOwn() {
    NotificationContext context = mock(NotificationContext.class, RETURNS_SELF);

    NotificationContext notice = NewsletterManagerNotifier.fill(context, List.of("mary"), newsletter(1, 5), Instant.ofEpochMilli(90), "Europe/Paris", null, null);

    assertSame(context, notice);
    Map<String, Object> handed = handed(context);
    assertEquals(List.of("mary"), handed.get(NewsletterManagerPlugin.RECIPIENTS.getKey()));
    assertEquals("3", handed.get(NewsletterManagerPlugin.NEWSLETTER_ID.getKey()));
    assertEquals("Weekly", handed.get(NewsletterManagerPlugin.NEWSLETTER_NAME.getKey()));
    assertEquals("90", handed.get(NewsletterManagerPlugin.RUN.getKey()));
    assertEquals("Europe/Paris", handed.get(NewsletterManagerPlugin.ZONE.getKey()));
    assertFalse(handed.containsKey(NewsletterManagerPlugin.REASON.getKey()));
    assertFalse(handed.containsValue(null));

    NotificationContext skippedContext = mock(NotificationContext.class, RETURNS_SELF);
    NewsletterManagerNotifier.fill(skippedContext, List.of("mary"), newsletter(1, 5), Instant.ofEpochMilli(90), "Europe/Paris", NewsletterSkipNotice.NOT_MANAGED, null);
    assertEquals("NOT_MANAGED", handed(skippedContext).get(NewsletterManagerPlugin.REASON.getKey()));
    assertFalse(handed(skippedContext).containsKey(NewsletterManagerPlugin.WARNING.getKey()));

    NotificationContext warnedContext = mock(NotificationContext.class, RETURNS_SELF);
    NewsletterManagerNotifier.fill(warnedContext, List.of("mary"), newsletter(1, 5), Instant.ofEpochMilli(90), "Europe/Paris", null, NewsletterContentWarning.NO_SELECTION);
    assertEquals("NO_SELECTION", handed(warnedContext).get(NewsletterManagerPlugin.WARNING.getKey()));
    assertFalse(handed(warnedContext).containsKey(NewsletterManagerPlugin.REASON.getKey()));
    assertFalse(handed(warnedContext).containsValue(null));
  }

  /** What was appended to a context, by the key of each argument: two arguments of one type are equal, their keys tell them apart */
  @SuppressWarnings({ "rawtypes", "unchecked" })
  private static Map<String, Object> handed(NotificationContext context) {
    ArgumentCaptor<ArgumentLiteral> arguments = ArgumentCaptor.forClass(ArgumentLiteral.class);
    ArgumentCaptor<Object> values = ArgumentCaptor.forClass(Object.class);
    verify(context, atLeastOnce()).append(arguments.capture(), values.capture());
    Map<String, Object> handed = new HashMap<>();
    for (int i = 0; i < arguments.getAllValues().size(); i++) {
      handed.put(arguments.getAllValues().get(i).getKey(), values.getAllValues().get(i));
    }
    return handed;
  }

  /**
   * A campaign prepared again after an approval is told of as one that is
   * not sent, with its own reason, to those a skipped one is told to
   */
  @Test
  void aCampaignPreparedAgainIsToldOfAsNotSentWithItsOwnReason() {
    when(newsletterStorage.getNewsletter(ID)).thenReturn(newsletter(1, 5));
    when(newsletterService.canManage(ID, "mary")).thenReturn(true);
    when(newsletterService.canManage(ID, "john")).thenReturn(false);
    when(activityListService.getZone()).thenReturn(ZoneId.of("Europe/Paris"));
    NotificationContext context = mock(NotificationContext.class, RETURNS_SELF);
    NotificationExecutor executor = mock(NotificationExecutor.class, RETURNS_SELF);
    when(context.getNotificationExecutor()).thenReturn(executor);

    try (MockedStatic<NotificationContextImpl> contexts = mockStatic(NotificationContextImpl.class)) {
      contexts.when(NotificationContextImpl::cloneInstance).thenReturn(context);
      notifier.notifyChanged(ID, Instant.ofEpochMilli(90));
    }

    ArgumentCaptor<PluginKey> plugin = ArgumentCaptor.forClass(PluginKey.class);
    verify(context).makeCommand(plugin.capture());
    assertEquals(NewsletterSkippedPlugin.ID, plugin.getValue().getId());
    Map<String, Object> handed = handed(context);
    assertEquals("CONTENT_CHANGED", handed.get(NewsletterManagerPlugin.REASON.getKey()));
    assertEquals(List.of("mary"), handed.get(NewsletterManagerPlugin.RECIPIENTS.getKey()));
    assertEquals("90", handed.get(NewsletterManagerPlugin.RUN.getKey()));
    assertFalse(handed.containsKey(NewsletterManagerPlugin.WARNING.getKey()));
    verify(executor).execute(context);
  }

  /** Nothing is handed over for a newsletter deleted since its occurrence was read */
  @Test
  void theManagersOfADeletedNewsletterAreToldNothing() {
    Newsletter deleted = new Newsletter(ID, "Weekly", "This week", "weekly", NewsletterAudienceType.ALL_USERS, 1, 0, 5, NewsletterStatus.SCHEDULED,
                                        true, Instant.EPOCH, Instant.EPOCH, null);
    when(newsletterStorage.getNewsletter(ID)).thenReturn(deleted);
    when(newsletterStorage.getNewsletter(4)).thenReturn(null);

    notifier.notifyRun(ID, Instant.EPOCH, NewsletterContentWarning.NOTHING_NEW);
    notifier.notifyRun(4, Instant.EPOCH, null);
    notifier.notifySkipped(ID, Instant.EPOCH);
    notifier.notifyChanged(ID, Instant.EPOCH);
    notifier.notifyChanged(4, Instant.EPOCH);

    verify(newsletterService, never()).canManage(anyLong(), org.mockito.ArgumentMatchers.anyString());
    verify(newsletterService, never()).getManagers(anyLong(), anyInt());
  }

  private void identity(long id, String username) {
    Identity identity = new Identity(String.valueOf(id));
    identity.setRemoteId(username);
    lenient().when(identityManager.getIdentity(id)).thenReturn(identity);
  }

  private static Newsletter newsletter(long creatorId, long lastEditorId) {
    return new Newsletter(ID, "Weekly", "This week", "weekly", NewsletterAudienceType.ALL_USERS, creatorId, 0, lastEditorId,
                          NewsletterStatus.SCHEDULED, false, Instant.EPOCH, Instant.EPOCH, null);
  }

}
