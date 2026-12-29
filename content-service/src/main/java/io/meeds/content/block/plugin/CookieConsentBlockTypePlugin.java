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
package io.meeds.content.block.plugin;

import static io.meeds.content.block.model.ContentBlockField.enumeration;
import static io.meeds.content.block.model.ContentBlockField.list;
import static io.meeds.content.block.model.ContentBlockField.text;
import static io.meeds.content.block.model.ContentBlockField.url;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import io.meeds.content.block.model.ConsentEmbeddedContent;
import io.meeds.content.block.model.ContentBlock;
import io.meeds.content.block.model.ContentBlockSchema;
import io.meeds.content.block.service.ConsentEmbeddedContentService;
import io.meeds.social.util.JsonUtils;

/**
 * The Cookie Consent of a site: what it says to a visitor, and the cookie
 * categories with the scripts and the embedded contents each one covers. The
 * categories become the consent rules of the site while its window is in the
 * published site layout.
 */
@Component
public class CookieConsentBlockTypePlugin implements SiteBlockTypePlugin {

  public static final String              TYPE                  = "cookie-consent";

  public static final String              SITE_CONSENT_PROPERTY = "consent";

  /** The category that is always on: it can't be removed and covers no item */
  public static final String              NECESSARY             = "necessary";

  public static final String              AUDIENCE              = "audience";

  public static final String              VIDEOS                = "videos";

  public static final int                 MAX_CATEGORIES        = 20;

  /** The most items a category covers */
  public static final int                 MAX_ITEMS             = 500;

  private static final String             DURATION              = "duration";

  private static final String             DEFAULT_DURATION      = "6";

  private static final String             CATEGORIES            = "categories";

  private static final String             ITEMS                 = "items";

  private static final String             ID                    = "id";

  private static final ContentBlockSchema SCHEMA                =
                                                 new ContentBlockSchema(TYPE,
                                                                        List.of(text("title", 100),
                                                                                text("message", 500),
                                                                                text("policyLabel", 100),
                                                                                url("policyUrl"),
                                                                                enumeration("position", "bar", "box"),
                                                                                // Months
                                                                                enumeration(DURATION, "3", DEFAULT_DURATION, "12"),
                                                                                list(CATEGORIES,
                                                                                     MAX_CATEGORIES,
                                                                                     text("name", 100),
                                                                                     text("description", 300),
                                                                                     // Each item is its id only
                                                                                     list(ITEMS, MAX_ITEMS))));

  @Autowired
  private ConsentEmbeddedContentService   consentEmbeddedContentService;

  @Override
  public String getType() {
    return TYPE;
  }

  @Override
  public ContentBlockSchema getSchema() {
    return SCHEMA;
  }

  @Override
  public String getContentId() {
    return "content/CookieConsent";
  }

  @Override
  public String getSiteProperty() {
    return SITE_CONSENT_PROPERTY;
  }

  /**
   * The rules of the site stay until the settings of its consent are saved:
   * those of the site it was copied from, or of the consent it replaces, so
   * that nothing they hold back loads meanwhile.
   */
  @Override
  public boolean isSitePropertyKept() {
    return true;
  }

  @Override
  public String toSiteProperty(ContentBlock block, Map<String, Object> settings) {
    List<ConsentCategory> categories = getCategories(settings);
    Object duration = settings == null ? null : settings.get(DURATION);
    return JsonUtils.toJsonString(new ConsentRules(getHash(categories),
                                                   Integer.parseInt(Objects.toString(duration, DEFAULT_DURATION)),
                                                   block == null ? null : block.name(),
                                                   categories));
  }

  /**
   * @return the categories with what each one covers, Necessary first whatever
   *         was stored; the default ones when none was stored. An item stored in
   *         two categories is in the first one only.
   */
  private List<ConsentCategory> getCategories(Map<String, Object> settings) {
    List<ConsentCategory> categories = new ArrayList<>();
    categories.add(new ConsentCategory(NECESSARY, true, List.of()));
    if (settings != null && settings.get(CATEGORIES) instanceof List<?> storedCategories) {
      Set<String> coveredItems = new LinkedHashSet<>();
      for (Object storedCategory : storedCategories) {
        String id = getId(storedCategory);
        if (id != null && !NECESSARY.equals(id)) {
          categories.add(new ConsentCategory(id,
                                             false,
                                             getItems((Map<?, ?>) storedCategory).stream().filter(coveredItems::add).toList()));
        }
      }
    } else {
      categories.add(new ConsentCategory(AUDIENCE, false, List.of()));
      categories.add(new ConsentCategory(VIDEOS,
                                         false,
                                         consentEmbeddedContentService.getEmbeddedContents()
                                                                      .stream()
                                                                      .map(ConsentEmbeddedContent::id)
                                                                      .toList()));
    }
    return categories;
  }

  private List<String> getItems(Map<?, ?> category) {
    return category.get(ITEMS) instanceof List<?> items ? items.stream()
                                                              .map(CookieConsentBlockTypePlugin::getId)
                                                              .filter(Objects::nonNull)
                                                              .toList()
                                                        : List.of();
  }

  private static String getId(Object value) {
    return value instanceof Map<?, ?> map && map.get(ID) instanceof String id ? id : null;
  }

  /**
   * The visitors are asked again once the hash changes: when a category is added
   * or removed, or what one covers changes; not when they are renamed or moved
   */
  private String getHash(List<ConsentCategory> categories) {
    List<List<String>> content = categories.stream()
                                           .sorted(Comparator.comparing(ConsentCategory::id))
                                           .map(category -> {
                                             List<String> values = new ArrayList<>(category.items().stream().sorted().toList());
                                             values.add(0, category.id());
                                             return values;
                                           })
                                           .toList();
    return DigestUtils.sha256Hex(JsonUtils.toJsonString(content)).substring(0, 16);
  }

  private record ConsentRules(String hash, int months, String block, List<ConsentCategory> categories) {
  }

  private record ConsentCategory(String id, boolean necessary, List<String> items) {
  }

}
