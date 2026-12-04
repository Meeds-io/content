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
const HEX_PATTERN = /^#([0-9a-fA-F]{3,4}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$/;

export const MIN_CONTRAST = 4.5;

/**
 * @param {string} color a CSS hex color of 3, 4, 6 or 8 digits
 * @returns {object} its red, green, blue (0-255) and alpha (0-1), null when it is not such a color
 */
export function parseColor(color) {
  if (!color || !HEX_PATTERN.test(color)) {
    return null;
  }
  let hex = color.substring(1);
  if (hex.length <= 4) {
    hex = hex.split('').map(digit => digit + digit).join('');
  }
  return {
    r: parseInt(hex.substring(0, 2), 16),
    g: parseInt(hex.substring(2, 4), 16),
    b: parseInt(hex.substring(4, 6), 16),
    a: hex.length === 8 ? parseInt(hex.substring(6, 8), 16) / 255 : 1,
  };
}

function luminance(color) {
  const channels = [color.r, color.g, color.b].map(value => {
    const ratio = value / 255;
    return ratio <= 0.03928 ? ratio / 12.92 : Math.pow((ratio + 0.055) / 1.055, 2.4);
  });
  return 0.2126 * channels[0] + 0.7152 * channels[1] + 0.0722 * channels[2];
}

/**
 * @param {string} first a CSS hex color
 * @param {string} second a CSS hex color
 * @returns {number} the WCAG contrast ratio of the two colors (1 to 21), null when one is not a hex color
 *          or is not opaque enough to be compared
 */
export function getContrast(first, second) {
  const firstColor = parseColor(first);
  const secondColor = parseColor(second);
  if (!firstColor || !secondColor || firstColor.a < 0.5 || secondColor.a < 0.5) {
    return null;
  }
  const firstLuminance = luminance(firstColor);
  const secondLuminance = luminance(secondColor);
  return (Math.max(firstLuminance, secondLuminance) + 0.05) / (Math.min(firstLuminance, secondLuminance) + 0.05);
}

/**
 * @param {string} textColor the color of a text
 * @param {Array} backgroundColors the colors behind it: one, or the two of a gradient
 * @returns {boolean} true when the text is under the readable contrast against one of them
 */
export function hasLowContrast(textColor, backgroundColors) {
  return (backgroundColors || []).some(backgroundColor => {
    const contrast = getContrast(textColor, backgroundColor);
    return contrast !== null && contrast < MIN_CONTRAST;
  });
}

/**
 * @param {string} backgroundColor the color behind a text
 * @returns {string} the more readable of a light and a dark text on it; the light one when it can't be compared
 */
export function getReadableTextColor(backgroundColor) {
  const light = '#FFFFFF';
  const dark = '#20282C';
  return (getContrast(light, backgroundColor) ?? Infinity) >= (getContrast(dark, backgroundColor) || 0) ? light : dark;
}
