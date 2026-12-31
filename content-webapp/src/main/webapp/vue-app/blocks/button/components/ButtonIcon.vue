<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2026 Meeds Association contact@meeds.io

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
    v-if="imageUrl"
    :src="imageUrl"
    :alt="icon.imageAltText || ''"
    :style="imageStyle"
    class="block-button-image flex-shrink-0">
  <v-icon
    v-else
    :size="size"
    :color="color"
    class="block-button-icon">
    {{ icon.name || $buttonStyle.DEFAULT_ICON }}
  </v-icon>
</template>
<script>
export default {
  props: {
    icon: {
      type: Object,
      required: true,
    },
    color: {
      type: String,
      default: null,
    },
  },
  computed: {
    size() {
      return this.icon.size || this.$buttonStyle.DEFAULT_ICON_SIZE;
    },
    imageUrl() {
      return this.icon.image?.fileId && this.$buttonStyle.getImageUrl(this.$root.name, this.icon.image.fileId);
    },
    imageStyle() {
      return {
        width: `${this.size}px`,
        height: `${this.size}px`,
        objectFit: 'contain',
      };
    },
  },
};
</script>
