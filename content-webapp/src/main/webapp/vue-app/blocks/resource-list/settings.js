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
import ResourceListSettingsDrawer from './components/settings/ResourceListSettingsDrawer.vue';
import ResourceListResourceDrawer from './components/settings/ResourceListResourceDrawer.vue';
import ResourceListImageInput from './components/settings/ResourceListImageInput.vue';
import ResourceListCategoryInput from './components/settings/ResourceListCategoryInput.vue';
import BlockItemList from '../common/components/BlockItemList.vue';
import BlockChoiceInput from '../common/components/BlockChoiceInput.vue';
import BlockLinkInput from '../common/components/BlockLinkInput.vue';
import BlockSwitchInput from '../common/components/BlockSwitchInput.vue';

const components = {
  'block-resource-list-settings-drawer': ResourceListSettingsDrawer,
  'block-resource-list-resource-drawer': ResourceListResourceDrawer,
  'block-resource-list-image-input': ResourceListImageInput,
  'block-resource-list-category-input': ResourceListCategoryInput,
  'block-item-list': BlockItemList,
  'block-choice-input': BlockChoiceInput,
  'block-link-input': BlockLinkInput,
  'block-switch-input': BlockSwitchInput,
};

for (const key in components) {
  Vue.component(key, components[key]);
}

/**
 * @returns {Promise} resolved once the drawers can be opened
 */
export function init() {
  return Promise.resolve();
}
