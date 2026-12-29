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

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.file.model.FileInfo;
import org.exoplatform.commons.file.model.FileItem;
import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.upload.UploadResource;
import org.exoplatform.upload.UploadService;

import io.meeds.content.block.constant.ContentBlockScope;
import io.meeds.content.block.model.ContentBlock;
import io.meeds.content.block.model.ContentBlockSchema;
import io.meeds.content.block.util.ContentBlockImageUtils;
import io.meeds.content.block.util.ContentBlockSettingsUtils;
import io.meeds.content.block.util.ContentBlockVideoUtils;
import io.meeds.social.util.JsonUtils;

/**
 * What a block gives the copy of its window, and what a window makes of the
 * content it was copied with. A copied window (a cloned section, a page, a
 * section or a site saved as a template or made from one, an export) starts
 * with no block: its {@code data.init} preference holds the content of the
 * block it was copied from, and its first render creates its own block from
 * it.
 * <p>
 * That content comes from the browser as any other: the window's preferences
 * are written by whoever may edit its page. It is validated against the
 * schema of the block's type, and each of its images is checked as an upload
 * is. An uploaded video is never part of it: a copy names the block to take
 * its videos from, and takes them only from a block of its own page or of a
 * template site.
 */
@Service
public class ContentBlockCopyService {

  /**
   * The portlet name of each block application, as its descriptor declares
   * it: the page builder finds what the copy of a window starts with by this
   * name.
   */
  public static final List<String> BLOCK_PORTLET_NAMES = List.of("Button",
                                                                 "CardsGrid",
                                                                 "Accordion",
                                                                 "Tabs",
                                                                 "Video",
                                                                 "KeyFigures",
                                                                 "FeatureList",
                                                                 "ImageWall",
                                                                 "ComparisonTable",
                                                                 "ResourceList",
                                                                 "LanguageSwitcher",
                                                                 "ImageSlideshow",
                                                                 "AnnouncementBar",
                                                                 "CookieConsent");

  /** The key of the type of the copied block */
  public static final String       TYPE          = "type";

  /** The key of the settings of the copied block */
  public static final String       SETTINGS      = "settings";

  /** The key of the images of the copied block, each by the id its settings name it with */
  public static final String       FILES         = "files";

  /** The key of the video file ids of the copied block, each by the id its settings name it with */
  public static final String       VIDEOS        = "videos";

  /** The key of the name of the block the videos are copied from */
  public static final String       COPY_OF       = "copyOf";

  public static final String       FILE_DATA     = "data";

  public static final String       FILE_TYPE     = "mimeType";

  public static final String       FILE_NAME     = "name";

  private static final Log         LOG           = ExoLogger.getLogger(ContentBlockCopyService.class);

  private static final String      IMAGE_PREFIX  = "image-";

  private static final String      VIDEO_PREFIX  = "video-";

  private static final Set<String> TEMPLATE_SITE_TYPES = Set.of("portal_template", "group_template");

  @Autowired
  private ContentBlockService      contentBlockService;

  @Autowired
  private AttachmentService        attachmentService;

  @Autowired
  private FileService              fileService;

  @Autowired
  private UploadService            uploadService;

  @Autowired
  private IdentityManager          identityManager;

  /**
   * The size of the images a copy embeds in all, in megabytes: the content
   * of a copy is held in memory, and stored with its window until the first
   * render. 0 sets no limit.
   */
  @Value("${content.block.copy.imagesLimit:50}")
  private int                      imagesLimit;

  @Autowired
  private UserACL                  userAcl;

  /**
   * @param  name     the block name
   * @param  reader   who copies the window, null for a visitor who is not
   *                    signed in: a block that reader may not read gives
   *                    its copy nothing
   * @param  exported true when the content leaves the platform (an
   *                    export): it then names no block to copy the videos
   *                    from
   * @return          the content the copy of the block's window starts
   *                  with: its settings, each image embedded, and outside an
   *                  export the block its uploaded videos are copied from;
   *                  null when the block does not exist or is not given
   *                  to that reader. The images are embedded up to the size
   *                  a copy may hold in all; the ones beyond it are left
   *                  out, as an image larger than a block accepts is.
   */
  public String exportBlock(String name, boolean exported, Identity reader) {
    ContentBlock block = contentBlockService.getBlock(name);
    Map<String, Object> settings = block == null || !isReadable(name, reader) ? null : contentBlockService.getStoredSettings(name);
    if (settings == null) {
      return null;
    }
    ContentBlockSchema schema = contentBlockService.getSchema(block.type());
    Map<String, Object> files = new LinkedHashMap<>();
    List<Map<String, Object>> images = ContentBlockSettingsUtils.getImages(schema, settings);
    List<String> attachedFileIds = images.isEmpty() ? List.of()
                                                    : attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE,
                                                                                             name);
    long embeddedSize = 0;
    for (Map<String, Object> image : images) {
      String fileId = (String) image.remove(ContentBlockSettingsUtils.IMAGE_FILE_ID);
      // The size is read before the image is: an image beyond what a copy
      // may hold is not loaded
      FileInfo file = fileId == null || !attachedFileIds.contains(fileId) ? null : getImageInfo(name, fileId);
      long size = file == null ? 0 : file.getSize();
      boolean leftOut = file == null || isOverImageLimit(size) || isOverImagesLimit(embeddedSize + size);
      Map<String, Object> embedded = leftOut ? Collections.emptyMap() : readImage(name, file);
      if (embedded.isEmpty()) {
        // The image is not there anymore, is larger than a block accepts
        // today, or the copy already holds as much as a copy may: its copy
        // has none
        image.clear();
      } else {
        String id = IMAGE_PREFIX + files.size();
        image.put(ContentBlockSettingsUtils.IMAGE_UPLOAD_ID, id);
        files.put(id, embedded);
        embeddedSize += size;
      }
    }
    Map<String, Object> videos = new LinkedHashMap<>();
    for (Map<String, Object> video : ContentBlockSettingsUtils.getVideos(schema, settings)) {
      String fileId = (String) video.remove(ContentBlockSettingsUtils.IMAGE_FILE_ID);
      if (fileId == null || exported) {
        video.clear();
      } else {
        String id = VIDEO_PREFIX + videos.size();
        video.put(ContentBlockSettingsUtils.IMAGE_UPLOAD_ID, id);
        videos.put(id, fileId);
      }
    }
    Map<String, Object> data = new LinkedHashMap<>();
    data.put(TYPE, block.type());
    data.put(SETTINGS, settings);
    data.put(FILES, files);
    if (!videos.isEmpty()) {
      data.put(VIDEOS, videos);
      data.put(COPY_OF, name);
    }
    return JsonUtils.toJsonString(data);
  }

  /**
   * @param  data the content a window was copied with
   * @return      the same content, naming no block to copy the videos from:
   *              what an export gives of a window that was never rendered
   *              since its own copy
   */
  @SuppressWarnings("unchecked")
  public String toExported(String data) {
    try {
      Map<String, Object> content = JsonUtils.fromJsonString(data, LinkedHashMap.class);
      if (content == null) {
        return data;
      }
      content.remove(VIDEOS);
      content.remove(COPY_OF);
      return JsonUtils.toJsonString(content);
    } catch (Exception e) {
      LOG.debug("The content of a copied block is not read, it is exported as it is", e);
      return data;
    }
  }

  /**
   * Gives the block of a window the content the window was copied with. A
   * content the type's schema refuses, or that holds an image an upload
   * would be refused for, leaves the block empty.
   *
   * @param name           the block name, created and bound to its page
   * @param data           the content the window was copied with
   * @param userIdentityId the social identity id the files are stored
   *                         under; 0 when the window is first rendered by a
   *                         visitor who is not signed in: the files are then
   *                         stored under the super user, as the window's
   *                         setting is
   */
  @SuppressWarnings("unchecked")
  public void importBlock(String name, String data, long userIdentityId) {
    List<File> temporaryFiles = new ArrayList<>();
    try {
      ContentBlock block = contentBlockService.getBlock(name);
      Map<String, Object> content = StringUtils.isBlank(data) ? null : JsonUtils.fromJsonString(data, LinkedHashMap.class);
      if (block == null || content == null || !StringUtils.equals(block.type(), String.valueOf(content.get(TYPE)))
          || !(content.get(SETTINGS) instanceof Map)) {
        LOG.warn("Block {} is left empty: the content it was copied with is not the one of a block of its type", name);
        return;
      }
      ContentBlockSchema schema = contentBlockService.getSchema(block.type());
      Map<String, Object> settings = ContentBlockSettingsUtils.validate(schema, (Map<String, Object>) content.get(SETTINGS));
      Map<String, UploadResource> files = new HashMap<>();

      // A video is taken from the block the copy names, when the copy may
      // take it: otherwise the copy has none
      Map<?, ?> videoFileIds = content.get(VIDEOS) instanceof Map<?, ?> ids ? ids : Map.of();
      String sourceName = content.get(COPY_OF) instanceof String source && isCopySource(name, source) ? source : null;
      List<String> sourceFileIds = sourceName == null ? List.of()
                                                      : attachmentService.getAttachmentFileIds(ContentBlockService.CONTENT_TYPE,
                                                                                               sourceName);
      boolean videoLeftOut = false;
      for (Map<String, Object> video : ContentBlockSettingsUtils.getVideos(schema, settings)) {
        String id = (String) video.get(ContentBlockSettingsUtils.IMAGE_UPLOAD_ID);
        UploadResource file = id == null || files.containsKey(id) || sourceName == null
                                                                                         ? null
                                                                                         : copyVideo(sourceName,
                                                                                                     sourceFileIds,
                                                                                                     videoFileIds.get(id),
                                                                                                     id,
                                                                                                     temporaryFiles);
        if (file == null) {
          video.clear();
          videoLeftOut = true;
        } else {
          files.put(id, file);
        }
      }
      if (videoLeftOut) {
        settings = ContentBlockSettingsUtils.validate(schema, settings);
      }

      Map<?, ?> images = content.get(FILES) instanceof Map<?, ?> embedded ? embedded : Map.of();
      for (Map<String, Object> image : ContentBlockSettingsUtils.getImages(schema, settings)) {
        String id = (String) image.get(ContentBlockSettingsUtils.IMAGE_UPLOAD_ID);
        if (id == null || files.containsKey(id) || !(images.get(id) instanceof Map)) {
          throw new IllegalArgumentException(ContentBlockSettingsUtils.INVALID_IMAGE);
        }
        files.put(id, readEmbeddedImage(id, (Map<?, ?>) images.get(id), temporaryFiles));
      }
      contentBlockService.writeCopiedBlock(name, settings, files, userIdentityId > 0 ? userIdentityId : getSuperUserIdentityId());
    } catch (Exception e) {
      LOG.warn("Block {} is not given the content it was copied with: {}", name, e.getMessage());
      LOG.debug("Content of block {} refused", name, e);
    } finally {
      temporaryFiles.forEach(this::delete);
    }
  }

  /**
   * @param  name       the name of the block created from a copy
   * @param  sourceName the name of the block the copy names
   * @return            true when the copy takes the uploaded videos of that
   *                    block: a block bound to the same page, which a cloned
   *                    section copies, or to a page of a template site,
   *                    which a site made from the template copies. No
   *                    identity is read: the copy is made by whoever renders
   *                    the window first, who is neither the editor who wrote
   *                    the name nor the readers of the page.
   */
  public boolean isCopySource(String name, String sourceName) {
    String sourcePage = contentBlockService.getPageReference(sourceName);
    String page = contentBlockService.getPageReference(name);
    if (sourcePage == null || page == null || StringUtils.equals(name, sourceName)) {
      return false;
    }
    return sourcePage.equals(page) || isTemplatePage(sourcePage);
  }

  private long getSuperUserIdentityId() {
    return Long.parseLong(identityManager.getOrCreateUserIdentity(userAcl.getSuperUser()).getId());
  }

  /**
   * @param  name   the name of a block
   * @param  reader who copies its window, null for a visitor who is not
   *                  signed in
   * @return        true when the content of the block is given to that
   *                copy: the window names its block by a preference any
   *                editor of its page writes, so a block is given to who
   *                may read it only. A block of a template site is given to
   *                anyone who names it, whatever the rights of its page: a
   *                site or a space is made from a template by people who
   *                do not read the template's own pages.
   */
  private boolean isReadable(String name, Identity reader) {
    return isTemplatePage(contentBlockService.getPageReference(name))
           || isTemplateSiteBlock(contentBlockService.getBlock(name))
           || contentBlockService.hasAccessPermission(name, reader);
  }

  /** A block of the layout of a site template, such as its top bar, which no page holds */
  private boolean isTemplateSiteBlock(ContentBlock block) {
    return block != null
           && block.scope() == ContentBlockScope.SITE
           && block.siteType() != null
           && TEMPLATE_SITE_TYPES.contains(block.siteType().toLowerCase());
  }

  /**
   * @param  pageReference the reference of a page
   * @return               true when the page is one of a site template, whose
   *                       blocks give their uploaded videos to their copies
   */
  public boolean isTemplatePage(String pageReference) {
    return pageReference != null
           && TEMPLATE_SITE_TYPES.contains(StringUtils.substringBefore(pageReference, "::").toLowerCase());
  }

  /**
   * An image stored before the limit of an image was lowered is left out:
   * the copy would be refused as a whole for it.
   */
  private boolean isOverImageLimit(long size) {
    int limit = contentBlockService.getImageUploadLimit();
    return limit > 0 && size > limit * 1024d * 1024d;
  }

  private boolean isOverImagesLimit(long size) {
    return imagesLimit > 0 && size > imagesLimit * 1024d * 1024d;
  }

  private FileInfo getImageInfo(String name, String fileId) {
    try {
      return fileService.getFileInfo(Long.parseLong(fileId));
    } catch (Exception e) {
      LOG.warn("The image {} of block {} is not read, its copy has none", fileId, name, e);
      return null;
    }
  }

  private Map<String, Object> readImage(String name, FileInfo info) {
    try {
      FileItem file = fileService.getFile(info.getId());
      if (file == null) {
        return Collections.emptyMap();
      }
      Map<String, Object> image = new LinkedHashMap<>();
      image.put(FILE_DATA, Base64.getEncoder().encodeToString(file.getAsByte()));
      image.put(FILE_TYPE, info.getMimetype());
      image.put(FILE_NAME, info.getName());
      return image;
    } catch (Exception e) {
      LOG.warn("The image {} of block {} is not read, its copy has none", info.getId(), name, e);
      return Collections.emptyMap();
    }
  }

  /**
   * An embedded image is checked as an uploaded one: its size, the type its
   * first bytes give against the type it declares, and the platform's upload
   * validators, which no upload ran on it.
   */
  private UploadResource readEmbeddedImage(String id, Map<?, ?> image, List<File> temporaryFiles) throws IOException {
    if (!(image.get(FILE_DATA) instanceof String data) || !(image.get(FILE_TYPE) instanceof String mimeType)) {
      throw new IllegalArgumentException(ContentBlockSettingsUtils.INVALID_IMAGE);
    }
    int limit = contentBlockService.getImageUploadLimit();
    // Four characters of the encoded content hold three bytes of the image:
    // a content that cannot fit is not decoded
    if (limit > 0 && data.length() / 4d * 3d > limit * 1024d * 1024d + 3) {
      throw new IllegalArgumentException(ContentBlockService.IMAGE_TOO_LARGE);
    }
    byte[] bytes;
    try {
      bytes = Base64.getDecoder().decode(data);
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException(ContentBlockSettingsUtils.INVALID_IMAGE, e);
    }
    if (limit > 0 && bytes.length > limit * 1024d * 1024d) {
      throw new IllegalArgumentException(ContentBlockService.IMAGE_TOO_LARGE);
    }
    File file = newTemporaryFile(temporaryFiles);
    Files.write(file.toPath(), bytes);
    String imageType = ContentBlockImageUtils.getImageType(file, mimeType);
    if (!ContentBlockImageUtils.isDeclaredType(imageType, mimeType)) {
      throw new IllegalArgumentException(ContentBlockService.INVALID_IMAGE_TYPE);
    }
    String fileName = image.get(FILE_NAME) instanceof String name && StringUtils.isNotBlank(name) ? name : id;
    try {
      uploadService.validate(fileName, mimeType, file);
    } catch (Exception e) {
      throw new IllegalArgumentException(ContentBlockSettingsUtils.INVALID_IMAGE, e);
    }
    return toUpload(id, fileName, mimeType, file);
  }

  private UploadResource copyVideo(String sourceName,
                                   List<String> sourceFileIds,
                                   Object fileId,
                                   String id,
                                   List<File> temporaryFiles) throws IOException {
    if (!(fileId instanceof String sourceFileId) || !sourceFileIds.contains(sourceFileId)) {
      return null;
    }
    FileItem video;
    try {
      video = fileService.getFile(Long.parseLong(sourceFileId));
    } catch (Exception e) {
      LOG.warn("The video {} of block {} is not read, its copy has none", sourceFileId, sourceName, e);
      return null;
    }
    if (video == null || video.getFileInfo() == null) {
      return null;
    }
    File file = newTemporaryFile(temporaryFiles);
    try (InputStream content = video.getAsStream()) {
      Files.copy(content, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }
    int limit = contentBlockService.getVideoUploadLimit();
    String mimeType = video.getFileInfo().getMimetype();
    if (limit > 0 && file.length() > limit * 1024d * 1024d
        || !ContentBlockVideoUtils.isDeclaredType(ContentBlockVideoUtils.getVideoType(file), mimeType)) {
      return null;
    }
    return toUpload(id, StringUtils.defaultIfBlank(video.getFileInfo().getName(), id), mimeType, file);
  }

  private UploadResource toUpload(String id, String fileName, String mimeType, File file) {
    UploadResource upload = new UploadResource(id);
    upload.setFileName(fileName);
    upload.setMimeType(mimeType);
    upload.setStatus(UploadResource.UPLOADED_STATUS);
    upload.setStoreLocation(file.getAbsolutePath());
    return upload;
  }

  private File newTemporaryFile(List<File> temporaryFiles) throws IOException {
    File file = ContentBlockImageUtils.createOwnerOnlyTempFile("content-block-copy", ".tmp");
    temporaryFiles.add(file);
    return file;
  }

  private void delete(File file) {
    try {
      Files.deleteIfExists(file.toPath());
    } catch (IOException e) {
      LOG.warn("Temporary file {} of a copied block not deleted", file, e);
    }
  }

}
