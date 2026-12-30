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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.File;
import java.lang.reflect.Field;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import javax.portlet.PortletConfig;
import javax.portlet.PortletPreferences;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.rest.api.RestUtils;

import io.meeds.content.block.constant.ContentBlockScope;
import io.meeds.content.block.model.ContentBlock;
import io.meeds.content.block.service.ContentBlockCopyService;
import io.meeds.content.block.service.ContentBlockService;
import io.meeds.social.cms.service.CMSService;
import io.meeds.social.portlet.CMSPortlet;

class BlockPortletTest {

  private static final String                      NAME                = "blockPortletWindow";

  private static final ContentBlockService         CONTENT_BLOCK_SERVICE = mock(ContentBlockService.class);

  private static final ContentBlockCopyService     CONTENT_BLOCK_COPY_SERVICE = mock(ContentBlockCopyService.class);

  // The page content right, which denies everything here: the edit button
  // must follow the block's right instead
  private static final CMSService                  CMS_SERVICE         = mock(CMSService.class);

  private static MockedStatic<ExoContainerContext> containerContext;

  private BlockPortlet                             portlet;

  @BeforeAll
  static void beforeAll() {
    containerContext = Mockito.mockStatic(ExoContainerContext.class);
    containerContext.when(() -> ExoContainerContext.getService(ContentBlockService.class)).thenReturn(CONTENT_BLOCK_SERVICE);
    containerContext.when(() -> ExoContainerContext.getService(ContentBlockCopyService.class))
                    .thenReturn(CONTENT_BLOCK_COPY_SERVICE);
    containerContext.when(() -> ExoContainerContext.getService(CMSService.class)).thenReturn(CMS_SERVICE);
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

    InOrder inOrder = Mockito.inOrder(CONTENT_BLOCK_SERVICE);
    inOrder.verify(CONTENT_BLOCK_SERVICE).initBlock(NAME, "button", null);
    inOrder.verify(CONTENT_BLOCK_SERVICE).updateSiteProperty(NAME);
  }

  @Test
  void testBindingRenderOfACopiedWindowGivesItsBlockTheContentItWasCopiedWithOnce() {
    List<String> savedPreferences = new ArrayList<>();
    BlockPortlet copiedWindow = new BlockPortlet() {
      @Override
      protected void savePreference(String name, String value) {
        savedPreferences.add(name + "=" + value);
      }
    };
    PortletPreferences preferences = mock(PortletPreferences.class);
    when(preferences.getValue(CMSPortlet.DATA_INIT_PREFERENCE_NAME, null)).thenReturn("{\"type\":\"button\"}");
    try (MockedStatic<RestUtils> restUtils = Mockito.mockStatic(RestUtils.class)) {
      restUtils.when(RestUtils::getCurrentUserIdentityId).thenReturn(5L);

      copiedWindow.postSettingInit(preferences, NAME);

      // The block exists before it receives its content, which the window then holds no more
      InOrder inOrder = Mockito.inOrder(CONTENT_BLOCK_SERVICE, CONTENT_BLOCK_COPY_SERVICE);
      inOrder.verify(CONTENT_BLOCK_SERVICE).initBlock(eq(NAME), any(), nullable(SiteKey.class));
      inOrder.verify(CONTENT_BLOCK_COPY_SERVICE).importBlock(NAME, "{\"type\":\"button\"}", 5L);
      assertEquals(List.of(CMSPortlet.DATA_INIT_PREFERENCE_NAME + "=null"), savedPreferences);
      // Its site keeps the property it was copied with, whether its content is imported or refused
      verify(CONTENT_BLOCK_SERVICE, never()).updateSiteProperty(any());

      // A window that was not copied gives its block nothing
      clearInvocations(CONTENT_BLOCK_COPY_SERVICE);
      savedPreferences.clear();
      when(preferences.getValue(CMSPortlet.DATA_INIT_PREFERENCE_NAME, null)).thenReturn(" ");
      copiedWindow.postSettingInit(preferences, NAME);
      verify(CONTENT_BLOCK_COPY_SERVICE, never()).importBlock(any(), any(), anyLong());
      assertEquals(List.of(), savedPreferences);
    }
  }

  @Test
  void testEachBlockApplicationOfTheDescriptorHasItsCopyPlugin() throws Exception {
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
    NodeList portlets = factory.newDocumentBuilder()
                               .parse(new File("src/main/webapp/WEB-INF/portlet.xml"))
                               .getElementsByTagName("portlet");
    List<String> blockPortletNames = new ArrayList<>();
    for (int i = 0; i < portlets.getLength(); i++) {
      Element portletElement = (Element) portlets.item(i);
      if (BlockPortlet.class.getName().equals(portletElement.getElementsByTagName("portlet-class").item(0).getTextContent().trim())) {
        blockPortletNames.add(portletElement.getElementsByTagName("portlet-name").item(0).getTextContent().trim());
      }
    }

    // A block application with no plugin keeps the name of its block when its window is copied, and shares it
    assertEquals(14, blockPortletNames.size());
    assertEquals(new TreeSet<>(blockPortletNames), new TreeSet<>(ContentBlockCopyService.BLOCK_PORTLET_NAMES));
  }

  @Test
  void testRenderCreatesAMissingBlock() {
    when(CONTENT_BLOCK_SERVICE.getBlock(NAME)).thenReturn(null);

    portlet.setViewRequestAttributes(NAME, null, null);

    verify(CONTENT_BLOCK_SERVICE).initBlock(NAME, "button", null);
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

    verify(CONTENT_BLOCK_SERVICE, never()).initBlock(eq(NAME), any(), nullable(SiteKey.class));
  }

  @Test
  void testEditButtonFollowsTheBlockEditRight() {
    Identity identity = new Identity("user");
    when(CONTENT_BLOCK_SERVICE.getBlock(NAME)).thenReturn(existingBlock());

    when(CONTENT_BLOCK_SERVICE.hasEditPermission(NAME, identity)).thenReturn(true);
    assertTrue(portlet.canEdit(NAME, identity));

    when(CONTENT_BLOCK_SERVICE.hasEditPermission(NAME, identity)).thenReturn(false);
    assertFalse(portlet.canEdit(NAME, identity));
  }

  @Test
  void testEditRightIsReadOnceTheMissingBlockIsCreated() {
    Identity identity = new Identity("user");
    when(CONTENT_BLOCK_SERVICE.getBlock(NAME)).thenReturn(null);
    when(CONTENT_BLOCK_SERVICE.hasEditPermission(NAME, identity)).thenReturn(true);

    assertTrue(portlet.canEdit(NAME, identity));

    // The render asks the right before it ensures the block: the right of a
    // block not created yet would be read on nothing
    InOrder inOrder = Mockito.inOrder(CONTENT_BLOCK_SERVICE);
    inOrder.verify(CONTENT_BLOCK_SERVICE).initBlock(NAME, "button", null);
    inOrder.verify(CONTENT_BLOCK_SERVICE).hasEditPermission(NAME, identity);
  }

  private ContentBlock existingBlock() {
    return new ContentBlock(1L, NAME, "button", ContentBlockScope.PAGE, null, null, null, Instant.now());
  }

}
