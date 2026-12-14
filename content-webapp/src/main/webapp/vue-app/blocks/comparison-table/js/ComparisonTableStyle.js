/*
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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
import {DARK_TEXT_COLOR, LIGHT_TEXT_COLOR, getPrimaryColor, resolveColor} from '../../common/js/BlockColors.js';
import {getText, newId, toStoredText} from '../../common/js/BlockTexts.js';

export {getText} from '../../common/js/BlockTexts.js';

// The bounds of ComparisonTableBlockTypePlugin
export const MAX_COLUMNS = 4;
export const MAX_ROWS = 100;
export const MAX_COLUMN_NAME_LENGTH = 100;
export const MAX_ROW_LABEL_LENGTH = 200;
export const MAX_CELL_TEXT_LENGTH = 50;
export const GROUP = 'group';
export const ROW = 'row';
export const CELL_TYPES = ['check', 'cross', 'text'];
// The colors of a check and of a cross until the table sets its own: the platform's success and error colors,
// which the site's branding does not set
export const DEFAULT_CHECK_COLOR = '#2EB58C';
export const DEFAULT_CROSS_COLOR = '#BC4343';
// What the table is painted over: the site's base background, then the application's own background
export const BACKDROP = ['var(--allPagesBaseBackground, #ffffff)', 'var(--appBackgroundColor, var(--allPagesAppBackgroundColor, #ffffff))'];

// The settings a new Comparison Table shows until its editor changes them
export const DEFAULTS = {
  stickyHeader: true,
};

/**
 * @param {object} settings the stored settings, with every language of each text
 * @returns {object} the settings the drawer edits: each feature holds its values, by column id
 */
export function toEditedSettings(settings) {
  const stored = JSON.parse(JSON.stringify(settings || {}));
  const edited = {
    stickyHeader: stored.stickyHeader ?? DEFAULTS.stickyHeader,
    checkColor: stored.checkColor || null,
    crossColor: stored.crossColor || null,
    columns: (stored.columns || []).map(toEditedColumn),
  };
  edited.rows = (stored.rows || []).map(row => {
    const values = {};
    (stored.cells || []).filter(cell => cell.row === row.id && cell.column && !values[cell.column])
      .forEach(cell => values[cell.column] = {type: cell.type, text: cell.text});
    return toEditedRow({...row, values}, edited.columns);
  });
  return edited;
}

/**
 * @param {object} column a column, nothing for a new one
 * @returns {object} a copy to edit; a new one gets its id, which the values name
 */
export function toEditedColumn(column) {
  const edited = JSON.parse(JSON.stringify(column || {}));
  edited.id = edited.id || newId();
  edited.name = edited.name || {};
  edited.color = edited.color || null;
  return edited;
}

/**
 * @param {object} row a group title or a feature, nothing for a new feature
 * @param {Array} columns the columns of the table
 * @param {string} kind the kind of a new row
 * @returns {object} a copy to edit; a feature holds one value per column, a check where it has none
 */
export function toEditedRow(row, columns, kind) {
  const edited = JSON.parse(JSON.stringify(row || {}));
  edited.id = edited.id || newId();
  edited.kind = edited.kind === GROUP || (!row && kind === GROUP) ? GROUP : ROW;
  edited.label = edited.label || {};
  if (edited.kind === GROUP) {
    delete edited.values;
    return edited;
  }
  const values = edited.values || {};
  edited.values = {};
  (columns || []).forEach(column => {
    const value = values[column.id];
    edited.values[column.id] = {
      // A feature added before its column has no value there: it shows empty until it is set
      type: CELL_TYPES.includes(value?.type) ? value.type : (row ? null : CELL_TYPES[0]),
      text: value?.text || {},
    };
  });
  return edited;
}

/**
 * @param {object} settings the edited settings
 * @returns {object} the settings to store: a cell per value that is set, of the columns the table has
 */
export function toStoredSettings(settings) {
  const columns = settings.columns || [];
  const rows = settings.rows || [];
  return {
    columns: columns.map(column => ({
      id: column.id,
      name: toStoredText(column.name),
      color: column.color || null,
    })),
    rows: rows.map(row => ({
      id: row.id,
      kind: row.kind,
      label: toStoredText(row.label),
    })),
    cells: rows.filter(row => row.kind === ROW).flatMap(row => columns
      .filter(column => CELL_TYPES.includes(row.values?.[column.id]?.type))
      .map(column => {
        const value = row.values[column.id];
        return {
          row: row.id,
          column: column.id,
          type: value.type,
          text: value.type === 'text' ? toStoredText(value.text) : null,
        };
      })),
    checkColor: settings.checkColor || null,
    crossColor: settings.crossColor || null,
    stickyHeader: !!settings.stickyHeader,
  };
}

/**
 * @param {Array} rows the group titles and the features, in their order
 * @returns {Array} the group titles
 */
export function getGroups(rows) {
  return (rows || []).filter(row => row.kind === GROUP);
}

/**
 * @param {Array} rows the group titles and the features, in their order
 * @param {string} rowId the id of a feature
 * @returns {string} the id of the group title above it, empty when it has none or is not in the list
 */
export function getGroupId(rows, rowId) {
  let groupId = '';
  for (const row of rows || []) {
    if (row.id === rowId) {
      return groupId;
    } else if (row.kind === GROUP) {
      groupId = row.id;
    }
  }
  return '';
}

/**
 * @param {Array} rows the group titles and the features, in their order
 * @param {object} row a feature, edited or new
 * @param {string} groupId the id of the group it belongs to, empty for none
 * @returns {Array} the rows with the feature: at its place when it is already in that group, else last of the group
 */
export function placeRow(rows, row, groupId) {
  const placed = (rows || []).slice();
  const index = placed.findIndex(current => current.id === row.id);
  if (index >= 0 && getGroupId(placed, row.id) === (groupId || '')) {
    placed.splice(index, 1, row);
    return placed;
  }
  if (index >= 0) {
    placed.splice(index, 1);
  }
  const groupIndex = groupId ? placed.findIndex(current => current.id === groupId) : -1;
  // The end of a group is the next group title; the features with no group come before the first one
  let end = placed.findIndex((current, currentIndex) => currentIndex > groupIndex && current.kind === GROUP);
  if (end < 0) {
    end = placed.length;
  }
  placed.splice(end, 0, row);
  return placed;
}

/**
 * @param {object} settings the settings as read, each text in one language
 * @returns {Array} the columns a visitor sees: the first four that have a name
 */
export function getVisibleColumns(settings) {
  return (settings?.columns || []).filter(column => column.name?.trim?.()).slice(0, MAX_COLUMNS);
}

/**
 * @param {object} settings the settings as read, each text in one language
 * @returns {Array} the group titles and the features a visitor sees, in their order: each with a label, a group
 *          title with at least one feature below it, a feature with its value per column id
 */
export function getVisibleRows(settings) {
  const cells = settings?.cells || [];
  const rows = (settings?.rows || []).filter(row => row.label?.trim?.());
  return rows
    .filter((row, index) => row.kind !== GROUP || rows[index + 1]?.kind === ROW)
    .map(row => {
      if (row.kind === GROUP) {
        return {id: row.id, kind: GROUP, label: row.label};
      }
      const values = {};
      cells.filter(cell => cell.row === row.id && CELL_TYPES.includes(cell.type) && !values[cell.column])
        .forEach(cell => values[cell.column] = {type: cell.type, text: cell.text?.trim?.() || ''});
      return {id: row.id, kind: ROW, label: row.label, values};
    });
}

/**
 * @param {object} settings the settings as read
 * @returns {boolean} whether the table has something to show: a column and a feature
 */
export function hasContent(settings) {
  return getVisibleColumns(settings).length > 0 && getVisibleRows(settings).some(row => row.kind === ROW);
}

/**
 * @param {object} texts the name of a column or the label of a row, per language
 * @param {string} language the language to read first
 * @param {string} defaultLanguage the language to read next
 * @returns {string} the text an editor reads in the lists
 */
export function getLabel(texts, language, defaultLanguage) {
  return getText(texts, language, defaultLanguage);
}

/**
 * @param {object} settings the settings of a block
 * @returns {string} the color of its checks
 */
export function getCheckColor(settings) {
  return settings?.checkColor || DEFAULT_CHECK_COLOR;
}

/**
 * @param {object} settings the settings of a block
 * @returns {string} the color of its crosses
 */
export function getCrossColor(settings) {
  return settings?.crossColor || DEFAULT_CROSS_COLOR;
}

/**
 * @param {object} column a column
 * @returns {string} the color of its name: its own, else the site's primary color
 */
export function getColumnColor(column) {
  return column?.color || getPrimaryColor() || DARK_TEXT_COLOR;
}

/**
 * @param {Element} element an element of the application, the page's root when none
 * @returns {string} the color the table is painted over, as a hex color
 */
export function getBackgroundColor(element) {
  return resolveColor(BACKDROP, element) || LIGHT_TEXT_COLOR;
}

// The line under the header and between two groups: the light grey of the site's branding
export const DIVIDER = '1px solid var(--allPagesGreyColorLighten1Opacity1, rgba(112, 112, 112, 0.13))';

/**
 * @param {Array} rows the group titles and the features a visitor sees
 * @param {number} index the index of one of them
 * @returns {boolean} whether a line separates it from the rows above: a group title that is not the first row
 */
export function hasDivider(rows, index) {
  return index > 0 && rows[index]?.kind === GROUP;
}

/**
 * @param {Array} rows the group titles and the features a visitor sees
 * @returns {Array} the groups, each with its title and its features: first the features above the first title,
 *          when there are some, with no title
 */
export function getSections(rows) {
  const sections = [];
  (rows || []).forEach(row => {
    if (row.kind === GROUP) {
      sections.push({id: row.id, group: row, rows: []});
    } else {
      if (!sections.length) {
        sections.push({id: 'ungrouped', group: null, rows: []});
      }
      sections[sections.length - 1].rows.push(row);
    }
  });
  return sections;
}

// The share of the table's width its features take, in percent: the columns share the rest
export const FEATURE_WIDTH = 37;

/**
 * @param {Element} element an element of the application
 * @returns {number} the pixels a bar that stays at the top covers of the area the application scrolls in: a sticky
 *          header stays below it. A bar above that area, as the top bar of a site, covers none of it.
 */
export function getStickyTop(element) {
  let scroller = element?.parentElement;
  while (scroller && !['auto', 'scroll'].includes(window.getComputedStyle(scroller).overflowY)) {
    scroller = scroller.parentElement;
  }
  const scrollerBox = scroller?.getBoundingClientRect?.();
  const top = scrollerBox?.top || 0;
  const width = scrollerBox?.width || window.innerWidth;
  return Array.from(document.querySelectorAll('header, [role="banner"], .layout-sticky-section'))
    .filter(bar => !bar.contains(element) && ['fixed', 'sticky'].includes(window.getComputedStyle(bar).position))
    .map(bar => bar.getBoundingClientRect())
    .filter(box => box.top <= top && box.bottom > top && box.width >= width / 2)
    .reduce((covered, box) => Math.max(covered, box.bottom - top), 0);
}
