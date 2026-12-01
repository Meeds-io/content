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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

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

  public static final int          MAX_URL_LENGTH     = 2000;

  public static final int          MAX_LANGUAGES      = 100;

  private static final Log         LOG                = ExoLogger.getLogger(ContentBlockSettingsUtils.class);

  private static final Pattern     COLOR_PATTERN      =
                                                 Pattern.compile("#(?:[0-9a-fA-F]{3}|[0-9a-fA-F]{4}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})");

  private static final Pattern     ICON_PATTERN       = Pattern.compile("(?:fa[a-z]? )?fa-[a-z0-9-]{1,50}");

  private static final Pattern     LANGUAGE_PATTERN   = Pattern.compile("[a-zA-Z]{2,3}(?:[-_][a-zA-Z0-9]{2,8})?");

  private static final Pattern     SCHEME_PATTERN     = Pattern.compile("([a-zA-Z][a-zA-Z0-9+.-]*):.*", Pattern.DOTALL);

  private static final Set<String> ALLOWED_SCHEMES    = Set.of("http", "https", "mailto", "tel");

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
    return result;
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
    };
  }

  private static Object validateUrl(ContentBlockField field, Object value) {
    check(value instanceof String, field, INVALID_URL, value);
    if (StringUtils.isBlank((String) value)) {
      return null;
    }
    String url = toAllowedUrl((String) value);
    return check(url != null, field, INVALID_URL, url);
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
      }
      if (resolved != null) {
        result.put(field.name(), resolved);
      }
    }
    return result;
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
