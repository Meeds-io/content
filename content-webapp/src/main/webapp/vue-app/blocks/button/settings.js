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
import ButtonSettingsDrawer from './components/settings/ButtonSettingsDrawer.vue';
import ButtonBackgroundInput from './components/settings/ButtonBackgroundInput.vue';
import ButtonIconInput from './components/settings/ButtonIconInput.vue';
import BlockChoiceInput from '../common/components/BlockChoiceInput.vue';
import BlockLinkInput from '../common/components/BlockLinkInput.vue';
import BlockRadiusInput from '../common/components/BlockRadiusInput.vue';
import VideoFileInput from '../video/components/settings/VideoFileInput.vue';
import VideoDocumentInput from '../video/components/settings/VideoDocumentInput.vue';
import VideoSourceInput from '../video/components/settings/VideoSourceInput.vue';

const components = {
  'block-button-settings-drawer': ButtonSettingsDrawer,
  'block-button-background-input': ButtonBackgroundInput,
  'block-button-icon-input': ButtonIconInput,
  'block-choice-input': BlockChoiceInput,
  'block-link-input': BlockLinkInput,
  'block-radius-input': BlockRadiusInput,
  'block-video-file-input': VideoFileInput,
  'block-video-document-input': VideoDocumentInput,
  'block-video-source-input': VideoSourceInput,
};

for (const key in components) {
  Vue.component(key, components[key]);
}

/**
 * @returns {Promise} resolved once the labels of the shared styling inputs the drawer uses are loaded
 */
export function init() {
  return Promise.resolve(window.stylingInputsI18n);
}
