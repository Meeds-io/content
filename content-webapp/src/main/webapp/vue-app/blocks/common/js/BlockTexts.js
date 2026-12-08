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
// The texts and the anchors every block application handles alike

// An anchor holds the characters of a page section's anchor (letters, digits and dashes), at most 64 here
export const ANCHOR_PATTERN = /^[A-Za-z0-9-]{1,64}$/;
export const MAX_ANCHOR_LENGTH = 64;
// The link targets the block store accepts (ContentBlockSettingsUtils#toAllowedUrl)
export const ALLOWED_LINK = /^(https?:\/\/|mailto:|tel:|#|\/(?![/\\]))/i;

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
 * @param {string} text a heading or a name
 * @param {Array} usedAnchors the anchors the other items of the block have
 * @returns {string} an anchor made of the text's letters and digits, unique among the used ones; empty when the
 *          text has none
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
 * @returns {object} the texts to store: no empty one, nothing when none is left
 */
export function toStoredText(texts) {
  const values = Object.fromEntries(Object.entries(texts || {}).filter(([, value]) => value?.trim()));
  return Object.keys(values).length ? values : null;
}

/**
 * @param {string} name the block name
 * @param {string} fileId the file id of an image of the block
 * @returns {string} the address the image is read from
 */
export function getImageUrl(name, fileId) {
  return `${eXo.env.portal.context}/${eXo.env.portal.rest}/v1/social/attachments/contentBlock/${encodeURIComponent(name)}/${fileId}`;
}

/**
 * @returns {string} a new item id, which a block keeps
 */
export function newId() {
  // randomUUID needs a secure context: elsewhere, the same random source, as hexadecimal digits
  return window.crypto.randomUUID?.()
    || Array.from(window.crypto.getRandomValues(new Uint8Array(16)), byte => byte.toString(16).padStart(2, '0')).join('');
}
