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

/**
 * @param {string} status DRAFT or SCHEDULED
 * @param {string} query what their name holds, empty for any
 * @param {number} offset how many newsletters to skip
 * @param {number} limit how many to read
 * @returns {Promise} the newsletters the user manages: `newsletters` and `hasMore`
 */
export function getNewsletters(status, query, offset, limit) {
  const params = new URLSearchParams({status, query: query || '', offset, limit}).toString();
  return fetch(`${BASE_URL}?${params}`, {credentials: 'include'})
    .then(resp => (resp?.ok ? resp.json() : refuse(resp)));
}

/**
 * @param {string} query what the newsletter's name holds, empty for any
 * @param {number} offset how many campaigns to skip
 * @param {number} limit how many to read
 * @returns {Promise} the sent campaigns the user reads, newest first: `campaigns` and `hasMore`
 */
export function getCampaigns(query, offset, limit) {
  const params = new URLSearchParams({query: query || '', offset, limit}).toString();
  return fetch(`${BASE_URL}/campaigns?${params}`, {credentials: 'include'})
    .then(resp => (resp?.ok ? resp.json() : refuse(resp)));
}

/**
 * @param {number} id the newsletter
 * @returns {Promise} what a sending of it, as last saved, is confirmed with: `count`, how many users and email
 * addresses it reaches now, and `warning`, what its Activity Lists would list that its manager is warned of, if anything
 */
export function countRecipients(id) {
  return fetch(`${BASE_URL}/${id}/recipients/count`, {credentials: 'include'})
    .then(resp => (resp?.ok ? resp.json() : refuse(resp)));
}

/**
 * Queues a campaign of the newsletter's design, as last saved, to its recipients
 *
 * @param {number} id the newsletter
 * @param {string} requestId names the click: sent again, it sends no second campaign
 * @returns {Promise} once the campaign is queued: it is composed and sent afterwards
 */
export function sendNow(id, requestId) {
  return fetch(`${BASE_URL}/${id}/send`, {
    method: 'POST',
    credentials: 'include',
    headers: {'Content-Type': 'application/json'},
    body: JSON.stringify({requestId}),
  }).then(resp => resp?.ok || refuse(resp));
}

/**
 * @param {number} campaignId a campaign that waits for an approval
 * @returns {Promise} what its approval is confirmed with: `count`, how many users and email addresses it
 * reaches now, `warning`, what its preparation found that its manager is warned of, if anything, and
 * `publicAudience`, whether the audience it was prepared for is Public
 */
export function countCampaignRecipients(campaignId) {
  return fetch(`${BASE_URL}/campaigns/${campaignId}/recipients/count`, {credentials: 'include'})
    .then(resp => (resp?.ok ? resp.json() : refuse(resp)));
}

/**
 * Sends a campaign that waits for an approval
 *
 * @param {number} campaignId the campaign
 * @returns {Promise} once its sending has started; rejected with the reason when it is not sent
 */
export function approveCampaign(campaignId) {
  return fetch(`${BASE_URL}/campaigns/${campaignId}/approve`, {
    method: 'POST',
    credentials: 'include',
  }).then(resp => resp?.ok || refuse(resp));
}

/**
 * Cancels a campaign that waits for an approval: it is never sent
 *
 * @param {number} campaignId the campaign
 * @returns {Promise} once it is cancelled
 */
export function cancelCampaign(campaignId) {
  return fetch(`${BASE_URL}/campaigns/${campaignId}/cancel`, {
    method: 'POST',
    credentials: 'include',
  }).then(resp => resp?.ok || refuse(resp));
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

/**
 * Queues a test of the newsletter's design, as last saved
 *
 * @param {number} id the newsletter
 * @param {string} requestId names the click: sent again, it sends no second email
 * @param {Array<string>} emailAddresses who receives it
 * @returns {Promise} once the test is queued: it is composed and sent afterwards
 */
export function sendTest(id, requestId, emailAddresses) {
  return fetch(`${BASE_URL}/${id}/test`, {
    method: 'POST',
    credentials: 'include',
    headers: {'Content-Type': 'application/json'},
    body: JSON.stringify({requestId, emailAddresses}),
  }).then(resp => resp?.ok || refuse(resp));
}

/**
 * @param {number} id a newsletter
 * @param {boolean} deleteCampaigns whether the campaigns it has sent are deleted with it
 * @returns {Promise} resolved once it is deleted
 */
export function deleteNewsletter(id, deleteCampaigns) {
  return fetch(`${BASE_URL}/${id}${deleteCampaigns ? '?deleteCampaigns=true' : ''}`, {
    method: 'DELETE',
    credentials: 'include',
  }).then(resp => resp?.ok || refuse(resp));
}

/**
 * @param {number} campaignId a sent campaign
 * @returns {Promise} resolved once it is deleted; refused with a message code when it is not sent
 */
export function deleteCampaign(campaignId) {
  return fetch(`${BASE_URL}/campaigns/${campaignId}`, {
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

/**
 * Opens the page builder on the newsletter's design: takes its design lock and makes the manager's draft.
 *
 * @param {number} id the newsletter
 * @param {string} takeOverOpening the opening of the lock the manager confirmed taking over, as the refusal
 *   named it, none when no take-over is confirmed
 * @returns {Promise} the opening: its id, the newsletter's node and the draft node. Refused with 409 while
 *          another manager edits the design and the take-over of their opening is not confirmed: the error
 *          then says `locked` and carries that manager's name as `lockedBy`, when it is known, and their
 *          opening as `lockedOpening`
 */
export function openDesign(id, takeOverOpening) {
  return fetch(`${BASE_URL}/${id}/design`, {
    method: 'POST',
    credentials: 'include',
    headers: {'Content-Type': 'application/json'},
    body: JSON.stringify({takeOverOpening: takeOverOpening || null}),
  }).then(resp => {
    if (resp?.ok) {
      return resp.json();
    } else if (resp?.status === 409) {
      return resp.text().then(body => {
        const error = new Error('409');
        if (body) {
          try {
            const lock = JSON.parse(body);
            error.lockedBy = lock.lockedBy || null;
            error.lockedOpening = lock.lockedOpening || null;
            error.locked = true;
          } catch (e) {
            // A conflict that names no manager
          }
        }
        throw error;
      });
    }
    return refuse(resp);
  });
}

/**
 * @param {string} pageRef a page of the newsletters' site
 * @returns {Promise} whether the page is stored: false when layout answers it does not exist,
 *   rejected on any other failure. Layout's shared page reader tells no failure from another
 */
export function isPageStored(pageRef) {
  return fetch(`/layout/rest/pages/layout?pageRef=${encodeURIComponent(pageRef)}`, {
    method: 'GET',
    credentials: 'include',
  }).then(resp => {
    if (resp?.ok) {
      return true;
    } else if (resp?.status === 404) {
      return false;
    }
    throw new Error(String(resp?.status));
  });
}

/**
 * Saves the newsletter's design from the page builder: publishes the draft the manager edits.
 *
 * @param {number} id the newsletter
 * @param {string} opening the id of the opening whose draft is published
 * @returns {Promise} the newsletter
 */
export function saveDesign(id, opening) {
  return fetch(`${BASE_URL}/${id}/design`, {
    method: 'PUT',
    credentials: 'include',
    headers: {'Content-Type': 'application/json'},
    body: JSON.stringify({opening}),
  }).then(resp => (resp?.ok ? resp.json() : refuse(resp)));
}
