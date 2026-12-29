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
import FeatureListApp from './components/FeatureListApp.vue';
import FeatureListView from './components/FeatureListView.vue';
import FeatureListRow from './components/FeatureListRow.vue';
import FeatureListStackRow from './components/FeatureListStackRow.vue';

const components = {
  'block-feature-list-app': FeatureListApp,
  'block-feature-list-view': FeatureListView,
  'block-feature-list-row': FeatureListRow,
  'block-feature-list-stack-row': FeatureListStackRow,
};

for (const key in components) {
  Vue.component(key, components[key]);
}
