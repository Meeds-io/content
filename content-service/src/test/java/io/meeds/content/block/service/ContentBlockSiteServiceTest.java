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
package io.meeds.content.block.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.persistence.impl.EntityManagerService;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.Container;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.config.model.TransientApplicationState;
import org.exoplatform.portal.localization.LocaleContextInfoUtils;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.portal.pom.spi.portlet.Preference;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.MembershipEntry;

import io.meeds.content.AbstractSpringConfigurationTest;
import io.meeds.content.block.constant.ContentBlockScope;
import io.meeds.content.block.model.ConsentEmbeddedContent;
import io.meeds.content.block.model.ContentBlockView;
import io.meeds.content.block.model.SiteConsentItems;
import io.meeds.content.block.plugin.CookieConsentBlockTypePlugin;
import io.meeds.content.block.plugin.LanguageSwitcherBlockTypePlugin;
import io.meeds.layout.service.LayoutDraftService;

import jakarta.persistence.EntityManager;

public class ContentBlockSiteServiceTest extends AbstractSpringConfigurationTest { // NOSONAR

  private static final String   USERS_GROUP          = "*:/platform/users";

  private static final String   ADMINISTRATORS_GROUP = "*:/platform/administrators";

  private static final Identity ADMINISTRATOR        = new Identity("root",
                                                                    Arrays.asList(MembershipEntry.parse(ADMINISTRATORS_GROUP),
                                                                                  MembershipEntry.parse(USERS_GROUP)));

  private static final Identity READER               = new Identity("simple", Arrays.asList(MembershipEntry.parse(USERS_GROUP)));

  @Autowired
  private ContentBlockService     contentBlockService;

  @Autowired
  private ContentBlockSiteService contentBlockSiteService;

  @Autowired
  private ContentBlockWriter      contentBlockWriter;

  private LayoutService           layoutService;

  @Before
  @Override
  public void setUp() {
    super.setUp();
    layoutService = getContainer().getComponentInstanceOfType(LayoutService.class);
  }

  @After
  @Override
  public void tearDown() {
    Object target = AopTestUtils.getTargetObject(contentBlockSiteService);
    ReflectionTestUtils.setField(target, "contentBlockWriter", contentBlockWriter);
    ReflectionTestUtils.setField(target, "layoutDraftService", null);
    super.tearDown();
  }

  @Test
  public void testAWindowOfASiteLayoutBelongsToTheSite() {
    SiteKey siteKey = newSite("lsLayoutSite");
    setLayout(siteKey, "lsLayoutSwitcher");

    assertEquals(siteKey, contentBlockSiteService.getLayoutSite("lsLayoutSwitcher", siteKey, "root"));
    // A window of a page, whatever site shows the page
    assertNull(contentBlockSiteService.getLayoutSite("lsPageSwitcher", siteKey, "root"));
    assertNull(contentBlockSiteService.getLayoutSite("lsLayoutSwitcher", SiteKey.portal("lsMissingSite"), "root"));
    assertNull(contentBlockSiteService.getLayoutSite("lsLayoutSwitcher", null, "root"));
  }

  @Test
  public void testAWindowOfTheDraftOfASiteBelongsToTheSiteTheDraftServiceNames() {
    SiteKey siteKey = newSite("lsDraftSite");
    PortalConfig draft = new PortalConfig();
    draft.setType(PortalConfig.DRAFT);
    draft.setName("portal_lsDraftSite_draft_root");
    draft.setAccessPermissions(new String[] { UserACL.EVERYONE });
    draft.setEditPermission(ADMINISTRATORS_GROUP);
    layoutService.create(draft);
    restartTransaction();
    SiteKey draftKey = new SiteKey(PortalConfig.DRAFT, draft.getName());
    setLayout(draftKey, "lsDraftSwitcher");
    // Which user's draft of which site it is, is layout's rule, pinned there
    LayoutDraftService layoutDraftService = mock(LayoutDraftService.class);
    when(layoutDraftService.getLiveSiteKey(any(), eq("root"))).thenReturn(siteKey);
    ReflectionTestUtils.setField((Object) AopTestUtils.getTargetObject(contentBlockSiteService), "layoutDraftService", layoutDraftService);

    assertEquals(siteKey, contentBlockSiteService.getLayoutSite("lsDraftSwitcher", draftKey, "root"));
    assertNull(contentBlockSiteService.getLayoutSite("lsDraftSwitcher", draftKey, "simple"));
    // A window of the draft's pages is no window of the site
    assertNull(contentBlockSiteService.getLayoutSite("lsDraftPageSwitcher", draftKey, "root"));
  }

  @Test
  public void testASiteBlockIsReadAndWrittenWithTheRightsOfItsSite() throws Exception {
    SiteKey siteKey = newSite("lsRightsSite");
    contentBlockService.initBlock("lsRightsSwitcher", LanguageSwitcherBlockTypePlugin.TYPE, siteKey);
    restartTransaction();

    ContentBlockView view = contentBlockService.getBlockView("lsRightsSwitcher", "en", null);
    assertEquals(ContentBlockScope.SITE, view.scope());
    assertFalse(view.canEdit());
    assertFalse(contentBlockService.getBlockView("lsRightsSwitcher", "en", READER).canEdit());
    assertTrue(contentBlockService.getBlockView("lsRightsSwitcher", "en", ADMINISTRATOR).canEdit());
    assertThrows(IllegalAccessException.class,
                 () -> contentBlockService.saveBlock("lsRightsSwitcher", Map.of("display", "inline"), READER));

    // A site its reader may not view hides its blocks
    PortalConfig site = layoutService.getPortalConfig(siteKey);
    site.setAccessPermissions(new String[] { ADMINISTRATORS_GROUP });
    layoutService.save(site);
    restartTransaction();
    assertThrows(ObjectNotFoundException.class, () -> contentBlockService.getBlockView("lsRightsSwitcher", "en", READER));
    assertThrows(ObjectNotFoundException.class, () -> contentBlockService.getBlockView("lsRightsSwitcher", "en", null));
  }

  @Test
  public void testTheSwitcherOfThePublishedLayoutGivesTheSiteItsLanguages() throws Exception {
    SiteKey siteKey = newSite("lsPublishedSite");
    newSwitcher(siteKey, "lsPublishedSwitcher");
    setLayout(siteKey, "lsPublishedSwitcher");

    save("lsPublishedSwitcher", List.of("fr", "xx", "en", "fr"));
    assertEquals("fr,en", getSiteLanguages(siteKey));
    assertEquals(List.of("fr", "xx", "en"), contentBlockService.getStoredSettings("lsPublishedSwitcher").get("languages"));

    // One language: the switcher is hidden and the site offers its languages no more
    save("lsPublishedSwitcher", List.of("fr"));
    assertNull(getSiteLanguages(siteKey));
  }

  @Test
  public void testASwitcherOutsideThePublishedLayoutGivesTheSiteNothing() throws Exception {
    SiteKey siteKey = newSite("lsDraftOnlySite");
    newSwitcher(siteKey, "lsDraftOnlySwitcher");

    save("lsDraftOnlySwitcher", List.of("fr", "en"));
    assertNull(getSiteLanguages(siteKey));
    assertEquals(List.of("fr", "en"), contentBlockService.getStoredSettings("lsDraftOnlySwitcher").get("languages"));
  }

  @Test
  public void testTheSiteLanguagesFollowItsLayout() throws Exception {
    SiteKey siteKey = newSite("lsFollowSite");
    newSwitcher(siteKey, "lsFollowSwitcher");
    save("lsFollowSwitcher", List.of("en", "fr"));
    assertNull(getSiteLanguages(siteKey));

    // Published with the switcher
    setLayout(siteKey, "lsFollowSwitcher");
    updateSiteProperties(siteKey);
    assertEquals("en,fr", getSiteLanguages(siteKey));

    // Published without it: each signed-in user sees their own language again
    setLayout(siteKey);
    updateSiteProperties(siteKey);
    assertNull(getSiteLanguages(siteKey));
  }

  @Test
  public void testTheFirstSwitcherOfTheLayoutGivesTheSiteItsLanguages() throws Exception {
    SiteKey siteKey = newSite("lsTwoSwitchersSite");
    newSwitcher(siteKey, "lsFirstSwitcher");
    newSwitcher(siteKey, "lsSecondSwitcher");
    save("lsFirstSwitcher", List.of("en", "fr"));
    // The same platform languages in another order: the site's first one
    // tells which switcher gave them
    save("lsSecondSwitcher", List.of("fr", "en"));

    setLayout(siteKey, "lsFirstSwitcher", "lsSecondSwitcher");
    updateSiteProperties(siteKey);
    assertEquals("en,fr", getSiteLanguages(siteKey));

    // Saving the second switcher writes its block alone: the site keeps the
    // languages of the first one
    save("lsSecondSwitcher", List.of("fr", "en"));
    assertEquals("en,fr", getSiteLanguages(siteKey));
    assertEquals(List.of("fr", "en"), contentBlockService.getStoredSettings("lsSecondSwitcher").get("languages"));

    // Each order is asserted, so a lookup that ignores the layout order fails
    // one of them
    setLayout(siteKey, "lsSecondSwitcher", "lsFirstSwitcher");
    updateSiteProperties(siteKey);
    assertEquals("fr,en", getSiteLanguages(siteKey));
  }

  @Test
  public void testTheConsentRulesFollowTheLayoutBesideTheLanguages() throws Exception {
    SiteKey siteKey = newSite("ccSite");
    newSwitcher(siteKey, "ccSwitcher");
    contentBlockService.initBlock("ccConsent", CookieConsentBlockTypePlugin.TYPE, siteKey);
    restartTransaction();
    save("ccSwitcher", List.of("en", "fr"));
    assertNull(getSiteConsent(siteKey));

    // Published without its settings saved: the default categories rule
    setLayout(siteKey, "ccSwitcher", "ccConsent");
    updateSiteProperties(siteKey);
    String defaultRules = getSiteConsent(siteKey);
    assertTrue(defaultRules, defaultRules.contains("\"embed-video\""));
    assertEquals("en,fr", getSiteLanguages(siteKey));

    saveConsent("ccConsent", Map.of("duration", "3"));
    assertTrue(getSiteConsent(siteKey).contains("\"months\":3"));
    assertEquals("en,fr", getSiteLanguages(siteKey));

    // Removed: the site has no rule, and keeps its languages
    setLayout(siteKey, "ccSwitcher");
    updateSiteProperties(siteKey);
    assertNull(getSiteConsent(siteKey));
    assertEquals("en,fr", getSiteLanguages(siteKey));

    // Saved while it is not in the published layout: still none
    saveConsent("ccConsent", Map.of("duration", "12"));
    assertNull(getSiteConsent(siteKey));
  }

  @Test
  public void testAConsentPublishedBeforeItsFirstRenderRulesTheSite() throws Exception {
    SiteKey siteKey = newSite("ccPendingSite");
    // Published by a tool that renders nothing: its window has no block yet
    setLayout(siteKey, "ccPending");
    updateSiteProperties(siteKey);
    assertTrue(getSiteConsent(siteKey).contains("\"embed-video\""));
    assertFalse(getSiteConsent(siteKey).contains("ccPending"));

    // Its first render creates the block
    commitTransaction();
    try {
      contentBlockService.initBlock("ccPending", CookieConsentBlockTypePlugin.TYPE, siteKey);
      contentBlockService.updateSiteProperty("ccPending");
    } finally {
      restartTransaction();
    }
    assertTrue(getSiteConsent(siteKey).contains("\"embed-video\""));
    saveConsent("ccPending", Map.of("duration", "3"));
    assertTrue(getSiteConsent(siteKey).contains("\"block\":\"ccPending\""));
  }

  @Test
  public void testASwitcherNeverSavedDoesNotKeepTheLanguagesOfTheOneItReplaces() throws Exception {
    SiteKey siteKey = newSite("lsReplacedSite");
    newSwitcher(siteKey, "lsReplaced");
    setLayout(siteKey, "lsReplaced");
    save("lsReplaced", List.of("en", "fr"));
    updateSiteProperties(siteKey);
    assertEquals("en,fr", getSiteLanguages(siteKey));

    // Added in place of the first one, rendered by the editor, never saved
    newSwitcher(siteKey, "lsReplacing");
    setLayout(siteKey, "lsReplacing");
    updateSiteProperties(siteKey);
    assertNull(getSiteLanguages(siteKey));
  }

  @Test
  public void testACopiedSiteKeepsItsConsentRulesUntilItsFirstRender() throws Exception {
    SiteKey siteKey = newSite("ccCopiedSite");
    setLayout(siteKey, "ccCopied");
    commitTransaction();
    layoutService.updateSiteProperty(siteKey, CookieConsentBlockTypePlugin.SITE_CONSENT_PROPERTY, "{\"hash\":\"source\"}", null);
    restartTransaction();

    updateSiteProperties(siteKey);
    assertEquals("{\"hash\":\"source\"}", getSiteConsent(siteKey));

    // A copy that received no content, its source being one its maker may not
    // read: neither its first render nor a publication changes the rules
    commitTransaction();
    try {
      contentBlockService.initBlock("ccCopied", CookieConsentBlockTypePlugin.TYPE, siteKey);
      contentBlockService.updateSiteProperty("ccCopied");
    } finally {
      restartTransaction();
    }
    updateSiteProperties(siteKey);
    assertEquals("{\"hash\":\"source\"}", getSiteConsent(siteKey));

    commitTransaction();
    try {
      contentBlockService.initBlock("ccCopied", CookieConsentBlockTypePlugin.TYPE, siteKey);
      // Between the two writes, another visitor's page still waits for the consent
      assertEquals("{\"hash\":\"source\"}",
                   layoutService.getPortalConfig(siteKey).getProperty(CookieConsentBlockTypePlugin.SITE_CONSENT_PROPERTY));
      contentBlockService.writeCopiedBlock("ccCopied", Map.of("duration", "12"), Map.of(), 0);
    } finally {
      restartTransaction();
    }
    assertTrue(getSiteConsent(siteKey).contains("\"months\":12"));
  }

  @Test
  public void testOnlyAnEditorListsWhatAConsentCanCover() throws Exception {
    SiteKey siteKey = newSite("ccItemsSite");
    newSwitcher(siteKey, "ccItemsSwitcher");
    contentBlockService.initBlock("ccItemsConsent", CookieConsentBlockTypePlugin.TYPE, siteKey);
    restartTransaction();

    SiteConsentItems items = contentBlockService.getConsentItems("ccItemsConsent", ADMINISTRATOR);
    assertEquals("ccItemsSite", items.siteName());
    assertEquals(siteKey.getTypeName(), items.siteType());
    assertEquals(List.of("embed-video"), items.embeddedContents().stream().map(ConsentEmbeddedContent::id).toList());
    assertThrows(IllegalAccessException.class, () -> contentBlockService.getConsentItems("ccItemsConsent", READER));
    assertThrows(ObjectNotFoundException.class, () -> contentBlockService.getConsentItems("ccItemsSwitcher", ADMINISTRATOR));
    assertThrows(ObjectNotFoundException.class, () -> contentBlockService.getConsentItems("ccMissing", ADMINISTRATOR));
  }

  @Test
  public void testTheSwitcherIsWrittenInTheTransactionOfTheSiteLanguages() throws Exception {
    SiteKey siteKey = newSite("lsAtomicSite");
    newSwitcher(siteKey, "lsAtomicSwitcher");
    setLayout(siteKey, "lsAtomicSwitcher");
    save("lsAtomicSwitcher", List.of("en", "fr"));
    assertEquals("en,fr", getSiteLanguages(siteKey));

    // The block's write runs inside the transaction that writes the site's
    // languages, then fails: the block keeps its settings, rolled back with
    // that transaction. The site's languages aren't asserted: this test
    // container stores sites in memory (portal's InMemorySiteStorage), which no
    // rollback undoes; that the property is not committed when its work fails
    // is pinned on the database by portal's
    // TestDataStorage#testUpdateSitePropertyIsNotCommittedWhenItsWorkFails
    ContentBlockWriter failingWriter = spy(contentBlockWriter);
    doAnswer(invocation -> {
      invocation.callRealMethod();
      throw new IllegalStateException("Block write failure");
    }).when(failingWriter).writeBlock(anyString(), anyString());
    ReflectionTestUtils.setField((Object) AopTestUtils.getTargetObject(contentBlockSiteService), "contentBlockWriter", failingWriter);
    assertThrows(IllegalStateException.class, () -> save("lsAtomicSwitcher", List.of("fr", "en", "de")));
    assertEquals(List.of("en", "fr"), contentBlockService.getStoredSettings("lsAtomicSwitcher").get("languages"));
  }

  private void save(String name, List<String> languages) throws Exception {
    // A site property is written in a transaction of its own
    commitTransaction();
    try {
      contentBlockService.saveBlock(name, Map.of("languages", new ArrayList<>(languages)), ADMINISTRATOR);
    } finally {
      restartTransaction();
    }
  }

  private void saveConsent(String name, Map<String, Object> settings) throws Exception {
    commitTransaction();
    try {
      contentBlockService.saveBlock(name, settings, ADMINISTRATOR);
    } finally {
      restartTransaction();
    }
  }

  private String getSiteConsent(SiteKey siteKey) {
    restartTransaction();
    return layoutService.getPortalConfig(siteKey).getProperty(CookieConsentBlockTypePlugin.SITE_CONSENT_PROPERTY);
  }

  private void updateSiteProperties(SiteKey siteKey) {
    commitTransaction();
    try {
      contentBlockSiteService.updateSiteProperties(siteKey);
    } finally {
      restartTransaction();
    }
  }

  private void commitTransaction() {
    EntityManager entityManager = getContainer().getComponentInstanceOfType(EntityManagerService.class).getEntityManager();
    if (entityManager != null && entityManager.getTransaction().isActive()) {
      entityManager.getTransaction().commit();
    }
  }

  private String getSiteLanguages(SiteKey siteKey) {
    restartTransaction();
    return layoutService.getPortalConfig(siteKey).getProperty(LocaleContextInfoUtils.SITE_LANGUAGES_PROPERTY);
  }

  private void newSwitcher(SiteKey siteKey, String name) {
    contentBlockService.initBlock(name, LanguageSwitcherBlockTypePlugin.TYPE, siteKey);
    restartTransaction();
  }

  private SiteKey newSite(String siteName) {
    if (layoutService.getPortalConfig("portal", siteName) == null) {
      PortalConfig portal = new PortalConfig();
      portal.setType("portal");
      portal.setName(siteName);
      portal.setLocale("en");
      portal.setLabel("Languages");
      portal.setAccessPermissions(new String[] { UserACL.EVERYONE });
      portal.setEditPermission(ADMINISTRATORS_GROUP);
      layoutService.create(portal);
      restartTransaction();
    }
    return SiteKey.portal(siteName);
  }

  private void setLayout(SiteKey siteKey, String... blockNames) {
    PortalConfig portalConfig = layoutService.getPortalConfig(siteKey);
    Container siteLayout = new Container();
    List<Application> windows = new ArrayList<>();
    for (String blockName : blockNames) {
      Application application = Application.createPortletApplication();
      application.setState(new TransientApplicationState(blockName.startsWith("cc") ? "content/CookieConsent" : "content/LanguageSwitcher",
                                                         new Portlet().putPreference(new Preference("name", blockName, false))));
      windows.add(application);
    }
    siteLayout.setChildren(new ArrayList<>(windows));
    portalConfig.setPortalLayout(siteLayout);
    layoutService.save(portalConfig);
    restartTransaction();
  }

}
