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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import io.meeds.content.newsletter.dao.NewsletterSiteDAO;
import io.meeds.content.newsletter.entity.NewsletterSiteEntity;

@ExtendWith(MockitoExtension.class)
class NewsletterSiteServiceTest {

  @Mock
  private NewsletterSiteDAO     newsletterSiteDAO;

  @Mock
  private NewsletterSiteWriter  newsletterSiteWriter;

  @Mock
  private NewsletterSiteLayout  newsletterSiteLayout;

  @InjectMocks
  private NewsletterSiteService newsletterSiteService;

  @Test
  void testSiteNameIsReadOnceFound() {
    when(newsletterSiteDAO.findById(1L)).thenReturn(Optional.empty(), Optional.of(new NewsletterSiteEntity(1L, "newsletters")));

    assertNull(newsletterSiteService.getSiteName());
    assertEquals("newsletters", newsletterSiteService.getSiteName());
    assertEquals("newsletters", newsletterSiteService.getSiteName());
    verify(newsletterSiteDAO, times(2)).findById(1L);
  }

  @Test
  void testRowIsReadOnlyForAPortalSiteTheModulesSiteCanBe() {
    assertFalse(newsletterSiteService.isModuleSite("group", "newsletters"));
    assertFalse(newsletterSiteService.isModuleSite("portal", "dw"));
    assertFalse(newsletterSiteService.isModuleSite("portal", "newsletters-x"));
    assertFalse(newsletterSiteService.isModuleSite("portal", null));
    verify(newsletterSiteDAO, never()).findById(anyLong());

    when(newsletterSiteDAO.findById(1L)).thenReturn(Optional.of(new NewsletterSiteEntity(1L, "newsletters-1")));
    assertFalse(newsletterSiteService.isModuleSite("portal", "newsletters"));
    assertTrue(newsletterSiteService.isModuleSite("portal", "newsletters-1"));
    assertFalse(newsletterSiteService.isModuleSite("portal", "newsletters-2"));
    verify(newsletterSiteDAO, times(1)).findById(1L);
  }

  /**
   * A stored site named as the module's could be, while no row exists, is
   * another owner's: the row is not read again at the next page checks of
   * that same site. A site of another id under that name, stored since the
   * first one was deleted, is read again at once: it may be the module's.
   */
  @Test
  void testAnotherOwnersSiteOfThatNameIsNotReadAgainAtEachCheck() {
    when(newsletterSiteDAO.findById(1L)).thenReturn(Optional.empty());
    when(newsletterSiteLayout.getStoredSiteId("newsletters")).thenReturn(12L);

    assertFalse(newsletterSiteService.isModuleSite("portal", "newsletters"));
    assertFalse(newsletterSiteService.isModuleSite("portal", "newsletters"));
    assertFalse(newsletterSiteService.isModuleSite("portal", "newsletters"));
    verify(newsletterSiteDAO, times(1)).findById(1L);

    when(newsletterSiteLayout.getStoredSiteId("newsletters")).thenReturn(13L);
    when(newsletterSiteDAO.findById(1L)).thenReturn(Optional.of(new NewsletterSiteEntity(1L, "newsletters")));

    assertTrue(newsletterSiteService.isModuleSite("portal", "newsletters"), "the module's own site, stored under the freed name");
  }

  @Test
  void testNoSiteIsClaimedBeforeItExists() {
    when(newsletterSiteDAO.findById(1L)).thenReturn(Optional.empty());

    assertFalse(newsletterSiteService.isModuleSite("portal", "newsletters"));
    assertFalse(newsletterSiteService.isModuleSite("portal", "newsletters"));
    verify(newsletterSiteDAO, times(2)).findById(1L);
  }

  @Test
  void testStoredSiteIsNotCreatedAgain() {
    when(newsletterSiteDAO.findById(1L)).thenReturn(Optional.of(new NewsletterSiteEntity(1L, "newsletters")));

    assertEquals("newsletters", newsletterSiteService.getOrCreateSite());
    verify(newsletterSiteWriter, never()).createSite();
  }

  @Test
  void testCreationIsTriedAgainInANewTransactionAfterAFailure() {
    when(newsletterSiteDAO.findById(1L)).thenReturn(Optional.empty());
    when(newsletterSiteWriter.createSite()).thenThrow(new IllegalStateException("duplicate key"))
                                           .thenThrow(new IllegalStateException("taken name"))
                                           .thenReturn("newsletters-1");

    assertEquals("newsletters-1", newsletterSiteService.getOrCreateSite());
    assertEquals("newsletters-1", newsletterSiteService.getSiteName());
    verify(newsletterSiteWriter, times(3)).createSite();
  }

  @Test
  void testThirdFailedCreationIsReported() {
    when(newsletterSiteDAO.findById(1L)).thenReturn(Optional.empty());
    IllegalStateException last = new IllegalStateException("third");
    when(newsletterSiteWriter.createSite()).thenThrow(new IllegalStateException("first"))
                                           .thenThrow(new IllegalStateException("second"))
                                           .thenThrow(last);

    IllegalStateException reported = assertThrows(IllegalStateException.class, () -> newsletterSiteService.getOrCreateSite());
    assertSame(last, reported.getCause());
    verify(newsletterSiteWriter, times(3)).createSite();
  }

}
