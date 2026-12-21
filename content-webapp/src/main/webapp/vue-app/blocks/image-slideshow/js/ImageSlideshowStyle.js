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
import {ALLOWED_LINK, newId} from '../../common/js/BlockTexts.js';

export {IMAGE_MAX_WIDTH, MAX_ALT_TEXT_LENGTH, getImageUrl, isOverUploadLimit} from '../../common/js/BlockImages.js';

// The bounds and the choices of ImageSlideshowBlockTypePlugin
export const MAX_IMAGES = 20;
export const FRAME_COLORS = ['light', 'dark'];
// The seconds an image shows before the next one, with autoplay
export const INTERVALS = ['3', '5', '8'];
export const TRANSITIONS = ['fade', 'slide'];
// The formats that show an image in the screen of a device
export const DEVICE_FORMATS = ['phone', 'tablet', 'laptop', 'browser'];
export const FORMATS = ['custom', 'landscape', 'portrait', 'square', ...DEVICE_FORMATS];
// The way a device is held
export const ORIENTATIONS = ['horizontal', 'vertical'];

// The shape of the frame until its first image is read: its width divided by its height
export const DEFAULT_RATIO = 16 / 9;
// The most of the window's height the frame of a device takes, so that a device held vertically stays in view
export const MAX_FRAME_HEIGHT = '80vh';
// The distance a finger moves across the frame to change the image, in pixels
export const SWIPE_DISTANCE = 40;

// The settings a new Image Slideshow shows until its editor changes them
export const DEFAULTS = {
  frameColor: 'light',
  autoplay: false,
  interval: '5',
  pauseOnHover: true,
  transition: 'fade',
  showDots: false,
};

// The settings a new image has until its editor changes them
export const IMAGE_DEFAULTS = {
  format: 'custom',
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

function toEditedImage(image) {
  const edited = {...IMAGE_DEFAULTS, ...image};
  Object.keys(IMAGE_DEFAULTS).forEach(key => edited[key] = edited[key] ?? IMAGE_DEFAULTS[key]);
  edited.id = edited.id || newId();
  edited.image = edited.image || null;
  edited.url = edited.url || null;
  edited.orientation = getOrientation(edited);
  return edited;
}

/**
 * @param {object} data what the image drawer returns when applied: the upload, its alternative text, its format, the
 *          orientation of its device and its link
 * @param {string} id the id of the edited image, nothing for a new one
 * @param {Function} toLinkUrl makes a full address of a typed one, such as 'meeds.io'
 * @returns {object} the edited image of the slideshow
 */
export function toImage(data, id, toLinkUrl) {
  const format = FORMATS.includes(data.format) ? data.format : IMAGE_DEFAULTS.format;
  return {
    id: id || newId(),
    image: {
      uploadId: data.uploadId,
      altText: data.altText || null,
    },
    format,
    orientation: getOrientation({format, orientation: data.orientation}),
    url: toAllowedLink(data.linkUrl, toLinkUrl),
    sameTab: data.linkTarget !== '_blank',
  };
}

// The image drawer accepts an address without its scheme, which a block refuses: the block keeps the full address
function toAllowedLink(url, toLinkUrl) {
  const link = url?.trim?.() || null;
  if (!link || ALLOWED_LINK.test(link)) {
    return link;
  }
  let fullLink = null;
  try {
    fullLink = toLinkUrl?.(link, {urls: true, email: true, phone: true}) || null;
  } catch (e) {
    // An address that can't be read is kept as typed: the save tells it is refused
  }
  return fullLink && ALLOWED_LINK.test(fullLink) ? fullLink : link;
}

/**
 * @param {object} settings the edited settings
 * @returns {object} the settings to store
 */
export function toStoredSettings(settings) {
  return {
    frameColor: settings.frameColor,
    autoplay: !!settings.autoplay,
    interval: settings.interval,
    pauseOnHover: !!settings.pauseOnHover,
    transition: settings.transition,
    showDots: !!settings.showDots,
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
  stored.format = image.format;
  stored.orientation = getOrientation(image);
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
 * @param {object} image an image of a block
 * @returns {boolean} whether it shows in the screen of a device
 */
export function isDeviceImage(image) {
  return DEVICE_FORMATS.includes(image?.format);
}

/**
 * @param {object} image an image of a block
 * @returns {string} the way its device is held, horizontal for a device that does not hold the setting, nothing for an
 *          image outside a device
 */
export function getOrientation(image) {
  if (!isDeviceImage(image)) {
    return null;
  }
  return ORIENTATIONS.includes(image.orientation) ? image.orientation : ORIENTATIONS[0];
}

/**
 * @param {object} settings the settings of a block
 * @param {string} key the name of a setting
 * @returns {*} its value, else the default its editor shows: a block does not hold the settings nobody saved
 */
export function getSetting(settings, key) {
  return settings?.[key] ?? DEFAULTS[key];
}

/**
 * @param {object} image an image of a block
 * @returns {boolean} whether its link opens in the same tab: the default its editor shows for an image that does not
 *          hold the setting
 */
export function opensInSameTab(image) {
  return !!(image?.sameTab ?? IMAGE_DEFAULTS.sameTab);
}

/**
 * @param {object} settings the settings of a block
 * @returns {number} the time an image shows before the next one, in milliseconds
 */
export function getInterval(settings) {
  return Number(INTERVALS.includes(settings?.interval) ? settings.interval : DEFAULTS.interval) * 1000;
}

/**
 * @param {object} settings the settings of a block
 * @returns {string} how an image replaces the shown one
 */
export function getTransition(settings) {
  return TRANSITIONS.includes(settings?.transition) ? settings.transition : DEFAULTS.transition;
}
