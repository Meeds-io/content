/*
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */
export function getItems(applicationId, pageRef, lang) {
  const params = new URLSearchParams();
  params.set('pageRef', pageRef || '');
  if (lang) {
    params.set('lang', lang);
  }
  return fetch(`/content/rest/activity-lists/${encodeURIComponent(applicationId)}/items?${params.toString()}`, {
    method: 'GET',
    credentials: 'include',
  }).then(resp => {
    if (resp?.ok) {
      return resp.json();
    } else if (resp?.status === 404) {
      return null;
    } else {
      throw new Error('Error getting the Activity List items');
    }
  });
}

export function saveSettings(saveSettingsURL, settings) {
  const formData = new FormData();
  Object.keys(settings || {}).forEach(name => formData.append(name, settings[name]));
  return fetch(saveSettingsURL.replaceAll('&amp;', '&'), {
    method: 'POST',
    credentials: 'include',
    headers: {
      'Content-Type': 'application/x-www-form-urlencoded',
    },
    body: new URLSearchParams(formData).toString(),
  }).then(resp => {
    if (!resp?.ok) {
      throw new Error('Error saving the Activity List settings');
    }
  });
}

export function searchContentLinks(objectType, query) {
  const params = new URLSearchParams();
  params.set('query', query || '');
  params.set('offset', '0');
  params.set('limit', '10');
  return fetch(`/social/rest/contentLinks/${objectType}/search?${params.toString()}`, {
    method: 'GET',
    credentials: 'include',
  }).then(resp => (resp?.ok ? resp.json() : []));
}

export function getContentLink(objectType, objectId) {
  return fetch(`/social/rest/contentLinks/link/${objectType}/${encodeURIComponent(objectId)}`, {
    method: 'GET',
    credentials: 'include',
  }).then(resp => (resp?.ok ? resp.json() : null));
}

export function getTargets(administrator) {
  // A platform administrator is offered every news target, any other editor
  // those they may publish to; the server checks it again on save
  return fetch(administrator ? '/content/rest/targeting' : '/content/rest/targeting/allowed', {
    method: 'GET',
    credentials: 'include',
  }).then(resp => (resp?.ok ? resp.json() : []));
}
