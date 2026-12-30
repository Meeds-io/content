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
import CookieConsentSettingsDrawer from './components/settings/CookieConsentSettingsDrawer.vue';
import BlockChoiceInput from '../common/components/BlockChoiceInput.vue';
import BlockItemList from '../common/components/BlockItemList.vue';
import CookieConsentCategoryDrawer from './components/settings/CookieConsentCategoryDrawer.vue';

const components = {
  'block-cookie-consent-settings-drawer': CookieConsentSettingsDrawer,
  'block-cookie-consent-category-drawer': CookieConsentCategoryDrawer,
  'block-choice-input': BlockChoiceInput,
  'block-item-list': BlockItemList,
};

for (const key in components) {
  Vue.component(key, components[key]);
}

/**
 * @returns {Promise} resolved once the drawer can be opened
 */
export function init() {
  return Promise.resolve();
}
