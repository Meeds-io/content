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
import java.nio.file.Files;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ContentBlockVideoUtilsTest {

  private static final byte[] WEBM     = { 0x1A, 0x45, (byte) 0xDF, (byte) 0xA3, (byte) 0x9F, 0x42, (byte) 0x86, (byte) 0x81, 0x01,
      0x42, (byte) 0x82, (byte) 0x84, 'w', 'e', 'b', 'm', 0x42, (byte) 0x87, (byte) 0x81, 0x02 };

  private static final byte[] MATROSKA = { 0x1A, 0x45, (byte) 0xDF, (byte) 0xA3, (byte) 0xA3, 0x42, (byte) 0x82, (byte) 0x88, 'm',
      'a', 't', 'r', 'o', 's', 'k', 'a' };

  @TempDir
  File                        folder;

  @Test
  void testTypeIsReadFromTheFirstBytes() throws Exception {
    assertEquals("video/mp4", ContentBlockVideoUtils.getVideoType(file("a.webm", mp4("isom"))));
    assertEquals("video/mp4", ContentBlockVideoUtils.getVideoType(file("b", mp4("mp42"))));
    assertEquals("video/mp4", ContentBlockVideoUtils.getVideoType(file("c", mp4("avc1"))));
    assertEquals("video/mp4", ContentBlockVideoUtils.getVideoType(file("d", mp4("M4V "))));
    assertEquals("video/webm", ContentBlockVideoUtils.getVideoType(file("e.mp4", WEBM)));
  }

  @Test
  void testWhatIsNoVideoOfAnAcceptedTypeIsRefused() throws Exception {
    assertNull(ContentBlockVideoUtils.getVideoType(file("page.mp4", "<html><body></body></html>".getBytes(StandardCharsets.UTF_8))));
    assertNull(ContentBlockVideoUtils.getVideoType(file("empty.mp4", new byte[0])));
    // The same container under another brand: a QuickTime movie, an image, a sound
    assertNull(ContentBlockVideoUtils.getVideoType(file("movie.mov", mp4("qt  "))));
    assertNull(ContentBlockVideoUtils.getVideoType(file("image.heic", mp4("heic"))));
    assertNull(ContentBlockVideoUtils.getVideoType(file("image.avif", mp4("avif"))));
    assertNull(ContentBlockVideoUtils.getVideoType(file("sound.m4a", mp4("M4A "))));
    // The box name is read at its place only
    assertNull(ContentBlockVideoUtils.getVideoType(file("shifted", "ftypisom\0\0\0\0".getBytes(StandardCharsets.ISO_8859_1))));
    assertNull(ContentBlockVideoUtils.getVideoType(file("short", "\0\0\0\u0018ftyp".getBytes(StandardCharsets.ISO_8859_1))));
    // The other document type of the WebM container
    assertNull(ContentBlockVideoUtils.getVideoType(file("film.mkv", MATROSKA)));
    assertNull(ContentBlockVideoUtils.getVideoType(file("named", "webm".getBytes(StandardCharsets.US_ASCII))));
  }

  @Test
  void testDeclaredTypeMustBeTheOneRead() {
    assertTrue(ContentBlockVideoUtils.isDeclaredType("video/mp4", "video/mp4"));
    assertTrue(ContentBlockVideoUtils.isDeclaredType("video/webm", " Video/WebM; codecs=\"vp9\""));
    assertFalse(ContentBlockVideoUtils.isDeclaredType("video/mp4", "video/webm"));
    assertFalse(ContentBlockVideoUtils.isDeclaredType("video/mp4", "text/html"));
    assertFalse(ContentBlockVideoUtils.isDeclaredType("video/mp4", null));
    assertFalse(ContentBlockVideoUtils.isDeclaredType(null, "video/mp4"));
  }

  private static byte[] mp4(String brand) {
    return ("\0\0\0\u0018ftyp" + brand + "\0\0\2\0isomiso2").getBytes(StandardCharsets.ISO_8859_1);
  }

  private File file(String name, byte[] content) throws Exception {
    File file = new File(folder, name);
    Files.write(file.toPath(), content);
    return file;
  }

}
