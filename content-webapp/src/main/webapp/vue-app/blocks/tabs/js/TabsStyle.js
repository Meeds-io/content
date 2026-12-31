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
import {getDeviceOrientation, isDeviceFormat} from '../../common/js/BlockImages.js';
import {newId, toStoredText} from '../../common/js/BlockTexts.js';
import {
  hasVideo as isPlayable,
  toEditedSettings as toEditedVideoSettings,
  toStoredSettings as toStoredVideoSettings,
} from '../../video/js/VideoStyle.js';

export {ANCHOR_PATTERN, MAX_ANCHOR_LENGTH, getText, toAnchor} from '../../common/js/BlockTexts.js';
export {IMAGE_MAX_WIDTH, MAX_ALT_TEXT_LENGTH, getImageUrl, isOverUploadLimit} from '../../common/js/BlockImages.js';

// The bounds of TabsBlockTypePlugin
export const MAX_TABS = 12;
export const MAX_NAME_LENGTH = 100;
export const MAX_CONTENT_LENGTH = 20000;
export const MAX_CAPTION_LENGTH = 300;
export const MAX_LINK_LABEL_LENGTH = 50;
export const TAB_POSITIONS = ['top', 'left'];
// Seconds, as the block stores them
export const TIMES_PER_TAB = ['3', '5', '8'];
export const MEDIA = ['none', 'image', 'video'];
export const MEDIA_POSITIONS = ['left', 'right'];
export const DEFAULT_FORMAT = 'custom';
// About the height of a device held vertically, in pixels: at the width of the media it would be taller than a window
export const VERTICAL_DEVICE_HEIGHT = 600;
// The line under a tab in a row, along its start edge in a column, which its progress fills
export const TRACK_COLOR = 'var(--allPagesGreyColor, #e1e8ee)';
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
  edited.frame = edited.frame || null;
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
  edited.format = edited.format || DEFAULT_FORMAT;
  // Kept with the image while the tab shows another media, until the save
  edited.orientation = edited.orientation || null;
  edited.video = withoutFormat(toEditedVideoSettings(edited.video));
  edited.captionLinkUrl = edited.captionLinkUrl || '';
  edited.captionLinkSameTab = !!edited.captionLinkSameTab;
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
    frame: settings.frame || null,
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
    stored.format = tab.format || DEFAULT_FORMAT;
    stored.orientation = getOrientation(tab);
  } else {
    stored.image = null;
    stored.format = null;
    stored.orientation = null;
  }
  // The same for its video: an uploaded one is deleted with the save that turns it off
  stored.video = tab.media === 'video' ? withoutFormat(toStoredVideoSettings(tab.video)) : null;
  stored.captionLinkUrl = tab.captionLinkUrl?.trim() || null;
  stored.captionLinkSameTab = !!tab.captionLinkSameTab;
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
 * @param {object} tab a tab of the stored settings
 * @returns {boolean} whether the tab shows a video that can be played
 */
export function hasVideo(tab) {
  return tab?.media === 'video' && isPlayable(tab.video);
}

/**
 * @param {object} tab a tab
 * @returns {boolean} whether its image shows in the screen of a device
 */
export function isDeviceImage(tab) {
  return tab?.media === 'image' && isDeviceFormat(tab.format);
}

/**
 * @param {object} tab a tab
 * @returns {string} the way the device of its image is held, horizontal when the tab does not hold the setting,
 *          nothing for a media outside a device
 */
export function getOrientation(tab) {
  return isDeviceImage(tab) ? getDeviceOrientation(tab.format, tab.orientation) : null;
}

/**
 * @param {object} settings the settings of the block
 * @param {object} tab a tab as read
 * @returns {boolean} whether its media shows in a frame or a device
 */
export function isFramed(settings, tab) {
  return isDeviceImage(tab) && hasImage(tab) || hasDecoration(settings?.frame) && (hasImage(tab) || hasVideo(tab));
}

// A frame with nothing but a device color shows nothing around a media outside a device
function hasDecoration(frame) {
  return !!frame && (!!frame.backgroundColor
    || !!frame.accentPosition && frame.accentPosition !== 'none'
    || ['radius', 'marginTop', 'marginRight', 'marginBottom', 'marginLeft'].some(size => frame[size] > 0));
}

/**
 * @param {object} settings the settings of the block
 * @param {object} tab a tab
 * @returns {object} the frame of its media: the one of the block, its accent in the color of the tab
 */
export function getFrame(settings, tab) {
  return {...settings?.frame, accentColor: getActiveColor(tab)};
}

/**
 * @param {object} video the settings of the Video app
 * @returns {object} the same with no format: the video of a tab is always 16:9
 */
function withoutFormat(video) {
  const tabVideo = {...video};
  delete tabVideo.format;
  return tabVideo;
}

/**
 * @param {object} tab a tab as read
 * @returns {string} the target of its caption link: the same tab when its editor chose it, or for an anchor
 */
export function getLinkTarget(tab) {
  return tab?.captionLinkSameTab || tab?.captionLinkUrl?.startsWith?.('#') ? '_self' : '_blank';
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
 * @returns {object} the style of the selected tab: its color, in a column a tint of it behind the name, and in a
 *          row with no progress line a line in that color
 */
export function getSelectedTabStyle(tab, vertical, progressShown) {
  const color = getActiveColor(tab);
  if (vertical) {
    return {color, backgroundColor: `color-mix(in srgb, ${color} 8%, transparent)`};
  }
  return progressShown ? {color} : {color, boxShadow: `inset 0 -2px 0 ${color}`};
}

/**
 * @param {boolean} vertical whether the tabs are a column
 * @returns {object} the style of a tab's progress track
 */
export function getTrackStyle(vertical) {
  return vertical
    ? {top: 0, bottom: 0, insetInlineStart: 0, width: '3px', backgroundColor: TRACK_COLOR}
    : {left: '4px', right: '4px', bottom: 0, height: '2px', backgroundColor: TRACK_COLOR};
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
