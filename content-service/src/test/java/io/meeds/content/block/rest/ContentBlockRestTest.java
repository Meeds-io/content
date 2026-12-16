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
package io.meeds.content.block.rest;

import static io.meeds.social.util.JsonUtils.toJsonString;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mockStatic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.page.PageContext;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.page.PageState;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.IdentityRegistry;
import org.exoplatform.services.security.MembershipEntry;
import org.exoplatform.social.rest.api.RestUtils;

import io.meeds.content.AbstractSpringConfigurationTest;
import io.meeds.content.block.exception.ContentBlockSaveInProgressException;
import io.meeds.content.block.plugin.ButtonBlockTypePlugin;
import io.meeds.content.block.plugin.CardsGridBlockTypePlugin;
import io.meeds.content.block.rest.model.ContentBlockRestEntity;
import io.meeds.content.block.service.ContentBlockImageWriter;
import io.meeds.content.block.service.ContentBlockLock;
import io.meeds.content.block.service.ContentBlockService;
import io.meeds.content.block.util.ContentBlockSettingsUtils;
import io.meeds.social.cms.service.CMSService;
import io.meeds.social.util.JsonUtils;

import jakarta.servlet.Filter;
import lombok.SneakyThrows;

public class ContentBlockRestTest extends AbstractSpringConfigurationTest { // NOSONAR

  private static final String            REST_PATH            = "/blocks/";

  private static final String            USERNAME             = "simple";

  private static final String            TEST_PASSWORD        = "testPassword";

  private static final String            USERS_GROUP          = "*:/platform/users";

  private static final String            ADMINISTRATORS_GROUP = "*:/platform/administrators";

  private static final String            PRIVATE_NO_CACHE     = "no-cache, private";

  private static MockedStatic<RestUtils> REST_UTILS;                                        // NOSONAR

  @Autowired
  private ContentBlockService            contentBlockService;

  @Autowired
  private ContentBlockImageWriter        contentBlockImageWriter;

  @Autowired
  private CMSService                     cmsService;

  private LayoutService                  layoutService;

  private IdentityRegistry               identityRegistry;

  @Before
  @Override
  public void setUp() {
    super.setUp();
    mockMvc = MockMvcBuilders.webAppContextSetup(context)
                             .addFilters(filterChain.getFilters().toArray(new Filter[0]))
                             .build();
    layoutService = getContainer().getComponentInstanceOfType(LayoutService.class);
    identityRegistry = getContainer().getComponentInstanceOfType(IdentityRegistry.class);
    REST_UTILS = mockStatic(RestUtils.class); // NOSONAR
  }

  @After
  @Override
  public void tearDown() {
    REST_UTILS.close();
    super.tearDown();
  }

  @Test
  @SneakyThrows
  public void testGetBlockOfAPublicPageAsAnonymous() {
    String name = initBlock("restPublicBlock", true);
    saveAsAdministrator(name, newButtonSettings()).andExpect(status().isOk());

    registerAnonymousUser();
    ResultActions response = mockMvc.perform(get(REST_PATH + name + "?lang=fr"));
    response.andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", PRIVATE_NO_CACHE))
            .andExpect(header().exists("ETag"));
    ContentBlockRestEntity block = getBlock(response);
    assertEquals(name, block.getName());
    assertEquals(ButtonBlockTypePlugin.TYPE, block.getType());
    assertFalse(block.isCanEdit());
    assertTrue(block.getLastModified() > 0);
    assertEquals("Contactez-nous", block.getSettings().get("label"));
    assertEquals("/portal/public/contact", block.getSettings().get("url"));
    assertEquals(Map.of("type", "linear", "from", "#000000", "to", "#FFFFFF", "angle", 90), block.getSettings().get("background"));

    // A language the label is not written in: the platform's default one
    block = getBlock(mockMvc.perform(get(REST_PATH + name + "?lang=de")).andExpect(status().isOk()));
    assertEquals("Contact us", block.getSettings().get("label"));
    block = getBlock(mockMvc.perform(get(REST_PATH + name)).andExpect(status().isOk()));
    assertEquals("Contact us", block.getSettings().get("label"));
  }

  @Test
  @SneakyThrows
  public void testGetBlockNotModified() {
    String name = initBlock("restNotModifiedBlock", true);
    saveAsAdministrator(name, newButtonSettings()).andExpect(status().isOk());

    registerAnonymousUser();
    String eTag = mockMvc.perform(get(REST_PATH + name)).andExpect(status().isOk()).andReturn().getResponse().getHeader("ETag");
    assertNotNull(eTag);
    mockMvc.perform(get(REST_PATH + name).header("If-None-Match", eTag))
           .andExpect(status().isNotModified())
           .andExpect(header().string("Cache-Control", PRIVATE_NO_CACHE));

    // The same block read in another language is another answer
    mockMvc.perform(get(REST_PATH + name + "?lang=fr").header("If-None-Match", eTag)).andExpect(status().isOk());

    Map<String, Object> settings = newButtonSettings();
    settings.put("style", "text");
    saveAsAdministrator(name, settings).andExpect(status().isOk());

    registerAnonymousUser();
    ResultActions response = mockMvc.perform(get(REST_PATH + name).header("If-None-Match", eTag));
    response.andExpect(status().isOk());
    assertNotEquals(eTag, response.andReturn().getResponse().getHeader("ETag"));
    assertEquals("text", getBlock(response).getSettings().get("style"));
  }

  @Test
  @SneakyThrows
  public void testGetBlockNotFound() {
    registerAnonymousUser();
    mockMvc.perform(get(REST_PATH + "restUnknownBlock"))
           .andExpect(status().isNotFound())
           .andExpect(header().string("Cache-Control", PRIVATE_NO_CACHE));

    // A block of a page the reader may not view is answered as a missing one
    String name = initBlock("restRestrictedBlock", false);
    mockMvc.perform(get(REST_PATH + name))
           .andExpect(status().isNotFound())
           .andExpect(header().string("Cache-Control", PRIVATE_NO_CACHE));
    mockMvc.perform(get(REST_PATH + name + "?edit=true")).andExpect(status().isNotFound());

    registerInternalUser();
    mockMvc.perform(get(REST_PATH + name).with(testSimpleUser())).andExpect(status().isOk());
  }

  @Test
  @SneakyThrows
  public void testGetBlockForEdit() {
    String name = initBlock("restEditBlock", true);
    saveAsAdministrator(name, newButtonSettings()).andExpect(status().isOk());

    registerAnonymousUser();
    mockMvc.perform(get(REST_PATH + name + "?edit=true"))
           .andExpect(status().isForbidden())
           .andExpect(header().string("Cache-Control", PRIVATE_NO_CACHE));

    registerInternalUser();
    mockMvc.perform(get(REST_PATH + name + "?edit=true").with(testSimpleUser())).andExpect(status().isForbidden());

    registerAdministratorUser();
    ResultActions response = mockMvc.perform(get(REST_PATH + name + "?edit=true").with(testAdminUser()));
    response.andExpect(status().isOk()).andExpect(header().string("Cache-Control", PRIVATE_NO_CACHE));
    ContentBlockRestEntity block = getBlock(response);
    assertTrue(block.isCanEdit());
    assertEquals(newButtonSettings(), block.getSettings());
  }

  @Test
  @SneakyThrows
  public void testSaveBlock() {
    String name = initBlock("restSaveBlock", true);

    registerAnonymousUser();
    mockMvc.perform(put(REST_PATH + name).content(toJsonString(newBlock(newButtonSettings()))).contentType(MediaType.APPLICATION_JSON))
           .andExpect(status().isForbidden());
    assertNull(contentBlockService.getBlock(name).settings());

    registerInternalUser();
    mockMvc.perform(put(REST_PATH + name).content(toJsonString(newBlock(newButtonSettings())))
                                         .contentType(MediaType.APPLICATION_JSON)
                                         .with(testSimpleUser()))
           .andExpect(status().isForbidden());
    assertNull(contentBlockService.getBlock(name).settings());

    ResultActions response = saveAsAdministrator(name, newButtonSettings());
    response.andExpect(status().isOk());
    ContentBlockRestEntity block = getBlock(response);
    assertEquals(newButtonSettings(), block.getSettings());
    assertTrue(block.isCanEdit());
    assertEquals(newButtonSettings(), JsonUtils.fromJsonString(contentBlockService.getBlock(name).settings(), LinkedHashMap.class));

    saveAsAdministrator("restUnknownBlockToSave", newButtonSettings()).andExpect(status().isNotFound());

    // A save is refused to an anonymous caller before any block is read
    registerAnonymousUser();
    mockMvc.perform(put(REST_PATH + "restUnknownBlockToSave").content(toJsonString(newBlock(newButtonSettings())))
                                                             .contentType(MediaType.APPLICATION_JSON))
           .andExpect(status().isForbidden());
  }

  @Test
  @SneakyThrows
  public void testSaveBlockAnswersConflictWhileAnotherSaveHoldsTheBlock() {
    String name = initBlock("restLockedBlock", true, CardsGridBlockTypePlugin.TYPE);
    Map<String, Object> settings = Map.of("cards",
                                          List.of(Map.of("name", Map.of("en", "Card"), "image", Map.of("uploadId", "restUpload1"))));
    ReflectionTestUtils.setField(contentBlockImageWriter, "lockTimeout", 0L);
    CountDownLatch locked = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    Thread otherSave = new Thread(() -> {
      ContentBlockLock lock = null;
      try {
        lock = contentBlockImageWriter.lock(name);
        locked.countDown();
        release.await();
      } catch (Exception e) {
        locked.countDown();
      } finally {
        if (lock != null) {
          lock.unlock();
        }
      }
    });
    otherSave.start();
    try {
      assertTrue(locked.await(10, TimeUnit.SECONDS));
      // A save with images resolves its writer's social identity: root's exists in the test container
      register(new Identity("root", Arrays.asList(MembershipEntry.parse(ADMINISTRATORS_GROUP), MembershipEntry.parse(USERS_GROUP))));
      mockMvc.perform(put(REST_PATH + name).content(toJsonString(newBlock(settings)))
                                           .contentType(MediaType.APPLICATION_JSON)
                                           .with(user("root").password(TEST_PASSWORD)
                                                             .authorities(new SimpleGrantedAuthority("administrators"),
                                                                          new SimpleGrantedAuthority("users"))))
             .andExpect(status().isConflict())
             .andExpect(header().string("Cache-Control", PRIVATE_NO_CACHE))
             .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
             .andExpect(content().string(ContentBlockSaveInProgressException.MESSAGE_CODE));
    } finally {
      release.countDown();
      otherSave.join(10000);
      ReflectionTestUtils.setField(contentBlockImageWriter, "lockTimeout", 30L);
    }
    assertNull(contentBlockService.getBlock(name).settings());
  }

  @Test
  @SneakyThrows
  public void testSaveBlockRefusesSettingsOutOfItsSchema() {
    String name = initBlock("restRefusedBlock", true);
    saveAsAdministrator(name, newButtonSettings()).andExpect(status().isOk());

    Map<String, Object> settings = newButtonSettings();
    settings.put("url", "javascript:alert(1)");
    saveAsAdministrator(name, settings).andExpect(status().isBadRequest())
                                       .andExpect(content().string(ContentBlockSettingsUtils.INVALID_URL));

    settings = newButtonSettings();
    settings.put("script", "alert(1)");
    saveAsAdministrator(name, settings).andExpect(status().isBadRequest())
                                       .andExpect(content().string(ContentBlockSettingsUtils.UNKNOWN_FIELD));

    // A refused save changes nothing
    assertEquals(newButtonSettings(), JsonUtils.fromJsonString(contentBlockService.getBlock(name).settings(), LinkedHashMap.class));
  }

  private ResultActions saveAsAdministrator(String name, Map<String, Object> settings) throws Exception {
    registerAdministratorUser();
    return mockMvc.perform(put(REST_PATH + name).content(toJsonString(newBlock(settings)))
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .with(testAdminUser()));
  }

  private ContentBlockRestEntity newBlock(Map<String, Object> settings) {
    ContentBlockRestEntity block = new ContentBlockRestEntity();
    block.setSettings(settings);
    return block;
  }

  private Map<String, Object> newButtonSettings() {
    Map<String, Object> label = new LinkedHashMap<>();
    label.put("en", "Contact us");
    label.put("fr", "Contactez-nous");
    Map<String, Object> background = new LinkedHashMap<>();
    background.put("type", "linear");
    background.put("from", "#000000");
    background.put("to", "#FFFFFF");
    background.put("angle", 90);
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("label", label);
    settings.put("action", "link");
    settings.put("url", "/portal/public/contact");
    settings.put("sameTab", true);
    settings.put("style", "primary");
    settings.put("background", background);
    settings.put("alignment", "center");
    return settings;
  }

  @SneakyThrows
  private ContentBlockRestEntity getBlock(ResultActions response) {
    return JsonUtils.fromJsonString(response.andReturn().getResponse().getContentAsString(), ContentBlockRestEntity.class);
  }

  @Test
  @SneakyThrows
  public void testUploadedVideosOfAPageOrASiteAreToldToWhoMayEditIt() {
    String name = initBlock("restUploadedVideosBlock", true);
    String pageRef = contentBlockService.getPageReference(name);
    String uploadedVideosPath = REST_PATH + "uploadedVideos";

    registerAnonymousUser();
    mockMvc.perform(get(uploadedVideosPath).param("pageRef", pageRef)).andExpect(status().isForbidden());

    registerInternalUser();
    mockMvc.perform(get(uploadedVideosPath).param("pageRef", pageRef).with(testSimpleUser()))
           .andExpect(status().isNotFound())
           .andExpect(header().string("Cache-Control", PRIVATE_NO_CACHE));

    registerAdministratorUser();
    mockMvc.perform(get(uploadedVideosPath).param("pageRef", pageRef).with(testAdminUser()))
           .andExpect(status().isOk())
           .andExpect(header().string("Cache-Control", PRIVATE_NO_CACHE))
           .andExpect(content().string("false"));
    mockMvc.perform(get(uploadedVideosPath).param("pageRef", pageRef).param("containerId", "0").with(testAdminUser()))
           .andExpect(status().isNotFound())
           .andExpect(header().string("Cache-Control", PRIVATE_NO_CACHE));
    mockMvc.perform(get(uploadedVideosPath).param("siteId", "-1").with(testAdminUser()))
           .andExpect(status().isNotFound())
           .andExpect(header().string("Cache-Control", PRIVATE_NO_CACHE));
    mockMvc.perform(get(uploadedVideosPath).with(testAdminUser()))
           .andExpect(status().isBadRequest())
           .andExpect(header().string("Cache-Control", PRIVATE_NO_CACHE));
    // The address is no block's
    assertNull(contentBlockService.getBlock("uploadedVideos"));
  }

  private String initBlock(String name, boolean anonymous) {
    return initBlock(name, anonymous, ButtonBlockTypePlugin.TYPE);
  }

  @SneakyThrows
  private String initBlock(String name, boolean anonymous, String type) {
    String pageId = createPage(name, anonymous ? UserACL.EVERYONE : USERS_GROUP, ADMINISTRATORS_GROUP);
    cmsService.saveSettingName(ContentBlockService.CONTENT_TYPE, name, pageId, 0L, 1L);
    contentBlockService.initBlock(name, type);
    return name;
  }

  private String createPage(String pageName, String accessPermission, String editPermission) {
    String siteType = "portal";
    String siteName = "test";
    if (layoutService.getPortalConfig(siteName) == null) {
      PortalConfig portal = new PortalConfig();
      portal.setType(siteType);
      portal.setName(siteName);
      portal.setLocale("en");
      portal.setLabel("Test");
      portal.setDescription("Test");
      portal.setAccessPermissions(new String[] { UserACL.EVERYONE });
      layoutService.create(portal);
    }
    PageKey pageKey = new PageKey(siteType, siteName, pageName);
    PageState pageState = new PageState(pageName, null, false, null, Collections.singletonList(accessPermission), editPermission);
    layoutService.save(new PageContext(pageKey, pageState));
    return pageKey.format();
  }

  private void registerAnonymousUser() {
    ConversationState.setCurrent(null);
    resetRestUtils();
  }

  private void registerAdministratorUser() {
    register(new Identity(USERNAME, Arrays.asList(MembershipEntry.parse(ADMINISTRATORS_GROUP), MembershipEntry.parse(USERS_GROUP))));
  }

  private void registerInternalUser() {
    register(new Identity(USERNAME, Arrays.asList(MembershipEntry.parse(USERS_GROUP))));
  }

  private void register(Identity identity) {
    identityRegistry.register(identity);
    ConversationState.setCurrent(new ConversationState(identity));
    resetRestUtils();
    REST_UTILS.when(RestUtils::getCurrentUser).thenReturn(USERNAME);
    REST_UTILS.when(RestUtils::getCurrentUserAclIdentity).thenReturn(identity);
  }

  private RequestPostProcessor testSimpleUser() {
    return user(USERNAME).password(TEST_PASSWORD).authorities(new SimpleGrantedAuthority("users"));
  }

  private RequestPostProcessor testAdminUser() {
    return user(USERNAME).password(TEST_PASSWORD)
                         .authorities(new SimpleGrantedAuthority("administrators"), new SimpleGrantedAuthority("users"));
  }

  private void resetRestUtils() {
    REST_UTILS.reset();
    REST_UTILS.when(RestUtils::getBaseRestUrl).thenReturn("");
  }

}
