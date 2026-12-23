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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.attribute.PosixFilePermissions;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ContentBlockImageUtilsTest {

  private static final byte[] PNG  = { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0 };

  private static final byte[] JPEG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0 };

  private static final byte[] WEBP = "RIFF\0\0\0\0WEBPVP8 ".getBytes(StandardCharsets.ISO_8859_1);

  private static final String SVG  = "<?xml version=\"1.0\"?>\n<!-- drawn -->\n<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>";

  @TempDir
  File                        folder;

  @Test
  void testTypeIsReadFromTheFirstBytesWhateverTheDeclaredOne() throws Exception {
    assertEquals("image/png", ContentBlockImageUtils.getImageType(file("a.jpg", PNG), "image/jpeg"));
    assertEquals("image/jpeg", ContentBlockImageUtils.getImageType(file("a.png", JPEG), null));
    assertEquals("image/gif", ContentBlockImageUtils.getImageType(file("a", "GIF89a...".getBytes(StandardCharsets.US_ASCII)), null));
    assertEquals("image/gif", ContentBlockImageUtils.getImageType(file("b", "GIF87a...".getBytes(StandardCharsets.US_ASCII)), null));
    assertEquals("image/webp", ContentBlockImageUtils.getImageType(file("a.webp", WEBP), "image/webp"));
  }

  @Test
  void testWhatIsNoImageIsRefused() throws Exception {
    assertNull(ContentBlockImageUtils.getImageType(file("a.png", "<html><body></body></html>".getBytes(StandardCharsets.UTF_8)),
                                                   "image/png"));
    assertNull(ContentBlockImageUtils.getImageType(file("empty.png", new byte[0]), "image/png"));
    assertNull(ContentBlockImageUtils.getImageType(file("riff.webp", "RIFF\0\0\0\0WAVEfmt ".getBytes(StandardCharsets.ISO_8859_1)),
                                                   "image/webp"));
    assertNull(ContentBlockImageUtils.getImageType(file("short", new byte[] { (byte) 0x89, 'P' }), null));
  }

  @Test
  void testSvgIsAcceptedOnlyWhenItsUploadDeclaresIt() throws Exception {
    byte[] svg = SVG.getBytes(StandardCharsets.UTF_8);
    assertEquals(ContentBlockImageUtils.SVG_MIME_TYPE, ContentBlockImageUtils.getImageType(file("a.svg", svg), "image/svg+xml"));
    assertEquals(ContentBlockImageUtils.SVG_MIME_TYPE, ContentBlockImageUtils.getImageType(file("b.svg", svg), " IMAGE/SVG+XML "));
    assertNull(ContentBlockImageUtils.getImageType(file("c.svg", svg), "image/png"));
    assertNull(ContentBlockImageUtils.getImageType(file("d.svg", svg), null));
    assertNull(ContentBlockImageUtils.getImageType(file("e.svg", "<html><svg></svg></html>".getBytes(StandardCharsets.UTF_8)),
                                                   "image/svg+xml"));
  }

  @Test
  void testAnImageIsServedOnlyUnderTheTypeItsContentHas() {
    assertTrue(ContentBlockImageUtils.isDeclaredType("image/png", "image/png"));
    assertTrue(ContentBlockImageUtils.isDeclaredType("image/png", " Image/PNG ; charset=binary"));
    assertTrue(ContentBlockImageUtils.isDeclaredType("image/jpeg", "image/jpg"));
    assertFalse(ContentBlockImageUtils.isDeclaredType("image/png", "text/html"));
    assertFalse(ContentBlockImageUtils.isDeclaredType("image/png", "image/jpeg"));
    assertFalse(ContentBlockImageUtils.isDeclaredType("image/png", null));
    assertFalse(ContentBlockImageUtils.isDeclaredType(null, "image/png"));
  }

  private File file(String name, byte[] content) throws Exception {
    File file = new File(folder, name);
    Files.write(file.toPath(), content);
    return file;
  }

  @Test
  void testCreateOwnerOnlyTempFileIsReadableByItsOwnerOnly() throws Exception {
    File file = ContentBlockImageUtils.createOwnerOnlyTempFile("image", null);
    try {
      assertTrue(file.exists());
      assertTrue(file.getName().startsWith("image"));
      if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
        assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(file.toPath())));
      }
    } finally {
      Files.deleteIfExists(file.toPath());
    }
  }

}
