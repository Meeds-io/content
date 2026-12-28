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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.URL;
import java.util.List;
import java.util.Properties;
import java.util.Set;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import org.exoplatform.commons.api.notification.plugin.config.GroupConfig;
import org.exoplatform.commons.api.notification.plugin.config.PluginConfig;
import org.exoplatform.container.configuration.ConfigurationUnmarshaller;
import org.exoplatform.container.xml.ComponentPlugin;
import org.exoplatform.container.xml.Configuration;
import org.exoplatform.container.xml.ExternalComponentPlugins;
import org.exoplatform.container.xml.ObjectParameter;
import org.exoplatform.portal.config.NewPortalConfig;

import io.meeds.content.newsletter.plugin.NewsletterCampaignPlugin;
import io.meeds.content.newsletter.plugin.NewsletterManagerMailTemplateProvider;
import io.meeds.content.newsletter.plugin.NewsletterManagerNoPushTemplateProvider;
import io.meeds.content.newsletter.plugin.NewsletterNoMessageTemplateProvider;
import io.meeds.content.newsletter.plugin.NewsletterNoticePlugin;
import io.meeds.content.newsletter.plugin.NewsletterSkippedPlugin;

/**
 * The Newsletters page and its node in the global site: the kernel unit that
 * imports them, and what they declare. The kernel skips a unit whose elements
 * break its schema, with no error a test would see otherwise.
 */
class NewsletterPortalConfigurationTest {

  private static final String CONF = "src/main/webapp/WEB-INF/conf/";

  private static final String SETTINGS = "org.exoplatform.commons.api.notification.service.setting.";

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

  /** One setting of all newsletters, on by default, whose name and texts are in the bundle it names */
  @Test
  void testACampaignIsANotificationTypeOfItsOwnGroupOnByDefault() throws Exception {
    assertIsANotificationTypeOfTheGroup(NewsletterCampaignPlugin.class, NewsletterCampaignPlugin.ID);
  }

  /** What a newsletter's managers are told, of an occurrence to come and of a campaign not sent: two settings of the same group */
  @Test
  void testTheManagersNotificationsAreTwoTypesOfTheSameGroupOnByDefault() throws Exception {
    assertIsANotificationTypeOfTheGroup(NewsletterNoticePlugin.class, NewsletterNoticePlugin.ID);
    assertIsANotificationTypeOfTheGroup(NewsletterSkippedPlugin.class, NewsletterSkippedPlugin.ID);
    assertEquals(3, plugins(unmarshall("layout"), SETTINGS + "PluginContainer").size());
  }

  /** Without its provider, a channel sends an empty message to each recipient who gets that type on it */
  @Test
  void testTheEmailAndMobileChannelsSendNothingOfTheirOwnForACampaign() throws Exception {
    assertEquals(List.of("MAIL_CHANNEL"), getSilentChannels(unmarshall("layout")));
    assertEquals(List.of("MAIL_CHANNEL", "PUSH_CHANNEL"), getSilentChannels(unmarshall("layout", "push-notifications")));
  }

  /** The managers' two notifications have their email; on the mobile channel they send nothing of their own */
  @Test
  void testTheManagersNotificationsHaveTheirEmailAndNoMobileMessage() throws Exception {
    assertEquals(List.of("MAIL_CHANNEL"), getChannels(unmarshall("layout"), NewsletterManagerMailTemplateProvider.class));
    assertEquals(List.of(), getChannels(unmarshall("layout"), NewsletterManagerNoPushTemplateProvider.class));
    assertEquals(List.of("PUSH_CHANNEL"), getChannels(unmarshall("layout", "push-notifications"), NewsletterManagerNoPushTemplateProvider.class));
  }

  /** One upgrade per type, named after it, and on every channel active when it runs: it names none */
  @Test
  void testTheUsersWhoSavedTheirSettingsBeforeGetTheNewslettersToo() throws Exception {
    List<ComponentPlugin> upgrades = plugins(unmarshall("layout"), "org.exoplatform.commons.upgrade.UpgradeProductService");
    assertEquals(List.of(NewsletterCampaignPlugin.ID, NewsletterNoticePlugin.ID, NewsletterSkippedPlugin.ID), upgrades.stream().map(ComponentPlugin::getName).toList());
    for (ComponentPlugin upgrade : upgrades) {
      assertEquals("io.meeds.social.notification.upgrade.NotificationUpgradePlugin", upgrade.getType());
      assertEquals("addUpgradePlugin", upgrade.getSetMethod());
      assertEquals(upgrade.getName(), upgrade.getInitParams().getValueParam("notificationPluginId").getValue());
      assertNull(upgrade.getInitParams().getValueParam("notificationChannelId"));
    }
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

  /** The kernel leaves out what names a profile that is not active */
  private Configuration unmarshall(String... profiles) throws Exception {
    return new ConfigurationUnmarshaller(Set.of(profiles)).unmarshall(new File(CONF + "content/newsletter-portal-configuration.xml").toURI().toURL());
  }

  /** A type is registered once, in the newsletters' group, on by default, with its name and texts in the bundle it names */
  private void assertIsANotificationTypeOfTheGroup(Class<?> type, String id) throws Exception {
    Configuration configuration = unmarshall("layout");
    GroupConfig group = (GroupConfig) single(configuration, SETTINGS + "PluginSettingService").getInitParams().getObjectParam("newsletters").getObject();
    assertEquals("newsletters", group.getId());
    List<ComponentPlugin> registered = plugins(configuration, SETTINGS + "PluginContainer").stream()
                                                                                          .filter(plugin -> type.getName().equals(plugin.getType()))
                                                                                          .toList();
    assertEquals(1, registered.size());
    PluginConfig config = (PluginConfig) registered.get(0).getInitParams().getObjectParam("template." + id).getObject();
    assertEquals(id, config.getPluginId());
    assertEquals(group.getId(), config.getGroupId());
    assertEquals(List.of("Instantly"), config.getDefaultConfig());
    assertFalse(config.isMutable());

    Properties bundle = new Properties();
    try (InputStream stream = getClass().getClassLoader().getResourceAsStream(config.getBundlePath().replace('.', '/') + "_en.properties")) {
      bundle.load(stream);
    }
    for (String key : List.of(group.getResourceBundleKey(), config.getResourceBundleKey(), "UINotification.title." + id, "Notification.subject." + id)) {
      assertTrue(bundle.containsKey(key), key);
    }
  }

  private List<ComponentPlugin> plugins(Configuration configuration, String target) {
    return configuration.getExternalComponentPlugins(target).getComponentPlugins();
  }

  private ComponentPlugin single(Configuration configuration, String target) {
    List<ComponentPlugin> plugins = plugins(configuration, target);
    assertEquals(1, plugins.size());
    return plugins.get(0);
  }

  private List<String> getSilentChannels(Configuration configuration) {
    return getChannels(configuration, NewsletterNoMessageTemplateProvider.class);
  }

  /** The channels a template provider is registered on, under the profiles the configuration was read with */
  private List<String> getChannels(Configuration configuration, Class<?> provider) {
    return plugins(configuration, "org.exoplatform.commons.api.notification.channel.ChannelManager").stream()
                                                                                                    .filter(plugin -> provider.getName().equals(plugin.getType())
                                                                                                        && "registerTemplateProvider".equals(plugin.getSetMethod()))
                                                                                                    .map(plugin -> plugin.getInitParams().getValueParam("channel-id").getValue())
                                                                                                    .toList();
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
