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
  <div
    :style="{gap: `${sizes.gap}px`}"
    class="block-key-figure d-flex flex-column align-center text-center">
    <img
      v-if="iconImageUrl"
      :src="iconImageUrl"
      :style="{height: `${sizes.icon}px`, maxWidth: '100%', objectFit: 'contain'}"
      class="block-key-figure-icon-image"
      alt="">
    <v-icon
      v-else-if="iconName"
      :size="sizes.icon"
      :style="{color}"
      class="block-key-figure-icon">
      {{ iconName }}
    </v-icon>
    <div
      :style="{color, lineHeight: 1}"
      class="block-key-figure-value d-flex align-baseline justify-center flex-wrap font-weight-bold">
      <!-- A screen reader reads the number itself, never the numbers the count-up goes through -->
      <span class="d-sr-only">{{ formattedNumber }}</span>
      <span
        :style="{fontSize: `${sizes.number}px`}"
        class="block-key-figure-number"
        aria-hidden="true">{{ shownNumber }}</span>
      <span
        v-if="unit"
        :style="{fontSize: `${sizes.unit}px`}"
        class="block-key-figure-unit ms-1">{{ unit }}</span>
    </div>
    <div
      v-if="label"
      :class="size === 'narrow' ? 'text-subtitle' : 'text-subtitle text-body-font-size'"
      class="block-key-figure-label text-break">
      {{ label }}
    </div>
  </div>
</template>
<script>
import {countUpWhenVisible} from '../js/KeyFiguresCountUp.js';

export default {
  props: {
    number: {
      type: Number,
      default: 0,
    },
    unit: {
      type: String,
      default: null,
    },
    label: {
      type: String,
      default: null,
    },
    iconName: {
      type: String,
      default: null,
    },
    iconImageUrl: {
      type: String,
      default: null,
    },
    color: {
      type: String,
      default: null,
    },
    // Whether the number counts up to its value when the figure enters the screen
    countUp: {
      type: Boolean,
      default: false,
    },
    // Where the figure shows, which sets its sizes: 'wide', 'narrow' or 'preview'
    size: {
      type: String,
      default: 'wide',
    },
  },
  data: () => ({
    shown: null,
    stopCountUp: null,
  }),
  computed: {
    sizes() {
      return this.$keyFiguresStyle.FIGURE_SIZES[this.size] || this.$keyFiguresStyle.FIGURE_SIZES.wide;
    },
    formattedNumber() {
      return this.$keyFiguresStyle.formatNumber(this.number, this.$root.language);
    },
    shownNumber() {
      return this.$keyFiguresStyle.formatNumber(this.shown ?? this.number, this.$root.language);
    },
  },
  watch: {
    number() {
      this.showNumber();
    },
    countUp() {
      this.showNumber();
    },
  },
  mounted() {
    this.showNumber();
  },
  beforeDestroy() {
    this.stopCountUp?.();
  },
  methods: {
    showNumber() {
      this.stopCountUp?.();
      this.stopCountUp = null;
      if (this.countUp) {
        this.stopCountUp = countUpWhenVisible(this.$el, this.number, value => this.shown = value);
      } else {
        this.shown = this.number;
      }
    },
  },
};
</script>
