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
export function getBlock(name, lang) {
  return fetch(`/content/rest/blocks/${encodeURIComponent(name)}?lang=${encodeURIComponent(lang || '')}`, {
    method: 'GET',
    credentials: 'include',
  }).then(resp => {
    if (resp?.ok) {
      return resp.json();
    } else if (resp?.status === 404) {
      return null;
    } else {
      throw new Error('Error retrieving block');
    }
  });
}

export function getBlockForEdit(name) {
  return fetch(`/content/rest/blocks/${encodeURIComponent(name)}?edit=true`, {
    method: 'GET',
    credentials: 'include',
  }).then(resp => {
    if (resp?.ok) {
      return resp.json();
    } else {
      throw new Error('Error retrieving block');
    }
  });
}

/**
 * @param {string} name the name of a cookie consent
 * @returns {Promise<object>} its site and the embedded contents its categories can cover, for a user who may edit it
 */
export function getConsentItems(name) {
  return fetch(`/content/rest/blocks/${encodeURIComponent(name)}/consentItems`, {
    method: 'GET',
    credentials: 'include',
  }).then(resp => {
    if (resp?.ok) {
      return resp.json();
    } else {
      throw new Error('Error retrieving what the cookie consent can cover');
    }
  });
}

export function saveBlock(name, settings) {
  return fetch(`/content/rest/blocks/${encodeURIComponent(name)}`, {
    method: 'PUT',
    credentials: 'include',
    headers: {
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({settings}),
  }).then(resp => {
    if (resp?.ok) {
      return resp.json();
    } else if (resp?.status === 400 || resp?.status === 409) {
      // The body is the message code of the refused value, or of a save of the block in progress
      return resp.text().then(code => {
        throw new Error(code);
      });
    } else {
      throw new Error('Error saving block');
    }
  });
}
