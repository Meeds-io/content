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
package io.meeds.content.block.util;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;

/**
 * Tells the type of a video from its first bytes, whatever its name or the
 * type its sender declared
 */
public class ContentBlockVideoUtils {

  public static final String       MP4_MIME_TYPE  = "video/mp4";

  public static final String       WEBM_MIME_TYPE = "video/webm";

  private static final int         HEADER_LENGTH  = 64;

  private static final byte[]      FILE_TYPE_BOX  = "ftyp".getBytes(StandardCharsets.US_ASCII);

  /**
   * The major brands of an MP4 video. The same container holds other
   * contents under other brands (a QuickTime movie, an HEIF or AVIF image,
   * an M4A sound), which are not MP4 videos.
   */
  private static final Set<String> MP4_BRANDS     = Set.of("isom",
                                                           "iso2",
                                                           "iso3",
                                                           "iso4",
                                                           "iso5",
                                                           "iso6",
                                                           "mp41",
                                                           "mp42",
                                                           "avc1",
                                                           "M4V ",
                                                           "dash",
                                                           "mmp4",
                                                           "MSNV");

  private static final byte[]      EBML           = { 0x1A, 0x45, (byte) 0xDF, (byte) 0xA3 };

  /** The EBML document type element, of a length of 4, then its value */
  private static final byte[]      WEBM_DOC_TYPE  = { 0x42, (byte) 0x82, (byte) 0x84, 'w', 'e', 'b', 'm' };

  private ContentBlockVideoUtils() {
    // Utils class
  }

  /**
   * @param  file        the file to read
   * @return             the type read from the file's first bytes: video/mp4
   *                     or video/webm, else null
   * @throws IOException when the file can't be read
   */
  public static String getVideoType(File file) throws IOException {
    byte[] header;
    try (InputStream inputStream = Files.newInputStream(file.toPath())) {
      header = inputStream.readNBytes(HEADER_LENGTH);
    }
    return getVideoType(header);
  }

  /**
   * @param  videoType    the type read from the file's first bytes
   * @param  declaredType the type its sender declared, which the file is
   *                        stored and served with
   * @return              true when the declared type, without its
   *                      parameters, is the type read from the file: a file
   *                      is never served under another type than the one
   *                      its content was checked against
   */
  public static boolean isDeclaredType(String videoType, String declaredType) {
    return videoType != null && declaredType != null
        && videoType.equals(StringUtils.substringBefore(declaredType, ";").trim().toLowerCase(Locale.ROOT));
  }

  static String getVideoType(byte[] header) {
    if (startsWith(header, 4, FILE_TYPE_BOX) && header.length >= 12
        && MP4_BRANDS.contains(new String(header, 8, 4, StandardCharsets.US_ASCII))) {
      return MP4_MIME_TYPE;
    } else if (startsWith(header, 0, EBML) && contains(header, WEBM_DOC_TYPE)) {
      return WEBM_MIME_TYPE;
    } else {
      return null;
    }
  }

  private static boolean startsWith(byte[] content, int offset, byte[] prefix) {
    return content.length >= offset + prefix.length
        && Arrays.equals(content, offset, offset + prefix.length, prefix, 0, prefix.length);
  }

  private static boolean contains(byte[] content, byte[] part) {
    for (int offset = 0; offset + part.length <= content.length; offset++) {
      if (startsWith(content, offset, part)) {
        return true;
      }
    }
    return false;
  }

}
