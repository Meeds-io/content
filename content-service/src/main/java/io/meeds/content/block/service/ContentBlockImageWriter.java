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
import static io.meeds.content.block.util.ContentBlockSettingsUtils.INVALID_IMAGE;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import org.exoplatform.commons.ObjectAlreadyExistsException;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.attachment.model.ObjectAttachmentDetail;
import org.exoplatform.social.attachment.model.ObjectAttachmentList;
import org.exoplatform.social.attachment.model.UploadedAttachmentDetail;
import org.exoplatform.upload.UploadResource;

import io.meeds.content.block.exception.ContentBlockSaveInProgressException;

/**
 * Saves the images of a block as its attachments, around the write of its
 * row, one file at a time: a new attachment commits its own transaction (it
 * restarts the caller's), so the images can't be written with the row, and
 * replacing the whole list of the block's attachments would remove a file
 * another save of the block has just attached. The new images are attached
 * before the row is written; once it is written, a file the stored row does
 * not name is removed when it is older than
 * {@code content.block.images.unusedDelay} seconds, so that a file another
 * save attached and has not named yet is kept.
 */
@Component
public class ContentBlockImageWriter {

  private static final Log                                LOG   = ExoLogger.getLogger(ContentBlockImageWriter.class);

  /**
   * One lock per block, held in the map while a save holds or waits for it
   * and removed when none does
   */
  private final Map<String, ContentBlockLock> locks = new ConcurrentHashMap<>();

  @Autowired
  private AttachmentService attachmentService;

  /** How long, in seconds, a file no setting names is kept */
  @Value("${content.block.images.unusedDelay:600}")
  private long              unusedDelay;

  /** How long, in seconds, a save waits for another save of its block */
  @Value("${content.block.images.lockTimeout:30}")
  private long              lockTimeout;

  /**
   * Takes the lock the saves of one block take on this server, from the check
   * of its images to the removal of the unused ones.
   *
   * @return                                     the lock taken, to release
   *                                               with
   *                                               {@link ContentBlockLock#unlock()}
   * @throws ContentBlockSaveInProgressException when another save of the
   *                                               block holds it longer than
   *                                               the timeout
   */
  public ContentBlockLock lock(String name) throws ContentBlockSaveInProgressException {
    // The count of saves holding or waiting for the lock is changed in the
    // map's compute of the block, which is atomic per block
    ContentBlockLock blockLock = locks.compute(name, (key, current) -> {
      ContentBlockLock value = current == null ? new ContentBlockLock(key, this::release) : current;
      value.addUser();
      return value;
    });
    try {
      if (blockLock.tryLock(lockTimeout, TimeUnit.SECONDS)) {
        return blockLock;
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
    release(blockLock);
    throw new ContentBlockSaveInProgressException(name);
  }

  /**
   * Attaches each new image to the block and replaces its upload id in the
   * settings by the file id it is stored under. No stored attachment is
   * changed.
   *
   * @param  name                     the block name
   * @param  images                   the images of the settings, checked by
   *                                    the caller
   * @param  uploads                  the upload of each new image, by upload
   *                                    id, checked by the caller
   * @param  userIdentityId           the writer's social identity id
   * @throws IllegalArgumentException with
   *                                    {@link io.meeds.content.block.util.ContentBlockSettingsUtils#INVALID_IMAGE}
   *                                    when an upload is stored under no file
   */
  public void attachNewImages(String name,
                              List<Map<String, Object>> images,
                              Map<String, UploadResource> uploads,
                              long userIdentityId) throws ObjectNotFoundException {
    for (Map<String, Object> image : images) {
      String uploadId = (String) image.get(IMAGE_UPLOAD_ID);
      if (uploadId == null) {
        continue;
      }
      UploadedAttachmentDetail detail = new UploadedAttachmentDetail(null,
                                                                     uploads.get(uploadId),
                                                                     (String) image.get(IMAGE_ALT_TEXT),
                                                                     null,
                                                                     null,
                                                                     null);
      try {
        attachmentService.saveAttachment(detail, ContentBlockService.CONTENT_TYPE, name, null, userIdentityId);
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      } catch (ObjectAlreadyExistsException e) {
        throw new IllegalStateException("Upload " + uploadId + " of block " + name + " is already attached", e);
      }
      if (StringUtils.isBlank(detail.getId())) {
        LOG.debug("The upload {} of block {} is stored under no file", uploadId, name);
        throw new IllegalArgumentException(INVALID_IMAGE);
      }
      image.remove(IMAGE_UPLOAD_ID);
      image.put(IMAGE_FILE_ID, detail.getId());
    }
  }

  /**
   * Writes the alternative text the stored row gives each file, and removes
   * the files it does not name that are older than the delay. Called once
   * the row is written: a failure is logged, a later save does what this one
   * left.
   *
   * @param name           the block name
   * @param images         the images of the stored row
   * @param userIdentityId the writer's social identity id
   */
  public void detachUnusedImages(String name, List<Map<String, Object>> images, long userIdentityId) {
    Map<String, String> altTexts = new LinkedHashMap<>();
    images.stream()
          .filter(image -> image.get(IMAGE_FILE_ID) != null)
          .forEach(image -> altTexts.putIfAbsent((String) image.get(IMAGE_FILE_ID), (String) image.get(IMAGE_ALT_TEXT)));
    long unusedBefore = System.currentTimeMillis() - unusedDelay * 1000;
    for (ObjectAttachmentDetail stored : getStoredAttachments(name)) {
      try {
        if (altTexts.containsKey(stored.getId())) {
          String altText = altTexts.get(stored.getId());
          if (!Objects.equals(StringUtils.defaultIfBlank(stored.getAltText(), null), altText)) {
            attachmentService.saveAttachment(new UploadedAttachmentDetail(stored.getId(),
                                                                          null,
                                                                          altText,
                                                                          stored.getFormat(),
                                                                          stored.getLinkUrl(),
                                                                          stored.getLinkTarget(),
                                                                          stored.getOrientation(),
                                                                          stored.getFrame()),
                                             ContentBlockService.CONTENT_TYPE,
                                             name,
                                             null,
                                             userIdentityId);
          }
        } else if (stored.getUpdated() <= unusedBefore) {
          attachmentService.deleteAttachment(ContentBlockService.CONTENT_TYPE, name, stored.getId());
        }
      } catch (Exception e) {
        LOG.warn("The file {} of block {} isn't updated, a later save will", stored.getId(), name, e);
      }
    }
  }

  private List<ObjectAttachmentDetail> getStoredAttachments(String name) {
    ObjectAttachmentList list = attachmentService.getAttachments(ContentBlockService.CONTENT_TYPE, name);
    return list == null || list.getAttachments() == null ? List.of() : list.getAttachments();
  }

  private void release(ContentBlockLock blockLock) {
    locks.computeIfPresent(blockLock.getName(), (key, current) -> current.removeUser() == 0 ? null : current);
  }

}
