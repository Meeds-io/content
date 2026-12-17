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
  <!-- The name is below the card, which alone is filled, rounded and focused -->
  <a
    v-if="nameBelow"
    :href="url"
    :target="target"
    :title="description || name"
    :style="{width: `${itemWidth}px`, outline: 'none'}"
    :class="margin"
    class="links-card-item d-flex flex-column flex-shrink-0 align-center text-decoration-none"
    @focus="onFocus"
    @blur="focused = false"
    @mouseenter="hover = true"
    @mouseleave="hover = false">
    <v-card
      :outlined="outlined"
      :width="size.width"
      :height="size.height"
      :class="elevated && 'elevation-2'"
      :style="[itemStyle, focusStyle, hoverStyle]"
      class="links-card-shape d-flex flex-shrink-0 align-center justify-center border-box-sizing"
      flat>
      <links-icon
        v-if="settings.showIcon"
        :icon-size="settings.iconSize"
        :icon-url="iconUrl"
        :icon="icon"
        :color="iconColor" />
      <div
        v-if="shineStyle"
        :style="shineStyle"
        class="position-absolute"></div>
    </v-card>
    <div
      v-if="showText"
      :class="bordered ? 'mt-4' : 'mt-2'"
      class="full-width px-1 text-center">
      <div v-if="showName" class="text-truncate-2 text-body">
        {{ name }}
        <v-icon
          v-if="!link.sameTab"
          size="12"
          class="icon-default-color">
          fa-external-link-alt
        </v-icon>
      </div>
      <div v-if="showDescription" class="text-truncate-2 text-subtitle">
        {{ description }}
      </div>
    </div>
  </a>
  <v-card
    v-else
    :href="url"
    :target="target"
    :min-width="size.width"
    :width="size.width"
    :max-width="size.width"
    :min-height="size.height"
    :height="size.height"
    :max-height="size.height"
    :hover="!settings.transparent && !animated"
    :outlined="outlined"
    :class="margin"
    :style="[itemStyle, focusStyle, hoverStyle]"
    class="links-card-item links-card-shape"
    @focus.native="onFocus"
    @blur.native="focused = false"
    @mouseenter.native="hover = true"
    @mouseleave.native="hover = false">
    <!-- Under the edge the raised link leaves, so that the pointer over it stays on the link -->
    <div
      v-if="raised"
      class="position-absolute full-width"
      style="top: 100%; left: 0; height: 4px;"></div>
    <links-card-content
      :link="link"
      :settings="settings" />
    <div
      v-if="shineStyle"
      :style="shineStyle"
      class="position-absolute"></div>
  </v-card>
</template>
<script>
import linkItem from '../../js/linkItem.js';
import {getItemSize, getItemStyle, isAnimated, isBordered, isCompact, isNameBelow} from '../../js/linksDisplay.js';

export default {
  mixins: [linkItem],
  computed: {
    nameBelow() {
      return isNameBelow(this.settings);
    },
    compact() {
      return isCompact(this.settings);
    },
    bordered() {
      return isBordered(this.settings);
    },
    animated() {
      return isAnimated(this.settings);
    },
    outlined() {
      return !this.compact && !this.settings.transparent;
    },
    // The border is a shadow, which an elevation would replace
    elevated() {
      return this.hover && !this.animated && !this.bordered && !this.settings.transparent;
    },
    size() {
      return getItemSize(this.settings);
    },
    showText() {
      return this.showName || this.showDescription;
    },
    itemWidth() {
      return this.settings.showName || this.settings.showDescription ? Math.max(114, this.size.width) : this.size.width;
    },
    margin() {
      if (this.bordered) {
        return 'ma-4';
      }
      return this.nameBelow || this.compact ? 'ma-2' : 'mx-2 mt-2 mb-5';
    },
    itemStyle() {
      return getItemStyle(this.settings, this.link);
    },
  },
};
</script>
