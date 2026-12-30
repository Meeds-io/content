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
import TabsSettingsDrawer from './components/settings/TabsSettingsDrawer.vue';
import TabsItemDrawer from './components/settings/TabsItemDrawer.vue';
import TabsImageInput from './components/settings/TabsImageInput.vue';
import TabsCaptionInput from './components/settings/TabsCaptionInput.vue';
import BlockItemList from '../common/components/BlockItemList.vue';
import BlockChoiceInput from '../common/components/BlockChoiceInput.vue';
import BlockLinkInput from '../common/components/BlockLinkInput.vue';
import VideoFileInput from '../video/components/settings/VideoFileInput.vue';
import VideoDocumentInput from '../video/components/settings/VideoDocumentInput.vue';
import VideoCoverInput from '../video/components/settings/VideoCoverInput.vue';
import VideoSourceInput from '../video/components/settings/VideoSourceInput.vue';

const components = {
  'block-tabs-settings-drawer': TabsSettingsDrawer,
  'block-tabs-item-drawer': TabsItemDrawer,
  'block-tabs-image-input': TabsImageInput,
  'block-tabs-caption-input': TabsCaptionInput,
  'block-item-list': BlockItemList,
  'block-choice-input': BlockChoiceInput,
  'block-link-input': BlockLinkInput,
  'block-video-file-input': VideoFileInput,
  'block-video-document-input': VideoDocumentInput,
  'block-video-cover-input': VideoCoverInput,
  'block-video-source-input': VideoSourceInput,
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
