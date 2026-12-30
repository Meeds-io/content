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

import static io.meeds.content.block.util.ContentBlockSettingsUtils.IMAGE_FILE_ID;
import static io.meeds.content.block.util.ContentBlockSettingsUtils.IMAGE_UPLOAD_ID;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.page.PageContext;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.page.PageState;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.MembershipEntry;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.attachment.model.ObjectAttachmentDetail;
import org.exoplatform.social.core.mock.MockUploadService;
import org.exoplatform.upload.UploadResource;
import org.exoplatform.upload.UploadService;

import io.meeds.content.AbstractSpringConfigurationTest;
import io.meeds.content.block.model.ContentBlockView;
import io.meeds.content.block.plugin.TabsBlockTypePlugin;
import io.meeds.content.block.plugin.VideoBlockTypePlugin;
import io.meeds.content.block.util.ContentBlockSettingsUtils;
import io.meeds.social.cms.service.CMSService;

/**
 * The video of a block, saved through the platform's attachments and uploads,
 * not mocks: what the block keeps, removes and refuses
 */
public class ContentBlockVideosTest extends AbstractSpringConfigurationTest { // NOSONAR

  private static final String   USERS_GROUP          = "*:/platform/users";

  private static final String   ADMINISTRATORS_GROUP = "*:/platform/administrators";

  private static final String   WRITER               = "root";

  private static final Identity ADMINISTRATOR        = new Identity(WRITER,
                                                                    Arrays.asList(MembershipEntry.parse(ADMINISTRATORS_GROUP),
                                                                                  MembershipEntry.parse(USERS_GROUP)));

  private static final byte[]   MP4                  =
                                    "\0\0\0\u0018ftypisom\0\0\2\0isomiso2".getBytes(StandardCharsets.ISO_8859_1);

  private static final byte[]   WEBM                 = { 0x1A, 0x45, (byte) 0xDF, (byte) 0xA3, (byte) 0x9F, 0x42, (byte) 0x86,
      (byte) 0x81, 0x01, 0x42, (byte) 0x82, (byte) 0x84, 'w', 'e', 'b', 'm' };

  private static final byte[]   PNG                  = { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13 };

  @Autowired
  private ContentBlockService     contentBlockService;

  @Autowired
  private ContentBlockImageWriter contentBlockImageWriter;

  @Autowired
  private CMSService              cmsService;

  @Autowired
  private AttachmentService       attachmentService;

  @Autowired
  private UploadService           uploadService;

  private LayoutService           layoutService;

  @Before
  @Override
  public void setUp() {
    super.setUp();
    layoutService = getContainer().getComponentInstanceOfType(LayoutService.class);
    // A removed file is removed by the save that stops naming it
    ReflectionTestUtils.setField(contentBlockImageWriter, "unusedDelay", 0L);
  }

  @After
  @Override
  public void tearDown() {
    ReflectionTestUtils.setField(contentBlockImageWriter, "unusedDelay", 600L);
    ReflectionTestUtils.setField(contentBlockService, "videoUploadLimit", 200);
    ReflectionTestUtils.setField(contentBlockService, "imageUploadLimit", 10);
    super.tearDown();
  }

  @Test
  public void testNewVideoIsStoredAsAnAttachmentOfItsTypeAndNamedByItsFileId() throws Exception {
    String name = initBlock("videosNewBlock");
    ContentBlockView view = contentBlockService.saveBlock(name, video(newFile(upload(WRITER, MP4, "video/mp4"))), ADMINISTRATOR);

    Map<?, ?> video = (Map<?, ?>) view.settings().get("video");
    String fileId = (String) video.get(IMAGE_FILE_ID);
    assertNotNull(fileId);
    assertNull(video.get(IMAGE_UPLOAD_ID));
    assertEquals(List.of(fileId), attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name));
    assertEquals("video/mp4", attachment(name, fileId).getMimetype());
    assertEquals(fileId,
                 ((Map<?, ?>) contentBlockService.getBlockView(name, "en", null).settings().get("video")).get(IMAGE_FILE_ID));

    String webmName = initBlock("videosWebmBlock");
    view = contentBlockService.saveBlock(webmName, video(newFile(upload(WRITER, WEBM, "video/webm"))), ADMINISTRATOR);
    assertEquals("video/webm",
                 attachment(webmName, (String) ((Map<?, ?>) view.settings().get("video")).get(IMAGE_FILE_ID)).getMimetype());
  }

  @Test
  public void testVideoAndCoverAreKeptTogetherAndRemovedWhenNoLongerNamed() throws Exception {
    String name = initBlock("videosKeptBlock");
    Map<String, Object> settings = video(newFile(upload(WRITER, MP4, "video/mp4")));
    settings.put("cover", newFile(upload(WRITER, PNG, "image/png")));
    ContentBlockView view = contentBlockService.saveBlock(name, settings, ADMINISTRATOR);
    restartTransaction();
    String videoFileId = (String) ((Map<?, ?>) view.settings().get("video")).get(IMAGE_FILE_ID);
    String coverFileId = (String) ((Map<?, ?>) view.settings().get("cover")).get(IMAGE_FILE_ID);
    assertEquals(2, attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name).size());

    // A save that keeps both leaves both files: the video is not an unused image
    settings = video(keptFile(videoFileId));
    settings.put("cover", keptFile(coverFileId));
    settings.put("format", "1:1");
    contentBlockService.saveBlock(name, settings, ADMINISTRATOR);
    restartTransaction();
    List<String> fileIds = attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name);
    assertEquals(2, fileIds.size());
    assertTrue(fileIds.contains(videoFileId));
    assertTrue(fileIds.contains(coverFileId));

    // A video read from an address: the uploaded one is removed, the cover kept
    Map<String, Object> urlSettings = new HashMap<>();
    urlSettings.put("source", "url");
    urlSettings.put("url", "https://example.org/a.mp4");
    urlSettings.put("cover", keptFile(coverFileId));
    contentBlockService.saveBlock(name, urlSettings, ADMINISTRATOR);
    restartTransaction();
    assertEquals(List.of(coverFileId), attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name));
  }

  @Test
  public void testTheVideoAndTheCoverOfATabAreRemovedWhenItsMediaChanges() throws Exception {
    String name = initBlock("videosTabsBlock", TabsBlockTypePlugin.TYPE);
    Map<String, Object> video = video(newFile(upload(WRITER, MP4, "video/mp4")));
    video.put("cover", newFile(upload(WRITER, PNG, "image/png")));
    Map<String, Object> otherVideo = video(newFile(upload(WRITER, WEBM, "video/webm")));
    ContentBlockView view = contentBlockService.saveBlock(name, tabs(tab("tab-1", video), tab("tab-2", otherVideo)), ADMINISTRATOR);
    restartTransaction();
    assertEquals(3, attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name).size());

    Map<?, ?> otherTab = (Map<?, ?>) ((List<?>) view.settings().get("tabs")).get(1);
    String otherFileId = (String) ((Map<?, ?>) ((Map<?, ?>) otherTab.get("video")).get("video")).get(IMAGE_FILE_ID);
    contentBlockService.saveBlock(name,
                                  tabs(Map.of("id", "tab-1", "media", "none"), tab("tab-2", video(keptFile(otherFileId)))),
                                  ADMINISTRATOR);
    restartTransaction();
    assertEquals(List.of(otherFileId), attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name));
  }

  @Test
  public void testFilesTheBlockMayNotUseAsItsVideoAreRefused() throws Exception {
    String otherName = initBlock("videosOtherBlock");
    ContentBlockView other = contentBlockService.saveBlock(otherName,
                                                           video(newFile(upload(WRITER, MP4, "video/mp4"))),
                                                           ADMINISTRATOR);
    restartTransaction();
    String otherFileId = (String) ((Map<?, ?>) other.settings().get("video")).get(IMAGE_FILE_ID);
    String name = initBlock("videosThiefBlock");

    // The video of another block
    assertRefused(name, video(keptFile(otherFileId)), ContentBlockSettingsUtils.INVALID_VIDEO);

    // An image of the block itself, named as its video
    Map<String, Object> coverOnly = new HashMap<>();
    coverOnly.put("cover", newFile(upload(WRITER, PNG, "image/png")));
    ContentBlockView view = contentBlockService.saveBlock(name, coverOnly, ADMINISTRATOR);
    restartTransaction();
    String coverFileId = (String) ((Map<?, ?>) view.settings().get("cover")).get(IMAGE_FILE_ID);
    assertRefused(name, video(keptFile(coverFileId)), ContentBlockSettingsUtils.INVALID_VIDEO);
    Map<String, Object> both = video(keptFile(coverFileId));
    both.put("cover", keptFile(coverFileId));
    assertRefused(name, both, ContentBlockSettingsUtils.INVALID_VIDEO);

    assertEquals(List.of(coverFileId), attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name));
  }

  @Test
  public void testTheVideoOfTheBlockIsRefusedAsItsCover() throws Exception {
    String name = initBlock("videosAsCoverBlock");
    ContentBlockView view = contentBlockService.saveBlock(name, video(newFile(upload(WRITER, MP4, "video/mp4"))), ADMINISTRATOR);
    restartTransaction();
    String videoFileId = (String) ((Map<?, ?>) view.settings().get("video")).get(IMAGE_FILE_ID);

    Map<String, Object> videoAsCover = new HashMap<>();
    videoAsCover.put("source", "url");
    videoAsCover.put("url", "https://example.org/a.mp4");
    videoAsCover.put("cover", keptFile(videoFileId));
    assertRefused(name, videoAsCover, ContentBlockSettingsUtils.INVALID_IMAGE);
    assertEquals(List.of(videoFileId), attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name));
  }

  @Test
  public void testAVideoDeclaredInAnotherCaseIsKeptByLaterSaves() throws Exception {
    String name = initBlock("videosCaseBlock");
    ContentBlockView view = contentBlockService.saveBlock(name, video(newFile(upload(WRITER, MP4, "Video/MP4"))), ADMINISTRATOR);
    restartTransaction();
    String videoFileId = (String) ((Map<?, ?>) view.settings().get("video")).get(IMAGE_FILE_ID);

    Map<String, Object> settings = video(keptFile(videoFileId));
    settings.put("format", "4:3");
    contentBlockService.saveBlock(name, settings, ADMINISTRATOR);
    restartTransaction();
    assertEquals(List.of(videoFileId), attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name));
  }

  @Test
  public void testUploadsThatAreNoVideoOfTheWriterAreRefused() throws Exception {
    String name = initBlock("videosUploadBlock");

    assertRefused(name, video(newFile(upload("john", MP4, "video/mp4"))), ContentBlockSettingsUtils.INVALID_VIDEO);
    assertRefused(name, video(newFile("1234-unknown")), ContentBlockSettingsUtils.INVALID_VIDEO);
    // A file whose content is not the declared type
    assertRefused(name,
                  video(newFile(upload(WRITER, "<html></html>".getBytes(StandardCharsets.UTF_8), "video/mp4"))),
                  ContentBlockService.INVALID_VIDEO_TYPE);
    assertRefused(name, video(newFile(upload(WRITER, PNG, "video/mp4"))), ContentBlockService.INVALID_VIDEO_TYPE);
    // Stored and served with the type its sender declared: it must be the type its content was checked against
    assertRefused(name, video(newFile(upload(WRITER, MP4, "text/html"))), ContentBlockService.INVALID_VIDEO_TYPE);
    assertRefused(name, video(newFile(upload(WRITER, MP4, "video/webm"))), ContentBlockService.INVALID_VIDEO_TYPE);
    assertRefused(name, video(newFile(upload(WRITER, MP4, null))), ContentBlockService.INVALID_VIDEO_TYPE);
    // A video sent as the cover, and one upload named twice
    Map<String, Object> videoAsCover = new HashMap<>();
    videoAsCover.put("cover", newFile(upload(WRITER, MP4, "video/mp4")));
    assertRefused(name, videoAsCover, ContentBlockService.INVALID_IMAGE_TYPE);
    String uploadId = upload(WRITER, MP4, "video/mp4");
    Map<String, Object> twice = video(newFile(uploadId));
    twice.put("cover", newFile(uploadId));
    assertRefused(name, twice, ContentBlockService.INVALID_IMAGE_TYPE);

    UploadResource receiving = uploadService.getUploadResource(upload(WRITER, MP4, "video/mp4"));
    receiving.setStatus(UploadResource.UPLOADING_STATUS);
    assertRefused(name, video(newFile(receiving.getUploadId())), ContentBlockSettingsUtils.INVALID_VIDEO);

    assertTrue(attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name).isEmpty());
    assertNull(contentBlockService.getBlock(name).settings());
  }

  @Test
  public void testAVideoLargerThanTheVideoLimitIsRefused() throws Exception {
    String name = initBlock("videosLargeBlock");
    // A video is not held to the images' limit
    ReflectionTestUtils.setField(contentBlockService, "imageUploadLimit", 1);
    UploadResource accepted = uploadService.getUploadResource(upload(WRITER, MP4, "video/mp4"));
    accepted.addUploadedBytes(150d * 1024 * 1024);
    contentBlockService.saveBlock(name, video(newFile(accepted.getUploadId())), ADMINISTRATOR);
    restartTransaction();
    assertEquals(1, attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name).size());

    UploadResource large = uploadService.getUploadResource(upload(WRITER, MP4, "video/mp4"));
    large.addUploadedBytes(201d * 1024 * 1024);
    assertRefused(name, video(newFile(large.getUploadId())), ContentBlockService.VIDEO_TOO_LARGE);

    ReflectionTestUtils.setField(contentBlockService, "videoUploadLimit", 100);
    UploadResource overTheSetLimit = uploadService.getUploadResource(upload(WRITER, MP4, "video/mp4"));
    overTheSetLimit.addUploadedBytes(101d * 1024 * 1024);
    assertRefused(name, video(newFile(overTheSetLimit.getUploadId())), ContentBlockService.VIDEO_TOO_LARGE);
    assertEquals(1, attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name).size());
  }

  @Test
  public void testTheLimitShownIsTheSmallerOfTheVideoAndThePlatformLimits() {
    ReflectionTestUtils.setField(contentBlockService, "videoUploadLimit", 200);
    ReflectionTestUtils.setField(contentBlockService, "imageUploadLimit", 10);
    assertEquals(10, contentBlockService.getVideoUploadLimit());
    ReflectionTestUtils.setField(contentBlockService, "imageUploadLimit", 500);
    assertEquals(200, contentBlockService.getVideoUploadLimit());
    ReflectionTestUtils.setField(contentBlockService, "imageUploadLimit", 0);
    assertEquals(200, contentBlockService.getVideoUploadLimit());
    ReflectionTestUtils.setField(contentBlockService, "videoUploadLimit", 0);
    assertEquals(0, contentBlockService.getVideoUploadLimit());
    ReflectionTestUtils.setField(contentBlockService, "imageUploadLimit", 50);
    assertEquals(50, contentBlockService.getVideoUploadLimit());
  }

  private void assertRefused(String name, Map<String, Object> settings, String messageCode) {
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> contentBlockService.saveBlock(name, settings, ADMINISTRATOR));
    assertEquals(messageCode, exception.getMessage());
  }

  private String upload(String owner, byte[] content, String mimeType) throws Exception {
    File file = File.createTempFile("block-video", ".bin");
    file.deleteOnExit();
    Files.write(file.toPath(), content);
    String uploadId = String.valueOf(Math.abs(UUID.randomUUID().getMostSignificantBits()));
    UploadResource resource = new UploadResource(uploadId,
                                                 file.getName(),
                                                 mimeType,
                                                 file.getPath(),
                                                 content.length,
                                                 content.length,
                                                 UploadResource.UPLOADED_STATUS);
    resource.setOwner(owner);
    // The test container's upload service is social's mock: the owner's
    // lookup reads the platform's registry, the attachments read the mock's
    uploadService.createUploadResource(resource);
    ((MockUploadService) uploadService).getUploadResources().put(uploadId, resource);
    return uploadId;
  }

  private ObjectAttachmentDetail attachment(String name, String fileId) {
    return attachmentService.getAttachments(ContentBlockService.CONTENT_TYPE, name)
                            .getAttachments()
                            .stream()
                            .filter(attachment -> fileId.equals(attachment.getId()))
                            .findFirst()
                            .orElse(null);
  }

  private static Map<String, Object> video(Map<String, Object> file) {
    Map<String, Object> settings = new HashMap<>();
    settings.put("source", "upload");
    settings.put("video", file);
    return settings;
  }

  private static Map<String, Object> newFile(String uploadId) {
    Map<String, Object> file = new HashMap<>();
    file.put(IMAGE_UPLOAD_ID, uploadId);
    return file;
  }

  private static Map<String, Object> keptFile(String fileId) {
    Map<String, Object> file = new HashMap<>();
    file.put(IMAGE_FILE_ID, fileId);
    return file;
  }

  private static Map<String, Object> tab(String id, Map<String, Object> video) {
    return Map.of("id", id, "media", "video", "video", video);
  }

  @SafeVarargs
  private static Map<String, Object> tabs(Map<String, Object>... tabs) {
    return Map.of("tabs", List.of(tabs));
  }

  private String initBlock(String name) throws Exception {
    return initBlock(name, VideoBlockTypePlugin.TYPE);
  }

  private String initBlock(String name, String type) throws Exception {
    String siteName = "videoBlocks";
    if (layoutService.getPortalConfig("portal", siteName) == null) {
      PortalConfig portal = new PortalConfig();
      portal.setType("portal");
      portal.setName(siteName);
      portal.setLocale("en");
      portal.setLabel("Blocks");
      portal.setDescription("Blocks");
      portal.setAccessPermissions(new String[] { UserACL.EVERYONE });
      layoutService.create(portal);
    }
    PageKey pageKey = new PageKey("portal", siteName, name);
    PageState pageState = new PageState(name, null, false, null, Collections.singletonList(UserACL.EVERYONE), ADMINISTRATORS_GROUP);
    layoutService.save(new PageContext(pageKey, pageState));
    cmsService.saveSettingName(ContentBlockService.CONTENT_TYPE, name, pageKey.format(), 0L, 1L);
    contentBlockService.initBlock(name, type);
    return name;
  }

}
