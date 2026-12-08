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

import {DARK_TEXT_COLOR, LIGHT_TEXT_COLOR, getPrimaryColor, resolveColor} from '../../common/js/BlockColors.js';
import {newId, toStoredText} from '../../common/js/BlockTexts.js';

export {ALLOWED_LINK, ANCHOR_PATTERN, MAX_ANCHOR_LENGTH, getImageUrl, getText, toAnchor} from '../../common/js/BlockTexts.js';

// The bounds of TabsBlockTypePlugin
export const MAX_TABS = 12;
export const MAX_NAME_LENGTH = 100;
export const MAX_CONTENT_LENGTH = 20000;
export const MAX_CAPTION_LENGTH = 300;
export const MAX_LINK_LABEL_LENGTH = 50;
export const MAX_ALT_TEXT_LENGTH = 250;
export const TAB_POSITIONS = ['top', 'left'];
// Seconds, as the block stores them
export const TIMES_PER_TAB = ['3', '5', '8'];
export const MEDIA = ['none', 'image'];
export const MEDIA_POSITIONS = ['left', 'right'];
// The widest a tab's image is stored: half a full-width section of a wide page, on a high-density screen, as the
// Cards Grid sizes its own (EXO-88453: what is stored is what the visitor sees)
export const IMAGE_MAX_WIDTH = 2560;
// The line under a tab in a row, along its start edge in a column, which its progress fills
export const TRACK_COLOR = 'var(--allPagesGreyColorLighten1, #e1e8ee)';
// What the tabs are painted over: the site's base background, then the application's own background
export const BACKDROP = ['var(--allPagesBaseBackground, #ffffff)', 'var(--appBackgroundColor, var(--allPagesAppBackgroundColor, #ffffff))'];

// The settings a new Tabs shows until its editor changes them
export const DEFAULTS = {
  tabPosition: 'top',
  autoplay: false,
  timePerTab: '5',
  showProgress: true,
};

export const TAB_DEFAULTS = {
  media: 'none',
  mediaPosition: 'right',
};

const TEXTS = ['name', 'content', 'caption', 'captionLinkLabel'];

/**
 * @param {object} settings the stored settings, with every language of each text
 * @returns {object} the settings the drawer edits: the defaults where none is stored
 */
export function toEditedSettings(settings) {
  const edited = {...DEFAULTS, ...JSON.parse(JSON.stringify(settings || {}))};
  Object.keys(DEFAULTS).forEach(key => edited[key] = edited[key] ?? DEFAULTS[key]);
  edited.tabs = (edited.tabs || []).map(toEditedTab);
  return edited;
}

/**
 * @param {object} tab a stored tab, or nothing for a new one
 * @returns {object} the tab the tab drawer edits; a new one gets its id, so that the list can tell it from the others
 */
export function toEditedTab(tab) {
  const edited = {...TAB_DEFAULTS, ...JSON.parse(JSON.stringify(tab || {}))};
  Object.keys(TAB_DEFAULTS).forEach(key => edited[key] = edited[key] || TAB_DEFAULTS[key]);
  edited.id = edited.id || newId();
  TEXTS.forEach(text => edited[text] = edited[text] || {});
  edited.activeColor = edited.activeColor || null;
  edited.image = edited.image || null;
  edited.captionLinkUrl = edited.captionLinkUrl || '';
  edited.anchor = edited.anchor || '';
  return edited;
}

/**
 * @param {object} settings the edited settings
 * @returns {object} the settings to store: no empty text, color, link or anchor; no image for a tab with no media
 */
export function toStoredSettings(settings) {
  return {
    tabPosition: settings.tabPosition,
    autoplay: !!settings.autoplay,
    timePerTab: settings.timePerTab,
    showProgress: !!settings.showProgress,
    tabs: (settings.tabs || []).map(toStoredTab),
  };
}

function toStoredTab(tab) {
  const stored = {id: tab.id};
  TEXTS.forEach(text => stored[text] = toStoredText(tab[text]));
  stored.activeColor = tab.activeColor || null;
  stored.media = tab.media;
  stored.mediaPosition = tab.mediaPosition;
  // A tab keeps its image only while it shows one: an image the editor turned off is deleted with the save
  if (tab.media === 'image' && (tab.image?.fileId || tab.image?.uploadId)) {
    stored.image = tab.image.uploadId ? {uploadId: tab.image.uploadId} : {fileId: tab.image.fileId};
    if (tab.image.altText?.trim()) {
      stored.image.altText = tab.image.altText.trim();
    }
  } else {
    stored.image = null;
  }
  stored.captionLinkUrl = tab.captionLinkUrl?.trim() || null;
  stored.anchor = tab.anchor?.trim() || null;
  return stored;
}

/**
 * @param {object} settings the settings as read, each text in one language
 * @returns {Array} the tabs a visitor sees: a tab with no name would be a tab with no label
 */
export function getVisibleTabs(settings) {
  return (settings?.tabs || []).filter(tab => tab.name?.trim?.());
}

/**
 * @param {object} tab a tab
 * @returns {string} its color when selected, of its marker and its progress line: its own, else the site's primary one
 */
export function getActiveColor(tab) {
  return tab?.activeColor || getPrimaryColor() || DARK_TEXT_COLOR;
}

/**
 * @param {object} tab a tab as read
 * @returns {boolean} whether it shows an image
 */
export function hasImage(tab) {
  return tab?.media === 'image' && !!tab.image?.fileId;
}

/**
 * @param {string} url a caption link
 * @returns {string} the target of the link: an address of the site opens in the same tab
 */
export function getLinkTarget(url) {
  return url?.startsWith?.('#') || url?.startsWith?.('/') ? '_self' : '_blank';
}

/**
 * @param {Element} element an element of the application, the page's root when none
 * @returns {string} the color behind the tabs' names, as a hex color
 */
export function getBackgroundColor(element) {
  return resolveColor(BACKDROP, element) || LIGHT_TEXT_COLOR;
}

/**
 * @param {object} tab the selected tab
 * @param {boolean} vertical whether the tabs are a column
 * @param {boolean} progressShown whether a progress line shows under the tabs
 * @param {boolean} rtl whether the page is written right to left
 * @returns {object} the style of the selected tab: its color, and with no progress line a line in that color
 */
export function getSelectedTabStyle(tab, vertical, progressShown, rtl) {
  const color = getActiveColor(tab);
  if (progressShown) {
    return {color};
  }
  return vertical
    ? {color, boxShadow: `inset ${rtl ? '-' : ''}3px 0 0 ${color}`}
    : {color, boxShadow: `inset 0 -3px 0 ${color}`};
}

/**
 * @param {boolean} vertical whether the tabs are a column
 * @returns {object} the style of a tab's progress track
 */
export function getTrackStyle(vertical) {
  return vertical
    ? {top: 0, bottom: 0, insetInlineStart: 0, width: '3px', backgroundColor: TRACK_COLOR}
    : {left: 0, right: 0, bottom: 0, height: '3px', backgroundColor: TRACK_COLOR};
}

/**
 * @param {object} tab a tab
 * @param {boolean} vertical whether the tabs are a column
 * @param {number} progress the part of its time the tab has played, from 0 to 1
 * @returns {object} the style of the part of its track the progress fills, in the tab's color
 */
export function getProgressStyle(tab, vertical, progress) {
  const size = `${progress * 100}%`;
  const backgroundColor = getActiveColor(tab);
  return vertical ? {width: '100%', height: size, backgroundColor} : {height: '100%', width: size, backgroundColor};
}
