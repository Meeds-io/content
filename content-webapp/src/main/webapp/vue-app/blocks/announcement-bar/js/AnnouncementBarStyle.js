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
  MIN_CONTRAST,
  getContrast,
  getPrimaryColor,
  getReadableTextColor,
} from '../../common/js/BlockColors.js';
import {toStoredText} from '../../common/js/BlockTexts.js';

/**
 * @param {object} settings the settings of an Announcement Bar
 * @returns {string} the color behind the message: the one chosen, else the site's primary color
 */
export function getBackgroundColor(settings) {
  return settings?.backgroundColor || getPrimaryColor();
}

/**
 * @param {object} settings the settings of an Announcement Bar
 * @returns {string} the color of the message: the one chosen, else the more readable of a light and a dark text
 */
export function getTextColor(settings) {
  return settings?.textColor || getReadableTextColor(getBackgroundColor(settings));
}

/**
 * @param {object} settings the settings of an Announcement Bar
 * @returns {string} the color behind the badge: the one chosen, else the message's, which shows on the bar
 */
export function getBadgeColor(settings) {
  return settings?.badgeColor || getTextColor(settings);
}

/**
 * @param {object} settings the settings of an Announcement Bar
 * @returns {string} the color of the link: the badge's when it can be read on the bar, else the site's primary color
 *          when it can, else the message's
 */
export function getLinkColor(settings) {
  const backgroundColor = getBackgroundColor(settings);
  return [settings?.badgeColor, getPrimaryColor()]
    .find(color => (getContrast(color, backgroundColor) || 0) >= MIN_CONTRAST)
    || getTextColor(settings);
}

/**
 * @param {object} settings the settings of an Announcement Bar
 * @returns {object} the CSS properties of its badge
 */
export function getBadgeStyle(settings) {
  const badgeColor = getBadgeColor(settings);
  return {
    'background-color': badgeColor,
    color: getReadableTextColor(badgeColor),
    'border-radius': '16px',
    'font-size': '12px',
    'line-height': '18px',
    'white-space': 'nowrap',
  };
}

/**
 * @param {object} settings the settings a drawer edited
 * @returns {object} the settings to store. A color nobody picked is not stored: the bar then follows the site's branding
 */
export function toStoredSettings(settings) {
  return {
    badge: toStoredText(settings.badge),
    badgeColor: settings.badgeColor || null,
    message: toStoredText(settings.message),
    linkLabel: toStoredText(settings.linkLabel),
    url: settings.url?.trim() || null,
    sameTab: !!settings.sameTab,
    backgroundColor: settings.backgroundColor || null,
    textColor: settings.textColor || null,
    closable: !!settings.closable,
  };
}

/**
 * @param {object} settings the settings as stored, with every language of each text
 * @param {string} defaultLanguage the platform's default language
 * @returns {object} the settings a drawer edits, each value set
 */
export function toEditedSettings(settings, defaultLanguage) {
  return {
    badge: toEditedText(settings?.badge, defaultLanguage),
    badgeColor: settings?.badgeColor || null,
    message: toEditedText(settings?.message, defaultLanguage),
    linkLabel: toEditedText(settings?.linkLabel, defaultLanguage),
    url: settings?.url || '',
    sameTab: !!settings?.sameTab,
    backgroundColor: settings?.backgroundColor || null,
    textColor: settings?.textColor || null,
    closable: !!settings?.closable,
  };
}

function toEditedText(texts, defaultLanguage) {
  const text = {...(texts || {})};
  if (!text[defaultLanguage]) {
    text[defaultLanguage] = Object.values(text).find(Boolean) || '';
  }
  return text;
}
