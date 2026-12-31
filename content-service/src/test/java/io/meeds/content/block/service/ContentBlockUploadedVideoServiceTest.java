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

import static io.meeds.content.block.util.ContentBlockSettingsUtils.IMAGE_UPLOAD_ID;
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

import org.junit.Before;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.Container;
import org.exoplatform.portal.config.model.ModelObject;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.config.model.TransientApplicationState;
import org.exoplatform.portal.mop.page.PageContext;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.page.PageState;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.portal.pom.spi.portlet.Preference;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.MembershipEntry;
import org.exoplatform.social.core.mock.MockUploadService;
import org.exoplatform.upload.UploadResource;
import org.exoplatform.upload.UploadService;

import io.meeds.content.AbstractSpringConfigurationTest;
import io.meeds.content.block.plugin.TabsBlockTypePlugin;
import io.meeds.content.block.plugin.VideoBlockTypePlugin;
import io.meeds.social.cms.service.CMSService;

public class ContentBlockUploadedVideoServiceTest extends AbstractSpringConfigurationTest { // NOSONAR

  private static final String   USERS_GROUP          = "*:/platform/users";

  private static final String   ADMINISTRATORS_GROUP = "*:/platform/administrators";

  private static final String   WRITER               = "root";

  private static final Identity ADMINISTRATOR        = new Identity(WRITER,
                                                                    Arrays.asList(MembershipEntry.parse(ADMINISTRATORS_GROUP),
                                                                                  MembershipEntry.parse(USERS_GROUP)));

  private static final Identity READER               = new Identity("simple", Arrays.asList(MembershipEntry.parse(USERS_GROUP)));

  private static final byte[]   MP4                  =
                                    "\0\0\0\u0018ftypisom\0\0\2\0isomiso2".getBytes(StandardCharsets.ISO_8859_1);

  private static final String   SITE                 = "videoNotices";

  @Autowired
  private ContentBlockUploadedVideoService contentBlockUploadedVideoService;

  @Autowired
  private ContentBlockService              contentBlockService;

  @Autowired
  private CMSService                       cmsService;

  @Autowired
  private UploadService                    uploadService;

  private LayoutService                    layoutService;

  @Before
  @Override
  public void setUp() {
    super.setUp();
    layoutService = getContainer().getComponentInstanceOfType(LayoutService.class);
  }

  @Test
  public void testAPageOrASectionTellsTheUploadedVideoItShows() throws Exception {
    String pageReference = newPage(SITE, "videoPage");
    String uploaded = newVideo(pageReference, "videoPageUploaded", true);
    String linked = newVideo(pageReference, "videoPageLinked", false);
    Container withUpload = section(window(uploaded));
    Container withLink = section(window(linked));
    setChildren(pageReference, withUpload, withLink);

    assertTrue(contentBlockUploadedVideoService.hasUploadedVideoInPage(pageReference, null, ADMINISTRATOR));
    assertTrue(contentBlockUploadedVideoService.hasUploadedVideoInPage(pageReference,
                                                                       sectionId(pageReference, 0),
                                                                       ADMINISTRATOR));
    // A video given by its address is no uploaded video
    assertFalse(contentBlockUploadedVideoService.hasUploadedVideoInPage(pageReference,
                                                                        sectionId(pageReference, 1),
                                                                        ADMINISTRATOR));

    // The block of a window that left the page does not count
    setChildren(pageReference, section(window(linked)));
    assertFalse(contentBlockUploadedVideoService.hasUploadedVideoInPage(pageReference, null, ADMINISTRATOR));
  }

  @Test
  public void testAPageTellsTheUploadedVideoOfATab() throws Exception {
    String pageReference = newPage(SITE, "videoTabsPage");
    String name = "videoTabsUploaded";
    cmsService.saveSettingName(ContentBlockService.CONTENT_TYPE, name, pageReference, 0L, 1L);
    contentBlockService.initBlock(name, TabsBlockTypePlugin.TYPE);
    setChildren(pageReference, section(window(name)));
    saveTab(name, Map.of("source", "url", "url", "https://example.com/video.mp4"));
    assertFalse(contentBlockUploadedVideoService.hasUploadedVideoInPage(pageReference, null, ADMINISTRATOR));

    saveTab(name, Map.of("source", "upload", "video", Map.of(IMAGE_UPLOAD_ID, upload(MP4, "video/mp4"))));
    assertTrue(contentBlockUploadedVideoService.hasUploadedVideoInPage(pageReference, null, ADMINISTRATOR));
  }

  @Test
  public void testTheDraftOfAPageTellsTheUploadedVideoOfThePage() throws Exception {
    String pageReference = newPage(SITE, "videoDraftPage");
    String uploaded = newVideo(pageReference, "videoDraftUploaded", true);
    String draftReference = newPage(SITE, "videoDraftPage_draft_root");
    setChildren(draftReference, section(window(uploaded)));

    assertTrue(contentBlockUploadedVideoService.hasUploadedVideoInPage(draftReference, null, ADMINISTRATOR));
    // The page itself shows no window
    assertFalse(contentBlockUploadedVideoService.hasUploadedVideoInPage(pageReference, null, ADMINISTRATOR));
    // A page named as the draft of another user is a page of its own
    String otherDraftReference = newPage(SITE, "videoDraftPage_draft_simple");
    setChildren(otherDraftReference, section(window(uploaded)));
    assertFalse(contentBlockUploadedVideoService.hasUploadedVideoInPage(otherDraftReference, null, ADMINISTRATOR));
  }

  @Test
  public void testAPageOfASiteTemplateTellsNoUploadedVideoAsItsCopiesTakeThem() throws Exception {
    String pageReference = newPage("portal_template", "videoNoticesTemplate", "home");
    String uploaded = newVideo(pageReference, "videoTemplateUploaded", true);
    setChildren(pageReference, section(window(uploaded)));

    assertFalse(contentBlockUploadedVideoService.hasUploadedVideoInPage(pageReference, null, ADMINISTRATOR));
    // An exported site template holds no video
    assertTrue(contentBlockUploadedVideoService.hasUploadedVideoInSite(siteId("portal_template", "videoNoticesTemplate"),
                                                                       ADMINISTRATOR));
  }

  @Test
  public void testAPageTellsNothingOfTheBlockOfAnotherPage() throws Exception {
    String otherReference = newPage(SITE, "videoOtherPage");
    String uploaded = newVideo(otherReference, "videoOtherUploaded", true);
    String pageReference = newPage(SITE, "videoNamingPage");
    setChildren(pageReference, section(window(uploaded)));

    assertFalse(contentBlockUploadedVideoService.hasUploadedVideoInPage(pageReference, null, ADMINISTRATOR));
  }

  @Test
  public void testAPageIsNotFoundByWhoMayNotEditItNorWhenItOrItsSectionIsMissing() throws Exception {
    String pageReference = newPage(SITE, "videoGuardedPage");
    setChildren(pageReference, section(window(newVideo(pageReference, "videoGuardedUploaded", true))));

    assertThrows(ObjectNotFoundException.class,
                 () -> contentBlockUploadedVideoService.hasUploadedVideoInPage(pageReference, null, READER));
    assertThrows(ObjectNotFoundException.class,
                 () -> contentBlockUploadedVideoService.hasUploadedVideoInPage(pageReference, null, null));
    assertThrows(ObjectNotFoundException.class,
                 () -> contentBlockUploadedVideoService.hasUploadedVideoInPage("portal::" + SITE + "::videoMissingPage",
                                                                               null,
                                                                               ADMINISTRATOR));
    assertThrows(ObjectNotFoundException.class,
                 () -> contentBlockUploadedVideoService.hasUploadedVideoInPage("not a reference", null, ADMINISTRATOR));
    assertThrows(ObjectNotFoundException.class,
                 () -> contentBlockUploadedVideoService.hasUploadedVideoInPage(pageReference, "0", ADMINISTRATOR));
  }

  @Test
  public void testASiteTellsTheUploadedVideoItsPagesShow() throws Exception {
    String site = "vnSite";
    String pageReference = newPage(site, "videoSitePage");
    String otherPageReference = newPage(site, "videoSiteOtherPage");
    String uploaded = newVideo(pageReference, "videoSiteUploaded", true);
    long siteId = siteId("portal", site);
    // A site whose name starts the name of the other one
    long prefixSiteId = siteId("portal", "vn");

    // Bound to its page, and shown by no window yet
    assertFalse(contentBlockUploadedVideoService.hasUploadedVideoInSite(siteId, ADMINISTRATOR));

    // The draft of a page is no page of the site
    setChildren(newPage(site, "videoSitePage_draft_root"), section(window(uploaded)));
    assertFalse(contentBlockUploadedVideoService.hasUploadedVideoInSite(siteId, ADMINISTRATOR));

    // Shown by a window of another page of the site than the one it is bound to
    setChildren(otherPageReference, section(window(uploaded)));
    assertTrue(contentBlockUploadedVideoService.hasUploadedVideoInSite(siteId, ADMINISTRATOR));
    assertFalse(contentBlockUploadedVideoService.hasUploadedVideoInSite(prefixSiteId, ADMINISTRATOR));

    // A window of another site that names the block tells nothing of it
    String foreignPageReference = newPage("vn", "videoForeignPage");
    setChildren(foreignPageReference, section(window(uploaded)));
    assertFalse(contentBlockUploadedVideoService.hasUploadedVideoInSite(prefixSiteId, ADMINISTRATOR));

    assertThrows(ObjectNotFoundException.class,
                 () -> contentBlockUploadedVideoService.hasUploadedVideoInSite(siteId, READER));
    assertThrows(ObjectNotFoundException.class,
                 () -> contentBlockUploadedVideoService.hasUploadedVideoInSite(siteId, null));
    assertThrows(ObjectNotFoundException.class,
                 () -> contentBlockUploadedVideoService.hasUploadedVideoInSite(-1L, ADMINISTRATOR));
  }

  @Test
  public void testASiteTellsTheUploadedVideoItsLayoutShows() throws Exception {
    String site = "videoNoticesLayoutSite";
    String pageReference = newPage(site, "videoLayoutPage");
    String uploaded = newVideo(pageReference, "videoLayoutUploaded", true);
    PortalConfig portalConfig = layoutService.getPortalConfig("portal", site);
    Container siteLayout = new Container();
    siteLayout.setChildren(new ArrayList<>(List.of(window(uploaded))));
    portalConfig.setPortalLayout(siteLayout);
    layoutService.save(portalConfig);
    restartTransaction();

    assertTrue(contentBlockUploadedVideoService.hasUploadedVideoInSite(siteId("portal", site), ADMINISTRATOR));
  }

  private void saveTab(String name, Map<String, Object> video) throws Exception {
    contentBlockService.saveBlock(name,
                                  Map.of("tabs", List.of(Map.of("id", "tab-1", "media", "video", "video", video))),
                                  ADMINISTRATOR);
    restartTransaction();
  }

  @Test
  public void testASiteTellsTheUploadedVideoOfABlockOfItsLayout() throws Exception {
    String site = "videoNoticesTopBar";
    long siteId = siteId("portal", site);
    // A site whose name starts the name of the other one
    long prefixSiteId = siteId("portal", "videoNoticesTop");
    String uploaded = newSiteVideo(new SiteKey("portal", site), "videoTopBarUploaded");
    setLayout("portal", site, window(uploaded));

    // Bound to the site and to no page, as the windows of a top bar are
    assertNull(contentBlockService.getPageReference(uploaded));
    assertTrue(contentBlockUploadedVideoService.hasUploadedVideoInSite(siteId, ADMINISTRATOR));

    // A window of another site's layout that names the block tells nothing of it
    setLayout("portal", "videoNoticesTop", window(uploaded));
    assertFalse(contentBlockUploadedVideoService.hasUploadedVideoInSite(prefixSiteId, ADMINISTRATOR));
    // Nor a site of another type of the same name
    long groupSiteId = siteId("group", site);
    setLayout("group", site, window(uploaded));
    assertFalse(contentBlockUploadedVideoService.hasUploadedVideoInSite(groupSiteId, ADMINISTRATOR));
  }

  private String newSiteVideo(SiteKey siteKey, String name) throws Exception {
    contentBlockService.initBlock(name, VideoBlockTypePlugin.TYPE, siteKey);
    Map<String, Object> settings = new HashMap<>();
    settings.put("format", "16:9");
    settings.put("source", "upload");
    settings.put("video", new HashMap<>(Map.of(IMAGE_UPLOAD_ID, upload(MP4, "video/mp4"))));
    contentBlockService.saveBlock(name, settings, ADMINISTRATOR);
    restartTransaction();
    return name;
  }

  private void setLayout(String siteType, String siteName, ModelObject... children) {
    PortalConfig portalConfig = layoutService.getPortalConfig(siteType, siteName);
    Container siteLayout = new Container();
    siteLayout.setChildren(new ArrayList<>(List.of(children)));
    portalConfig.setPortalLayout(siteLayout);
    layoutService.save(portalConfig);
    restartTransaction();
  }

  private String newVideo(String pageReference, String name, boolean uploaded) throws Exception {
    cmsService.saveSettingName(ContentBlockService.CONTENT_TYPE, name, pageReference, 0L, 1L);
    contentBlockService.initBlock(name, VideoBlockTypePlugin.TYPE);
    Map<String, Object> settings = new HashMap<>();
    settings.put("format", "16:9");
    if (uploaded) {
      settings.put("source", "upload");
      settings.put("video", new HashMap<>(Map.of(IMAGE_UPLOAD_ID, upload(MP4, "video/mp4"))));
    } else {
      settings.put("source", "url");
      settings.put("url", "https://example.com/video.mp4");
    }
    contentBlockService.saveBlock(name, settings, ADMINISTRATOR);
    restartTransaction();
    return name;
  }

  private long siteId(String siteType, String siteName) {
    newPage(siteType, siteName, "videoSiteHome");
    return Long.parseLong(layoutService.getPortalConfig(siteType, siteName).getStorageId().split("_")[1]);
  }

  private String newPage(String siteName, String pageName) {
    return newPage("portal", siteName, pageName);
  }

  private String newPage(String siteType, String siteName, String pageName) {
    if (layoutService.getPortalConfig(siteType, siteName) == null) {
      PortalConfig portal = new PortalConfig();
      portal.setType(siteType);
      portal.setName(siteName);
      portal.setLocale("en");
      portal.setLabel("Videos");
      portal.setDescription("Videos");
      portal.setAccessPermissions(new String[] { UserACL.EVERYONE });
      portal.setEditPermission(ADMINISTRATORS_GROUP);
      layoutService.create(portal);
    }
    PageKey pageKey = new PageKey(siteType, siteName, pageName);
    if (layoutService.getPageContext(pageKey) == null) {
      PageState pageState = new PageState(pageName,
                                          null,
                                          false,
                                          null,
                                          Collections.singletonList(UserACL.EVERYONE),
                                          ADMINISTRATORS_GROUP);
      layoutService.save(new PageContext(pageKey, pageState));
    }
    return pageKey.format();
  }

  private void setChildren(String pageReference, ModelObject... children) {
    Page page = layoutService.getPage(pageReference);
    page.setChildren(new ArrayList<>(List.of(children)));
    layoutService.save(page);
    restartTransaction();
  }

  private String sectionId(String pageReference, int index) {
    String storageId = layoutService.getPage(pageReference).getChildren().get(index).getStorageId();
    assertNotNull(storageId);
    return storageId;
  }

  private Container section(ModelObject... children) {
    Container container = new Container();
    container.setChildren(new ArrayList<>(List.of(children)));
    return container;
  }

  private Application window(String blockName) {
    Application application = Application.createPortletApplication();
    application.setState(new TransientApplicationState("content/BlockVideo",
                                                       new Portlet().putPreference(new Preference("name", blockName, false))));
    return application;
  }

  private String upload(byte[] content, String mimeType) throws Exception {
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
    resource.setOwner(WRITER);
    uploadService.createUploadResource(resource);
    ((MockUploadService) uploadService).getUploadResources().put(uploadId, resource);
    return uploadId;
  }

}
