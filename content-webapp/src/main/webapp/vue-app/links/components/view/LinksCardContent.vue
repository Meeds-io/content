<!--
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
-->

<!-- What a card holds when the name is inside: the icon, the name and the description -->
<template>
  <v-card
    :title="description || name"
    class="d-flex flex-column full-height full-width transparent border-box-sizing align-center justify-start overflow-hidden text-none"
    flat>
    <links-icon
      v-if="settings.showIcon"
      :icon-size="settings.iconSize"
      :icon-url="iconUrl"
      :icon="icon"
      :color="symbolColor"
      :class="iconClass"
      class="justify-center" />
    <div
      v-if="showText"
      :class="textClass"
      class="px-1 full-width">
      <!-- The texts are cut in their spans, so that the ellipsis takes their color -->
      <div v-if="showName" class="text-body">
        <!-- One line with a description, which the item has no room for otherwise -->
        <span
          :class="showDescription ? 'd-block text-truncate' : 'text-truncate-2'"
          :style="nameColor && {color: nameColor}">
          {{ name }}
          <v-icon
            v-if="!link.sameTab"
            :color="nameColor"
            :class="!nameColor && 'icon-default-color'"
            size="12">
            fa-external-link-alt
          </v-icon>
        </span>
      </div>
      <div v-if="showDescription" class="text-subtitle">
        <span
          :class="bubbles ? 'd-block text-truncate' : 'text-truncate-2'"
          :style="nameColor && {color: nameColor}">
          {{ description }}
        </span>
      </div>
    </div>
  </v-card>
</template>
<script>
import linkItem from '../../js/linkItem.js';
import {getNameColor, isBubbles} from '../../js/linksDisplay.js';

export default {
  mixins: [linkItem],
  props: {
    // Computed by the card, which knows the color the page gives it
    symbolColor: {
      type: String,
      default: null,
    },
  },
  computed: {
    bubbles() {
      return isBubbles(this.settings);
    },
    showText() {
      return this.showName || this.showDescription;
    },
    iconClass() {
      if (!this.showText) {
        return 'col-12 align-center';
      }
      return this.bubbles ? 'mt-auto' : 'pb-0 col-6 align-end';
    },
    textClass() {
      if (!this.settings.showIcon) {
        return 'pt-3 pb-3 my-auto';
      }
      return this.bubbles ? 'pt-1 mb-auto' : 'pt-3';
    },
    nameColor() {
      return getNameColor(this.settings, this.link);
    },
  },
};
</script>
