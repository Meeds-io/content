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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.file.model.FileItem;
import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.web.security.security.SecureRandomService;

import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.layout.model.EmailPicture;

@ExtendWith(MockitoExtension.class)
class NewsletterPictureServiceTest {

  @Mock
  private FileService               fileService;

  @Mock
  private SecureRandomService       secureRandomService;

  @Mock
  private NewsletterCampaignStorage newsletterCampaignStorage;

  @InjectMocks
  private NewsletterPictureService  service;

  private String                    secret;

  private FileItem                  file;

  @BeforeEach
  void setUp() throws Exception {
    when(secureRandomService.getSecureRandom()).thenReturn(new SecureRandom());
    secret = service.newSecret();
    file = new FileItem(9L, "p", "image/png", "newsletter", 1, null, "", false, null);
    lenient().when(newsletterCampaignStorage.getPicturesSecret(3)).thenReturn(secret);
    lenient().when(newsletterCampaignStorage.hasPicture(3, 9)).thenReturn(true);
    lenient().when(fileService.getFile(9)).thenReturn(file);
  }

  @Test
  void testAnAddressOpensThePictureItWasMadeFor() throws Exception {
    assertEquals(32, Base64.getUrlDecoder().decode(secret).length);
    assertNotEquals(secret, service.newSecret());
    assertSame(file, service.getPicture(token(3, secret, 9)));
  }

  @Test
  void testAForgedTruncatedOrMalformedTokenOpensNothing() {
    String token = token(3, secret, 9);
    String[] parts = token.split("\\.");
    String otherPayload = Base64.getUrlEncoder().withoutPadding().encodeToString("3:10".getBytes());
    lenient().when(newsletterCampaignStorage.hasPicture(3, 10)).thenReturn(true);

    for (String forged : new String[] { null, "", ".", parts[0], parts[0] + ".", parts[0] + "." + parts[1].substring(0, 20), otherPayload + "." + parts[1],
      "!!." + parts[1], token(3, service.newSecret(), 9), Base64.getUrlEncoder().encodeToString("x".getBytes()) + "." + parts[1] }) {
      assertThrows(ObjectNotFoundException.class, () -> service.getPicture(forged), String.valueOf(forged));
    }
  }

  @Test
  void testAPictureOfAnotherCampaignOrOfOneNoLongerServedOpensNothing() throws Exception {
    lenient().when(fileService.getFile(11)).thenReturn(file);
    lenient().when(newsletterCampaignStorage.getPicturesSecret(4)).thenReturn(null);
    assertThrows(ObjectNotFoundException.class, () -> service.getPicture(token(4, secret, 9)));

    assertThrows(ObjectNotFoundException.class, () -> service.getPicture(token(3, secret, 11)));
  }

  @Test
  void testCopiesAreWrittenInTheModulesNamespaceAllOrNone() throws Exception {
    EmailPicture picture = new EmailPicture("ref", "image/png", () -> new ByteArrayInputStream(new byte[] { 1, 2, 3 }));
    EmailPicture broken = new EmailPicture("ref2", "image/png", () -> {
      throw new IOException("gone");
    });
    when(fileService.writeFile(any())).thenReturn(file);

    assertEquals(List.of(9L), service.copyPictures(List.of(picture)));
    ArgumentCaptor<FileItem> written = ArgumentCaptor.forClass(FileItem.class);
    verify(fileService).writeFile(written.capture());
    assertEquals("newsletter", written.getValue().getFileInfo().getNameSpace());
    assertEquals(3, written.getValue().getAsByte().length);

    assertEquals(Arrays.asList(9L, null, 9L), service.copyPictures(List.of(picture, broken, picture)));

    when(fileService.writeFile(any())).thenReturn(file).thenThrow(new IOException("disk full"));
    assertThrows(IOException.class, () -> service.copyPictures(List.of(picture, broken, picture)));
    verify(fileService).deleteFile(9);
  }

  private String token(long campaignId, String signedWith, long fileId) {
    return service.getPath(campaignId, signedWith, fileId).substring(NewsletterPictureService.PICTURE_PATH.length());
  }

}
