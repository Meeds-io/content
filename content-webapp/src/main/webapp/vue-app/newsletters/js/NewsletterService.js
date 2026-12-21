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
const BASE_URL = '/content/rest/newsletters';

/**
 * @param {Response} resp a refused answer
 * @returns {Promise} rejected with the answer's message code when it gives
 *          one (400, 409), else with its status
 */
function refuse(resp) {
  if (resp?.status === 400 || resp?.status === 409) {
    return resp.text().then(code => {
      throw new Error(code || String(resp.status));
    });
  }
  throw new Error(String(resp?.status || 0));
}

export function getNewsletters(status, offset, limit) {
  const params = new URLSearchParams({status, offset, limit}).toString();
  return fetch(`${BASE_URL}?${params}`, {credentials: 'include'})
    .then(resp => (resp?.ok ? resp.json() : refuse(resp)));
}

export function getNewsletter(id) {
  return fetch(`${BASE_URL}/${id}`, {credentials: 'include'})
    .then(resp => (resp?.ok ? resp.json() : refuse(resp)));
}

export function saveNewsletter(id, newsletter) {
  return fetch(id ? `${BASE_URL}/${id}` : BASE_URL, {
    method: id ? 'PUT' : 'POST',
    credentials: 'include',
    headers: {'Content-Type': 'application/json'},
    body: JSON.stringify(newsletter),
  }).then(resp => (resp?.ok ? resp.json() : refuse(resp)));
}

export function deleteNewsletter(id) {
  return fetch(`${BASE_URL}/${id}`, {
    method: 'DELETE',
    credentials: 'include',
  }).then(resp => resp?.ok || refuse(resp));
}

/**
 * @returns {Promise} the page templates offered for newsletters; read here
 *          rather than through layout's page template service, which comes
 *          with layout's shared editor components the page does not need
 */
export function getNewsletterTemplates() {
  return fetch('/layout/rest/page/templates?newsletter=true', {credentials: 'include'})
    .then(resp => (resp?.ok ? resp.json() : refuse(resp)));
}

/**
 * @param {number} id the newsletter
 * @param {number} templateId the page template its design is made from
 * @param {boolean} replace whether the manager confirmed that the design the newsletter has is replaced:
 *          without it, a newsletter that has a design is refused (409)
 * @returns {Promise} the newsletter
 */
export function pickTemplate(id, templateId, replace) {
  return fetch(`${BASE_URL}/${id}/template`, {
    method: 'PUT',
    credentials: 'include',
    headers: {'Content-Type': 'application/json'},
    body: JSON.stringify({templateId, replace: !!replace}),
  }).then(resp => (resp?.ok ? resp.json() : refuse(resp)));
}
