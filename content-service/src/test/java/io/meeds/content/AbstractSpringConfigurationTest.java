/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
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
package io.meeds.content;

import org.junit.After;
import org.junit.Before;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureWebMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.PropertySource;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

import org.exoplatform.component.test.ConfigurationUnit;
import org.exoplatform.component.test.ConfiguredBy;
import org.exoplatform.component.test.ContainerScope;
import org.exoplatform.services.cache.CacheService;

import io.meeds.content.block.dao.ContentBlockDAO;
import io.meeds.content.block.storage.ContentBlockStorage;
import io.meeds.content.link.dao.LinkDAO;
import io.meeds.content.link.dao.LinkSettingDAO;
import io.meeds.content.link.service.LinkService;
import io.meeds.content.link.storage.cache.CachedLinkStorage;
import io.meeds.content.newsletter.dao.NewsletterAudienceDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignAudienceDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignEmailDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignFileDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignItemDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignLinkReaderDAO;
import io.meeds.content.newsletter.dao.NewsletterCampaignStatDAO;
import io.meeds.content.newsletter.dao.NewsletterDAO;
import io.meeds.content.newsletter.dao.NewsletterDeliveryDAO;
import io.meeds.content.newsletter.dao.NewsletterEmailDAO;
import io.meeds.content.newsletter.dao.NewsletterLiveSettingDAO;
import io.meeds.content.newsletter.dao.NewsletterManagingSpaceDAO;
import io.meeds.content.newsletter.dao.NewsletterPageDAO;
import io.meeds.content.newsletter.dao.NewsletterSiteDAO;
import io.meeds.content.newsletter.dao.NewsletterUnsubscriptionDAO;
import io.meeds.kernel.test.AbstractSpringTest;
import io.meeds.spring.AvailableIntegration;
import io.meeds.spring.kernel.KernelSchedulingConfiguration;
import io.meeds.spring.web.security.WebSecurityConfiguration;

@SpringBootTest
@ComponentScan({
  "io.meeds.content",
  "io.meeds.social.common",
  "io.meeds.social.navigation",
  "io.meeds.social.category",
  "io.meeds.social.space.category",
  "io.meeds.social.space.storage",
  "io.meeds.social.space.service",
  "io.meeds.social.cms",
  "io.meeds.social.html",
  "io.meeds.social.hidden",
  AvailableIntegration.KERNEL_TEST_MODULE,
  AvailableIntegration.JPA_MODULE,
  AvailableIntegration.LIQUIBASE_MODULE,
  AvailableIntegration.WEB_MODULE,
})
@PropertySource("classpath:application.properties")
@PropertySource("classpath:application-common.properties")
@PropertySource("classpath:content.properties")
@ConfiguredBy({
  @ConfigurationUnit(scope = ContainerScope.ROOT, path = "conf/configuration.xml"),
  @ConfigurationUnit(scope = ContainerScope.ROOT, path = "conf/exo.social.component.core-local-root-configuration.xml"),
  @ConfigurationUnit(scope = ContainerScope.PORTAL, path = "conf/portal/configuration.xml"),
  @ConfigurationUnit(scope = ContainerScope.PORTAL, path = "conf/exo.social.component.core-local-configuration.xml"),
})
@EnableAutoConfiguration
// The scheduled methods that name the cluster scheduler resolve it, as in
// the add-on's application
@ContextConfiguration(classes = { WebSecurityConfiguration.class, KernelSchedulingConfiguration.class })
@AutoConfigureWebMvc
@AutoConfigureMockMvc(addFilters = false)
@RunWith(SpringRunner.class)
public abstract class AbstractSpringConfigurationTest extends AbstractSpringTest {

  @Autowired
  public LinkService           linkService;

  @Autowired
  public LinkDAO               linkDAO;

  @Autowired
  public LinkSettingDAO        linkSettingDAO;

  @Autowired
  public ContentBlockDAO       contentBlockDAO;

  @Autowired
  public NewsletterDAO                 newsletterDAO;

  @Autowired
  public NewsletterAudienceDAO         newsletterAudienceDAO;

  @Autowired
  public NewsletterManagingSpaceDAO    newsletterManagingSpaceDAO;

  @Autowired
  public NewsletterEmailDAO            newsletterEmailDAO;

  @Autowired
  public NewsletterCampaignDAO         newsletterCampaignDAO;

  @Autowired
  public NewsletterCampaignAudienceDAO newsletterCampaignAudienceDAO;

  @Autowired
  public NewsletterCampaignEmailDAO    newsletterCampaignEmailDAO;

  @Autowired
  public NewsletterCampaignFileDAO     newsletterCampaignFileDAO;

  @Autowired
  public NewsletterCampaignItemDAO     newsletterCampaignItemDAO;

  @Autowired
  public NewsletterCampaignLinkReaderDAO newsletterCampaignLinkReaderDAO;

  @Autowired
  public NewsletterCampaignStatDAO     newsletterCampaignStatDAO;

  @Autowired
  public NewsletterDeliveryDAO         newsletterDeliveryDAO;

  @Autowired
  public NewsletterUnsubscriptionDAO   newsletterUnsubscriptionDAO;

  @Autowired
  public NewsletterPageDAO             newsletterPageDAO;

  @Autowired
  public NewsletterLiveSettingDAO      newsletterLiveSettingDAO;

  @Autowired
  public NewsletterSiteDAO             newsletterSiteDAO;

  @Autowired
  public SecurityFilterChain   filterChain;

  @Autowired
  public WebApplicationContext context;

  public MockMvc               mockMvc;

  protected AbstractSpringConfigurationTest() {
    AbstractSpringTest.setTestClass(AbstractSpringConfigurationTest.class);
  }

  @Before
  public void setUp() {
    begin();
  }

  @After
  public void tearDown() {
    getContainer().getComponentInstanceOfType(CacheService.class).getCacheInstance(CachedLinkStorage.CACHE_NAME).clearCache();
    getContainer().getComponentInstanceOfType(CacheService.class).getCacheInstance(ContentBlockStorage.CACHE_NAME).clearCache();
    restartTransaction();
    linkDAO.deleteAll();
    restartTransaction();
    linkSettingDAO.deleteAll();
    restartTransaction();
    contentBlockDAO.deleteAll();
    restartTransaction();
    newsletterUnsubscriptionDAO.deleteAll();
    newsletterDeliveryDAO.deleteAll();
    newsletterCampaignItemDAO.deleteAll();
    newsletterCampaignLinkReaderDAO.deleteAll();
    newsletterCampaignStatDAO.deleteAll();
    newsletterCampaignEmailDAO.deleteAll();
    newsletterCampaignFileDAO.deleteAll();
    newsletterCampaignAudienceDAO.deleteAll();
    newsletterCampaignDAO.deleteAll();
    newsletterEmailDAO.deleteAll();
    newsletterManagingSpaceDAO.deleteAll();
    newsletterAudienceDAO.deleteAll();
    newsletterPageDAO.deleteAll();
    newsletterLiveSettingDAO.deleteAll();
    newsletterSiteDAO.deleteAll();
    newsletterDAO.deleteAll();
    end();
  }

}
