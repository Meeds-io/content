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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.file.model.FileItem;
import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.Container;
import org.exoplatform.portal.config.model.ModelObject;
import org.exoplatform.portal.config.model.ModelStyle;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.services.resources.LocaleConfig;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.services.resources.ResourceBundleService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.attachment.model.ObjectAttachmentDetail;

import io.meeds.content.newsletter.model.NewsletterComposition;
import io.meeds.content.newsletter.model.NewsletterDraftPage;
import io.meeds.layout.model.ApplicationSettingsContext;
import io.meeds.layout.model.AudienceAccess;
import io.meeds.layout.model.EmailBlock;
import io.meeds.layout.model.EmailPicture;
import io.meeds.layout.model.EmailRenderContext;
import io.meeds.layout.plugin.EmailRendererPlugin;
import io.meeds.layout.service.EmailRendererService;
import io.meeds.layout.service.LayoutDescriptionService;

@ExtendWith(MockitoExtension.class)
class NewsletterCampaignComposerTest {

  private static final PageKey       PAGE     = PageKey.parse("portal::newsletters::nl3_abc");

  private static final AudienceAccess AUDIENCE = AudienceAccess.editor("editor");

  private static final Instant       DEADLINE = Instant.now().plusSeconds(3600);

  private static final Identity      EDITOR   = new Identity("editor");

  @Mock
  private NewsletterLayout           newsletterLayout;

  @Mock
  private EmailRendererService       emailRendererService;

  @Spy
  private LayoutDescriptionService   layoutDescriptionService;

  @Mock
  private AttachmentService          attachmentService;

  @Mock
  private io.meeds.social.cms.service.ContentLinkPluginService contentLinkPluginService;

  @Mock
  private FileService                fileService;

  @Mock
  private LocaleConfigService        localeConfigService;

  @Mock
  private ResourceBundleService      resourceBundleService;

  @Mock
  private UserACL                    userAcl;

  @Spy
  @InjectMocks
  private NewsletterCampaignComposer composer;

  private final List<Application>                applications = new ArrayList<>();

  private final List<ApplicationSettingsContext> windows      = new ArrayList<>();

  private String                                 domain;

  @BeforeEach
  void setUp() {
    domain = System.setProperty("gatein.email.domain.url", "https://platform.example");
    LocaleConfig locale = mock(LocaleConfig.class);
    lenient().when(locale.getLocale()).thenReturn(Locale.FRENCH);
    lenient().when(localeConfigService.getDefaultLocaleConfig()).thenReturn(locale);
    lenient().when(userAcl.getUserIdentity("editor")).thenReturn(EDITOR);
  }

  @AfterEach
  void restoreDomain() {
    if (domain == null) {
      System.clearProperty("gatein.email.domain.url");
    } else {
      System.setProperty("gatein.email.domain.url", domain);
    }
  }

  @Test
  void testEachWindowIsRenderedAsTheEditorInTheDefaultLanguageInItsColumn() throws Exception {
    Container section = section("FlexContainer grid-cols-xl-12", cell(8, window("notes/NotePageView", "<p>Left</p>")), cell(4, window("content/Image", "<p>Right</p>")));
    ModelStyle style = new ModelStyle();
    style.setBackgroundColor("#336699");
    section.setCssStyle(style);
    page(section);

    NewsletterComposition composition = composer.compose(PAGE, "Weekly & <news>", AUDIENCE, "editor", DEADLINE);

    String html = composition.email().html();
    assertTrue(html.indexOf("Left") < html.indexOf("Right"), html);
    assertTrue(html.contains("<td width=\"66%\" colspan=\"8\"") && html.contains("<td width=\"33%\" colspan=\"4\""), html);
    assertTrue(html.contains("background-color:#336699"), html);
    assertTrue(html.contains("<html lang=\"fr\">") && html.contains("<title>Weekly &amp; &lt;news&gt;</title>"), html);
    assertEquals("Weekly & <news>", composition.email().subject());
    assertEquals("Left\n\nRight", composition.email().text());
    ArgumentCaptor<EmailRenderContext> context = ArgumentCaptor.forClass(EmailRenderContext.class);
    verify(emailRendererService.getRenderer("notes/NotePageView")).render(context.capture());
    assertSame(EDITOR, context.getValue().identity());
    assertSame(AUDIENCE, context.getValue().audienceAccess());
    assertEquals("https://platform.example", context.getValue().baseUrl());
    assertEquals(Map.of("name", "setting"), context.getValue().preferences());
  }

  @Test
  void testCellsThatExceedTheColumnsStartANewRowAndAnEmptySectionShowsNothing() throws Exception {
    page(section("grid-cols-xl-12", cell(6, window("a/A", "<p>1</p>")), cell(6, window("a/B", "<p>2</p>")), cell(12, window("a/C", "<p>3</p>"))),
         section("grid-cols-xl-12", cell(12, window("a/None", null))));

    String html = composer.compose(PAGE, "News", AUDIENCE, "editor", DEADLINE).email().html();

    assertTrue(html.matches("(?s).*<p>2</p></div></td></tr><tr><td[^>]*><div[^>]*><p>3</p>.*"), html);
    assertEquals(1, html.split("border-collapse", -1).length - 1, html);
  }

  @Test
  void testAnApplicationWithNoRendererOrStillStartingAtTheDeadlineIsLeftOut() throws Exception {
    page(cell(12, window("a/Shown", "<p>Shown</p>")), cell(12, window("a/Unknown", null)), cell(12, window("a/Starting", "<p>Starting</p>")));
    when(emailRendererService.getRenderer("a/Unknown")).thenReturn(null);
    EmailRendererPlugin starting = emailRendererService.getRenderer("a/Starting");
    when(starting.isReady()).thenReturn(false);

    assertEquals("Shown", composer.compose(PAGE, "News", AUDIENCE, "editor", Instant.now().minusSeconds(1)).email().text());
    verify(starting, never()).render(any());
  }

  /** The introduction comes first on the page and is written last, from what the others list */
  @Test
  void testABlockWrittenFromTheOthersIsRenderedLastInItsPlaceOnceItsAddOnIsReady() throws Exception {
    page(cell(12, window("ai-agent/AiIntroduction", "")), cell(12, window("content/ActivityList", "")), cell(12, window("content/ActivityList2", "")));
    EmailRendererPlugin introduction = emailRendererService.getRenderer("ai-agent/AiIntroduction");
    when(introduction.isReady()).thenReturn(false, false, true);
    lenient().when(introduction.isWrittenFromItems()).thenReturn(true);
    when(introduction.render(any())).thenReturn(new EmailBlock("<p>Intro</p>", null, null));
    when(emailRendererService.getRenderer("content/ActivityList").render(any())).thenReturn(new EmailBlock("<p>List</p>", null, List.of("One"), null));
    when(emailRendererService.getRenderer("content/ActivityList2").render(any())).thenReturn(new EmailBlock("<p>List 2</p>", null, List.of("Two"), null));
    doNothing().when(composer).pause();

    NewsletterComposition composition = composer.compose(PAGE, "News", AUDIENCE, "editor", DEADLINE);

    assertEquals("Intro\n\nList\n\nList 2", composition.email().text());
    ArgumentCaptor<EmailRenderContext> context = ArgumentCaptor.forClass(EmailRenderContext.class);
    verify(introduction).render(context.capture());
    assertEquals(List.of("One", "Two"), context.getValue().items());
    assertEquals(DEADLINE, context.getValue().deadline());
  }

  @Test
  void testABlockThatCantBeReadFailsTheWholeCompositionAndSoDoesAMissingPage() throws Exception {
    page(cell(12, window("a/A", "<p>1</p>")));
    when(emailRendererService.getRenderer("a/A").render(any())).thenThrow(new IllegalStateException("storage down"));

    assertThrows(IllegalStateException.class, () -> composer.compose(PAGE, "News", AUDIENCE, "editor", DEADLINE));

    when(newsletterLayout.readLivePage(PAGE, "editor")).thenReturn(null);
    assertThrows(IllegalStateException.class, () -> composer.compose(PAGE, "News", AUDIENCE, "editor", DEADLINE));
  }

  @Test
  void testAPlatformPictureIsReadWithTheEditorsRightAndAnExternalOneKept() throws Exception {
    page(cell(12, window("a/A", "<img src=\"/portal/rest/v1/social/attachments/wikiPage/5/42?size=0x0\">"
        + "<img src=\"https://platform.example/portal/rest/v1/social/attachments/wikiPage/5/43\">"
        + "<img src=\"/portal/rest/v1/social/attachments/wikiPage/5/44\"><img src=\"/portal/rest/v1/social/attachments/wikiPage/5/45\">"
        + "<img src=\"https://example.com/logo.png\"><img src=\"data:image/png;base64,AAAA\"><img src=\"/portal/other.png\">"
        + "<img src=\"https://platform.example/portal/other.png\"><img src=\"cid:x\">")));
    when(attachmentService.getAttachment("wikiPage", "5", "42", EDITOR)).thenReturn(attachment("42", "image/png"));
    when(attachmentService.getAttachment("wikiPage", "5", "43", EDITOR)).thenReturn(attachment("43", "image/JPEG"));
    when(attachmentService.getAttachment("wikiPage", "5", "44", EDITOR)).thenThrow(new IllegalAccessException("refused"));
    when(attachmentService.getAttachment("wikiPage", "5", "45", EDITOR)).thenReturn(attachment("45", "image/svg+xml"));
    when(fileService.getFile(42)).thenReturn(new FileItem(42L, "a", "image/png", "x", 2, null, "", false, new ByteArrayInputStream(new byte[] { 1, 2 })));

    NewsletterComposition composition = composer.compose(PAGE, "News", AUDIENCE, "editor", DEADLINE);

    String html = composition.email().html();
    assertEquals(2, composition.pictures().size());
    assertEquals(3, html.split("<img ", -1).length - 1, html);
    assertTrue(html.contains("<img src=\"" + composition.pictures().get(0).reference() + "\">"), html);
    assertTrue(html.contains("<img src=\"https://example.com/logo.png\">"), html);
    assertFalse(html.contains("attachments"), html);
    assertArrayEquals(new byte[] { 1, 2 }, composition.pictures().get(0).source().open().readAllBytes());
    verify(attachmentService, never()).getAttachment(anyString(), anyString(), anyString());
  }

  @Test
  void testALinkShownByAnIconAnEmailCantShowKeepsItsName() throws Exception {
    EmailPicture icon = new EmailPicture("/links-icon/s/1", "image/svg+xml", () -> new ByteArrayInputStream(new byte[0]));
    page(cell(12, window("content/Links", "")));
    when(emailRendererService.getRenderer("content/Links").render(any())).thenReturn(new EmailBlock("<a href=\"https://example.com\"><img src=\"/links-icon/s/1\" alt=\"L’intranet\"></a>", null, List.of(icon)));

    NewsletterComposition composition = composer.compose(PAGE, "News", AUDIENCE, "editor", DEADLINE);

    assertTrue(composition.email().html().contains(">L’intranet</a>"), composition.email().html());
    assertTrue(composition.pictures().isEmpty());
  }

  @Test
  void testABlocksOwnTextIsKeptButOneWithAContentLink() throws Exception {
    page(cell(12, window("a/A", "")), cell(12, window("a/B", "")));
    when(emailRendererService.getRenderer("a/A").render(any())).thenReturn(new EmailBlock("<p>Html</p>", "Own text", null));
    when(emailRendererService.getRenderer("a/B").render(any())).thenReturn(new EmailBlock("<p><a data-object=\"news:7\">Secret</a></p>", "Secret", null));

    assertEquals("Own text\n\n(Access is restricted)", composer.compose(PAGE, "News", AUDIENCE, "editor", DEADLINE).email().text());
  }

  /** The email may be read by anyone it is sent to: a title is shown only when it opens for them too */
  @Test
  void testAContentLinkShowsItsTitleOnlyWhenItOpensWithNoSignIn() throws Exception {
    page(cell(12, window("a/A", "<p><content-link>/news:7</content-link> <a data-object=\"news:7\">Old</a> <content-link>/notes:5</content-link> "
        + "<content-link>/task:1</content-link> <content-link>/document:9</content-link> <content-link>/news:8</content-link></p>")));
    io.meeds.social.cms.plugin.ContentLinkPlugin news = mock(io.meeds.social.cms.plugin.ContentLinkPlugin.class);
    io.meeds.social.cms.plugin.ContentLinkPlugin others = mock(io.meeds.social.cms.plugin.ContentLinkPlugin.class);
    when(contentLinkPluginService.getPlugin("news")).thenReturn(news);
    when(contentLinkPluginService.getPlugin("notes")).thenReturn(others);
    when(contentLinkPluginService.getPlugin("document")).thenReturn(others);
    when(contentLinkPluginService.getPlugin("task")).thenThrow(new IllegalStateException("no plugin"));
    when(news.getReaders("7", Locale.FRENCH)).thenReturn(new io.meeds.social.cms.model.ContentLinkReaders(true, null, "Open <b>", "/portal/news-detail?newsId=7&type=article"));
    when(news.getReaders("8", Locale.FRENCH)).thenReturn(new io.meeds.social.cms.model.ContentLinkReaders(true, null, " ", "/portal/news-detail?newsId=8&type=article"));
    when(others.getReaders("5", Locale.FRENCH)).thenReturn(new io.meeds.social.cms.model.ContentLinkReaders(true, null, "Secret note", null));
    when(others.getReaders("9", Locale.FRENCH)).thenThrow(new IllegalStateException("storage"));

    NewsletterComposition composition = composer.compose(PAGE, "News", AUDIENCE, "editor", DEADLINE);

    String open = "Open <b> (https://platform.example/portal/news-detail?newsId=7&type=article)";
    String address = "/portal/news-detail?newsId=8&type=article";
    assertEquals(open + " " + open + " (Access is restricted) (Access is restricted) (Access is restricted) " + address + " (https://platform.example" + address + ")",
                 composition.email().text());
    assertTrue(composition.email().html().contains(">Open &lt;b&gt;</a>"), composition.email().html());
    assertFalse(composition.email().html().contains("Secret"));
    verify(news, times(1)).getReaders("7", Locale.FRENCH);
  }

  @Test
  void testARenderersOwnPictureIsKeptUnderAReferenceOfItsOwn() throws Exception {
    EmailPicture icon = new EmailPicture("/links-icon/s/1", "image/png", () -> new ByteArrayInputStream(new byte[0]));
    page(cell(12, window("content/Links", "")), cell(12, window("content/Links2", "")));
    when(emailRendererService.getRenderer("content/Links").render(any())).thenReturn(new EmailBlock("<img src=\"/links-icon/s/1\">", null, List.of(icon)));
    when(emailRendererService.getRenderer("content/Links2").render(any())).thenReturn(new EmailBlock("<img src=\"/links-icon/s/1\">", null, List.of()));

    NewsletterComposition composition = composer.compose(PAGE, "News", AUDIENCE, "editor", DEADLINE);

    assertEquals(1, composition.pictures().size());
    assertEquals(1, composition.email().html().split("<img ", -1).length - 1);
    assertFalse(composition.email().html().contains("links-icon"));
  }

  private ObjectAttachmentDetail attachment(String id, String mimeType) {
    ObjectAttachmentDetail attachment = new ObjectAttachmentDetail();
    attachment.setId(id);
    attachment.setMimetype(mimeType);
    return attachment;
  }

  private void page(ModelObject... children) {
    Page page = new Page();
    page.setChildren(new ArrayList<>(List.of(children)));
    when(newsletterLayout.readLivePage(PAGE, "editor")).thenReturn(new NewsletterDraftPage(page, applications, windows));
  }

  private Container section(String cssClass, Container... cells) {
    Container section = new Container();
    section.setTemplate("FlexContainer");
    section.setCssClass(cssClass);
    section.setChildren(new ArrayList<>(List.of(cells)));
    return section;
  }

  private Container cell(int span, Application window) {
    Container cell = new Container();
    cell.setTemplate("CellContainer");
    cell.setCssClass("grid-cell-colspan-xl-" + span);
    cell.setChildren(new ArrayList<>(List.of(window)));
    return cell;
  }

  private Application window(String contentId, String html) throws Exception {
    Application window = new Application();
    ApplicationSettingsContext context = new ApplicationSettingsContext();
    context.setContentId(contentId);
    context.setPreferences(Map.of("name", "setting"));
    applications.add(window);
    windows.add(context);
    EmailRendererPlugin renderer = mock(EmailRendererPlugin.class);
    lenient().when(renderer.isReady()).thenReturn(true);
    lenient().when(renderer.render(any())).thenReturn(html == null ? null : new EmailBlock(html, null, null));
    lenient().when(emailRendererService.getRenderer(contentId)).thenReturn(renderer);
    return window;
  }

}
