<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2020 - 2023 Meeds Association contact@meeds.io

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
  <v-list-item
    :title="description || name"
    :href="url"
    :target="target"
    :dense="!largeIcon"
    class="px-0"
    flat>
    <div
      v-if="look.showIcon && look.style !== 'NONE'"
      :class="shape.classes"
      :style="{...shape.style, width: `${tileSize}px`, height: `${tileSize}px`}"
      class="d-flex flex-shrink-0 align-center justify-center border-box-sizing my-1 me-3">
      <links-icon
        :icon-size="look.iconSize"
        :icon-url="iconUrl"
        :icon="icon"
        :color="iconColor" />
    </div>
    <links-icon
      v-else-if="look.showIcon"
      :icon-size="look.iconSize"
      :icon-url="iconUrl"
      :icon="icon"
      :color="iconColor"
      class="me-2"
      list />
    <v-list-item-content v-if="showText">
      <v-list-item-title
        v-if="showName"
        class="text-color text-start text-wrap"
        :class="showDescription && 'text-truncate' || 'text-truncate-2'">
        {{ name }}
        <v-icon
          v-if="target === '_blank'"
          class="mt-n1 text-color"
          size="12">
          fa-external-link-alt
        </v-icon>
      </v-list-item-title>
      <v-list-item-subtitle
        v-if="showDescription"
        :class="largeIcon && 'text-truncate-2' || 'text-truncate'"
        class="text-start text-wrap">
        {{ description }}
      </v-list-item-subtitle>
    </v-list-item-content>
  </v-list-item>
</template>
<script>
import linkItem from '../../js/linkItem.js';

export default {
  mixins: [linkItem],
  props: {
    largeIcon: {
      type: Boolean,
      default: false,
    },
  },
  computed: {
    tileSize() {
      return this.$itemLook.getItemSize(this.look);
    },
  },
};
</script>
