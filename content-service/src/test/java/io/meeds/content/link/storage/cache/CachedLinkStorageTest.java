/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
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
package io.meeds.content.link.storage.cache;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.util.ReflectionTestUtils;

import io.meeds.content.AbstractSpringConfigurationTest;
import io.meeds.content.link.dao.LinkDAO;
import io.meeds.content.link.dao.LinkSettingDAO;
import io.meeds.content.link.entity.LinkEntity;
import io.meeds.content.link.entity.LinkSettingEntity;
import io.meeds.content.link.model.Link;
import io.meeds.content.link.model.LinkSetting;
import io.meeds.content.link.model.LinkWithIconAttachment;
import io.meeds.content.link.storage.LinkStorage;

/**
 * The links of a links application, as kept in the platform's cache
 */
public class CachedLinkStorageTest extends AbstractSpringConfigurationTest { // NOSONAR

  private static final String NAME           = "cachedLinks";

  private static final String OTHER_NAME     = "otherCachedLinks";

  private static final String PAGE           = "portal::test::cachedLinks";

  private static final String OTHER_PAGE     = "portal::test::otherCachedLinks";

  private static final String URL            = "https://meeds.io";

  private static final String OTHER_URL      = "https://exoplatform.com";

  private static final byte[] ICON           = { 1, 2, 3 };

  @Autowired
  private LinkStorage         linkStorage;

  // The storage's own DAOs are watched in place: a test-specific context would
  // not start next to the one of the other tests
  private LinkDAO             linkDaoSpy;

  private LinkSettingDAO      linkSettingDaoSpy;

  @Before
  public void watchTheDatabaseReads() {
    linkDaoSpy = mock(LinkDAO.class, delegatesTo(linkDAO));
    linkSettingDaoSpy = mock(LinkSettingDAO.class, delegatesTo(linkSettingDAO));
    ReflectionTestUtils.setField(linkStorage, "linkDAO", linkDaoSpy);
    ReflectionTestUtils.setField(linkStorage, "linkSettingDAO", linkSettingDaoSpy);
  }

  @After
  public void stopWatchingTheDatabaseReads() {
    ReflectionTestUtils.setField(linkStorage, "linkDAO", linkDAO);
    ReflectionTestUtils.setField(linkStorage, "linkSettingDAO", linkSettingDAO);
  }

  @Test
  public void testLinksAndIconAreReadFromTheDatabaseOnce() throws Exception {
    linkService.initLinkSetting(NAME, PAGE, 0);
    LinkWithIconAttachment link = new LinkWithIconAttachment(0,
                                                             Map.of("en", "name"),
                                                             Map.of("en", "description"),
                                                             URL,
                                                             null,
                                                             false,
                                                             0,
                                                             0,
                                                             null);
    link.setInputStream(new ByteArrayInputStream(ICON));
    linkService.saveLinkSetting(linkService.getLinkSettingByName(NAME), List.of(link));
    clearInvocations(linkDaoSpy, linkSettingDaoSpy);

    List<Link> links = linkService.getLinks(NAME, "en", true);
    verify(linkDaoSpy).getLinks(NAME);
    clearInvocations(linkDaoSpy, linkSettingDaoSpy);

    assertEquals(links, linkService.getLinks(NAME, "en", true));
    long linkId = links.get(0).getId();
    assertArrayEquals(ICON, linkService.getLinkIconFile(NAME, linkId).getAsByte());
    assertArrayEquals(ICON, linkService.getLinkIconFile(NAME, linkId).getAsByte());
    verifyNoInteractions(linkDaoSpy, linkSettingDaoSpy);
  }

  @Test
  public void testEachWriteOfALinkIsReadBack() {
    linkStorage.initLinkSetting(NAME, PAGE, 0);
    assertTrue(linkStorage.getLinks(NAME).isEmpty());

    Link created = linkStorage.createLink(NAME, newLink(URL));
    assertEquals("The created link is read", 1, linkStorage.getLinks(NAME).size());

    created.setUrl(OTHER_URL);
    linkStorage.updateLink(NAME, created);
    assertEquals("The updated link is read", OTHER_URL, linkStorage.getLinks(NAME).get(0).getUrl());

    linkStorage.deleteLink(NAME, created.getId());
    assertTrue("The deleted link is gone", linkStorage.getLinks(NAME).isEmpty());
  }

  @Test
  public void testASaveOfTheSettingsForgetsWhatIsKeptOfThem() {
    long id = linkStorage.initLinkSetting(NAME, PAGE, 0).getId();
    LinkSetting setting = linkStorage.getLinkSetting(NAME);
    assertEquals(setting.getIconSize(), linkStorage.getLinkSetting(id).getIconSize());
    linkStorage.getLinks(NAME);

    setting.setIconSize(setting.getIconSize() + 1);
    linkStorage.saveLinkSetting(setting);
    clearInvocations(linkDaoSpy);

    assertEquals("The settings read by name", setting.getIconSize(), linkStorage.getLinkSetting(NAME).getIconSize());
    assertEquals("The settings read by id", setting.getIconSize(), linkStorage.getLinkSetting(id).getIconSize());
    linkStorage.getLinks(NAME);
    verify(linkDaoSpy).getLinks(NAME);
  }

  @Test
  public void testAWriteForgetsTheSettingsKeptByTheirIdOnly() {
    long id = linkStorage.initLinkSetting(NAME, PAGE, 0).getId();
    LinkSetting setting = linkStorage.getLinkSetting(id);
    clearInvocations(linkSettingDaoSpy);
    linkStorage.getLinkSetting(id);
    verifyNoInteractions(linkSettingDaoSpy);

    setting.setIconSize(setting.getIconSize() + 1);
    linkStorage.saveLinkSetting(setting);
    assertEquals("After a save", setting.getIconSize(), linkStorage.getLinkSetting(id).getIconSize());

    linkStorage.initLinkSetting(NAME, OTHER_PAGE, 0);
    assertEquals("After an initialisation", OTHER_PAGE, linkStorage.getLinkSetting(id).getPageReference());

    linkStorage.createLink(NAME, newLink(URL));
    clearInvocations(linkSettingDaoSpy);
    linkStorage.getLinkSetting(id);
    verify(linkSettingDaoSpy).findById(id);
  }

  @Test
  public void testAnInitialisationOfTheSettingsForgetsWhatIsKeptOfThem() {
    linkStorage.initLinkSetting(NAME, PAGE, 0);
    linkStorage.getLinks(NAME);

    linkStorage.initLinkSetting(NAME, OTHER_PAGE, 0);
    clearInvocations(linkDaoSpy);

    assertEquals(OTHER_PAGE, linkStorage.getLinkSetting(NAME).getPageReference());
    linkStorage.getLinks(NAME);
    verify(linkDaoSpy).getLinks(NAME);
  }

  @Test
  public void testAWriteKeepsTheLinksOfAnotherApplication() {
    linkStorage.initLinkSetting(NAME, PAGE, 0);
    linkStorage.initLinkSetting(OTHER_NAME, OTHER_PAGE, 0);
    linkStorage.createLink(OTHER_NAME, newLink(OTHER_URL));
    linkStorage.getLinks(NAME);
    linkStorage.getLinks(OTHER_NAME);

    linkStorage.createLink(NAME, newLink(URL));
    clearInvocations(linkDaoSpy);

    assertEquals(OTHER_URL, linkStorage.getLinks(OTHER_NAME).get(0).getUrl());
    verifyNoInteractions(linkDaoSpy);
    assertEquals(URL, linkStorage.getLinks(NAME).get(0).getUrl());
  }

  @Test
  public void testWhatAReaderChangesOnALinkIsNotKept() {
    linkStorage.initLinkSetting(NAME, PAGE, 0);
    linkStorage.createLink(NAME, newLink(URL));

    Link read = linkStorage.getLinks(NAME).get(0);
    read.setName(Map.of("en", "name"));
    read.setDescription(Map.of("en", "description"));
    read.setUrl(OTHER_URL);
    Link readAgain = linkStorage.getLinks(NAME).get(0);
    readAgain.setUrl(OTHER_URL);

    Link kept = linkStorage.getLinks(NAME).get(0);
    assertNull(kept.getName());
    assertNull(kept.getDescription());
    assertEquals(URL, kept.getUrl());
  }

  @Test
  public void testALinksReadRunningDuringAWriteIsNotKept() {
    linkStorage.initLinkSetting(NAME, PAGE, 0);
    doAnswer(invocation -> {
      List<LinkEntity> readBeforeTheWrite = linkDAO.getLinks(NAME);
      linkStorage.createLink(NAME, newLink(URL));
      return readBeforeTheWrite;
    }).doAnswer(delegatesTo(linkDAO)).when(linkDaoSpy).getLinks(NAME);

    assertTrue(linkStorage.getLinks(NAME).isEmpty());

    assertEquals(1, linkStorage.getLinks(NAME).size());
  }

  @Test
  public void testASettingsReadRunningDuringAWriteIsNotKept() {
    linkStorage.initLinkSetting(NAME, PAGE, 0);
    doAnswer(invocation -> {
      LinkSettingEntity readBeforeTheWrite = new LinkSettingEntity();
      BeanUtils.copyProperties(linkSettingDAO.findByName(NAME), readBeforeTheWrite);
      linkStorage.initLinkSetting(NAME, OTHER_PAGE, 0);
      return readBeforeTheWrite;
    }).doAnswer(delegatesTo(linkSettingDAO)).when(linkSettingDaoSpy).findByName(NAME);

    assertEquals(PAGE, linkStorage.getLinkSetting(NAME).getPageReference());

    assertEquals(OTHER_PAGE, linkStorage.getLinkSetting(NAME).getPageReference());
  }

  private Link newLink(String url) {
    return new Link(0, null, null, url, null, false, 0, 0);
  }

}
