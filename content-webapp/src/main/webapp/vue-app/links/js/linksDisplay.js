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

// The server's LinkHoverEffect
export const HOVER_EFFECTS = ['LIFT', 'POP', 'SHINE'];

// The server's LinkStyleUtils.MAX_RADIUS
export const MAX_RADIUS = 120;

// The server's LinkStyleUtils.NEW_LIST_RADIUS
const NEW_LIST_RADIUS = '8';

// The server's LinkApplicationSettingsPlugin.MAX_ICON_SIZE
const MAX_ICON_SIZE = 60;
const MAX_CARD_ICON_SIZE = 40;

// What picking the Cards sets. Mirrored by LinkApplicationSettingsPlugin#setCardsLook
const CARDS_LOOK = {
  compact: true,
  radius: NEW_LIST_RADIUS,
  iconSize: 26,
  transparent: false,
  border: true,
  hoverAnimation: true,
  linkColors: true,
  namePosition: 'BELOW',
};

// The room around the icon of a card, and what its name or description adds to it
const CARD_ICON_SPACING = 38;
const NAMED_CARD_WIDTH = 130;
const NAME_HEIGHT = 28;

// The cards of a list made before they followed their icon
const LARGE_CARD_SIZE = 168;
const LARGE_CARD_ICON_SPACING = 56;

// Translucent white, dimmer on a dark page: the skin sets the color scheme
const ITEM_BORDER = '0 0 0 8px light-dark(rgba(255, 255, 255, 0.8), rgba(255, 255, 255, 0.12))';

const WHITE = '#FFFFFF';
const BLACK = '#000000';
const MIN_ICON_CONTRAST = 3;

// The skin's @primaryColorDefault
const DEFAULT_PRIMARY_COLOR = '#3F8487';

// Read once: a theme change reloads the page
let skinPrimaryColor = null;
const skinIconColors = new WeakMap();

// The Cards as first picked: the list's color is kept, unless fully transparent
export function getCardsLook(settings) {
  return {...CARDS_LOOK, color: getSolidColor(settings.color) && settings.color};
}

// The settings the Cards have their own values of
export function getLook(settings) {
  return Object.fromEntries([...Object.keys(CARDS_LOOK), 'color'].map(key => [key, settings[key]]));
}

export function isCards(settings) {
  return settings?.type === 'CARD';
}

export function isCompact(settings) {
  return isCards(settings) && !!settings.compact;
}

export function isFilledRow(settings) {
  return settings?.type === 'ROW' && !settings.outlined;
}

// The corners, top left first then clockwise. The server's LinkStyleUtils.DEFAULT_RADIUS when none
export function getCorners(radius) {
  const corners = String(radius || 4).split('-').map(Number);
  return corners.length === 4 ? corners : Array(4).fill(corners[0]);
}

export function getMaxIconSize(settings) {
  return isCompact(settings) ? MAX_CARD_ICON_SIZE : MAX_ICON_SIZE;
}

function getShapeSize(settings) {
  return isCompact(settings)
    ? Math.min(settings.iconSize, MAX_CARD_ICON_SIZE) + CARD_ICON_SPACING
    : settings.iconSize + LARGE_CARD_ICON_SPACING;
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

export function isAnimated(settings) {
  return settings?.type !== 'COLUMN' && !!settings?.hoverAnimation;
}

// The style of an animated item, raised or at rest. The shadow fits in the item's margin and the list's padding.
// It is a filter: a box shadow would replace a card's border
export function getHoverStyle(settings, raised) {
  if (!isAnimated(settings)) {
    return null;
  }
  const still = isMotionReduced();
  if (settings.hoverEffect === 'POP' || settings.hoverEffect === 'SHINE') {
    return settings.hoverEffect === 'POP' && !still
      ? {transition: 'transform 0.35s cubic-bezier(0.34, 1.56, 0.64, 1)', ...raised && {transform: 'scale(1.07)'}}
      : null;
  }
  return {
    transition: still ? 'none' : 'transform 0.28s cubic-bezier(0.25, 0.8, 0.5, 1), filter 0.28s cubic-bezier(0.25, 0.8, 0.5, 1)',
    ...raised && isCards(settings) && {filter: 'drop-shadow(0 3px 3px rgba(0, 0, 0, 0.2)) drop-shadow(0 5px 6px rgba(0, 0, 0, 0.14))'},
    ...raised && !still && {transform: 'translateY(-3px)'},
  };
}

// The light that passes once over a raised item with the Shine effect, null with another
export function getShineStyle(settings, raised) {
  if (!isAnimated(settings) || settings.hoverEffect !== 'SHINE' || isMotionReduced()) {
    return null;
  }
  return {
    inset: 0,
    borderRadius: 'inherit',
    pointerEvents: 'none',
    background: 'linear-gradient(110deg, transparent 35%, rgba(255, 255, 255, 0.55) 50%, transparent 65%) no-repeat',
    backgroundSize: '250% 100%',
    backgroundPosition: raised ? '-50% 0' : '150% 0',
    transition: raised ? 'background-position 0.7s ease-out' : 'none',
  };
}

// The room an animated item needs in its list, which clips what goes over its edges. A popped pill widens more than its margin
export function getHoverRoom(settings) {
  if (!isAnimated(settings)) {
    return '';
  }
  return settings.hoverEffect === 'POP' && !isCards(settings) ? 'py-1 px-2' : 'py-1';
}

function isMotionReduced() {
  return window.matchMedia('(prefers-reduced-motion: reduce)').matches;
}

export function getItemSize(settings) {
  const size = getShapeSize(settings);
  if (isNameBelow(settings)) {
    return {width: size, height: size};
  } else if (!isCompact(settings)) {
    return {width: LARGE_CARD_SIZE, height: LARGE_CARD_SIZE};
  }
  return settings.showName || settings.showDescription
    ? {width: Math.max(size, NAMED_CARD_WIDTH), height: size + NAME_HEIGHT}
    : {width: size, height: size};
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
  if (isFilledRow(settings) || isCards(settings) && !settings.transparent) {
    const color = getLinkColor(settings, link) || settings.color;
    return color || (isFilledRow(settings) || settings.compact || settings.linkColors ? getSkinPrimaryColor() : null);
  }
  return null;
}

// The color an icon takes from a link's: solid, so that a transparent fill never hides it, null when fully transparent
export function getSolidColor(color) {
  return parseColor(color)?.[3] ? color.substring(0, 7) : null;
}

// The color of a link's icon, null where the page's own stays. A light fill takes the skin's icon color while it shows enough
export function getSymbolColor(settings, link, skinIconColor) {
  const fill = getItemColor(settings, link);
  if (!fill) {
    return getSolidColor(getLinkColor(settings, link));
  }
  const readableColor = getReadableColor(fill);
  return readableColor === BLACK && getContrast(skinIconColor, fill) >= MIN_ICON_CONTRAST ? skinIconColor : readableColor;
}

// The color of a name written over a fill, null elsewhere: never the link's
export function getNameColor(settings, link) {
  return isNameBelow(settings) ? null : getReadableColor(getItemColor(settings, link));
}

// The style of an item of the Cards display
export function getItemStyle(settings, link) {
  const style = {borderRadius: getCorners(settings.radius).map(corner => `${corner}px`).join(' ')};
  if (settings.transparent) {
    return {...style, backgroundColor: 'transparent', boxShadow: 'none'};
  }
  const color = getItemColor(settings, link);
  if (color && settings.linkColors) {
    style.backgroundColor = 'transparent';
    style.backgroundImage = getGradient(color);
  } else if (color) {
    style.backgroundColor = color;
  }
  return isBordered(settings) ? {...style, boxShadow: ITEM_BORDER} : style;
}

// White or black, whichever contrasts more with the fill, null with none or one that lets more than half of the page through
function getReadableColor(fill) {
  const rgba = parseColor(fill);
  if (!rgba || rgba[3] < 0.5) {
    return null;
  }
  return getContrast(WHITE, fill) >= getContrast(BLACK, fill) ? WHITE : BLACK;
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
function getGradient(color) {
  const rgba = parseColor(color);
  const readableColor = getReadableColor(color);
  const from = readableColor === BLACK ? mixColor(rgba, 255, 0.2) : color;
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
  skinPrimaryColor = skinPrimaryColor || readColor(probe => probe.style.color = `var(--allPagesPrimaryColor, ${DEFAULT_PRIMARY_COLOR})`);
  return skinPrimaryColor;
}

// The color of the skin's icon-default-color class where the application is: its page and its own style may set it
export function getSkinIconColor(appElement) {
  const container = appElement?.parentElement || document.body;
  if (!skinIconColors.has(container)) {
    skinIconColors.set(container, readColor(probe => probe.className = 'icon-default-color', container));
  }
  return skinIconColors.get(container);
}

function readColor(setColor, container = document.body) {
  const probe = document.createElement('span');
  setColor(probe);
  container.appendChild(probe);
  const channels = window.getComputedStyle(probe).color.match(/^rgba?\((\d+), (\d+), (\d+)/);
  probe.remove();
  return channels
    ? `#${channels.slice(1, 4).map(channel => Number(channel).toString(16).padStart(2, '0')).join('').toUpperCase()}`
    : DEFAULT_PRIMARY_COLOR;
}
