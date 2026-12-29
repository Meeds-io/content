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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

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

import io.meeds.content.activitylist.plugin.ActivityListEmailRendererPlugin;
import io.meeds.content.newsletter.constant.CampaignItemAccess;
import io.meeds.content.newsletter.constant.ContentLinkReaderKind;
import io.meeds.content.newsletter.constant.NewsletterContentWarning;
import io.meeds.content.newsletter.model.NewsletterCampaignItem;
import io.meeds.content.newsletter.model.NewsletterComposedLink;
import io.meeds.content.newsletter.model.NewsletterComposition;
import io.meeds.content.newsletter.model.NewsletterContentLinkReader;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.util.NewsletterContentLinkUtils;
import io.meeds.content.newsletter.util.NewsletterEmailSlotUtils;
import io.meeds.content.newsletter.model.NewsletterDraftPage;
import io.meeds.layout.constant.EmailNoNewContent;
import io.meeds.layout.model.ApplicationSettingsContext;
import io.meeds.layout.model.AudienceAccess;
import io.meeds.layout.model.EmailBlock;
import io.meeds.layout.model.EmailListedItem;
import io.meeds.layout.model.EmailPicture;
import io.meeds.layout.model.EmailRenderContext;
import io.meeds.layout.plugin.EmailRendererPlugin;
import io.meeds.layout.service.EmailRendererService;
import io.meeds.layout.service.LayoutDescriptionService;

@ExtendWith(MockitoExtension.class)
class NewsletterCampaignComposerTest {

  private static final PageKey       PAGE     = PageKey.parse("portal::newsletters::nl3_abc");

  private static final AudienceAccess AUDIENCE = AudienceAccess.editor("editor");

  /** Every user recipient is a member of the space of group /spaces/a */
  private static final Predicate<List<String>> INSIDE = groups -> groups.contains("/spaces/a");

  private static final Instant       DEADLINE = Instant.now().plusSeconds(3600);

  private static final Identity      EDITOR   = new Identity("editor");

  private static final String        LIST     = ActivityListEmailRendererPlugin.APPLICATION_KEY;

  private static final LocalDate     DAY      = LocalDate.of(2026, 12, 28);

  @Mock
  private NewsletterLayout           newsletterLayout;

  @Mock
  private EmailRendererService       emailRendererService;

  @Mock
  private ActivityListEmailRendererPlugin activityListEmailRenderer;

  @Spy
  private LayoutDescriptionService   layoutDescriptionService;

  @Mock
  private AttachmentService          attachmentService;

  @Mock
  private io.meeds.social.cms.service.ContentLinkPluginService contentLinkPluginService;

  @Mock
  private io.meeds.portal.permlink.service.PermanentLinkService permanentLinkService;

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

    NewsletterComposition composition = composer.compose(PAGE, "Weekly & <news>", AUDIENCE, INSIDE, "editor", DEADLINE);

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

  /** After the page's link, at the bottom of the email, saying what it does for each kind of recipient */
  @Test
  void testTheEmailEndsWithThePlaceOfTheUnsubscribeLink() throws Exception {
    page(section("grid-cols-xl-12", cell(12, window("a/A", "<p>1</p>"))));

    NewsletterEmailContent email = composer.compose(PAGE, "News", AUDIENCE, INSIDE, "editor", DEADLINE).email();

    String slots = NewsletterEmailSlotUtils.toPageLinkSlot("Read this newsletter online")
        + NewsletterEmailSlotUtils.toUnsubscribeSlot("Unsubscribe",
                                                     "{0} to stop receiving newsletters by email.",
                                                     "{0} to stop receiving this newsletter.");
    assertTrue(email.html().contains(slots + "</td>"), email.html());
  }

  @Test
  void testCellsThatExceedTheColumnsStartANewRowAndAnEmptySectionShowsNothing() throws Exception {
    page(section("grid-cols-xl-12", cell(6, window("a/A", "<p>1</p>")), cell(6, window("a/B", "<p>2</p>")), cell(12, window("a/C", "<p>3</p>"))),
         section("grid-cols-xl-12", cell(12, window("a/None", null))));

    String html = composer.compose(PAGE, "News", AUDIENCE, INSIDE, "editor", DEADLINE).email().html();

    assertTrue(html.matches("(?s).*<p>2</p></div></td></tr><tr><td[^>]*><div[^>]*><p>3</p>.*"), html);
    assertEquals(1, html.split("border-collapse", -1).length - 1, html);
  }

  @Test
  void testAnApplicationWithNoRendererOrStillStartingAtTheDeadlineIsLeftOut() throws Exception {
    page(cell(12, window("a/Shown", "<p>Shown</p>")), cell(12, window("a/Unknown", null)), cell(12, window("a/Starting", "<p>Starting</p>")));
    when(emailRendererService.getRenderer("a/Unknown")).thenReturn(null);
    EmailRendererPlugin starting = emailRendererService.getRenderer("a/Starting");
    when(starting.isReady()).thenReturn(false);

    assertEquals("Shown", composer.compose(PAGE, "News", AUDIENCE, INSIDE, "editor", Instant.now().minusSeconds(1)).email().text());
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

    NewsletterComposition composition = composer.compose(PAGE, "News", AUDIENCE, INSIDE, "editor", DEADLINE);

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

    assertThrows(IllegalStateException.class, () -> composer.compose(PAGE, "News", AUDIENCE, INSIDE, "editor", DEADLINE));

    when(newsletterLayout.readLivePage(PAGE, "editor")).thenReturn(null);
    assertThrows(IllegalStateException.class, () -> composer.compose(PAGE, "News", AUDIENCE, INSIDE, "editor", DEADLINE));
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

    NewsletterComposition composition = composer.compose(PAGE, "News", AUDIENCE, INSIDE, "editor", DEADLINE);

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

    NewsletterComposition composition = composer.compose(PAGE, "News", AUDIENCE, INSIDE, "editor", DEADLINE);

    assertTrue(composition.email().html().contains(">L’intranet</a>"), composition.email().html());
    assertTrue(composition.pictures().isEmpty());
  }

  @Test
  void testABlocksOwnTextIsKeptButOneWithAContentLink() throws Exception {
    page(cell(12, window("a/A", "")), cell(12, window("a/B", "")));
    when(emailRendererService.getRenderer("a/A").render(any())).thenReturn(new EmailBlock("<p>Html</p>", "Own text", null));
    when(emailRendererService.getRenderer("a/B").render(any())).thenReturn(new EmailBlock("<p><a data-object=\"news:7\">Secret</a></p>", "Secret", null));

    NewsletterComposition composition = composer.compose(PAGE, "News", AUDIENCE, INSIDE, "editor", DEADLINE);
    assertEquals("Own text\n\n(Access is restricted)", toPublicEmail(composition).text());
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

    NewsletterComposition composition = composer.compose(PAGE, "News", AUDIENCE, INSIDE, "editor", DEADLINE);

    String open = "Open <b> (https://platform.example/portal/news-detail?newsId=7&type=article)";
    String address = "https://platform.example/portal/news-detail?newsId=8&type=article";
    assertEquals(open + " " + open + " (Access is restricted) (Access is restricted) (Access is restricted) " + address, toPublicEmail(composition).text());
    String html = toPublicEmail(composition).html();
    assertTrue(html.contains(">Open &lt;b&gt;</a>"), html);
    assertFalse(html.contains("Secret"));
    assertFalse(composition.email().html().contains("Open") || composition.email().html().contains("restricted"), composition.email().html());
    verify(news, times(1)).getReaders("7", Locale.FRENCH);
  }

  @Test
  void testARenderersOwnPictureIsKeptUnderAReferenceOfItsOwn() throws Exception {
    EmailPicture icon = new EmailPicture("/links-icon/s/1", "image/png", () -> new ByteArrayInputStream(new byte[0]));
    page(cell(12, window("content/Links", "")), cell(12, window("content/Links2", "")));
    when(emailRendererService.getRenderer("content/Links").render(any())).thenReturn(new EmailBlock("<img src=\"/links-icon/s/1\">", null, List.of(icon)));
    when(emailRendererService.getRenderer("content/Links2").render(any())).thenReturn(new EmailBlock("<img src=\"/links-icon/s/1\">", null, List.of()));

    NewsletterComposition composition = composer.compose(PAGE, "News", AUDIENCE, INSIDE, "editor", DEADLINE);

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

  /** Who each title is for is stored with the campaign: no row, no title */
  @Test
  void testEachVersionOfAContentLinkHasTheReadersItIsFor() throws Exception {
    page(cell(12, window("a/A", "<p><content-link>/notes:1</content-link><content-link>/notes:2</content-link><content-link>/notes:3</content-link>"
        + "<content-link>/notes:4</content-link><content-link>/notes:5</content-link></p>")));
    io.meeds.social.cms.plugin.ContentLinkPlugin notes = mock(io.meeds.social.cms.plugin.ContentLinkPlugin.class);
    when(contentLinkPluginService.getPlugin("notes")).thenReturn(notes);
    when(notes.getReaders("1", Locale.FRENCH)).thenReturn(new io.meeds.social.cms.model.ContentLinkReaders(true, List.of("/spaces/z"), "All", "/open"));
    when(notes.getReaders("2", Locale.FRENCH)).thenReturn(new io.meeds.social.cms.model.ContentLinkReaders(false, List.of("/spaces/a", "/spaces/b"), "Inside", null));
    when(notes.getReaders("3", Locale.FRENCH)).thenReturn(new io.meeds.social.cms.model.ContentLinkReaders(false, List.of("/spaces/c"), "Outside", null));
    when(notes.getReaders("4", Locale.FRENCH)).thenReturn(new io.meeds.social.cms.model.ContentLinkReaders(true, null, "No address", null));
    when(notes.getReaders("5", Locale.FRENCH)).thenReturn(io.meeds.social.cms.model.ContentLinkReaders.UNKNOWN);
    when(permanentLinkService.getLink(any())).thenAnswer(call -> {
      String id = call.<io.meeds.portal.permlink.model.PermanentLinkObject> getArgument(0).getObjectId();
      return id.equals("4") ? null : "/portal/notes/" + id;
    });

    List<NewsletterComposedLink> links = composer.compose(PAGE, "News", AUDIENCE, INSIDE, "editor", DEADLINE).links();

    assertEquals(List.of(new NewsletterContentLinkReader("notes", "1", ContentLinkReaderKind.ALL_USERS, ""),
                         new NewsletterContentLinkReader("notes", "1", ContentLinkReaderKind.ADDRESS, "")),
                 links.get(0).readers());
    assertEquals("https://platform.example/portal/notes/1", links.get(0).versions().usersAddress());
    assertEquals("https://platform.example/open", links.get(0).versions().publicAddress());
    assertEquals(List.of(new NewsletterContentLinkReader("notes", "2", ContentLinkReaderKind.GROUP, "/spaces/a"),
                         new NewsletterContentLinkReader("notes", "2", ContentLinkReaderKind.GROUP, "/spaces/b")),
                 links.get(1).readers());
    assertEquals("(Access is restricted)", links.get(1).versions().toPublicLink().text());
    for (NewsletterComposedLink link : links.subList(2, 5)) {
      assertTrue(link.readers().isEmpty());
      assertNull(link.versions().title());
      assertEquals("(Access is restricted)", link.versions().toUsersLink().text());
    }
  }

  @Test
  void testTheListedItemsAreKeptOnceWithTheirNarrowestAccess() throws Exception {
    page(cell(12, window("a/A", "")), cell(12, window("a/B", "")));
    when(emailRendererService.getRenderer("a/A").render(any())).thenReturn(listing(EmailListedItem.ofAllUsers("news", "1"),
                                                                                  EmailListedItem.ofSpace("activity", "2", 5),
                                                                                  EmailListedItem.ofSpace("activity", "3", 5),
                                                                                  EmailListedItem.ofNoUser("activity", "4")));
    when(emailRendererService.getRenderer("a/B").render(any())).thenReturn(listing(EmailListedItem.ofSpace("news", "1", 6),
                                                                                  EmailListedItem.ofSpace("activity", "2", 6),
                                                                                  EmailListedItem.ofSpace("activity", "3", 5)));

    assertEquals(List.of(new NewsletterCampaignItem(0, "news", "1", CampaignItemAccess.SPACE, 6, false),
                         new NewsletterCampaignItem(0, "activity", "2", CampaignItemAccess.NO_USER, 0, false),
                         new NewsletterCampaignItem(0, "activity", "3", CampaignItemAccess.SPACE, 5, false),
                         new NewsletterCampaignItem(0, "activity", "4", CampaignItemAccess.NO_USER, 0, false)),
                 composer.compose(PAGE, "News", AUDIENCE, INSIDE, "editor", DEADLINE).items());
  }

  /** Its managers are warned on this answer: it says nothing while an Activity List lists a content, one of selected contents included */
  @Test
  void testTheEmailWarnsOfNothingNewWhenAPeriodListsNothingAndNoActivityListListsAContent() throws Exception {
    page(cell(12, window(LIST, "")), cell(12, window(LIST, "")), cell(12, window("a/C", "<p>Text</p>")));
    EmailRendererPlugin lists = emailRendererService.getRenderer(LIST);
    when(lists.render(any())).thenReturn(EmailBlock.noNewContent(EmailNoNewContent.NOTHING_PUBLISHED), EmailBlock.noNewContent(EmailNoNewContent.LIST_CUT));

    NewsletterComposition composition = composer.compose(PAGE, "News", AUDIENCE, INSIDE, "editor", DEADLINE);

    assertEquals(NewsletterContentWarning.NOTHING_NEW, composition.warning());
    assertTrue(composition.items().isEmpty());
    // The block that says why shows nothing; the others are composed as ever
    assertTrue(composition.email().html().contains("<p>Text</p>"), composition.email().html());

    // A list of selected contents that lists none says nothing: the period that lists nothing still warns
    when(lists.render(any())).thenReturn(EmailBlock.noNewContent(EmailNoNewContent.NOTHING_OPEN), (EmailBlock) null);
    assertEquals(NewsletterContentWarning.NOTHING_NEW, composer.compose(PAGE, "News", AUDIENCE, INSIDE, "editor", DEADLINE).warning());

    // One list lists a content: the newsletter has something new
    when(lists.render(any())).thenReturn(EmailBlock.noNewContent(EmailNoNewContent.NOTHING_PUBLISHED), listing(EmailListedItem.ofAllUsers("news", "1")));
    assertNull(composer.compose(PAGE, "News", AUDIENCE, INSIDE, "editor", DEADLINE).warning());
  }

  /** The missing selection is told first, whatever the other lists list: that list never lists anything */
  @Test
  void testTheEmailWarnsOfAMissingSelectionBeforeAnythingElse() throws Exception {
    page(cell(12, window(LIST, "")), cell(12, window(LIST, "")));
    windows.get(0).setPreferences(Map.of("name", "unset"));
    lenient().when(activityListEmailRenderer.hasNoSelection(Map.of("name", "unset"))).thenReturn(true);
    EmailRendererPlugin lists = emailRendererService.getRenderer(LIST);
    when(lists.render(any())).thenReturn(EmailBlock.noNewContent(EmailNoNewContent.NOTHING_PUBLISHED), listing(EmailListedItem.ofAllUsers("news", "1")));

    assertEquals(NewsletterContentWarning.NO_SELECTION, composer.compose(PAGE, "News", AUDIENCE, INSIDE, "editor", DEADLINE).warning());

    when(lists.render(any())).thenReturn(EmailBlock.noNewContent(EmailNoNewContent.NOTHING_PUBLISHED), EmailBlock.noNewContent(EmailNoNewContent.NOTHING_PUBLISHED));
    assertEquals(NewsletterContentWarning.NO_SELECTION, composer.compose(PAGE, "News", AUDIENCE, INSIDE, "editor", DEADLINE).warning());
  }

  /** With no list of a period, an email that lists nothing is the email its managers designed; another application's block is not read for the warning */
  @Test
  void testAnEmailWithNoActivityListOfAPeriodNeverWarns() throws Exception {
    page(cell(12, window(LIST, null)), cell(12, window("a/A", "")), cell(12, window("a/C", "<p>Text</p>")));
    when(emailRendererService.getRenderer("a/A").render(any())).thenReturn(EmailBlock.noNewContent(EmailNoNewContent.NOTHING_PUBLISHED));
    lenient().when(activityListEmailRenderer.hasNoSelection(any())).thenReturn(false);

    assertNull(composer.compose(PAGE, "News", AUDIENCE, INSIDE, "editor", DEADLINE).warning());
    // Asked of the Activity List's window alone
    verify(activityListEmailRenderer, times(1)).hasNoSelection(any());
  }

  /**
   * What a campaign composed that day would warn of: the Activity Lists are
   * read as the editor for the audience, on that day, and no other block is.
   * The lists answer for that day alone: read on another, they say nothing and
   * the warning is lost.
   */
  @Test
  void testTheWarningOfACampaignToComeReadsTheActivityListsAloneOnItsDay() throws Exception {
    page(cell(12, window(LIST, "")), cell(12, window(LIST, "")), cell(12, window("a/C", "<p>Text</p>")));
    EmailRendererPlugin lists = emailRendererService.getRenderer(LIST);
    EmailRendererPlugin other = emailRendererService.getRenderer("a/C");
    lenient().when(activityListEmailRenderer.render(any(), eq(DAY))).thenReturn(EmailBlock.noNewContent(EmailNoNewContent.NOTHING_PUBLISHED), (EmailBlock) null);

    assertEquals(NewsletterContentWarning.NOTHING_NEW, composer.getContentWarning(PAGE, AUDIENCE, "editor", DAY));

    ArgumentCaptor<EmailRenderContext> context = ArgumentCaptor.forClass(EmailRenderContext.class);
    verify(activityListEmailRenderer, times(2)).render(context.capture(), eq(DAY));
    assertSame(EDITOR, context.getValue().identity());
    assertSame(AUDIENCE, context.getValue().audienceAccess());
    assertEquals(Map.of("name", "setting"), context.getValue().preferences());
    assertEquals("https://platform.example", context.getValue().baseUrl());
    verify(lists, never()).render(any());
    verify(other, never()).render(any());

    // One list lists a content on that day
    lenient().when(activityListEmailRenderer.render(any(), eq(DAY))).thenReturn(EmailBlock.noNewContent(EmailNoNewContent.NOTHING_OPEN), listing(EmailListedItem.ofAllUsers("news", "1")));
    assertNull(composer.getContentWarning(PAGE, AUDIENCE, "editor", DAY));

    // The missing selection first
    windows.get(1).setPreferences(Map.of("name", "unset"));
    lenient().when(activityListEmailRenderer.hasNoSelection(Map.of("name", "unset"))).thenReturn(true);
    lenient().when(activityListEmailRenderer.render(any(), eq(DAY))).thenReturn(listing(EmailListedItem.ofAllUsers("news", "1")), EmailBlock.noNewContent(EmailNoNewContent.NOTHING_PUBLISHED));
    assertEquals(NewsletterContentWarning.NO_SELECTION, composer.getContentWarning(PAGE, AUDIENCE, "editor", DAY));
  }

  @Test
  void testACampaignToComeWarnsOfNothingWithNoActivityListOfAPeriodOrNoPageStored() throws Exception {
    page(cell(12, window(LIST, null)), cell(12, window("a/C", "<p>Text</p>")));

    assertNull(composer.getContentWarning(PAGE, AUDIENCE, "editor", DAY));

    when(newsletterLayout.readLivePage(PAGE, "editor")).thenReturn(null);
    assertNull(composer.getContentWarning(PAGE, AUDIENCE, "editor", DAY));
  }

  private static EmailBlock listing(EmailListedItem... items) {
    return new EmailBlock("<p>List</p>", null, null, null, List.of(items));
  }

  private static NewsletterEmailContent toPublicEmail(NewsletterComposition composition) {
    return NewsletterContentLinkUtils.toPublicEmail(composition.email(), composition.links());
  }

}
