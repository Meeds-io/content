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
import {LIGHT_TEXT_COLOR, getPrimaryColor, parseColor} from '../../common/js/BlockColors.js';
import {newId, toStoredText} from '../../common/js/BlockTexts.js';
import {
  BACKGROUND_TYPES,
  CENTERS,
  DEFAULT_ANGLE,
  getBackground,
  getBackgroundColors,
  getGradientColors,
  getTextColor,
} from '../../button/js/ButtonStyle.js';

export {getText} from '../../common/js/BlockTexts.js';
export {getImageUrl, isOverUploadLimit} from '../../common/js/BlockImages.js';

// The bounds of FeatureListBlockTypePlugin
export const MAX_ITEMS = 20;
export const MAX_CHIPS = 6;
export const MAX_TITLE_LENGTH = 100;
export const MAX_DESCRIPTION_LENGTH = 300;
export const MAX_LINK_LABEL_LENGTH = 50;
export const MAX_CHIP_LENGTH = 40;
export const DISPLAYS = ['list', 'stack'];
// The widest an uploaded icon is stored: several times the width it shows at, for a high-density screen
export const ICON_IMAGE_MAX_WIDTH = 256;
export const DEFAULT_HOVER_COLOR = '#F5F5F5';
// The text color a row of the list inherits: the application's, which its container may set, or the site's
export const ROW_TEXT_COLOR = 'var(--appTextColor, var(--allPagesBaseTextColor, #20282C))';

export const DEFAULT_ROW_BACKGROUND = LIGHT_TEXT_COLOR;

// The settings a new Feature List shows until its editor changes them
export const DEFAULTS = {
  display: 'list',
  dividers: true,
};

const TEXTS = ['title', 'description', 'linkLabel'];
// The alpha of the default icon background: 10% of the primary color
const ICON_BACKGROUND_ALPHA = '1a';

/**
 * @param {object} settings the settings of a block, as its editor reads them
 * @returns {object} a copy to edit, with the defaults of what is not set
 */
export function toEditedSettings(settings) {
  const edited = JSON.parse(JSON.stringify(settings || {}));
  return {
    display: DISPLAYS.includes(edited.display) ? edited.display : DEFAULTS.display,
    dividers: edited.dividers ?? DEFAULTS.dividers,
    iconBackground: edited.iconBackground || null,
    hoverColor: edited.hoverColor || null,
    items: (edited.items || []).map(toEditedItem),
  };
}

/**
 * @param {object} item an item of a block or an edited one, nothing for a new one
 * @returns {object} a copy to edit, every field set
 */
export function toEditedItem(item) {
  const edited = JSON.parse(JSON.stringify(item || {}));
  edited.id = edited.id || newId();
  TEXTS.forEach(text => edited[text] = edited[text] || {});
  edited.icon = edited.icon || 'none';
  edited.iconName = edited.iconName || null;
  edited.iconImage = edited.iconImage || null;
  edited.url = edited.url || '';
  edited.sameTab = !!edited.sameTab;
  edited.chips = (edited.chips || []).map(toEditedChip);
  edited.background = toEditedBackground(edited.background);
  return edited;
}

/**
 * @param {object} chip a chip of an item, nothing for a new one
 * @returns {object} a copy to edit
 */
export function toEditedChip(chip) {
  return {
    id: chip?.id || newId(),
    label: {...(chip?.label || {})},
  };
}

function toEditedBackground(background) {
  const [from, to] = getGradientColors(background);
  return {
    type: BACKGROUND_TYPES.includes(background?.type) ? background.type : 'color',
    // Empty until a color is picked: the field then shows the default one, which is not stored
    color: background?.color || null,
    from,
    to,
    angle: Number.isInteger(background?.angle) ? background.angle : DEFAULT_ANGLE,
    center: CENTERS.includes(background?.center) ? background.center : 'center',
    startAngle: Number.isInteger(background?.startAngle) ? background.startAngle : 0,
  };
}

/**
 * @param {object} settings the edited settings
 * @returns {object} the settings to store
 */
export function toStoredSettings(settings) {
  return {
    display: settings.display,
    dividers: !!settings.dividers,
    iconBackground: settings.iconBackground || null,
    hoverColor: settings.hoverColor || null,
    items: (settings.items || []).map(toStoredItem),
  };
}

function toStoredItem(item) {
  const stored = {id: item.id};
  TEXTS.forEach(text => stored[text] = toStoredText(item[text]));
  const hasImage = !!(item.iconImage?.fileId || item.iconImage?.uploadId);
  stored.icon = hasImage || item.iconName ? 'icon' : 'none';
  stored.iconName = !hasImage && item.iconName || null;
  if (hasImage) {
    stored.iconImage = item.iconImage.uploadId ? {uploadId: item.iconImage.uploadId} : {fileId: item.iconImage.fileId};
  } else {
    stored.iconImage = null;
  }
  stored.url = item.url?.trim() || null;
  stored.sameTab = !!item.sameTab;
  // A chip with no text is dropped
  stored.chips = (item.chips || [])
    .map(chip => ({id: chip.id, label: toStoredText(chip.label)}))
    .filter(chip => chip.label);
  stored.background = toStoredBackground(item.background);
  return stored;
}

// The values of the chosen kind only; nothing for a solid color nobody picked
function toStoredBackground(background) {
  const {type, color, from, to, angle, center, startAngle} = background || {};
  if (type === 'linear') {
    return {type, from, to, angle};
  } else if (type === 'radial') {
    return {type, from, to, center};
  } else if (type === 'angular') {
    return {type, from, to, startAngle};
  }
  return color ? {type: 'color', color} : null;
}

/**
 * @param {object} settings the settings of a block, as a reader gets them
 * @returns {Array} its items that have a title
 */
export function getVisibleItems(settings) {
  return (settings?.items || []).filter(item => item.title);
}

// A row with no background of its own is white
function toRowSettings(background) {
  return {
    background: !background?.type || background.type === 'color'
      ? {type: 'color', color: background?.color || DEFAULT_ROW_BACKGROUND}
      : background,
  };
}

/**
 * @param {object} background the background of a row of the stack display
 * @returns {string} its CSS background
 */
export function getRowBackground(background) {
  return getBackground(toRowSettings(background));
}

/**
 * @param {object} background the background of a row of the stack display
 * @returns {string} the more readable of a light and a dark text on it
 */
export function getRowTextColor(background) {
  return getTextColor(toRowSettings(background));
}

/**
 * @param {object} background the background of a row of the stack display
 * @returns {Array} the colors behind the texts of the row
 */
export function getRowBackgroundColors(background) {
  return getBackgroundColors(toRowSettings(background));
}

/**
 * @returns {string} the icon background a Feature List has while none is picked, as a hex color:
 *          the site's primary color at 10% opacity
 */
export function getDefaultIconBackground() {
  const {r, g, b} = parseColor(getPrimaryColor());
  return `#${[r, g, b].map(value => value.toString(16).padStart(2, '0')).join('')}${ICON_BACKGROUND_ALPHA}`;
}
