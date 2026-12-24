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

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.lang3.StringUtils;
import org.jsoup.nodes.Element;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import org.exoplatform.commons.file.model.FileItem;
import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.commons.file.services.FileStorageException;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.Container;
import org.exoplatform.portal.config.model.ModelObject;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.services.resources.ResourceBundleService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.attachment.model.ObjectAttachmentDetail;

import io.meeds.content.newsletter.model.NewsletterComposition;
import io.meeds.content.newsletter.model.NewsletterContentLink;
import io.meeds.content.newsletter.model.NewsletterDraftPage;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.util.NewsletterEmailHtmlUtils;
import io.meeds.layout.model.ApplicationSettingsContext;
import io.meeds.layout.model.AudienceAccess;
import io.meeds.layout.model.EmailBlock;
import io.meeds.layout.model.EmailPicture;
import io.meeds.layout.model.EmailRenderContext;
import io.meeds.layout.plugin.EmailRendererPlugin;
import io.meeds.layout.service.EmailRendererService;
import io.meeds.layout.service.LayoutDescriptionService;
import io.meeds.social.cms.model.ContentLinkReaders;
import io.meeds.social.cms.plugin.ContentLinkPlugin;
import io.meeds.social.cms.service.ContentLinkPluginService;

/**
 * Composes a newsletter's live page into one email: its sections and columns
 * as nested tables styled inline, each window by its application's renderer,
 * and the text part, a block's own or made from its HTML. It writes nothing.
 */
@Component
@Profile("layout")
public class NewsletterCampaignComposer {

  private static final Log          LOG                     = ExoLogger.getLogger(NewsletterCampaignComposer.class);

  static final String               CONTENT_LINK_BUNDLE     = "locale.portlet.Portlets";

  static final String               CONTENT_LINK_TYPES_BUNDLE = "locale.portlet.ContentLink";

  static final String               RESTRICTED_ACCESS_KEY   = "contentLink.restrictedAccess";

  private static final String       RESTRICTED_ACCESS_LABEL = "(Access is restricted)";

  private static final List<String> PICTURE_TYPES           = List.of("image/png", "image/jpeg", "image/gif", "image/webp");

  private static final Pattern      ATTACHMENT_PATH         =
                                                    Pattern.compile("^/[^/]+/rest/v1/social/attachments/([^/?#]+)/([^/?#]+)/(\\d+)(?:[?#].*)?$");

  private static final String       TABLE                   =
                                          "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\"";

  private static final long         READY_READ_PERIOD       = 1000;

  private static final int          WIDTH                   = 640;

  @Autowired
  private NewsletterLayout          newsletterLayout;

  @Autowired
  private EmailRendererService      emailRendererService;

  @Autowired
  private LayoutDescriptionService  layoutDescriptionService;

  @Autowired
  private AttachmentService         attachmentService;

  @Autowired
  private ContentLinkPluginService  contentLinkPluginService;

  @Autowired
  private FileService               fileService;

  @Autowired
  private LocaleConfigService       localeConfigService;

  @Autowired
  private ResourceBundleService     resourceBundleService;

  @Autowired
  private UserACL                   userAcl;

  /**
   * @param  livePage       the newsletter's live page
   * @param  subject        the email's subject
   * @param  audienceAccess for whom a list of contents is shown
   * @param  editor         the user every content is read as
   * @param  deadline       when a block that waits for an answer, or for its
   *                          add-on to start, is left out
   * @return                the email, its pictures not copied yet
   * @throws Exception      when the page is not stored or a block can't be
   *                        read
   */
  public NewsletterComposition compose(PageKey livePage,
                                       String subject,
                                       AudienceAccess audienceAccess,
                                       String editor,
                                       Instant deadline) throws Exception { // NOSONAR a renderer declares Exception
    NewsletterDraftPage page = newsletterLayout.readLivePage(livePage, editor);
    if (page == null) {
      throw new IllegalStateException(String.format("Newsletter page %s is not stored", livePage.format()));
    }
    Locale locale = localeConfigService.getDefaultLocaleConfig().getLocale();
    String baseUrl = StringUtils.removeEnd(CommonsUtils.getCurrentDomain(), "/");
    Identity identity = userAcl.getUserIdentity(editor);
    Map<String, NewsletterContentLink> resolvedLinks = new HashMap<>();
    Function<String, NewsletterContentLink> contentLinks = name -> resolvedLinks.computeIfAbsent(name, n -> resolveContentLink(n, locale));

    List<EmailPicture> pictures = new ArrayList<>();
    String[] texts = new String[page.applications().size()];
    Map<Application, String> blocks = new IdentityHashMap<>();
    List<String> items = new ArrayList<>();
    List<Integer> lastWindows = new ArrayList<>();
    for (int i = 0; i < page.applications().size(); i++) {
      ApplicationSettingsContext window = page.windows().get(i);
      EmailRendererPlugin renderer = emailRendererService.getRenderer(window.getContentId());
      if (renderer != null && renderer.isReady() && !renderer.isWrittenFromItems()) {
        EmailBlock block = renderer.render(new EmailRenderContext(window.getPreferences(), locale, baseUrl, audienceAccess, identity));
        if (isShown(block)) {
          items.addAll(block.items());
          texts[i] = addBlock(page.applications().get(i), block, blocks, pictures, contentLinks, baseUrl, identity);
        }
      } else if (renderer != null) {
        lastWindows.add(i);
      }
    }
    for (int i : lastWindows) {
      ApplicationSettingsContext window = page.windows().get(i);
      EmailRendererPlugin renderer = emailRendererService.getRenderer(window.getContentId());
      if (!awaitReady(renderer, deadline)) {
        LOG.info("{} is not ready: the email of page {} is composed without it", window.getContentId(), livePage.format());
        continue;
      }
      EmailBlock block = renderer.render(new EmailRenderContext(window.getPreferences(), locale, baseUrl, audienceAccess, identity, items, deadline));
      if (isShown(block)) {
        texts[i] = addBlock(page.applications().get(i), block, blocks, pictures, contentLinks, baseUrl, identity);
      }
    }
    String text = Stream.of(texts).filter(StringUtils::isNotBlank).collect(Collectors.joining("\n\n"));
    return new NewsletterComposition(new NewsletterEmailContent(subject, toDocument(subject, locale, renderChildren(page.page(), blocks)), text), pictures);
  }

  void pause() throws InterruptedException {
    Thread.sleep(READY_READ_PERIOD);
  }

  private static boolean isShown(EmailBlock block) {
    return block != null && StringUtils.isNotBlank(block.html());
  }

  /** An add-on that is still starting is waited for until the deadline, then left out */
  private boolean awaitReady(EmailRendererPlugin renderer, Instant deadline) throws InterruptedException {
    while (!renderer.isReady()) {
      if (!Instant.now().isBefore(deadline)) {
        return false;
      }
      pause();
    }
    return true;
  }

  /** @return the block's text */
  private String addBlock(Application window, // NOSONAR what one composition holds
                          EmailBlock block,
                          Map<Application, String> blocks,
                          List<EmailPicture> pictures,
                          Function<String, NewsletterContentLink> contentLinks,
                          String baseUrl,
                          Identity identity) {
    Element body = NewsletterEmailHtmlUtils.toEmailBody(block.html(), contentLinks, baseUrl);
    resolvePictures(body, block.pictures(), pictures, baseUrl, identity);
    blocks.put(window, body.html());
    boolean ownText = StringUtils.isNotBlank(block.text()) && !NewsletterEmailHtmlUtils.hasContentLink(block.html());
    return ownText ? block.text().strip() : NewsletterEmailHtmlUtils.toText(body);
  }

  /**
   * Leaves in the HTML the external pictures, and those of the platform the
   * user may read, each under a reference of its own. One they may not read, or
   * of a type an email does not show, is its alternative text.
   */
  private void resolvePictures(Element body,
                               List<EmailPicture> blockPictures,
                               List<EmailPicture> pictures,
                               String baseUrl,
                               Identity identity) {
    for (Element image : body.select("img")) {
      String src = image.attr("src").trim();
      EmailPicture picture = blockPictures.stream().filter(p -> p.reference().equals(src)).findFirst().orElse(null);
      if (picture == null) {
        String relative = StringUtils.removeStart(src, baseUrl);
        String path = relative.startsWith("/") ? relative : src;
        if (!path.startsWith("/") && (path.startsWith("https://") || path.startsWith("http://"))) {
          continue;
        }
        picture = readAttachment(path, identity);
      }
      if (picture == null || !PICTURE_TYPES.contains(StringUtils.lowerCase(picture.mimeType()))) {
        NewsletterEmailHtmlUtils.replaceByAltText(image);
      } else {
        String reference = "newsletter-picture-" + UUID.randomUUID();
        pictures.add(new EmailPicture(reference, picture.mimeType(), picture.source()));
        image.attr("src", reference);
      }
    }
  }

  private EmailPicture readAttachment(String path, Identity identity) {
    Matcher matcher = ATTACHMENT_PATH.matcher(path);
    if (!matcher.matches()) {
      return null;
    }
    try {
      ObjectAttachmentDetail attachment = attachmentService.getAttachment(matcher.group(1), matcher.group(2), matcher.group(3), identity);
      return attachment == null ? null
                                : new EmailPicture(path,
                                                   attachment.getMimetype(),
                                                   () -> readFile(Long.parseLong(attachment.getId())).getAsStream());
    } catch (Exception e) {
      LOG.debug("The picture {} can't be read by the newsletter's editor, it is left out of the email", path, e);
      return null;
    }
  }

  private FileItem readFile(long fileId) throws IOException {
    try {
      FileItem file = fileService.getFile(fileId);
      if (file == null) {
        throw new IOException("File " + fileId + " doesn't exist");
      }
      return file;
    } catch (FileStorageException e) {
      throw new IOException("File " + fileId + " can't be read", e);
    }
  }

  private String renderChildren(Container container, Map<Application, String> blocks) {
    if (container.getChildren() == null) {
      return "";
    }
    boolean section = StringUtils.equalsAny(container.getTemplate(),
                                            LayoutDescriptionService.FLEX_TEMPLATE,
                                            LayoutDescriptionService.GRID_TEMPLATE);
    return section ? renderSection(container, blocks) : renderStack(container.getChildren(), blocks);
  }

  /** A section's cells, on as many rows as their spans fill, none for a section that shows nothing */
  private String renderSection(Container section, Map<Application, String> blocks) {
    int columns = Math.max(1, layoutDescriptionService.breakpointValue(section.getCssClass(), LayoutDescriptionService.GRID_COLUMNS_PREFIX));
    StringBuilder rows = new StringBuilder();
    StringBuilder cells = new StringBuilder();
    int filled = 0;
    boolean shown = false;
    for (ModelObject cell : section.getChildren()) {
      int span = Math.min(columns,
                          layoutDescriptionService.breakpointValue(cell.getCssClass(), LayoutDescriptionService.CELL_COLSPAN_PREFIX));
      if (filled > 0 && filled + span > columns) {
        rows.append("<tr>").append(cells).append("</tr>");
        cells.setLength(0);
        filled = 0;
      }
      String content = renderStack(List.of(cell), blocks);
      shown |= !content.isEmpty();
      cells.append(String.format("<td width=\"%d%%\" colspan=\"%d\" valign=\"top\" style=\"padding:8px%s\">%s</td>",
                                 span * 100 / columns,
                                 span,
                                 background(cell),
                                 content));
      filled += span;
    }
    rows.append("<tr>").append(cells).append("</tr>");
    return shown ? TABLE + String.format(" style=\"border-collapse:collapse%s\">", background(section)) + rows + "</table>" : "";
  }

  private String renderStack(List<ModelObject> children, Map<Application, String> blocks) {
    StringBuilder html = new StringBuilder();
    for (ModelObject child : children) {
      if (child instanceof Application window) {
        html.append(blocks.containsKey(window) ? "<div style=\"padding:0 0 8px\">" + blocks.get(window) + "</div>" : "");
      } else if (child instanceof Container container) {
        html.append(renderChildren(container, blocks));
      }
    }
    return html.toString();
  }

  private String background(ModelObject model) {
    String color = model.getCssStyle() == null ? null : NewsletterEmailHtmlUtils.toColor(model.getCssStyle().getBackgroundColor());
    return color == null ? "" : ";background-color:" + color;
  }

  private String toDocument(String subject, Locale locale, String content) {
    return "<!DOCTYPE html><html lang=\"" + locale.toLanguageTag() + "\"><head><meta charset=\"UTF-8\">"
        + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>" + HtmlUtils.htmlEscape(subject, "UTF-8")
        + "</title></head><body style=\"margin:0;padding:0;background-color:#f5f5f5\">" + TABLE
        + "><tr><td align=\"center\" style=\"padding:16px\"><table role=\"presentation\" width=\"" + WIDTH
        + "\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" style=\"width:100%;max-width:" + WIDTH
        + "px;background-color:#ffffff\"><tr><td style=\"padding:16px;font-family:Helvetica,Arial,sans-serif;font-size:14px;"
        + "line-height:1.5;color:#20282c\">" + content + "</td></tr></table></td></tr></table></body></html>";
  }

  /**
   * The title of a content that opens with no sign-in, at that address; the
   * mark for any other: whoever holds a test's email may read it
   */
  private NewsletterContentLink resolveContentLink(String name, Locale locale) {
    ContentLinkPlugin plugin = null;
    try {
      plugin = contentLinkPluginService.getPlugin(StringUtils.substringBefore(name, ":"));
      ContentLinkReaders readers = plugin == null ? ContentLinkReaders.UNKNOWN : plugin.getReaders(StringUtils.substringAfter(name, ":"), locale);
      if (StringUtils.isNotBlank(readers.address())) {
        return new NewsletterContentLink(readers.title(), readers.address());
      }
    } catch (Exception e) {
      LOG.debug("The readers of the content {} can't be read, its link is shown as restricted", name, e);
    }
    return new NewsletterContentLink(getRestrictedMark(plugin, locale), null);
  }

  private String getRestrictedMark(ContentLinkPlugin plugin, Locale locale) {
    String typeKey = plugin == null || plugin.getExtension() == null ? null : plugin.getExtension().getPrivateTitleKey();
    ResourceBundle typeBundle = StringUtils.isBlank(typeKey) ? null : resourceBundleService.getResourceBundle(CONTENT_LINK_TYPES_BUNDLE, locale);
    return typeBundle != null && typeBundle.containsKey(typeKey) ? typeBundle.getString(typeKey) : getRestrictedMark(locale);
  }

  private String getRestrictedMark(Locale locale) {
    ResourceBundle bundle = resourceBundleService.getResourceBundle(CONTENT_LINK_BUNDLE, locale);
    return bundle == null || !bundle.containsKey(RESTRICTED_ACCESS_KEY) ? RESTRICTED_ACCESS_LABEL : bundle.getString(RESTRICTED_ACCESS_KEY);
  }

}
