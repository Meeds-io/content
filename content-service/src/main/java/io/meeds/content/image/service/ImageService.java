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

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.util.UUID;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;

import org.apache.commons.codec.binary.Base64;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.ObjectAlreadyExistsException;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.file.model.FileItem;
import org.exoplatform.commons.file.services.FileStorageException;
import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.container.configuration.ConfigurationManager;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.attachment.model.ObjectAttachmentDetail;
import org.exoplatform.social.attachment.model.ObjectAttachmentList;
import org.exoplatform.social.attachment.model.UploadedAttachmentDetail;
import org.exoplatform.upload.UploadResource;
import org.exoplatform.upload.UploadService;

import io.meeds.content.block.util.ContentBlockImageUtils;
import io.meeds.content.image.model.ImageInitData;
import io.meeds.content.image.util.ImagePropertiesUtils;
import io.meeds.social.cms.service.CMSService;

/**
 * Creates the CMS setting of an Image window and stores its image: the image
 * is the attachment of the setting the window's {@code name} preference
 * names.
 */
@Service
public class ImageService {

  public static final String SETTING_NAME_PREFIX = "Untitled";

  public static final String IMAGE_MIME_TYPE     = "image/png";

  private static final Log   LOG                 = ExoLogger.getLogger(ImageService.class);

  @Autowired
  private CMSService         cmsService;

  @Autowired
  private AttachmentService  attachmentService;

  @Autowired
  private ConfigurationManager configurationManager;

  @Autowired
  private FileService          fileService;

  @Autowired
  private UploadService        uploadService;

  @Value("${exo.uploadLimit:10}")
  private int                  imageUploadLimit;

  /**
   * Creates the CMS setting of an Image window, under a name no setting has,
   * keyed on the given page and space
   * 
   * @param  applicationId                the window's id
   * @param  pageReference                the page the setting is keyed on
   * @param  spaceId                      the space the setting is keyed on
   * @param  identityId                   the social identity id of the user
   *                                        creating it
   * @return                              the created setting's name
   * @throws ObjectAlreadyExistsException when the name was taken in the
   *                                        meantime
   */
  public String createImageSetting(long applicationId,
                                   String pageReference,
                                   long spaceId,
                                   long identityId) throws ObjectAlreadyExistsException {
    String name;
    do {
      name = SETTING_NAME_PREFIX + "-" + applicationId + "-" + UUID.randomUUID();
    } while (cmsService.isSettingNameExists(OBJECT_TYPE, name));
    createImageSetting(name, pageReference, spaceId, identityId);
    return name;
  }

  /**
   * Creates an image setting under a name its caller chose
   *
   * @param  settingName                  the setting's name
   * @param  pageReference                the page the setting is keyed on
   * @param  spaceId                      the space the setting is keyed on
   * @param  identityId                   the social identity id of the user
   *                                        creating it
   * @throws ObjectAlreadyExistsException when a setting holds the name
   */
  public void createImageSetting(String settingName,
                                 String pageReference,
                                 long spaceId,
                                 long identityId) throws ObjectAlreadyExistsException {
    cmsService.saveSettingName(OBJECT_TYPE, settingName, pageReference, spaceId, identityId);
  }

  /**
   * Deletes an image setting with its image, for one who may edit it: the
   * attached files, then the setting.
   *
   * @param  settingName             the image setting's name
   * @param  identity                the user deleting it
   * @throws ObjectNotFoundException when no setting has that name
   * @throws IllegalAccessException  when the user may not edit the setting
   */
  public void deleteImage(String settingName, Identity identity) throws ObjectNotFoundException, IllegalAccessException {
    if (!cmsService.isSettingNameExists(OBJECT_TYPE, settingName)) {
      throw new ObjectNotFoundException(String.format("Image setting %s doesn't exist", settingName));
    } else if (!cmsService.hasEditPermission(identity, OBJECT_TYPE, settingName)) {
      throw new IllegalAccessException(String.format("Image setting %s isn't editable by the user", settingName));
    }
    attachmentService.deleteAttachments(OBJECT_TYPE, settingName);
    cmsService.deleteSetting(identity, OBJECT_TYPE, settingName);
  }

  /**
   * Copies the image of a setting to another one
   * 
   * @param sourceSettingName the setting holding the image
   * @param settingName       the setting receiving its copy
   * @param identityId        the social identity id of the user copying it
   */
  public void copyImage(String sourceSettingName, String settingName, long identityId) {
    attachmentService.copyAttachments(OBJECT_TYPE, sourceSettingName, OBJECT_TYPE, settingName, null, identityId);
  }

  /**
   * @param  settingName            the image setting's name
   * @param  identity               the user reading it
   * @return                        its image with its display properties, null
   *                                when no setting has that name or it holds
   *                                no image
   * @throws IllegalAccessException when the user may not read the setting
   */
  public ObjectAttachmentDetail getImage(String settingName, Identity identity) throws IllegalAccessException {
    if (!cmsService.isSettingNameExists(OBJECT_TYPE, settingName)) {
      return null;
    } else if (!cmsService.hasAccessPermission(identity, OBJECT_TYPE, settingName)) {
      throw new IllegalAccessException(String.format("Image setting %s isn't readable by the user", settingName));
    }
    ObjectAttachmentList attachments = attachmentService.getAttachments(OBJECT_TYPE, settingName);
    return attachments == null || CollectionUtils.isEmpty(attachments.getAttachments()) ? null
                                                                                      : attachments.getAttachments().getFirst();
  }

  /**
   * Exports the image of a setting as a copied window carries it in its
   * {@code data.init} preference: the picture, Base64 encoded, with its
   * display properties
   *
   * @param  settingName the image setting's name
   * @return                      the {@code data.init} content, null when
   *                              the setting holds no image
   * @throws FileStorageException when the image's file cannot be read
   */
  public String exportImage(String settingName) throws FileStorageException {
    ObjectAttachmentList attachments = attachmentService.getAttachments(OBJECT_TYPE, settingName);
    if (attachments == null || CollectionUtils.isEmpty(attachments.getAttachments())) {
      return null;
    }
    ObjectAttachmentDetail attachment = attachments.getAttachments().getFirst();
    FileItem file = StringUtils.isNumeric(attachment.getId()) ? fileService.getFile(Long.parseLong(attachment.getId())) : null;
    if (file == null) {
      return null;
    }
    return ImagePropertiesUtils.toInitData(Base64.encodeBase64String(file.getAsByte()), attachment);
  }

  /**
   * Stores an image given as a window's {@code data.init} preference carries
   * it, as the image of a setting: a JSON object holding the picture, Base64
   * encoded, and its display properties, of which those that do not follow
   * the Image's rules are left out, or the bare Base64 content of the
   * picture. Content that cannot be read imports nothing, and so does a
   * picture over the upload limit, of a type other than PNG, JPEG, GIF and
   * WebP, or that the upload validation refuses; the picture is stored with
   * the type its first bytes show
   * 
   * @param  settingName                  the setting receiving the image
   * @param  imageContent                 the window's {@code data.init}
   * @param  identityId                   the social identity id of the user
   *                                        storing it
   * @throws IOException                  when the content cannot be
   *                                        written to a temporary file, or
   *                                        stored
   * @throws ObjectAlreadyExistsException when the attachment exists
   * @throws ObjectNotFoundException      when the setting is not found
   */
  public void importImage(String settingName, String imageContent, long identityId) throws IOException,
                                                                                     ObjectAlreadyExistsException,
                                                                                     ObjectNotFoundException {
    ImageInitData data = ImagePropertiesUtils.parseInitData(imageContent);
    if (data == null) {
      LOG.debug("No image to import into setting {}: its data can't be read", settingName);
      return;
    }
    File tempFile = ContentBlockImageUtils.createOwnerOnlyTempFile("image", null);
    try {
      String imageType = writePicture(data, tempFile);
      if (imageType == null) {
        LOG.debug("No image to import into setting {}: its picture is not an image the upload accepts", settingName);
        return;
      }
      importImageFile(settingName, tempFile.getAbsolutePath(), toFileName(imageType), identityId, imageType, data);
    } finally {
      deleteTemporaryFile(tempFile);
    }
  }

  /**
   * @param  imageContent a window's {@code data.init}, as
   *                        {@link #importImage(String, String, long)} takes
   *                        it
   * @return              whether its import would store a picture
   * @throws IOException  when the picture cannot be written to a temporary
   *                        file
   */
  public boolean isImportable(String imageContent) throws IOException {
    ImageInitData data = ImagePropertiesUtils.parseInitData(imageContent);
    if (data == null) {
      return false;
    }
    File tempFile = ContentBlockImageUtils.createOwnerOnlyTempFile("image", null);
    try {
      return writePicture(data, tempFile) != null;
    } finally {
      deleteTemporaryFile(tempFile);
    }
  }

  /**
   * Stores the image file of the given path as the image of a setting
   * 
   * @param  settingName                  the setting receiving the image
   * @param  filePath                     the image file's path
   * @param  identityId                   the social identity id of the user
   *                                        storing it
   * @throws IOException                  when the file cannot be stored
   * @throws ObjectAlreadyExistsException when the attachment exists
   * @throws ObjectNotFoundException      when the setting is not found
   */
  public void importImageFile(String settingName, String filePath, long identityId) throws IOException,
                                                                                    ObjectAlreadyExistsException,
                                                                                    ObjectNotFoundException {
    importImageFile(settingName, filePath, new File(filePath).getName(), identityId, IMAGE_MIME_TYPE, null);
  }

  /**
   * Imports a packaged image, named by its configuration path (a
   * {@code war:} or {@code classpath:} path), as the setting's image: the
   * import of a window's {@code image-path} preference
   *
   * @param  settingName                  the image setting's name
   * @param  imagePath                    the packaged image's configuration
   *                                        path
   * @param  identityId                   the importing identity
   * @throws IllegalStateException        when the path names no resource
   * @throws IOException                  when the file cannot be read
   * @throws ObjectAlreadyExistsException when the attachment exists already
   * @throws ObjectNotFoundException      when the setting does not exist
   */
  public void importPackagedImage(String settingName, String imagePath, long identityId) throws IOException,
                                                                                         ObjectAlreadyExistsException,
                                                                                         ObjectNotFoundException {
    URL resource;
    try {
      resource = configurationManager.getResource(imagePath);
    } catch (Exception e) {
      throw new IllegalStateException(String.format("Packaged image %s can't be read", imagePath), e);
    }
    if (resource == null) {
      throw new IllegalStateException(String.format("Packaged image %s doesn't exist", imagePath));
    }
    importImageFile(settingName, resource.getPath(), identityId);
  }

  private void importImageFile(String settingName,
                               String filePath,
                               String fileName,
                               long identityId,
                               String mimeType,
                               ImageInitData properties) throws IOException,
                                                         ObjectAlreadyExistsException,
                                                         ObjectNotFoundException {
    UploadResource uploadResource = new UploadResource("ImageImport" + UUID.randomUUID());
    uploadResource.setFileName(fileName);
    uploadResource.setMimeType(mimeType);
    uploadResource.setStatus(UploadResource.UPLOADED_STATUS);
    uploadResource.setStoreLocation(filePath);
    attachmentService.saveAttachment(ImagePropertiesUtils.withProperties(properties, new UploadedAttachmentDetail(uploadResource)),
                                     OBJECT_TYPE,
                                     settingName,
                                     null,
                                     identityId);
  }

  /**
   * Writes the picture of the data into the file, when the upload accepts it
   *
   * @return the picture's type, as its first bytes show it, null when the
   *         picture is over the upload limit, of a type other than PNG,
   *         JPEG, GIF and WebP, or refused by the upload validation
   */
  private String writePicture(ImageInitData data, File file) throws IOException {
    double limit = imageUploadLimit * 1024d * 1024d;
    if (imageUploadLimit > 0 && data.getImage().length() / 4d * 3d > limit + 3) {
      return null;
    }
    byte[] bytes = Base64.decodeBase64(data.getImage());
    if (imageUploadLimit > 0 && bytes.length > limit) {
      return null;
    }
    Files.write(file.toPath(), bytes);
    String imageType = ContentBlockImageUtils.getImageType(file, null);
    if (imageType == null) {
      return null;
    }
    try {
      uploadService.validate(toFileName(imageType), imageType, file);
      return imageType;
    } catch (Exception e) {
      LOG.debug("Imported picture refused by the upload validation", e);
      return null;
    }
  }

  private String toFileName(String imageType) {
    return "image." + StringUtils.substringAfter(imageType, "/");
  }

  private void deleteTemporaryFile(File file) {
    try {
      Files.deleteIfExists(file.toPath());
    } catch (IOException e) {
      LOG.warn("Temporary file {} of an imported image not deleted", file, e);
    }
  }

}
