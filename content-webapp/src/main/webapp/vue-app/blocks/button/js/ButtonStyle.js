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
export const STYLES = ['primary', 'secondary', 'outline', 'text'];
export const BACKGROUND_TYPES = ['color', 'linear', 'radial', 'angular'];
export const CENTERS = ['center', 'top', 'bottom'];
export const ALIGNMENTS = ['left', 'center', 'right'];
export const ICON_POSITIONS = ['none', 'before', 'after'];
export const DIRECTIONS = [
  {name: 'leftToRight', angle: 90},
  {name: 'topToBottom', angle: 180},
  {name: 'diagonal', angle: 135},
];

export const DEFAULT_ICON = 'fas fa-arrow-right';
export const DEFAULT_ICON_SIZE = 16;
export const DEFAULT_RADIUS = 4;
export const DEFAULT_ANGLE = 90;
export const FALLBACK_PRIMARY_COLOR = '#476A9C';
export const SECONDARY_BACKGROUND_COLOR = '#E1E8EE';
export const LIGHT_TEXT_COLOR = '#FFFFFF';
export const DARK_TEXT_COLOR = '#20282C';

const HEX_PATTERN = /^#([0-9a-fA-F]{3,4}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$/;

/**
 * @returns {string} the primary color of the site's branding, as a hex color
 */
export function getPrimaryColor() {
  const color = window.getComputedStyle(document.documentElement).getPropertyValue('--allPagesPrimaryColor')?.trim();
  return HEX_PATTERN.test(color || '') ? color : FALLBACK_PRIMARY_COLOR;
}

/**
 * @param {string} style the style of a Button
 * @returns {boolean} true when the style fills the Button with a background
 */
export function isFilled(style) {
  return style === 'primary' || style === 'secondary';
}

/**
 * @param {string} style the style of a Button
 * @returns {string} the background color the style has when none is set, null for a style with no background
 */
export function getDefaultBackgroundColor(style) {
  if (style === 'secondary') {
    return SECONDARY_BACKGROUND_COLOR;
  } else if (style === 'outline' || style === 'text') {
    return null;
  } else {
    return getPrimaryColor();
  }
}

/**
 * @param {string} style the style of a Button
 * @returns {string} the text color the style has when none is set
 */
export function getDefaultTextColor(style) {
  if (style === 'secondary') {
    return DARK_TEXT_COLOR;
  } else if (style === 'outline' || style === 'text') {
    return getPrimaryColor();
  } else {
    return LIGHT_TEXT_COLOR;
  }
}

/**
 * @param {object} settings the settings of a Button
 * @returns {Array} the colors behind its label: none, one, or the two of a gradient
 */
export function getBackgroundColors(settings) {
  const background = settings?.background;
  if (!background?.type || background.type === 'color') {
    const color = background?.color || getDefaultBackgroundColor(settings?.style || 'primary');
    return color ? [color] : [];
  } else {
    return [background.from, background.to].filter(Boolean);
  }
}

/**
 * @param {object} settings the settings of a Button
 * @returns {string} the CSS background of the Button, null when it has none
 */
export function getBackground(settings) {
  const background = settings?.background;
  const colors = getBackgroundColors(settings);
  if (!colors.length) {
    return null;
  } else if (!background?.type || background.type === 'color' || colors.length < 2) {
    return colors[0];
  } else if (background.type === 'radial') {
    return `radial-gradient(circle at ${CENTERS.includes(background.center) ? background.center : 'center'}, ${colors[0]}, ${colors[1]})`;
  } else if (background.type === 'angular') {
    return `conic-gradient(from ${Number(background.startAngle) || 0}deg, ${colors[0]}, ${colors[1]})`;
  } else {
    const angle = Number.isInteger(background.angle) ? background.angle : DEFAULT_ANGLE;
    return `linear-gradient(${angle}deg, ${colors[0]}, ${colors[1]})`;
  }
}

/**
 * @param {object} settings the settings of a Button
 * @returns {string} the color of its label and of its icon
 */
export function getTextColor(settings) {
  return settings?.textColor || getDefaultTextColor(settings?.style || 'primary');
}

/**
 * @param {object} settings the settings of a Button
 * @returns {object} the CSS properties of the Button
 */
export function getButtonStyle(settings) {
  const radius = settings?.radius || {};
  const corner = name => `${Number.isInteger(radius[name]) ? radius[name] : DEFAULT_RADIUS}px`;
  const textColor = getTextColor(settings);
  const style = {
    color: textColor,
    'border-radius': `${corner('topLeft')} ${corner('topRight')} ${corner('bottomRight')} ${corner('bottomLeft')}`,
    border: settings?.style === 'outline' ? `1px solid ${textColor}` : '1px solid transparent',
  };
  const background = getBackground(settings);
  if (background) {
    style.background = background;
  }
  return style;
}

/**
 * @param {object} settings the settings a drawer edited
 * @returns {object} the settings to store: the values of the chosen action, background kind and icon position only
 */
export function toStoredSettings(settings) {
  const stored = {
    label: settings.label,
    action: 'link',
    url: settings.url || null,
    sameTab: !!settings.sameTab,
    style: settings.style,
    textColor: settings.textColor || null,
    radius: settings.radius,
    alignment: settings.alignment,
  };
  const background = settings.background || {};
  if (background.type === 'linear') {
    stored.background = {type: 'linear', from: background.from, to: background.to, angle: background.angle};
  } else if (background.type === 'radial') {
    stored.background = {type: 'radial', from: background.from, to: background.to, center: background.center};
  } else if (background.type === 'angular') {
    stored.background = {type: 'angular', from: background.from, to: background.to, startAngle: background.startAngle};
  } else if (background.color) {
    stored.background = {type: 'color', color: background.color};
  }
  const icon = settings.icon || {};
  if (icon.position === 'before' || icon.position === 'after') {
    stored.icon = {position: icon.position, name: icon.name || DEFAULT_ICON, size: icon.size || DEFAULT_ICON_SIZE};
  } else {
    stored.icon = {position: 'none'};
  }
  return stored;
}

/**
 * @param {object} settings the settings as stored, with every language of each text
 * @param {string} defaultLanguage the platform's default language
 * @returns {object} the settings a drawer edits, each value set
 */
export function toEditedSettings(settings, defaultLanguage) {
  const style = STYLES.includes(settings?.style) ? settings.style : 'primary';
  const label = {...(settings?.label || {})};
  if (!label[defaultLanguage]) {
    label[defaultLanguage] = Object.values(label).find(Boolean) || '';
  }
  const background = settings?.background || {};
  const primaryColor = getPrimaryColor();
  const radius = settings?.radius || {};
  const icon = settings?.icon || {};
  const corner = name => (Number.isInteger(radius[name]) ? radius[name] : DEFAULT_RADIUS);
  return {
    label,
    action: 'link',
    url: settings?.url || '',
    sameTab: !!settings?.sameTab,
    style,
    background: {
      type: BACKGROUND_TYPES.includes(background.type) ? background.type : 'color',
      color: background.color || getDefaultBackgroundColor(style) || primaryColor,
      from: background.from || primaryColor,
      to: background.to || DARK_TEXT_COLOR,
      angle: Number.isInteger(background.angle) ? background.angle : DEFAULT_ANGLE,
      center: CENTERS.includes(background.center) ? background.center : 'center',
      startAngle: Number.isInteger(background.startAngle) ? background.startAngle : 0,
    },
    textColor: settings?.textColor || getDefaultTextColor(style),
    radius: {
      topLeft: corner('topLeft'),
      topRight: corner('topRight'),
      bottomRight: corner('bottomRight'),
      bottomLeft: corner('bottomLeft'),
    },
    icon: {
      position: ICON_POSITIONS.includes(icon.position) ? icon.position : 'none',
      name: icon.name || DEFAULT_ICON,
      size: Number.isInteger(icon.size) ? icon.size : DEFAULT_ICON_SIZE,
    },
    alignment: ALIGNMENTS.includes(settings?.alignment) ? settings.alignment : 'left',
  };
}
