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
package io.meeds.content.newsletter.util;

import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.lang3.StringUtils;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Attribute;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.select.NodeTraversor;
import org.jsoup.select.NodeVisitor;

import org.exoplatform.commons.utils.HTMLSanitizer;

import io.meeds.content.utils.ApplicationSettingsUtils;

/**
 * Turns the HTML an application stores for the web into the one an email
 * carries.
 */
public final class NewsletterEmailHtmlUtils {

  /** What an email neither runs nor shows, removed with its content */
  private static final String       REMOVED_ELEMENTS    = "script,style,meta,base,link,title,form,input,button,select,textarea,iframe,"
      + "frame,map,area,object,embed,applet,video,audio,svg,template,noscript,noembed,noframes,xmp,plaintext";

  private static final List<String> REMOVED_ATTRIBUTES  = List.of("rel",
                                                                  "target",
                                                                  "referrerpolicy",
                                                                  "class",
                                                                  "id",
                                                                  "is",
                                                                  "contenteditable",
                                                                  "srcset",
                                                                  "background",
                                                                  "ping",
                                                                  "action",
                                                                  "formaction");

  private static final Pattern      STYLE_WITH_ADDRESS  = Pattern.compile("(?i)(url|image|image-set|src)\\s*\\(|expression\\s*\\(|@import|\\\\");

  private static final Pattern      SCHEME              = Pattern.compile("^[a-zA-Z][a-zA-Z\\d+.-]*:.*", Pattern.DOTALL);

  /** A host with a dot, its last label starting with a letter: no repeated group, whose matching is recursive */
  private static final Pattern      HOST                = Pattern.compile("[a-zA-Z\\d-][a-zA-Z\\d.-]*\\.[a-zA-Z][a-zA-Z\\d-]*");

  private static final Pattern      COLOR               =
                                          Pattern.compile("#[0-9a-fA-F]{3,8}|rgba?\\([\\d.,% ]{1,40}\\)");

  private static final String       ENCODED_CHARACTERS  = "^`{|}";

  /** Stands for a picture's address while its block is sanitized, followed by its place */
  private static final String       PICTURE_PLACE       = "/picture/";

  private static final String       MAILTO              = "mailto:";

  private static final String       CONTENT_LINKS       = "content-link,a[data-object]";

  private static final String       BLOCK_ELEMENTS      = ",p,div,table,tr,h1,h2,h3,h4,h5,h6,ul,ol,li,blockquote,pre,hr,";

  private NewsletterEmailHtmlUtils() {
    // Utility class
  }

  /**
   * @param  html         a block's stored HTML
   * @param  contentLinks answers for the {@code type:id} a link to a content of
   *                      the platform names, any text: what stands for it whole,
   *                      the title its writer saw and any link around it
   *                      included
   * @param  baseUrl      the platform's address
   * @return              its elements as an email may carry them, the pictures
   *                      left to the caller: an anchor whose address is not
   *                      accepted keeps its content only
   */
  public static Element toEmailBody(String html, UnaryOperator<String> contentLinks, String baseUrl) {
    Element stored = Jsoup.parseBodyFragment(StringUtils.defaultString(html)).body();
    for (Element link : stored.select(CONTENT_LINKS)) {
      link.parents().select("a").not(CONTENT_LINKS).unwrap();
      link.replaceWith(new TextNode(contentLinks.apply(getContentName(link))));
    }
    stored.select(REMOVED_ELEMENTS).remove();
    linkAddresses(stored, baseUrl);
    // What the platform shows on a page, then what an email does not carry of it
    Element body = sanitizeKeepingPictures(stored);
    body.select(REMOVED_ELEMENTS).remove();
    for (Element element : body.getAllElements()) {
      cleanAttributes(element);
    }
    body.select("a").forEach(anchor -> anchor.attr("rel", "noopener noreferrer"));
    return body;
  }

  /**
   * @param  html      a composed email
   * @param  reference the source of a picture that can't be shown
   * @return           the email, that picture replaced by its alternative text
   */
  public static String withoutPicture(String html, String reference) {
    Document document = Jsoup.parse(html);
    document.outputSettings().prettyPrint(false);
    document.select("img").stream().filter(image -> image.attr("src").equals(reference)).forEach(NewsletterEmailHtmlUtils::replaceByAltText);
    return document.outerHtml();
  }

  /** Its alternative text stands for a picture that is not shown: a link shown by its icon alone stays visible */
  public static void replaceByAltText(Element image) {
    image.replaceWith(new TextNode(image.attr("alt")));
  }

  /**
   * @return whether a block's stored HTML links a content of the platform
   */
  public static boolean hasContentLink(String html) {
    return !Jsoup.parseBodyFragment(StringUtils.defaultString(html)).select(CONTENT_LINKS).isEmpty();
  }

  /**
   * @param  target  where a content of the platform opens
   * @param  baseUrl the platform's address
   * @return         the address an email links, null when it is not accepted
   */
  public static String toContentAddress(String target, String baseUrl) {
    String address = toLinkAddress(target, baseUrl);
    return address == null ? null : encodeUnexpected(address);
  }

  /**
   * @param  target  a link's target as typed
   * @param  baseUrl the platform's address
   * @return         the address an email links: an http(s) address, a path of
   *                 the platform with its address, a target with no scheme as
   *                 an https one, one email address; null for any other,
   *                 which stays unlinked
   */
  public static String toLinkAddress(String target, String baseUrl) {
    String value = StringUtils.trimToEmpty(target);
    if (value.isEmpty()) {
      return null;
    } else if (StringUtils.startsWithIgnoreCase(value, MAILTO)) {
      String address = value.substring(MAILTO.length());
      return NewsletterEmailAddressUtils.isValid(address) ? MAILTO + address : null;
    } else if (NewsletterEmailAddressUtils.isValid(value)) {
      return MAILTO + value;
    } else if (value.startsWith("/")) {
      return value.startsWith("//") || !isUrl(value) ? null : baseUrl + value;
    } else if (StringUtils.startsWithIgnoreCase(value, "http://") || StringUtils.startsWithIgnoreCase(value, "https://")) {
      return isUrl(value) ? value : null;
    } else if (startsWithHost(value) && (!SCHEME.matcher(value).matches() || value.matches("^[^/:]+:\\d{1,5}(/.*)?$"))) {
      String url = "https://" + value;
      return isUrl(url) ? url : null;
    }
    return null;
  }

  /**
   * @return the color, null when it is not a plain one
   */
  public static String toColor(String color) {
    Matcher matcher = COLOR.matcher(StringUtils.trimToEmpty(color));
    return matcher.matches() ? matcher.group() : null;
  }

  /**
   * @param  body an email's elements
   * @return      its plain text: one line per block, each link followed by its
   *              address
   */
  public static String toText(Element body) {
    StringBuilder text = new StringBuilder();
    NodeTraversor.traverse(new NodeVisitor() {
      @Override
      public void head(Node node, int depth) {
        if (node instanceof TextNode textNode) {
          String value = textNode.getWholeText().replaceAll("\\s+", " ");
          text.append(text.isEmpty() || text.charAt(text.length() - 1) == '\n' ? value.stripLeading() : value);
        } else if (node.nodeName().equals("br") || isBlock(node)) {
          newLine(text, node.nodeName().equals("br"));
        } else if (node.nodeName().equals("img") && StringUtils.isNotBlank(node.attr("alt"))) {
          text.append(node.attr("alt"));
        }
      }

      @Override
      public void tail(Node node, int depth) {
        if (node.nodeName().equals("a") && node.hasAttr("href")) {
          String address = StringUtils.removeStart(node.attr("href"), MAILTO);
          if (!((Element) node).text().trim().equals(address)) {
            text.append(" (").append(address).append(')');
          }
        } else if (isBlock(node)) {
          newLine(text, false);
        }
      }
    }, body);
    return Stream.of(text.toString().split("\n", -1))
                 .map(line -> StringUtils.stripEnd(line, " \t"))
                 .collect(Collectors.joining("\n"))
                 .replaceAll("\\n{3,}", "\n\n")
                 .strip();
  }

  private static boolean startsWithHost(String value) {
    String host = value.split("[/:]", 2)[0];
    return HOST.matcher(host).matches() && !host.contains("..");
  }

  private static void newLine(StringBuilder text, boolean always) {
    if (always || !text.isEmpty() && text.charAt(text.length() - 1) != '\n') {
      text.append('\n');
    }
  }

  private static boolean isBlock(Node node) {
    return BLOCK_ELEMENTS.contains("," + node.nodeName() + ",");
  }

  private static String getContentName(Element link) {
    return link.hasAttr("data-object") ? link.attr("data-object").strip() : StringUtils.removeStart(link.text().strip(), "/");
  }

  private static void linkAddresses(Element body, String baseUrl) {
    for (Element anchor : body.select("a")) {
      String address = toLinkAddress(anchor.attr("href"), baseUrl);
      if (address == null) {
        anchor.unwrap();
      } else {
        anchor.attr("href", encodeUnexpected(address));
      }
    }
  }

  /** The characters of an accepted address that the sanitizer drops the whole link for, written as the same address encoded */
  private static String encodeUnexpected(String address) {
    StringBuilder encoded = new StringBuilder();
    for (char character : address.toCharArray()) {
      encoded.append(ENCODED_CHARACTERS.indexOf(character) < 0 ? String.valueOf(character) : String.format("%%%02X", (int) character));
    }
    return encoded.toString();
  }

  /**
   * The sanitizer drops a picture's text that holds an apostrophe or a
   * question mark, and an address or a reference it does not expect: both are
   * set aside, the address being the caller's to accept. So is the first
   * number of a list.
   */
  private static Element sanitizeKeepingPictures(Element stored) {
    List<Element> pictures = stored.select("img");
    List<String> sources = pictures.stream().map(picture -> picture.attr("src")).toList();
    List<Optional<String>> texts = pictures.stream()
                                           .map(picture -> Optional.ofNullable(picture.hasAttr("alt") ? picture.attr("alt") : null))
                                           .toList();
    for (int i = 0; i < pictures.size(); i++) {
      pictures.get(i).attr("src", PICTURE_PLACE + i).removeAttr("alt");
    }
    List<String> starts = stored.select("ol").stream().map(list -> list.attr("start")).toList();
    Element body = Jsoup.parseBodyFragment(sanitize(stored.html())).body();
    for (Element picture : body.select("img")) {
      String number = StringUtils.removeStart(picture.attr("src"), PICTURE_PLACE);
      int place = number.matches("\\d{1,6}") ? Integer.parseInt(number) : pictures.size();
      if (place >= pictures.size()) {
        picture.remove();
      } else {
        picture.attr("src", sources.get(place));
        texts.get(place).ifPresent(text -> picture.attr("alt", text));
      }
    }
    List<Element> lists = body.select("ol");
    for (int i = 0; lists.size() == starts.size() && i < starts.size(); i++) {
      if (starts.get(i).matches("\\d{1,6}")) {
        lists.get(i).attr("start", starts.get(i));
      }
    }
    return body;
  }

  private static String sanitize(String html) {
    try {
      return HTMLSanitizer.sanitize(html);
    } catch (Exception e) {
      throw new IllegalStateException("A block of the newsletter can't be sanitized", e);
    }
  }

  private static boolean isUrl(String value) {
    try {
      ApplicationSettingsUtils.toUrl(value, "href");
      return true;
    } catch (IllegalArgumentException _) {
      return false;
    }
  }

  private static void cleanAttributes(Element element) {
    for (Attribute attribute : element.attributes().asList()) {
      String name = attribute.getKey().toLowerCase();
      if (name.startsWith("on") || name.startsWith("data-") || REMOVED_ATTRIBUTES.contains(name)) {
        element.removeAttr(attribute.getKey());
      } else if (name.equals("style")) {
        cleanStyle(element, attribute.getValue());
      }
    }
  }

  /** A declaration that loads something is dropped, the others kept */
  private static void cleanStyle(Element element, String style) {
    if (!STYLE_WITH_ADDRESS.matcher(style).find()) {
      return;
    }
    StringBuilder kept = new StringBuilder();
    // An address may hold the separator: what follows it is no declaration
    for (String declaration : style.replaceAll("(?i)url\\s*\\([^)]*\\)?", "url(").split(";")) {
      if (declaration.contains(":") && !STYLE_WITH_ADDRESS.matcher(declaration).find()) {
        kept.append(declaration.strip()).append(';');
      }
    }
    if (kept.isEmpty()) {
      element.removeAttr("style");
    } else {
      element.attr("style", kept.toString());
    }
  }

}
