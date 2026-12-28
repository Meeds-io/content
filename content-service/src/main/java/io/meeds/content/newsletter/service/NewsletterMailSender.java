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

import java.nio.charset.StandardCharsets;
import java.util.Date;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import org.exoplatform.commons.utils.MailUtils;
import org.exoplatform.services.mail.MailService;

import io.meeds.content.newsletter.model.NewsletterAddressedEmail;
import io.meeds.content.newsletter.model.NewsletterEmailContent;

import jakarta.mail.Message.RecipientType;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

/**
 * Sends one composed email to one address, from the platform's notification
 * sender.
 */
@Component
public class NewsletterMailSender {

  private static final String UTF_8 = StandardCharsets.UTF_8.name();

  @Autowired
  private MailService         mailService;

  public void send(NewsletterAddressedEmail addressed) throws Exception { // NOSONAR MailService declares it
    NewsletterEmailContent email = addressed.email();
    MimeMessage message = new MimeMessage(mailService.getMailSession());
    message.setFrom(new InternetAddress(MailUtils.getSenderEmail(), MailUtils.getSenderName(), UTF_8));
    message.setRecipient(RecipientType.TO, new InternetAddress(addressed.address(), true));
    message.setSubject(email.subject(), UTF_8);
    message.setSentDate(new Date());
    if (addressed.unsubscribeAddress() != null) {
      // The mail reader's own button: it posts to the address, with no page shown
      message.setHeader("List-Unsubscribe", "<" + addressed.unsubscribeAddress() + ">");
      message.setHeader("List-Unsubscribe-Post", "List-Unsubscribe=One-Click");
    }
    message.setContent(toParts(email));
    mailService.sendMessage(message);
  }

  /** The text first: a mail reader shows the last part it can */
  private MimeMultipart toParts(NewsletterEmailContent email) throws MessagingException {
    MimeBodyPart text = new MimeBodyPart();
    text.setText(email.text(), UTF_8);
    MimeBodyPart html = new MimeBodyPart();
    html.setText(email.html(), UTF_8, "html");
    return new MimeMultipart("alternative", text, html);
  }

}
