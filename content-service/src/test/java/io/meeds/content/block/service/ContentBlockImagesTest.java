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

import static io.meeds.content.block.util.ContentBlockSettingsUtils.IMAGE_ALT_TEXT;
import static io.meeds.content.block.util.ContentBlockSettingsUtils.IMAGE_FILE_ID;
import static io.meeds.content.block.util.ContentBlockSettingsUtils.IMAGE_UPLOAD_ID;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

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
import org.exoplatform.social.attachment.model.ImageFrame;
import org.exoplatform.social.attachment.model.ObjectAttachmentDetail;
import org.exoplatform.social.attachment.model.UploadedAttachmentDetail;
import org.exoplatform.social.core.mock.MockUploadService;
import org.exoplatform.upload.UploadResource;
import org.exoplatform.upload.UploadService;

import io.meeds.content.AbstractSpringConfigurationTest;
import io.meeds.content.block.exception.ContentBlockSaveInProgressException;
import io.meeds.content.block.model.ContentBlockView;
import io.meeds.content.block.plugin.CardsGridBlockTypePlugin;
import io.meeds.content.block.plugin.ContentBlockAttachmentPlugin;
import io.meeds.content.block.util.ContentBlockSettingsUtils;
import io.meeds.social.cms.service.CMSService;

/**
 * The images of a block, saved through the platform's attachments and
 * uploads, not mocks: what the block keeps, removes and refuses
 */
public class ContentBlockImagesTest extends AbstractSpringConfigurationTest { // NOSONAR

  private static final String   USERS_GROUP          = "*:/platform/users";

  private static final String   ADMINISTRATORS_GROUP = "*:/platform/administrators";

  private static final String   WRITER               = "root";

  private static final Identity ADMINISTRATOR        = new Identity(WRITER,
                                                                    Arrays.asList(MembershipEntry.parse(ADMINISTRATORS_GROUP),
                                                                                  MembershipEntry.parse(USERS_GROUP)));

  private static final byte[]   PNG                  = { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13 };

  @Autowired
  private ContentBlockService    contentBlockService;

  @Autowired
  private ContentBlockImageWriter contentBlockImageWriter;

  @Autowired
  private CMSService             cmsService;

  @Autowired
  private AttachmentService      attachmentService;

  @Autowired
  private UploadService          uploadService;

  @Autowired
  private ContentBlockAttachmentPlugin contentBlockAttachmentPlugin;

  private LayoutService          layoutService;

  @Before
  @Override
  public void setUp() {
    super.setUp();
    layoutService = getContainer().getComponentInstanceOfType(LayoutService.class);
    // A removed image is removed by the save that stops naming it
    ReflectionTestUtils.setField(contentBlockImageWriter, "unusedDelay", 0L);
  }

  @After
  @Override
  public void tearDown() {
    ReflectionTestUtils.setField(contentBlockImageWriter, "unusedDelay", 600L);
    super.tearDown();
  }

  @Test
  public void testNewImageIsStoredAsAnAttachmentAndNamedByItsFileId() throws Exception {
    String name = initBlock("imagesNewBlock", "portal", true);
    ContentBlockView view = contentBlockService.saveBlock(name,
                                                          cards(card(newImage(upload(WRITER, PNG, "image/png"), "A tree"))),
                                                          ADMINISTRATOR);

    Map<?, ?> image = image(view.settings(), 0);
    String fileId = (String) image.get(IMAGE_FILE_ID);
    assertNotNull(fileId);
    assertNull(image.get(IMAGE_UPLOAD_ID));
    assertEquals(List.of(fileId), attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name));
    assertEquals("A tree", attachment(name, fileId).getAltText());
    assertEquals(fileId, image(contentBlockService.getBlockForEdit(name, ADMINISTRATOR).settings(), 0).get(IMAGE_FILE_ID));
  }

  @Test
  public void testKeptImageKeepsItsFileAndTakesItsNewAlternativeText() throws Exception {
    String name = initBlock("imagesKeptBlock", "portal", true);
    String fileId = saveOneImage(name);

    ContentBlockView view = contentBlockService.saveBlock(name,
                                                          cards(card(keptImage(fileId, "A pine")),
                                                                card(newImage(upload(WRITER, PNG, "image/png"), null))),
                                                          ADMINISTRATOR);

    assertEquals(fileId, image(view.settings(), 0).get(IMAGE_FILE_ID));
    String secondFileId = (String) image(view.settings(), 1).get(IMAGE_FILE_ID);
    assertNotNull(secondFileId);
    assertFalse(fileId.equals(secondFileId));
    assertEquals(2, attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name).size());
    assertEquals("A pine", attachment(name, fileId).getAltText());
  }

  @Test
  public void testKeptImageKeepsItsOrientationAndFrameWhenItsAlternativeTextChanges() throws Exception {
    String name = initBlock("imagesKeptFrameBlock", "portal", true);
    String fileId = saveOneImage(name);
    ImageFrame frame = new ImageFrame("dark", "#E3E8F5FF", "#6684C4", "bottom-right", 26, 28, 28, 0, 28);
    attachmentService.saveAttachment(new UploadedAttachmentDetail(fileId, null, "A tree", "phone", null, null, "vertical", frame),
                                     ContentBlockService.CONTENT_TYPE,
                                     name,
                                     null,
                                     1L);
    restartTransaction();

    contentBlockService.saveBlock(name, cards(card(keptImage(fileId, "A pine"))), ADMINISTRATOR);
    restartTransaction();

    ObjectAttachmentDetail stored = attachment(name, fileId);
    assertEquals("A pine", stored.getAltText());
    assertEquals("vertical", stored.getOrientation());
    assertEquals(frame, stored.getFrame());
  }

  @Test
  public void testUploadedBadgeOfACardIsStoredBesideItsImage() throws Exception {
    String name = initBlock("imagesBadgeBlock", "portal", true);
    Map<String, Object> card = new HashMap<>(card(newImage(upload(WRITER, PNG, "image/png"), "A tree")));
    card.put("badgeImage", newImage(upload(WRITER, PNG, "image/png"), null));
    ContentBlockView view = contentBlockService.saveBlock(name, cards(card), ADMINISTRATOR);
    restartTransaction();

    Map<?, ?> savedCard = (Map<?, ?>) ((List<?>) view.settings().get("cards")).get(0);
    Map<?, ?> badge = (Map<?, ?>) savedCard.get("badgeImage");
    String badgeFileId = (String) badge.get(IMAGE_FILE_ID);
    String imageFileId = (String) image(view.settings(), 0).get(IMAGE_FILE_ID);
    assertNotNull(badgeFileId);
    assertNull(badge.get(IMAGE_UPLOAD_ID));
    assertFalse(badgeFileId.equals(imageFileId));
    assertEquals(2, attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name).size());
    assertNotNull(attachment(name, badgeFileId));

    // A card saved again with its badge keeps the badge's file
    Map<String, Object> kept = new HashMap<>(card(keptImage(imageFileId, "A tree")));
    kept.put("badgeImage", keptImage(badgeFileId, null));
    view = contentBlockService.saveBlock(name, cards(kept), ADMINISTRATOR);
    assertEquals(badgeFileId,
                 ((Map<?, ?>) ((Map<?, ?>) ((List<?>) view.settings().get("cards")).get(0)).get("badgeImage")).get(IMAGE_FILE_ID));
    assertEquals(2, attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name).size());
  }

  @Test
  public void testRemovedCardRemovesItsImage() throws Exception {
    String name = initBlock("imagesRemovedBlock", "portal", true);
    saveOneImage(name);

    contentBlockService.saveBlock(name, cards(), ADMINISTRATOR);

    assertTrue(attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name).isEmpty());
  }

  @Test
  public void testFileOfAnotherObjectIsRefused() throws Exception {
    String otherName = initBlock("imagesOtherBlock", "portal", true);
    String otherFileId = saveOneImage(otherName);
    String name = initBlock("imagesThiefBlock", "portal", true);

    assertRefused(name, cards(card(keptImage(otherFileId, null))), ContentBlockSettingsUtils.INVALID_IMAGE);
    assertTrue(attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name).isEmpty());
    assertNull(contentBlockService.getBlock(name).settings());
  }

  @Test
  public void testUploadsTheWriterMayNotUseAreRefused() throws Exception {
    String name = initBlock("imagesUploadBlock", "portal", true);

    assertRefused(name, cards(card(newImage(upload("john", PNG, "image/png"), null))), ContentBlockSettingsUtils.INVALID_IMAGE);
    assertRefused(name, cards(card(newImage("1234-unknown", null))), ContentBlockSettingsUtils.INVALID_IMAGE);
    assertRefused(name,
                  cards(card(newImage(upload(WRITER, "<html></html>".getBytes(StandardCharsets.UTF_8), "image/png"), null))),
                  ContentBlockService.INVALID_IMAGE_TYPE);
    // Stored and served with the type its sender declared: it must be the type its content was checked against
    assertRefused(name, cards(card(newImage(upload(WRITER, PNG, "text/html"), null))), ContentBlockService.INVALID_IMAGE_TYPE);
    assertRefused(name, cards(card(newImage(upload(WRITER, PNG, null), null))), ContentBlockService.INVALID_IMAGE_TYPE);
    String uploadId = upload(WRITER, PNG, "image/png");
    assertRefused(name, cards(card(newImage(uploadId, null)), card(newImage(uploadId, null))), ContentBlockSettingsUtils.INVALID_IMAGE);

    UploadResource receiving = uploadService.getUploadResource(upload(WRITER, PNG, "image/png"));
    receiving.setStatus(UploadResource.UPLOADING_STATUS);
    assertRefused(name, cards(card(newImage(receiving.getUploadId(), null))), ContentBlockSettingsUtils.INVALID_IMAGE);

    UploadResource large = uploadService.getUploadResource(upload(WRITER, PNG, "image/png"));
    large.addUploadedBytes(11d * 1024 * 1024);
    assertRefused(name, cards(card(newImage(large.getUploadId(), null))), ContentBlockService.IMAGE_TOO_LARGE);

    assertTrue(attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name).isEmpty());
  }

  @Test
  public void testAnUploadThatCannotBeStoredLeavesTheRowAsItWas() throws Exception {
    String name = initBlock("imagesFailedBlock", "portal", true);
    String fileId = saveOneImage(name);
    String storedUploadId = upload(WRITER, PNG, "image/png");
    String missingUploadId = upload(WRITER, PNG, "image/png");
    UploadResource missing = uploadService.getUploadResource(missingUploadId);
    new File(missing.getStoreLocation()).delete();
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(new CardsGridBlockTypePlugin().getSchema(),
                                                                      cards(card(newImage(storedUploadId, null)),
                                                                            card(newImage(missingUploadId, null))));
    List<Map<String, Object>> images = ContentBlockSettingsUtils.getImages(new CardsGridBlockTypePlugin().getSchema(), settings);

    assertThrows(java.io.UncheckedIOException.class,
                 () -> contentBlockImageWriter.attachNewImages(name,
                                                               images,
                                                               Map.of(storedUploadId,
                                                                      uploadService.getUploadResource(storedUploadId),
                                                                      missingUploadId,
                                                                      missing),
                                                               writerIdentityId()));
    restartTransaction();

    // The stored image is kept and the row still names it; the image attached
    // before the failure is the block's until a save made after the delay
    List<String> fileIds = attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name);
    assertEquals(2, fileIds.size());
    assertTrue(fileIds.contains(fileId));
    assertEquals(fileId, image(contentBlockService.getBlockForEdit(name, ADMINISTRATOR).settings(), 0).get(IMAGE_FILE_ID));

    contentBlockService.saveBlock(name, cards(card(keptImage(fileId, "A tree"))), ADMINISTRATOR);
    restartTransaction();
    assertEquals(List.of(fileId), attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name));
  }

  @Test
  public void testAFileNoRowNamesIsKeptUntilTheDelayIsOver() throws Exception {
    String name = initBlock("imagesDelayBlock", "portal", true);
    String fileId = saveOneImage(name);
    // Another save of the block attached this image and has not written its
    // row yet
    Map<String, Object> otherSave = ContentBlockSettingsUtils.validate(new CardsGridBlockTypePlugin().getSchema(),
                                                                       cards(card(newImage(upload(WRITER, PNG, "image/png"), null))));
    List<Map<String, Object>> otherImages = ContentBlockSettingsUtils.getImages(new CardsGridBlockTypePlugin().getSchema(), otherSave);
    String uploadId = (String) otherImages.get(0).get(IMAGE_UPLOAD_ID);
    contentBlockImageWriter.attachNewImages(name, otherImages, Map.of(uploadId, uploadService.getUploadResource(uploadId)), writerIdentityId());
    String otherFileId = (String) otherImages.get(0).get(IMAGE_FILE_ID);
    restartTransaction();

    ReflectionTestUtils.setField(contentBlockImageWriter, "unusedDelay", 600L);
    contentBlockService.saveBlock(name, cards(card(keptImage(fileId, "A tree"))), ADMINISTRATOR);
    restartTransaction();
    assertTrue(attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name).contains(otherFileId));

    ReflectionTestUtils.setField(contentBlockImageWriter, "unusedDelay", 0L);
    contentBlockService.saveBlock(name, cards(card(keptImage(fileId, "A tree"))), ADMINISTRATOR);
    restartTransaction();
    assertEquals(List.of(fileId), attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name));
  }

  @Test
  public void testASaveWaitsForTheSaveOfItsBlockOnlyAndGivesUpAfterTheTimeout() throws Exception {
    String name = initBlock("imagesLockedBlock", "portal", true);
    String otherName = initBlock("imagesFreeBlock", "portal", true);
    String fileId = saveOneImage(name);
    String otherFileId = saveOneImage(otherName);
    ReflectionTestUtils.setField(contentBlockImageWriter, "lockTimeout", 1L);
    CountDownLatch locked = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    Thread otherSave = new Thread(() -> {
      try {
        ContentBlockLock lock = contentBlockImageWriter.lock(name);
        try {
          locked.countDown();
          release.await();
        } finally {
          lock.unlock();
        }
      } catch (Exception e) {
        locked.countDown();
      }
    });
    otherSave.start();
    try {
      assertTrue(locked.await(10, TimeUnit.SECONDS));
      // The lock outlives a collection of the memory while a save holds it
      collectGarbage();
      assertThrows(ContentBlockSaveInProgressException.class,
                   () -> contentBlockService.saveBlock(name, cards(card(keptImage(fileId, "Waiting"))), ADMINISTRATOR));
      contentBlockService.saveBlock(otherName, cards(card(keptImage(otherFileId, "Free"))), ADMINISTRATOR);
    } finally {
      release.countDown();
      otherSave.join(10000);
      ReflectionTestUtils.setField(contentBlockImageWriter, "lockTimeout", 30L);
    }
    contentBlockService.saveBlock(name, cards(card(keptImage(fileId, "Saved"))), ADMINISTRATOR);
    restartTransaction();
    assertEquals("Saved", attachment(name, fileId).getAltText());
    // No lock is kept once no save holds or waits for it
    assertTrue(((Map<?, ?>) ReflectionTestUtils.getField(contentBlockImageWriter, "locks")).isEmpty());
  }

  private static void collectGarbage() {
    java.lang.ref.WeakReference<Object> sentinel = new java.lang.ref.WeakReference<>(new Object());
    for (int i = 0; i < 50 && sentinel.get() != null; i++) {
      System.gc(); // NOSONAR the test needs a collection
    }
    assertNull("No garbage collection happened", sentinel.get());
  }

  @Test
  public void testUnchangedImagesWriteNoAttachment() throws Exception {
    String name = initBlock("imagesUnchangedBlock", "portal", true);
    String fileId = saveOneImage(name);
    long updated = attachment(name, fileId).getUpdated();

    contentBlockService.saveBlock(name, cards(card(keptImage(fileId, "A tree"))), ADMINISTRATOR);

    assertEquals(updated, attachment(name, fileId).getUpdated());
    assertEquals(List.of(fileId), attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE, name));
  }

  @Test
  public void testAttachmentPluginAnswersWithTheBlockRights() throws Exception {
    String publicName = initBlock("imagesPublicBlock", "portal", true);
    String restrictedName = initBlock("imagesRestrictedBlock", "portal", false);
    String groupName = initBlock("imagesGroupBlock", "group", true);
    String userSiteName = initBlock("imagesUserSiteBlock", "user", true);

    assertTrue(ContentBlockAttachmentPlugin.class.getMethod("init").isAnnotationPresent(jakarta.annotation.PostConstruct.class));
    assertTrue(attachmentService.getSupportedObjectTypes().contains(ContentBlockService.CONTENT_TYPE));
    assertTrue(contentBlockAttachmentPlugin.hasAccessPermission(null, publicName));
    assertFalse(contentBlockAttachmentPlugin.hasAccessPermission(null, restrictedName));
    // The block's save writes its files: the generic attachment writes, which check no image, are refused to its editors too
    assertTrue(contentBlockService.hasEditPermission(restrictedName, ADMINISTRATOR));
    assertFalse(contentBlockAttachmentPlugin.hasEditPermission(ADMINISTRATOR, restrictedName));
    assertFalse(attachmentService.hasEditPermission(ADMINISTRATOR, ContentBlockService.CONTENT_TYPE, publicName));
    assertFalse(contentBlockAttachmentPlugin.canUpdateAttachmentList());

    assertTrue(contentBlockAttachmentPlugin.isPublic(publicName));
    assertTrue(contentBlockAttachmentPlugin.isPublic(groupName));
    assertFalse(contentBlockAttachmentPlugin.isPublic(restrictedName));
    assertFalse(contentBlockAttachmentPlugin.isPublic(userSiteName));
    assertFalse(contentBlockAttachmentPlugin.isPublic("imagesUnknownBlock"));
    assertTrue(attachmentService.isPublic(ContentBlockService.CONTENT_TYPE, publicName));
  }

  private long writerIdentityId() {
    return Long.parseLong(getContainer().getComponentInstanceOfType(org.exoplatform.social.core.manager.IdentityManager.class)
                                        .getOrCreateUserIdentity(WRITER)
                                        .getId());
  }

  private String saveOneImage(String name) throws Exception {
    ContentBlockView view = contentBlockService.saveBlock(name,
                                                          cards(card(newImage(upload(WRITER, PNG, "image/png"), "A tree"))),
                                                          ADMINISTRATOR);
    restartTransaction();
    return (String) image(view.settings(), 0).get(IMAGE_FILE_ID);
  }

  private void assertRefused(String name, Map<String, Object> settings, String messageCode) {
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> contentBlockService.saveBlock(name, settings, ADMINISTRATOR));
    assertEquals(messageCode, exception.getMessage());
  }

  private String upload(String owner, byte[] content, String mimeType) throws Exception {
    File file = File.createTempFile("block-image", ".png");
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

  private static Map<String, Object> newImage(String uploadId, String altText) {
    Map<String, Object> image = new HashMap<>();
    image.put(IMAGE_UPLOAD_ID, uploadId);
    if (altText != null) {
      image.put(IMAGE_ALT_TEXT, altText);
    }
    return image;
  }

  private static Map<String, Object> keptImage(String fileId, String altText) {
    Map<String, Object> image = new HashMap<>();
    image.put(IMAGE_FILE_ID, fileId);
    if (altText != null) {
      image.put(IMAGE_ALT_TEXT, altText);
    }
    return image;
  }

  private static Map<String, Object> card(Map<String, Object> image) {
    return Map.of("image", image, "name", Map.of("en", "Card"));
  }

  @SafeVarargs
  private static Map<String, Object> cards(Map<String, Object>... cards) {
    return Map.of("cards", new ArrayList<>(Arrays.asList(cards)));
  }

  private static Map<?, ?> image(Map<String, Object> settings, int index) {
    return (Map<?, ?>) ((List<?>) settings.get("cards")).stream().map(Map.class::cast).toList().get(index).get("image");
  }

  private String initBlock(String name, String siteType, boolean anonymous) throws Exception {
    String siteName = "group".equals(siteType) ? "/platform/users" : "user".equals(siteType) ? WRITER : "imageBlocks";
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
    PageKey pageKey = new PageKey(siteType, siteName, name);
    PageState pageState = new PageState(name,
                                        null,
                                        false,
                                        null,
                                        Collections.singletonList(anonymous ? UserACL.EVERYONE : USERS_GROUP),
                                        ADMINISTRATORS_GROUP);
    layoutService.save(new PageContext(pageKey, pageState));
    cmsService.saveSettingName(ContentBlockService.CONTENT_TYPE, name, pageKey.format(), 0L, 1L);
    contentBlockService.initBlock(name, CardsGridBlockTypePlugin.TYPE);
    return name;
  }

}
