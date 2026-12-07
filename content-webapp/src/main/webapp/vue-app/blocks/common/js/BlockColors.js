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
export const FALLBACK_PRIMARY_COLOR = '#476A9C';
export const LIGHT_TEXT_COLOR = '#FFFFFF';
export const DARK_TEXT_COLOR = '#20282C';

/**
 * @param {string} property a CSS custom property of the site's branding
 * @param {string} fallback the color to use when the property holds no hex color
 * @returns {string} the property's color, as a hex color
 */
export function getThemeColor(property, fallback) {
  const color = window.getComputedStyle(document.documentElement).getPropertyValue(property)?.trim();
  return HEX_PATTERN.test(color || '') ? color : fallback;
}

/**
 * @param {Array} cssColors the CSS colors of the layers a surface is painted with, from the bottom one to the
 *          surface itself: custom properties and color functions such as color-mix() included, translucent
 *          ones painted over the layers below them, the lowest over white
 * @param {Element} element the element whose custom properties they are read with, the page's body when none
 * @returns {string} the color the browser paints, as a 6 digits hex color; null when it can't be read
 */
export function resolveColor(cssColors, element) {
  const canvas = document.createElement('canvas');
  canvas.width = 1;
  canvas.height = 1;
  const context = canvas.getContext('2d');
  if (!context) {
    return null;
  }
  context.fillStyle = LIGHT_TEXT_COLOR;
  context.fillRect(0, 0, 1, 1);
  const probe = document.createElement('div');
  probe.style.display = 'none';
  (element || document.body).appendChild(probe);
  try {
    cssColors.forEach(cssColor => {
      probe.style.backgroundColor = '';
      probe.style.backgroundColor = cssColor;
      const computedColor = window.getComputedStyle(probe).backgroundColor;
      if (computedColor) {
        context.fillStyle = computedColor;
        context.fillRect(0, 0, 1, 1);
      }
    });
  } finally {
    probe.remove();
  }
  const [red, green, blue] = context.getImageData(0, 0, 1, 1).data;
  return `#${[red, green, blue].map(value => value.toString(16).padStart(2, '0')).join('')}`;
}

/**
 * @returns {string} the primary color of the site's branding, as a hex color
 */
export function getPrimaryColor() {
  return getThemeColor('--allPagesPrimaryColor', FALLBACK_PRIMARY_COLOR);
}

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
  return (getContrast(LIGHT_TEXT_COLOR, backgroundColor) ?? Infinity) >= (getContrast(DARK_TEXT_COLOR, backgroundColor) || 0)
    ? LIGHT_TEXT_COLOR
    : DARK_TEXT_COLOR;
}
