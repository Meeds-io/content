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
import VideoSettingsDrawer from './components/settings/VideoSettingsDrawer.vue';
import VideoFileInput from './components/settings/VideoFileInput.vue';
import VideoDocumentInput from './components/settings/VideoDocumentInput.vue';
import VideoCoverInput from './components/settings/VideoCoverInput.vue';
import VideoSourceInput from './components/settings/VideoSourceInput.vue';
import BlockChoiceInput from '../common/components/BlockChoiceInput.vue';

const components = {
  'block-video-settings-drawer': VideoSettingsDrawer,
  'block-video-file-input': VideoFileInput,
  'block-video-document-input': VideoDocumentInput,
  'block-video-cover-input': VideoCoverInput,
  'block-video-source-input': VideoSourceInput,
  'block-choice-input': BlockChoiceInput,
};

for (const key in components) {
  Vue.component(key, components[key]);
}

/**
 * @returns {Promise} resolved at once: the drawer uses no input whose labels are loaded apart
 */
export function init() {
  return Promise.resolve();
}
