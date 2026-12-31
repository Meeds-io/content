<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2020 - 2026 Meeds Association contact@meeds.io

 This program is free software; you can redistribute it and/or
 modify it under the terms of the GNU Lesser General Public
 License as published by the Free Software Foundation; either
 version 3 of the License, or (at your option) any later version.
 This program is distributed in the hope that it will be useful,
 but WITHOUT ANY WARRANTY; without even the implied warranty of
 MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 Lesser General Public License for more details.

 You should have received a copy of the GNU Lesser General Public License
 along with this program; if not, write to the Free Software Foundation,
 Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.

-->
<template>
  <img
    v-if="$tabsStyle.hasImage(tab)"
    :src="$tabsStyle.getImageUrl(name, tab.image.fileId)"
    :alt="tab.image.altText || ''"
    :class="device && 'fill-height'"
    :style="device && 'object-fit: cover'"
    class="block-tabs-image d-block full-width"
    loading="lazy">
  <block-video-view
    v-else
    ref="video"
    :name="name"
    :settings="tab.video"
    :style="framed && 'border-radius: 0 !important;'"
    class="block-tabs-video"
    @update:in-use="$emit('update:video-in-use', $event)" />
</template>
<script>
export default {
  props: {
    tab: {
      type: Object,
      default: null,
    },
    name: {
      type: String,
      default: null,
    },
    // Whether it shows in a frame, which rounds its corners
    framed: {
      type: Boolean,
      default: false,
    },
    // Whether the image fills the screen of a device
    device: {
      type: Boolean,
      default: false,
    },
  },
  methods: {
    stop() {
      this.$refs.video?.stop();
    },
  },
};
</script>
