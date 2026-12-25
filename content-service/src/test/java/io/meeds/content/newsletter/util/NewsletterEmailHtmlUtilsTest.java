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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;


class NewsletterEmailHtmlUtilsTest {

  private static final String BASE = "https://platform.example";

  private static final String MARK = "(Access is restricted)";

  @Test
  void testNothingThatRunsOrLoadsIsKept() {
    String html = toEmailBody("""
        <script>alert(1)</script><style>p{}</style><base href="https://evil.example"><meta http-equiv="refresh">
        <form action="/x"><input name="a"><button>Go</button></form><iframe src="https://evil.example"></iframe><svg onload="x()"></svg>
        <p onclick="x()" class="a" id="b" data-x="1" style="color:red;background:url(https://evil.example/a;b.png);margin:0">Kept</p>
        """, MARK, BASE).html();

    assertEquals("<p style=\"color:red;margin:0\">Kept</p>", html.strip());
  }

  @Test
  void testWhatOnlySomeReadersInterpretIsNotKept() {
    assertEquals("", toEmailBody("<map name=m><area href=\"javascript:alert(1)\"><area href=\"/portal/x\"></map>", MARK, BASE).html());
    assertEquals("a b", toEmailBody("a<!--[if mso]><img src=\"http://evil.example/x.png\"><![endif]-->b", MARK, BASE).html());
    String styled = toEmailBody("<p style=\"color:red;background:image-set('https://evil.example/x.png' 1x)\">a</p>", MARK, BASE).html();
    assertFalse(styled.contains("evil"), styled);
  }

  @Test
  void testTheFormattingAnEditorWritesIsKept() {
    String html = toEmailBody("<h2 style=\"text-align:center\">Title</h2><p><strong>a</strong> <em>b</em> <u>c</u> "
        + "<span style=\"color:#ff0000;background-color:#ffff00;font-size:18px\">d</span></p><ul><li>e</li></ul><blockquote>f</blockquote>"
        + "<table border=\"1\" style=\"width:100%\"><tbody><tr><td colspan=\"2\" style=\"padding:4px\">g</td></tr></tbody></table>", MARK, BASE).html();

    for (String kept : new String[] { "<h2", "text-align:center", "<strong>a</strong>", "<em>b</em>", "<u>c</u>", "color:#ff0000", "background-color:#ffff00",
      "font-size:18px", "<li>e</li>", "<blockquote>", "<table", "width:100%", "colspan=\"2\"", "padding:4px" }) {
      assertTrue(html.replace(": ", ":").contains(kept), kept + " in " + html);
    }
  }

  @ParameterizedTest
  @ValueSource(strings = { "L\u2019intranet", "What's new?", "RH \u2013 Paie", "100% bio", "C++", "Team @ work", "News #1", "R&D; HR", "\"Go\"", "1 > 0", "" })
  void testAPicturesTextAndAddressAreTheSameAfterTheCleaning(String text) {
    for (String address : new String[] { "https://ext.example/i.png?a=b&c=d|e", "links-icon:s:1", "/portal/x.png" }) {
      org.jsoup.nodes.Element picture = new org.jsoup.nodes.Element("img").attr("src", address).attr("alt", text);

      var kept = toEmailBody("<p>" + picture.outerHtml() + "</p>", MARK, BASE).selectFirst("img");

      assertEquals(address, kept.attr("src"));
      assertEquals(text, kept.attr("alt"));
    }
  }

  /** Swept over every character an address may hold: what the links rule accepts, the sanitizer never unlinks */
  @Test
  void testEveryAcceptedAddressIsStillLinkedAfterTheCleaning() {
    int accepted = 0;
    for (String base : new String[] { "https://ext.example/a%sb", "https://ext.example/s?f=a%sb", "https://ext.example/p#a%sb", "/portal/a%sb", "ext.example/a%sb" }) {
      for (char character = '!'; character < 0x250; character++) {
        String target = String.format(base, character);
        if (character != '%' && NewsletterEmailHtmlUtils.toLinkAddress(target, BASE) != null) {
          accepted++;
          var body = toEmailBody(new org.jsoup.nodes.Element("a").attr("href", target).text("Report").outerHtml(), MARK, BASE);
          assertNotNull(body.selectFirst("a[href]"), target + " is unlinked");
        }
      }
    }
    assertTrue(accepted > 300, String.valueOf(accepted));
    assertEquals("https://ext.example/s?f=a%7Cb",
                 toEmailBody("<a href=\"https://ext.example/s?f=a|b\">Report</a>", MARK, BASE).selectFirst("a").attr("href"));
  }

  @Test
  void testWhatAnObsoleteElementHoldsAsTextIsNotKept() {
    assertEquals("", toEmailBody("<noframes><img src=/picture/zz></noframes><noembed><img src=/picture/0>"
        + "<a data-object='news:7' href='/x'>Secret</a></noembed><xmp><img src=/picture/9></xmp>", MARK, BASE).html().strip());
    assertEquals(0, toEmailBody("<plaintext><img src=/picture/9>", MARK, BASE).select("img").size());
  }

  @Test
  void testAListKeepsItsFirstNumber() {
    assertTrue(toEmailBody("<ol start=\"3\"><li>a</li></ol>", MARK, BASE).html().contains("<ol start=\"3\">"));
    assertFalse(toEmailBody("<ol start=\"x\"><li>a</li></ol>", MARK, BASE).html().contains("start"));
  }

  @Test
  void testAPictureThatCantBeShownIsItsAlternativeText() {
    assertTrue(NewsletterEmailHtmlUtils.withoutPicture("<p><a href=\"x\"><img src=\"ref\" alt=\"1 > 0\"></a><img src=\"other\"></p>", "ref")
                                       .contains("<p><a href=\"x\">1 &gt; 0</a><img src=\"other\"></p>"));
  }

  @Test
  void testAContentLinkIsTheMarkWholeInBothItsForms() {
    var body = toEmailBody("<p>See <content-link style=\"display: none;\">/notes:5</content-link> and "
        + "<a href=\"/portal/x\" data-object=\"news:7\"><i></i>Secret title</a>.</p>", MARK, BASE);

    assertEquals("<p>See (Access is restricted) and (Access is restricted).</p>", body.html());
    String text = NewsletterEmailHtmlUtils.toText(body);
    assertFalse(text.contains("Secret title") || text.contains("notes:5"), text);
  }

  /** What stands for it may be a link of its own: none is written inside another */
  @Test
  void testALinkAroundAContentLinkIsRemoved() {
    assertEquals("<p>See (Access is restricted) now</p>",
                 toEmailBody("<p><a href=\"https://example.com\">See <content-link>/notes:5</content-link> now</a></p>", MARK, BASE).html());
  }

  @ParameterizedTest
  @CsvSource({
    "https://example.com/a?b=1, https://example.com/a?b=1",
    "/portal/site/page, https://platform.example/portal/site/page",
    "example.com/page, https://example.com/page",
    "example.com:8080/page, https://example.com:8080/page",
    "name@example.com, mailto:name@example.com",
    "mailto:name@example.com, mailto:name@example.com",
  })
  void testAnAcceptedTargetIsLinked(String target, String address) {
    assertEquals(address, NewsletterEmailHtmlUtils.toLinkAddress(target, BASE));
  }

  @ParameterizedTest
  @ValueSource(strings = { "", " ", "javascript:alert(1)", "data:text/html,x", "//evil.example", "./page", "#anchor", "tel:+33123456789",
    "+33 1 23 45 67 89", "call example.com now", "mailto:a@example.com,b@example.com", "01.23.45.67.89", "1.5", "ftp://example.com" })
  void testAnyOtherTargetStaysUnlinked(String target) {
    assertNull(NewsletterEmailHtmlUtils.toLinkAddress(target, BASE));
    assertEquals("Label", toEmailBody("<a href=\"" + target + "\">Label</a>", MARK, BASE).html());
  }

  @Test
  void testALinkOpensWithoutTellingWhereItComesFrom() {
    assertEquals("<a href=\"https://example.com\" rel=\"noopener noreferrer\">Site</a>",
                 toEmailBody("<a href=\"https://example.com\" target=\"_blank\" rel=\"opener\">Site</a>", MARK, BASE)
                                         .html());
  }

  @Test
  void testTheTextHoldsOneLinePerBlockAndTheAddressOfEachLink() {
    var body = toEmailBody("<h1>News</h1><p>Read  <a href=\"https://example.com\">the site</a><br>or write to "
        + "<a href=\"a@example.com\">a@example.com</a></p><ul><li>One</li><li>Two</li></ul>", MARK, BASE);

    assertEquals("News\nRead the site (https://example.com)\nor write to a@example.com\nOne\nTwo", NewsletterEmailHtmlUtils.toText(body));
  }

  @Test
  void testOnlyAPlainColorIsKept() {
    assertEquals("#ffffff", NewsletterEmailHtmlUtils.toColor("#ffffff"));
    assertEquals("rgba(1, 2, 3, 0.5)", NewsletterEmailHtmlUtils.toColor("rgba(1, 2, 3, 0.5)"));
    assertNull(NewsletterEmailHtmlUtils.toColor("red;background:url(x)"));
    assertNull(NewsletterEmailHtmlUtils.toColor(null));
    assertTrue(toEmailBody(null, MARK, BASE).html().isEmpty());
  }

  @Test
  void testALongAddressAndALongAlternativeTextAreRead() {
    assertEquals("https://" + "a.".repeat(100) + "com", NewsletterEmailHtmlUtils.toLinkAddress("a.".repeat(100) + "com", BASE));
    assertNull(NewsletterEmailHtmlUtils.toLinkAddress("a.".repeat(20_000) + "com", BASE));
    assertNull(NewsletterEmailHtmlUtils.toLinkAddress("a..com", BASE));
    assertNull(NewsletterEmailHtmlUtils.toLinkAddress("a.com.", BASE));
    var body = org.jsoup.Jsoup.parseBodyFragment("<p><img alt=\"a" + " ".repeat(200_000) + "b \t\"></p><p>c</p>").body();
    String text = assertTimeoutPreemptively(Duration.ofSeconds(10), () -> NewsletterEmailHtmlUtils.toText(body));
    assertEquals("a" + " ".repeat(200_000) + "b\nc", text);
  }

  private static org.jsoup.nodes.Element toEmailBody(String html, String mark, String baseUrl) {
    return NewsletterEmailHtmlUtils.toEmailBody(html, _ -> mark, baseUrl);
  }

}
