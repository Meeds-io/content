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
import ButtonApp from './components/ButtonApp.vue';
import ButtonView from './components/ButtonView.vue';
import ButtonSettingsDrawer from './components/settings/ButtonSettingsDrawer.vue';
import ButtonBackgroundInput from './components/settings/ButtonBackgroundInput.vue';
import ButtonRadiusInput from './components/settings/ButtonRadiusInput.vue';

const components = {
  'block-button-app': ButtonApp,
  'block-button-view': ButtonView,
  'block-button-settings-drawer': ButtonSettingsDrawer,
  'block-button-background-input': ButtonBackgroundInput,
  'block-button-radius-input': ButtonRadiusInput,
};

for (const key in components) {
  Vue.component(key, components[key]);
}
