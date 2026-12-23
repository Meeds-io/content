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
package io.meeds.content.image.service;

import static io.meeds.content.image.plugin.ImageAttachmentPlugin.OBJECT_TYPE;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.exoplatform.services.security.Identity;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.mockito.InOrder;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.file.model.FileItem;
import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.container.configuration.ConfigurationManager;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.attachment.model.ImageFrame;
import org.exoplatform.social.attachment.model.ObjectAttachmentDetail;
import org.exoplatform.social.attachment.model.ObjectAttachmentList;
import org.exoplatform.social.attachment.model.UploadedAttachmentDetail;
import org.exoplatform.upload.UploadResource;
import org.exoplatform.upload.UploadService;
import org.springframework.test.util.ReflectionTestUtils;

import io.meeds.content.image.model.ImageInitData;
import io.meeds.social.cms.service.CMSService;
import io.meeds.social.util.JsonUtils;

@ExtendWith(MockitoExtension.class)
class ImageServiceTest {

  private static final String PAGE        = "portal::classic::home";

  private static final long   IDENTITY_ID = 7L;

  /** The first bytes of a PNG file, enough for its type to be recognised */
  private static final byte[]            PNG                  = new byte[] { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0 };

  @Mock
  private CMSService          cmsService;

  @Mock
  private AttachmentService   attachmentService;

  @Mock
  private ConfigurationManager configurationManager;

  @Mock
  private FileService          fileService;

  @Mock
  private UploadService        uploadService;

  @InjectMocks
  private ImageService        imageService;

  @Test
  void testCreateImageSettingTakesAFreeNameKeyedOnThePage() throws Exception {
    when(cmsService.isSettingNameExists(eq(OBJECT_TYPE), anyString())).thenReturn(true, false);

    String name = imageService.createImageSetting(12L, PAGE, 3L, IDENTITY_ID);

    assertTrue(name.startsWith("Untitled-12-"));
    ArgumentCaptor<String> checked = ArgumentCaptor.forClass(String.class);
    verify(cmsService, times(2)).isSettingNameExists(eq(OBJECT_TYPE), checked.capture());
    assertEquals(name, checked.getAllValues().get(1));
    verify(cmsService).saveSettingName(OBJECT_TYPE, name, PAGE, 3L, IDENTITY_ID);
  }

  /**
   * An image is deleted by one who may edit its setting: its files, then the
   * setting. A name no setting holds, or a user who may not edit it, deletes
   * nothing.
   */
  @Test
  void testDeleteImageDeletesItsFilesThenItsSettingForOneWhoMayEditIt() throws Exception {
    Identity editor = new Identity("mary");
    assertThrows(ObjectNotFoundException.class, () -> imageService.deleteImage("image", editor));

    when(cmsService.isSettingNameExists(OBJECT_TYPE, "image")).thenReturn(true);

    assertThrows(IllegalAccessException.class, () -> imageService.deleteImage("image", editor));
    verify(attachmentService, never()).deleteAttachments(anyString(), anyString());
    verify(cmsService, never()).deleteSetting(any(), anyString(), anyString());

    when(cmsService.hasEditPermission(editor, OBJECT_TYPE, "image")).thenReturn(true);

    imageService.deleteImage("image", editor);

    InOrder order = inOrder(attachmentService, cmsService);
    order.verify(attachmentService).deleteAttachments(OBJECT_TYPE, "image");
    order.verify(cmsService).deleteSetting(editor, OBJECT_TYPE, "image");
  }

  @Test
  void testCopyImageCopiesTheAttachment() {
    imageService.copyImage("source", "copy", IDENTITY_ID);

    verify(attachmentService).copyAttachments(OBJECT_TYPE, "source", OBJECT_TYPE, "copy", null, IDENTITY_ID);
  }

  @Test
  void testImportImageStoresTheDecodedContentAndDeletesItsTemporaryFile() throws Exception {
    List<byte[]> stored = new ArrayList<>();
    doAnswer(invocation -> {
      UploadedAttachmentDetail detail = invocation.getArgument(0);
      stored.add(Files.readAllBytes(new File(detail.getUploadedResource().getStoreLocation()).toPath()));
      return null;
    }).when(attachmentService).saveAttachment(any(), eq(OBJECT_TYPE), eq("name"), eq(null), eq(IDENTITY_ID));

    imageService.importImage("name", Base64.getEncoder().encodeToString(PNG), IDENTITY_ID);

    ArgumentCaptor<UploadedAttachmentDetail> detail = ArgumentCaptor.forClass(UploadedAttachmentDetail.class);
    verify(attachmentService).saveAttachment(detail.capture(), eq(OBJECT_TYPE), eq("name"), eq(null), eq(IDENTITY_ID));
    UploadResource resource = detail.getValue().getUploadedResource();
    assertEquals("image/png", resource.getMimeType());
    assertEquals(UploadResource.UPLOADED_STATUS, resource.getStatus());
    assertArrayEquals(PNG, stored.getFirst());
    assertFalse(new File(resource.getStoreLocation()).exists());
    assertNull(detail.getValue().getFormat());
    assertNull(detail.getValue().getAltText());
    assertNull(detail.getValue().getFrame());
  }

  /**
   * The image of a setting is exported with its display properties, and the
   * export imports back into the same picture and properties
   */
  @Test
  void testExportedImageImportsBackWithItsProperties() throws Exception {
    ImageFrame frame = new ImageFrame("dark", "#112233", "#445566", "bottom-left", 8, 1, 2, 3, 4);
    ObjectAttachmentDetail attachment = new ObjectAttachmentDetail("12", "image.png", "image/png", 3, 0, "mary");
    attachment.setFormat("tablet");
    attachment.setOrientation("vertical");
    attachment.setAltText("Team");
    attachment.setLinkUrl("https://meeds.io/about");
    attachment.setLinkTarget("_blank");
    attachment.setFrame(frame);
    ObjectAttachmentList list = new ObjectAttachmentList();
    list.setAttachments(List.of(attachment));
    when(attachmentService.getAttachments(OBJECT_TYPE, "source")).thenReturn(list);
    FileItem file = org.mockito.Mockito.mock(FileItem.class);
    when(file.getAsByte()).thenReturn(PNG);
    when(fileService.getFile(12L)).thenReturn(file);

    String exported = imageService.exportImage("source");

    ImageInitData data = JsonUtils.fromJsonString(exported, ImageInitData.class);
    assertEquals(new ImageInitData(Base64.getEncoder().encodeToString(PNG),
                                   "tablet",
                                   "Team",
                                   "https://meeds.io/about",
                                   "_blank",
                                   "vertical",
                                   frame),
                 data);

    imageService.importImage("copy", exported, IDENTITY_ID);

    UploadedAttachmentDetail imported = importedDetail("copy");
    assertEquals("tablet", imported.getFormat());
    assertEquals("vertical", imported.getOrientation());
    assertEquals("Team", imported.getAltText());
    assertEquals("https://meeds.io/about", imported.getLinkUrl());
    assertEquals("_blank", imported.getLinkTarget());
    assertEquals(frame, imported.getFrame());
  }

  @Test
  void testExportOfASettingWithoutImageIsNull() throws Exception {
    assertNull(imageService.exportImage("empty"));

    ObjectAttachmentList list = new ObjectAttachmentList();
    list.setAttachments(List.of(new ObjectAttachmentDetail("12", "image.png", "image/png", 3, 0, "mary")));
    when(attachmentService.getAttachments(OBJECT_TYPE, "deleted")).thenReturn(list);

    assertNull(imageService.exportImage("deleted"));
  }

  /**
   * A data.init is written by whoever may edit the page: a property that the
   * Image's settings would refuse is left out, the picture and the valid
   * properties are imported
   */
  @Test
  void testImportLeavesOutThePropertiesTheImageRulesRefuse() throws Exception {
    String data = "{\"image\":\"iVBORw0KGgoAAAAA\",\"format\":\"square\",\"altText\":\"<img src=x onerror=alert(1)>\","
        + "\"linkUrl\":\"javascript:alert(1)\",\"linkTarget\":\"_top\",\"orientation\":\"vertical\","
        + "\"frame\":{\"frameColor\":\"pink\",\"backgroundColor\":\"#112233\",\"accentColor\":\"red;x\","
        + "\"accentPosition\":\"middle\",\"radius\":999,\"marginTop\":-1,\"marginLeft\":4},\"unknown\":true}";

    imageService.importImage("name", data, IDENTITY_ID);

    UploadedAttachmentDetail imported = importedDetail("name");
    assertEquals("square", imported.getFormat());
    assertEquals("<img src=x onerror=alert(1)>", imported.getAltText());
    assertNull(imported.getLinkUrl());
    assertNull(imported.getLinkTarget());
    assertNull(imported.getOrientation());
    assertEquals(new ImageFrame(null, "#112233", null, null, null, null, null, null, 4), imported.getFrame());
  }

  @Test
  void testImportLeavesOutAnUnknownFormatAndGivesADeviceFormatItsDefaultOrientation() throws Exception {
    imageService.importImage("unknown", "{\"image\":\"iVBORw0KGgoAAAAA\",\"format\":\"poster\",\"orientation\":\"vertical\"}", IDENTITY_ID);
    imageService.importImage("phone", "{\"image\":\"iVBORw0KGgoAAAAA\",\"format\":\"phone\",\"orientation\":\"diagonal\"}", IDENTITY_ID);

    assertNull(importedDetail("unknown").getFormat());
    assertNull(importedDetail("unknown").getOrientation());
    assertEquals("phone", importedDetail("phone").getFormat());
    assertEquals("horizontal", importedDetail("phone").getOrientation());
  }

  /**
   * A data.init that starts as a JSON object but cannot be read, or carries
   * no picture, imports nothing, so that the window renders without image
   * and can be given one
   */
  @Test
  void testImportOfADataInitThatCannotBeReadStoresNothing() throws Exception {
    for (String data : List.of("{\"format\":\"square\"}", "{\"image\":\"\"}", "{\"image\":12}", "{not json", "  ")) {
      imageService.importImage("name", data, IDENTITY_ID);
    }
    verify(attachmentService, never()).saveAttachment(any(), anyString(), anyString(), any(), anyLong());
  }

  /**
   * A property of another type than the one it takes is left out like a
   * refused value, without making the rest unreadable
   */
  @Test
  void testImportLeavesOutAPropertyOfAnotherType() throws Exception {
    imageService.importImage("name",
                             "{\"image\":\"iVBORw0KGgoAAAAA\",\"format\":\"square\",\"altText\":{\"en\":\"Team\"},\"frame\":\"dark\","
                                 + "\"linkUrl\":42}",
                             IDENTITY_ID);

    UploadedAttachmentDetail imported = importedDetail("name");
    assertEquals("square", imported.getFormat());
    assertNull(imported.getAltText());
    assertNull(imported.getFrame());
    assertNull(imported.getLinkUrl());
  }

  /**
   * The picture of a data.init is checked as an uploaded image: a type other
   * than PNG, JPEG, GIF and WebP, an SVG included, a picture over the upload
   * limit or one the upload validation refuses imports nothing, and the
   * picture is stored with the type its first bytes show
   */
  @Test
  void testImportChecksThePictureAsAnUploadedImage() throws Exception {
    String svg = Base64.getEncoder().encodeToString("<svg xmlns=\"http://www.w3.org/2000/svg\"/>".getBytes());
    imageService.importImage("svg", svg, IDENTITY_ID);
    imageService.importImage("text", Base64.getEncoder().encodeToString("not an image".getBytes()), IDENTITY_ID);
    ReflectionTestUtils.setField(imageService, "imageUploadLimit", 1);
    imageService.importImage("large", Base64.getEncoder().encodeToString(java.util.Arrays.copyOf(PNG, 1024 * 1024 + 1)), IDENTITY_ID);
    // Refused on its length before it is decoded: the characters Base64 skips leave a small picture
    imageService.importImage("long", "!".repeat(1500000) + Base64.getEncoder().encodeToString(PNG), IDENTITY_ID);
    ReflectionTestUtils.setField(imageService, "imageUploadLimit", 0);
    doThrow(new IllegalStateException("refused")).when(uploadService).validate(anyString(), eq("image/png"), any());
    imageService.importImage("refused", Base64.getEncoder().encodeToString(PNG), IDENTITY_ID);
    verify(attachmentService, never()).saveAttachment(any(), anyString(), anyString(), any(), anyLong());

    byte[] jpeg = new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0 };
    imageService.importImage("jpeg", "{\"image\":\"" + Base64.getEncoder().encodeToString(jpeg) + "\"}", IDENTITY_ID);

    assertEquals("image/jpeg", importedDetail("jpeg").getUploadedResource().getMimeType());
    assertEquals("image.jpeg", importedDetail("jpeg").getUploadedResource().getFileName());
    verify(uploadService).validate(anyString(), eq("image/jpeg"), any());
  }

  /**
   * A copied link keeps what the Image settings drawer stores, an email
   * address, a phone number or a bare domain included, and leaves out a
   * scheme the page would not link
   */
  @Test
  void testImportKeepsTheLinksTheDrawerStores() throws Exception {
    List<String> kept = List.of("contact@meeds.io", "+33 1 23 45 67 89", "meeds.io", "mailto:contact@meeds.io", "tel:+33123",
                                "https://meeds.io/a", "https://meeds.io:8443/a", "/portal/classic");
    for (String link : kept) {
      imageService.importImage(link, "{\"image\":\"iVBORw0KGgoAAAAA\",\"linkUrl\":\"" + link + "\"}", IDENTITY_ID);
      assertEquals(link, importedDetail(link).getLinkUrl());
    }
    for (String link : List.of("javascript:alert(1)", "JavaScript:alert(1)", "javascript:0;alert(1)", "data:text/html,x",
                               "data:0,x", "vbscript:x")) {
      imageService.importImage(link, "{\"image\":\"iVBORw0KGgoAAAAA\",\"linkUrl\":\"" + link + "\"}", IDENTITY_ID);
      assertNull(importedDetail(link).getLinkUrl(), link);
    }
  }

  @Test
  void testImportKeepsAnAltTextWithinItsLengthWhateverItHolds() throws Exception {
    imageService.importImage("alt", "{\"image\":\"iVBORw0KGgoAAAAA\",\"altText\":\"a < b\"}", IDENTITY_ID);
    imageService.importImage("long", "{\"image\":\"iVBORw0KGgoAAAAA\",\"altText\":\"" + "a".repeat(1001) + "\"}", IDENTITY_ID);

    assertEquals("a < b", importedDetail("alt").getAltText());
    assertNull(importedDetail("long").getAltText());
  }

  private UploadedAttachmentDetail importedDetail(String settingName) throws Exception {
    ArgumentCaptor<UploadedAttachmentDetail> detail = ArgumentCaptor.forClass(UploadedAttachmentDetail.class);
    verify(attachmentService, org.mockito.Mockito.atLeastOnce()).saveAttachment(detail.capture(),
                                                                                  eq(OBJECT_TYPE),
                                                                                  eq(settingName),
                                                                                  eq(null),
                                                                                  eq(IDENTITY_ID));
    return detail.getValue();
  }

  @Test
  void testImportImageDeletesItsTemporaryFileWhenTheSaveFails() throws Exception {
    doThrow(new IOException("disk")).when(attachmentService).saveAttachment(any(), any(), any(), any(), anyLong());
    String content = Base64.getEncoder().encodeToString(PNG);

    assertThrows(IOException.class, () -> imageService.importImage("name", content, IDENTITY_ID));

    ArgumentCaptor<UploadedAttachmentDetail> detail = ArgumentCaptor.forClass(UploadedAttachmentDetail.class);
    verify(attachmentService).saveAttachment(detail.capture(), any(), any(), any(), anyLong());
    assertFalse(new File(detail.getValue().getUploadedResource().getStoreLocation()).exists());
  }

  @Test
  void testImportImageFileStoresTheFileOfThePath() throws Exception {
    imageService.importImageFile("name", "/images/banner.png", IDENTITY_ID);

    ArgumentCaptor<UploadedAttachmentDetail> detail = ArgumentCaptor.forClass(UploadedAttachmentDetail.class);
    verify(attachmentService).saveAttachment(detail.capture(), eq(OBJECT_TYPE), eq("name"), eq(null), eq(IDENTITY_ID));
    UploadResource resource = detail.getValue().getUploadedResource();
    assertEquals("banner.png", resource.getFileName());
    assertEquals("/images/banner.png", resource.getStoreLocation());
    assertEquals("image/png", resource.getMimeType());
    assertEquals(UploadResource.UPLOADED_STATUS, resource.getStatus());
  }

  @Test
  void testPackagedImageIsImportedFromTheFileItsConfigurationPathNames() throws Exception {
    when(configurationManager.getResource("war:/images/banner.png")).thenReturn(new URL("file:/opt/webapps/content/images/banner.png"));

    imageService.importPackagedImage("name", "war:/images/banner.png", IDENTITY_ID);

    ArgumentCaptor<UploadedAttachmentDetail> detail = ArgumentCaptor.forClass(UploadedAttachmentDetail.class);
    verify(attachmentService).saveAttachment(detail.capture(), eq(OBJECT_TYPE), eq("name"), eq(null), eq(IDENTITY_ID));
    assertEquals("/opt/webapps/content/images/banner.png", detail.getValue().getUploadedResource().getStoreLocation());
  }

  @Test
  void testPackagedImageThatDoesNotExistIsRefusedBeforeAnyAttachment() throws Exception {
    when(configurationManager.getResource("war:/images/missing.png")).thenReturn(null);

    assertThrows(IllegalStateException.class, () -> imageService.importPackagedImage("name", "war:/images/missing.png", IDENTITY_ID));
    verify(attachmentService, never()).saveAttachment(any(), anyString(), anyString(), any(), anyLong());
  }

}
