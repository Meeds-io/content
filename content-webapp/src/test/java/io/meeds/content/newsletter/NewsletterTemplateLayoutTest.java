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
package io.meeds.content.newsletter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * The default Newsletter template, whose page a manager who is no
 * administrator opens: its containers and windows are checked outside the
 * page-rights plugin, so none carries an access permission of its own, which
 * would hide it from a manager. It holds Image, AI introduction, Activity List
 * then Block of content.
 */
class NewsletterTemplateLayoutTest {

  private static final Path TEMPLATE = Path.of("src/main/webapp/WEB-INF/conf/content/portal/template/pages/newsletter/page.xml");

  @Test
  void testNoContainerOrWindowOfTheDefaultTemplateCarriesAnAccessPermission() throws Exception {
    Document document = parse();

    assertEquals(0, document.getElementsByTagNameNS("*", "access-permissions").getLength());
  }

  @Test
  void testTheDefaultTemplateHoldsItsFourApplicationsInOrder() throws Exception {
    NodeList portlets = parse().getElementsByTagNameNS("*", "portlet");
    List<String> applications = new ArrayList<>();
    for (int i = 0; i < portlets.getLength(); i++) {
      Element portlet = (Element) portlets.item(i);
      applications.add(text(portlet, "application-ref") + "/" + text(portlet, "portlet-ref"));
    }

    assertEquals(List.of("content/Image", "ai-agent/AiIntroduction", "content/ActivityList", "notes/NotePageView"), applications);
  }

  private Document parse() throws Exception {
    assertTrue(Files.exists(TEMPLATE), TEMPLATE.toString());
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setNamespaceAware(true);
    try (InputStream stream = Files.newInputStream(TEMPLATE)) {
      return factory.newDocumentBuilder().parse(stream);
    }
  }

  private String text(Element parent, String localName) {
    return parent.getElementsByTagNameNS("*", localName).item(0).getTextContent().trim();
  }

}
