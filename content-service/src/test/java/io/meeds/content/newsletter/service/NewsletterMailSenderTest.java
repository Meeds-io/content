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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.utils.MailUtils;
import org.exoplatform.services.mail.MailService;

import io.meeds.content.newsletter.model.NewsletterAddressedEmail;
import io.meeds.content.newsletter.model.NewsletterEmailContent;

import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

@ExtendWith(MockitoExtension.class)
class NewsletterMailSenderTest {

  @Mock
  private MailService          mailService;

  @InjectMocks
  private NewsletterMailSender sender;

  /** Read back from the bytes a server gets, not from the object that was built */
  @Test
  void testTheEmailHoldsItsTextThenItsHtmlFromThePlatformsSender() throws Exception {
    MimeMessage received = sendAndRead(null);

    assertEquals("L'été \uD83D\uDCF0", received.getSubject());
    InternetAddress from = (InternetAddress) received.getFrom()[0];
    assertEquals("noreply@platform.example", from.getAddress());
    assertEquals("Société", from.getPersonal());
    assertEquals(1, received.getAllRecipients().length);
    assertTrue(received.getContentType().startsWith("multipart/alternative"));
    MimeMultipart parts = (MimeMultipart) received.getContent();
    assertTrue(parts.getBodyPart(0).isMimeType("text/plain"));
    assertEquals("é", parts.getBodyPart(0).getContent());
    assertTrue(parts.getBodyPart(1).isMimeType("text/html"));
    assertEquals("<p>é</p>", parts.getBodyPart(1).getContent());
    assertNull(received.getHeader("List-Unsubscribe"));
    assertNull(received.getHeader("List-Unsubscribe-Post"));
  }

  /** RFC 8058: the address between angle brackets, and the one value of the second header */
  @Test
  void testAMailReaderIsToldWhereItUnsubscribesInOneClick() throws Exception {
    String address = "https://platform.example/content/rest/newsletters/u/" + "a".repeat(40) + "." + "b".repeat(43);

    MimeMessage received = sendAndRead(address);

    assertEquals("<" + address + ">", received.getHeader("List-Unsubscribe", null));
    assertEquals("List-Unsubscribe=One-Click", received.getHeader("List-Unsubscribe-Post", null));
  }

  private MimeMessage sendAndRead(String unsubscribeAddress) throws Exception {
    when(mailService.getMailSession()).thenReturn(Session.getInstance(new Properties()));
    try (MockedStatic<MailUtils> mailUtils = mockStatic(MailUtils.class)) {
      mailUtils.when(MailUtils::getSenderEmail).thenReturn("noreply@platform.example");
      mailUtils.when(MailUtils::getSenderName).thenReturn("Société");
      sender.send(new NewsletterAddressedEmail(new NewsletterEmailContent("L'été \uD83D\uDCF0", "<p>é</p>", "é"), "a@example.com", unsubscribeAddress));
    }
    ArgumentCaptor<MimeMessage> message = ArgumentCaptor.forClass(MimeMessage.class);
    verify(mailService).sendMessage(message.capture());
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    message.getValue().writeTo(bytes);
    return new MimeMessage(null, new ByteArrayInputStream(bytes.toByteArray()));
  }

}
