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

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.URL;
import java.util.List;
import java.util.Properties;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import org.exoplatform.container.configuration.ConfigurationUnmarshaller;
import org.exoplatform.container.xml.ComponentPlugin;
import org.exoplatform.container.xml.Configuration;
import org.exoplatform.container.xml.ExternalComponentPlugins;
import org.exoplatform.container.xml.ObjectParameter;
import org.exoplatform.portal.config.NewPortalConfig;

/**
 * The Newsletters page and its node in the global site: the kernel unit that
 * imports them, and what they declare. The kernel skips a unit whose elements
 * break its schema, with no error a test would see otherwise.
 */
class NewsletterPortalConfigurationTest {

  private static final String CONF = "src/main/webapp/WEB-INF/conf/";

  @Test
  void testTheUnitImportsTheGlobalSitePagesInInsertMode() throws Exception {
    URL unit = new File(CONF + "content/newsletter-portal-configuration.xml").toURI().toURL();
    ConfigurationUnmarshaller unmarshaller = new ConfigurationUnmarshaller();
    assertTrue(unmarshaller.isValid(unit));
    Configuration configuration = unmarshaller.unmarshall(unit);
    ExternalComponentPlugins plugins = configuration.getExternalComponentPlugins("org.exoplatform.portal.config.UserPortalConfigService");
    List<ComponentPlugin> list = plugins.getComponentPlugins();
    assertEquals(1, list.size());
    ComponentPlugin plugin = list.get(0);
    assertEquals("org.exoplatform.portal.config.NewPortalConfigListener", plugin.getType());
    assertEquals("initListener", plugin.getSetMethod());
    ObjectParameter parameter = plugin.getInitParams().getObjectParam("portal.configuration");
    assertEquals(NewPortalConfig.class.getName(), parameter.getXMLObject().getType());
  }

  @Test
  void testTheWebAppConfigurationImportsTheUnitAndStaysValid() throws Exception {
    URL configuration = new File(CONF + "configuration.xml").toURI().toURL();
    ConfigurationUnmarshaller unmarshaller = new ConfigurationUnmarshaller();
    assertTrue(unmarshaller.isValid(configuration));
    assertTrue(unmarshaller.unmarshall(configuration).getImports().contains("war:/conf/content/newsletter-portal-configuration.xml"));
  }

  @Test
  void testThePageHoldsTheNewslettersPortletForEverySignedInUser() throws Exception {
    Element page = (Element) parse(CONF + "content/newsletter/portal/portal/global/pages.xml").getElementsByTagName("page").item(0);
    assertEquals("newsletters", text(page, "name"));
    assertEquals("*:/platform/users;*:/platform/externals", text(page, "access-permissions"));
    assertEquals("content", text(page, "application-ref"));
    assertEquals("Newsletters", text(page, "portlet-ref"));
  }

  @Test
  void testTheNodeIsHiddenFromMenusAndOpensThePage() throws Exception {
    Element node = (Element) parse(CONF + "content/newsletter/portal/portal/global/navigation.xml").getElementsByTagName("node").item(0);
    assertEquals("newsletters", text(node, "name"));
    assertEquals("SYSTEM", text(node, "visibility"));
    assertEquals("portal::global::newsletters", text(node, "page-reference"));
    assertEquals("#{content.newsletter.navigation.node.label}", text(node, "label"));
    Properties bundle = new Properties();
    try (InputStream stream = new FileInputStream("src/main/resources/locale/navigation/portal/global_en.properties")) {
      bundle.load(stream);
    }
    assertEquals("Newsletters", bundle.getProperty("content.newsletter.navigation.node.label"));
  }

  private Document parse(String path) throws Exception {
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setNamespaceAware(true);
    return factory.newDocumentBuilder().parse(new File(path));
  }

  private String text(Element parent, String tag) {
    return parent.getElementsByTagName(tag).item(0).getTextContent().trim();
  }

}
