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

const lang = eXo.env.portal.language || 'en';
const url = `/social/i18n/locale.portlet.ContentBlocks?lang=${lang}`;

/**
 * @param {object} target a site ({siteId}), or a page or one of its sections ({pageRef, containerId})
 * @returns {Promise<boolean>} whether a block it shows holds an uploaded video; false for who may not edit it
 */
export function hasUploadedVideos(target) {
  const params = new URLSearchParams();
  if (target?.siteId) {
    params.set('siteId', target.siteId);
  } else if (target?.pageRef) {
    params.set('pageRef', target.pageRef);
    if (target.containerId) {
      params.set('containerId', target.containerId);
    }
  } else {
    return Promise.resolve(false);
  }
  return fetch(`/content/rest/blocks/uploadedVideos?${params.toString()}`, {
    method: 'GET',
    credentials: 'include',
  }).then(resp => {
    if (resp?.ok) {
      return resp.json();
    } else if (resp?.status === 404) {
      return false;
    } else {
      throw new Error('Error checking the uploaded videos');
    }
  });
}

export async function init() {
  const i18n = await exoi18n.loadLanguageAsync(lang, url);
  // Shown where a page, a section or a site is saved as a template, or a site template exported
  extensionRegistry.registerExtension('layout-template', 'notices', {
    id: 'content-block-uploaded-videos',
    check: target => hasUploadedVideos(target)
      .then(found => found && i18n.t('contentBlock.template.uploadedVideosNotIncluded') || null),
  });
}
