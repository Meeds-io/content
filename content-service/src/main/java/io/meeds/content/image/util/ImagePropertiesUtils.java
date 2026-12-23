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
package io.meeds.content.image.util;

import static io.meeds.content.utils.ApplicationSettingsUtils.notAccepted;
import static io.meeds.content.utils.ApplicationSettingsUtils.toInt;
import static io.meeds.content.utils.ApplicationSettingsUtils.toText;
import static io.meeds.content.utils.ApplicationSettingsUtils.toValue;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.social.attachment.model.ImageFrame;
import org.exoplatform.social.attachment.model.ObjectAttachmentDetail;
import org.exoplatform.social.attachment.model.UploadedAttachmentDetail;
import org.exoplatform.social.core.attachment.util.AttachmentImagePropertiesUtils;

import io.meeds.content.image.model.ImageInitData;
import io.meeds.social.util.JsonUtils;

/**
 * The rules an Image's display properties follow, whoever writes them: the
 * settings of the Image window and the {@code data.init} preference a copied
 * window carries, which a page editor can write as well.
 */
public class ImagePropertiesUtils {

  public static final String       DEFAULT_FORMAT      = "landscape";

  public static final String       CUSTOM_FORMAT       = "custom";

  public static final String       HORIZONTAL          = "horizontal";

  public static final String       BLANK_TARGET        = "_blank";

  public static final int          MAX_ALT_TEXT_LENGTH = 1000;

  public static final int          MAX_FRAME_SIZE      = AttachmentImagePropertiesUtils.MAX_FRAME_SIZE;

  public static final List<String> DEVICE_FORMATS      = Arrays.asList("phone", "tablet", "laptop", "browser");

  public static final List<String> FORMATS             = Arrays.asList(DEFAULT_FORMAT,
                                                                       "portrait",
                                                                       "square",
                                                                       CUSTOM_FORMAT,
                                                                       "phone",
                                                                       "tablet",
                                                                       "laptop",
                                                                       "browser");

  public static final List<String> ORIENTATIONS        = AttachmentImagePropertiesUtils.ORIENTATIONS;

  public static final List<String> FRAME_COLORS        = AttachmentImagePropertiesUtils.FRAME_COLORS;

  public static final List<String> ACCENT_POSITIONS    = AttachmentImagePropertiesUtils.ACCENT_POSITIONS;

  public static final int          MAX_LINK_URL_LENGTH = 2000;

  private static final List<String> LINK_SCHEMES       = Arrays.asList("http", "https", "mailto", "tel");

  /** The scheme a link starts with, whatever follows its colon */
  private static final Pattern     LINK_SCHEME_PATTERN = Pattern.compile("^([a-z][a-z\\d+.-]*+):", Pattern.CASE_INSENSITIVE);

  private static final Log         LOG                 = ExoLogger.getLogger(ImagePropertiesUtils.class);

  private ImagePropertiesUtils() {
    // Utility class
  }

  /**
   * @param  value  the format given
   * @param  option the option the value is given for
   * @return        the format
   * @throws IllegalArgumentException when it is not one of {@link #FORMATS}
   */
  public static String toFormat(Object value, String option) {
    return toValue(value, option, FORMATS);
  }

  /**
   * @param  value          the alternative text given
   * @param  option         the option the value is given for
   * @param  storedAltText  the alternative text already stored, kept as it
   *                          is even when it holds markup
   * @return                the alternative text
   * @throws IllegalArgumentException when it is too long, or holds markup
   *                                    that is not the stored text's
   */
  public static String toAltText(Object value, String option, String storedAltText) {
    String altText = toText(value, option, MAX_ALT_TEXT_LENGTH);
    if (altText.contains("<") && !altText.equals(storedAltText)) {
      throw notAccepted(option);
    }
    return altText;
  }

  /**
   * @param  value  the color given, empty for none
   * @param  option the option the value is given for
   * @return        the color, null for none
   * @throws IllegalArgumentException when it is not a color
   */
  public static String toColor(Object value, String option) {
    if ("".equals(value)) {
      return null;
    }
    if (value instanceof String color && AttachmentImagePropertiesUtils.isColor(color)) {
      return color;
    }
    throw notAccepted(option);
  }

  /**
   * @param  value  the size given, in px
   * @param  option the option the value is given for
   * @return        the size
   * @throws IllegalArgumentException when it is not between 0 and
   *                                    {@link #MAX_FRAME_SIZE}
   */
  public static int toFrameSize(Object value, String option) {
    return toInt(value, option, 0, MAX_FRAME_SIZE);
  }

  /**
   * @param  value the link of a copied Image, as its settings drawer stores
   *                 it: a URL, a site path, an email address or a phone
   *                 number, which the page turns into a link when it renders
   * @return       the link, null for none
   * @throws IllegalArgumentException when it is too long, or names a scheme
   *                                    other than http, https, mailto and tel
   */
  public static String toCopiedLinkUrl(Object value) {
    String linkUrl = StringUtils.trimToNull(toText(value, "linkUrl", MAX_LINK_URL_LENGTH));
    if (linkUrl != null) {
      Matcher scheme = LINK_SCHEME_PATTERN.matcher(linkUrl);
      if (scheme.find() && !LINK_SCHEMES.contains(scheme.group(1).toLowerCase(Locale.ROOT))) {
        throw notAccepted("linkUrl");
      }
    }
    return linkUrl;
  }

  /**
   * @param  content the {@code data.init} preference of an Image window: a
   *                   JSON object, or a bare Base64 string
   * @return         the picture and the properties of the content that follow
   *                 the rules, every other property left out, a property of
   *                 another type among them; null for no content, and for a
   *                 JSON object that cannot be read or carries no picture:
   *                 nothing to import
   */
  @SuppressWarnings("unchecked")
  public static ImageInitData parseInitData(String content) {
    if (StringUtils.isBlank(content)) {
      return null;
    }
    String trimmed = content.trim();
    if (!trimmed.startsWith("{")) {
      return new ImageInitData(trimmed);
    }
    Map<String, Object> values;
    try {
      values = JsonUtils.fromJsonString(trimmed, Map.class);
    } catch (Exception e) { // NOSONAR JsonUtils rethrows the parser's checked exception undeclared
      LOG.debug("A data.init that is not a JSON object is left out", e);
      return null;
    }
    if (values == null || !(values.get("image") instanceof String image) || StringUtils.isBlank(image)) {
      LOG.debug("A data.init without picture is left out");
      return null;
    }
    ImageInitData data = new ImageInitData(image.trim());
    data.setFormat(valid("format", () -> values.get("format") == null ? null : toFormat(values.get("format"), "format")));
    data.setAltText(valid("altText",
                          () -> values.get("altText") == null ? null
                                                              : StringUtils.trimToNull(toText(values.get("altText"),
                                                                                              "altText",
                                                                                              MAX_ALT_TEXT_LENGTH))));
    data.setLinkUrl(valid("linkUrl", () -> values.get("linkUrl") == null ? null : toCopiedLinkUrl(values.get("linkUrl"))));
    data.setLinkTarget(BLANK_TARGET.equals(values.get("linkTarget")) ? BLANK_TARGET : null);
    if (DEVICE_FORMATS.contains(data.getFormat())) {
      String orientation = valid("orientation",
                                 () -> values.get("orientation") == null ? null
                                                                         : toValue(values.get("orientation"),
                                                                                   "orientation",
                                                                                   ORIENTATIONS));
      data.setOrientation(StringUtils.defaultIfBlank(orientation, HORIZONTAL));
    }
    data.setFrame(values.get("frame") instanceof Map<?, ?> frame ? toFrame((Map<String, Object>) frame) : null);
    return data;
  }

  /**
   * @param  image      the picture, Base64 encoded
   * @param  attachment the attachment holding the picture's display
   *                      properties
   * @return            the {@code data.init} content carrying both
   */
  public static String toInitData(String image, ObjectAttachmentDetail attachment) {
    ImageInitData data = new ImageInitData(image);
    if (attachment != null) {
      data.setFormat(attachment.getFormat());
      data.setAltText(attachment.getAltText());
      data.setLinkUrl(attachment.getLinkUrl());
      data.setLinkTarget(attachment.getLinkTarget());
      data.setOrientation(attachment.getOrientation());
      data.setFrame(attachment.getFrame() == null ? null : attachment.getFrame().clone());
    }
    return JsonUtils.toJsonString(data);
  }

  /**
   * @param  data the picture and its properties
   * @return      the properties as an attachment, with no id: the image a
   *              window carries before its first import
   */
  public static ObjectAttachmentDetail toAttachment(ImageInitData data) {
    ObjectAttachmentDetail attachment = new ObjectAttachmentDetail();
    if (data != null) {
      attachment.setFormat(data.getFormat());
      attachment.setAltText(data.getAltText());
      attachment.setLinkUrl(data.getLinkUrl());
      attachment.setLinkTarget(data.getLinkTarget());
      attachment.setOrientation(data.getOrientation());
      attachment.setFrame(data.getFrame() == null ? null : data.getFrame().clone());
    }
    return attachment;
  }

  /**
   * @param  data   the picture's properties
   * @param  detail the upload of the picture, receiving them
   * @return        the given upload
   */
  public static UploadedAttachmentDetail withProperties(ImageInitData data, UploadedAttachmentDetail detail) {
    if (data != null) {
      detail.setFormat(data.getFormat());
      detail.setAltText(data.getAltText());
      detail.setLinkUrl(data.getLinkUrl());
      detail.setLinkTarget(data.getLinkTarget());
      detail.setOrientation(data.getOrientation());
      detail.setFrame(data.getFrame() == null ? null : data.getFrame().clone());
    }
    return detail;
  }

  private static ImageFrame toFrame(Map<String, Object> values) {
    ImageFrame frame = new ImageFrame();
    frame.setFrameColor(valid("frameColor",
                              () -> values.get("frameColor") == null ? null
                                                                     : toValue(values.get("frameColor"), "frameColor", FRAME_COLORS)));
    frame.setBackgroundColor(valid("backgroundColor",
                                   () -> values.get("backgroundColor") == null ? null
                                                                               : toColor(values.get("backgroundColor"),
                                                                                         "backgroundColor")));
    frame.setAccentColor(valid("accentColor",
                               () -> values.get("accentColor") == null ? null
                                                                       : toColor(values.get("accentColor"), "accentColor")));
    frame.setAccentPosition(valid("accentPosition",
                                  () -> values.get("accentPosition") == null ? null
                                                                             : toValue(values.get("accentPosition"),
                                                                                       "accentPosition",
                                                                                       ACCENT_POSITIONS)));
    frame.setRadius(validSize("radius", values.get("radius")));
    frame.setMarginTop(validSize("marginTop", values.get("marginTop")));
    frame.setMarginRight(validSize("marginRight", values.get("marginRight")));
    frame.setMarginBottom(validSize("marginBottom", values.get("marginBottom")));
    frame.setMarginLeft(validSize("marginLeft", values.get("marginLeft")));
    return new ImageFrame().equals(frame) ? null : frame;
  }

  private static Integer validSize(String property, Object size) {
    return valid(property, () -> size == null ? null : toFrameSize(size, property));
  }

  private static <T> T valid(String property, Supplier<T> value) {
    try {
      return value.get();
    } catch (IllegalArgumentException e) {
      LOG.debug("Image property {} of a data.init left out: it does not follow the Image's rules", property, e);
      return null;
    }
  }

}
