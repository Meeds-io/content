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
package io.meeds.content.newsletter.plugin;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.portal.mop.page.PageKey;

import io.meeds.content.newsletter.service.NewsletterRecipientsService;
import io.meeds.layout.model.AudienceAccess;

@ExtendWith(MockitoExtension.class)
class NewsletterPageAudiencePluginTest {

  @Mock
  private NewsletterRecipientsService  newsletterRecipientsService;

  @InjectMocks
  private NewsletterPageAudiencePlugin plugin;

  /** The plugin carries no decision: the service answers */
  @Test
  void thePluginAnswersWhatTheServiceAnswers() {
    PageKey page = PageKey.parse("portal::newsletters::nl3_live");
    AudienceAccess access = AudienceAccess.editor("mary");
    when(newsletterRecipientsService.getPageAudienceAccess(page, "mary")).thenReturn(access);

    assertSame(access, plugin.getAudienceAccess(page, "mary"));
  }

}
