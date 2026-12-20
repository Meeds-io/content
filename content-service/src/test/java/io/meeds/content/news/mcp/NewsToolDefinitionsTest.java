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
package io.meeds.content.news.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.net.URL;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.Test;

import io.meeds.mcp.server.model.SimpleToolDefinition;
import io.meeds.mcp.server.util.McpToolUtils;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Pins that the content add-on's tool methods and its shipped
 * {@code ai-tool-definitions.json} match: mcp-server turns a public method
 * into a tool only when a definition carries its snake_case name, and binds
 * each argument by the camelCase of its {@code input_schema} property to the
 * Java parameter of that name, passing null when none has it. Neither is
 * checked by mcp-server at build time or at boot.
 */
public class NewsToolDefinitionsTest {

  /**
   * Every public tool method has a definition, every definition has a
   * method, and every {@code input_schema} property of a definition names a
   * parameter of its method, once turned to camelCase.
   * Mutants: a definition dropped or renamed, a method renamed, a property
   * (upload_id above all) whose parameter is missing or named otherwise.
   */
  @Test
  public void everyToolMethodAndDefinitionMatch() {
    Map<String, Method> methods = Arrays.stream(NewsMcpTool.class.getDeclaredMethods())
                                        .filter(method -> Modifier.isPublic(method.getModifiers()))
                                        .filter(method -> !Modifier.isStatic(method.getModifiers()))
                                        .filter(method -> !method.isSynthetic())
                                        .collect(Collectors.toMap(method -> toSnakeCase(method.getName()), Function.identity()));
    Map<String, SimpleToolDefinition> definitions = shippedTools();

    assertEquals(methods.keySet(), definitions.keySet());
    definitions.forEach((name, definition) -> {
      Set<String> parameters = Arrays.stream(methods.get(name).getParameters())
                                     .map(Parameter::getName)
                                     .collect(Collectors.toSet());
      JsonNode schema = JsonMapper.builder().build().readTree(definition.getInputSchema());
      Set<String> properties = new HashSet<>();
      schema.path("properties").propertyNames().forEach(property -> properties.add(toCamelCase(property)));
      assertTrue(name + ": " + properties + " not all in " + parameters, parameters.containsAll(properties));
    });
    assertTrue(definitions.get("set_news_illustration").getInputSchema().contains("\"upload_id\""));
  }

  /**
   * The two news listings require no argument, so a model with no space id
   * leaves it out instead of inventing one, and both take a publication
   * bound; their descriptions say what leaving the space or the term out does
   * (EXO-95851). Mutants: target_space_id or query required again, the bound
   * dropped, the descriptions reverted.
   */
  @Test
  public void theNewsListingsRequireNoArgumentAndTakeAPublicationBound() {
    Map<String, SimpleToolDefinition> definitions = shippedTools();
    for (String name : List.of("get_news_list", "search_news")) {
      JsonNode schema = JsonMapper.builder().build().readTree(definitions.get(name).getInputSchema());
      assertEquals(name, 0, schema.path("required").size());
      assertEquals(name, "string", schema.path("properties").path("published_since").path("type").asString());
      assertTrue(name, definitions.get(name).getDescription().contains("published_since"));
    }
    assertTrue(definitions.get("get_news_list").getDescription().contains("when target_space_id is left out"));
    assertTrue(definitions.get("search_news").getDescription().contains("Leave query out"));
    // a run limited to a space never gets another space's article published to everyone
    assertTrue(definitions.get("get_news_list").getDescription().contains("those published to everyone (not in a run limited to a space)"));
    // a term search reads the user's own streams: only the listing adds the articles published to everyone
    String search = definitions.get("search_news").getDescription();
    assertTrue(search, search.contains("Leave query out to list the articles as get_news_list does, those published to everyone included "
        + "(not in a run limited to a space)"));
    assertFalse(search, search.contains("you belong to, and those published to everyone"));
    for (String name : List.of("get_news_list", "search_news")) {
      // the scan bound applies to a dated listing too: a short page is never the end
      assertTrue(name, definitions.get(name).getDescription().contains("With published_since, or in a run limited to a space"));
      assertTrue(name, definitions.get(name).getInputSchema().contains("is read in UTC"));
    }
  }

  /**
   * An article posted in its space is published, whatever its
   * published_to_news_targets says: that flag only tells the news targets
   * apart, and the model read « the published articles » as the former
   * is_published true, leaving out every article posted in the user's spaces
   * (EXO-95864). Both listings say so, by the fields' new names, and ask for
   * every article listed. Mutants: the sentence dropped from either tool, the
   * request to name every article dropped, is_published named again.
   */
  @Test
  public void theNewsListingsSayAPostedArticleIsPublished() {
    Map<String, SimpleToolDefinition> definitions = shippedTools();
    for (String name : List.of("get_news_list", "search_news")) {
      String description = definitions.get(name).getDescription();
      assertTrue(name, description.contains("An article whose published_in_space is true is published: posted in its space, it is one of "
          + "the published articles and of the latest news, whatever published_to_news_targets says; published_to_news_targets only tells "
          + "whether it was also published to the platform's news targets (homepage, sections)."));
      assertFalse(name, description.contains("is_published"));
      assertTrue(name, description.contains("Asked for the latest news or the published articles, name every article listed, those posted "
          + "in the user's spaces and those published to everyone, newest first."));
    }
  }

  /**
   * A listed article holds its summary and its full content, as get_news_by_id
   * would give them, so the listing says to answer from them and the read
   * says it is not for a listed article (EXO-97909): on 20 Dec the content
   * specialist on Mistral 5 Nano listed the last 30 days' articles, then read
   * each one again with get_news_by_id, one model round more per answer.
   * Mutants: either sentence removed.
   */
  @Test
  public void aListedArticleIsNotReadAgain() {
    Map<String, SimpleToolDefinition> definitions = shippedTools();
    assertTrue(definitions.get("get_news_list")
                          .getDescription()
                          .contains("Each article comes with its summary and its full content: answer from them, and never read a listed article "
                              + "again with get_news_by_id."));
    assertTrue(definitions.get("get_news_by_id")
                          .getDescription()
                          .contains("An article that get_news_list or search_news returned already holds its summary and its content: read one "
                              + "with this tool only when it was not listed, or for another translation."));
  }

  /**
   * The new texts of the two news listings, and of publish_news,
   * schedule_news and publish_news_in_activity_stream (their space-limited
   * audience, EXO-96257), reach an
   * upgraded instance on a plain restart: the add-on lists the digests of the
   * texts it shipped before, which the MCP server replaces when nobody edited
   * them, and the current text replaces nothing (EXO-95851). The server's own digest of the
   * current text is the one the jq recipe gives, so the listed digests are
   * the ones the server compares. Mutants: a digest dropped, the file
   * dropped, the current text listed.
   */
  @Test
  public void theNewsListingsReplaceTheTextsTheyShippedBefore() throws Exception {
    Map<String, SimpleToolDefinition> definitions = shippedTools();
    JsonNode upgrades = JsonMapper.builder().build().readTree(new File(classesDir(), "ai-tool-definition-upgrades.json"));
    Map<String, Set<String>> replaced = new HashMap<>();
    upgrades.path("tools").forEach(tool -> {
      Set<String> digests = new HashSet<>();
      tool.path("replaced_definitions").forEach(digest -> digests.add(digest.asString()));
      replaced.put(tool.path("name").asString(), digests);
    });
    // the digests (jq -jcS '{description, input_schema}' | shasum -a 256) of the texts content shipped before:
    // 981abe28c, then 3380e0aca, then the text the test rig ran with EXO-95851 before its space-scope wording, then
    // 10d37fd29 (EXO-95851), before a posted article was said to be published, then the text of a3454fb97, which
    // the FOP-141 test rig ran before the list named published_in_space (EXO-95864)
    assertEquals(Set.of("29d01274a47cb3afcbd076b3644b9bf5b968c4c5cc8850bdac78b18a0003664a",
                        "dcbe29d379a54bf2117fe456cd17dc4dd7485ca641aa3a870ef4eb203cfc3cdb",
                        "7d1f7b5d58bab1a7a2eb4a34b1c36276cb1cc026688095b83da14e217636e49a",
                        "36f90fd3d55a94183cb6ea759777551289dbcc923a01774d3f0130d75e63c4ac",
                        "31293427217b1492d242441ef35634e0a54e4ae8b5485f4f392b37fbfbb46db7",
                        // feature/rtd's text before it said each listed article holds its content (EXO-97909)
                        "2a1f88629450d9659d3887edd768094a10228e13269429d9fe958d208da66ed4"),
                 replaced.get("get_news_list"));
    // feature/rtd's text of get_news_by_id before it said a listed article needs no read (EXO-97909)
    assertEquals(Set.of("6659a71cbe098dff7c6821df424dde2484566e9e3f60ee96b3a423bc9563c19c"), replaced.get("get_news_by_id"));
    assertEquals(Set.of("0f48337fe5dea56877a848dc49a1c64444b44c952cf78e6ce3c4d95631ee3649",
                        "eda7c7fe5053f1d9a17256b74dceddca5175330fadb5889b04a7baa44b24f082",
                        "350b4dba647bb6309ed4f45610dc6017645246ff8e82275076ea551672de1789",
                        "065eb3be5f08c31a161079914fafdf0b3d57c2d0da7dd6281005f013cadc3524",
                        "d9137888491c50637754c80b659f3563f06f4de111f6e9d865547d48b3f5353f"),
                 replaced.get("search_news"));
    // the texts of publish_news and schedule_news on feature/rtd before their space-limited audience (EXO-96257)
    assertEquals(Set.of("8f0bf61ad873f488090063348d574792b1793ba451fc170016d8826a76e649bf"), replaced.get("publish_news"));
    assertEquals(Set.of("451d5f7fb65728902d44c8c8817338c008e6cde3df7c087c296e2472e1d9e7c6"), replaced.get("schedule_news"));
    assertEquals(Set.of("ea8a2823794a40c851e1e2951a33657157ab5f5066632ae005a12034bf31473c"),
                 replaced.get("publish_news_in_activity_stream"));
    for (String name : List.of("get_news_list",
                               "get_news_by_id",
                               "search_news",
                               "publish_news",
                               "schedule_news",
                               "publish_news_in_activity_stream")) {
      SimpleToolDefinition current = definitions.get(name);
      String digest = McpToolUtils.definitionDigest(current.getDescription(), current.getInputSchema());
      assertFalse(name + ": the current text replaces nothing", replaced.get(name).contains(digest));
    }
    // the server's digest of the current text equals the jq recipe's
    SimpleToolDefinition list = definitions.get("get_news_list");
    assertEquals("a5f768ba9d1e193cbc5b87e9975eb8add46dbc5be085ccbacdb94efc0c9e5036",
                 McpToolUtils.definitionDigest(list.getDescription(), list.getInputSchema()));
    SimpleToolDefinition search = definitions.get("search_news");
    assertEquals("e1f3d5ca443063066a34a8c860cce926566208b7c02f0747bcbd2612e8cb6473",
                 McpToolUtils.definitionDigest(search.getDescription(), search.getInputSchema()));
  }

  /**
   * Turns a Java method name into the tool name mcp-server looks up.
   *
   * @param name the camelCase name
   * @return the snake_case name
   */
  private static String toSnakeCase(String name) {
    return name.replaceAll("([A-Z])", "_$1").toLowerCase(Locale.ROOT);
  }

  /**
   * Turns a snake_case argument name into the Java parameter name it binds
   * to.
   *
   * @param name the snake_case name
   * @return the camelCase name
   */
  private static String toCamelCase(String name) {
    StringBuilder camelCase = new StringBuilder();
    boolean upper = false;
    for (char c : name.toCharArray()) {
      if (c == '_') {
        upper = true;
      } else {
        camelCase.append(upper ? Character.toUpperCase(c) : c);
        upper = false;
      }
    }
    return camelCase.toString();
  }

  /**
   * @return the folder holding the module's classes and resources
   */
  private static File classesDir() {
    try {
      return new File(NewsMcpTool.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    } catch (Exception e) {
      throw new IllegalStateException("The module's classes folder couldn't be read", e);
    }
  }

  /**
   * Reads the definitions the module ships.
   *
   * @return every shipped tool definition, by name
   */
  private static Map<String, SimpleToolDefinition> shippedTools() {
    try {
      URL url = new File(classesDir(), "ai-tool-definitions.json").toURI().toURL();
      return McpToolUtils.parseToolDefinitions(url)
                         .stream()
                         .collect(Collectors.toMap(SimpleToolDefinition::getName, Function.identity()));
    } catch (Exception e) {
      throw new IllegalStateException("The tool definitions couldn't be read", e);
    }
  }

}
