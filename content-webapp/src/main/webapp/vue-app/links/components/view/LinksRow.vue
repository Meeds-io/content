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
<template>
  <v-card
    :title="description || name"
    :href="url"
    :target="target"
    :style="[pillStyle, focusStyle, hoverStyle]"
    class="links-row-item d-flex flex-shrink-0 align-center rounded-pill ma-1 px-4 py-2"
    flat
    @focus.native="onFocus"
    @blur.native="focused = false"
    @mouseenter.native="hover = true"
    @mouseleave.native="hover = false">
    <!-- Under the edge the raised link leaves, so that the pointer over it stays on the link -->
    <div
      v-if="raised"
      class="position-absolute full-width"
      style="top: 100%; left: 0; height: 4px;"></div>
    <links-icon
      v-if="settings.showIcon"
      :icon-size="settings.iconSize"
      :icon-url="iconUrl"
      :icon="icon"
      :color="iconColor" />
    <div
      v-if="showName || showDescription"
      :class="settings.showIcon && 'ms-2'"
      class="text-start text-no-wrap">
      <div v-if="showName" class="text-body">
        <span :style="nameColor && {color: nameColor}">{{ name }}</span>
        <v-icon
          v-if="!link.sameTab"
          :color="nameColor"
          :class="!nameColor && 'icon-default-color'"
          size="12">
          fa-external-link-alt
        </v-icon>
      </div>
      <div v-if="showDescription" class="text-subtitle">
        <span :style="nameColor && {color: nameColor}">{{ description }}</span>
      </div>
    </div>
    <div
      v-if="shineStyle"
      :style="shineStyle"
      class="position-absolute"></div>
  </v-card>
</template>
<script>
import linkItem from '../../js/linkItem.js';
import {getItemColor, getNameColor} from '../../js/linksDisplay.js';

export default {
  mixins: [linkItem],
  computed: {
    nameColor() {
      return getNameColor(this.settings, this.link);
    },
    // Not outlined, the room of the border stays, so that toggling it moves nothing
    pillStyle() {
      return {
        border: `thin solid ${this.settings.outlined ? 'var(--allPagesBorderColor, #E1E8EE)' : 'transparent'}`,
        backgroundColor: getItemColor(this.settings, this.link) || 'transparent',
      };
    },
  },
};
</script>
