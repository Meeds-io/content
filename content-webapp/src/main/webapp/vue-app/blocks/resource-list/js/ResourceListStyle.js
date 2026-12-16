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
import {FALLBACK_PRIMARY_COLOR} from '../../common/js/BlockColors.js';
import {getText, newId, toStoredText} from '../../common/js/BlockTexts.js';

export {getText} from '../../common/js/BlockTexts.js';
export {IMAGE_MAX_WIDTH, MAX_ALT_TEXT_LENGTH, getImageUrl, isOverUploadLimit} from '../../common/js/BlockImages.js';

// The bounds and the choices of ResourceListBlockTypePlugin
export const MAX_CATEGORIES = 20;
export const MAX_RESOURCES = 100;
export const MAX_CATEGORY_LENGTH = 100;
export const MAX_TITLE_LENGTH = 150;
export const MAX_SUMMARY_LENGTH = 300;
export const MAX_LOAD_MORE_LABEL_LENGTH = 50;
export const CARDS_PER_ROW = [2, 3, 4];
export const FILTER_STYLES = ['tabs', 'pills'];
export const PAGINATIONS = ['pages', 'loadMore'];
export const RESOURCES_PER_PAGE = [3, 4, 6, 8, 9, 12, 16, 24];
// The filter that shows the resources of every category
export const ALL = '';

// The settings a new Resource List shows until its editor changes them
export const DEFAULTS = {
  cardsPerRow: 3,
  showSearch: true,
  showFilters: true,
  filterStyle: 'tabs',
  showImage: true,
  showCategory: true,
  showSummary: true,
  resourcesPerPage: 6,
  pagination: 'pages',
};

const TEXTS = ['title', 'summary'];

/**
 * @param {object} settings the stored settings, with every language of each text
 * @returns {object} the settings the drawer edits: the defaults where none is stored
 */
export function toEditedSettings(settings) {
  const edited = {...DEFAULTS, ...JSON.parse(JSON.stringify(settings || {}))};
  Object.keys(DEFAULTS).forEach(key => edited[key] = edited[key] ?? DEFAULTS[key]);
  edited.loadMoreLabel = edited.loadMoreLabel || {};
  edited.categories = (edited.categories || []).map(toEditedCategory);
  edited.resources = (edited.resources || []).map(toEditedResource);
  return edited;
}

/**
 * @param {object} category a stored category, or nothing for a new one
 * @returns {object} the category a drawer edits; a new one gets its id, which its resources name
 */
export function toEditedCategory(category) {
  const edited = JSON.parse(JSON.stringify(category || {}));
  edited.id = edited.id || newId();
  edited.name = edited.name || {};
  return edited;
}

/**
 * @param {object} resource a stored resource, or nothing for a new one
 * @returns {object} the resource the resource drawer edits
 */
export function toEditedResource(resource) {
  const edited = JSON.parse(JSON.stringify(resource || {}));
  edited.id = edited.id || newId();
  TEXTS.forEach(text => edited[text] = edited[text] || {});
  edited.image = edited.image || null;
  edited.imageIcon = edited.image ? null : (edited.imageIcon || null);
  // The category choice with no category has an empty value
  edited.category = edited.category || '';
  edited.url = edited.url || null;
  edited.sameTab = !!edited.sameTab;
  return edited;
}

/**
 * @param {object} settings the edited settings
 * @returns {object} the settings to store: no empty text or link, and no category without a name or a resource
 */
export function toStoredSettings(settings) {
  const usedIds = (settings.resources || []).map(resource => resource.category);
  const categories = (settings.categories || [])
    .map(category => ({id: category.id, name: toStoredText(category.name)}))
    .filter(category => category.name && usedIds.includes(category.id));
  const categoryIds = categories.map(category => category.id);
  return {
    cardsPerRow: settings.cardsPerRow,
    showSearch: !!settings.showSearch,
    showFilters: !!settings.showFilters,
    filterStyle: settings.filterStyle,
    showImage: !!settings.showImage,
    showCategory: !!settings.showCategory,
    showSummary: !!settings.showSummary,
    resourcesPerPage: settings.resourcesPerPage,
    pagination: settings.pagination,
    loadMoreLabel: toStoredText(settings.loadMoreLabel),
    categories,
    resources: (settings.resources || []).map(resource => toStoredResource(resource, categoryIds)),
  };
}

function toStoredResource(resource, categoryIds) {
  const stored = {id: resource.id, image: null};
  if (resource.image?.fileId || resource.image?.uploadId) {
    stored.image = resource.image.uploadId ? {uploadId: resource.image.uploadId} : {fileId: resource.image.fileId};
    if (resource.image.altText?.trim()) {
      stored.image.altText = resource.image.altText.trim();
    }
  }
  // A resource's image is an uploaded image or an icon of the library, the uploaded one first
  stored.imageIcon = stored.image ? null : (resource.imageIcon || null);
  stored.category = categoryIds.includes(resource.category) ? resource.category : null;
  TEXTS.forEach(text => stored[text] = toStoredText(resource[text]));
  stored.url = resource.url?.trim() || null;
  stored.sameTab = !!resource.sameTab;
  return stored;
}

/**
 * @param {object} settings the settings as read, each text in one language
 * @param {string} key a setting a switch of the drawer sets
 * @returns {boolean} its value, the drawer's default when none is stored
 */
export function isShown(settings, key) {
  return settings?.[key] ?? DEFAULTS[key];
}

/**
 * @param {object} settings the settings as read, each text in one language
 * @returns {Array} the resources a visitor sees: a resource with no title would be a link with no name
 */
export function getVisibleResources(settings) {
  return (settings?.resources || []).filter(resource => resource.title?.trim?.());
}

/**
 * @param {object} settings the settings as read, each text in one language
 * @returns {Array} the categories set on the resources a visitor sees, in the order of the categories
 */
export function getUsedCategories(settings) {
  const usedIds = getVisibleResources(settings).map(resource => resource.category);
  return (settings?.categories || []).filter(category => category.name?.trim?.() && usedIds.includes(category.id));
}

/**
 * @param {object} settings the settings as read, each text in one language
 * @param {string} categoryId the id of a category
 * @returns {string} its name, or nothing
 */
export function getCategoryName(settings, categoryId) {
  return (categoryId && (settings?.categories || []).find(category => category.id === categoryId)?.name?.trim?.()) || '';
}

// A search ignores the case and the accents
function normalize(text) {
  return (text || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().trim();
}

/**
 * @param {Array} resources the resources a visitor sees
 * @param {string} categoryId the category of the picked filter, ALL for every one
 * @param {string} search the searched text
 * @returns {Array} the resources of the category whose title or summary holds every searched word, in their order
 */
export function filterResources(resources, categoryId, search) {
  const words = normalize(search).split(/\s+/).filter(word => word);
  return (resources || []).filter(resource => {
    if (categoryId && resource.category !== categoryId) {
      return false;
    }
    const text = normalize(`${resource.title || ''} ${resource.summary || ''}`);
    return words.every(word => text.includes(word));
  });
}

/**
 * @param {object} settings the settings as read
 * @returns {number} the resources a page holds
 */
export function getResourcesPerPage(settings) {
  return settings?.resourcesPerPage > 0 ? settings.resourcesPerPage : DEFAULTS.resourcesPerPage;
}

/**
 * @param {object} settings the settings as read
 * @param {boolean} narrow whether the screen is a narrow one
 * @returns {object} the style of the grid of cards
 */
export function getGridStyle(settings, narrow) {
  const perRow = CARDS_PER_ROW.includes(settings?.cardsPerRow) ? settings.cardsPerRow : DEFAULTS.cardsPerRow;
  return {
    'display': 'grid',
    // A narrow screen shows one card per row, whatever the setting
    'grid-template-columns': `repeat(${narrow ? 1 : perRow}, minmax(0, 1fr))`,
    'gap': narrow ? '16px' : '24px',
    // Cards in a row have one height
    'align-items': 'stretch',
  };
}

/**
 * @param {object} resource a resource as read
 * @returns {string} the target of its link
 */
export function getTarget(resource) {
  return resource?.sameTab || resource?.url?.startsWith?.('#') ? '_self' : '_blank';
}

/**
 * @param {object} texts a text of an edited item, by language
 * @param {string} language the language of the page
 * @param {string} defaultLanguage the default language of the platform
 * @returns {string} the text an editor reads
 */
export function getEditedText(texts, language, defaultLanguage) {
  return getText(texts, language, defaultLanguage) || Object.values(texts || {}).find(value => value?.trim?.()) || '';
}

// The colors of the application's own marks: the site's primary color, its borders and its card surface
export const PRIMARY_COLOR = `var(--allPagesPrimaryColor, ${FALLBACK_PRIMARY_COLOR})`;
export const BORDER_COLOR = 'var(--allPagesBorderColor, #F0F0F0)';
// The font style of the layout's subtitle text style, for a text that takes the size of that style without its color
export const SUBTITLE_FONT_STYLE = 'var(--appTextSubtitleFontStyle, var(--allPagesBaseTextSubtitleFontStyle, normal))';
export const CARD_BACKGROUND = 'var(--tintedSurfaceBackgroundColor, var(--allPagesBaseBackground, #FFFFFF))';
export const TEXT_COLOR = 'var(--appTextColor, var(--allPagesBaseTextColor, #20282C))';
