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
import {getText} from '../../common/js/BlockTexts.js';

// The category that is always on: it is never removed, and what it covers is always loaded
export const NECESSARY = 'necessary';
export const NECESSARY_ITEMS = ['session', 'language', 'consent'];
// The categories of a consent whose categories were never saved (CookieConsentBlockTypePlugin)
export const DEFAULT_CATEGORIES = [NECESSARY, 'audience', 'videos'];
export const EMBEDS_CATEGORY = 'videos';
export const POSITIONS = ['bar', 'box'];
export const DURATIONS = ['3', '6', '12'];
export const DEFAULT_DURATION = '6';
export const MAX_CATEGORIES = 20;
export const MAX_LENGTHS = {
  title: 100,
  message: 500,
  policyLabel: 100,
  name: 100,
  description: 300,
};
// The extensions that list what a category can cover, and what the name of their modules holds
export const EXTENSION_APP = 'cookie-consent';
export const EXTENSION_TYPE = 'items';
export const EXTENSION_MODULE = 'CookieConsentExtension';

const TEXTS = ['title', 'message', 'policyLabel'];

/**
 * @param {string} name title, message or policyLabel
 * @returns {string} the key of the text shown while none is stored
 */
export function getDefaultTextKey(name) {
  return `contentBlock.cookieConsent.${name}.default`;
}

/**
 * @param {string} id the id of a category
 * @param {string} name name or description
 * @returns {string} the key of the text shown while none is stored, null for a category an editor added
 */
export function getDefaultCategoryTextKey(id, name) {
  return DEFAULT_CATEGORIES.includes(id) ? `contentBlock.cookieConsent.category.${id}.${name}` : null;
}

/**
 * @param {object} settings the settings a visitor reads, each text in one language
 * @param {Function} translate returns the text of a key
 * @returns {Array} the categories to show: {id, necessary, name, description}
 */
export function getDisplayedCategories(settings, translate) {
  const categories = settings?.categories || DEFAULT_CATEGORIES.map(id => ({id}));
  const displayed = categories.map(category => {
    const getDefault = name => {
      const key = getDefaultCategoryTextKey(category.id, name);
      return key ? translate(key) : '';
    };
    return {
      id: category.id,
      necessary: category.id === NECESSARY,
      name: category.name || getDefault('name') || translate('contentBlock.cookieConsent.category.unnamed'),
      description: category.description || getDefault('description'),
    };
  });
  return displayed;
}

/**
 * @param {string} url the policy's address as stored
 * @param {object} portal the page's portal variables
 * @returns {string} the address to link to: a path that isn't the portal's own is a page of the site
 */
export function getPolicyUrl(url, portal) {
  const context = portal?.context || '/portal';
  if (!url?.startsWith('/') || url.startsWith(`${context}/`) || portal?.siteKeyType !== 'portal' || !portal?.siteKeyName) {
    return url || null;
  }
  return `${context}/${portal.siteKeyName}${url}`;
}

/**
 * @param {object} settings the settings as stored, with every language of each text
 * @param {string} defaultLanguage the platform's default language
 * @param {Function} translate returns the text of a key
 * @param {Array} embeddedItems the ids of the embedded contents that addons declare
 * @returns {object} the settings the drawer edits, each value set
 */
export function toEditedSettings(settings, defaultLanguage, translate, embeddedItems) {
  const edited = {
    policyUrl: settings?.policyUrl || '',
    position: POSITIONS.includes(settings?.position) ? settings.position : POSITIONS[0],
    duration: DURATIONS.includes(settings?.duration) ? settings.duration : DEFAULT_DURATION,
  };
  TEXTS.forEach(name => edited[name] = toEditedText(settings?.[name], defaultLanguage, translate(getDefaultTextKey(name))));
  const categories = settings?.categories
    || DEFAULT_CATEGORIES.map(id => ({id, items: id === EMBEDS_CATEGORY ? embeddedItems.map(item => ({id: item})) : []}));
  edited.categories = categories.map(category => toEditedCategory(category, defaultLanguage, translate));
  return edited;
}

/**
 * @param {object} category a category as stored, null for a new one
 * @param {string} defaultLanguage the platform's default language
 * @param {Function} translate returns the text of a key
 * @returns {object} the category a drawer edits, its items by their ids
 */
export function toEditedCategory(category, defaultLanguage, translate) {
  const getDefault = name => {
    const key = getDefaultCategoryTextKey(category?.id, name);
    return key ? translate(key) : '';
  };
  return {
    id: category?.id || null,
    name: toEditedText(category?.name, defaultLanguage, getDefault('name')),
    description: toEditedText(category?.description, defaultLanguage, getDefault('description')),
    items: (category?.items || []).map(item => item.id),
  };
}

/**
 * @param {object} settings the settings the drawer edits
 * @param {string} defaultLanguage the platform's default language
 * @param {Function} translate returns the text of a key
 * @returns {object} the settings to store
 */
export function toStoredSettings(settings, defaultLanguage, translate) {
  const stored = {
    policyUrl: settings.policyUrl?.trim() || null,
    position: settings.position,
    duration: settings.duration,
    categories: settings.categories.map(category => {
      const toText = name => {
        const key = getDefaultCategoryTextKey(category.id, name);
        return toStoredText(category[name], defaultLanguage, key && translate(key));
      };
      const storedCategory = {
        name: toText('name'),
        description: toText('description'),
        items: category.id === NECESSARY ? [] : category.items.map(id => ({id})),
      };
      if (category.id) {
        storedCategory.id = category.id;
      }
      return storedCategory;
    }),
  };
  TEXTS.forEach(name => stored[name] = toStoredText(settings[name], defaultLanguage, translate(getDefaultTextKey(name))));
  return stored;
}

/**
 * @param {object} category a category the drawer edits
 * @param {string} language the user's language
 * @param {string} defaultLanguage the platform's default language
 * @returns {string} its name
 */
export function getCategoryName(category, language, defaultLanguage) {
  return getText(category?.name, language, defaultLanguage);
}

function toEditedText(texts, defaultLanguage, defaultText) {
  const text = {...(texts || {})};
  if (!text[defaultLanguage]) {
    text[defaultLanguage] = Object.values(text).find(Boolean) || defaultText || '';
  }
  return text;
}

// A default text left as it is isn't stored: each visitor then reads it in their own language
function toStoredText(texts, defaultLanguage, defaultText) {
  const entries = Object.entries(texts || {})
    .map(([language, text]) => [language, text?.trim?.() || ''])
    .filter(entry => entry[1]);
  if (!entries.length || (entries.length === 1 && entries[0][0] === defaultLanguage && entries[0][1] === defaultText)) {
    return null;
  }
  return Object.fromEntries(entries);
}
