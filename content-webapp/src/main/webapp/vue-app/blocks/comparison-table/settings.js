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
import ComparisonTableSettingsDrawer from './components/settings/ComparisonTableSettingsDrawer.vue';
import ComparisonTableColumnDrawer from './components/settings/ComparisonTableColumnDrawer.vue';
import ComparisonTableRowDrawer from './components/settings/ComparisonTableRowDrawer.vue';
import ComparisonTableGroupDrawer from './components/settings/ComparisonTableGroupDrawer.vue';
import ComparisonTableValueInput from './components/settings/ComparisonTableValueInput.vue';
import BlockItemList from '../common/components/BlockItemList.vue';
import BlockAddLink from '../common/components/BlockAddLink.vue';

const components = {
  'block-comparison-table-settings-drawer': ComparisonTableSettingsDrawer,
  'block-comparison-table-column-drawer': ComparisonTableColumnDrawer,
  'block-comparison-table-row-drawer': ComparisonTableRowDrawer,
  'block-comparison-table-group-drawer': ComparisonTableGroupDrawer,
  'block-comparison-table-value-input': ComparisonTableValueInput,
  'block-item-list': BlockItemList,
  'block-add-link': BlockAddLink,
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
