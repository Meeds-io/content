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
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;

/**
 * Tells the type of an image from its first bytes, whatever its name or the
 * type its sender declared
 */
public class ContentBlockImageUtils {

  public static final String   SVG_MIME_TYPE  = "image/svg+xml";

  private static final int     HEADER_LENGTH  = 1024;

  private static final byte[]  PNG            = { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n' };

  private static final byte[]  JPEG           = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF };

  private static final byte[]  GIF87          = "GIF87a".getBytes(StandardCharsets.US_ASCII);

  private static final byte[]  GIF89          = "GIF89a".getBytes(StandardCharsets.US_ASCII);

  private static final byte[]  RIFF           = "RIFF".getBytes(StandardCharsets.US_ASCII);

  private static final byte[]  WEBP           = "WEBP".getBytes(StandardCharsets.US_ASCII);

  /**
   * An SVG document starts, after an optional byte order mark, XML
   * declaration, comments and doctype, with its svg element
   */
  private static final Pattern SVG_START      =
                                         Pattern.compile("^\\uFEFF?\\s*(?:<\\?xml[^>]*>\\s*)?(?:<!--.*?-->\\s*|<!DOCTYPE[^>]*>\\s*)*<svg[\\s>/]",
                                                         Pattern.DOTALL | Pattern.CASE_INSENSITIVE);

  private ContentBlockImageUtils() {
    // Utils class
  }

  /**
   * Creates a temporary file only its owner can read and write, where the
   * file system supports POSIX permissions
   *
   * @param  prefix      the file name's prefix
   * @param  suffix      the file name's suffix, {@code .tmp} when null
   * @return             the created file
   * @throws IOException when the file cannot be created
   */
  public static File createOwnerOnlyTempFile(String prefix, String suffix) throws IOException {
    FileAttribute<?>[] attributes = new FileAttribute<?>[0];
    if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
      attributes = new FileAttribute<?>[] { PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")) };
    }
    return Files.createTempFile(prefix, suffix, attributes).toFile();
  }

  /**
   * @param  file         the file to read
   * @param  declaredType the type its sender declared, which an SVG image
   *                        must state: the platform's SVG checks run on an
   *                        upload of that type or of an .svg name, and this
   *                        check accepts an SVG by its declared type only
   * @return              the type read from the file's first bytes: one of
   *                      image/png, image/jpeg, image/gif, image/webp,
   *                      image/svg+xml, else null
   * @throws IOException  when the file can't be read
   */
  public static String getImageType(File file, String declaredType) throws IOException {
    byte[] header;
    try (InputStream inputStream = Files.newInputStream(file.toPath())) {
      header = inputStream.readNBytes(HEADER_LENGTH);
    }
    return getImageType(header, declaredType);
  }

  /**
   * @param  imageType    the type read from the file's first bytes
   * @param  declaredType the type its sender declared, which the file is
   *                        stored and served with
   * @return              true when the declared type, without its
   *                      parameters, is the type read from the file: a file
   *                      is never served under another type than the one
   *                      its content was checked against
   */
  public static boolean isDeclaredType(String imageType, String declaredType) {
    if (imageType == null || declaredType == null) {
      return false;
    }
    String type = StringUtils.substringBefore(declaredType, ";").trim().toLowerCase(Locale.ROOT);
    return imageType.equals(type) || ("image/jpeg".equals(imageType) && "image/jpg".equals(type));
  }

  static String getImageType(byte[] header, String declaredType) {
    if (startsWith(header, 0, PNG)) {
      return "image/png";
    } else if (startsWith(header, 0, JPEG)) {
      return "image/jpeg";
    } else if (startsWith(header, 0, GIF87) || startsWith(header, 0, GIF89)) {
      return "image/gif";
    } else if (startsWith(header, 0, RIFF) && startsWith(header, 8, WEBP)) {
      return "image/webp";
    } else if (declaredType != null && SVG_MIME_TYPE.equals(declaredType.toLowerCase(Locale.ROOT).trim())
        && SVG_START.matcher(new String(header, StandardCharsets.UTF_8)).find()) {
      return SVG_MIME_TYPE;
    } else {
      return null;
    }
  }

  private static boolean startsWith(byte[] content, int offset, byte[] prefix) {
    return content.length >= offset + prefix.length
        && Arrays.equals(content, offset, offset + prefix.length, prefix, 0, prefix.length);
  }

}
