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
package io.meeds.content.block.util;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.utils.HTMLSanitizer;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import io.meeds.content.block.constant.ContentBlockFieldType;
import io.meeds.content.block.model.ContentBlockField;
import io.meeds.content.block.model.ContentBlockSchema;

/**
 * Validates the settings of a block against the schema of its type, and
 * resolves them for a reader
 */
public class ContentBlockSettingsUtils {

  public static final String       UNKNOWN_FIELD      = "contentBlock.error.unknownField";

  public static final String       INVALID_VALUE      = "contentBlock.error.invalidValue";

  public static final String       TEXT_TOO_LONG      = "contentBlock.error.textTooLong";

  public static final String       INVALID_COLOR      = "contentBlock.error.invalidColor";

  public static final String       INVALID_URL        = "contentBlock.error.invalidUrl";

  public static final String       TOO_MANY_LANGUAGES = "contentBlock.error.tooManyLanguages";

  public static final String       TOO_MANY_ITEMS     = "contentBlock.error.tooManyItems";

  public static final String       INVALID_IMAGE      = "contentBlock.error.invalidImage";

  public static final String       INVALID_VIDEO      = "contentBlock.error.invalidVideo";

  public static final String       INVALID_FILE_LINK  = "contentBlock.error.invalidFileLink";

  public static final String       INVALID_ANCHOR     = "contentBlock.error.invalidAnchor";

  public static final String       DUPLICATE_ANCHOR   = "contentBlock.error.duplicateAnchor";

  public static final String       UNKNOWN_REFERENCE  = "contentBlock.error.unknownReference";

  /** The key of an item's id in a list */
  public static final String       ITEM_ID            = "id";

  /** The key of a kept image's file id, and of a kept video's */
  public static final String       IMAGE_FILE_ID      = "fileId";

  /** The key of a new image's upload id, and of a new video's, never stored */
  public static final String       IMAGE_UPLOAD_ID    = "uploadId";

  /** The key of an image's alternative text */
  public static final String       IMAGE_ALT_TEXT     = "altText";

  public static final int          MAX_ALT_TEXT_LENGTH = 250;

  public static final int          MAX_URL_LENGTH     = 2000;

  /** The key a linked file holds the path it is read from under */
  public static final String       FILE_LINK_URL      = "url";

  /** The key a linked file holds the name it is shown under */
  public static final String       FILE_LINK_NAME     = "name";

  public static final int          MAX_FILE_NAME_LENGTH = 255;

  public static final int          MAX_LANGUAGES      = 100;

  private static final Log         LOG                = ExoLogger.getLogger(ContentBlockSettingsUtils.class);

  private static final Pattern     COLOR_PATTERN      =
                                                 Pattern.compile("#(?:[0-9a-fA-F]{3}|[0-9a-fA-F]{4}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})");

  private static final Pattern     ICON_PATTERN       = Pattern.compile("(?:fa[a-z]? )?fa-[a-z0-9-]{1,50}");

  private static final Pattern     LANGUAGE_PATTERN   = Pattern.compile("[a-zA-Z]{2,3}(?:[-_][a-zA-Z0-9]{2,8})?");

  private static final Pattern     SCHEME_PATTERN     = Pattern.compile("([a-zA-Z][a-zA-Z0-9+.-]*):.*", Pattern.DOTALL);

  private static final Set<String> ALLOWED_SCHEMES    = Set.of("http", "https", "mailto", "tel");

  private static final Pattern     ITEM_ID_PATTERN    = Pattern.compile("[A-Za-z0-9-]{1,64}");

  /** The characters of a page section's anchor, at most 64 */
  private static final Pattern     ANCHOR_PATTERN     = Pattern.compile("[A-Za-z0-9-]{1,64}");

  private static final Pattern     FILE_ID_PATTERN    = Pattern.compile("[0-9]{1,19}");

  // The path of a file a REST service serves: the portal and its REST
  // context, the service, then the identifier of the file. No query, no
  // fragment, no encoded character, nothing after the identifier
  private static final Pattern     FILE_LINK_PATTERN  =
                                                     Pattern.compile("/[A-Za-z0-9_-]+/[A-Za-z0-9_-]+/([A-Za-z0-9_/-]+)/[A-Za-z0-9-]{1,64}");

  private static final Pattern     UPLOAD_ID_PATTERN  = Pattern.compile("[A-Za-z0-9_.-]{1,100}");

  private ContentBlockSettingsUtils() {
    // Utils class
  }

  /**
   * @param  schema                   the schema of the block's type
   * @param  settings                 the settings as received
   * @return                          the settings to store: the accepted
   *                                  values only, a link target without its
   *                                  whitespace and control characters, each
   *                                  HTML text sanitized
   * @throws IllegalArgumentException with a message code, when a key is not
   *                                    in the schema or a value is not one
   *                                    the schema accepts
   */
  public static Map<String, Object> validate(ContentBlockSchema schema, Map<String, Object> settings) {
    return validateObject(schema.fields(), settings == null ? Map.of() : settings);
  }

  /**
   * @param  schema    the schema of the block's type
   * @param  settings  the stored settings
   * @param  languages the languages to read a text in, by order of
   *                     preference; the first one stored is used when a text
   *                     has none of them
   * @return           the settings with one value per text, each HTML text
   *                   sanitized
   */
  public static Map<String, Object> resolve(ContentBlockSchema schema, Map<String, Object> settings, List<String> languages) {
    return resolveObject(schema.fields(), settings == null ? Map.of() : settings, languages);
  }

  /**
   * @param  schema   the schema of the block's type
   * @param  settings the stored settings
   * @return          the settings with every language of each text, each
   *                  HTML text sanitized
   */
  public static Map<String, Object> sanitize(ContentBlockSchema schema, Map<String, Object> settings) {
    return sanitizeObject(schema.fields(), settings == null ? Map.of() : settings);
  }

  /**
   * @param  schema   the schema of the block's type
   * @param  settings settings validated by
   *                    {@link #validate(ContentBlockSchema, Map)}
   * @return          each image of the settings, items' included, as the
   *                  map the settings hold: a change to one is a change to the
   *                  settings
   */
  public static List<Map<String, Object>> getImages(ContentBlockSchema schema, Map<String, Object> settings) {
    List<Map<String, Object>> images = new ArrayList<>();
    collectFiles(ContentBlockFieldType.IMAGE, schema.fields(), settings == null ? Map.of() : settings, images);
    return images;
  }

  /**
   * @param  schema   the schema of the block's type
   * @param  settings settings validated by
   *                    {@link #validate(ContentBlockSchema, Map)}
   * @return          each video of the settings, items' included, as the
   *                  map the settings hold: a change to one is a change to the
   *                  settings
   */
  public static List<Map<String, Object>> getVideos(ContentBlockSchema schema, Map<String, Object> settings) {
    List<Map<String, Object>> videos = new ArrayList<>();
    collectFiles(ContentBlockFieldType.VIDEO, schema.fields(), settings == null ? Map.of() : settings, videos);
    return videos;
  }

  /**
   * @param  value a link target as received
   * @return       the target without whitespace and control characters, or
   *               null when it is none of: an http, https, mailto or tel
   *               address, a path of the site starting with one slash, an
   *               anchor
   */
  public static String toAllowedUrl(String value) {
    if (value == null) {
      return null;
    }
    StringBuilder builder = new StringBuilder(value.length());
    value.codePoints()
         .filter(c -> !Character.isWhitespace(c) && !Character.isSpaceChar(c) && !Character.isISOControl(c)
             && Character.getType(c) != Character.FORMAT)
         .forEach(builder::appendCodePoint);
    String url = builder.toString();
    if (url.isEmpty() || url.length() > MAX_URL_LENGTH) {
      return null;
    } else if (url.charAt(0) == '#') {
      return url;
    } else if (url.charAt(0) == '/') {
      return url.length() > 1 && (url.charAt(1) == '/' || url.charAt(1) == '\\') ? null : url;
    }
    var matcher = SCHEME_PATTERN.matcher(url);
    return matcher.matches() && ALLOWED_SCHEMES.contains(matcher.group(1).toLowerCase()) ? url : null;
  }

  private static Map<String, Object> validateObject(List<ContentBlockField> fields, Map<?, ?> values) {
    Map<String, Object> result = new LinkedHashMap<>();
    for (Map.Entry<?, ?> entry : values.entrySet()) {
      ContentBlockField field = fields.stream().filter(f -> f.name().equals(entry.getKey())).findFirst().orElse(null);
      if (field == null) {
        LOG.debug("Block settings refused: unknown key '{}'", entry.getKey());
        throw new IllegalArgumentException(UNKNOWN_FIELD);
      }
      Object value = entry.getValue() == null ? null : validateValue(field, entry.getValue());
      if (value != null) {
        result.put(field.name(), value);
      }
    }
    checkReferences(fields, result);
    return result;
  }

  /**
   * Checks that each reference held by the items of a list names an item of
   * the list it targets, in the same object
   */
  private static void checkReferences(List<ContentBlockField> fields, Map<String, Object> object) {
    for (ContentBlockField field : fields) {
      if (field.type() != ContentBlockFieldType.LIST || !(object.get(field.name()) instanceof List<?> items)) {
        continue;
      }
      for (ContentBlockField itemField : field.fields()) {
        if (itemField.type() != ContentBlockFieldType.REFERENCE) {
          continue;
        }
        Object targets = object.get(itemField.values().get(0));
        Set<Object> targetIds = targets instanceof List<?> targetItems ? targetItems.stream()
                                                                                    .map(target -> ((Map<?, ?>) target).get(ITEM_ID))
                                                                                    .collect(Collectors.toSet()) :
                                                                       Set.of();
        for (Object item : items) {
          Object reference = ((Map<?, ?>) item).get(itemField.name());
          check(reference == null || targetIds.contains(reference), itemField, UNKNOWN_REFERENCE, reference);
        }
      }
    }
  }

  private static Object validateValue(ContentBlockField field, Object value) {
    return switch (field.type()) {
    case TEXT, RICH_TEXT -> validateTexts(field, value);
    case ENUM -> check(value instanceof String text && field.values().contains(text), field, INVALID_VALUE, value);
    case BOOLEAN -> check(value instanceof Boolean, field, INVALID_VALUE, value);
    case INTEGER -> {
      check(isIntegerBetween(value, field.min(), field.max()), field, INVALID_VALUE, value);
      yield ((Number) value).intValue();
    }
    case COLOR -> check(value instanceof String text && COLOR_PATTERN.matcher(text).matches(), field, INVALID_COLOR, value);
    case ICON -> check(value instanceof String text && ICON_PATTERN.matcher(text).matches(), field, INVALID_VALUE, value);
    case URL -> validateUrl(field, value);
    case OBJECT -> {
      check(value instanceof Map, field, INVALID_VALUE, value);
      Map<String, Object> object = validateObject(field.fields(), (Map<?, ?>) value);
      yield object.isEmpty() ? null : object;
    }
    case LANGUAGES -> validateLanguages(field, value);
    case LIST -> validateList(field, value);
    case IMAGE -> validateImage(field, value);
    case VIDEO -> validateVideo(field, value);
    case FILE_LINK -> validateFileLink(field, value);
    case ANCHOR -> validateIdentifier(field, value, ANCHOR_PATTERN, INVALID_ANCHOR);
    case REFERENCE -> validateIdentifier(field, value, ITEM_ID_PATTERN, INVALID_VALUE);
    };
  }

  private static Object validateLanguages(ContentBlockField field, Object value) {
    check(value instanceof List, field, INVALID_VALUE, value);
    List<?> values = (List<?>) value;
    check(values.size() <= field.max(), field, TOO_MANY_ITEMS, values.size());
    Set<String> languages = new LinkedHashSet<>();
    for (Object language : values) {
      check(language instanceof String text && LANGUAGE_PATTERN.matcher(text).matches(), field, INVALID_VALUE, language);
      languages.add(((String) language).replace('_', '-'));
    }
    return languages.isEmpty() ? null : new ArrayList<>(languages);
  }

  private static Object validateList(ContentBlockField field, Object value) {
    check(value instanceof List, field, INVALID_VALUE, value);
    List<?> values = (List<?>) value;
    check(values.size() <= field.max(), field, TOO_MANY_ITEMS, values.size());
    List<Map<String, Object>> items = new ArrayList<>();
    Set<String> ids = new HashSet<>();
    for (Object itemValue : values) {
      check(itemValue instanceof Map, field, INVALID_VALUE, itemValue);
      Map<Object, Object> itemValues = new LinkedHashMap<>((Map<?, ?>) itemValue);
      Object id = itemValues.remove(ITEM_ID);
      if (id == null) {
        id = UUID.randomUUID().toString();
      }
      check(id instanceof String text && ITEM_ID_PATTERN.matcher(text).matches() && ids.add(text), field, INVALID_VALUE, id);
      Map<String, Object> item = new LinkedHashMap<>();
      item.put(ITEM_ID, id);
      item.putAll(validateObject(field.fields(), itemValues));
      items.add(item);
    }
    checkUniqueAnchors(field, items);
    return items.isEmpty() ? null : items;
  }

  private static void checkUniqueAnchors(ContentBlockField field, List<Map<String, Object>> items) {
    for (ContentBlockField itemField : field.fields()) {
      if (itemField.type() == ContentBlockFieldType.ANCHOR) {
        Set<Object> anchors = new HashSet<>();
        items.stream()
             .map(item -> item.get(itemField.name()))
             .filter(Objects::nonNull)
             .forEach(anchor -> check(anchors.add(anchor), itemField, DUPLICATE_ANCHOR, anchor));
      }
    }
  }

  private static Object validateIdentifier(ContentBlockField field, Object value, Pattern pattern, String messageCode) {
    check(value instanceof String, field, messageCode, value);
    if (StringUtils.isEmpty((String) value)) {
      return null;
    }
    return check(pattern.matcher((String) value).matches(), field, messageCode, value);
  }

  private static Object validateImage(ContentBlockField field, Object value) {
    check(value instanceof Map, field, INVALID_IMAGE, value);
    Map<?, ?> values = (Map<?, ?>) value;
    check(values.keySet().stream().allMatch(key -> IMAGE_FILE_ID.equals(key) || IMAGE_UPLOAD_ID.equals(key) || IMAGE_ALT_TEXT.equals(key)),
          field,
          UNKNOWN_FIELD,
          value);
    Object fileId = values.get(IMAGE_FILE_ID);
    Object uploadId = values.get(IMAGE_UPLOAD_ID);
    if (fileId == null && uploadId == null) {
      return null;
    }
    Map<String, Object> image = new LinkedHashMap<>();
    if (fileId != null) {
      check(uploadId == null && fileId instanceof String text && FILE_ID_PATTERN.matcher(text).matches(), field, INVALID_IMAGE, value);
      image.put(IMAGE_FILE_ID, fileId);
    } else {
      check(uploadId instanceof String text && UPLOAD_ID_PATTERN.matcher(text).matches(), field, INVALID_IMAGE, value);
      image.put(IMAGE_UPLOAD_ID, uploadId);
    }
    Object altText = values.get(IMAGE_ALT_TEXT);
    if (altText != null) {
      check(altText instanceof String, field, INVALID_VALUE, value);
      check(((String) altText).length() <= MAX_ALT_TEXT_LENGTH, field, TEXT_TOO_LONG, value);
      if (StringUtils.isNotBlank((String) altText)) {
        image.put(IMAGE_ALT_TEXT, altText);
      }
    }
    return image;
  }

  private static Object validateVideo(ContentBlockField field, Object value) {
    check(value instanceof Map, field, INVALID_VIDEO, value);
    Map<?, ?> values = (Map<?, ?>) value;
    check(values.keySet().stream().allMatch(key -> IMAGE_FILE_ID.equals(key) || IMAGE_UPLOAD_ID.equals(key)),
          field,
          UNKNOWN_FIELD,
          value);
    Object fileId = values.get(IMAGE_FILE_ID);
    Object uploadId = values.get(IMAGE_UPLOAD_ID);
    if (fileId == null && uploadId == null) {
      return null;
    }
    Map<String, Object> video = new LinkedHashMap<>();
    if (fileId != null) {
      check(uploadId == null && fileId instanceof String text && FILE_ID_PATTERN.matcher(text).matches(), field, INVALID_VIDEO, value);
      video.put(IMAGE_FILE_ID, fileId);
    } else {
      check(uploadId instanceof String text && UPLOAD_ID_PATTERN.matcher(text).matches(), field, INVALID_VIDEO, value);
      video.put(IMAGE_UPLOAD_ID, uploadId);
    }
    return video;
  }

  private static Object validateFileLink(ContentBlockField field, Object value) {
    check(value instanceof Map, field, INVALID_FILE_LINK, value);
    Map<?, ?> values = (Map<?, ?>) value;
    check(values.keySet().stream().allMatch(key -> FILE_LINK_URL.equals(key) || FILE_LINK_NAME.equals(key)),
          field,
          UNKNOWN_FIELD,
          value);
    Object url = values.get(FILE_LINK_URL);
    Object name = values.get(FILE_LINK_NAME);
    if (url == null && name == null) {
      return null;
    }
    // The file is read from one of the services the field lists, and from
    // nothing else of the platform: a visitor's browser asks for this path
    check(url instanceof String path && path.length() <= MAX_URL_LENGTH && isFileOfServices(path, field.values()),
          field,
          INVALID_FILE_LINK,
          value);
    check(name == null || name instanceof String text && text.length() <= MAX_FILE_NAME_LENGTH, field, INVALID_FILE_LINK, value);
    Map<String, Object> fileLink = new LinkedHashMap<>();
    fileLink.put(FILE_LINK_URL, url);
    if (StringUtils.isNotBlank((String) name)) {
      fileLink.put(FILE_LINK_NAME, ((String) name).trim());
    }
    return fileLink;
  }

  private static boolean isFileOfServices(String path, List<String> services) {
    var matcher = FILE_LINK_PATTERN.matcher(path);
    return matcher.matches() && services.contains(matcher.group(1));
  }

  @SuppressWarnings("unchecked")
  private static void collectFiles(ContentBlockFieldType type,
                                   List<ContentBlockField> fields,
                                   Map<?, ?> values,
                                   List<Map<String, Object>> files) {
    for (ContentBlockField field : fields) {
      Object value = values.get(field.name());
      if (field.type() == type && value instanceof Map<?, ?> file) {
        files.add((Map<String, Object>) file);
      } else if (field.type() == ContentBlockFieldType.OBJECT && value instanceof Map<?, ?> object) {
        collectFiles(type, field.fields(), object, files);
      } else if (field.type() == ContentBlockFieldType.LIST && value instanceof List<?> items) {
        items.stream().filter(Map.class::isInstance).forEach(item -> collectFiles(type, field.fields(), (Map<?, ?>) item, files));
      }
    }
  }

  private static Object validateUrl(ContentBlockField field, Object value) {
    check(value instanceof String, field, INVALID_URL, value);
    if (StringUtils.isBlank((String) value)) {
      return null;
    }
    String url = toAllowedUrl((String) value);
    check(url != null, field, INVALID_URL, url);
    if (!field.values().isEmpty()) {
      // A field that lists its schemes takes an address of one of them only
      var matcher = SCHEME_PATTERN.matcher(url);
      check(matcher.matches() && field.values().contains(matcher.group(1).toLowerCase()), field, INVALID_URL, url);
    }
    return url;
  }

  private static Object validateTexts(ContentBlockField field, Object value) {
    check(value instanceof Map, field, INVALID_VALUE, value);
    Map<?, ?> texts = (Map<?, ?>) value;
    check(texts.size() <= MAX_LANGUAGES, field, TOO_MANY_LANGUAGES, value);
    Map<String, Object> result = new LinkedHashMap<>();
    for (Map.Entry<?, ?> entry : texts.entrySet()) {
      check(entry.getKey() instanceof String language && LANGUAGE_PATTERN.matcher(language).matches(), field, INVALID_VALUE, value);
      if (entry.getValue() == null) {
        continue;
      }
      check(entry.getValue() instanceof String, field, INVALID_VALUE, value);
      String text = (String) entry.getValue();
      check(text.length() <= field.max(), field, TEXT_TOO_LONG, value);
      if (field.type() == ContentBlockFieldType.RICH_TEXT) {
        // Nothing the sanitizer refuses is stored. It writes some characters
        // as entities: the bound holds for the text as stored, which is the
        // one its editor receives and sends back
        text = sanitizeToStore(field, text, value);
        check(text.length() <= field.max(), field, TEXT_TOO_LONG, value);
      }
      if (StringUtils.isNotBlank(text)) {
        result.put((String) entry.getKey(), text);
      }
    }
    return result.isEmpty() ? null : result;
  }

  private static boolean isIntegerBetween(Object value, int min, int max) {
    return (value instanceof Integer || value instanceof Long || value instanceof Short || value instanceof Byte)
        && ((Number) value).longValue() >= min
        && ((Number) value).longValue() <= max;
  }

  private static Object check(boolean valid, ContentBlockField field, String messageCode, Object value) {
    if (!valid) {
      LOG.debug("Block settings refused: key '{}' does not accept its value ({})", field.name(), messageCode);
      throw new IllegalArgumentException(messageCode);
    }
    return value;
  }

  private static Map<String, Object> resolveObject(List<ContentBlockField> fields, Map<?, ?> values, List<String> languages) {
    Map<String, Object> result = new LinkedHashMap<>();
    for (ContentBlockField field : fields) {
      Object value = values.get(field.name());
      if (value == null) {
        continue;
      }
      Object resolved = value;
      if (field.type() == ContentBlockFieldType.TEXT || field.type() == ContentBlockFieldType.RICH_TEXT) {
        resolved = value instanceof Map<?, ?> texts ? resolveText(texts, languages) : null;
        if (resolved != null && field.type() == ContentBlockFieldType.RICH_TEXT) {
          resolved = sanitize(field, (String) resolved);
        }
      } else if (field.type() == ContentBlockFieldType.OBJECT) {
        resolved = value instanceof Map<?, ?> object ? resolveObject(field.fields(), object, languages) : null;
      } else if (field.type() == ContentBlockFieldType.LIST) {
        resolved = value instanceof List<?> items ? resolveList(field, items, languages) : null;
      } else if (field.type() == ContentBlockFieldType.FILE_LINK) {
        // A reader of the block gets the path only: the name of the file is
        // for those its application lets read it, and for the block's editor
        resolved = value instanceof Map<?, ?> file && file.get(FILE_LINK_URL) != null
                                                                                      ? Map.of(FILE_LINK_URL, file.get(FILE_LINK_URL))
                                                                                      : null;
      }
      if (resolved != null) {
        result.put(field.name(), resolved);
      }
    }
    return result;
  }

  private static List<Map<String, Object>> resolveList(ContentBlockField field, List<?> items, List<String> languages) {
    return items.stream()
                .filter(Map.class::isInstance)
                .map(item -> {
                  Map<String, Object> resolved = new LinkedHashMap<>();
                  resolved.put(ITEM_ID, ((Map<?, ?>) item).get(ITEM_ID));
                  resolved.putAll(resolveObject(field.fields(), (Map<?, ?>) item, languages));
                  return resolved;
                })
                .toList();
  }

  private static Map<String, Object> sanitizeObject(List<ContentBlockField> fields, Map<?, ?> values) {
    Map<String, Object> result = new LinkedHashMap<>();
    values.forEach((key, value) -> result.put(String.valueOf(key), value));
    for (ContentBlockField field : fields) {
      Object value = values.get(field.name());
      if (field.type() == ContentBlockFieldType.RICH_TEXT && value instanceof Map<?, ?> texts) {
        Map<String, Object> sanitized = new LinkedHashMap<>();
        texts.forEach((language, text) -> sanitized.put(String.valueOf(language),
                                                        text instanceof String html ? sanitize(field, html) : text));
        result.put(field.name(), sanitized);
      } else if (field.type() == ContentBlockFieldType.OBJECT && value instanceof Map<?, ?> object) {
        result.put(field.name(), sanitizeObject(field.fields(), object));
      } else if (field.type() == ContentBlockFieldType.LIST && value instanceof List<?> items) {
        result.put(field.name(),
                   items.stream().filter(Map.class::isInstance).map(item -> sanitizeObject(field.fields(), (Map<?, ?>) item)).toList());
      }
    }
    return result;
  }

  private static String sanitizeToStore(ContentBlockField field, String html, Object value) {
    try {
      return HTMLSanitizer.sanitize(html);
    } catch (Exception | AssertionError e) { // NOSONAR the sanitizer's policy
                                             // fails with an AssertionError on
                                             // some inputs
      LOG.debug("The HTML text '{}' of a block can't be sanitized, it is refused", field.name(), e);
      return (String) check(false, field, INVALID_VALUE, value);
    }
  }

  private static String resolveText(Map<?, ?> texts, List<String> languages) {
    for (String language : languages) {
      if (texts.get(language) instanceof String text) {
        return text;
      }
    }
    return texts.values().stream().filter(String.class::isInstance).map(String.class::cast).findFirst().orElse(null);
  }

  private static String sanitize(ContentBlockField field, String html) {
    try {
      return HTMLSanitizer.sanitize(html);
    } catch (Exception | AssertionError e) { // NOSONAR the sanitizer's policy
                                             // fails with an AssertionError on
                                             // some inputs
      LOG.warn("The HTML text '{}' of a block can't be sanitized, it is read as empty", field.name(), e);
      return "";
    }
  }

}
