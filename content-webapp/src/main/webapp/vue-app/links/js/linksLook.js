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

// The settings of a list that make its look, as social's ItemLook.js names them
const LOOK_SETTINGS = [
  'style',
  'border',
  'radius',
  'color',
  'showIcon',
  'iconSize',
  'showName',
  'showDescription',
  'namePosition',
  'hoverEffect',
  'hAlign',
  'vAlign',
  'listInRow',
];

// What a list takes when it becomes a Column, whose alignment the drawer does not offer
export const COLUMN_ALIGNMENT = {hAlign: 'START', vAlign: 'CENTER'};

// The cards of a list of Cards saved before the looks
const OLDER_CARD_SIZE = 168;

// What a name or a description inside adds to a card
const NAMED_CARD_WIDTH = 130;
const NAME_HEIGHT = 28;

// The fill LinkStyleUtils.resolveLook gives a list saved before the looks, which picking a layout clears
const NO_FILL_COLOR = '#00000000';

export function isOlderCards(look) {
  return look.layout === 'CARDS' && look.style === 'FILLED' && look.color?.toUpperCase() === NO_FILL_COLOR;
}

// A picked layout starts from the branding's color, not from the fill of a list saved before the looks
export function withoutOlderFill(look) {
  return look.color?.toUpperCase() === NO_FILL_COLOR ? {...look, color: null} : look;
}

export function toLook(settings) {
  return {
    ...Object.fromEntries(LOOK_SETTINGS.map(key => [key, settings[key]])),
    layout: !settings.type || settings.type === 'CARD' ? 'CARDS' : settings.type,
    ownColors: !!settings.linkColors,
  };
}

// The settings of a whole look or of some of its values
export function toSettings({layout, ownColors, ...values}) {
  return {
    ...values,
    ...layout && {type: layout === 'CARDS' ? 'CARD' : layout},
    ...typeof ownColors === 'boolean' && {linkColors: ownColors},
  };
}

// The size in pixels of a card whose name is below it, or that has none: an older card keeps its size, the name below included
export function getCardSize(look, itemLook) {
  return look.olderCards ? OLDER_CARD_SIZE : itemLook.getItemSize(look);
}

// The width and the height in pixels of a card that holds its name
export function getNamedCardSize(look, itemLook) {
  if (look.olderCards) {
    return [OLDER_CARD_SIZE, OLDER_CARD_SIZE];
  }
  const size = getCardSize(look, itemLook);
  return look.showName || look.showDescription ? [Math.max(size, NAMED_CARD_WIDTH), size + NAME_HEIGHT] : [size, size];
}
