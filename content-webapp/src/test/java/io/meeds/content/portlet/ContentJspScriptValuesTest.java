/*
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
package io.meeds.content.portlet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ContentJspScriptValuesTest {

  private static final Path        JSP_FOLDER     = Path.of("src/main/webapp/WEB-INF/jsp");

  private static final Path        VUE_FOLDER     = Path.of("src/main/webapp/vue-app");

  // the values printed as they are: booleans, and the attachment JSON whose
  // every "<" and "/" the scriptlet escapes
  private static final Set<String> TYPED_VALUES   = Set.of("canEdit",
                                                           "hasEditPermission",
                                                           "canManageNewsPublishTargets",
                                                           "canCreateNewsPublishTarget",
                                                           "allowHide",
                                                           "hidden",
                                                           "hiddenByUsers",
                                                           "StringUtils.join(files.stream().map(ObjectAttachmentDetail::toString).map(json -> json.replace(\"<\", \"\\\\u003c\").replace(\"/\", \"\\\\u002f\")).toList(), \",\")");

  private static final Pattern     SCRIPT         = Pattern.compile("<script[^>]*>(.*?)</script>", Pattern.DOTALL);

  private static final Pattern     EXPRESSION     = Pattern.compile("<%=(.*?)%>", Pattern.DOTALL);

  private static final Pattern     ESCAPED_STRING = Pattern.compile("(\\w+ == null \\? \"null\" : )?Utils\\.toScriptString\\([^()]*\\)");

  @ParameterizedTest
  @ValueSource(strings = { "contentListView.jsp", "newsListView.jsp", "links.jsp", "image.jsp" })
  void everyTextValueOfAnInlineScriptGoesThroughTheScriptStringEscaper(String jspName) throws Exception {
    String jsp = read(jspName);
    Matcher script = SCRIPT.matcher(jsp);
    boolean printed = false;
    while (script.find()) {
      Matcher expression = EXPRESSION.matcher(script.group(1));
      while (expression.find()) {
        String value = expression.group(1).strip();
        printed = true;
        assertTrue(TYPED_VALUES.contains(value) || ESCAPED_STRING.matcher(value).matches(),
                   jspName + " prints without the script-string escaper: " + value);
      }
    }
    assertTrue(printed, jspName + " prints no value into a script");
  }

  @ParameterizedTest
  @ValueSource(strings = { "contentListView.jsp", "newsListView.jsp", "links.jsp", "image.jsp" })
  void noInlineScriptValueIsEscapedWithoutTheLessThanSign(String jspName) throws Exception {
    Matcher script = SCRIPT.matcher(read(jspName));
    while (script.find()) {
      assertFalse(script.group(1).contains("escapeEcmaScript"), jspName);
      assertFalse(script.group(1).contains("String.format"), jspName);
      // the escaper writes the quotes itself
      assertFalse(script.group(1).contains("'<%=Utils."), jspName);
    }
  }

  @Test
  void newsListAnnouncesTheRequestItsScriptSends() throws Exception {
    // the browser uses the answer to an announced address only when the script
    // sends the same request: address, credentials and no other header
    String jsp = read("newsListView.jsp");
    assertTrue(jsp.contains("\"<\" + newsListUrl + \">; rel=preload; as=fetch; crossorigin=use-credentials\""));

    String script = readScript("news-list-view/js/NewsListService.js");
    int start = script.indexOf("export function getNewsListByTarget(");
    String request = script.substring(start, script.indexOf("}).then(", start));
    // the first page of the list, with its size
    String asked = find(request, "fetch\\(`([^`]*)`, \\{")
        .replace("${newsConstants.CONTENT_API}", find(readScript("services/newsConstants.js"), "CONTENT_API: '([^']*)'"))
        .replace("${encodeURIComponent(targetName)}", "<encoded name>")
        .replace("${offset}", "0")
        .replace("${limit}", "<limit>")
        .replace("${returnSize}", "true");
    assertEquals(asked,
                 announcedAddress(jsp, "newsListUrl", Map.of("UrlComponentUtils.encodeUrlComponent(newsTarget)", "<encoded name>",
                                                             "limit", "<limit>")));
    assertTrue(request.contains("credentials: 'include'"));
    assertFalse(request.contains("headers"));
  }

  @Test
  void imageAnnouncesTheAddressItsScriptAsks() throws Exception {
    String jsp = read("image.jsp");
    // the <img> has no crossorigin, thus the announcement has none
    assertTrue(jsp.contains("\"<\" + imageUrl + \">; rel=preload; as=image\""));
    assertFalse(readScript("image/components/view/ImageView.vue").contains("crossorigin"));

    String script = readScript("image/main.js");
    String asked = find(script, "imageUrl\\(\\) \\{[^`]*`([^`]*)`")
        .replace("${eXo.env.portal.context}", "/portal")
        .replace("${eXo.env.portal.rest}", "rest")
        .replace("${this.objectType}", find(script, "objectType: '([^']*)'"))
        .replace("${encodeURIComponent(this.name)}", "<encoded name>")
        .replace("${fileId}", "<file id>");
    assertEquals(asked,
                 announcedAddress(jsp, "imageUrl", Map.of("UrlComponentUtils.encodeUrlComponent(name)", "<encoded name>",
                                                          "files.get(0).getId()", "<file id>")));
  }

  /**
   * @param  jsp       content of the JSP
   * @param  variable  the variable that holds the announced address
   * @param  values    the text that stands for each expression of the address
   * @return           the announced address
   */
  private static String announcedAddress(String jsp, String variable, Map<String, String> values) {
    StringBuilder address = new StringBuilder();
    for (String part : find(jsp, "String " + variable + " = ([^;]*);").split(" \\+ ")) {
      address.append(part.startsWith("\"") ? part.substring(1, part.length() - 1) : values.get(part));
    }
    return address.toString();
  }

  private static String find(String text, String regex) {
    Matcher matcher = Pattern.compile(regex).matcher(text);
    assertTrue(matcher.find(), regex);
    return matcher.group(1);
  }

  private static String readScript(String path) throws Exception {
    return Files.readString(VUE_FOLDER.resolve(path), StandardCharsets.UTF_8);
  }

  private static String read(String jspName) throws Exception {
    return Files.readString(JSP_FOLDER.resolve(jspName), StandardCharsets.UTF_8);
  }

}
