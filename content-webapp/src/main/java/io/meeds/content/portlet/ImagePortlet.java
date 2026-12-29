/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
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
package io.meeds.content.portlet;

import static io.meeds.content.image.plugin.ImageAttachmentPlugin.OBJECT_TYPE;

import java.io.File;
import java.net.URL;
import java.net.URLConnection;
import java.util.Collections;
import java.util.List;

import javax.portlet.PortletConfig;
import javax.portlet.PortletException;
import javax.portlet.PortletPreferences;
import javax.portlet.RenderRequest;
import javax.portlet.RenderResponse;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.configuration.ConfigurationManager;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.attachment.model.ObjectAttachmentDetail;
import org.exoplatform.social.attachment.model.ObjectAttachmentList;
import org.exoplatform.social.rest.api.RestUtils;

import io.meeds.content.image.service.ImageService;
import io.meeds.social.portlet.CMSPortlet;

import lombok.SneakyThrows;

public class ImagePortlet extends CMSPortlet {

  /**
   * The address of the block's first image: a war:, jar: or classpath: one,
   * which names a png, jpg, gif or webp image shipped with the platform or an
   * extension. Any other address or resource is ignored: the block then starts
   * empty.
   */
  public static final String        IMAGE_PATH_PREF    = "image-path";

  // the addresses ConfigurationManager reads from the platform's class path
  // and web applications
  private static final List<String> PLATFORM_ADDRESSES = List.of("war:", "jar:", "classpath:");

  /** The types accepted for the first image */
  private static final List<String> IMAGE_TYPES        = List.of("image/png", "image/jpeg", "image/gif", "image/webp");

  private static final Log          LOG                = ExoLogger.getLogger(ImagePortlet.class);

  private static AttachmentService  attachmentService;

  private static ImageService       imageService;

  @Override
  public void init(PortletConfig config) throws PortletException {
    super.init(config);
    this.contentType = OBJECT_TYPE;
  }

  @Override
  protected void setViewRequestAttributes(String name, RenderRequest request, RenderResponse response) {
    ObjectAttachmentList attachmentList = getAttachmentService().getAttachments(OBJECT_TYPE, name);
    List<ObjectAttachmentDetail> files = attachmentList == null
                                         || attachmentList.getAttachments() == null ? Collections.emptyList() :
                                                                                    attachmentList.getAttachments();
    request.setAttribute("files", files);
  }

  @Override
  protected void preSettingInit(PortletPreferences preferences, String name) {
    String imagePath = preferences.getValue(IMAGE_PATH_PREF, null);
    if (StringUtils.isNotBlank(imagePath)) {
      initImageWithAttachmentPath(name, imagePath);
      savePreference(IMAGE_PATH_PREF, null);
    } else {
      String imageContent = preferences.getValue(DATA_INIT_PREFERENCE_NAME, null);
      if (StringUtils.isNotBlank(imageContent)) {
        initImageAttachmentContent(name, imageContent);
        savePreference(DATA_INIT_PREFERENCE_NAME, null);
      }
    }
  }

  private void initImageWithAttachmentPath(String name, String imagePath) {
    URL image = getPlatformImage(imagePath);
    if (image == null) {
      LOG.warn("The block of setting '{}' gets no first image: its {} preference doesn't name a png, jpg, gif or webp image of the platform",
               name,
               IMAGE_PATH_PREF);
      return;
    }
    try {
      getImageService().importImageResource(name, image, RestUtils.getCurrentUserIdentityId());
    } catch (Exception e) {
      throw new IllegalStateException(String.format("Error while saving Image '%s' as attachment of portlet '%s'",
                                                    imagePath,
                                                    name),
                                      e);
    }
  }

  /**
   * @return the resource the address names, or null when the address isn't
   *         one of a resource shipped with the platform, no resource is found
   *         there, or the resource's name isn't the one of a png, jpg, gif or webp
   *         image
   */
  private URL getPlatformImage(String imagePath) {
    if (PLATFORM_ADDRESSES.stream().noneMatch(imagePath::startsWith)) {
      return null;
    }
    try {
      URL resource = ExoContainerContext.getService(ConfigurationManager.class).getResource(imagePath);
      if (resource == null) {
        return null;
      }
      String mimeType = URLConnection.guessContentTypeFromName(new File(resource.getPath()).getName());
      return mimeType != null && IMAGE_TYPES.contains(mimeType) ? resource : null;
    } catch (Exception e) {
      // the server can refuse an address
      LOG.debug("The first image of a block can't be read: {}", e.getClass().getName());
      return null;
    }
  }

  @SneakyThrows
  private void initImageAttachmentContent(String name, String imageContent) {
    getImageService().importImage(name, imageContent, RestUtils.getCurrentUserIdentityId());
  }

  private static AttachmentService getAttachmentService() {
    if (attachmentService == null) {
      attachmentService = ExoContainerContext.getService(AttachmentService.class);
    }
    return attachmentService;
  }

  private static ImageService getImageService() {
    if (imageService == null) {
      imageService = ExoContainerContext.getService(ImageService.class);
    }
    return imageService;
  }

}
