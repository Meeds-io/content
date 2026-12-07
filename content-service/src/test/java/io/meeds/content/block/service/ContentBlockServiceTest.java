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
package io.meeds.content.block.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.page.PageContext;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.page.PageState;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.MembershipEntry;

import io.meeds.content.AbstractSpringConfigurationTest;
import io.meeds.content.block.constant.ContentBlockScope;
import io.meeds.content.block.entity.ContentBlockEntity;
import io.meeds.content.block.model.ContentBlock;
import io.meeds.content.block.model.ContentBlockView;
import io.meeds.content.block.plugin.ButtonBlockTypePlugin;
import io.meeds.content.block.storage.ContentBlockStorage;
import io.meeds.content.block.util.ContentBlockSettingsUtils;
import io.meeds.social.cms.service.CMSService;

import lombok.SneakyThrows;

public class ContentBlockServiceTest extends AbstractSpringConfigurationTest { // NOSONAR

  private static final String USERS_GROUP          = "*:/platform/users";

  private static final String ADMINISTRATORS_GROUP = "*:/platform/administrators";

  private static final Identity ADMINISTRATOR      = new Identity("blockAdmin",
                                                                  Arrays.asList(MembershipEntry.parse(ADMINISTRATORS_GROUP),
                                                                                MembershipEntry.parse(USERS_GROUP)));

  private static final Identity USER               = new Identity("blockUser", Arrays.asList(MembershipEntry.parse(USERS_GROUP)));

  @Autowired
  private ContentBlockService contentBlockService;

  @Autowired
  private CMSService          cmsService;

  @Autowired
  private ContentBlockStorage contentBlockStorage;

  private LayoutService       layoutService;

  @Before
  @Override
  public void setUp() {
    super.setUp();
    layoutService = getContainer().getComponentInstanceOfType(LayoutService.class);
  }

  @Test
  public void testInitBlock() {
    String name = initBlock("serviceInitBlock", true);

    ContentBlock block = contentBlockService.getBlock(name);
    assertNotNull(block);
    assertTrue(block.id() > 0);
    assertEquals(name, block.name());
    assertEquals(ButtonBlockTypePlugin.TYPE, block.type());
    assertEquals(ContentBlockScope.PAGE, block.scope());
    assertNull(block.settings());
    assertNotNull(block.lastModified());

    // A second first render of the window keeps the block
    contentBlockService.initBlock(name, ButtonBlockTypePlugin.TYPE);
    assertEquals(block.id(), contentBlockService.getBlock(name).id());
    restartTransaction();
    assertEquals(1, contentBlockDAO.count());
  }

  @Test
  public void testImageUploadLimitIsThePlatformOne() {
    // exo.uploadLimit, which the test container leaves at its default
    assertEquals(10, contentBlockService.getImageUploadLimit());
    // A limit under 1 sets none, for the platform's uploads as for a block's check
    ReflectionTestUtils.setField(contentBlockService, "imageUploadLimit", -1);
    try {
      assertEquals(0, contentBlockService.getImageUploadLimit());
    } finally {
      ReflectionTestUtils.setField(contentBlockService, "imageUploadLimit", 10);
    }
  }

  @Test
  public void testTheEngineRefusesASecondBlockOfTheSameName() {
    contentBlockStorage.createBlock("serviceDuplicateBlock", ButtonBlockTypePlugin.TYPE, ContentBlockScope.PAGE, null);
    restartTransaction();
    // What initBlock catches when two first renders of a window race
    assertThrows(DataAccessException.class,
                 () -> contentBlockStorage.createBlock("serviceDuplicateBlock", ButtonBlockTypePlugin.TYPE, ContentBlockScope.PAGE, null));
  }

  @Test
  @SneakyThrows
  public void testTextStoredUnderARegionalLanguageForm() {
    String name = initBlock("serviceRegionalBlock", true);
    Map<String, Object> label = new LinkedHashMap<>();
    label.put("de", "Kontakt");
    label.put("pt_BR", "Contato");
    contentBlockService.saveBlock(name, Map.of("label", label), ADMINISTRATOR);

    assertEquals("Contato", contentBlockService.getBlockView(name, "pt-BR", null).settings().get("label"));
    assertEquals("Contato", contentBlockService.getBlockView(name, "pt_BR", null).settings().get("label"));
    // Neither Italian nor the platform's language is written: the first one stored
    assertEquals("Kontakt", contentBlockService.getBlockView(name, "it", null).settings().get("label"));
  }

  @Test
  public void testInitBlockOfAnUnknownType() {
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> contentBlockService.initBlock("serviceUnknownType", "unknown"));
    assertEquals(ContentBlockService.UNKNOWN_TYPE, exception.getMessage());
    assertThrows(IllegalArgumentException.class, () -> contentBlockService.initBlock(" ", ButtonBlockTypePlugin.TYPE));
    assertNull(contentBlockService.getBlock("serviceUnknownType"));
    assertNull(contentBlockService.getBlock(null));
  }

  @Test
  @SneakyThrows
  public void testSaveBlockIsReadAtOnce() {
    String name = initBlock("serviceSaveBlock", true);
    // The block is in the cache before it is saved
    assertTrue(contentBlockService.getBlockView(name, "en", null).settings().isEmpty());

    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("label", Map.of("en", "Contact us"));
    settings.put("style", "primary");
    ContentBlockView saved = contentBlockService.saveBlock(name, settings, ADMINISTRATOR);
    assertEquals(settings, saved.settings());
    assertTrue(saved.canEdit());

    ContentBlockView read = contentBlockService.getBlockView(name, "en", null);
    assertEquals("Contact us", read.settings().get("label"));
    assertEquals("primary", read.settings().get("style"));
    assertFalse(read.canEdit());
    assertEquals(settings, contentBlockService.getBlockForEdit(name, ADMINISTRATOR).settings());
  }

  @Test
  @SneakyThrows
  public void testRights() {
    String publicName = initBlock("servicePublicBlock", true);
    String restrictedName = initBlock("serviceRestrictedBlock", false);

    assertTrue(contentBlockService.hasAccessPermission(publicName, null));
    assertFalse(contentBlockService.hasEditPermission(publicName, null));
    assertFalse(contentBlockService.hasAccessPermission(restrictedName, null));
    assertTrue(contentBlockService.hasAccessPermission(restrictedName, USER));
    assertFalse(contentBlockService.hasEditPermission(restrictedName, USER));
    assertTrue(contentBlockService.hasEditPermission(restrictedName, ADMINISTRATOR));
    assertFalse(contentBlockService.hasAccessPermission("serviceUnknownBlock", ADMINISTRATOR));
    assertFalse(contentBlockService.hasEditPermission("serviceUnknownBlock", ADMINISTRATOR));

    assertThrows(ObjectNotFoundException.class, () -> contentBlockService.getBlockView(restrictedName, null, null));
    assertThrows(ObjectNotFoundException.class, () -> contentBlockService.getBlockForEdit(restrictedName, null));
    assertThrows(ObjectNotFoundException.class, () -> contentBlockService.saveBlock(restrictedName, Map.of(), null));
    assertThrows(ObjectNotFoundException.class, () -> contentBlockService.getBlockView("serviceUnknownBlock", null, ADMINISTRATOR));
    assertThrows(IllegalAccessException.class, () -> contentBlockService.getBlockForEdit(publicName, null));
    assertThrows(IllegalAccessException.class, () -> contentBlockService.getBlockForEdit(restrictedName, USER));
    assertThrows(IllegalAccessException.class, () -> contentBlockService.saveBlock(restrictedName, Map.of("style", "text"), USER));
    assertNull(contentBlockService.getBlock(restrictedName).settings());
  }

  @Test
  public void testBlockWithNoPageIsNotReadable() {
    // A block row whose name was never bound to a page: nobody reads it,
    // an administrator included
    restartTransaction();
    contentBlockDAO.save(new ContentBlockEntity(null,
                                                "serviceOrphanBlock",
                                                ButtonBlockTypePlugin.TYPE,
                                                ContentBlockScope.PAGE,
                                                null,
                                                null,
                                                null,
                                                java.time.Instant.now()));
    restartTransaction();
    assertFalse(contentBlockService.hasAccessPermission("serviceOrphanBlock", null));
    assertFalse(contentBlockService.hasAccessPermission("serviceOrphanBlock", ADMINISTRATOR));
    assertFalse(contentBlockService.hasEditPermission("serviceOrphanBlock", ADMINISTRATOR));
    assertThrows(ObjectNotFoundException.class, () -> contentBlockService.getBlockView("serviceOrphanBlock", null, null));
  }

  @Test
  public void testBlockOfAnotherScopeIsNotReadableThroughItsPage() {
    String name = initBlock("serviceSiteScopedBlock", true);
    restartTransaction();
    ContentBlockEntity entity = contentBlockDAO.findByName(name);
    entity.setScope(ContentBlockScope.SITE);
    contentBlockDAO.save(entity);
    restartTransaction();
    getContainer().getComponentInstanceOfType(org.exoplatform.services.cache.CacheService.class)
                  .getCacheInstance(io.meeds.content.block.storage.ContentBlockStorage.CACHE_NAME)
                  .clearCache();

    assertFalse(contentBlockService.hasAccessPermission(name, ADMINISTRATOR));
    assertFalse(contentBlockService.hasEditPermission(name, ADMINISTRATOR));
  }

  @Test
  public void testSaveBlockRefusedLeavesTheBlockUnchanged() throws Exception {
    String name = initBlock("serviceRefusedBlock", true);
    contentBlockService.saveBlock(name, Map.of("style", "primary"), ADMINISTRATOR);

    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> contentBlockService.saveBlock(name,
                                                                                          Map.of("style", "danger"),
                                                                                          ADMINISTRATOR));
    assertEquals(ContentBlockSettingsUtils.INVALID_VALUE, exception.getMessage());
    assertEquals("primary", contentBlockService.getBlockView(name, null, null).settings().get("style"));
  }

  @SneakyThrows
  private String initBlock(String name, boolean anonymous) {
    String siteType = "portal";
    String siteName = "blocks";
    if (layoutService.getPortalConfig(siteName) == null) {
      PortalConfig portal = new PortalConfig();
      portal.setType(siteType);
      portal.setName(siteName);
      portal.setLocale("en");
      portal.setLabel("Blocks");
      portal.setDescription("Blocks");
      portal.setAccessPermissions(new String[] { UserACL.EVERYONE });
      layoutService.create(portal);
    }
    PageKey pageKey = new PageKey(siteType, siteName, name);
    PageState pageState = new PageState(name,
                                        null,
                                        false,
                                        null,
                                        Collections.singletonList(anonymous ? UserACL.EVERYONE : USERS_GROUP),
                                        ADMINISTRATORS_GROUP);
    layoutService.save(new PageContext(pageKey, pageState));
    cmsService.saveSettingName(ContentBlockService.CONTENT_TYPE, name, pageKey.format(), 0L, 1L);
    contentBlockService.initBlock(name, ButtonBlockTypePlugin.TYPE);
    return name;
  }

}
