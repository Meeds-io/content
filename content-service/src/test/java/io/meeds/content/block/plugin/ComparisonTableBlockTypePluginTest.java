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

import static io.meeds.content.block.util.ContentBlockSettingsUtils.ITEM_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.meeds.content.block.util.ContentBlockSettingsUtils;

class ComparisonTableBlockTypePluginTest {

  // The bounds of the Comparison Table, written out: a test reading the plugin's constants would move with them
  private static final int MAX_COLUMNS            = 4;

  private static final int MAX_ROWS               = 100;

  private static final int MAX_CELLS              = 400;

  private static final int MAX_COLUMN_NAME_LENGTH = 100;

  private static final int MAX_ROW_LABEL_LENGTH   = 200;

  private static final int MAX_CELL_TEXT_LENGTH   = 50;

  private final ComparisonTableBlockTypePlugin plugin = new ComparisonTableBlockTypePlugin();

  @Test
  void testComparisonTableSettingsAreAccepted() {
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("columns", new ArrayList<>(List.of(column("column-1"), column("column-2"))));
    settings.put("rows", new ArrayList<>(List.of(row("group-1", "group"), row("row-1", "row"))));
    settings.put("cells",
                 new ArrayList<>(List.of(cell("cell-1", "row-1", "column-1", "check"),
                                         cell("cell-2", "row-1", "column-2", "text"))));
    settings.put("checkColor", "#2EB58CFF");
    settings.put("crossColor", "#BC4343");
    settings.put("stickyHeader", true);

    assertEquals("comparison-table", plugin.getType());
    assertEquals(settings, ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
  }

  @Test
  void testComparisonTableRefusesWhatItsSettingsDoNotOffer() {
    assertRefused(ContentBlockSettingsUtils.INVALID_COLOR, Map.of("checkColor", "green"));
    assertRefused(ContentBlockSettingsUtils.INVALID_COLOR, Map.of("crossColor", "red"));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("stickyHeader", "true"));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, Map.of("title", Map.of("en", "Compare our offers")));
    assertRefused(ContentBlockSettingsUtils.INVALID_COLOR, Map.of("columns", List.of(Map.of("color", "blue"))));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, Map.of("columns", List.of(Map.of("url", "https://meeds.io"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("rows", List.of(Map.of("kind", "title"))));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, Map.of("rows", List.of(Map.of("group", "group-1"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("cells", List.of(Map.of("type", "icon"))));
    assertRefused(ContentBlockSettingsUtils.INVALID_VALUE, Map.of("cells", List.of(Map.of("text", "Up to 50"))));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_FIELD, Map.of("cells", List.of(Map.of("html", Map.of("en", "<b>50</b>")))));
  }

  @Test
  void testFourColumnsAtMost() {
    assertEquals(MAX_COLUMNS, validatedSize("columns", MAX_COLUMNS));
    assertRefused(ContentBlockSettingsUtils.TOO_MANY_ITEMS, items("columns", MAX_COLUMNS + 1));
  }

  @Test
  void testRowsAndCellsAreBounded() {
    assertEquals(MAX_ROWS, validatedSize("rows", MAX_ROWS));
    assertRefused(ContentBlockSettingsUtils.TOO_MANY_ITEMS, items("rows", MAX_ROWS + 1));
    assertEquals(MAX_CELLS, validatedSize("cells", MAX_CELLS));
    assertRefused(ContentBlockSettingsUtils.TOO_MANY_ITEMS, items("cells", MAX_CELLS + 1));
  }

  @Test
  void testTextsAreBoundedToTheirLength() {
    assertAccepted("columns", "name", MAX_COLUMN_NAME_LENGTH);
    assertAccepted("rows", "label", MAX_ROW_LABEL_LENGTH);
    assertAccepted("cells", "text", MAX_CELL_TEXT_LENGTH);
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG, itemWith("columns", "name", MAX_COLUMN_NAME_LENGTH + 1));
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG, itemWith("rows", "label", MAX_ROW_LABEL_LENGTH + 1));
    assertRefused(ContentBlockSettingsUtils.TEXT_TOO_LONG, itemWith("cells", "text", MAX_CELL_TEXT_LENGTH + 1));
  }

  @Test
  void testCellNamesARowAndAColumnOfTheTable() {
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("columns", new ArrayList<>(List.of(column("column-1"))));
    settings.put("rows", new ArrayList<>(List.of(row("row-1", "row"))));

    settings.put("cells", new ArrayList<>(List.of(cell("cell-1", "row-2", "column-1", "check"))));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_REFERENCE, settings);

    settings.put("cells", new ArrayList<>(List.of(cell("cell-1", "row-1", "column-2", "check"))));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_REFERENCE, settings);

    // A column's id is not a row's
    settings.put("cells", new ArrayList<>(List.of(cell("cell-1", "column-1", "column-1", "check"))));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_REFERENCE, settings);
    settings.put("cells", new ArrayList<>(List.of(cell("cell-1", "row-1", "row-1", "check"))));
    assertRefused(ContentBlockSettingsUtils.UNKNOWN_REFERENCE, settings);

    settings.put("cells", new ArrayList<>(List.of(cell("cell-1", "row-1", "column-1", "check"))));
    assertEquals(settings, ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
  }

  private Map<String, Object> column(String id) {
    Map<String, Object> column = new LinkedHashMap<>();
    column.put(ITEM_ID, id);
    column.put("name", Map.of("en", "Intranet", "fr", "Intranet"));
    column.put("color", "#F57C00");
    return column;
  }

  private Map<String, Object> row(String id, String kind) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put(ITEM_ID, id);
    row.put("kind", kind);
    row.put("label", Map.of("en", "Guest users", "fr", "Invités"));
    return row;
  }

  private Map<String, Object> cell(String id, String row, String column, String type) {
    Map<String, Object> cell = new LinkedHashMap<>();
    cell.put(ITEM_ID, id);
    cell.put("row", row);
    cell.put("column", column);
    cell.put("type", type);
    if ("text".equals(type)) {
      cell.put("text", Map.of("en", "Up to 50"));
    }
    return cell;
  }

  private Map<String, Object> items(String list, int count) {
    return Map.of(list, new ArrayList<>(Collections.nCopies(count, Map.of())));
  }

  private Map<String, Object> itemWith(String list, String key, int length) {
    return Map.of(list, List.of(Map.of(key, Map.of("en", "a".repeat(length)))));
  }

  private int validatedSize(String list, int count) {
    return ((List<?>) ContentBlockSettingsUtils.validate(plugin.getSchema(), items(list, count)).get(list)).size();
  }

  private void assertAccepted(String list, String key, int length) {
    Map<String, Object> settings = ContentBlockSettingsUtils.validate(plugin.getSchema(), itemWith(list, key, length));
    assertEquals("a".repeat(length), ((Map<?, ?>) ((Map<?, ?>) ((List<?>) settings.get(list)).get(0)).get(key)).get("en"));
  }

  private void assertRefused(String messageCode, Map<String, Object> settings) {
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> ContentBlockSettingsUtils.validate(plugin.getSchema(), settings));
    assertEquals(messageCode, exception.getMessage());
  }

}
