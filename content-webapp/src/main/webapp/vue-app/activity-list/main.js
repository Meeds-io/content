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
import './initComponents.js';
import * as activityListService from './js/ActivityListService.js';

if (!Vue.prototype.$activityListService) {
  window.Object.defineProperty(Vue.prototype, '$activityListService', {
    value: activityListService,
  });
}

const lang = eXo?.env?.portal?.language || 'en';

const url = `/content/i18n/locale.portlet.content.Content?lang=${lang}`;

export async function init(params) {
  const appId = params.appId;
  let settings = {};
  try {
    settings = params.settings && JSON.parse(params.settings) || {};
  } catch (e) {
    settings = {};
  }
  const i18n = await exoi18n.loadLanguageAsync(lang, url);
  await Vue.createApp({
    data: {
      applicationId: params.applicationId,
      pageRef: params.pageRef,
      saveSettingsURL: params.saveSettingsURL,
      canEdit: params.canEdit,
      administrator: params.administrator,
      settings,
      language: lang,
    },
    template: `<activity-list id="${appId}" />`,
    vuetify: Vue.prototype.vuetifyOptions,
    i18n,
  }, `#${appId}`, 'Activity List');
}
