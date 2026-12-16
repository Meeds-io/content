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
      ref="shape"
      :outlined="outlined"
      :width="size.width"
      :height="size.height"
      :class="raised && 'elevation-2'"
      :style="[itemStyle, focusStyle]"
      class="links-card-shape d-flex flex-shrink-0 align-center justify-center border-box-sizing"
      flat>
      <links-icon
        v-if="settings.showIcon"
        :icon-size="settings.iconSize"
        :icon-url="iconUrl"
        :icon="icon"
        :color="iconColor" />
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
    ref="shape"
    :href="url"
    :target="target"
    :min-width="size.width"
    :width="size.width"
    :max-width="size.width"
    :min-height="size.height"
    :height="size.height"
    :max-height="size.height"
    :hover="!settings.transparent"
    :outlined="outlined"
    :class="margin"
    :style="[itemStyle, focusStyle]"
    class="links-card-item links-card-shape"
    @focus.native="onFocus"
    @blur.native="focused = false">
    <v-card
      :title="description || name"
      class="d-flex flex-column full-height full-width transparent border-box-sizing align-center justify-start overflow-hidden text-none"
      flat>
      <links-icon
        v-if="settings.showIcon"
        :icon-size="settings.iconSize"
        :icon-url="iconUrl"
        :icon="icon"
        :color="iconColor"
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
  </v-card>
</template>
<script>
import linkItem from '../../js/linkItem.js';
import {getItemSize, getItemStyle, getNameColor, getSymbolColor, isBordered, isBubbles, isNameBelow} from '../../js/linksDisplay.js';

export default {
  mixins: [linkItem],
  data: () => ({
    hover: false,
    // The color the page gives a card with none of its own, which its icon is read on
    cardColor: null,
  }),
  computed: {
    nameBelow() {
      return isNameBelow(this.settings);
    },
    bubbles() {
      return isBubbles(this.settings);
    },
    bordered() {
      return isBordered(this.settings);
    },
    outlined() {
      return !this.bubbles && !this.settings.transparent;
    },
    // The border is a shadow, which an elevation would replace
    raised() {
      return this.hover && !this.bordered && !this.settings.transparent;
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
      return this.nameBelow || this.bubbles ? 'ma-2' : 'mx-2 mt-2 mb-5';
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
    itemStyle() {
      return getItemStyle(this.settings, this.link);
    },
    iconColor() {
      return getSymbolColor(this.settings, this.link, this.cardColor);
    },
    nameColor() {
      return getNameColor(this.settings, this.link);
    },
    plainCard() {
      return this.outlined && !this.settings.color;
    },
  },
  watch: {
    plainCard() {
      this.$nextTick().then(this.readCardColor);
    },
  },
  mounted() {
    this.readCardColor();
  },
  methods: {
    readCardColor() {
      const card = this.$refs.shape?.$el;
      this.cardColor = this.plainCard && card ? window.getComputedStyle(card).backgroundColor : null;
    },
  },
};
</script>
