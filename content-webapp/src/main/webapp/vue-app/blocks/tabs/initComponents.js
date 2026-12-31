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
import TabsApp from './components/TabsApp.vue';
import TabsView from './components/TabsView.vue';
import TabsPanel from './components/TabsPanel.vue';
import TabsMedia from './components/TabsMedia.vue';
import TabsMediaContent from './components/TabsMediaContent.vue';
import VideoView from '../video/components/VideoView.vue';

const components = {
  'block-tabs-app': TabsApp,
  'block-tabs-view': TabsView,
  'block-tabs-panel': TabsPanel,
  'block-tabs-media': TabsMedia,
  'block-tabs-media-content': TabsMediaContent,
  'block-video-view': VideoView,
};

for (const key in components) {
  Vue.component(key, components[key]);
}
