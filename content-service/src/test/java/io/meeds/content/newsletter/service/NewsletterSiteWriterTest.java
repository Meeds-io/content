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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import io.meeds.common.ContainerTransactional;
import io.meeds.content.newsletter.dao.NewsletterSiteDAO;
import io.meeds.content.newsletter.entity.NewsletterSiteEntity;

/**
 * The creation of the module's site, through the method its transactional one
 * runs; its transaction is pinned on the database by
 * {@link NewsletterSiteWriterTransactionTest}.
 */
@ExtendWith(MockitoExtension.class)
class NewsletterSiteWriterTest {

  @Mock
  private NewsletterSiteDAO    newsletterSiteDAO;

  @Mock
  private NewsletterSiteLayout newsletterSiteLayout;

  @InjectMocks
  private NewsletterSiteWriter newsletterSiteWriter;

  @Test
  void testStoredSiteIsReturnedAndNothingIsCreated() {
    when(newsletterSiteDAO.findById(1L)).thenReturn(Optional.of(new NewsletterSiteEntity(1L, "newsletters-1")));

    assertEquals("newsletters-1", newsletterSiteWriter.createSiteInTransaction());
    verify(newsletterSiteDAO, never()).saveAndFlush(any());
    verify(newsletterSiteLayout, never()).createSite(anyString());
  }

  @Test
  void testRowIsInsertedUnderItsFixedKeyBeforeTheSiteIsCreated() {
    when(newsletterSiteDAO.findById(1L)).thenReturn(Optional.empty());
    when(newsletterSiteLayout.getFirstFreeSiteName("newsletters")).thenReturn("newsletters-2");

    assertEquals("newsletters-2", newsletterSiteWriter.createSiteInTransaction());
    InOrder order = inOrder(newsletterSiteDAO, newsletterSiteLayout);
    order.verify(newsletterSiteDAO).saveAndFlush(new NewsletterSiteEntity(1L, "newsletters-2"));
    order.verify(newsletterSiteLayout).createSite("newsletters-2");
  }

  @Test
  void testRefusedRowCreatesNoSite() {
    when(newsletterSiteDAO.findById(1L)).thenReturn(Optional.empty());
    when(newsletterSiteLayout.getFirstFreeSiteName("newsletters")).thenReturn("newsletters");
    IllegalStateException refused = new IllegalStateException("duplicate key");
    when(newsletterSiteDAO.saveAndFlush(any())).thenThrow(refused);

    assertSame(refused, assertThrows(IllegalStateException.class, () -> newsletterSiteWriter.createSiteInTransaction()));
    verify(newsletterSiteLayout, never()).createSite(anyString());
  }

  /**
   * The row and the site commit together or not at all: kills the mutant
   * removing {@code atomic = true}, or the annotation, from
   * {@link NewsletterSiteWriter#createSite()}, which a call of the method
   * through its seam cannot see.
   */
  @Test
  void testCreationIsOneAtomicTransaction() throws Exception {
    ContainerTransactional transactional = NewsletterSiteWriter.class.getMethod("createSite")
                                                                     .getAnnotation(ContainerTransactional.class);
    assertTrue(transactional != null && transactional.atomic());
  }

}
