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

export function init(appId, name, canEdit) {
  exoi18n.loadLanguageAsync(lang, url)
    .then(i18n => {
      Vue.createApp({
        data: {
          name,
          canEdit,
          settings: null,
          // A switcher belongs to a site: one placed in a page's own content offers nothing
          siteScoped: true,
          language: lang,
          initialized: false,
        },
        computed: {
          languages() {
            return this.siteScoped ? this.$languageSwitcherStyle.getLanguages(this.settings) : [];
          },
          hasLanguages() {
            // With one language only there is nothing to switch to
            return this.languages.length > 1;
          },
        },
        created() {
          this.retrieveSettings().finally(() => this.initialized = true);
        },
        methods: {
          retrieveSettings() {
            return this.$blockService.getBlock(this.name, this.language)
              .then(block => {
                this.siteScoped = !block?.scope || block.scope === 'SITE';
                this.settings = block?.settings || {};
              });
          },
        },
        template: `<block-language-switcher-app id="${appId}"></block-language-switcher-app>`,
        vuetify: Vue.prototype.vuetifyOptions,
        i18n,
      }, `#${appId}`, `Language Switcher Application - ${name}`);
    });
}
