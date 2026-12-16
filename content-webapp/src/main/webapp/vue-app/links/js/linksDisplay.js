/*
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
*/

export const PRESETS = ['BUBBLES', 'TILES'];

// The server's LinkStyleUtils.MAX_RADIUS
export const MAX_RADIUS = 120;

// A larger icon touches the edge of a bubble
const MAX_BUBBLE_ICON_SIZE = 40;

// The server's LinkApplicationSettingsPlugin.MAX_ICON_SIZE
const MAX_ICON_SIZE = 60;

// What picking a preset sets: the list's color is kept
const PRESET_SETTINGS = {
  BUBBLES: {
    radius: '32',
    iconSize: 26,
    border: true,
    transparent: false,
    namePosition: 'BELOW',
  },
  TILES: {
    radius: '8',
    iconSize: 34,
    border: false,
    transparent: false,
    namePosition: 'INSIDE',
  },
};

const TILE_SIZE = 168;
const BUBBLE_SIZE = 64;
// The room around the icon of a tile whose name is below it
const TILE_ICON_SPACING = 56;
// A bubble that holds its name or description
const NAMED_BUBBLE_WIDTH = 130;
const NAMED_BUBBLE_HEIGHT = 92;

// Translucent white, dimmer on a dark page: the skin sets the color scheme
const ITEM_BORDER = '0 0 0 8px light-dark(rgba(255, 255, 255, 0.8), rgba(255, 255, 255, 0.12))';

const WHITE = '#FFFFFF';
const BLACK = '#000000';
// The skin's @textColorDefault
const DARK_TEXT_COLOR = '#20282C';
const MIN_SYMBOL_CONTRAST = 4.5;
const MIN_LINK_COLOR_CONTRAST = 3;

// The skin's @primaryColorDefault
const DEFAULT_PRIMARY_COLOR = '#3F8487';

// Read once: a theme change reloads the page
let skinPrimaryColor = null;

export function getPresetRadius(stylePreset) {
  return PRESET_SETTINGS[stylePreset].radius;
}

export function applyPreset(settings, stylePreset) {
  return {...settings, ...PRESET_SETTINGS[stylePreset], stylePreset};
}

export function isCards(settings) {
  return settings?.type === 'CARD';
}

export function isBubbles(settings) {
  return isCards(settings) && settings.stylePreset === 'BUBBLES';
}

// A pill of a Row not outlined is filled as a bubble is
export function isFilledRow(settings) {
  return settings?.type === 'ROW' && !settings.outlined;
}

// The corners, top left first then clockwise. The server's LinkStyleUtils.DEFAULT_RADIUS when none
export function getCorners(radius) {
  const corners = String(radius || 4).split('-').map(Number);
  return corners.length === 4 ? corners : Array(4).fill(corners[0]);
}

export function getMaxIconSize(settings) {
  return isBubbles(settings) ? MAX_BUBBLE_ICON_SIZE : MAX_ICON_SIZE;
}

function getShapeSize(settings) {
  return isBubbles(settings) ? BUBBLE_SIZE : settings.iconSize + TILE_ICON_SPACING;
}

export function isCircle(settings) {
  return isCards(settings) && Math.min(...getCorners(settings.radius)) * 2 >= getShapeSize(settings);
}

// A circle has no room for a name
export function isNameBelow(settings) {
  return isCards(settings) && (settings.namePosition === 'BELOW' || isCircle(settings));
}

export function isBordered(settings) {
  return isCards(settings) && !!settings.border && !settings.transparent;
}

export function getItemSize(settings) {
  if (isNameBelow(settings)) {
    const size = getShapeSize(settings);
    return {width: size, height: size};
  } else if (isBubbles(settings)) {
    return settings.showName || settings.showDescription ? {width: NAMED_BUBBLE_WIDTH, height: NAMED_BUBBLE_HEIGHT} : {width: BUBBLE_SIZE, height: BUBBLE_SIZE};
  }
  return {width: TILE_SIZE, height: TILE_SIZE};
}

// An uploaded image is never recolored
export function hasImage(link) {
  return !!(link?.iconSrc || link?.iconUrl);
}

function getLinkColor(settings, link) {
  return settings?.linkColors && link?.color || null;
}

// The color a card or a pill is filled with, null where the page's own stays
export function getItemColor(settings, link) {
  if (isFilledRow(settings) || isBubbles(settings) && !settings.transparent) {
    return getLinkColor(settings, link) || settings.color || getSkinPrimaryColor();
  }
  return isCards(settings) && !settings.transparent && settings.color || null;
}

// The color an icon takes from a link's: solid, so that a transparent fill never hides it, null when fully transparent
export function getSolidColor(color) {
  return parseColor(color)?.[3] ? color.substring(0, 7) : null;
}

// The color of a link's icon, null where the page's own stays. cardColor is the one the page gives a card with no fill
export function getSymbolColor(settings, link, cardColor) {
  const fill = getItemColor(settings, link);
  if (fill && (isBubbles(settings) || isFilledRow(settings))) {
    return getReadableColor(fill);
  }
  const linkColor = getSolidColor(getLinkColor(settings, link));
  // A fully transparent card lets the page through, which is unknown here
  const ground = parseColor(fill)?.[3] === 0 ? null : fill || cardColor;
  if (linkColor && (!parseColor(ground) || getContrast(linkColor, ground) >= MIN_LINK_COLOR_CONTRAST)) {
    return linkColor;
  }
  return fill ? getReadableColor(fill) : null;
}

// The color of a name written over a fill, null elsewhere: never the link's
export function getNameColor(settings, link) {
  const fill = !isNameBelow(settings) && getItemColor(settings, link);
  return fill ? getReadableColor(fill) : null;
}

// The style of an item of the Cards display
export function getItemStyle(settings, link) {
  const style = {borderRadius: getCorners(settings.radius).map(corner => `${corner}px`).join(' ')};
  if (settings.transparent) {
    return {...style, backgroundColor: 'transparent', boxShadow: 'none'};
  }
  const color = getItemColor(settings, link);
  const rgba = isBubbles(settings) && parseColor(color);
  if (rgba) {
    style.backgroundColor = 'transparent';
    style.backgroundImage = getGradient(color, rgba);
  } else if (color) {
    style.backgroundColor = color;
  }
  return isBordered(settings) ? {...style, boxShadow: ITEM_BORDER} : style;
}

// White or the dark text color, whichever contrasts more with the fill, or black where neither reaches 4.5:1. Null over
// a fill that lets more than half of the page through
function getReadableColor(fill) {
  const rgba = parseColor(fill);
  if (!rgba || rgba[3] < 0.5) {
    return null;
  }
  const [white, dark] = [WHITE, DARK_TEXT_COLOR].map(color => getContrast(color, fill));
  if (Math.max(white, dark) >= MIN_SYMBOL_CONTRAST) {
    return white >= dark ? WHITE : DARK_TEXT_COLOR;
  }
  return BLACK;
}

function getContrast(color, otherColor) {
  const luminances = [getLuminance(color), getLuminance(otherColor)];
  return (Math.max(...luminances) + 0.05) / (Math.min(...luminances) + 0.05);
}

// The WCAG relative luminance of a color, laid over white when translucent
function getLuminance(color) {
  const rgba = parseColor(color);
  return rgba.slice(0, 3)
    .map(channel => (channel * rgba[3] + 255 * (1 - rgba[3])) / 255)
    .map(channel => (channel <= 0.03928 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4)))
    .reduce((sum, channel, index) => sum + channel * [0.2126, 0.7152, 0.0722][index], 0);
}

// The channels of a #RRGGBB, #RRGGBBAA or computed rgb() color, null for another
function parseColor(color) {
  const computed = /^rgb\((\d+), (\d+), (\d+)\)$/.exec(color || '');
  if (computed) {
    return computed.slice(1).map(Number).concat(1);
  }
  const channels = /^#([0-9a-f]{2})([0-9a-f]{2})([0-9a-f]{2})([0-9a-f]{2})?$/i.exec(color || '');
  return channels && [1, 2, 3].map(index => parseInt(channels[index], 16)).concat(channels[4] ? parseInt(channels[4], 16) / 255 : 1);
}

// Shaded away from the icon's color only: the icon contrasts with every part at least as much as with the color itself.
// Flat when mostly transparent, the icon keeping the page's color, light or dark
function getGradient(color, rgba) {
  const readableColor = getReadableColor(color);
  const from = readableColor && readableColor !== WHITE ? mixColor(rgba, 255, 0.2) : color;
  const to = readableColor === WHITE ? mixColor(rgba, 0, 0.2) : color;
  return `linear-gradient(135deg, ${from}, ${to})`;
}

function mixColor(rgba, channel, ratio) {
  return `rgba(${rgba.slice(0, 3).map(value => Math.round(value + (channel - value) * ratio)).join(', ')}, ${rgba[3]})`;
}

// color-picker offers no transparency from a #RRGGBB color
export function withAlpha(color) {
  return /^#[0-9a-f]{6}$/i.test(color || '') ? `${color}FF` : color;
}

// The skin's primary color as #RRGGBB, whatever the shape the stylesheet gives it in
export function getSkinPrimaryColor() {
  if (!skinPrimaryColor) {
    const probe = document.createElement('span');
    probe.style.color = `var(--allPagesPrimaryColor, ${DEFAULT_PRIMARY_COLOR})`;
    document.body.appendChild(probe);
    const channels = parseColor(window.getComputedStyle(probe).color);
    probe.remove();
    skinPrimaryColor = channels
      ? `#${channels.slice(0, 3).map(channel => channel.toString(16).padStart(2, '0')).join('').toUpperCase()}`
      : DEFAULT_PRIMARY_COLOR;
  }
  return skinPrimaryColor;
}
