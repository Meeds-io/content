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
package io.meeds.content.image.plugin;

import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import org.exoplatform.commons.ObjectAlreadyExistsException;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.attachment.model.ObjectAttachmentDetail;

import io.meeds.content.image.service.ImageService;
import io.meeds.layout.model.EmailBlock;
import io.meeds.layout.model.EmailRenderContext;
import io.meeds.layout.model.EmailRendererSettingContext;
import io.meeds.layout.plugin.EmailRendererPlugin;
import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.service.CMSService;

import lombok.SneakyThrows;

/**
 * Image's answers to the newsletter module: its setting is a CMS setting of
 * type {@link ImageAttachmentPlugin#OBJECT_TYPE} whose image is the attachment
 * of the same type and name.
 */
@Service
@Profile("layout")
public class ImageEmailRendererPlugin implements EmailRendererPlugin {

  public static final String APPLICATION_KEY      = "content/Image";

  public static final String IMAGE_PATH_PREFERENCE = "image-path";

  public static final String DATA_INIT_PREFERENCE = "data.init";

  public static final String NAME_PREFERENCE      = "name";

  /** Where the platform serves an attachment: the newsletter module reads it with the user's rights and copies it */
  private static final String ATTACHMENT_PATH     = "/portal/rest/v1/social/attachments/%s/%s/%s"; // NOSONAR the platform's own address

  @Autowired
  private ImageService       imageService;

  @Autowired
  private CMSService         cmsService;

  @Override
  public String getApplicationKey() {
    return APPLICATION_KEY;
  }

  @Override
  public String getSettingType() {
    return ImageAttachmentPlugin.OBJECT_TYPE;
  }

  @Override
  public String getSettingPageReference(String settingName) {
    CMSSetting setting = cmsService.getSetting(ImageAttachmentPlugin.OBJECT_TYPE, settingName);
    return setting == null ? null : setting.getPageReference();
  }

  @Override
  public List<String> getSettingNames(String pageReference) {
    return cmsService.getSettingsByTypeAndPageReference(ImageAttachmentPlugin.OBJECT_TYPE, pageReference)
                     .stream()
                     .map(CMSSetting::getName)
                     .toList();
  }

  /**
   * The image at its attachment's address, inside its link when it has one
   */
  @Override
  public EmailBlock render(EmailRenderContext context) {
    String name = context.preferences().get(NAME_PREFERENCE);
    if (StringUtils.isBlank(name)) {
      return null;
    }
    ObjectAttachmentDetail image;
    try {
      image = imageService.getImage(name, context.identity());
    } catch (IllegalAccessException _) {
      return null;
    }
    if (image == null) {
      return null;
    }
    String altText = StringUtils.defaultString(image.getAltText());
    String html = String.format("<img src=\"%s\" alt=\"%s\" style=\"display:block;max-width:100%%;height:auto;border:0\">",
                                HtmlUtils.htmlEscape(String.format(ATTACHMENT_PATH, ImageAttachmentPlugin.OBJECT_TYPE, name, image.getId())),
                                HtmlUtils.htmlEscape(altText));
    if (StringUtils.isNotBlank(image.getLinkUrl())) {
      html = String.format("<a href=\"%s\">%s</a>", HtmlUtils.htmlEscape(image.getLinkUrl()), html);
    }
    return new EmailBlock(html, null, null);
  }

  /**
   * Creates the setting, then imports the window's packaged image
   * ({@code image-path}) or, failing that, its {@code data.init} image, as
   * {@code ImagePortlet} does at a first render
   */
  @Override
  @SneakyThrows
  public String createSetting(EmailRendererSettingContext context) {
    String name = createImageSetting(context);
    String imagePath = getPreference(context, IMAGE_PATH_PREFERENCE);
    if (StringUtils.isNotBlank(imagePath)) {
      imageService.importPackagedImage(name, imagePath, context.getIdentityId());
    } else {
      String imageContent = getPreference(context, DATA_INIT_PREFERENCE);
      if (StringUtils.isNotBlank(imageContent)) {
        imageService.importImage(name, imageContent, context.getIdentityId());
      }
    }
    return name;
  }

  /**
   * Copies the setting with its image files, re-created, for one who may read
   * the source
   */
  @Override
  public String copySetting(String sourceSettingName,
                            EmailRendererSettingContext context) throws IllegalAccessException, ObjectNotFoundException {
    if (!cmsService.isSettingNameExists(ImageAttachmentPlugin.OBJECT_TYPE, sourceSettingName)) {
      throw new ObjectNotFoundException(String.format("Image %s doesn't exist", sourceSettingName));
    } else if (!cmsService.hasAccessPermission(context.getIdentity(), ImageAttachmentPlugin.OBJECT_TYPE, sourceSettingName)) {
      throw new IllegalAccessException(String.format("Image %s isn't readable", sourceSettingName));
    }
    String name = createImageSetting(context);
    imageService.copyImage(sourceSettingName, name, context.getIdentityId());
    return name;
  }

  @Override
  public void deleteSetting(String settingName, Identity identity) throws IllegalAccessException, ObjectNotFoundException {
    imageService.deleteImage(settingName, identity);
  }

  private String createImageSetting(EmailRendererSettingContext context) {
    try {
      imageService.createImageSetting(context.getSettingName(),
                                      context.getPageReference(),
                                      context.getSpaceId(),
                                      context.getIdentityId());
      return context.getSettingName();
    } catch (ObjectAlreadyExistsException e) {
      throw new IllegalStateException(String.format("Image setting %s already exists", context.getSettingName()), e);
    }
  }

  private String getPreference(EmailRendererSettingContext context, String name) {
    return context.getPreferences() == null ? null : context.getPreferences().get(name);
  }

}
