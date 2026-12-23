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
package io.meeds.content.image.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.ObjectAlreadyExistsException;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.services.security.Identity;

import io.meeds.content.image.service.ImageService;
import io.meeds.layout.model.EmailRendererSettingContext;
import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.service.CMSService;

@ExtendWith(MockitoExtension.class)
class ImageEmailRendererPluginTest {

  private static final String      TYPE    = ImageAttachmentPlugin.OBJECT_TYPE;

  private static final String      PAGE    = "portal::newsletters::nl3_abc";

  private static final String      NAME    = "Untitled-12-5f0c";

  private static final Identity    MANAGER = new Identity("manager");

  @Mock
  private ImageService             imageService;

  @Mock
  private CMSService               cmsService;

  @InjectMocks
  private ImageEmailRendererPlugin plugin;

  /** The deletion is the owning Service's, its refusals included */
  @Test
  void testADeletionIsTransferredToTheServiceWithItsRefusals() throws Exception {
    plugin.deleteSetting(NAME, MANAGER);

    verify(imageService).deleteImage(NAME, MANAGER);

    doThrow(new IllegalAccessException("refused")).when(imageService).deleteImage(NAME, MANAGER);

    assertThrows(IllegalAccessException.class, () -> plugin.deleteSetting(NAME, MANAGER));
  }

  @Test
  void testKeysAndASettingsPage() {
    assertEquals("content/Image", plugin.getApplicationKey());
    assertEquals("imagePortlet", plugin.getSettingType());
    when(cmsService.getSetting(TYPE, "known")).thenReturn(new CMSSetting(TYPE, "known", PAGE, 0));

    assertEquals(PAGE, plugin.getSettingPageReference("known"));
    assertNull(plugin.getSettingPageReference("unknown"));
  }

  @Test
  void testTheSettingsRecordedUnderAPageAreItsImageSettings() {
    when(cmsService.getSettingsByTypeAndPageReference(TYPE, PAGE)).thenReturn(List.of(new CMSSetting(TYPE, "first", PAGE, 0),
                                                                                      new CMSSetting(TYPE, "second", PAGE, 0)));

    assertEquals(List.of("first", "second"), plugin.getSettingNames(PAGE));
  }

  @Test
  void testSettingIsCreatedWithoutImageWhenTheWindowImportsNone() throws Exception {

    assertEquals(NAME, plugin.createSetting(context(Map.of())));
    verify(imageService, never()).importImage(anyString(), anyString(), anyLong());
    verify(imageService, never()).importPackagedImage(anyString(), anyString(), anyLong());
  }

  @Test
  void testPackagedImageIsImportedBeforeTheDataInitOne() throws Exception {

    plugin.createSetting(context(Map.of("image-path", "war:/images/banner.png", "data.init", "aW1hZ2U=")));

    verify(imageService).importPackagedImage(NAME, "war:/images/banner.png", 7L);
    verify(imageService, never()).importImage(anyString(), anyString(), anyLong());
  }

  @Test
  void testDataInitImageIsImported() throws Exception {

    plugin.createSetting(context(Map.of("data.init", "aW1hZ2U=")));

    verify(imageService).importImage(NAME, "aW1hZ2U=", 7L);
  }

  @Test
  void testCopyCreatesTheSettingThenCopiesItsFiles() throws Exception {
    when(cmsService.isSettingNameExists(TYPE, "source")).thenReturn(true);
    when(cmsService.hasAccessPermission(MANAGER, TYPE, "source")).thenReturn(true);

    assertEquals(NAME, plugin.copySetting("source", context(Map.of("name", "source"))));
    InOrder order = inOrder(imageService);
    order.verify(imageService).createImageSetting(NAME, PAGE, 5L, 7L);
    order.verify(imageService).copyImage("source", NAME, 7L);
  }

  @Test
  void testCopyOfAnUnreadableOrMissingImageIsRefusedBeforeAnyWrite() throws Exception {
    when(cmsService.isSettingNameExists(TYPE, "source")).thenReturn(true);
    when(cmsService.hasAccessPermission(MANAGER, TYPE, "source")).thenReturn(false);

    assertThrows(IllegalAccessException.class, () -> plugin.copySetting("source", context(Map.of())));
    assertThrows(ObjectNotFoundException.class, () -> plugin.copySetting("gone", context(Map.of())));
    verify(imageService, never()).createImageSetting(anyString(), anyString(), anyLong(), anyLong());
    verify(imageService, never()).copyImage(anyString(), anyString(), anyLong());
  }

  @Test
  void testANameASettingAlreadyHoldsIsRefused() throws Exception {
    doThrow(new ObjectAlreadyExistsException(NAME)).when(imageService).createImageSetting(NAME, PAGE, 5L, 7L);

    var settingContext = context(Map.of("data.init", "aW1hZ2U="));
    assertThrows(IllegalStateException.class, () -> plugin.createSetting(settingContext));
    verify(imageService, never()).importImage(anyString(), anyString(), anyLong());
  }

  private EmailRendererSettingContext context(Map<String, String> preferences) {
    return new EmailRendererSettingContext(NAME, preferences, PAGE, 5, MANAGER, 7);
  }

}
