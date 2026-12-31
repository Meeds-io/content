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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.page.PageContext;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.page.PageState;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.MembershipEntry;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.attachment.model.UploadedAttachmentDetail;
import org.exoplatform.social.core.mock.MockUploadService;
import org.exoplatform.upload.SvgUploadValidator;
import org.exoplatform.upload.UploadResource;
import org.exoplatform.upload.UploadService;

import io.meeds.content.AbstractSpringConfigurationTest;
import io.meeds.content.block.plugin.ImageWallBlockTypePlugin;
import io.meeds.content.block.plugin.TabsBlockTypePlugin;
import io.meeds.content.block.plugin.VideoBlockTypePlugin;
import io.meeds.social.cms.service.CMSService;
import io.meeds.social.util.JsonUtils;

public class ContentBlockCopyServiceTest extends AbstractSpringConfigurationTest { // NOSONAR

  private static final String   USERS_GROUP          = "*:/platform/users";

  private static final String   ADMINISTRATORS_GROUP = "*:/platform/administrators";

  private static final String   WRITER               = "root";

  private static final Identity ADMINISTRATOR        = new Identity(WRITER,
                                                                    Arrays.asList(MembershipEntry.parse(ADMINISTRATORS_GROUP),
                                                                                  MembershipEntry.parse(USERS_GROUP)));

  private static final byte[]   MP4                  =
                                    "\0\0\0\u0018ftypisom\0\0\2\0isomiso2".getBytes(StandardCharsets.ISO_8859_1);

  private static final byte[]   PNG                  = { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13 };

  private static final String   SITE                 = "copiedBlocks";

  @Autowired
  private ContentBlockService     contentBlockService;

  @Autowired
  private ContentBlockCopyService contentBlockCopyService;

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
  }

  @After
  @Override
  public void tearDown() {
    ReflectionTestUtils.setField(contentBlockService, "imageUploadLimit", 10);
    ReflectionTestUtils.setField(contentBlockCopyService, "imagesLimit", 50);
    super.tearDown();
  }

  @Test
  public void testACopyOnThePageOfItsSourceHasItsTextsItsImagesAndItsVideo() throws Exception {
    String source = newSource("portal", SITE, "copySamePage", "copySamePageSource");
    List<String> sourceFileIds = fileIds(source);
    String data = contentBlockCopyService.exportBlock(source, false, ADMINISTRATOR);
    Map<String, Object> content = parse(data);
    assertEquals(source, content.get(ContentBlockCopyService.COPY_OF));
    assertEquals(VideoBlockTypePlugin.TYPE, content.get(ContentBlockCopyService.TYPE));
    // The content names no file of its source, and embeds no video
    assertFalse(data.contains("\"" + IMAGE_FILE_ID + "\""));
    assertEquals(1, ((Map<?, ?>) content.get(ContentBlockCopyService.FILES)).size());
    assertFalse(data.contains(Base64.getEncoder().encodeToString(MP4)));

    String copy = newBlock("portal", SITE, "copySamePage", "copySamePageCopy");
    contentBlockCopyService.importBlock(copy, data, 1L);
    restartTransaction();

    Map<String, Object> settings = contentBlockService.getStoredSettings(copy);
    assertEquals("upload", settings.get("source"));
    assertEquals("4:3", settings.get("format"));
    Map<?, ?> cover = (Map<?, ?>) settings.get("cover");
    Map<?, ?> video = (Map<?, ?>) settings.get("video");
    assertEquals("A cover", cover.get("altText"));
    assertNull(cover.get(IMAGE_UPLOAD_ID));
    assertNull(video.get(IMAGE_UPLOAD_ID));
    // The copy holds files of its own
    List<String> copyFileIds = fileIds(copy);
    assertEquals(2, copyFileIds.size());
    assertTrue(copyFileIds.contains((String) cover.get(IMAGE_FILE_ID)));
    assertTrue(copyFileIds.contains((String) video.get(IMAGE_FILE_ID)));
    assertTrue(Collections.disjoint(copyFileIds, sourceFileIds));
    assertEquals(sourceFileIds, fileIds(source));
    assertEquals("video/mp4",
                 attachmentService.getAttachment(ContentBlockService.CONTENT_TYPE, copy, (String) video.get(IMAGE_FILE_ID))
                                  .getMimetype());
    // What a visitor of the page reads
    assertEquals(cover.get(IMAGE_FILE_ID),
                 ((Map<?, ?>) contentBlockService.getBlockView(copy, "en", null).settings().get("cover")).get(IMAGE_FILE_ID));
  }

  @Test
  public void testASectionClonedInTheDraftOfThePageOfItsSourceHasItsVideo() throws Exception {
    String source = newSource("portal", SITE, "copyDraftPage", "copyDraftSource");
    String copy = "copyDraftCopy";
    cmsService.saveSettingName(ContentBlockService.CONTENT_TYPE, copy, "portal::" + SITE + "::copyDraftPage_draft_root", 0L, 1L);
    contentBlockService.initBlock(copy, VideoBlockTypePlugin.TYPE);
    assertEquals("portal::" + SITE + "::copyDraftPage", contentBlockService.getPageReference(copy));
    assertTrue(contentBlockCopyService.isCopySource(copy, source));
    // The draft of another page is another page
    String other = "copyDraftOther";
    cmsService.saveSettingName(ContentBlockService.CONTENT_TYPE, other, "portal::" + SITE + "::copyOtherDraft_draft_root", 0L, 1L);
    contentBlockService.initBlock(other, VideoBlockTypePlugin.TYPE);
    assertFalse(contentBlockCopyService.isCopySource(other, source));
  }

  @Test
  public void testACopyFirstRenderedByAVisitorWhoIsNotSignedInHasItsFiles() throws Exception {
    String source = newSource("portal", SITE, "copyAnonymousPage", "copyAnonymousSource");
    String copy = newBlock("portal", SITE, "copyAnonymousPage", "copyAnonymousCopy");

    contentBlockCopyService.importBlock(copy, contentBlockCopyService.exportBlock(source, false, ADMINISTRATOR), 0L);
    restartTransaction();

    assertEquals("4:3", contentBlockService.getStoredSettings(copy).get("format"));
    assertEquals(2, fileIds(copy).size());
  }

  @Test
  public void testABlockIsGivenToTheCopyOfWhoMayReadItOnly() throws Exception {
    String restricted = "copyRestrictedSource";
    PageKey pageKey = new PageKey("portal", SITE, "copyRestrictedPage");
    layoutService.save(new PageContext(pageKey,
                                       new PageState("restricted",
                                                     null,
                                                     false,
                                                     null,
                                                     Collections.singletonList(ADMINISTRATORS_GROUP),
                                                     ADMINISTRATORS_GROUP)));
    newSource("portal", SITE, "copyRestrictedPage", restricted);
    Identity member = new Identity("copyMember", Arrays.asList(MembershipEntry.parse(USERS_GROUP)));

    assertNotNull(contentBlockCopyService.exportBlock(restricted, false, ADMINISTRATOR));
    // Whoever names the block in a window of a page of their own
    assertNull(contentBlockCopyService.exportBlock(restricted, false, member));
    assertNull(contentBlockCopyService.exportBlock(restricted, true, member));
    assertNull(contentBlockCopyService.exportBlock(restricted, false, null));

    // A block of a page everyone reads, and a block of a template site whoever makes a site from it
    String open = newSource("portal", SITE, "copyOpenPage", "copyOpenSource");
    assertNotNull(contentBlockCopyService.exportBlock(open, false, member));
    assertNotNull(contentBlockCopyService.exportBlock(open, false, null));
    PageKey templatePageKey = new PageKey("portal_template", "copiedBlocksRestrictedTemplate", "home");
    String template = newSource("portal_template", "copiedBlocksRestrictedTemplate", "home", "copyRestrictedTemplateSource");
    layoutService.save(new PageContext(templatePageKey,
                                       new PageState("restricted",
                                                     null,
                                                     false,
                                                     null,
                                                     Collections.singletonList(ADMINISTRATORS_GROUP),
                                                     ADMINISTRATORS_GROUP)));
    restartTransaction();
    assertFalse(contentBlockService.hasAccessPermission(template, member));
    assertNotNull(contentBlockCopyService.exportBlock(template, false, member));

    // A block of the layout of the template itself, such as its top bar, that no page holds; not one of a live site
    contentBlockService.initBlock("copyTemplateLayoutSource", "button", new SiteKey("portal_template", "copiedBlocksRestrictedTemplate"));
    contentBlockService.initBlock("copyLiveLayoutSource", "button", new SiteKey("portal", "copyUnknownSite"));
    restartTransaction();
    assertFalse(contentBlockService.hasAccessPermission("copyTemplateLayoutSource", member));
    assertNotNull(contentBlockCopyService.exportBlock("copyTemplateLayoutSource", false, member));
    assertNull(contentBlockCopyService.exportBlock("copyLiveLayoutSource", false, member));
  }

  @Test
  public void testACopyEmbedsImagesUpToTheSizeACopyMayHold() throws Exception {
    String source = newBlock("portal", SITE, "copyBoundPage", "copyBoundSource");
    byte[] large = new byte[1024 * 1024 + 512 * 1024];
    System.arraycopy(PNG, 0, large, 0, PNG.length);
    Map<String, Object> sourceSettings = new HashMap<>();
    sourceSettings.put("source", "url");
    sourceSettings.put("url", "https://example.org/video.mp4");
    sourceSettings.put("format", "4:3");
    sourceSettings.put("cover", new HashMap<>(Map.of(IMAGE_UPLOAD_ID, upload(large, "image/png"))));
    contentBlockService.saveBlock(source, sourceSettings, ADMINISTRATOR);
    restartTransaction();
    assertEquals(1, ((Map<?, ?>) parse(contentBlockCopyService.exportBlock(source, false, ADMINISTRATOR)).get(ContentBlockCopyService.FILES)).size());

    ReflectionTestUtils.setField(contentBlockCopyService, "imagesLimit", 1);
    String data = contentBlockCopyService.exportBlock(source, false, ADMINISTRATOR);
    assertTrue(((Map<?, ?>) parse(data).get(ContentBlockCopyService.FILES)).isEmpty());

    // An image larger than a block accepts today is left out as well
    ReflectionTestUtils.setField(contentBlockCopyService, "imagesLimit", 50);
    ReflectionTestUtils.setField(contentBlockService, "imageUploadLimit", 1);
    assertTrue(((Map<?, ?>) parse(contentBlockCopyService.exportBlock(source, false, ADMINISTRATOR)).get(ContentBlockCopyService.FILES)).isEmpty());
    ReflectionTestUtils.setField(contentBlockService, "imageUploadLimit", 10);

    // The copy keeps its texts
    String copy = newBlock("portal", SITE, "copyBoundPage", "copyBoundCopy");
    contentBlockCopyService.importBlock(copy, data, 1L);
    restartTransaction();
    Map<String, Object> settings = contentBlockService.getStoredSettings(copy);
    assertEquals("https://example.org/video.mp4", settings.get("url"));
    assertEquals("4:3", settings.get("format"));
    assertTrue(fileIds(copy).isEmpty());

    // And is given its content once, files or not
    Map<String, Object> content = parse(data);
    settings(content).put("format", "1:1");
    contentBlockCopyService.importBlock(copy, JsonUtils.toJsonString(content), 1L);
    restartTransaction();
    assertEquals("4:3", contentBlockService.getStoredSettings(copy).get("format"));
  }

  @Test
  public void testTheImagesOfACopyAreBoundedInAllAndTheOnesBeyondLeftOut() throws Exception {
    String source = newBlock("portal", SITE, "copyWallPage", "copyWallSource", ImageWallBlockTypePlugin.TYPE);
    byte[] large = new byte[600 * 1024];
    System.arraycopy(PNG, 0, large, 0, PNG.length);
    List<Map<String, Object>> images = new ArrayList<>();
    for (byte[] bytes : List.of(large, large, PNG)) {
      Map<String, Object> image = new HashMap<>();
      image.put("image", new HashMap<>(Map.of(IMAGE_UPLOAD_ID, upload(bytes, "image/png"))));
      image.put("title", new HashMap<>(Map.of("en", "Image " + images.size())));
      images.add(image);
    }
    Map<String, Object> wall = new HashMap<>();
    wall.put("images", images);
    contentBlockService.saveBlock(source, wall, ADMINISTRATOR);
    restartTransaction();
    assertEquals(3, fileIds(source).size());

    // Each image fits what a copy may hold, the first two together do not
    ReflectionTestUtils.setField(contentBlockCopyService, "imagesLimit", 1);
    List<?> stored = (List<?>) contentBlockService.getStoredSettings(source).get("images");
    FileService fileService = (FileService) ReflectionTestUtils.getField(contentBlockCopyService, "fileService");
    FileService readFiles = Mockito.spy(fileService);
    ReflectionTestUtils.setField(contentBlockCopyService, "fileService", readFiles);
    String data;
    try {
      data = contentBlockCopyService.exportBlock(source, false, ADMINISTRATOR);
      // The image left out is not loaded: its size is read first
      Mockito.verify(readFiles).getFile(fileId(stored, 0));
      Mockito.verify(readFiles, Mockito.never()).getFile(fileId(stored, 1));
      Mockito.verify(readFiles).getFile(fileId(stored, 2));
    } finally {
      ReflectionTestUtils.setField(contentBlockCopyService, "fileService", fileService);
    }
    Map<String, Object> content = parse(data);
    Map<String, Map<String, Object>> files = files(content);
    assertEquals(2, files.size());
    assertEquals(Base64.getEncoder().encodeToString(large), files.get("image-0").get(ContentBlockCopyService.FILE_DATA));
    assertEquals(Base64.getEncoder().encodeToString(PNG), files.get("image-1").get(ContentBlockCopyService.FILE_DATA));

    String copy = newBlock("portal", SITE, "copyWallPage", "copyWallCopy", ImageWallBlockTypePlugin.TYPE);
    contentBlockCopyService.importBlock(copy, data, 1L);
    restartTransaction();
    List<?> copied = (List<?>) contentBlockService.getStoredSettings(copy).get("images");
    assertEquals(3, copied.size());
    assertEquals(2, fileIds(copy).size());
    assertNotNull(((Map<?, ?>) ((Map<?, ?>) copied.get(0)).get("image")).get(IMAGE_FILE_ID));
    assertNull(((Map<?, ?>) copied.get(1)).get("image"));
    assertNotNull(((Map<?, ?>) ((Map<?, ?>) copied.get(2)).get("image")).get(IMAGE_FILE_ID));
  }

  @Test
  public void testACopyThatCannotBeWrittenKeepsNoFile() throws Exception {
    String copy = newBlock("portal", SITE, "copyFailedPage", "copyFailedCopy");
    Map<String, Object> settings = new HashMap<>();
    settings.put("source", "upload");
    settings.put("cover", new HashMap<>(Map.of(IMAGE_UPLOAD_ID, "image-0")));
    settings.put("video", new HashMap<>(Map.of(IMAGE_UPLOAD_ID, "video-0")));
    Map<String, UploadResource> files = new HashMap<>();
    files.put("image-0", ((MockUploadService) uploadService).getUploadResources().get(upload(PNG, "image/png")));
    UploadResource missing = new UploadResource("video-0", "video.mp4");
    missing.setMimeType("video/mp4");
    missing.setStatus(UploadResource.UPLOADED_STATUS);
    missing.setStoreLocation("/nowhere/video.mp4");
    files.put("video-0", missing);

    try {
      contentBlockService.writeCopiedBlock(copy, settings, files, 1L);
      org.junit.Assert.fail("The block is written");
    } catch (RuntimeException _) {
      // Expected
    }
    restartTransaction();
    assertTrue(contentBlockService.getStoredSettings(copy).isEmpty());
    assertTrue(fileIds(copy).isEmpty());
  }

  @Test
  public void testACopyWhoseBlockIsRemovedMeanwhileKeepsNoFile() throws Exception {
    String copy = newBlock("portal", SITE, "copyRemovedPage", "copyRemovedCopy");
    Map<String, Object> settings = new HashMap<>();
    settings.put("cover", new HashMap<>(Map.of(IMAGE_UPLOAD_ID, "image-0")));
    Map<String, UploadResource> files = new HashMap<>();
    files.put("image-0", ((MockUploadService) uploadService).getUploadResources().get(upload(PNG, "image/png")));
    // The writer finds no row to write: no exception tells that the copy was not written
    ContentBlockWriter writer = (ContentBlockWriter) ReflectionTestUtils.getField(contentBlockService, "contentBlockWriter");
    ContentBlockWriter noRow = Mockito.mock(ContentBlockWriter.class);
    ReflectionTestUtils.setField(contentBlockService, "contentBlockWriter", noRow);
    try {
      contentBlockService.writeCopiedBlock(copy, settings, files, 1L);
    } finally {
      ReflectionTestUtils.setField(contentBlockService, "contentBlockWriter", writer);
    }
    Mockito.verify(noRow).write(Mockito.eq(copy), Mockito.anyString());
    restartTransaction();
    assertTrue(fileIds(copy).isEmpty());
  }

  @Test
  public void testABlockThatHoldsAFileIsNotGivenAContent() throws Exception {
    String source = newSource("portal", SITE, "copyHeldPage", "copyHeldSource");
    String copy = newBlock("portal", SITE, "copyHeldPage", "copyHeldCopy");
    UploadResource held = ((MockUploadService) uploadService).getUploadResources().get(upload(PNG, "image/png"));
    attachmentService.saveAttachment(new UploadedAttachmentDetail(held), ContentBlockService.CONTENT_TYPE, copy, null, 1L);
    restartTransaction();
    List<String> heldFileIds = fileIds(copy);
    assertEquals(1, heldFileIds.size());

    contentBlockCopyService.importBlock(copy, contentBlockCopyService.exportBlock(source, false, ADMINISTRATOR), 1L);
    restartTransaction();

    assertTrue(contentBlockService.getStoredSettings(copy).isEmpty());
    assertEquals(heldFileIds, fileIds(copy));
  }

  @Test
  public void testACopyIsGivenItsContentOnce() throws Exception {
    String source = newSource("portal", SITE, "copyOncePage", "copyOnceSource");
    String data = contentBlockCopyService.exportBlock(source, false, ADMINISTRATOR);
    String copy = newBlock("portal", SITE, "copyOncePage", "copyOnceCopy");
    contentBlockCopyService.importBlock(copy, data, 1L);
    restartTransaction();
    List<String> copyFileIds = fileIds(copy);
    assertEquals(2, copyFileIds.size());

    Map<String, Object> content = parse(data);
    settings(content).put("format", "1:1");
    contentBlockCopyService.importBlock(copy, JsonUtils.toJsonString(content), 1L);
    restartTransaction();

    assertEquals("4:3", contentBlockService.getStoredSettings(copy).get("format"));
    assertEquals(copyFileIds, fileIds(copy));
  }

  @Test
  public void testAnImageOneByteOverTheLimitIsRefusedAsItsUploadIs() throws Exception {
    String source = newSource("portal", SITE, "copyRefusedPage", "copyLimitSource");
    ReflectionTestUtils.setField(contentBlockService, "imageUploadLimit", 1);
    Map<String, Object> content = parse(contentBlockCopyService.exportBlock(source, false, ADMINISTRATOR));
    byte[] large = new byte[1024 * 1024 + 1];
    System.arraycopy(PNG, 0, large, 0, PNG.length);
    files(content).put("image-0", file(large, "image/png"));
    assertLeftEmpty("copyLimitOver", JsonUtils.toJsonString(content));

    byte[] largest = new byte[1024 * 1024];
    System.arraycopy(PNG, 0, largest, 0, PNG.length);
    files(content).put("image-0", file(largest, "image/png"));
    String copy = newBlock("portal", SITE, "copyRefusedPage", "copyLimitAt");
    contentBlockCopyService.importBlock(copy, JsonUtils.toJsonString(content), 1L);
    restartTransaction();
    assertEquals(2, fileIds(copy).size());
  }

  @Test
  public void testACopyOnAnotherPageHasNoVideoOfItsSource() throws Exception {
    String source = newSource("portal", SITE, "copySourcePage", "copyOtherPageSource");
    List<String> sourceFileIds = fileIds(source);
    String copy = newBlock("portal", SITE, "copyOtherPage", "copyOtherPageCopy");
    assertFalse(contentBlockCopyService.isCopySource(copy, source));
    // Whoever renders the copy first, a reader of the source's page included
    assertTrue(contentBlockService.hasAccessPermission(source, ADMINISTRATOR));

    contentBlockCopyService.importBlock(copy, contentBlockCopyService.exportBlock(source, false, ADMINISTRATOR), 1L);
    restartTransaction();

    Map<String, Object> settings = contentBlockService.getStoredSettings(copy);
    assertNull(settings.get("video"));
    assertEquals("4:3", settings.get("format"));
    assertNotNull(((Map<?, ?>) settings.get("cover")).get(IMAGE_FILE_ID));
    assertEquals(1, fileIds(copy).size());
    assertTrue(Collections.disjoint(fileIds(copy), sourceFileIds));
    assertEquals(sourceFileIds, fileIds(source));
  }

  @Test
  public void testACopyOfTabsHasTheVideoOfEachTabOnThePageOfItsSourceOnly() throws Exception {
    String source = newBlock("portal", SITE, "copyTabsPage", "copyTabsSource", TabsBlockTypePlugin.TYPE);
    byte[] otherMp4 = (new String(MP4, StandardCharsets.ISO_8859_1) + "other").getBytes(StandardCharsets.ISO_8859_1);
    contentBlockService.saveBlock(source,
                                  Map.of("tabs", List.of(videoTab("tab-1", MP4), videoTab("tab-2", otherMp4))),
                                  ADMINISTRATOR);
    restartTransaction();
    String data = contentBlockCopyService.exportBlock(source, false, ADMINISTRATOR);

    String copy = newBlock("portal", SITE, "copyTabsPage", "copyTabsCopy", TabsBlockTypePlugin.TYPE);
    contentBlockCopyService.importBlock(copy, data, 1L);
    restartTransaction();
    assertEquals(2, fileIds(copy).size());
    assertTrue(Collections.disjoint(fileIds(copy), fileIds(source)));
    // Each tab has its own video
    assertEquals(MP4.length, tabVideoSize(copy, 0));
    assertEquals(otherMp4.length, tabVideoSize(copy, 1));

    String otherPageCopy = newBlock("portal", SITE, "copyTabsOtherPage", "copyTabsOtherCopy", TabsBlockTypePlugin.TYPE);
    contentBlockCopyService.importBlock(otherPageCopy, data, 1L);
    restartTransaction();
    assertEquals(List.of(), fileIds(otherPageCopy));
    Map<?, ?> tab = (Map<?, ?>) ((List<?>) contentBlockService.getStoredSettings(otherPageCopy).get("tabs")).get(0);
    assertEquals(Map.of("en", "tab-1"), tab.get("name"));
    assertNull(((Map<?, ?>) tab.get("video")).get("video"));
  }

  @Test
  public void testACopyOfABlockOfATemplateSiteHasItsVideo() throws Exception {
    String source = newSource("portal_template", "copiedBlocksTemplate", "home", "copyTemplateSource");
    String copy = newBlock("portal", SITE, "copyFromTemplate", "copyTemplateCopy");
    assertTrue(contentBlockCopyService.isCopySource(copy, source));

    contentBlockCopyService.importBlock(copy, contentBlockCopyService.exportBlock(source, false, ADMINISTRATOR), 1L);
    restartTransaction();

    Map<?, ?> video = (Map<?, ?>) contentBlockService.getStoredSettings(copy).get("video");
    assertNotNull(video.get(IMAGE_FILE_ID));
    assertEquals(2, fileIds(copy).size());
    assertTrue(Collections.disjoint(fileIds(copy), fileIds(source)));
    // A space made from a space template copies the blocks of the template's site
    String spaceSource = newBlock("group_template", "copiedBlocksSpaceTemplate", "home", "copyGroupTemplateSource");
    assertTrue(contentBlockCopyService.isCopySource(copy, spaceSource));
    // A block is never the source of itself, nor a block bound to no page
    assertFalse(contentBlockCopyService.isCopySource(source, source));
    assertFalse(contentBlockCopyService.isCopySource(copy, "copyUnknownBlock"));
  }

  @Test
  public void testAnExportNamesNoBlockAndHoldsNoVideo() throws Exception {
    String source = newSource("portal", SITE, "copyExportPage", "copyExportSource");
    String data = contentBlockCopyService.exportBlock(source, true, ADMINISTRATOR);
    Map<String, Object> content = parse(data);
    assertNull(content.get(ContentBlockCopyService.COPY_OF));
    assertNull(content.get(ContentBlockCopyService.VIDEOS));
    assertFalse(data.contains(source));
    assertEquals(1, ((Map<?, ?>) content.get(ContentBlockCopyService.FILES)).size());

    // Imported on the page of its source, it still has no video
    String copy = newBlock("portal", SITE, "copyExportPage", "copyExportCopy");
    contentBlockCopyService.importBlock(copy, data, 1L);
    restartTransaction();
    assertNull(contentBlockService.getStoredSettings(copy).get("video"));
    assertEquals(1, fileIds(copy).size());

    // The content of a window never rendered since its copy is exported without its source either
    Map<String, Object> exported = parse(contentBlockCopyService.toExported(contentBlockCopyService.exportBlock(source, false, ADMINISTRATOR)));
    assertNull(exported.get(ContentBlockCopyService.COPY_OF));
    assertNull(exported.get(ContentBlockCopyService.VIDEOS));
    assertEquals("not a content", contentBlockCopyService.toExported("not a content"));
    assertNull(contentBlockCopyService.exportBlock("copyUnknownBlock", false, ADMINISTRATOR));
  }

  @Test
  public void testAVideoNamedByHandIsTakenFromTheNamedBlockOnly() throws Exception {
    String source = newSource("portal", SITE, "copyHandPage", "copyHandSource");
    String other = newSource("portal", SITE, "copyHandPage", "copyHandOther");
    String otherVideoFileId = (String) ((Map<?, ?>) contentBlockService.getStoredSettings(other).get("video")).get(IMAGE_FILE_ID);
    Map<String, Object> content = parse(contentBlockCopyService.exportBlock(source, false, ADMINISTRATOR));
    // The file of another block than the one named, on the same page
    content.put(ContentBlockCopyService.VIDEOS, Map.of("video-0", otherVideoFileId));

    String copy = newBlock("portal", SITE, "copyHandPage", "copyHandCopy");
    contentBlockCopyService.importBlock(copy, JsonUtils.toJsonString(content), 1L);
    restartTransaction();
    assertNull(contentBlockService.getStoredSettings(copy).get("video"));
    assertEquals(1, fileIds(copy).size());

    // The cover of the source named as its video
    String coverFileId = (String) ((Map<?, ?>) contentBlockService.getStoredSettings(source).get("cover")).get(IMAGE_FILE_ID);
    content.put(ContentBlockCopyService.VIDEOS, Map.of("video-0", coverFileId));
    String second = newBlock("portal", SITE, "copyHandPage", "copyHandSecond");
    contentBlockCopyService.importBlock(second, JsonUtils.toJsonString(content), 1L);
    restartTransaction();
    assertNull(contentBlockService.getStoredSettings(second).get("video"));
  }

  @Test
  public void testAContentTheBlockWouldRefuseLeavesItEmpty() throws Exception {
    String source = newSource("portal", SITE, "copyRefusedPage", "copyRefusedSource");
    String data = contentBlockCopyService.exportBlock(source, false, ADMINISTRATOR);

    // An address its drawer refuses
    Map<String, Object> content = parse(data);
    settings(content).put("url", "javascript:alert(1)");
    assertLeftEmpty("copyRefusedLink", JsonUtils.toJsonString(content));

    // A key its type does not have
    content = parse(data);
    settings(content).put("autoplay", true);
    assertLeftEmpty("copyRefusedKey", JsonUtils.toJsonString(content));

    // An image that is not one
    content = parse(data);
    files(content).put("image-0", file("<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8), "image/png"));
    assertLeftEmpty("copyRefusedImage", JsonUtils.toJsonString(content));

    // An image of another type than the one it declares
    content = parse(data);
    files(content).put("image-0", file(PNG, "image/jpeg"));
    assertLeftEmpty("copyRefusedType", JsonUtils.toJsonString(content));

    // An image that is not Base64
    content = parse(data);
    files(content).put("image-0", new HashMap<>(Map.of("data", "###", "mimeType", "image/png")));
    assertLeftEmpty("copyRefusedEncoding", JsonUtils.toJsonString(content));

    // An image the content does not hold, and an image named by a file of the source
    content = parse(data);
    files(content).clear();
    assertLeftEmpty("copyRefusedMissing", JsonUtils.toJsonString(content));
    content = parse(data);
    String coverFileId = (String) ((Map<?, ?>) contentBlockService.getStoredSettings(source).get("cover")).get(IMAGE_FILE_ID);
    settings(content).put("cover", new HashMap<>(Map.of(IMAGE_FILE_ID, coverFileId)));
    assertLeftEmpty("copyRefusedKept", JsonUtils.toJsonString(content));

    // An image larger than an upload may be
    ReflectionTestUtils.setField(contentBlockService, "imageUploadLimit", 1);
    content = parse(data);
    byte[] large = new byte[1024 * 1024 + 16];
    System.arraycopy(PNG, 0, large, 0, PNG.length);
    files(content).put("image-0", file(large, "image/png"));
    assertLeftEmpty("copyRefusedSize", JsonUtils.toJsonString(content));
    ReflectionTestUtils.setField(contentBlockService, "imageUploadLimit", 10);

    // The content of a block of another type, and what is no content
    content = parse(data);
    content.put(ContentBlockCopyService.TYPE, "button");
    assertLeftEmpty("copyRefusedOtherType", JsonUtils.toJsonString(content));
    assertLeftEmpty("copyRefusedText", "not a content");
    assertLeftEmpty("copyRefusedList", "[]");

    // Each refusal left the source as it was
    assertEquals(2, fileIds(source).size());
  }

  @Test
  public void testAnImageAnUploadValidatorRefusesLeavesTheBlockEmpty() throws Exception {
    // The platform's validator of SVG files, which the test container does not declare
    ReflectionTestUtils.setField(uploadService, "uploadFileValidators", new ArrayList<>(List.of(new SvgUploadValidator(1024L * 1024L))));
    try {
      String source = newSource("portal", SITE, "copyValidatorPage", "copyValidatorSource");
      String data = contentBlockCopyService.exportBlock(source, false, ADMINISTRATOR);

      Map<String, Object> content = parse(data);
      String svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"><rect width=\"10\" height=\"10\"/></svg>";
      files(content).put("image-0", file(svg.getBytes(StandardCharsets.UTF_8), "image/svg+xml"));
      files(content).get("image-0").put(ContentBlockCopyService.FILE_NAME, "cover.svg");
      String copy = newBlock("portal", SITE, "copyValidatorPage", "copyValidatorDrawing");
      contentBlockCopyService.importBlock(copy, JsonUtils.toJsonString(content), 1L);
      restartTransaction();
      assertEquals(2, fileIds(copy).size());

      content = parse(data);
      svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>";
      files(content).put("image-0", file(svg.getBytes(StandardCharsets.UTF_8), "image/svg+xml"));
      files(content).get("image-0").put(ContentBlockCopyService.FILE_NAME, "cover.svg");
      assertLeftEmpty("copyValidatorScript", JsonUtils.toJsonString(content));
    } finally {
      ReflectionTestUtils.setField(uploadService, "uploadFileValidators", null);
    }
  }

  @Test
  public void testACopiedBlockIsWrittenWithItsOwnFilesOnly() throws Exception {
    String source = newSource("portal", SITE, "copyWritePage", "copyWriteSource");
    String coverFileId = (String) ((Map<?, ?>) contentBlockService.getStoredSettings(source).get("cover")).get(IMAGE_FILE_ID);
    String copy = newBlock("portal", SITE, "copyWritePage", "copyWriteCopy");

    // A file of another block, named as a kept file
    Map<String, Object> settings = new HashMap<>();
    settings.put("cover", new HashMap<>(Map.of(IMAGE_FILE_ID, coverFileId)));
    assertWriteRefused(copy, settings);
    // A file the copy was not given
    settings.put("cover", new HashMap<>(Map.of(IMAGE_UPLOAD_ID, "image-0")));
    assertWriteRefused(copy, settings);
    assertWriteRefused("copyUnknownBlock", new HashMap<>());

    restartTransaction();
    assertTrue(contentBlockService.getStoredSettings(copy).isEmpty());
    assertTrue(fileIds(copy).isEmpty());
  }

  private void assertWriteRefused(String name, Map<String, Object> settings) {
    try {
      contentBlockService.writeCopiedBlock(name, settings, Map.of(), 1L);
      org.junit.Assert.fail("The block " + name + " is written");
    } catch (IllegalArgumentException | org.exoplatform.commons.exception.ObjectNotFoundException _) {
      // Expected
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  private long fileId(List<?> images, int index) {
    return Long.parseLong((String) ((Map<?, ?>) ((Map<?, ?>) images.get(index)).get("image")).get(IMAGE_FILE_ID));
  }

  private void assertLeftEmpty(String name, String data) throws Exception {
    String copy = newBlock("portal", SITE, "copyRefusedPage", name);
    contentBlockCopyService.importBlock(copy, data, 1L);
    restartTransaction();
    assertTrue(name, contentBlockService.getStoredSettings(copy).isEmpty());
    assertTrue(name, fileIds(copy).isEmpty());
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> parse(String data) {
    return JsonUtils.fromJsonString(data, LinkedHashMap.class);
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> settings(Map<String, Object> content) {
    return (Map<String, Object>) content.get(ContentBlockCopyService.SETTINGS);
  }

  @SuppressWarnings("unchecked")
  private Map<String, Map<String, Object>> files(Map<String, Object> content) {
    return (Map<String, Map<String, Object>>) content.get(ContentBlockCopyService.FILES);
  }

  private Map<String, Object> file(byte[] bytes, String mimeType) {
    Map<String, Object> file = new HashMap<>();
    file.put(ContentBlockCopyService.FILE_DATA, Base64.getEncoder().encodeToString(bytes));
    file.put(ContentBlockCopyService.FILE_TYPE, mimeType);
    file.put(ContentBlockCopyService.FILE_NAME, "cover");
    return file;
  }

  private List<String> fileIds(String name) {
    return attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name);
  }

  /** A Video with an uploaded video, a cover and a format, bound to a page */
  private String newSource(String siteType, String siteName, String pageName, String name) throws Exception {
    newBlock(siteType, siteName, pageName, name);
    Map<String, Object> settings = new HashMap<>();
    settings.put("source", "upload");
    settings.put("format", "4:3");
    settings.put("video", new HashMap<>(Map.of(IMAGE_UPLOAD_ID, upload(MP4, "video/mp4"))));
    Map<String, Object> cover = new HashMap<>(Map.of(IMAGE_UPLOAD_ID, upload(PNG, "image/png")));
    cover.put("altText", "A cover");
    settings.put("cover", cover);
    contentBlockService.saveBlock(name, settings, ADMINISTRATOR);
    restartTransaction();
    assertEquals(2, fileIds(name).size());
    return name;
  }

  private Map<String, Object> videoTab(String id, byte[] video) throws Exception {
    return Map.of("id",
                  id,
                  "name",
                  Map.of("en", id),
                  "media",
                  "video",
                  "video",
                  Map.of("source", "upload", "video", Map.of(IMAGE_UPLOAD_ID, upload(video, "video/mp4"))));
  }

  private long tabVideoSize(String name, int index) throws Exception {
    Map<?, ?> tab = (Map<?, ?>) ((List<?>) contentBlockService.getStoredSettings(name).get("tabs")).get(index);
    String fileId = (String) ((Map<?, ?>) ((Map<?, ?>) tab.get("video")).get("video")).get(IMAGE_FILE_ID);
    return attachmentService.getAttachment(ContentBlockService.CONTENT_TYPE, name, fileId).getSize();
  }

  private String newBlock(String siteType, String siteName, String pageName, String name) throws Exception {
    return newBlock(siteType, siteName, pageName, name, VideoBlockTypePlugin.TYPE);
  }

  private String newBlock(String siteType, String siteName, String pageName, String name, String type) throws Exception {
    if (layoutService.getPortalConfig(siteType, siteName) == null) {
      PortalConfig portal = new PortalConfig();
      portal.setType(siteType);
      portal.setName(siteName);
      portal.setLocale("en");
      portal.setLabel("Blocks");
      portal.setDescription("Blocks");
      portal.setAccessPermissions(new String[] { UserACL.EVERYONE });
      layoutService.create(portal);
    }
    PageKey pageKey = new PageKey(siteType, siteName, pageName);
    if (layoutService.getPageContext(pageKey) == null) {
      PageState pageState = new PageState(pageName, null, false, null, Collections.singletonList(UserACL.EVERYONE), ADMINISTRATORS_GROUP);
      layoutService.save(new PageContext(pageKey, pageState));
    }
    cmsService.saveSettingName(ContentBlockService.CONTENT_TYPE, name, pageKey.format(), 0L, 1L);
    contentBlockService.initBlock(name, type);
    assertNotEquals(null, contentBlockService.getPageReference(name));
    return name;
  }

  private String upload(byte[] content, String mimeType) throws Exception {
    File file = File.createTempFile("block-copy", ".bin");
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
    resource.setOwner(WRITER);
    uploadService.createUploadResource(resource);
    ((MockUploadService) uploadService).getUploadResources().put(uploadId, resource);
    return uploadId;
  }

}
