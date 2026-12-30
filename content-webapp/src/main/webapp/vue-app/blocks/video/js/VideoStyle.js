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
// What the Video application and its settings drawer share: the choices, and how a video is read and played

import {getImageUrl} from '../../common/js/BlockImages.js';

export {IMAGE_MAX_WIDTH, MAX_ALT_TEXT_LENGTH, getImageUrl, isOverUploadLimit} from '../../common/js/BlockImages.js';

export const SOURCES = ['url', 'documents', 'upload'];
// The source an application of the platform that holds documents contributes: it is offered where one does
export const DOCUMENTS_SOURCE = 'documents';
// The service a video of the documents is read from, and the identifier it reads it by
export const DOCUMENT_SERVICE = 'v1/documents/content';
export const DOCUMENT_ID = /^[A-Za-z0-9-]{1,64}$/;
export const SOURCE_EXTENSION_APP = 'content-block-video';
export const SOURCE_EXTENSION_TYPE = 'source';
// What the name of a module that contributes a source holds: the drawer requires each of them by it
export const SOURCE_EXTENSION_MODULE = 'ContentBlockVideoSourceExtension';
// Each format with the name its class is built from: a class holds no colon
export const FORMATS = [
  {value: '16:9', name: 'landscape', ratio: 16 / 9},
  {value: '4:3', name: 'standard', ratio: 4 / 3},
  {value: '1:1', name: 'square', ratio: 1},
  {value: '9:16', name: 'portrait', ratio: 9 / 16},
];
export const DEFAULT_FORMAT = '16:9';
// What the cookie consent of a site knows the videos of other sites by (consent-embedded-contents.json)
export const CONSENT_ITEM = 'embed-video';
// The types an uploaded video is accepted in (ContentBlockVideoUtils)
export const VIDEO_TYPES = ['video/mp4', 'video/webm'];
export const VIDEO_URL = /^https?:\/\/[^\s/]\S*$/i;
export const MAX_URL_LENGTH = 2000;

/**
 * @param {string} format a format of the settings
 * @returns {number} its width divided by its height, the first format's for an unknown one
 */
export function getAspectRatio(format) {
  return (FORMATS.find(item => item.value === format) || FORMATS[0]).ratio;
}

/**
 * @param {string} name the block name
 * @param {string} fileId the file id of the video of the block
 * @returns {string} the address the video is read from, by byte ranges
 */
export function getVideoUrl(name, fileId) {
  return getImageUrl(name, fileId);
}

/**
 * @param {object} settings the settings of a Video
 * @returns {boolean} whether it has a video to play
 */
export function hasVideo(settings) {
  if (settings?.source === 'upload') {
    return !!settings?.video?.fileId;
  } else if (settings?.source === DOCUMENTS_SOURCE) {
    return !!getDocumentUrl(settings);
  }
  return !!settings?.url && VIDEO_URL.test(settings.url);
}

/**
 * @param {object} settings the settings of a Video
 * @returns {boolean} whether a cover image is stored for it
 */
export function hasCover(settings) {
  return !!settings?.cover?.fileId;
}

/**
 * @param {object} settings the settings of a Video
 * @returns {string} the path its document is read from, null when it is not a file of the service that serves the
 *          documents of this platform (VideoBlockTypePlugin)
 */
export function getDocumentUrl(settings) {
  const url = settings?.document?.url;
  const service = `${eXo.env.portal.context}/${eXo.env.portal.rest}/${DOCUMENT_SERVICE}/`;
  return typeof url === 'string' && url.startsWith(service) && DOCUMENT_ID.test(url.substring(service.length)) ? url : null;
}

/**
 * @returns {object} what the platform contributes to choose a video in its documents: {id: 'documents', pick}, pick
 *          resolving with the {url, name} of the chosen video or null; null when no application contributes it
 */
export function getDocumentsSource() {
  // The registry is a dependency of the application's modules, not a property of the page
  const registry = typeof extensionRegistry === 'undefined' ? null : extensionRegistry;
  return registry?.loadExtensions?.(SOURCE_EXTENSION_APP, SOURCE_EXTENSION_TYPE)
    ?.find?.(extension => extension?.id === DOCUMENTS_SOURCE && typeof extension.pick === 'function') || null;
}

/**
 * @param {string} url the address of a video
 * @returns {string} the address of the player of the video's platform, which plays at once; null when the address is
 *          not a video of a platform this site may embed: it is then read as a video file
 */
export function getPlayerUrl(url) {
  const playerUrl = window.eXo?.videoEmbed?.getPlayerUrl?.(url);
  if (!playerUrl) {
    return null;
  }
  const parsedUrl = new URL(playerUrl);
  parsedUrl.searchParams.set('autoplay', '1');
  return parsedUrl.toString();
}

/**
 * @param {object} settings the stored settings
 * @returns {object} the settings the drawer edits, each with a value
 */
export function toEditedSettings(settings) {
  return {
    source: SOURCES.includes(settings?.source) ? settings.source : 'url',
    url: settings?.url || '',
    video: settings?.video || null,
    document: settings?.document || null,
    cover: settings?.cover || null,
    format: FORMATS.some(format => format.value === settings?.format) ? settings.format : DEFAULT_FORMAT,
  };
}

/**
 * @param {object} settings the settings the drawer edits
 * @returns {object} the settings to store: the video of the chosen source only
 */
export function toStoredSettings(settings) {
  const cover = settings.cover && {...settings.cover, altText: settings.cover.altText?.trim() || null};
  return {
    source: settings.source,
    url: settings.source === 'url' ? (settings.url?.trim() || null) : null,
    video: settings.source === 'upload' ? (settings.video || null) : null,
    document: settings.source === DOCUMENTS_SOURCE ? (settings.document || null) : null,
    cover: cover || null,
    format: settings.format,
  };
}
