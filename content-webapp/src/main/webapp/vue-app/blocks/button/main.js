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
import './initComponents.js';
import './services.js';

const lang = eXo.env.portal.language;
const url = `/social/i18n/locale.portlet.ContentBlocks?lang=${lang}`;

export function init(appId, name, canEdit, imageUploadLimit, videoUploadLimit, publicPage) {
  exoi18n.loadLanguageAsync(lang, url)
    .then(i18n => {
      Vue.createApp({
        data: {
          name,
          canEdit,
          // The largest video a block keeps, in megabytes: 0 when the platform sets none
          videoUploadLimit: Math.max(videoUploadLimit || 0, 0),
          // Whether anyone may view the block's page without signing in
          publicPage: !!publicPage,
          settings: null,
          language: lang,
          defaultLanguage: eXo.env.portal.defaultLanguage,
          initialized: false,
          // Read by the shared radius input when its switch is turned on
          branding: {
            themeStyle: {
              borderRadius: window.getComputedStyle(document.documentElement).getPropertyValue('--allPagesBorderRadius')?.trim() || null,
            },
          },
        },
        computed: {
          hasLabel() {
            return !!this.settings?.label?.length;
          },
        },
        created() {
          this.retrieveSettings().finally(() => this.initialized = true);
        },
        methods: {
          retrieveSettings() {
            return this.$blockService.getBlock(this.name, this.language)
              .then(block => this.settings = block?.settings || {});
          },
        },
        template: `<block-button-app id="${appId}"></block-button-app>`,
        vuetify: Vue.prototype.vuetifyOptions,
        i18n,
      }, `#${appId}`, `Button Application - ${name}`);
    });
}
