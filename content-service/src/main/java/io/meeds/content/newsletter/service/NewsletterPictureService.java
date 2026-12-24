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
package io.meeds.content.newsletter.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.List;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.file.model.FileItem;
import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.commons.file.services.FileStorageException;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.web.security.security.SecureRandomService;

import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.layout.model.EmailPicture;

/**
 * A campaign's own copies of the pictures it shows, each served with no
 * sign-in at an address signed with the campaign's secret.
 */
@Service
@Profile("layout")
public class NewsletterPictureService {

  public static final String        FILE_NAMESPACE = "newsletter";

  /** Where a copy is served, followed by its token */
  public static final String        PICTURE_PATH   = "/content/rest/newsletters/p/"; // NOSONAR the platform's own address

  private static final Log          LOG            = ExoLogger.getLogger(NewsletterPictureService.class);

  private static final String       PURPOSE        = "picture";

  private static final String       ALGORITHM      = "HmacSHA256";

  private static final int          SECRET_BYTES   = 32;

  @Autowired
  private FileService               fileService;

  @Autowired
  private SecureRandomService       secureRandomService;

  @Autowired
  private NewsletterCampaignStorage newsletterCampaignStorage;

  /**
   * @return a new secret of 256 random bits
   */
  public String newSecret() {
    byte[] secret = new byte[SECRET_BYTES];
    secureRandomService.getSecureRandom().nextBytes(secret);
    return encode(secret);
  }

  /**
   * Copies pictures, one read at a time. One that can't be read has no copy;
   * a copy that can't be written leaves none.
   *
   * @return           the copies' file ids, in the pictures' order, null for a
   *                   picture that can't be read
   * @throws Exception when a copy can't be written
   */
  public List<Long> copyPictures(List<EmailPicture> pictures) throws Exception { // NOSONAR FileItem declares it
    List<Long> fileIds = new ArrayList<>();
    try {
      for (EmailPicture picture : pictures) {
        byte[] content = readContent(picture);
        fileIds.add(content == null ? null : writeCopy(picture, content));
      }
      return fileIds;
    } catch (Exception e) {
      deleteCopies(fileIds);
      throw e;
    }
  }

  private long writeCopy(EmailPicture picture, byte[] content) throws Exception {
    FileItem copy = fileService.writeFile(new FileItem(null,
                                                       picture.reference(),
                                                       picture.mimeType(),
                                                       FILE_NAMESPACE,
                                                       content.length,
                                                       new Date(),
                                                       null,
                                                       false,
                                                       new ByteArrayInputStream(content)));
    return copy.getFileInfo().getId();
  }

  private byte[] readContent(EmailPicture picture) {
    try (InputStream content = picture.source().open()) {
      return content.readAllBytes();
    } catch (IOException | RuntimeException e) {
      LOG.warn("A picture of a newsletter can't be read, it is left out of the email", e);
      return null; // NOSONAR no content, not an empty one
    }
  }

  public void deleteCopies(List<Long> fileIds) {
    for (Long fileId : fileIds) {
      if (fileId == null) {
        continue;
      }
      try {
        fileService.deleteFile(fileId);
      } catch (RuntimeException e) {
        LOG.warn("The copy {} of a newsletter's picture can't be deleted", fileId, e);
      }
    }
  }

  /**
   * @return the path a campaign's copy is served at
   */
  public String getPath(long campaignId, String secret, long fileId) {
    String payload = campaignId + ":" + fileId;
    return PICTURE_PATH + encode(payload.getBytes(StandardCharsets.UTF_8)) + "." + encode(sign(secret, payload));
  }

  /**
   * @param  token                   the end of a copy's path
   * @return                         the copy
   * @throws ObjectNotFoundException for a token this service did not make, and
   *                                   for a campaign that is neither being sent
   *                                   nor sent
   * @throws FileStorageException    when the copy can't be read
   */
  public FileItem getPicture(String token) throws ObjectNotFoundException, FileStorageException {
    String[] parts = StringUtils.split(StringUtils.defaultString(token), '.');
    if (parts.length != 2) {
      throw notFound();
    }
    String payload;
    byte[] signature;
    long campaignId;
    long fileId;
    try {
      payload = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
      signature = Base64.getUrlDecoder().decode(parts[1]);
      campaignId = Long.parseLong(StringUtils.substringBefore(payload, ":"));
      fileId = Long.parseLong(StringUtils.substringAfter(payload, ":"));
    } catch (IllegalArgumentException _) {
      throw notFound();
    }
    String secret = newsletterCampaignStorage.getPicturesSecret(campaignId);
    if (StringUtils.isBlank(secret)
        || !MessageDigest.isEqual(sign(secret, payload), signature)
        || !newsletterCampaignStorage.hasPicture(campaignId, fileId)) {
      throw notFound();
    }
    FileItem file = fileService.getFile(fileId);
    if (file == null) {
      throw notFound();
    }
    return file;
  }

  private static byte[] sign(String secret, String payload) {
    try {
      Mac mac = Mac.getInstance(ALGORITHM);
      mac.init(new SecretKeySpec(Base64.getUrlDecoder().decode(secret), ALGORITHM));
      return mac.doFinal((payload + ":" + PURPOSE).getBytes(StandardCharsets.UTF_8));
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("A newsletter's picture address can't be signed", e);
    }
  }

  private static String encode(byte[] bytes) {
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  private static ObjectNotFoundException notFound() {
    return new ObjectNotFoundException("No newsletter picture has that address");
  }

}
