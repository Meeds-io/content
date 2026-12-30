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
import {
  DARK_TEXT_COLOR,
  LIGHT_TEXT_COLOR,
  getContrast,
  getPrimaryColor,
  getThemeColor,
} from '../../common/js/BlockColors.js';

import {DOCUMENTS_SOURCE, SOURCES as VIDEO_SOURCES} from '../../video/js/VideoStyle.js';

export {DARK_TEXT_COLOR, FALLBACK_PRIMARY_COLOR, LIGHT_TEXT_COLOR, getPrimaryColor} from '../../common/js/BlockColors.js';

export {MAX_ALT_TEXT_LENGTH, getImageUrl} from '../../common/js/BlockImages.js';

export const STYLES = ['primary', 'secondary', 'outline', 'text'];
export const BACKGROUND_TYPES = ['color', 'linear', 'radial', 'angular'];
export const CENTERS = ['center', 'top', 'bottom'];
export const ALIGNMENTS = ['left', 'center', 'right'];
export const ICON_POSITIONS = ['none', 'before', 'after'];
// What a press does: open the link, or play the video in a popup
export const ACTIONS = ['link', 'video'];
export const DIRECTIONS = [
  {name: 'leftToRight', angle: 90},
  {name: 'topToBottom', angle: 180},
  {name: 'diagonal', angle: 135},
];

export const DEFAULT_ICON = 'fas fa-arrow-right';
export const DEFAULT_ICON_SIZE = 16;
// The images a Button shows instead of an icon: the types a block keeps, and the largest file, in kilobytes
export const IMAGE_TYPES = ['image/png', 'image/jpeg', 'image/gif', 'image/webp', 'image/svg+xml'];
export const MAX_IMAGE_SIZE = 10;
// The icon a Button that plays a video gets before its label
export const PLAY_ICON = 'fas fa-play';
export const DEFAULT_ANGLE = 90;
export const FALLBACK_SECONDARY_COLOR = '#E1E8EE';

/**
 * @param {object} icon the icon of a Button
 * @returns {boolean} true when it is an uploaded image, not an icon of the library
 */
export function hasIconImage(icon) {
  return !!(icon?.image?.fileId || icon?.image?.uploadId);
}

/**
 * @returns {string} the secondary color of the site's branding, as a hex color
 */
export function getSecondaryColor() {
  return getThemeColor('--allPagesSecondaryColor', FALLBACK_SECONDARY_COLOR);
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
 * @returns {string} the background color the style has when none is set, read from the site's branding;
 *          null for a style with no background
 */
export function getDefaultBackgroundColor(style) {
  if (style === 'secondary') {
    return getSecondaryColor();
  } else if (style === 'outline' || style === 'text') {
    return null;
  } else {
    return getPrimaryColor();
  }
}

/**
 * @param {string} style the style of a Button
 * @returns {string} the text color the style has when none is set: the site's primary color on a style with
 *          no background, else the more readable of a light and a dark text on the style's background
 */
export function getDefaultTextColor(style) {
  const background = getDefaultBackgroundColor(style);
  if (!background) {
    return getPrimaryColor();
  }
  return (getContrast(LIGHT_TEXT_COLOR, background) || 0) >= (getContrast(DARK_TEXT_COLOR, background) || 0)
    ? LIGHT_TEXT_COLOR
    : DARK_TEXT_COLOR;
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
    return getGradientColors(background);
  }
}

/**
 * @param {object} background the background of a Button
 * @returns {Array} the two colors of its gradient, a missing one replaced by the gradient's own default
 */
export function getGradientColors(background) {
  return [background?.from || getPrimaryColor(), background?.to || DARK_TEXT_COLOR];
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
 * @returns {string} the color of its label and of its icon: the one chosen, else the more readable of a light
 *          and a dark text on the background the Button has of its own, else the one of its style
 */
export function getTextColor(settings) {
  if (settings?.textColor) {
    return settings.textColor;
  }
  const style = settings?.style || 'primary';
  const colors = settings?.background ? getBackgroundColors(settings) : [];
  if (!colors.length) {
    return getDefaultTextColor(style);
  }
  const comparable = colors.filter(color => getContrast(LIGHT_TEXT_COLOR, color) !== null);
  if (!comparable.length) {
    // A background too transparent to be compared: the text keeps the color of its style
    return getDefaultTextColor(style);
  }
  // Against a gradient, the color that stays the most readable on the colors that can be compared
  const readability = textColor => Math.min(...comparable.map(color => getContrast(textColor, color)));
  return readability(LIGHT_TEXT_COLOR) >= readability(DARK_TEXT_COLOR) ? LIGHT_TEXT_COLOR : DARK_TEXT_COLOR;
}

/**
 * @param {object} settings the settings of a Button
 * @returns {object} the CSS properties of the Button
 */
export function getButtonStyle(settings) {
  const radius = settings?.radius;
  const textColor = getTextColor(settings);
  const style = {
    color: textColor,
    // A corner with no radius of its own has the one of the site's theme
    'border-radius': ['topLeft', 'topRight', 'bottomRight', 'bottomLeft']
      .map(corner => (Number.isInteger(radius?.[corner]) ? `${radius[corner]}px` : 'var(--allPagesBorderRadius, 4px)'))
      .join(' '),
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
 * @returns {object} the settings to store: the values of the chosen action, background kind and icon position only.
 *          A color nobody picked is not stored: the Button then follows its style, its background and the site's
 *          branding.
 */
export function toStoredSettings(settings) {
  const playsVideo = settings.action === 'video';
  const video = settings.video || {};
  const stored = {
    label: settings.label,
    action: playsVideo ? 'video' : 'link',
    url: playsVideo ? null : (settings.url || null),
    sameTab: !playsVideo && !!settings.sameTab,
    // The video of the chosen source only, as the Video app stores it
    video: playsVideo ? {
      source: video.source,
      url: video.source === 'url' ? (video.url?.trim() || null) : null,
      video: video.source === 'upload' ? (video.video || null) : null,
      document: video.source === DOCUMENTS_SOURCE ? (video.document || null) : null,
    } : null,
    style: settings.style,
    textColor: settings.textColor || null,
    radius: settings.radius || null,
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
    stored.icon = {position: icon.position, size: icon.size || DEFAULT_ICON_SIZE};
    if (hasIconImage(icon)) {
      stored.icon.image = icon.image.uploadId ? {uploadId: icon.image.uploadId} : {fileId: icon.image.fileId};
      stored.icon.imageAltText = icon.imageAltText || null;
    } else {
      stored.icon.name = icon.name || DEFAULT_ICON;
    }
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
  const radius = settings?.radius;
  const icon = settings?.icon || {};
  const video = settings?.video || {};
  return {
    label,
    action: ACTIONS.includes(settings?.action) ? settings.action : 'link',
    url: settings?.url || '',
    sameTab: !!settings?.sameTab,
    video: {
      source: VIDEO_SOURCES.includes(video.source) ? video.source : 'url',
      url: video.url || '',
      video: video.video || null,
      document: video.document || null,
    },
    style,
    background: {
      type: BACKGROUND_TYPES.includes(background.type) ? background.type : 'color',
      // Empty until a color is picked: the field then shows the style's own, which is not stored
      color: background.color || null,
      from: getGradientColors(background)[0],
      to: getGradientColors(background)[1],
      angle: Number.isInteger(background.angle) ? background.angle : DEFAULT_ANGLE,
      center: CENTERS.includes(background.center) ? background.center : 'center',
      startAngle: Number.isInteger(background.startAngle) ? background.startAngle : 0,
    },
    textColor: settings?.textColor || null,
    radius: radius ? {...radius} : null,
    icon: {
      position: ICON_POSITIONS.includes(icon.position) ? icon.position : 'none',
      name: icon.name || DEFAULT_ICON,
      image: icon.image || null,
      // The field of an image's text sets the default language when it shows, which is no change of the editor
      imageAltText: hasIconImage(icon) ? {[defaultLanguage]: '', ...(icon.imageAltText || {})} : {},
      size: Number.isInteger(icon.size) ? icon.size : DEFAULT_ICON_SIZE,
    },
    alignment: ALIGNMENTS.includes(settings?.alignment) ? settings.alignment : 'left',
  };
}
