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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.attachment.model.ObjectAttachmentList;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.upload.UploadResource;
import org.exoplatform.upload.UploadService;

import io.meeds.content.block.constant.ContentBlockScope;
import io.meeds.content.block.exception.ContentBlockSaveInProgressException;
import io.meeds.content.block.model.ContentBlock;
import io.meeds.content.block.model.ContentBlockSchema;
import io.meeds.content.block.model.ContentBlockView;
import io.meeds.content.block.model.SiteConsentItems;
import io.meeds.content.block.plugin.CookieConsentBlockTypePlugin;
import io.meeds.content.block.storage.ContentBlockStorage;
import io.meeds.content.block.util.ContentBlockImageUtils;
import io.meeds.content.block.util.ContentBlockVideoUtils;
import io.meeds.content.block.util.ContentBlockSettingsUtils;
import io.meeds.social.cms.service.CMSService;
import io.meeds.social.util.JsonUtils;

/**
 * The settings of the page builder applications kept as blocks.
 * {@link #saveBlock(String, Map, Identity)},
 * {@link #writeCopiedBlock(String, Map, Map, long)} and
 * {@link #initBlock(String, String)} must not be called inside a
 * transaction. The write of a save or of a copy would join it, and the cache eviction and
 * the listeners that follow would run before the commit. The insert of a
 * first render would be refused by the engine at the caller's flush or
 * commit, past the point where this service reads the block another render
 * created.
 */
@Service
public class ContentBlockService {

  /**
   * The type of the CMS setting that binds a block to the page of its window
   */
  public static final String       CONTENT_TYPE         = "contentBlock";

  public static final String       BLOCK_CREATED_EVENT  = "content.block.created";

  public static final String       BLOCK_UPDATED_EVENT  = "content.block.updated";

  public static final String       UNKNOWN_TYPE         = "contentBlock.error.unknownType";

  public static final String       IMAGE_TOO_LARGE      = "contentBlock.error.imageTooLarge";

  public static final String       INVALID_IMAGE_TYPE   = "contentBlock.error.invalidImageType";

  public static final String       VIDEO_TOO_LARGE      = "contentBlock.error.videoTooLarge";

  public static final String       INVALID_VIDEO_TYPE   = "contentBlock.error.invalidVideoType";

  private static final String      BLOCK_NOT_FOUND      = "Block %s not found";

  private static final String      BLOCK_NOT_EDITABLE   = "Block %s isn't editable by user %s";

  private static final Log         LOG                  = ExoLogger.getLogger(ContentBlockService.class);

  @Autowired
  private ContentBlockStorage      contentBlockStorage;

  @Autowired
  private ContentBlockWriter       contentBlockWriter;

  @Autowired
  private ContentBlockImageWriter  contentBlockImageWriter;

  @Autowired
  private ContentBlockTypeRegistry contentBlockTypeRegistry;

  @Autowired
  private CMSService               cmsService;

  @Autowired
  private ContentBlockSiteService  contentBlockSiteService;

  @Autowired
  private ConsentEmbeddedContentService consentEmbeddedContentService;

  @Autowired
  private LocaleConfigService      localeConfigService;

  @Autowired
  private ListenerService          listenerService;

  @Autowired
  private AttachmentService        attachmentService;

  @Autowired
  private UploadService            uploadService;

  @Autowired
  private IdentityManager          identityManager;

  /** The largest image a block accepts, in megabytes */
  @Value("${exo.uploadLimit:10}")
  private int                      imageUploadLimit;

  /**
   * The largest video a block accepts, in megabytes. The platform's upload
   * limit applies first, while the file is received.
   */
  @Value("${content.block.video.uploadLimit:200}")
  private int                      videoUploadLimit;

  /**
   * @return the stored block, null when no block has this name. No right is
   *         checked.
   */
  public ContentBlock getBlock(String name) {
    return StringUtils.isBlank(name) ? null : contentBlockStorage.getBlock(name);
  }

  /**
   * Creates the block of a window bound to a page, with no settings, when it
   * does not exist yet. The page it is bound to is the one recorded for its
   * name by {@link CMSService#saveSettingName}.
   *
   * @param  name                     the block name: the window's setting
   *                                    name
   * @param  type                     the block type
   * @throws IllegalArgumentException when no application declares the type
   */
  public void initBlock(String name, String type) {
    initBlock(name, type, null);
  }

  /**
   * Creates the block of a window, with no settings, when it does not exist
   * yet: a block of the site whose layout holds the window, else a block bound
   * to the page recorded for its name by {@link CMSService#saveSettingName}.
   *
   * @param  name                     the block name: the window's setting
   *                                    name
   * @param  type                     the block type
   * @param  site                     the live site whose layout holds the
   *                                    window, null for a window of a page
   * @throws IllegalArgumentException when no application declares the type
   */
  public void initBlock(String name, String type, SiteKey site) {
    if (StringUtils.isBlank(name)) {
      throw new IllegalArgumentException("name is mandatory");
    } else if (contentBlockTypeRegistry.getSchema(type) == null) {
      throw new IllegalArgumentException(UNKNOWN_TYPE);
    } else if (contentBlockStorage.getBlock(name) == null) {
      try {
        ContentBlock block = site == null ? contentBlockStorage.createBlock(name, type, ContentBlockScope.PAGE, null)
                                          : contentBlockStorage.createBlock(name,
                                                                            type,
                                                                            ContentBlockScope.SITE,
                                                                            site.getTypeName(),
                                                                            site.getName(),
                                                                            null);
        broadcast(BLOCK_CREATED_EVENT, null, block);
      } catch (DataAccessException e) {
        // Two first renders of the same window: when the other one created
        // the block, the engine refused this one on the name's uniqueness
        contentBlockStorage.evictBlock(name);
        if (contentBlockStorage.getBlock(name) == null) {
          throw e;
        }
        LOG.debug("Block {} already created", name, e);
      }
    }
  }

  /**
   * Gives the site of a block the property it gives it, such as its cookie
   * consent rules: the window may have been published before its first render
   * created the block. Not called for a copy until its content is imported: its
   * site keeps the property it was copied with meanwhile.
   *
   * @param name the block name
   */
  public void updateSiteProperty(String name) {
    contentBlockSiteService.updateSiteProperty(getBlock(name));
  }

  /**
   * @param  name                    the block name
   * @param  language                the language to read the texts in,
   *                                   null for the platform's default one
   * @param  identity                the reader, null when anonymous
   * @return                         the block with one value per text, in
   *                                 the language asked, else the platform's
   *                                 default one, else the first one stored
   * @throws ObjectNotFoundException when the block does not exist or the
   *                                   reader may not view it
   */
  public ContentBlockView getBlockView(String name, String language, Identity identity) throws ObjectNotFoundException {
    ContentBlock block = getViewableBlock(name, identity);
    ContentBlockSchema schema = getSchema(block);
    Map<String, Object> settings = ContentBlockSettingsUtils.resolve(schema, parseSettings(block), getLanguages(language));
    return new ContentBlockView(block.name(), block.type(), block.scope(), settings, hasEditPermission(block, identity), toMillis(block));
  }

  /**
   * @param  name                    the block name
   * @param  identity                the reader
   * @return                         the block as stored, with every language
   *                                 of each text, each HTML text sanitized
   * @throws ObjectNotFoundException when the block does not exist or the
   *                                   reader may not view it
   * @throws IllegalAccessException  when the reader may view the block and
   *                                   may not edit it
   */
  public ContentBlockView getBlockForEdit(String name, Identity identity) throws ObjectNotFoundException,
                                                                          IllegalAccessException {
    ContentBlock block = getEditableBlock(name, identity);
    Map<String, Object> settings = ContentBlockSettingsUtils.sanitize(getSchema(block), parseSettings(block));
    return new ContentBlockView(block.name(), block.type(), block.scope(), settings, true, toMillis(block));
  }

  /**
   * Validates the settings against the schema of the block's type and
   * stores them. Every write a person asks for goes through this method;
   * the content a copied window starts with is stored by
   * {@link #writeCopiedBlock(String, Map, Map, long)}.
   *
   * @param  name                     the block name
   * @param  settings                 the settings to store, with every
   *                                    language of each text
   * @param  identity                 the writer
   * @return                          the block as stored
   * @throws ObjectNotFoundException  when the block does not exist or the
   *                                    writer may not view it
   * @throws IllegalAccessException   when the writer may view the block and
   *                                    may not edit it
   * @throws IllegalArgumentException with a message code, when the settings
   *                                    are not the ones the type accepts
   * @throws ContentBlockSaveInProgressException when another save of a block
   *                                               with images holds it
   *                                               longer than the timeout
   */
  public ContentBlockView saveBlock(String name, Map<String, Object> settings, Identity identity) throws ObjectNotFoundException,
                                                                                                 IllegalAccessException,
                                                                                                 ContentBlockSaveInProgressException {
    ContentBlock block = getEditableBlock(name, identity);
    ContentBlockSchema schema = getSchema(block);
    Map<String, Object> validSettings = ContentBlockSettingsUtils.validate(schema, settings);
    List<Map<String, Object>> images = ContentBlockSettingsUtils.getImages(schema, validSettings);
    List<Map<String, Object>> videos = ContentBlockSettingsUtils.getVideos(schema, validSettings);
    ContentBlock savedBlock;
    if (images.isEmpty() && videos.isEmpty() && attachmentService.getAttachmentFileIds(CONTENT_TYPE, block.name()).isEmpty()) {
      // A block that rules its site, such as a Language Switcher, is written with
      // the property it gives the site
      savedBlock = contentBlockSiteService.writeWithSiteProperty(block, validSettings);
      if (savedBlock == null) {
        savedBlock = writeRow(block.name(), validSettings);
      }
    } else {
      savedBlock = writeWithFiles(block.name(), schema, validSettings, images, videos, identity);
    }
    if (savedBlock == null) {
      throw new ObjectNotFoundException(String.format(BLOCK_NOT_FOUND, name));
    }
    broadcast(BLOCK_UPDATED_EVENT, identity.getUserId(), savedBlock);
    return new ContentBlockView(savedBlock.name(), savedBlock.type(), savedBlock.scope(), validSettings, true, toMillis(savedBlock));
  }

  /**
   * @param  name                    the name of a Cookie Consent
   * @param  identity                the user who edits it
   * @return                         what its categories can cover, but for the
   *                                 scripts
   * @throws ObjectNotFoundException when no Cookie Consent the user may view has
   *                                   this name
   * @throws IllegalAccessException  when the user may not edit it
   */
  public SiteConsentItems getConsentItems(String name, Identity identity) throws ObjectNotFoundException, IllegalAccessException {
    ContentBlock block = getEditableBlock(name, identity);
    if (!CookieConsentBlockTypePlugin.TYPE.equals(block.type())) {
      throw new ObjectNotFoundException(String.format(BLOCK_NOT_FOUND, name));
    }
    return new SiteConsentItems(block.siteType(), block.siteName(), consentEmbeddedContentService.getEmbeddedContents());
  }

  /**
   * @param  name the block name
   * @return      the settings of the block as stored, with every language of
   *              each text; null when the block does not exist or its type
   *              is not declared anymore. No right is checked.
   */
  public Map<String, Object> getStoredSettings(String name) {
    ContentBlock block = getBlock(name);
    return block == null || contentBlockTypeRegistry.getSchema(block.type()) == null ? null : parseSettings(block);
  }

  /**
   * @param  type a block type
   * @return      its schema, null when no application declares the type
   */
  public ContentBlockSchema getSchema(String type) {
    return contentBlockTypeRegistry.getSchema(type);
  }

  /**
   * @param  name the name of a block bound to a page
   * @return      the reference of that page, a draft page being the page it
   *              is the draft of; null when the block is bound to none
   */
  public String getPageReference(String name) {
    ContentBlock block = getBlock(name);
    if (block == null || !isBoundToPage(block)) {
      return null;
    }
    String pageReference = cmsService.getSetting(CONTENT_TYPE, block.name()).getPageReference();
    return StringUtils.substringBefore(pageReference, "_draft_");
  }

  /**
   * Stores the settings of a block created from a copy: the content a
   * window received from the window it was copied from. No writer is
   * checked, the copy being made at the first render of the window by
   * whoever renders it: its caller validated the settings against the
   * block's schema and checked each file as an upload is. A block that
   * already holds settings or files is refused, among the writes of this
   * server: as for a save, nothing orders two writes that two servers of a
   * cluster receive at once.
   *
   * @param  name           the block name
   * @param  settings       the validated settings, each image and video
   *                          naming one of the files
   * @param  files          the checked file of each image and video, by the
   *                          upload id the settings name it with
   * @param  userIdentityId the social identity id the files are stored
   *                          under
   */
  public void writeCopiedBlock(String name,
                               Map<String, Object> settings,
                               Map<String, UploadResource> files,
                               long userIdentityId) throws ObjectNotFoundException, ContentBlockSaveInProgressException {
    ContentBlock block = getBlock(name);
    if (block == null) {
      throw new ObjectNotFoundException(String.format(BLOCK_NOT_FOUND, name));
    }
    ContentBlockSchema schema = getSchema(block);
    List<Map<String, Object>> blockFiles = new ArrayList<>(ContentBlockSettingsUtils.getImages(schema, settings));
    blockFiles.addAll(ContentBlockSettingsUtils.getVideos(schema, settings));
    if (blockFiles.stream().anyMatch(file -> !isCopiedFile(file, files))) {
      // A copy holds its own files: it names none of another block
      throw new IllegalArgumentException(ContentBlockSettingsUtils.INVALID_IMAGE);
    }
    ContentBlock savedBlock;
    ContentBlockLock lock = contentBlockImageWriter.lock(name);
    try {
      // A copy is given its content once, while it holds none: the first
      // render of a window is not its only one
      if (!parseSettings(getBlock(name)).isEmpty()
          || !attachmentService.getAttachmentFileIds(CONTENT_TYPE, name).isEmpty()) {
        throw new IllegalStateException(String.format("Block %s already holds a content", name));
      }
      savedBlock = null;
      try {
        if (!blockFiles.isEmpty()) {
          contentBlockImageWriter.attachNewImages(name, blockFiles, files, userIdentityId);
        }
        savedBlock = writeRow(name, settings);
      } finally {
        if (savedBlock == null && !blockFiles.isEmpty()) {
          // The block held no file: the ones this copy attached are not
          // kept without the settings that name them, whatever stopped the
          // write, its block being removed meanwhile included
          detachFiles(name);
        }
      }
    } finally {
      lock.unlock();
    }
    if (savedBlock != null) {
      broadcast(BLOCK_UPDATED_EVENT, null, savedBlock);
      contentBlockSiteService.updateSiteProperty(savedBlock);
    }
  }

  public boolean hasAccessPermission(String name, Identity identity) {
    ContentBlock block = getBlock(name);
    return block != null && hasAccessPermission(block, identity);
  }

  public boolean hasEditPermission(String name, Identity identity) {
    ContentBlock block = getBlock(name);
    return block != null && hasEditPermission(block, identity);
  }

  /**
   * @return true when anyone may view the block, without signing in: a block
   *         bound to a page of a portal or group site whose first access
   *         permission is Everyone
   */
  public boolean isPublic(String name) {
    ContentBlock block = getBlock(name);
    if (block == null || !isBoundToPage(block)) {
      return false;
    }
    String pageReference = cmsService.getSetting(CONTENT_TYPE, block.name()).getPageReference();
    String siteType = StringUtils.substringBefore(pageReference, "::");
    return ("portal".equals(siteType) || "group".equals(siteType)) && hasAccessPermission(block, null);
  }

  /**
   * @return the largest image a block keeps, in megabytes: the platform's
   *         upload limit; 0 when it sets none, which a value under 1 means
   */
  public int getImageUploadLimit() {
    return Math.max(imageUploadLimit, 0);
  }

  /**
   * @return the largest video a block keeps, in megabytes: the smaller of the
   *         blocks' video limit and of the platform's upload limit, which
   *         refuses a larger file while it is received; 0 when neither sets
   *         one, which a value under 1 means
   */
  public int getVideoUploadLimit() {
    if (videoUploadLimit <= 0) {
      return getImageUploadLimit();
    }
    return imageUploadLimit > 0 ? Math.min(videoUploadLimit, imageUploadLimit) : videoUploadLimit;
  }

  private boolean isCopiedFile(Map<String, Object> file, Map<String, UploadResource> files) {
    return file.get(ContentBlockSettingsUtils.IMAGE_UPLOAD_ID) instanceof String uploadId && files.containsKey(uploadId);
  }

  private void detachFiles(String name) {
    for (String fileId : attachmentService.getAttachmentFileIds(CONTENT_TYPE, name)) {
      try {
        attachmentService.deleteAttachment(CONTENT_TYPE, name, fileId);
      } catch (Exception e) {
        LOG.warn("The file {} of block {} is not removed, the block is not given a content anymore", fileId, name, e);
      }
    }
  }

  private ContentBlock writeRow(String name, Map<String, Object> settings) {
    try {
      return contentBlockWriter.write(name, JsonUtils.toJsonString(settings));
    } finally {
      contentBlockStorage.evictBlock(name);
    }
  }

  private ContentBlock writeWithFiles(String name,
                                      ContentBlockSchema schema,
                                      Map<String, Object> settings,
                                      List<Map<String, Object>> images,
                                      List<Map<String, Object>> videos,
                                      Identity identity) throws ObjectNotFoundException,
                                                         ContentBlockSaveInProgressException {
    long userIdentityId = Long.parseLong(identityManager.getOrCreateUserIdentity(identity.getUserId()).getId());
    ContentBlockLock lock = contentBlockImageWriter.lock(name);
    try {
      List<Map<String, Object>> files = new ArrayList<>(images);
      files.addAll(videos);
      Map<String, UploadResource> uploads = checkFiles(name, images, videos, identity.getUserId());
      contentBlockImageWriter.attachNewImages(name, files, uploads, userIdentityId);
      ContentBlock savedBlock = writeRow(name, settings);
      if (savedBlock != null) {
        Map<String, Object> storedSettings = parseSettings(contentBlockStorage.getBlock(name));
        List<Map<String, Object>> storedFiles = new ArrayList<>(ContentBlockSettingsUtils.getImages(schema, storedSettings));
        storedFiles.addAll(ContentBlockSettingsUtils.getVideos(schema, storedSettings));
        contentBlockImageWriter.detachUnusedImages(name, storedFiles, userIdentityId);
      }
      return savedBlock;
    } finally {
      lock.unlock();
    }
  }

  /**
   * A kept image or video must be an attachment of the block: a file id of
   * another object gives no access to it. A new one must be an upload of the
   * writer, received, no larger than the limit of its kind, and an image or
   * a video by its first bytes, of the type its sender declared. A file is
   * named once: an image and a video never share one.
   */
  private Map<String, UploadResource> checkFiles(String name,
                                                 List<Map<String, Object>> images,
                                                 List<Map<String, Object>> videos,
                                                 String username) {
    Set<String> attachedFileIds = new HashSet<>(attachmentService.getAttachmentFileIds(CONTENT_TYPE, name));
    Map<String, String> attachedFileTypes = getAttachedFileTypes(name);
    Map<String, UploadResource> uploads = new HashMap<>();
    Set<String> imageFileIds = new HashSet<>();
    for (Map<String, Object> image : images) {
      String fileId = (String) image.get(ContentBlockSettingsUtils.IMAGE_FILE_ID);
      String uploadId = (String) image.get(ContentBlockSettingsUtils.IMAGE_UPLOAD_ID);
      if (fileId != null && (!attachedFileIds.contains(fileId) || !isOfType(attachedFileTypes.get(fileId), "image/"))) {
        LOG.debug("Block {} refused: file {} isn't one of its images", name, fileId);
        throw new IllegalArgumentException(ContentBlockSettingsUtils.INVALID_IMAGE);
      } else if (uploadId != null) {
        if (uploads.containsKey(uploadId)) {
          throw new IllegalArgumentException(ContentBlockSettingsUtils.INVALID_IMAGE);
        }
        uploads.put(uploadId, checkImageUpload(name, uploadId, username));
      } else if (fileId != null) {
        imageFileIds.add(fileId);
      }
    }
    for (Map<String, Object> video : videos) {
      String fileId = (String) video.get(ContentBlockSettingsUtils.IMAGE_FILE_ID);
      String uploadId = (String) video.get(ContentBlockSettingsUtils.IMAGE_UPLOAD_ID);
      if (fileId != null && (!attachedFileIds.contains(fileId) || imageFileIds.contains(fileId) || !isOfType(attachedFileTypes.get(fileId), "video/"))) {
        LOG.debug("Block {} refused: file {} isn't one of its videos", name, fileId);
        throw new IllegalArgumentException(ContentBlockSettingsUtils.INVALID_VIDEO);
      } else if (uploadId != null) {
        if (uploads.containsKey(uploadId)) {
          throw new IllegalArgumentException(ContentBlockSettingsUtils.INVALID_VIDEO);
        }
        uploads.put(uploadId, checkVideoUpload(name, uploadId, username));
      }
    }
    return uploads;
  }

  private UploadResource checkImageUpload(String name, String uploadId, String username) {
    UploadResource upload = getReceivedUpload(name, uploadId, username, ContentBlockSettingsUtils.INVALID_IMAGE);
    if (imageUploadLimit > 0 && upload.getUploadedSize() > imageUploadLimit * 1024d * 1024d) {
      throw new IllegalArgumentException(IMAGE_TOO_LARGE);
    }
    String imageType;
    try {
      imageType = ContentBlockImageUtils.getImageType(new File(upload.getStoreLocation()), upload.getMimeType());
    } catch (IOException e) {
      LOG.debug("Block {} refused: upload {} can't be read", name, uploadId, e);
      throw new IllegalArgumentException(ContentBlockSettingsUtils.INVALID_IMAGE);
    }
    if (!ContentBlockImageUtils.isDeclaredType(imageType, upload.getMimeType())) {
      LOG.debug("Block {} refused: upload {} of type {} isn't an image of that type", name, uploadId, upload.getMimeType());
      throw new IllegalArgumentException(INVALID_IMAGE_TYPE);
    }
    return upload;
  }

  private UploadResource checkVideoUpload(String name, String uploadId, String username) {
    UploadResource upload = getReceivedUpload(name, uploadId, username, ContentBlockSettingsUtils.INVALID_VIDEO);
    if (videoUploadLimit > 0 && upload.getUploadedSize() > videoUploadLimit * 1024d * 1024d) {
      throw new IllegalArgumentException(VIDEO_TOO_LARGE);
    }
    String videoType;
    try {
      videoType = ContentBlockVideoUtils.getVideoType(new File(upload.getStoreLocation()));
    } catch (IOException e) {
      LOG.debug("Block {} refused: upload {} can't be read", name, uploadId, e);
      throw new IllegalArgumentException(ContentBlockSettingsUtils.INVALID_VIDEO);
    }
    if (!ContentBlockVideoUtils.isDeclaredType(videoType, upload.getMimeType())) {
      LOG.debug("Block {} refused: upload {} of type {} isn't a video of that type", name, uploadId, upload.getMimeType());
      throw new IllegalArgumentException(INVALID_VIDEO_TYPE);
    }
    return upload;
  }

  private UploadResource getReceivedUpload(String name, String uploadId, String username, String messageCode) {
    UploadResource upload = uploadService.getUploadResource(uploadId, username);
    if (upload == null || upload.getStatus() != UploadResource.UPLOADED_STATUS || upload.getStoreLocation() == null) {
      LOG.debug("Block {} refused: upload {} isn't a received upload of user {}", name, uploadId, username);
      throw new IllegalArgumentException(messageCode);
    }
    return upload;
  }

  /**
   * @return the type each file attached to the block is stored under, by
   *         file id, read once for a save
   */
  private Map<String, String> getAttachedFileTypes(String name) {
    Map<String, String> types = new HashMap<>();
    ObjectAttachmentList attachments = attachmentService.getAttachments(CONTENT_TYPE, name);
    if (attachments != null && attachments.getAttachments() != null) {
      attachments.getAttachments().forEach(attachment -> types.put(attachment.getId(), attachment.getMimetype()));
    }
    return types;
  }

  /**
   * @return true when a file of the block is stored under a type of this
   *         kind ("image/", "video/"): a video field never names an image of
   *         the block, nor an image field its video, which would then be
   *         handled as an image wherever the block's images are
   */
  private boolean isOfType(String storedType, String typePrefix) {
    return StringUtils.startsWithIgnoreCase(StringUtils.trim(storedType), typePrefix);
  }

  private ContentBlock getViewableBlock(String name, Identity identity) throws ObjectNotFoundException {
    // The block is read before any right: the rights of a name that has no
    // setting can't be computed for an anonymous reader
    ContentBlock block = getBlock(name);
    if (block == null || !hasAccessPermission(block, identity)) {
      throw new ObjectNotFoundException(String.format(BLOCK_NOT_FOUND, name));
    }
    return block;
  }

  private ContentBlock getEditableBlock(String name, Identity identity) throws ObjectNotFoundException,
                                                                        IllegalAccessException {
    ContentBlock block = getViewableBlock(name, identity);
    if (!hasEditPermission(block, identity)) {
      throw new IllegalAccessException(String.format(BLOCK_NOT_EDITABLE, name, identity == null ? null : identity.getUserId()));
    }
    return block;
  }

  private boolean hasAccessPermission(ContentBlock block, Identity identity) {
    if (block.scope() == ContentBlockScope.SITE) {
      return contentBlockSiteService.hasAccessPermission(block, identity);
    }
    return isBoundToPage(block) && cmsService.hasAccessPermission(identity, CONTENT_TYPE, block.name());
  }

  private boolean hasEditPermission(ContentBlock block, Identity identity) {
    if (block.scope() == ContentBlockScope.SITE) {
      return contentBlockSiteService.hasEditPermission(block, identity);
    }
    return identity != null && isBoundToPage(block) && cmsService.hasEditPermission(identity, CONTENT_TYPE, block.name());
  }

  private boolean isBoundToPage(ContentBlock block) {
    return block.scope() == ContentBlockScope.PAGE && cmsService.getSetting(CONTENT_TYPE, block.name()) != null;
  }

  private ContentBlockSchema getSchema(ContentBlock block) throws ObjectNotFoundException {
    ContentBlockSchema schema = contentBlockTypeRegistry.getSchema(block.type());
    if (schema == null) {
      // The application that declared the type is not installed anymore
      throw new ObjectNotFoundException(String.format(BLOCK_NOT_FOUND, block.name()));
    }
    return schema;
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> parseSettings(ContentBlock block) {
    Map<String, Object> settings = JsonUtils.fromJsonString(block.settings(), LinkedHashMap.class);
    return settings == null ? new LinkedHashMap<>() : settings;
  }

  private List<String> getLanguages(String language) {
    List<String> languages = new ArrayList<>();
    if (StringUtils.isNotBlank(language)) {
      addLanguageForms(languages, language);
    }
    if (localeConfigService.getDefaultLocaleConfig() != null) {
      addLanguageForms(languages, localeConfigService.getDefaultLocaleConfig().getLocale().toLanguageTag());
    }
    return languages.stream().distinct().toList();
  }

  /**
   * A text may be stored under either form of a regional language (pt-BR,
   * pt_BR): both are read, then the language alone
   */
  private void addLanguageForms(List<String> languages, String language) {
    String normalized = language.replace('_', '-');
    languages.add(language);
    languages.add(normalized);
    languages.add(normalized.replace('-', '_'));
    languages.add(StringUtils.substringBefore(normalized, "-"));
  }

  private long toMillis(ContentBlock block) {
    return block.lastModified() == null ? 0 : block.lastModified().toEpochMilli();
  }

  private void broadcast(String eventName, String username, ContentBlock block) {
    try {
      listenerService.broadcast(eventName, username, block);
    } catch (Exception e) {
      LOG.warn("Error while broadcasting event {} for block {}", eventName, block.name(), e);
    }
  }

}
