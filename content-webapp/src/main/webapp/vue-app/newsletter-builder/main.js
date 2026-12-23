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
import NewsletterBuilderSaveButton from './components/NewsletterBuilderSaveButton.vue';
import NewsletterBuilderSendTestButton from './components/NewsletterBuilderSendTestButton.vue';

const lang = eXo.env.portal.language || 'en';
const url = `/social/i18n/locale.portlet.Newsletters?lang=${lang}`;

// The actions of the page builder's top bar when it is opened on a newsletter (mode `newsletter`), in
// place of Save draft and Publish: Send a test, then Save
export async function init() {
  await exoi18n.loadLanguageAsync(lang, url);
  extensionRegistry.registerExtension('layout-editor', 'toolbar-action', {
    id: 'newsletter-builder-send-test',
    mode: 'newsletter',
    rank: 10,
    vueComponent: NewsletterBuilderSendTestButton,
  });
  extensionRegistry.registerExtension('layout-editor', 'toolbar-action', {
    id: 'newsletter-builder-save',
    mode: 'newsletter',
    rank: 20,
    vueComponent: NewsletterBuilderSaveButton,
  });
}
