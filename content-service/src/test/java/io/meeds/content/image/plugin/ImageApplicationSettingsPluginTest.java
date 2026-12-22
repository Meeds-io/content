/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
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

import static io.meeds.content.image.plugin.ImageAttachmentPlugin.OBJECT_TYPE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.attachment.model.FileAttachmentObject;
import org.exoplatform.social.attachment.model.FileAttachmentResourceList;
import org.exoplatform.social.attachment.model.ImageFrame;
import org.exoplatform.social.attachment.model.ObjectAttachmentDetail;
import org.exoplatform.social.attachment.model.ObjectAttachmentList;
import org.exoplatform.social.attachment.model.ObjectAttachmentOperationReport;
import org.exoplatform.social.attachment.model.UploadedAttachmentDetail;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.upload.UploadService;

import io.meeds.content.image.service.ImageService;
import io.meeds.layout.model.ApplicationSettingsContext;
import io.meeds.layout.model.ImageConsumption;
import io.meeds.layout.service.ApplicationSettingsService;
import io.meeds.layout.service.LayoutImageService;
import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.service.CMSService;

import jakarta.annotation.PostConstruct;

@ExtendWith(MockitoExtension.class)
class ImageApplicationSettingsPluginTest {

  private static final String            USERNAME    = "mary";

  private static final String            LIVE_PAGE   = "portal::classic::home";

  private static final String            LIVE_NAME   = "Untitled-12-live";

  private static final String            SITE_HOME   = "portal::classic::welcome";

  private static final String            SITE_WITHOUT_PAGE = "not configurable before the site has a page: application";

  private static final String            UPLOAD_ID   = "upload-1";

  private static final long              IDENTITY_ID = 7L;

  private static final String           PROPERTIES_INIT_DATA = "{\"image\":\"iVBORw0KGgoAAAAA\",\"format\":\"square\",\"altText\":\"Team\","
      + "\"linkUrl\":\"/portal/classic/news\",\"linkTarget\":\"_blank\"}";

  /** The first bytes of a PNG file, enough for its type to be recognised */
  private static final byte[]            PNG                  = new byte[] { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0 };

  @Mock
  private CMSService                     cmsService;

  @Mock
  private AttachmentService              attachmentService;

  @Mock
  private IdentityManager                identityManager;

  @Mock
  private UploadService                  uploadService;

  @Mock
  private UserACL                        userAcl;

  @Mock
  private LayoutImageService             layoutImageService;

  @Mock
  private ApplicationSettingsService     applicationSettingsService;

  @InjectMocks
  private ImageApplicationSettingsPlugin plugin;

  /** The service the plugin delegates to, on the same mocks */
  @InjectMocks
  private ImageService                   imageService;

  private Identity                       identity;

  private Map<String, List<ObjectAttachmentDetail>> attachments;

  @BeforeEach
  void setUp() throws Exception {
    ReflectionTestUtils.setField(plugin, "imageService", imageService);
    identity = mock(Identity.class);
    attachments = new HashMap<>();
    lenient().when(userAcl.getUserIdentity(USERNAME)).thenReturn(identity);
    lenient().when(cmsService.hasEditPermission(identity, LIVE_PAGE, 0L)).thenReturn(true);
    lenient().when(cmsService.hasAccessPermission(identity, OBJECT_TYPE, LIVE_NAME)).thenReturn(true);
    lenient().when(layoutImageService.isConsumable(UPLOAD_ID, USERNAME)).thenReturn(true);
    org.exoplatform.social.core.identity.model.Identity socialIdentity =
                                                                        mock(org.exoplatform.social.core.identity.model.Identity.class);
    lenient().when(socialIdentity.getId()).thenReturn(String.valueOf(IDENTITY_ID));
    lenient().when(identityManager.getOrCreateUserIdentity(USERNAME)).thenReturn(socialIdentity);
    lenient().when(attachmentService.getAttachments(eq(OBJECT_TYPE), anyString()))
             .thenAnswer(invocation -> new ObjectAttachmentList(attachments.getOrDefault(invocation.getArgument(1),
                                                                                         new ArrayList<>()),
                                                                OBJECT_TYPE,
                                                                invocation.getArgument(1)));
    lenient().when(attachmentService.saveAttachments(any(FileAttachmentResourceList.class), eq(identity)))
             .thenAnswer(invocation -> {
               FileAttachmentResourceList list = invocation.getArgument(0);
               List<ObjectAttachmentDetail> stored = new ArrayList<>();
               list.getAttachedFiles().forEach(file -> stored.add(detail(file.getId(), file)));
               list.getUploadedFiles().forEach(file -> stored.add(detail("new-file", file)));
               attachments.put(list.getObjectId(), stored);
               return new ObjectAttachmentOperationReport();
             });
    lenient().when(attachmentService.getAttachmentFileIds(eq(OBJECT_TYPE), anyString()))
             .thenAnswer(invocation -> attachments.getOrDefault(invocation.getArgument(1), new ArrayList<>())
                                                  .stream()
                                                  .map(ObjectAttachmentDetail::getId)
                                                  .toList());
  }

  @Test
  void testInitRegistersOnlyWithTheLayoutServices() throws Exception {
    plugin.init();
    verify(applicationSettingsService).addPlugin(plugin);
    assertTrue(ImageApplicationSettingsPlugin.class.getMethod("init").isAnnotationPresent(PostConstruct.class));
  }

  @Test
  void testSchemaNamesTheDrawerOptions() {
    assertEquals("Image", plugin.getPortletName());
    assertTrue(plugin.isConfigurableInSiteContainer());
    @SuppressWarnings("unchecked")
    Map<String, Object> properties = (Map<String, Object>) plugin.getSettingsSchema().get("properties");
    assertEquals(List.of("image_upload_id",
                         "image_url",
                         "format",
                         "orientation",
                         "frame_color",
                         "frame_background_color",
                         "frame_accent_color",
                         "frame_accent_position",
                         "frame_radius",
                         "frame_margin_top",
                         "frame_margin_right",
                         "frame_margin_bottom",
                         "frame_margin_left",
                         "alt_text",
                         "link_url",
                         "link_target"),
                 new ArrayList<>(properties.keySet()));
  }

  @Test
  void testReadWithoutSettingIsNull() throws Exception {
    assertNull(plugin.read(context(null, false)));
    assertNull(plugin.read(context(LIVE_NAME, false)));
  }

  @Test
  void testReadReturnsTheStoredImage() throws Exception {
    storeLiveSetting();
    storeImage(LIVE_NAME, "file-1", "alt", "square", "/portal/classic/news", "_blank");

    Map<String, Object> settings = plugin.read(context(LIVE_NAME, false));

    assertEquals("/portal/rest/v1/social/attachments/imagePortlet/" + LIVE_NAME + "/file-1", settings.get("image_url"));
    assertEquals("square", settings.get("format"));
    assertEquals("alt", settings.get("alt_text"));
    assertEquals("/portal/classic/news", settings.get("link_url"));
    assertEquals("new_tab", settings.get("link_target"));
  }

  @Test
  void testReadRefusesASettingTheUserCannotAccess() {
    storeLiveSetting();
    when(cmsService.hasAccessPermission(identity, OBJECT_TYPE, LIVE_NAME)).thenReturn(false);
    ApplicationSettingsContext context = context(LIVE_NAME, false);
    assertThrows(IllegalAccessException.class, () -> plugin.read(context));
  }

  @Test
  void testValidateRefusesANonEditor() {
    when(cmsService.hasEditPermission(identity, LIVE_PAGE, 0L)).thenReturn(false);
    ApplicationSettingsContext context = context(null, true);
    Map<String, Object> settings = Map.of("image_upload_id", UPLOAD_ID);
    assertThrows(IllegalAccessException.class, () -> plugin.validate(context, settings));
  }

  @Test
  void testValidateRefusesAnUploadTheCallerCannotConsume() {
    when(layoutImageService.isConsumable(UPLOAD_ID, USERNAME)).thenReturn(false);
    ApplicationSettingsContext context = context(null, true);
    Map<String, Object> settings = Map.of("image_upload_id", UPLOAD_ID);
    ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> plugin.validate(context, settings));
    assertEquals(ImageConsumption.UPLOAD_NOT_FOUND, exception.getMessage());
  }

  @Test
  void testValidateRefusesValuesTheDrawerDoesNotOffer() {
    ApplicationSettingsContext context = context(null, true);
    assertThrows(IllegalArgumentException.class,
                 () -> plugin.validate(context, Map.of("image_upload_id", UPLOAD_ID, "format", "wide")));
    assertThrows(IllegalArgumentException.class,
                 () -> plugin.validate(context, Map.of("image_upload_id", UPLOAD_ID, "link_target", "_blank")));
    assertThrows(IllegalArgumentException.class,
                 () -> plugin.validate(context, Map.of("image_upload_id", UPLOAD_ID, "link_url", "javascript:alert(1)")));
    assertThrows(IllegalArgumentException.class,
                 () -> plugin.validate(context, Map.of("image_upload_id", UPLOAD_ID, "alt_text", "a".repeat(1001))));
    assertThrows(IllegalArgumentException.class,
                 () -> plugin.validate(context,
                                       Map.of("image_upload_id", UPLOAD_ID, "alt_text", "</script><img src=x onerror=alert(1)>")));
    assertThrows(IllegalArgumentException.class, () -> plugin.validate(context, Map.of("image_path", "/a.png")));
    assertThrows(IllegalArgumentException.class, () -> plugin.validate(context, Map.of("image_upload_id", 12)));
  }

  @Test
  void testValidateRefusesPropertiesWithoutAnImage() {
    ApplicationSettingsContext context = context(null, true);
    Map<String, Object> settings = Map.of("format", "square");
    assertThrows(IllegalArgumentException.class, () -> plugin.validate(context, settings));
  }

  @Test
  void testValidateRefusesPropertiesWithARemovedImage() {
    storeLiveSetting();
    storeImage(LIVE_NAME, "file-1", null, "landscape", null, null);
    ApplicationSettingsContext context = context(LIVE_NAME, true);
    Map<String, Object> settings = Map.of("image_upload_id", "", "format", "square");
    assertThrows(IllegalArgumentException.class, () -> plugin.validate(context, settings));
  }

  @Test
  void testValidateKeepsOnlyTheStoredImageUrl() throws Exception {
    storeLiveSetting();
    storeImage(LIVE_NAME, "file-1", null, "landscape", null, null);
    ApplicationSettingsContext context = context(LIVE_NAME, true);
    plugin.validate(context,
                    Map.of("image_url", "/portal/rest/v1/social/attachments/imagePortlet/" + LIVE_NAME + "/file-1"));
    Map<String, Object> settings = Map.of("image_url", "https://example.com/a.png");
    assertThrows(IllegalArgumentException.class, () -> plugin.validate(context, settings));
    verify(attachmentService, never()).saveAttachments(any(), any());
  }

  @Test
  void testApplyOnADraftCopiesTheLiveImageAndLeavesItUnchanged() throws Exception {
    storeLiveSetting();
    storeImage(LIVE_NAME, "file-1", "kept alt", "portrait", "/portal/classic/news", null);
    doAnswer(invocation -> {
      String copyName = invocation.getArgument(3);
      attachments.put(copyName, new ArrayList<>(List.of(attachments.get(LIVE_NAME).getFirst().clone())));
      return null;
    }).when(attachmentService).copyAttachments(eq(OBJECT_TYPE), eq(LIVE_NAME), eq(OBJECT_TYPE), anyString(), eq(null), eq(IDENTITY_ID));
    ApplicationSettingsContext context = context(LIVE_NAME, true);

    plugin.apply(context, Map.of("image_upload_id", UPLOAD_ID, "format", "square"));

    ArgumentCaptor<String> name = ArgumentCaptor.forClass(String.class);
    verify(cmsService).saveSettingName(eq(OBJECT_TYPE), name.capture(), eq(LIVE_PAGE), eq(0L), eq(IDENTITY_ID));
    assertNotEquals(LIVE_NAME, name.getValue());
    verify(applicationSettingsService).markOwner(context, Map.of("name", name.getValue()));
    ArgumentCaptor<FileAttachmentResourceList> list = ArgumentCaptor.forClass(FileAttachmentResourceList.class);
    verify(attachmentService).saveAttachments(list.capture(), eq(identity));
    assertEquals(name.getValue(), list.getValue().getObjectId());
    assertEquals(OBJECT_TYPE, list.getValue().getObjectType());
    assertEquals(IDENTITY_ID, list.getValue().getUserIdentityId());
    assertTrue(list.getValue().getAttachedFiles().isEmpty());
    assertEquals(List.of(new FileAttachmentObject(null, UPLOAD_ID, "kept alt", "square", "/portal/classic/news", null)),
                 list.getValue().getUploadedFiles());
    assertEquals("file-1", attachments.get(LIVE_NAME).getFirst().getId());
    verify(uploadService).removeUploadResource(UPLOAD_ID);
  }

  @Test
  void testApplyOnANewWindowCreatesItsSettingWithTheCustomFormat() throws Exception {
    ApplicationSettingsContext context = context(null, true);

    plugin.apply(context, Map.of("image_upload_id", UPLOAD_ID, "alt_text", "Team", "link_target", "new_tab"));

    verify(cmsService).saveSettingName(eq(OBJECT_TYPE), anyString(), eq(LIVE_PAGE), eq(0L), eq(IDENTITY_ID));
    verify(attachmentService, never()).copyAttachments(any(), any(), any(), any(), any(), anyLong());
    ArgumentCaptor<FileAttachmentResourceList> list = ArgumentCaptor.forClass(FileAttachmentResourceList.class);
    verify(attachmentService).saveAttachments(list.capture(), eq(identity));
    assertEquals(List.of(new FileAttachmentObject(null, UPLOAD_ID, "Team", "custom", null, "_blank")),
                 list.getValue().getUploadedFiles());
  }

  /**
   * In a site container the setting hangs on the site's home page the
   * context carries: the right is that page's, and the setting is keyed on it
   */
  @Test
  void testSiteContainerWindowIsKeyedOnTheSiteHomePage() throws Exception {
    when(cmsService.hasEditPermission(identity, SITE_HOME, 0L)).thenReturn(true);
    ApplicationSettingsContext context = siteContext(SITE_HOME);

    plugin.apply(context, Map.of("image_upload_id", UPLOAD_ID));

    ArgumentCaptor<String> name = ArgumentCaptor.forClass(String.class);
    verify(cmsService).saveSettingName(eq(OBJECT_TYPE), name.capture(), eq(SITE_HOME), eq(0L), eq(IDENTITY_ID));
    verify(applicationSettingsService).markOwner(context, Map.of("name", name.getValue()));
    verify(attachmentService).saveAttachments(any(FileAttachmentResourceList.class), eq(identity));
  }

  @Test
  void testSiteContainerWindowOfASiteWithoutPageIsRefusedBeforeAnyCheck() throws Exception {
    ApplicationSettingsContext context = siteContext(null);
    Map<String, Object> settings = Map.of("image_upload_id", UPLOAD_ID);

    IllegalArgumentException validation = assertThrows(IllegalArgumentException.class, () -> plugin.validate(context, settings));
    assertEquals(SITE_WITHOUT_PAGE, validation.getMessage());
    IllegalArgumentException write = assertThrows(IllegalArgumentException.class, () -> plugin.apply(context, settings));
    assertEquals(SITE_WITHOUT_PAGE, write.getMessage());
    verify(cmsService, never()).hasEditPermission(any(), any(), anyLong());
    verify(cmsService, never()).saveSettingName(any(), any(), any(), anyLong(), anyLong());
    verify(attachmentService, never()).saveAttachments(any(FileAttachmentResourceList.class), any());
    verify(uploadService).removeUploadResource(UPLOAD_ID);
  }

  /**
   * A window a site draft or a copy left with no name carries the image's
   * bytes in data.init, as the portlet imports them at the first render: the
   * first write that changes the image imports them into the setting it
   * creates, and the preference is cleared with the name the window gets
   */
  @Test
  void testFirstWriteOnAnUnkeyedWindowImportsItsInitialImage() throws Exception {
    ApplicationSettingsContext context = context(null, true);
    context.getPreferences().put("data.init", java.util.Base64.getEncoder().encodeToString(PNG));
    doAnswer(invocation -> {
      storeImage(invocation.getArgument(2), "imported-file", null, null, null, null);
      return null;
    }).when(attachmentService).saveAttachment(any(), eq(OBJECT_TYPE), anyString(), eq(null), eq(IDENTITY_ID));

    plugin.apply(context, Map.of("link_target", "new_tab"));

    ArgumentCaptor<String> name = ArgumentCaptor.forClass(String.class);
    verify(cmsService).saveSettingName(eq(OBJECT_TYPE), name.capture(), eq(LIVE_PAGE), eq(0L), eq(IDENTITY_ID));
    ArgumentCaptor<UploadedAttachmentDetail> imported = ArgumentCaptor.forClass(UploadedAttachmentDetail.class);
    verify(attachmentService).saveAttachment(imported.capture(), eq(OBJECT_TYPE), eq(name.getValue()), eq(null), eq(IDENTITY_ID));
    assertEquals("image/png", imported.getValue().getUploadedResource().getMimeType());
    assertFalse(new File(imported.getValue().getUploadedResource().getStoreLocation()).exists());
    Map<String, String> keys = new HashMap<>();
    keys.put("name", name.getValue());
    keys.put("data.init", null);
    verify(applicationSettingsService).markOwner(context, keys);
  }

  /**
   * A window whose image is only in data.init reads that image, with no
   * stored property, and takes a write of its properties alone: the write
   * imports the image, then stores the given properties on it
   */
  @Test
  void testPropertyOnlyWriteOnAWindowWhoseImageIsOnlyInDataInit() throws Exception {
    ApplicationSettingsContext context = context(null, true);
    context.getPreferences().put("data.init", java.util.Base64.getEncoder().encodeToString(PNG));
    doAnswer(invocation -> {
      storeImage(invocation.getArgument(2), "imported-file", null, null, null, null);
      return null;
    }).when(attachmentService).saveAttachment(any(), eq(OBJECT_TYPE), anyString(), eq(null), eq(IDENTITY_ID));

    Map<String, Object> read = plugin.read(context);
    assertEquals("", read.get("image_url"));
    assertEquals("landscape", read.get("format"));
    assertEquals("", read.get("alt_text"));
    assertEquals("", read.get("link_url"));
    assertEquals("same_tab", read.get("link_target"));
    Map<String, Object> settings = Map.of("alt_text", "Team", "format", "square", "link_url", "/portal/classic/news");
    plugin.validate(context, settings);
    plugin.apply(context, settings);

    ArgumentCaptor<String> name = ArgumentCaptor.forClass(String.class);
    verify(cmsService).saveSettingName(eq(OBJECT_TYPE), name.capture(), eq(LIVE_PAGE), eq(0L), eq(IDENTITY_ID));
    verify(attachmentService).saveAttachment(any(), eq(OBJECT_TYPE), eq(name.getValue()), eq(null), eq(IDENTITY_ID));
    ArgumentCaptor<FileAttachmentResourceList> list = ArgumentCaptor.forClass(FileAttachmentResourceList.class);
    verify(attachmentService).saveAttachments(list.capture(), eq(identity));
    assertEquals(name.getValue(), list.getValue().getObjectId());
    assertTrue(list.getValue().getUploadedFiles().isEmpty());
    assertEquals(List.of(new FileAttachmentObject("imported-file", null, "Team", "square", "/portal/classic/news", null)),
                 list.getValue().getAttachedFiles());
    Map<String, String> keys = new HashMap<>();
    keys.put("name", name.getValue());
    keys.put("data.init", null);
    verify(applicationSettingsService).markOwner(context, keys);
  }

  @Test
  void testFirstWriteOnAnUnkeyedWindowWhoseImportFailsKeepsItsInitialImage() throws Exception {
    ApplicationSettingsContext context = context(null, true);
    context.getPreferences().put("data.init", java.util.Base64.getEncoder().encodeToString(PNG));
    doThrow(new IOException("disk")).when(attachmentService).saveAttachment(any(), any(), any(), any(), anyLong());

    Map<String, Object> settings = Map.of("alt_text", "Team");
    IllegalStateException e = assertThrows(IllegalStateException.class, () -> plugin.apply(context, settings));

    assertEquals(LayoutImageService.IMAGE_NOT_SAVED, e.getMessage());
    verify(applicationSettingsService, never()).markOwner(any(), anyMap());
    assertEquals(1, context.getPreferences().size());
  }

  /**
   * A window copied with its image's properties reads them before its first
   * write, and its first write imports them with the image: a value sent back
   * unchanged writes nothing, a changed one is merged with the others
   */
  @Test
  void testWindowWhoseDataInitCarriesPropertiesReadsAndImportsThem() throws Exception {
    ApplicationSettingsContext context = context(null, true);
    context.getPreferences().put("data.init", PROPERTIES_INIT_DATA);
    doAnswer(invocation -> {
      UploadedAttachmentDetail detail = invocation.getArgument(0);
      storeImage(invocation.getArgument(2),
                 "imported-file",
                 detail.getAltText(),
                 detail.getFormat(),
                 detail.getLinkUrl(),
                 detail.getLinkTarget());
      return null;
    }).when(attachmentService).saveAttachment(any(), eq(OBJECT_TYPE), anyString(), eq(null), eq(IDENTITY_ID));

    Map<String, Object> read = plugin.read(context);
    assertEquals("", read.get("image_url"));
    assertEquals("square", read.get("format"));
    assertEquals("Team", read.get("alt_text"));
    assertEquals("/portal/classic/news", read.get("link_url"));
    assertEquals("new_tab", read.get("link_target"));

    plugin.apply(context, read);
    verify(cmsService, never()).saveSettingName(anyString(), anyString(), anyString(), anyLong(), anyLong());
    verify(attachmentService, never()).saveAttachment(any(), any(), any(), any(), anyLong());

    plugin.apply(context, Map.of("link_target", "same_tab"));

    ArgumentCaptor<String> name = ArgumentCaptor.forClass(String.class);
    verify(cmsService).saveSettingName(eq(OBJECT_TYPE), name.capture(), eq(LIVE_PAGE), eq(0L), eq(IDENTITY_ID));
    ArgumentCaptor<UploadedAttachmentDetail> imported = ArgumentCaptor.forClass(UploadedAttachmentDetail.class);
    verify(attachmentService).saveAttachment(imported.capture(), eq(OBJECT_TYPE), eq(name.getValue()), eq(null), eq(IDENTITY_ID));
    assertEquals("square", imported.getValue().getFormat());
    assertEquals("Team", imported.getValue().getAltText());
    ArgumentCaptor<FileAttachmentResourceList> list = ArgumentCaptor.forClass(FileAttachmentResourceList.class);
    verify(attachmentService).saveAttachments(list.capture(), eq(identity));
    assertEquals(List.of(new FileAttachmentObject("imported-file", null, "Team", "square", "/portal/classic/news", null)),
                 list.getValue().getAttachedFiles());
  }

  /**
   * A window whose data.init cannot be read is a window without image: its
   * read reports none, and a write gives it one, dropping the data.init
   */
  @Test
  void testWindowWhoseDataInitCannotBeReadTakesANewImage() throws Exception {
    ApplicationSettingsContext context = context(null, true);
    context.getPreferences().put("data.init", "{\"format\":\"square\"}");

    assertNull(plugin.read(context));

    plugin.apply(context, Map.of("image_upload_id", UPLOAD_ID));

    ArgumentCaptor<String> name = ArgumentCaptor.forClass(String.class);
    verify(cmsService).saveSettingName(eq(OBJECT_TYPE), name.capture(), eq(LIVE_PAGE), eq(0L), eq(IDENTITY_ID));
    verify(attachmentService, never()).saveAttachment(any(), any(), any(), any(), anyLong());
    ArgumentCaptor<FileAttachmentResourceList> list = ArgumentCaptor.forClass(FileAttachmentResourceList.class);
    verify(attachmentService).saveAttachments(list.capture(), eq(identity));
    assertEquals(UPLOAD_ID, list.getValue().getUploadedFiles().getFirst().getUploadId());
    Map<String, String> keys = new HashMap<>();
    keys.put("name", name.getValue());
    keys.put("data.init", null);
    verify(applicationSettingsService).markOwner(context, keys);
  }

  /**
   * A copy whose picture the import refuses, an SVG one, is a window without
   * image: its read reports none, and a write of properties alone is refused
   * before it creates a setting or re-keys the window
   */
  @Test
  void testWindowWhosePictureTheImportRefusesTakesNoPropertyOnlyWrite() throws Exception {
    ApplicationSettingsContext context = context(null, true);
    String svg = java.util.Base64.getEncoder().encodeToString("<svg xmlns=\"http://www.w3.org/2000/svg\"/>".getBytes());
    context.getPreferences().put("data.init", "{\"image\":\"" + svg + "\",\"format\":\"square\"}");
    Map<String, Object> settings = Map.of("alt_text", "Team");

    assertNull(plugin.read(context));
    assertThrows(IllegalArgumentException.class, () -> plugin.validate(context, settings));
    assertThrows(IllegalArgumentException.class, () -> plugin.apply(context, settings));

    verify(cmsService, never()).saveSettingName(anyString(), anyString(), anyString(), anyLong(), anyLong());
    verify(applicationSettingsService, never()).markOwner(any(), anyMap());
    assertEquals(1, context.getPreferences().size());
  }

  @Test
  void testApplyOnAnOwnedWindowUpdatesTheStoredImageInPlace() throws Exception {
    storeLiveSetting();
    storeImage(LIVE_NAME, "file-1", "old", "portrait", "/portal/classic/news", "_blank");
    ApplicationSettingsContext context = context(LIVE_NAME, true);
    when(applicationSettingsService.isOwner(context)).thenReturn(true);

    plugin.apply(context, Map.of("alt_text", "", "link_target", "same_tab"));

    verify(cmsService, never()).saveSettingName(anyString(), anyString(), anyString(), anyLong(), anyLong());
    verify(applicationSettingsService, never()).markOwner(any(), anyMap());
    ArgumentCaptor<FileAttachmentResourceList> list = ArgumentCaptor.forClass(FileAttachmentResourceList.class);
    verify(attachmentService).saveAttachments(list.capture(), eq(identity));
    assertEquals(LIVE_NAME, list.getValue().getObjectId());
    assertTrue(list.getValue().getUploadedFiles().isEmpty());
    assertEquals(List.of(new FileAttachmentObject("file-1", null, null, "portrait", "/portal/classic/news", null)),
                 list.getValue().getAttachedFiles());
  }

  @Test
  void testApplyOnAWindowOwnedOnAnotherPageCopies() throws Exception {
    storeLiveSetting();
    when(cmsService.getSetting(OBJECT_TYPE, LIVE_NAME)).thenReturn(new CMSSetting(OBJECT_TYPE, LIVE_NAME, "portal::classic::other", 0L));
    ApplicationSettingsContext context = context(LIVE_NAME, true);
    lenient().when(applicationSettingsService.isOwner(context)).thenReturn(true);

    plugin.apply(context, Map.of("image_upload_id", UPLOAD_ID));

    verify(cmsService).saveSettingName(eq(OBJECT_TYPE), anyString(), eq(LIVE_PAGE), eq(0L), eq(IDENTITY_ID));
  }

  @Test
  void testApplyRemovesTheImage() throws Exception {
    storeLiveSetting();
    storeImage(LIVE_NAME, "file-1", null, "landscape", null, null);
    ApplicationSettingsContext context = context(LIVE_NAME, true);
    when(applicationSettingsService.isOwner(context)).thenReturn(true);

    plugin.apply(context, Map.of("image_upload_id", ""));

    ArgumentCaptor<FileAttachmentResourceList> list = ArgumentCaptor.forClass(FileAttachmentResourceList.class);
    verify(attachmentService).saveAttachments(list.capture(), eq(identity));
    assertTrue(list.getValue().getUploadedFiles().isEmpty());
    assertTrue(list.getValue().getAttachedFiles().isEmpty());
  }

  @Test
  void testApplyWithoutChangeWritesNoAttachment() throws Exception {
    storeLiveSetting();
    storeImage(LIVE_NAME, "file-1", null, "landscape", null, null);
    ApplicationSettingsContext context = context(LIVE_NAME, true);
    when(applicationSettingsService.isOwner(context)).thenReturn(true);

    plugin.apply(context, Map.of());

    verify(attachmentService, never()).saveAttachments(any(), any());
  }

  /**
   * The values the read returns, sent back on a window that does not own its
   * setting, change nothing: no setting is created, no image copied, the
   * window keeps its keys
   */
  @Test
  void testReadValuesSentBackOnAWindowItDoesNotOwnWriteNothing() throws Exception {
    storeLiveSetting();
    storeImage(LIVE_NAME, "file-1", "alt", "square", "/portal/classic/news", "_blank");
    lenient().doAnswer(invocation -> {
      attachments.put(invocation.getArgument(3), new ArrayList<>(List.of(attachments.get(LIVE_NAME).getFirst().clone())));
      return null;
    }).when(attachmentService).copyAttachments(any(), any(), any(), any(), any(), anyLong());
    ApplicationSettingsContext context = context(LIVE_NAME, true);
    lenient().when(applicationSettingsService.isOwner(context)).thenReturn(false);

    plugin.apply(context, plugin.read(context));
    plugin.apply(context, Map.of());

    verify(cmsService, never()).saveSettingName(anyString(), anyString(), anyString(), anyLong(), anyLong());
    verify(attachmentService, never()).copyAttachments(any(), any(), any(), any(), any(), anyLong());
    verify(attachmentService, never()).saveAttachments(any(), any());
    verify(applicationSettingsService, never()).markOwner(any(), anyMap());
  }

  @Test
  void testReadValuesSentBackOnAWindowWhoseImageIsOnlyInDataInitWriteNothing() throws Exception {
    ApplicationSettingsContext context = context(null, true);
    context.getPreferences().put("data.init", java.util.Base64.getEncoder().encodeToString(PNG));
    lenient().doAnswer(invocation -> {
      storeImage(invocation.getArgument(2), "imported-file", null, null, null, null);
      return null;
    }).when(attachmentService).saveAttachment(any(), any(), anyString(), any(), anyLong());

    plugin.apply(context, plugin.read(context));

    verify(cmsService, never()).saveSettingName(anyString(), anyString(), anyString(), anyLong(), anyLong());
    verify(attachmentService, never()).saveAttachment(any(), any(), any(), any(), anyLong());
    verify(attachmentService, never()).saveAttachments(any(), any());
    verify(applicationSettingsService, never()).markOwner(any(), anyMap());
    assertEquals(1, context.getPreferences().size());
  }

  @Test
  void testApplyReleasesTheUploadWhenTheSaveFails() throws Exception {
    ApplicationSettingsContext context = context(null, true);
    when(attachmentService.saveAttachments(any(FileAttachmentResourceList.class), eq(identity))).thenThrow(new IllegalStateException("boom"));
    Map<String, Object> settings = Map.of("image_upload_id", UPLOAD_ID);

    assertThrows(IllegalStateException.class, () -> plugin.apply(context, settings));

    verify(uploadService).removeUploadResource(UPLOAD_ID);
  }

  @Test
  void testApplyRefusesAnUploadTheAttachmentServiceDidNotSave() throws Exception {
    ApplicationSettingsContext context = context(null, true);
    ObjectAttachmentOperationReport report = new ObjectAttachmentOperationReport();
    report.addError(UPLOAD_ID, "attachment.uploadIdNotFound");
    when(attachmentService.saveAttachments(any(FileAttachmentResourceList.class), eq(identity))).thenReturn(report);
    Map<String, Object> settings = Map.of("image_upload_id", UPLOAD_ID);

    IllegalStateException exception = assertThrows(IllegalStateException.class, () -> plugin.apply(context, settings));

    assertEquals(LayoutImageService.IMAGE_NOT_SAVED, exception.getMessage());
    verify(uploadService).removeUploadResource(UPLOAD_ID);
  }

  @Test
  void testApplyRefusedBeforeAnyWriteStillReleasesTheUpload() throws Exception {
    when(cmsService.hasEditPermission(identity, LIVE_PAGE, 0L)).thenReturn(false);
    ApplicationSettingsContext context = context(null, true);
    Map<String, Object> settings = Map.of("image_upload_id", UPLOAD_ID);

    assertThrows(IllegalAccessException.class, () -> plugin.apply(context, settings));

    verify(cmsService, never()).saveSettingName(anyString(), anyString(), anyString(), anyLong(), anyLong());
    verify(uploadService).removeUploadResource(UPLOAD_ID);
  }

  @Test
  void testReadWithoutImageReportsTheFormatANewImageTakes() throws Exception {
    storeLiveSetting();

    assertEquals("custom", plugin.read(context(LIVE_NAME, false)).get("format"));
  }

  @Test
  void testApplyKeepsAStoredAltTextSentBackUnchanged() throws Exception {
    storeLiveSetting();
    storeImage(LIVE_NAME, "file-1", "Revenue <10%", "landscape", null, null);
    ApplicationSettingsContext context = context(LIVE_NAME, true);
    when(applicationSettingsService.isOwner(context)).thenReturn(true);

    plugin.apply(context, Map.of("alt_text", "Revenue <10%", "link_url", "/portal/classic/news"));

    ArgumentCaptor<FileAttachmentResourceList> list = ArgumentCaptor.forClass(FileAttachmentResourceList.class);
    verify(attachmentService).saveAttachments(list.capture(), eq(identity));
    assertEquals(List.of(new FileAttachmentObject("file-1", null, "Revenue <10%", "landscape", "/portal/classic/news", null)),
                 list.getValue().getAttachedFiles());
    Map<String, Object> changed = Map.of("alt_text", "Revenue <20%");
    assertThrows(IllegalArgumentException.class, () -> plugin.validate(context, changed));
  }

  @Test
  void testApplyCarriesTheStoredFormatOfAnImageWithoutAltText() throws Exception {
    storeLiveSetting();
    storeImage(LIVE_NAME, "file-1", null, "custom", null, null);
    ApplicationSettingsContext context = context(LIVE_NAME, true);
    when(applicationSettingsService.isOwner(context)).thenReturn(true);

    assertEquals("custom", plugin.read(context).get("format"));
    plugin.apply(context, Map.of("link_url", "/portal/classic/news"));

    ArgumentCaptor<FileAttachmentResourceList> list = ArgumentCaptor.forClass(FileAttachmentResourceList.class);
    verify(attachmentService).saveAttachments(list.capture(), eq(identity));
    assertEquals(List.of(new FileAttachmentObject("file-1", null, null, "custom", "/portal/classic/news", null)),
                 list.getValue().getAttachedFiles());
  }

  @Test
  void testApplyGivesAReplacingUploadTheCustomFormat() throws Exception {
    storeLiveSetting();
    storeImage(LIVE_NAME, "file-1", "kept alt", "portrait", null, null);
    ApplicationSettingsContext context = context(LIVE_NAME, true);
    when(applicationSettingsService.isOwner(context)).thenReturn(true);

    plugin.apply(context, Map.of("image_upload_id", UPLOAD_ID));

    ArgumentCaptor<FileAttachmentResourceList> list = ArgumentCaptor.forClass(FileAttachmentResourceList.class);
    verify(attachmentService).saveAttachments(list.capture(), eq(identity));
    assertEquals(List.of(new FileAttachmentObject(null, UPLOAD_ID, "kept alt", "custom", null, null)),
                 list.getValue().getUploadedFiles());
  }

  @Test
  void testReadReturnsTheStoredOrientationAndFrame() throws Exception {
    storeLiveSetting();
    storeImage(LIVE_NAME, "file-1", null, "phone", null, null);
    attachments.get(LIVE_NAME).getFirst().setOrientation("vertical");
    attachments.get(LIVE_NAME).getFirst().setFrame(new ImageFrame("dark", "#E3E8F5FF", "#6684C4", "bottom-left", 26, 28, 28, 0, 28));

    Map<String, Object> settings = plugin.read(context(LIVE_NAME, false));

    assertEquals("phone", settings.get("format"));
    assertEquals("vertical", settings.get("orientation"));
    assertEquals("dark", settings.get("frame_color"));
    assertEquals("#E3E8F5FF", settings.get("frame_background_color"));
    assertEquals("#6684C4", settings.get("frame_accent_color"));
    assertEquals("bottom-left", settings.get("frame_accent_position"));
    assertEquals(26, settings.get("frame_radius"));
    assertEquals(28, settings.get("frame_margin_top"));
    assertEquals(28, settings.get("frame_margin_right"));
    assertEquals(0, settings.get("frame_margin_bottom"));
    assertEquals(28, settings.get("frame_margin_left"));
  }

  @Test
  void testReadReportsTheDefaultsOfAnImageWithoutFrame() throws Exception {
    storeLiveSetting();
    storeImage(LIVE_NAME, "file-1", null, "square", null, null);

    Map<String, Object> settings = plugin.read(context(LIVE_NAME, false));

    assertEquals("", settings.get("orientation"));
    assertEquals("light", settings.get("frame_color"));
    assertEquals("", settings.get("frame_background_color"));
    assertEquals("", settings.get("frame_accent_color"));
    assertEquals("none", settings.get("frame_accent_position"));
    assertEquals(0, settings.get("frame_radius"));
    assertEquals(0, settings.get("frame_margin_bottom"));
  }

  @Test
  void testApplyKeepsTheStoredOrientationAndFrameWhenAnotherPropertyChanges() throws Exception {
    storeLiveSetting();
    storeImage(LIVE_NAME, "file-1", null, "tablet", null, null);
    ImageFrame frame = new ImageFrame("light", "#E3E8F5FF", null, "none", 16, 28, 28, 28, 28);
    attachments.get(LIVE_NAME).getFirst().setOrientation("vertical");
    attachments.get(LIVE_NAME).getFirst().setFrame(frame.clone());
    ApplicationSettingsContext context = context(LIVE_NAME, true);
    when(applicationSettingsService.isOwner(context)).thenReturn(true);

    plugin.apply(context, Map.of("alt_text", "Team"));

    ArgumentCaptor<FileAttachmentResourceList> list = ArgumentCaptor.forClass(FileAttachmentResourceList.class);
    verify(attachmentService).saveAttachments(list.capture(), eq(identity));
    assertEquals(List.of(new FileAttachmentObject("file-1", null, "Team", "tablet", null, null, "vertical", frame)),
                 list.getValue().getAttachedFiles());
  }

  @Test
  void testApplyMergesTheGivenFrameSettingsWithTheStoredFrame() throws Exception {
    storeLiveSetting();
    storeImage(LIVE_NAME, "file-1", null, "landscape", null, null);
    attachments.get(LIVE_NAME).getFirst().setFrame(new ImageFrame(null, "#E3E8F5FF", null, null, 16, null, null, null, null));
    ApplicationSettingsContext context = context(LIVE_NAME, true);
    when(applicationSettingsService.isOwner(context)).thenReturn(true);

    plugin.apply(context,
                 Map.of("frame_background_color",
                        "",
                        "frame_accent_color",
                        "#6684C4FF",
                        "frame_accent_position",
                        "bottom-right",
                        "frame_margin_bottom",
                        0,
                        "orientation",
                        "vertical"));

    ArgumentCaptor<FileAttachmentResourceList> list = ArgumentCaptor.forClass(FileAttachmentResourceList.class);
    verify(attachmentService).saveAttachments(list.capture(), eq(identity));
    FileAttachmentObject saved = list.getValue().getAttachedFiles().getFirst();
    assertEquals(new ImageFrame(null, null, "#6684C4FF", "bottom-right", 16, null, null, 0, null), saved.getFrame());
    assertNull(saved.getOrientation(), "An orientation is stored for a device format only");
  }

  @Test
  void testApplyGivesADeviceFormatTheHorizontalOrientationByDefault() throws Exception {
    storeLiveSetting();
    storeImage(LIVE_NAME, "file-1", null, "square", null, null);
    ApplicationSettingsContext context = context(LIVE_NAME, true);
    when(applicationSettingsService.isOwner(context)).thenReturn(true);

    plugin.apply(context, Map.of("format", "laptop"));

    ArgumentCaptor<FileAttachmentResourceList> list = ArgumentCaptor.forClass(FileAttachmentResourceList.class);
    verify(attachmentService).saveAttachments(list.capture(), eq(identity));
    FileAttachmentObject saved = list.getValue().getAttachedFiles().getFirst();
    assertEquals("laptop", saved.getFormat());
    assertEquals("horizontal", saved.getOrientation());
    assertNull(saved.getFrame());
  }

  @Test
  void testApplyLeavesAnImageUnchangedWhenItsFrameIsSentBack() throws Exception {
    storeLiveSetting();
    storeImage(LIVE_NAME, "file-1", null, "phone", null, null);
    attachments.get(LIVE_NAME).getFirst().setOrientation("horizontal");
    attachments.get(LIVE_NAME).getFirst().setFrame(new ImageFrame("light", null, null, null, 16, null, null, null, null));
    ApplicationSettingsContext context = context(LIVE_NAME, true);

    plugin.apply(context, Map.of("frame_radius", 16, "orientation", "horizontal"));

    verify(cmsService, never()).saveSettingName(any(), any(), any(), anyLong(), anyLong());
    verify(attachmentService, never()).saveAttachments(any(), any());
  }

  @Test
  void testApplyOfAFrameChangeOnAWindowItDoesNotOwnCopiesTheImage() throws Exception {
    storeLiveSetting();
    storeImage(LIVE_NAME, "file-1", null, "phone", null, null);
    attachments.get(LIVE_NAME).getFirst().setOrientation("horizontal");
    attachments.get(LIVE_NAME).getFirst().setFrame(new ImageFrame("light", null, null, null, 16, null, null, null, null));
    doAnswer(invocation -> {
      String copyName = invocation.getArgument(3);
      attachments.put(copyName, new ArrayList<>(List.of(attachments.get(LIVE_NAME).getFirst().clone())));
      return null;
    }).when(attachmentService).copyAttachments(eq(OBJECT_TYPE), eq(LIVE_NAME), eq(OBJECT_TYPE), anyString(), eq(null), eq(IDENTITY_ID));
    ApplicationSettingsContext context = context(LIVE_NAME, true);

    plugin.apply(context, Map.of("frame_radius", 24));

    verify(cmsService).saveSettingName(eq(OBJECT_TYPE), anyString(), eq(LIVE_PAGE), eq(0L), eq(IDENTITY_ID));
    ArgumentCaptor<FileAttachmentResourceList> list = ArgumentCaptor.forClass(FileAttachmentResourceList.class);
    verify(attachmentService).saveAttachments(list.capture(), eq(identity));
    assertEquals(Integer.valueOf(24), list.getValue().getAttachedFiles().getFirst().getFrame().getRadius());
    assertEquals(Integer.valueOf(16), attachments.get(LIVE_NAME).getFirst().getFrame().getRadius());
  }

  @Test
  void testReadValuesSentBackWriteNothingWhateverTheStoredOrientation() throws Exception {
    storeLiveSetting();
    lenient().doAnswer(invocation -> {
      attachments.put(invocation.getArgument(3), new ArrayList<>(List.of(attachments.get(LIVE_NAME).getFirst().clone())));
      return null;
    }).when(attachmentService).copyAttachments(eq(OBJECT_TYPE), eq(LIVE_NAME), eq(OBJECT_TYPE), anyString(), eq(null), eq(IDENTITY_ID));
    ApplicationSettingsContext context = context(LIVE_NAME, true);
    for (String[] stored : new String[][] { { "phone", null }, { "square", "vertical" }, { "tablet", "vertical" } }) {
      storeImage(LIVE_NAME, "file-1", "alt", stored[0], null, null);
      attachments.get(LIVE_NAME).getFirst().setOrientation(stored[1]);

      plugin.apply(context, new HashMap<>(plugin.read(context)));
    }

    verify(cmsService, never()).saveSettingName(any(), any(), any(), anyLong(), anyLong());
    verify(attachmentService, never()).saveAttachments(any(), any());
  }

  @Test
  void testValidateRefusesAnInvalidFrameSetting() {
    storeLiveSetting();
    storeImage(LIVE_NAME, "file-1", null, "phone", null, null);
    ApplicationSettingsContext context = context(LIVE_NAME, true);
    for (Map<String, Object> settings : List.<Map<String, Object>> of(Map.of("orientation", "diagonal"),
                                                                       Map.of("frame_color", "red"),
                                                                       Map.of("frame_background_color", "red;display:none"),
                                                                       Map.of("frame_accent_color", "#12345"),
                                                                       Map.of("frame_accent_position", "top"),
                                                                       Map.of("frame_radius", 201),
                                                                       Map.of("frame_margin_top", -1),
                                                                       Map.of("frame_margin_left", 1.5),
                                                                       Map.of("frame_margin_right", "10"))) {
      IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> plugin.validate(context, settings));
      assertTrue(exception.getMessage().contains(settings.keySet().iterator().next()), exception.getMessage());
    }
  }

  @Test
  void testValidateLeavesTheUploadUsable() throws Exception {
    ApplicationSettingsContext context = context(null, true);

    plugin.validate(context, Map.of("image_upload_id", UPLOAD_ID, "format", "square"));

    verify(uploadService, never()).removeUploadResource(anyString());
    verify(attachmentService, never()).saveAttachments(any(), any());
  }

  private void storeLiveSetting() {
    lenient().when(cmsService.getSetting(OBJECT_TYPE, LIVE_NAME)).thenReturn(new CMSSetting(OBJECT_TYPE, LIVE_NAME, LIVE_PAGE, 0L));
  }

  private void storeImage(String name, String fileId, String altText, String format, String linkUrl, String linkTarget) {
    ObjectAttachmentDetail image = new ObjectAttachmentDetail(fileId, "image.png", "image/png", 10, 0, USERNAME);
    image.setAltText(altText);
    image.setFormat(format);
    image.setLinkUrl(linkUrl);
    image.setLinkTarget(linkTarget);
    attachments.put(name, new ArrayList<>(List.of(image)));
  }

  private ApplicationSettingsContext siteContext(String homePageReference) {
    return new ApplicationSettingsContext(12L, "content/Image", new HashMap<>(), true, true, null, null, homePageReference, 0L, USERNAME);
  }

  private ApplicationSettingsContext context(String name, boolean draft) {
    Map<String, String> preferences = new HashMap<>();
    if (name != null) {
      preferences.put("name", name);
    }
    return new ApplicationSettingsContext(12L,
                                          "content/Image",
                                          preferences,
                                          false,
                                          draft,
                                          null,
                                          null,
                                          LIVE_PAGE,
                                          0L,
                                          USERNAME);
  }

  private static ObjectAttachmentDetail detail(String id, FileAttachmentObject file) {
    ObjectAttachmentDetail detail = new ObjectAttachmentDetail(id, "image.png", "image/png", 10, 0, USERNAME);
    detail.setAltText(file.getAltText());
    detail.setFormat(file.getFormat());
    detail.setLinkUrl(file.getLinkUrl());
    detail.setLinkTarget(file.getLinkTarget());
    detail.setOrientation(file.getOrientation());
    detail.setFrame(file.getFrame());
    return detail;
  }

}
