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

export const MAX_GROUPS = 20;
export const MAX_ITEMS = 100;
export const MAX_GROUP_NAME_LENGTH = 150;
export const MAX_HEADING_LENGTH = 300;
export const MAX_ANSWER_LENGTH = 20000;
// An anchor holds the characters of a page section's anchor (letters, digits and dashes), at most 64 here
export const ANCHOR_PATTERN = /^[A-Za-z0-9-]{1,64}$/;
export const MAX_ANCHOR_LENGTH = 64;
// What the accordion is painted over: the site's base background, then the application's own background
export const BACKDROP = ['var(--allPagesBaseBackground, #ffffff)', 'var(--appBackgroundColor, var(--allPagesAppBackgroundColor, #ffffff))'];

// The settings a new Accordion shows until its editor changes them
export const DEFAULTS = {
  firstItemOpen: false,
  oneOpenAtATime: true,
};

const TEXTS = ['heading', 'answer'];

/**
 * @param {object} settings the stored settings, with every language of each text
 * @returns {object} the settings the drawer edits: the defaults where none is stored
 */
export function toEditedSettings(settings) {
  const edited = {...DEFAULTS, ...JSON.parse(JSON.stringify(settings || {}))};
  edited.openItemColor = edited.openItemColor || null;
  edited.groups = (edited.groups || []).map(toEditedGroup);
  edited.items = (edited.items || []).map(toEditedItem);
  return edited;
}

/**
 * @param {object} group a stored group, or nothing for a new one
 * @returns {object} the group the group drawer edits; a new one gets its id, which its items name
 */
export function toEditedGroup(group) {
  const edited = JSON.parse(JSON.stringify(group || {}));
  edited.id = edited.id || newId();
  edited.name = edited.name || {};
  return edited;
}

/**
 * @param {object} item a stored item, or nothing for a new one
 * @returns {object} the item the item drawer edits
 */
export function toEditedItem(item) {
  const edited = JSON.parse(JSON.stringify(item || {}));
  TEXTS.forEach(text => edited[text] = edited[text] || {});
  // The group choice with no group has an empty value
  edited.group = edited.group || '';
  edited.anchor = edited.anchor || '';
  return edited;
}

/**
 * @param {object} settings the edited settings
 * @returns {object} the settings to store: no empty text, color, group or anchor
 */
export function toStoredSettings(settings) {
  const groupIds = (settings.groups || []).map(group => group.id);
  return {
    firstItemOpen: !!settings.firstItemOpen,
    oneOpenAtATime: !!settings.oneOpenAtATime,
    openItemColor: settings.openItemColor || null,
    groups: (settings.groups || []).map(group => ({
      id: group.id,
      name: toStoredText(group.name),
    })),
    items: (settings.items || []).map(item => {
      const stored = {};
      if (item.id) {
        stored.id = item.id;
      }
      stored.group = groupIds.includes(item.group) ? item.group : null;
      TEXTS.forEach(text => stored[text] = toStoredText(item[text]));
      stored.anchor = item.anchor?.trim() || null;
      return stored;
    }),
  };
}

function toStoredText(texts) {
  const values = Object.fromEntries(Object.entries(texts || {}).filter(([, value]) => value?.trim()));
  return Object.keys(values).length ? values : null;
}

/**
 * @param {object} settings the settings as read, each text in one language
 * @returns {Array} the items a visitor sees: an item with no heading would be a button with no name
 */
export function getVisibleItems(settings) {
  return (settings?.items || []).filter(item => item.heading?.trim?.());
}

/**
 * @param {Array} items the items
 * @param {Array} groups the groups, in their order
 * @returns {Array} the items in the order the application shows them: those with no group first, then the ones of
 *          each group, each keeping its order
 */
export function sortItems(items, groups) {
  const groupIds = (groups || []).map(group => group.id);
  return [
    ...(items || []).filter(item => !groupIds.includes(item.group)),
    ...groupIds.flatMap(groupId => (items || []).filter(item => item.group === groupId)),
  ];
}

/**
 * @param {string} text a heading
 * @param {Array} usedAnchors the anchors other items of the accordion have
 * @returns {string} an anchor made of the heading's letters and digits, unique among the used ones; empty when the
 *          heading has none
 */
export function toAnchor(text, usedAnchors) {
  const base = trimDashes(trimDashes((text || '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-'))
    .substring(0, MAX_ANCHOR_LENGTH));
  if (!base) {
    return '';
  }
  const used = new Set(usedAnchors || []);
  let anchor = base;
  let index = 2;
  while (used.has(anchor)) {
    const suffix = `-${index}`;
    anchor = `${trimDashes(base.substring(0, MAX_ANCHOR_LENGTH - suffix.length))}${suffix}`;
    index++;
  }
  return anchor;
}

// A slug holds no two dashes in a row: one at each end at most
function trimDashes(value) {
  const start = value.startsWith('-') ? 1 : 0;
  const end = value.endsWith('-') && value.length > start ? value.length - 1 : value.length;
  return value.substring(start, end);
}

/**
 * @param {object} texts a text per language
 * @param {string} language the language to read first
 * @param {string} defaultLanguage the language to read next
 * @returns {string} the text, else the first one stored
 */
export function getText(texts, language, defaultLanguage) {
  return texts?.[language] || texts?.[defaultLanguage] || Object.values(texts || {}).find(value => value) || '';
}

/**
 * @param {Element} element an element of the application, the page's root when none
 * @returns {string} the color behind the accordion's texts, as a hex color
 */
export function getBackgroundColor(element) {
  return resolveColor(BACKDROP, element) || LIGHT_TEXT_COLOR;
}

/**
 * @param {object} settings the settings
 * @returns {string} the color of an open item's heading: the open item color, else the site's primary one
 */
export function getOpenItemColor(settings) {
  return settings?.openItemColor || getPrimaryColor() || DARK_TEXT_COLOR;
}

function newId() {
  // randomUUID needs a secure context: elsewhere, the same random source, as hexadecimal digits
  return window.crypto.randomUUID?.()
    || Array.from(window.crypto.getRandomValues(new Uint8Array(16)), byte => byte.toString(16).padStart(2, '0')).join('');
}
