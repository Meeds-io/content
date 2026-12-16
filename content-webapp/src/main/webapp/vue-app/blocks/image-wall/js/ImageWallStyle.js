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
import {hasLowContrast, parseColor} from '../../common/js/BlockColors.js';
import {getText, newId, toStoredText} from '../../common/js/BlockTexts.js';

export {getText} from '../../common/js/BlockTexts.js';
export {MAX_ALT_TEXT_LENGTH, getImageUrl, isOverUploadLimit} from '../../common/js/BlockImages.js';

// The bounds and the choices of ImageWallBlockTypePlugin
export const MAX_IMAGES = 48;
export const MAX_TITLE_LENGTH = 100;
export const DISPLAYS = ['grid', 'band'];
export const MIN_IMAGES_PER_ROW = 3;
export const MAX_IMAGES_PER_ROW = 8;
export const BOX_SIZES = ['s', 'm', 'l'];
export const IMAGE_FITS = ['contain', 'cover'];
export const TITLE_VERTICALS = ['top', 'middle', 'bottom'];
export const TITLE_HORIZONTALS = ['left', 'center', 'right'];

// A narrow screen shows three images per row, whatever the setting
export const MOBILE_IMAGES_PER_ROW = 3;
// The height of a box, in pixels: in the grid, in the scrolling band, and on a narrow screen
export const BOX_HEIGHTS = {
  grid: {s: 56, m: 72, l: 96},
  band: {s: 48, m: 60, l: 80},
  narrow: {s: 44, m: 56, l: 72},
};
// A box of the scrolling band is that many times wider than high
export const BAND_BOX_RATIO = 2.5;
// The space between two boxes, in pixels
export const GAP = 16;
export const NARROW_GAP = 10;
// The pixels the scrolling band moves in a second
export const BAND_SPEED = 40;
// The widest an image is stored: a box three per row in a full-width section, on a high-density screen
export const IMAGE_MAX_WIDTH = 1280;
// The colors of a title until its editor sets them
export const DEFAULT_TITLE_COLOR = '#000000';
export const DEFAULT_TITLE_BACKGROUND = '#FFFFFF';
// The typography of the layout's title text style. The title of an image takes it without the style's own color
// and background, which its editor chooses per image.
export const TITLE_TYPOGRAPHY = {
  'font-size': 'var(--appTextTitleFontSize, var(--allPagesBaseTextTitleFontSize, 20px))',
  'font-weight': 'var(--appTextTitleFontWeight, var(--allPagesBaseTextTitleFontWeight, bold))',
  'font-style': 'var(--appTextTitleFontStyle, var(--allPagesBaseTextTitleFontStyle, normal))',
};

// The settings a new Image Wall shows until its editor changes them
export const DEFAULTS = {
  display: 'grid',
  imagesPerRow: 6,
  boxSize: 'm',
  imageFit: 'contain',
  greyscale: true,
};

// The settings a new image shows until its editor changes them
export const IMAGE_DEFAULTS = {
  titleVertical: 'bottom',
  titleHorizontal: 'center',
  sameTab: true,
};

/**
 * @param {object} settings the settings of a block, as its editor reads them
 * @returns {object} a copy to edit, with the defaults of what is not set
 */
export function toEditedSettings(settings) {
  const edited = {...DEFAULTS, ...JSON.parse(JSON.stringify(settings || {}))};
  Object.keys(DEFAULTS).forEach(key => edited[key] = edited[key] ?? DEFAULTS[key]);
  edited.images = (edited.images || []).map(toEditedImage);
  return edited;
}

/**
 * @param {object} image an image of a block or an edited one, nothing for a new one
 * @returns {object} a copy to edit, with the defaults of what is not set
 */
export function toEditedImage(image) {
  const edited = {...IMAGE_DEFAULTS, ...JSON.parse(JSON.stringify(image || {}))};
  Object.keys(IMAGE_DEFAULTS).forEach(key => edited[key] = edited[key] ?? IMAGE_DEFAULTS[key]);
  edited.id = edited.id || newId();
  edited.image = edited.image || null;
  edited.title = edited.title || {};
  edited.titleColor = edited.titleColor || null;
  edited.titleBackground = edited.titleBackground || null;
  edited.url = edited.url || null;
  return edited;
}

/**
 * @param {object} settings the edited settings
 * @returns {object} the settings to store
 */
export function toStoredSettings(settings) {
  return {
    display: settings.display,
    imagesPerRow: settings.imagesPerRow,
    boxSize: settings.boxSize,
    imageFit: settings.imageFit,
    greyscale: !!settings.greyscale,
    images: (settings.images || []).map(toStoredImage),
  };
}

function toStoredImage(image) {
  const stored = {id: image.id, image: null};
  if (image.image?.fileId || image.image?.uploadId) {
    stored.image = image.image.uploadId ? {uploadId: image.image.uploadId} : {fileId: image.image.fileId};
    if (image.image.altText?.trim()) {
      stored.image.altText = image.image.altText.trim();
    }
  }
  stored.title = toStoredText(image.title);
  stored.titleVertical = image.titleVertical;
  stored.titleHorizontal = image.titleHorizontal;
  stored.titleColor = image.titleColor || null;
  stored.titleBackground = image.titleBackground || null;
  stored.url = image.url?.trim() || null;
  stored.sameTab = !!image.sameTab;
  return stored;
}

/**
 * @param {object} settings the settings of a block
 * @returns {Array} its items that have an image
 */
export function getVisibleImages(settings) {
  return (settings?.images || []).filter(image => image.image?.fileId);
}

/**
 * @param {object} settings the settings of a block
 * @param {boolean} narrow whether the screen is a narrow one
 * @returns {object} the height of a box and the space between two, in pixels, and for the scrolling band its width
 */
export function getBoxSize(settings, narrow) {
  const size = BOX_SIZES.includes(settings?.boxSize) ? settings.boxSize : DEFAULTS.boxSize;
  const band = settings?.display === 'band';
  const height = BOX_HEIGHTS[narrow ? 'narrow' : (band ? 'band' : 'grid')][size];
  return {
    height,
    width: band ? height * BAND_BOX_RATIO : null,
    gap: narrow ? NARROW_GAP : GAP,
  };
}

/**
 * @param {object} settings the settings of a block
 * @param {boolean} narrow whether the screen is a narrow one
 * @returns {object} the style of the grid of images
 */
export function getGridStyle(settings, narrow) {
  const perRow = settings?.imagesPerRow >= MIN_IMAGES_PER_ROW && settings?.imagesPerRow <= MAX_IMAGES_PER_ROW
    ? settings.imagesPerRow
    : DEFAULTS.imagesPerRow;
  return {
    'display': 'grid',
    'grid-template-columns': `repeat(${narrow ? MOBILE_IMAGES_PER_ROW : perRow}, minmax(0, 1fr))`,
    'gap': `${narrow ? NARROW_GAP : GAP}px`,
  };
}

/**
 * @param {object} image an image of a block
 * @returns {object} the style that places its title over it
 */
export function getTitlePosition(image) {
  const vertical = {top: 'flex-start', middle: 'center', bottom: 'flex-end'};
  const horizontal = {left: 'flex-start', center: 'center', right: 'flex-end'};
  return {
    'align-items': vertical[image?.titleVertical] || vertical[IMAGE_DEFAULTS.titleVertical],
    'justify-content': horizontal[image?.titleHorizontal] || horizontal[IMAGE_DEFAULTS.titleHorizontal],
  };
}

/**
 * @param {object} image an image of a block
 * @returns {object} the colors of its title: its own, else black on white
 */
export function getTitleColors(image) {
  return {
    color: image?.titleColor || DEFAULT_TITLE_COLOR,
    background: image?.titleBackground || DEFAULT_TITLE_BACKGROUND,
  };
}

// A background under this opacity shows the image more than itself: its contrast can't be measured
const MIN_MEASURED_OPACITY = 0.5;

function mix(over, under) {
  return {
    r: Math.round(over.r * over.a + under.r * (1 - over.a)),
    g: Math.round(over.g * over.a + under.g * (1 - over.a)),
    b: Math.round(over.b * over.a + under.b * (1 - over.a)),
    a: 1,
  };
}

function toHex(color) {
  return `#${[color.r, color.g, color.b].map(channel => channel.toString(16).padStart(2, '0')).join('')}`;
}

/**
 * @param {string} color the color of a title, a hex color
 * @param {string} background the background of the title, a hex color
 * @returns {boolean} whether the title is under the readable contrast on its background, each measured as it shows: a
 *          color that lets what is under it show through is mixed with it, and a background that does is measured
 *          over a light image and over a dark one. A background that mostly shows the image is not measured: false
 */
export function hasLowTitleContrast(color, background) {
  const text = parseColor(color);
  const behind = parseColor(background);
  if (!text || !behind || behind.a < MIN_MEASURED_OPACITY) {
    return false;
  }
  return [{r: 255, g: 255, b: 255, a: 1}, {r: 0, g: 0, b: 0, a: 1}].some(under => {
    const shown = mix(behind, under);
    return hasLowContrast(toHex(mix(text, shown)), [toHex(shown)]);
  });
}

/**
 * @param {object} title the title of an edited image, by language
 * @param {string} language the language of the page
 * @param {string} defaultLanguage the default language of the platform
 * @returns {string} the title an editor reads
 */
export function getEditedTitle(title, language, defaultLanguage) {
  return getText(title, language, defaultLanguage) || Object.values(title || {}).find(value => value?.trim?.()) || '';
}
