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
  <!-- The name is below the card, which alone is drawn and moves -->
  <a
    v-if="nameBelow"
    :href="url"
    :target="target"
    :title="description || name"
    :style="{width: `${itemWidth}px`}"
    :class="margin"
    class="links-card-item hover-host d-flex flex-column flex-shrink-0 align-center text-decoration-none">
    <v-card
      :width="size"
      :height="size"
      :class="[cardShape.classes, hoverClass]"
      :style="cardShape.style"
      class="links-card-shape d-flex flex-shrink-0 align-center justify-center border-box-sizing"
      :outlined="olderShape && look.border"
      flat>
      <links-icon
        v-if="look.showIcon"
        :icon-size="look.iconSize"
        :icon-url="iconUrl"
        :icon="icon"
        :color="iconColor" />
    </v-card>
    <div
      v-if="showText"
      :class="bordered && !olderShape && !look.mobile ? 'mt-4' : 'mt-2'"
      class="full-width px-1 text-center">
      <div
        v-if="showName"
        :class="look.mobile ? 'text-font-small-size' : 'text-body'"
        class="text-truncate-2">
        {{ name }}
        <v-icon
          v-if="target === '_blank'"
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
    :min-width="width"
    :width="width"
    :max-width="width"
    :min-height="height"
    :height="height"
    :max-height="height"
    :outlined="olderShape && look.border"
    flat
    :class="[margin, cardShape.classes, hoverClass]"
    :style="cardShape.style"
    class="links-card-item links-card-shape flex-shrink-0">
    <links-card-content
      :link="link"
      :look="look" />
  </v-card>
</template>
<script>
import linkItem from '../../js/linkItem.js';
import {getCardSize, getNamedCardSize} from '../../js/linksLook.js';

export default {
  mixins: [linkItem],
  computed: {
    // Unfilled, a card saved before the looks keeps its former faint outline, Border on, instead of the new ring
    olderShape() {
      return this.look.olderCards && !this.$itemLook.isFilled(this.look, this.link?.color);
    },
    cardShape() {
      return this.olderShape ? {classes: [], style: {borderRadius: this.shape.style.borderRadius}} : this.shape;
    },
    size() {
      return getCardSize(this.look, this.$itemLook);
    },
    nameBelow() {
      return this.$itemLook.isNameBelow(this.look, this.size);
    },
    bordered() {
      return this.$itemLook.isBordered(this.look);
    },
    width() {
      return getNamedCardSize(this.look, this.$itemLook)[0];
    },
    height() {
      return getNamedCardSize(this.look, this.$itemLook)[1];
    },
    itemWidth() {
      return this.look.showName || this.look.showDescription ? Math.max(114, this.size) : this.size;
    },
    margin() {
      if (this.look.mobile) {
        return 'ma-6px';
      } else if (this.look.olderCards) {
        return 'mx-2 mt-2 mb-5';
      } else if (this.bordered) {
        return 'ma-4';
      }
      return 'ma-2';
    },
  },
};
</script>
