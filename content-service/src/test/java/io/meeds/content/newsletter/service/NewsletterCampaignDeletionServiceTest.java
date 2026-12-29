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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.exception.ObjectNotFoundException;

import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterCampaignWrite;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;

/**
 * Who may delete a campaign, which campaign is deleted, and what comes only
 * once its deletion is written; the write itself is the writer's, tested on
 * the database apart.
 */
@ExtendWith(MockitoExtension.class)
class NewsletterCampaignDeletionServiceTest {

  private static final long                 NEWSLETTER_ID = 3;

  private static final long                 CAMPAIGN_ID   = 91;

  private static final String               USERNAME      = "mary";

  @Mock
  private NewsletterService                 newsletterService;

  @Mock
  private NewsletterStorage                 newsletterStorage;

  @Mock
  private NewsletterCampaignStorage         newsletterCampaignStorage;

  @Mock
  private NewsletterCampaignWriter          newsletterCampaignWriter;

  @Mock
  private NewsletterPictureService          newsletterPictureService;

  @InjectMocks
  private NewsletterCampaignDeletionService service;

  /** The pictures' files go after the write, never before: a deletion that is rolled back keeps what its emails show */
  @Test
  void testAManagerDeletesASentCampaignThenItsPictures() throws Exception {
    when(newsletterStorage.getCampaign(CAMPAIGN_ID)).thenReturn(campaign(CampaignKind.CAMPAIGN, CampaignStatus.SENT));
    when(newsletterService.canManage(NEWSLETTER_ID, USERNAME)).thenReturn(true);
    when(newsletterCampaignWriter.deleteSent(CAMPAIGN_ID)).thenReturn(NewsletterCampaignWrite.of(List.of(51L, 52L)));

    service.delete(CAMPAIGN_ID, USERNAME);

    InOrder order = inOrder(newsletterCampaignWriter, newsletterPictureService, newsletterCampaignStorage);
    order.verify(newsletterCampaignWriter).deleteSent(CAMPAIGN_ID);
    order.verify(newsletterPictureService).deleteCopies(List.of(51L, 52L));
    order.verify(newsletterCampaignStorage).evictPageNumbers(CAMPAIGN_ID);
  }

  /** The numbers kept for its page are forgotten last: a cache that fails leaves the campaign deleted and its pictures too */
  @Test
  void testACacheThatFailsStopsNothingOfADeletion() throws Exception {
    when(newsletterStorage.getCampaign(CAMPAIGN_ID)).thenReturn(campaign(CampaignKind.CAMPAIGN, CampaignStatus.SENT));
    when(newsletterService.canManage(NEWSLETTER_ID, USERNAME)).thenReturn(true);
    when(newsletterCampaignWriter.deleteSent(CAMPAIGN_ID)).thenReturn(NewsletterCampaignWrite.of(List.of(51L)));
    doThrow(new IllegalStateException("no cache")).when(newsletterCampaignStorage).evictPageNumbers(CAMPAIGN_ID);

    service.delete(CAMPAIGN_ID, USERNAME);

    verify(newsletterPictureService).deleteCopies(List.of(51L));
  }

  /**
   * The right asked is the one on the newsletter, read whether it is deleted
   * or not: the campaigns a deleted newsletter keeps are deleted this way
   */
  @Test
  void testACampaignOfANewsletterTheUserDoesNotManageIsNoneToThem() {
    when(newsletterStorage.getCampaign(CAMPAIGN_ID)).thenReturn(campaign(CampaignKind.CAMPAIGN, CampaignStatus.SENT));
    when(newsletterService.canManage(NEWSLETTER_ID, USERNAME)).thenReturn(false);

    assertThrows(ObjectNotFoundException.class, () -> service.delete(CAMPAIGN_ID, USERNAME));

    verify(newsletterService).canManage(NEWSLETTER_ID, USERNAME);
    verify(newsletterCampaignWriter, never()).deleteSent(anyLong());
    verifyNoInteractions(newsletterPictureService, newsletterCampaignStorage);
  }

  @Test
  void testAnUnknownCampaignAndATestAreNotFound() {
    when(newsletterStorage.getCampaign(CAMPAIGN_ID)).thenReturn(null, campaign(CampaignKind.TEST, CampaignStatus.SENT));

    assertThrows(ObjectNotFoundException.class, () -> service.delete(CAMPAIGN_ID, USERNAME));
    assertThrows(ObjectNotFoundException.class, () -> service.delete(CAMPAIGN_ID, USERNAME));

    verifyNoInteractions(newsletterService, newsletterCampaignWriter, newsletterPictureService);
  }

  @Test
  void testACampaignThatIsNotSentIsRefusedWithItsCode() {
    when(newsletterService.canManage(NEWSLETTER_ID, USERNAME)).thenReturn(true);
    for (CampaignStatus status : CampaignStatus.values()) {
      if (status != CampaignStatus.SENT) {
        when(newsletterStorage.getCampaign(CAMPAIGN_ID)).thenReturn(campaign(CampaignKind.CAMPAIGN, status));
        NewsletterCampaignRefusedException refusal = assertThrows(NewsletterCampaignRefusedException.class, () -> service.delete(CAMPAIGN_ID, USERNAME), status.name());
        assertEquals("newsletter.campaign.notSent", refusal.getMessage());
      }
    }
    verify(newsletterCampaignWriter, never()).deleteSent(anyLong());
    verifyNoInteractions(newsletterPictureService);
  }

  /**
   * A write the database refuses, as when a recipient unsubscribes from the
   * campaign meanwhile, left nothing: it is made again once, and a second
   * refusal is the caller's
   */
  @Test
  void testARefusedDeletionIsMadeAgainOnce() throws Exception {
    when(newsletterStorage.getCampaign(CAMPAIGN_ID)).thenReturn(campaign(CampaignKind.CAMPAIGN, CampaignStatus.SENT));
    when(newsletterService.canManage(NEWSLETTER_ID, USERNAME)).thenReturn(true);
    when(newsletterCampaignWriter.deleteSent(CAMPAIGN_ID)).thenThrow(new IllegalStateException("foreign key"))
                                                          .thenReturn(NewsletterCampaignWrite.of(List.of(51L)))
                                                          .thenThrow(new IllegalStateException("foreign key"), new IllegalStateException("again"));

    service.delete(CAMPAIGN_ID, USERNAME);

    verify(newsletterCampaignWriter, times(2)).deleteSent(CAMPAIGN_ID);
    verify(newsletterPictureService).deleteCopies(List.of(51L));

    IllegalStateException refusal = assertThrows(IllegalStateException.class, () -> service.delete(CAMPAIGN_ID, USERNAME));
    assertEquals("again", refusal.getMessage());
    verify(newsletterCampaignWriter, times(4)).deleteSent(CAMPAIGN_ID);
    verify(newsletterPictureService).deleteCopies(List.of(51L));
  }

  /** Read sent, then deleted by another manager before this write: not found, and no file is deleted twice */
  @Test
  void testACampaignAnotherDeletionTookMeanwhileIsNotFound() {
    when(newsletterStorage.getCampaign(CAMPAIGN_ID)).thenReturn(campaign(CampaignKind.CAMPAIGN, CampaignStatus.SENT));
    when(newsletterService.canManage(NEWSLETTER_ID, USERNAME)).thenReturn(true);
    when(newsletterCampaignWriter.deleteSent(CAMPAIGN_ID)).thenReturn(NewsletterCampaignWrite.REFUSED);

    assertThrows(ObjectNotFoundException.class, () -> service.delete(CAMPAIGN_ID, USERNAME));

    verify(newsletterPictureService, never()).deleteCopies(anyList());
    verifyNoInteractions(newsletterCampaignStorage);
  }

  private static NewsletterCampaign campaign(CampaignKind kind, CampaignStatus status) {
    return new NewsletterCampaign(CAMPAIGN_ID, NEWSLETTER_ID, kind, LocalDate.of(2026, 12, 25), 1, null, status, null, Instant.parse("2026-12-25T17:00:00Z"));
  }

}
