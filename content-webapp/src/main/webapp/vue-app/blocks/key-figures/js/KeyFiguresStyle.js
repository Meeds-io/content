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
import {newId, toStoredText} from '../../common/js/BlockTexts.js';

export {getText} from '../../common/js/BlockTexts.js';
export {getImageUrl, isOverUploadLimit} from '../../common/js/BlockImages.js';

// The bounds of KeyFiguresBlockTypePlugin
export const MAX_FIGURES = 12;
export const MAX_UNIT_LENGTH = 20;
export const MAX_LABEL_LENGTH = 100;
export const FIGURES_PER_ROW = [2, 3, 4];
export const ICONS = ['none', 'icon'];
// A number holds digits only, so that it can count up
export const NUMBER_PATTERN = /^\d{1,9}$/;
// Digits only, more than a figure keeps
export const TOO_LONG_NUMBER_PATTERN = /^\d{10,}$/;
// The widest an uploaded icon is stored: four times the width it shows at most, for a high-density screen
export const ICON_IMAGE_MAX_WIDTH = 256;
// What the figures are painted over: the site's base background, then the application's own background
export const BACKDROP = ['var(--allPagesBaseBackground, #ffffff)', 'var(--appBackgroundColor, var(--allPagesAppBackgroundColor, #ffffff))'];

// The sizes of a figure, in pixels: on a wide screen, on a narrow one, and in the preview of its drawer
export const FIGURE_SIZES = {
  wide: {number: 44, unit: 22, icon: 24, gap: 8},
  narrow: {number: 34, unit: 18, icon: 20, gap: 8},
  preview: {number: 36, unit: 18, icon: 20, gap: 6},
};

// The settings a new Key Figures shows until its editor changes them
export const DEFAULTS = {
  figuresPerRow: 4,
  countUp: true,
};

const TEXTS = ['unit', 'label'];

/**
 * @param {object} settings the settings of a block, as its editor reads them
 * @returns {object} a copy to edit, with the defaults of what is not set
 */
export function toEditedSettings(settings) {
  const edited = {...DEFAULTS, ...JSON.parse(JSON.stringify(settings || {}))};
  Object.keys(DEFAULTS).forEach(key => edited[key] = edited[key] ?? DEFAULTS[key]);
  edited.numberColor = edited.numberColor || null;
  edited.figures = (edited.figures || []).map(toEditedFigure);
  return edited;
}

/**
 * @param {object} figure a figure of a block or an edited one, nothing for a new one
 * @returns {object} a copy to edit: its number as the text its field holds
 */
export function toEditedFigure(figure) {
  const edited = JSON.parse(JSON.stringify(figure || {}));
  edited.id = edited.id || newId();
  edited.number = edited.number === 0 || edited.number ? String(edited.number) : '';
  TEXTS.forEach(text => edited[text] = edited[text] || {});
  edited.icon = edited.icon || 'none';
  edited.iconName = edited.iconName || null;
  edited.iconImage = edited.iconImage || null;
  return edited;
}

/**
 * @param {object} settings the edited settings
 * @returns {object} the settings to store
 */
export function toStoredSettings(settings) {
  return {
    figuresPerRow: settings.figuresPerRow,
    numberColor: settings.numberColor || null,
    countUp: !!settings.countUp,
    figures: (settings.figures || []).map(toStoredFigure),
  };
}

function toStoredFigure(figure) {
  // A figure that has no number yet keeps none: it stays hidden
  const stored = {id: figure.id, number: figure.number === '' ? null : Number(figure.number)};
  TEXTS.forEach(text => stored[text] = toStoredText(figure[text]));
  stored.icon = figure.icon;
  // A figure keeps its icon only while it shows one: an uploaded icon the editor turned off is deleted with the save
  const shown = figure.icon === 'icon';
  stored.iconName = shown && !hasIconImage(figure) && figure.iconName || null;
  if (shown && hasIconImage(figure)) {
    stored.iconImage = figure.iconImage.uploadId ? {uploadId: figure.iconImage.uploadId} : {fileId: figure.iconImage.fileId};
  } else {
    stored.iconImage = null;
  }
  return stored;
}

function hasIconImage(figure) {
  return !!(figure.iconImage?.fileId || figure.iconImage?.uploadId);
}

/**
 * @param {object} settings the settings of a block
 * @returns {Array} its figures that have a number
 */
export function getVisibleFigures(settings) {
  return (settings?.figures || []).filter(figure => Number.isInteger(figure.number));
}

/**
 * @param {object} settings the settings of a block
 * @returns {string} the color of its numbers, their units and their icons: its own, else the site's primary color
 */
export function getNumberColor(settings) {
  return settings?.numberColor || getPrimaryColor() || DARK_TEXT_COLOR;
}

/**
 * @param {Element} element an element of the application, the page's root when none
 * @returns {string} the color the figures are painted over, as a hex color
 */
export function getBackgroundColor(element) {
  return resolveColor(BACKDROP, element) || LIGHT_TEXT_COLOR;
}

/**
 * @param {number} figuresPerRow the figures a row holds on a wide screen
 * @param {boolean} mobile whether the screen is a narrow one
 * @returns {object} the style of the grid of figures: two per row on a narrow screen
 */
export function getGridStyle(figuresPerRow, mobile) {
  const columns = mobile ? 2 : (FIGURES_PER_ROW.includes(figuresPerRow) ? figuresPerRow : DEFAULTS.figuresPerRow);
  return {
    'display': 'grid',
    'grid-template-columns': `repeat(${columns}, minmax(0, 1fr))`,
    'gap': mobile ? '16px 8px' : '20px',
  };
}

/**
 * @param {number} number a number
 * @param {string} language the language of the page
 * @returns {string} the number as the language writes it, its digits grouped
 */
export function formatNumber(number, language) {
  try {
    return new Intl.NumberFormat(language?.replace?.('_', '-'), {maximumFractionDigits: 0}).format(number);
  } catch (e) {
    // A language the browser does not know
    return String(number);
  }
}
