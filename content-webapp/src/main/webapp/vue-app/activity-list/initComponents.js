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
import ActivityList from './components/ActivityList.vue';
import ActivityListItem from './components/ActivityListItem.vue';
import ActivityListLeftOut from './components/ActivityListLeftOut.vue';
import ActivityListSettingsDrawer from './components/ActivityListSettingsDrawer.vue';
import ActivityListDisplaySettings from './components/ActivityListDisplaySettings.vue';
import ActivityListContentSettings from './components/ActivityListContentSettings.vue';
import ActivityListSelector from './components/ActivityListSelector.vue';
import ActivityListSourceSuggester from './components/ActivityListSourceSuggester.vue';
import ContentListCategoryPicker from '../content-list-view/components/ContentListCategoryPicker.vue';

const components = {
  'activity-list': ActivityList,
  'activity-list-item': ActivityListItem,
  'activity-list-left-out': ActivityListLeftOut,
  'activity-list-settings-drawer': ActivityListSettingsDrawer,
  'activity-list-display-settings': ActivityListDisplaySettings,
  'activity-list-content-settings': ActivityListContentSettings,
  'activity-list-selector': ActivityListSelector,
  'activity-list-source-suggester': ActivityListSourceSuggester,
  'content-list-category-picker': ContentListCategoryPicker,
};

for (const key in components) {
  Vue.component(key, components[key]);
}
