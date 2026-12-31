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
package io.meeds.content.block.plugin;

import static io.meeds.content.block.model.ContentBlockField.anchor;
import static io.meeds.content.block.model.ContentBlockField.bool;
import static io.meeds.content.block.model.ContentBlockField.color;
import static io.meeds.content.block.model.ContentBlockField.enumeration;
import static io.meeds.content.block.model.ContentBlockField.fileLink;
import static io.meeds.content.block.model.ContentBlockField.image;
import static io.meeds.content.block.model.ContentBlockField.integer;
import static io.meeds.content.block.model.ContentBlockField.list;
import static io.meeds.content.block.model.ContentBlockField.object;
import static io.meeds.content.block.model.ContentBlockField.richText;
import static io.meeds.content.block.model.ContentBlockField.text;
import static io.meeds.content.block.model.ContentBlockField.url;
import static io.meeds.content.block.model.ContentBlockField.video;

import java.util.List;

import org.springframework.stereotype.Component;

import io.meeds.content.block.model.ContentBlockField;
import io.meeds.content.block.model.ContentBlockSchema;
import io.meeds.content.image.util.ImagePropertiesUtils;

/**
 * The Tabs: content split into tabs, each with a rich text and an optional
 * image or video, its own color and its anchor; the tabs can play automatically,
 * and show their media in a same frame
 */
@Component
public class TabsBlockTypePlugin implements ContentBlockTypePlugin {

  public static final String              TYPE                = "tabs";

  public static final int                 MAX_TABS            = 12;

  public static final int                 MAX_NAME_LENGTH     = 100;

  public static final int                 MAX_CONTENT_LENGTH  = 20000;

  public static final int                 MAX_CAPTION_LENGTH  = 300;

  public static final int                 MAX_LINK_LABEL_LENGTH = 50;

  private static final ContentBlockSchema SCHEMA              =
                                                 new ContentBlockSchema(TYPE,
                                                                        List.of(enumeration("tabPosition", "top", "left"),
                                                                                bool("autoplay"),
                                                                                // Seconds, the choices the drawer offers
                                                                                enumeration("timePerTab", "3", "5", "8"),
                                                                                bool("showProgress"),
                                                                                // The frame of every tab's media, under the
                                                                                // rules of the Image's: its accent takes the
                                                                                // color of the tab
                                                                                object("frame",
                                                                                       enumeration("frameColor", toArray(ImagePropertiesUtils.FRAME_COLORS)),
                                                                                       color("backgroundColor"),
                                                                                       enumeration("accentPosition",
                                                                                                   toArray(ImagePropertiesUtils.ACCENT_POSITIONS)),
                                                                                       frameSize("radius"),
                                                                                       frameSize("marginTop"),
                                                                                       frameSize("marginRight"),
                                                                                       frameSize("marginBottom"),
                                                                                       frameSize("marginLeft")),
                                                                                list("tabs",
                                                                                     MAX_TABS,
                                                                                     text("name", MAX_NAME_LENGTH),
                                                                                     richText("content", MAX_CONTENT_LENGTH),
                                                                                     color("activeColor"),
                                                                                     enumeration("media", "none", "image", "video"),
                                                                                     enumeration("mediaPosition", "left", "right"),
                                                                                     image("image"),
                                                                                     // The format of the image, and the way
                                                                                     // its device is held
                                                                                     enumeration("format", toArray(ImagePropertiesUtils.FORMATS)),
                                                                                     enumeration("orientation",
                                                                                                 toArray(ImagePropertiesUtils.ORIENTATIONS)),
                                                                                     // The sources of the Video app,
                                                                                     // under its rules, and its cover
                                                                                     object("video",
                                                                                            enumeration("source",
                                                                                                        "url",
                                                                                                        "documents",
                                                                                                        "upload"),
                                                                                            url("url", "http", "https"),
                                                                                            video("video"),
                                                                                            fileLink("document",
                                                                                                     VideoBlockTypePlugin.DOCUMENT_SERVICE),
                                                                                            image("cover")),
                                                                                     text("caption", MAX_CAPTION_LENGTH),
                                                                                     text("captionLinkLabel", MAX_LINK_LABEL_LENGTH),
                                                                                     url("captionLinkUrl"),
                                                                                     bool("captionLinkSameTab"),
                                                                                     anchor("anchor"))));

  @Override
  public String getType() {
    return TYPE;
  }

  @Override
  public ContentBlockSchema getSchema() {
    return SCHEMA;
  }

  private static ContentBlockField frameSize(String name) {
    return integer(name, 0, ImagePropertiesUtils.MAX_FRAME_SIZE);
  }

  private static String[] toArray(List<String> values) {
    return values.toArray(String[]::new);
  }

}
