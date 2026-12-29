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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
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

import org.exoplatform.commons.exception.ObjectNotFoundException;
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

import io.meeds.content.activitylist.plugin.ActivityListEmailRendererPlugin;
import io.meeds.content.newsletter.constant.CampaignItemAccess;
import io.meeds.content.newsletter.constant.ContentLinkReaderKind;
import io.meeds.content.newsletter.constant.NewsletterContentWarning;
import io.meeds.content.newsletter.model.NewsletterCampaignItem;
import io.meeds.content.newsletter.model.NewsletterComposedLink;
import io.meeds.content.newsletter.model.NewsletterComposition;
import io.meeds.content.newsletter.model.NewsletterContentLinkReader;
import io.meeds.content.newsletter.model.NewsletterContentLinkVersions;
import io.meeds.content.newsletter.model.NewsletterDraftPage;
import io.meeds.content.newsletter.model.NewsletterEmailContent;
import io.meeds.content.newsletter.util.NewsletterEmailHtmlUtils;
import io.meeds.content.newsletter.util.NewsletterEmailSlotUtils;
import io.meeds.layout.model.ApplicationSettingsContext;
import io.meeds.layout.model.AudienceAccess;
import io.meeds.layout.model.EmailBlock;
import io.meeds.layout.model.EmailListedItem;
import io.meeds.layout.model.EmailPicture;
import io.meeds.layout.model.EmailRenderContext;
import io.meeds.layout.plugin.EmailRendererPlugin;
import io.meeds.layout.service.EmailRendererService;
import io.meeds.layout.service.LayoutDescriptionService;
import io.meeds.portal.permlink.model.PermanentLinkObject;
import io.meeds.portal.permlink.service.PermanentLinkService;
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

  static final String               EMAIL_BUNDLE            = "locale.portlet.content.Content";

  static final String               PAGE_LINK_KEY           = "newsletter.email.readOnline";

  static final String               PAGE_LINK_LABEL         = "Read this newsletter online";

  static final String               UNSUBSCRIBE_KEY         = "newsletter.email.unsubscribe";

  static final String               UNSUBSCRIBE_LABEL       = "Unsubscribe";

  static final String               UNSUBSCRIBE_USER_KEY    = "newsletter.email.unsubscribe.user";

  static final String               UNSUBSCRIBE_USER_LABEL  = "{0} to stop receiving newsletters by email.";

  static final String               UNSUBSCRIBE_ADDRESS_KEY = "newsletter.email.unsubscribe.address";

  static final String               UNSUBSCRIBE_ADDRESS_LABEL = "{0} to stop receiving this newsletter.";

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
  private ActivityListEmailRendererPlugin activityListEmailRenderer;

  @Autowired
  private LayoutDescriptionService  layoutDescriptionService;

  @Autowired
  private AttachmentService         attachmentService;

  @Autowired
  private ContentLinkPluginService  contentLinkPluginService;

  @Autowired
  private PermanentLinkService      permanentLinkService;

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
   * @param  usersInside    whether every user recipient is a member of one of
   *                          the groups given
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
                                       Predicate<List<String>> usersInside,
                                       String editor,
                                       Instant deadline) throws Exception { // NOSONAR a renderer declares Exception
    NewsletterDraftPage page = newsletterLayout.readLivePage(livePage, editor);
    if (page == null) {
      throw new IllegalStateException(String.format("Newsletter page %s is not stored", livePage.format()));
    }
    Locale locale = localeConfigService.getDefaultLocaleConfig().getLocale();
    String baseUrl = StringUtils.removeEnd(CommonsUtils.getCurrentDomain(), "/");
    Identity identity = userAcl.getUserIdentity(editor);
    Map<String, NewsletterComposedLink> resolvedLinks = new LinkedHashMap<>();
    UnaryOperator<String> contentLinks = name -> resolvedLinks.computeIfAbsent(name, n -> resolveContentLink(n, usersInside, baseUrl, locale))
                                                              .reference();

    List<EmailPicture> pictures = new ArrayList<>();
    String[] texts = new String[page.applications().size()];
    Map<Application, String> blocks = new IdentityHashMap<>();
    List<String> items = new ArrayList<>();
    Map<String, NewsletterCampaignItem> listedItems = new LinkedHashMap<>();
    List<Integer> lastWindows = new ArrayList<>();
    Map<ApplicationSettingsContext, EmailBlock> activityLists = new IdentityHashMap<>();
    for (int i = 0; i < page.applications().size(); i++) {
      ApplicationSettingsContext window = page.windows().get(i);
      EmailRendererPlugin renderer = emailRendererService.getRenderer(window.getContentId());
      if (renderer != null && renderer.isReady() && !renderer.isWrittenFromItems()) {
        EmailBlock block = renderer.render(new EmailRenderContext(window.getPreferences(), locale, baseUrl, audienceAccess, identity));
        if (isActivityList(window)) {
          activityLists.put(window, block);
        }
        if (isShown(block)) {
          items.addAll(block.items());
          block.listed().forEach(item -> listedItems.merge(item.objectType() + ":" + item.objectId(), toItem(item), this::getNarrower));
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
    return new NewsletterComposition(new NewsletterEmailContent(subject, toDocument(subject, locale, renderChildren(page.page(), blocks)), text),
                                     pictures,
                                     List.copyOf(listedItems.values()),
                                     List.copyOf(resolvedLinks.values()),
                                     getContentWarning(activityLists));
  }

  /**
   * What the managers of a newsletter are warned of for a campaign composed
   * on a given day: its Activity Lists are read as a composition reads them,
   * and nothing else of its page is. It writes nothing.
   *
   * @param  livePage       the newsletter's live page
   * @param  audienceAccess for whom a list of contents is shown
   * @param  editor         the user every content is read as
   * @param  day            the day the campaign is composed: the week, month
   *                          or quarter of a list of a period holds it
   * @return                the warning, null for nothing, and for a page that
   *                        is not stored
   */
  public NewsletterContentWarning getContentWarning(PageKey livePage, AudienceAccess audienceAccess, String editor, LocalDate day) {
    NewsletterDraftPage page = newsletterLayout.readLivePage(livePage, editor);
    if (page == null) {
      return null;
    }
    Locale locale = localeConfigService.getDefaultLocaleConfig().getLocale();
    String baseUrl = StringUtils.removeEnd(CommonsUtils.getCurrentDomain(), "/");
    Identity identity = userAcl.getUserIdentity(editor);
    Map<ApplicationSettingsContext, EmailBlock> activityLists = new IdentityHashMap<>();
    for (ApplicationSettingsContext window : page.windows()) {
      if (isActivityList(window)) {
        activityLists.put(window, activityListEmailRenderer.render(new EmailRenderContext(window.getPreferences(), locale, baseUrl, audienceAccess, identity), day));
      }
    }
    return getContentWarning(activityLists);
  }

  /**
   * The one reading of a page's Activity Lists, for a composition as for a
   * campaign to come
   *
   * @param  activityLists each Activity List window of the page with the
   *                         block it rendered, null for one that shows
   *                         nothing and says nothing
   * @return               what the managers are warned of, null for nothing
   */
  private NewsletterContentWarning getContentWarning(Map<ApplicationSettingsContext, EmailBlock> activityLists) {
    boolean noSelection = false;
    boolean emptyPeriod = false;
    boolean listed = false;
    for (Map.Entry<ApplicationSettingsContext, EmailBlock> activityList : activityLists.entrySet()) {
      EmailBlock block = activityList.getValue();
      noSelection |= activityListEmailRenderer.hasNoSelection(activityList.getKey().getPreferences());
      // A list of a period that lists nothing of it says why; a list of selected contents never does
      emptyPeriod |= block != null && block.noNewContent() != null;
      listed |= block != null && !block.listed().isEmpty();
    }
    return NewsletterContentWarning.of(noSelection, emptyPeriod, listed);
  }

  private static boolean isActivityList(ApplicationSettingsContext window) {
    return ActivityListEmailRendererPlugin.APPLICATION_KEY.equals(window.getContentId());
  }

  private static NewsletterCampaignItem toItem(EmailListedItem item) {
    CampaignItemAccess access = item.spaceId() > 0 ? CampaignItemAccess.SPACE : CampaignItemAccess.NO_USER;
    return new NewsletterCampaignItem(0,
                                      item.objectType(),
                                      item.objectId(),
                                      item.allUsers() ? CampaignItemAccess.ALL_USERS : access,
                                      item.allUsers() ? 0 : item.spaceId(),
                                      false);
  }

  /** Two lists read one item one after the other: it may have changed in between */
  private NewsletterCampaignItem getNarrower(NewsletterCampaignItem first, NewsletterCampaignItem second) {
    if (first.access() == CampaignItemAccess.SPACE && second.access() == CampaignItemAccess.SPACE && first.spaceId() != second.spaceId()) {
      return new NewsletterCampaignItem(0, first.objectType(), first.objectId(), CampaignItemAccess.NO_USER, 0, false);
    }
    return first.access().compareTo(second.access()) >= 0 ? first : second;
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
                          UnaryOperator<String> contentLinks,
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
        + "line-height:1.5;color:#20282c\">" + content + NewsletterEmailSlotUtils.toPageLinkSlot(getEmailLabel(PAGE_LINK_KEY, PAGE_LINK_LABEL, locale))
        + NewsletterEmailSlotUtils.toUnsubscribeSlot(getEmailLabel(UNSUBSCRIBE_KEY, UNSUBSCRIBE_LABEL, locale),
                                                     getEmailLabel(UNSUBSCRIBE_USER_KEY, UNSUBSCRIBE_USER_LABEL, locale),
                                                     getEmailLabel(UNSUBSCRIBE_ADDRESS_KEY, UNSUBSCRIBE_ADDRESS_LABEL, locale))
        + "</td></tr></table></td></tr></table></body></html>";
  }

  /**
   * The two versions of a link and who gets each title. A content that can't
   * be read, or that nobody is known to open, shows the mark to everyone.
   */
  private NewsletterComposedLink resolveContentLink(String name, Predicate<List<String>> usersInside, String baseUrl, Locale locale) {
    String type = StringUtils.substringBefore(name, ":");
    String id = StringUtils.substringAfter(name, ":");
    String reference = "content-link-" + UUID.randomUUID();
    ContentLinkPlugin plugin = null;
    try {
      plugin = contentLinkPluginService.getPlugin(type);
      ContentLinkReaders readers = plugin == null ? ContentLinkReaders.UNKNOWN : plugin.getReaders(id, locale);
      String publicAddress = NewsletterEmailHtmlUtils.toContentAddress(readers.address(), baseUrl);
      boolean shownToUsers = readers.allUsers() || !readers.groups().isEmpty() && usersInside.test(readers.groups());
      String usersAddress = shownToUsers ? getUsersAddress(type, id, baseUrl) : null;
      List<NewsletterContentLinkReader> rows = new ArrayList<>();
      if (usersAddress != null && readers.allUsers()) {
        rows.add(new NewsletterContentLinkReader(type, id, ContentLinkReaderKind.ALL_USERS, ""));
      } else if (usersAddress != null) {
        readers.groups().stream().distinct().forEach(group -> rows.add(new NewsletterContentLinkReader(type, id, ContentLinkReaderKind.GROUP, group)));
      }
      if (publicAddress != null) {
        rows.add(new NewsletterContentLinkReader(type, id, ContentLinkReaderKind.ADDRESS, ""));
      }
      return new NewsletterComposedLink(reference,
                                        new NewsletterContentLinkVersions(type,
                                                                          id,
                                                                          getRestrictedMark(plugin, locale),
                                                                          rows.isEmpty() ? null : readers.title(),
                                                                          usersAddress,
                                                                          publicAddress),
                                        rows);
    } catch (Exception e) {
      LOG.debug("The readers of the content {} can't be read, its link is shown as restricted", name, e);
      return new NewsletterComposedLink(reference,
                                        new NewsletterContentLinkVersions(type, id, getRestrictedMark(plugin, locale), null, null, null),
                                        List.of());
    }
  }

  /** The address the platform's own content links lead to: opening it checks the user's access again */
  private String getUsersAddress(String type, String id, String baseUrl) throws ObjectNotFoundException {
    return NewsletterEmailHtmlUtils.toContentAddress(permanentLinkService.getLink(new PermanentLinkObject(type, id)), baseUrl);
  }

  private String getRestrictedMark(ContentLinkPlugin plugin, Locale locale) {
    String typeKey = plugin == null || plugin.getExtension() == null ? null : plugin.getExtension().getPrivateTitleKey();
    ResourceBundle typeBundle = StringUtils.isBlank(typeKey) ? null : resourceBundleService.getResourceBundle(CONTENT_LINK_TYPES_BUNDLE, locale);
    return typeBundle != null && typeBundle.containsKey(typeKey) ? typeBundle.getString(typeKey) : getRestrictedMark(locale);
  }

  private String getEmailLabel(String key, String defaultLabel, Locale locale) {
    ResourceBundle bundle = resourceBundleService.getResourceBundle(EMAIL_BUNDLE, locale);
    return bundle == null || !bundle.containsKey(key) ? defaultLabel : bundle.getString(key);
  }

  private String getRestrictedMark(Locale locale) {
    ResourceBundle bundle = resourceBundleService.getResourceBundle(CONTENT_LINK_BUNDLE, locale);
    return bundle == null || !bundle.containsKey(RESTRICTED_ACCESS_KEY) ? RESTRICTED_ACCESS_LABEL : bundle.getString(RESTRICTED_ACCESS_KEY);
  }

}
