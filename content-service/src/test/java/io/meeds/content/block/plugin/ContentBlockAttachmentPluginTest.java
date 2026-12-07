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
package io.meeds.content.block.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.content.block.service.ContentBlockService;
import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.service.CMSService;

@ExtendWith(MockitoExtension.class)
class ContentBlockAttachmentPluginTest {

  private static final String   NAME = "spaceBlock";

  @Mock
  private CMSService            cmsService;

  @Mock
  private SpaceService          spaceService;

  @Mock
  private IdentityManager       identityManager;

  @InjectMocks
  private ContentBlockAttachmentPlugin plugin;

  @Test
  void testTheImagesOfABlockOfASpaceGoToItsMembers() throws Exception {
    CMSSetting setting = mock(CMSSetting.class);
    when(setting.getSpaceId()).thenReturn(2L);
    when(cmsService.getSetting(ContentBlockService.CONTENT_TYPE, NAME)).thenReturn(setting);
    Space space = mock(Space.class);
    when(space.getPrettyName()).thenReturn("marketing");
    when(spaceService.getSpaceById("2")).thenReturn(space);
    Identity spaceIdentity = mock(Identity.class);
    when(spaceIdentity.getId()).thenReturn("5");
    when(identityManager.getOrCreateSpaceIdentity("marketing")).thenReturn(spaceIdentity);

    assertEquals(2L, plugin.getSpaceId(NAME));
    assertEquals(5L, plugin.getAudienceId(NAME));
  }

  @Test
  void testABlockOfNoSpaceOrOfADeletedOneHasNoAudience() throws Exception {
    assertEquals(0L, plugin.getSpaceId(NAME));
    assertEquals(0L, plugin.getAudienceId(NAME));

    CMSSetting setting = mock(CMSSetting.class);
    when(setting.getSpaceId()).thenReturn(3L);
    when(cmsService.getSetting(ContentBlockService.CONTENT_TYPE, NAME)).thenReturn(setting);
    assertEquals(3L, plugin.getSpaceId(NAME));
    assertEquals(0L, plugin.getAudienceId(NAME));
  }

}
