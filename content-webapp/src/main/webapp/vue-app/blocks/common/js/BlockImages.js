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

// The images every block application stores alike, through the attachments image drawer

// The longest alternative text a block keeps (ContentBlockSettingsUtils#MAX_ALT_TEXT_LENGTH)
export const MAX_ALT_TEXT_LENGTH = 250;
// The widest an image is stored: a card two per row, or half of a tab, in a full-width section of a wide page, on a
// high-density screen, as the Image application sizes its own (twice its widest format). An image stored narrower is
// blurry there (EXO-88453)
export const IMAGE_MAX_WIDTH = 2560;

/**
 * @param {string} name the block name
 * @param {string} fileId the file id of an image of the block
 * @returns {string} the address the image is read from
 */
export function getImageUrl(name, fileId) {
  return `${eXo.env.portal.context}/${eXo.env.portal.rest}/v1/social/attachments/contentBlock/${encodeURIComponent(name)}/${fileId}`;
}

/**
 * @param {string} dataUrl a new image, as the image drawer returns it (a base64 data URL)
 * @param {number} limit the largest image a block keeps, in megabytes: 0 for no limit
 * @returns {boolean} whether the block refuses it at its save: the image drawer allows more
 */
export function isOverUploadLimit(dataUrl, limit) {
  const base64 = dataUrl?.split?.(',')?.[1];
  if (!(limit > 0) || !base64) {
    return false;
  }
  const size = base64.length * 3 / 4 - (base64.endsWith('==') ? 2 : (base64.endsWith('=') ? 1 : 0));
  return size > limit * 1024 * 1024;
}

// The formats that show an image in the screen of a device, and the way it is held: those of the image drawer, whose
// module is loaded by a view only to draw a device
export const DEVICE_FORMATS = ['phone', 'tablet', 'laptop', 'browser'];
export const ORIENTATIONS = ['horizontal', 'vertical'];

/**
 * @param {string} format the format of an image
 * @returns {boolean} whether the image shows in the screen of a device
 */
export function isDeviceFormat(format) {
  return DEVICE_FORMATS.includes(format);
}

/**
 * @param {string} format the format of an image
 * @param {string} orientation the way its device is held, when it is set
 * @returns {string} the way its device is held, horizontal when it is not set, nothing for an image outside a device
 */
export function getDeviceOrientation(format, orientation) {
  if (!isDeviceFormat(format)) {
    return null;
  }
  return ORIENTATIONS.includes(orientation) ? orientation : ORIENTATIONS[0];
}
