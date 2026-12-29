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
import FeatureListSettingsDrawer from './components/settings/FeatureListSettingsDrawer.vue';
import FeatureListItemDrawer from './components/settings/FeatureListItemDrawer.vue';
import FeatureListIconInput from './components/settings/FeatureListIconInput.vue';
import FeatureListChipsInput from './components/settings/FeatureListChipsInput.vue';
import ButtonBackgroundInput from '../button/components/settings/ButtonBackgroundInput.vue';
import BlockItemList from '../common/components/BlockItemList.vue';
import BlockChoiceInput from '../common/components/BlockChoiceInput.vue';
import BlockSwitchInput from '../common/components/BlockSwitchInput.vue';
import BlockLinkInput from '../common/components/BlockLinkInput.vue';
import * as buttonStyle from '../button/js/ButtonStyle.js';

// The row background input of the Button reads the Button's style
if (!Vue.prototype.$buttonStyle) {
  window.Object.defineProperty(Vue.prototype, '$buttonStyle', {
    value: buttonStyle,
  });
}

const components = {
  'block-feature-list-settings-drawer': FeatureListSettingsDrawer,
  'block-feature-list-item-drawer': FeatureListItemDrawer,
  'block-feature-list-icon-input': FeatureListIconInput,
  'block-feature-list-chips-input': FeatureListChipsInput,
  'block-button-background-input': ButtonBackgroundInput,
  'block-item-list': BlockItemList,
  'block-choice-input': BlockChoiceInput,
  'block-switch-input': BlockSwitchInput,
  'block-link-input': BlockLinkInput,
};

for (const key in components) {
  Vue.component(key, components[key]);
}

/**
 * @returns {Promise} resolved once the labels of the shared styling inputs the drawers use are loaded
 */
export function init() {
  return Promise.resolve(window.stylingInputsI18n);
}
