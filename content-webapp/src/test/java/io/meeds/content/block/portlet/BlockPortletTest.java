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
package io.meeds.content.block.portlet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.time.Instant;

import javax.portlet.PortletConfig;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import org.exoplatform.container.ExoContainerContext;

import io.meeds.content.block.constant.ContentBlockScope;
import io.meeds.content.block.model.ContentBlock;
import io.meeds.content.block.service.ContentBlockService;
import io.meeds.social.portlet.CMSPortlet;

class BlockPortletTest {

  private static final String                      NAME                = "blockPortletWindow";

  private static final ContentBlockService         CONTENT_BLOCK_SERVICE = mock(ContentBlockService.class);

  private static MockedStatic<ExoContainerContext> containerContext;

  private BlockPortlet                             portlet;

  @BeforeAll
  static void beforeAll() {
    containerContext = Mockito.mockStatic(ExoContainerContext.class);
    containerContext.when(() -> ExoContainerContext.getService(ContentBlockService.class)).thenReturn(CONTENT_BLOCK_SERVICE);
  }

  @AfterAll
  static void afterAll() {
    containerContext.close();
  }

  @BeforeEach
  void setUp() throws Exception {
    clearInvocations(CONTENT_BLOCK_SERVICE);
    PortletConfig config = mock(PortletConfig.class);
    when(config.getInitParameter(BlockPortlet.BLOCK_TYPE_PARAM)).thenReturn("button");
    when(config.getInitParameter("content-type")).thenReturn("another type");
    when(config.getInitParameter("portlet-view-dispatched-file-path")).thenReturn("/WEB-INF/jsp/block.jsp");
    portlet = new BlockPortlet();
    portlet.init(config);
  }

  @Test
  void testWindowIsBoundAsABlock() throws Exception {
    Field contentType = CMSPortlet.class.getDeclaredField("contentType");
    contentType.setAccessible(true);
    // Whatever the descriptor says, the window is bound under the type the block store reads its rights with
    assertEquals(ContentBlockService.CONTENT_TYPE, contentType.get(portlet));
  }

  @Test
  void testBindingRenderCreatesTheBlockOfItsType() {
    portlet.postSettingInit(null, NAME);

    verify(CONTENT_BLOCK_SERVICE).initBlock(NAME, "button");
  }

  @Test
  void testRenderCreatesAMissingBlock() {
    when(CONTENT_BLOCK_SERVICE.getBlock(NAME)).thenReturn(null);

    portlet.setViewRequestAttributes(NAME, null, null);

    verify(CONTENT_BLOCK_SERVICE).initBlock(NAME, "button");
  }

  @Test
  void testRenderKeepsAnExistingBlock() {
    when(CONTENT_BLOCK_SERVICE.getBlock(NAME)).thenReturn(new ContentBlock(1L,
                                                                         NAME,
                                                                         "button",
                                                                         ContentBlockScope.PAGE,
                                                                         null,
                                                                         null,
                                                                         null,
                                                                         Instant.now()));

    portlet.setViewRequestAttributes(NAME, null, null);

    verify(CONTENT_BLOCK_SERVICE, never()).initBlock(NAME, "button");
  }

}
