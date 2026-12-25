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
const BASE_URL = '/content/rest/newsletters/campaigns/by-address';

/** The page's name in a site's navigation */
const PAGE_NAME = 'newsletter';

/**
 * The page's address is /portal[/{language}][/{site}]/newsletter/{address}[/{day}]:
 * the platform serves a global page without a site too, as /portal/news-detail,
 * and in a space's, as /portal/g/{space}. A site and a newsletter may have the
 * page's name too: the site's name, looked for first, tells which segment is the
 * page's, else it is the first one of that name.
 *
 * @param {Array} parts the segments of the page's address
 * @returns {number} the place of the newsletter's address among them
 */
function getAddressIndex(parts) {
  const pageIndex = [3, 4].find(index => parts[index] === PAGE_NAME
      && decodeURIComponent(parts[index - 1]) === eXo.env.portal.portalName);
  return (pageIndex || parts.indexOf(PAGE_NAME, 2)) + 1;
}

/**
 * @param {string} pathname the page's
 * @returns {object} the newsletter's `address` and the campaign's `day`, null for the latest
 */
export function parsePath(pathname) {
  const parts = pathname.split('/');
  const index = getAddressIndex(parts);
  return {
    address: parts[index] || null,
    day: parts[index + 1] || null,
  };
}

/**
 * @param {string} pathname the page's
 * @param {string} day what names a campaign of the same newsletter
 * @returns {string} that campaign's page
 */
export function toCampaignPath(pathname, day) {
  const parts = pathname.split('/');
  return [...parts.slice(0, getAddressIndex(parts) + 1), day].join('/');
}

/**
 * @param {string} address the newsletter's, as the page's holds it
 * @param {string} day the campaign's, null for the latest
 * @returns {Promise} the campaign with the ones the user reads, null when there is none to read
 */
export function getCampaign(address, day) {
  if (!address) {
    return Promise.resolve(null);
  }
  return fetch(day ? `${BASE_URL}/${address}/${day}` : `${BASE_URL}/${address}`, {credentials: 'include'})
    .then(resp => {
      if (resp?.ok) {
        return resp.json();
      } else if (resp?.status === 404) {
        return null;
      }
      throw new Error(String(resp?.status || 0));
    });
}

/**
 * The document of a campaign's frame: its email, each link of which opens a
 * new tab that isn't told the page's address and can't reach the page. What
 * the email's own elements say of it would win over the document, so it is
 * dropped.
 *
 * @param {string} html the campaign's email
 * @returns {string} the frame's document
 */
export function toFrameDocument(html) {
  const doc = new DOMParser().parseFromString(html, 'text/html');
  doc.querySelectorAll('base, meta[http-equiv], meta[name="referrer" i]').forEach(element => element.remove());
  ['rel', 'target', 'referrerpolicy'].forEach(name =>
    doc.querySelectorAll(`[${name}]`).forEach(element => element.removeAttribute(name)));
  const base = doc.createElement('base');
  base.setAttribute('target', '_blank');
  const referrer = doc.createElement('meta');
  referrer.setAttribute('name', 'referrer');
  referrer.setAttribute('content', 'no-referrer');
  doc.head.prepend(referrer, base);
  return `<!DOCTYPE html>${doc.documentElement.outerHTML}`;
}
