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

export const DISPLAYS = ['grid', 'carousel'];
export const CARDS_PER_ROW = [2, 3, 4];
export const IMAGE_FITS = ['cover', 'contain'];
export const CLICKABLE = ['card', 'button'];
export const MAX_CARDS = 24;
export const MAX_ALT_TEXT_LENGTH = 250;
// The widest a card image is stored: a card two per row in a full-width section of a wide page, on a
// high-density screen, as the Image application sizes its own (twice its widest format). An image stored
// narrower stays so until it is uploaded again.
export const IMAGE_MAX_WIDTH = 2560;
// The surface of a card: the platform's tinted card surface, on the application's color or the site's base background
export const CARD_BACKGROUND = 'var(--tintedSurfaceBackgroundColor, var(--allPagesBaseBackground, #ffffff))';
// What a card is painted over: the site's base background, then the application's own background
export const CARD_BACKDROP = ['var(--allPagesBaseBackground, #ffffff)', 'var(--appBackgroundColor, var(--allPagesAppBackgroundColor, #ffffff))'];
// The color of a card's texts when no label color is set: the platform's text color
export const CARD_TEXT_COLOR = 'var(--appTextColor, var(--allPagesBaseTextColor, #20282c))';

// The settings a new Cards Grid shows until its editor changes them
export const DEFAULTS = {
  display: 'grid',
  cardsPerRow: 3,
  imageFit: 'cover',
  clickable: 'card',
  shadow: true,
};

const TEXTS = ['topic', 'name', 'subtitle', 'buttonLabel'];

/**
 * @param {object} settings the stored settings, with every language of each text
 * @returns {object} the settings the drawer edits: the defaults where none is stored
 */
export function toEditedSettings(settings) {
  const edited = {...DEFAULTS, ...JSON.parse(JSON.stringify(settings || {}))};
  edited.cards = (edited.cards || []).map(toEditedCard);
  return edited;
}

/**
 * @param {object} card a stored card, or nothing for a new one
 * @returns {object} the card the card drawer edits
 */
export function toEditedCard(card) {
  const edited = JSON.parse(JSON.stringify(card || {}));
  TEXTS.forEach(text => edited[text] = edited[text] || {});
  edited.image = edited.image || null;
  edited.imageIcon = edited.image ? null : (edited.imageIcon || null);
  edited.sameTab = !!edited.sameTab;
  return edited;
}

/**
 * @param {object} settings the edited settings
 * @returns {object} the settings to store: no empty text, link or color
 */
export function toStoredSettings(settings) {
  const stored = {
    display: settings.display,
    cardsPerRow: settings.cardsPerRow,
    imageFit: settings.imageFit,
    labelColor: settings.labelColor || null,
    clickable: settings.clickable,
    shadow: !!settings.shadow,
    radius: settings.radius || null,
    cards: (settings.cards || []).map(toStoredCard),
  };
  return stored;
}

function toStoredCard(card) {
  const stored = {};
  if (card.id) {
    stored.id = card.id;
  }
  if (card.image?.fileId || card.image?.uploadId) {
    stored.image = card.image.uploadId ? {uploadId: card.image.uploadId} : {fileId: card.image.fileId};
    if (card.image.altText?.trim()) {
      stored.image.altText = card.image.altText.trim();
    }
  }
  // A card's image is an uploaded image or an icon of the library, the uploaded one first
  stored.imageIcon = stored.image ? null : (card.imageIcon || null);
  stored.badgeIcon = card.badgeIcon || null;
  stored.accentColor = card.accentColor || null;
  TEXTS.forEach(text => {
    const values = Object.fromEntries(Object.entries(card[text] || {}).filter(([, value]) => value?.trim()));
    stored[text] = Object.keys(values).length ? values : null;
  });
  stored.url = card.url?.trim() || null;
  stored.sameTab = !!card.sameTab;
  return stored;
}

/**
 * @param {string} name the block name
 * @param {string} fileId the file id of an image of the block
 * @returns {string} the address the image is read from
 */
export function getImageUrl(name, fileId) {
  return `${eXo.env.portal.context}/${eXo.env.portal.rest}/v1/social/attachments/contentBlock/${encodeURIComponent(name)}/${fileId}`;
}

/**
 * @param {object} radius the radius of each corner, or nothing for the site's
 * @returns {string} the CSS border-radius of a card
 */
export function getRadius(radius) {
  // A corner with no radius of its own has the one of the site's theme
  return ['topLeft', 'topRight', 'bottomRight', 'bottomLeft']
    .map(corner => (Number.isInteger(radius?.[corner]) ? `${radius[corner]}px` : 'var(--allPagesBorderRadius, 4px)'))
    .join(' ');
}

/**
 * @param {object} card a card as read
 * @returns {string} the target of its link, or nothing
 */
export function getTarget(card) {
  return card?.sameTab || card?.url?.startsWith?.('#') ? '_self' : '_blank';
}

/**
 * @param {Element} element an element of the application, the page's root when none
 * @returns {string} the color of a card's surface there (CARD_BACKGROUND), as a hex color
 */
export function getCardBackgroundColor(element) {
  // The tint of a colored application is a color-mix(), which only the browser resolves, and may be translucent
  return resolveColor([...CARD_BACKDROP, CARD_BACKGROUND], element) || LIGHT_TEXT_COLOR;
}

/**
 * @param {string} accentColor the accent color of a card
 * @returns {string} the background of the area its image icon shows in: a tint of the accent color
 */
export function getImageIconTint(accentColor) {
  return `color-mix(in srgb, ${accentColor} 12%, transparent)`;
}

/**
 * @param {string} accentColor the accent color of a card
 * @param {Element} element an element of the application, the page's root when none
 * @returns {string} the color painted behind a card's image icon, as a hex color
 */
export function getImageIconBackgroundColor(accentColor, element) {
  return resolveColor([...CARD_BACKDROP, CARD_BACKGROUND, getImageIconTint(accentColor)], element) || LIGHT_TEXT_COLOR;
}

/**
 * @param {Element} element an element of the application, the page's root when none
 * @returns {string} the color the texts of a card have when no label color is set, as a hex color
 */
export function getDefaultLabelColor(element) {
  return resolveColor([CARD_TEXT_COLOR], element) || DARK_TEXT_COLOR;
}

/**
 * @param {object} card a card
 * @returns {string} the color of its badge and of its button: its accent color, else the site's primary one
 */
export function getAccentColor(card) {
  return card?.accentColor || getPrimaryColor();
}
