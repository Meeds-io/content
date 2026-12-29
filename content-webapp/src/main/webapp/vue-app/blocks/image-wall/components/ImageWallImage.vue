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
  <component
    :is="image.url ? 'a' : 'div'"
    :href="image.url || null"
    :target="image.url ? target : null"
    :rel="image.url && target === '_blank' ? 'noopener noreferrer' : null"
    :aria-label="image.url && !altText && !title ? image.url : null"
    :aria-hidden="copy ? 'true' : null"
    :tabindex="copy && image.url ? -1 : null"
    :style="boxStyle"
    class="block-image-wall-image d-block position-relative overflow-hidden"
    @mouseenter="hover = true"
    @mouseleave="hover = false"
    @focus="focus = true"
    @blur="focus = false">
    <img
      :src="src"
      :alt="copy ? '' : altText"
      :style="imageStyle"
      class="block-image-wall-image-file d-block"
      :loading="width ? 'eager' : 'lazy'">
    <span
      v-if="title"
      :style="titlePosition"
      class="block-image-wall-image-title-area">
      <span
        :style="titleStyle"
        class="block-image-wall-image-title text-truncate">
        {{ title }}
      </span>
    </span>
  </component>
</template>
<script>
export default {
  props: {
    image: {
      type: Object,
      default: null,
    },
    // The address of the image file
    src: {
      type: String,
      default: null,
    },
    fit: {
      type: String,
      default: 'contain',
    },
    greyscale: {
      type: Boolean,
      default: false,
    },
    // In pixels
    height: {
      type: Number,
      default: 72,
    },
    // In pixels: the width of its column when none
    width: {
      type: Number,
      default: null,
    },
    narrow: {
      type: Boolean,
      default: false,
    },
    // The second copy of an image in the scrolling band: shown, never read nor focused
    copy: {
      type: Boolean,
      default: false,
    },
  },
  data: () => ({
    hover: false,
    focus: false,
  }),
  computed: {
    title() {
      return this.image?.title || null;
    },
    // A title shown over the image already names it: the image then needs its own alternative text only
    altText() {
      return this.image?.image?.altText || '';
    },
    target() {
      return this.image?.sameTab || this.image?.url?.startsWith?.('#') ? '_self' : '_blank';
    },
    boxStyle() {
      return {
        'height': `${this.height}px`,
        'width': this.width ? `${this.width}px` : null,
        'flex': this.width ? '0 0 auto' : null,
        'border-radius': '8px',
      };
    },
    imageStyle() {
      return {
        'width': '100%',
        'height': '100%',
        'object-fit': this.fit === 'cover' ? 'cover' : 'contain',
        'filter': this.greyscale && !this.hover && !this.focus ? 'grayscale(1)' : null,
        'transition': this.greyscale ? 'filter 0.2s ease-in-out' : null,
      };
    },
    titlePosition() {
      // The area of the title covers its image, and places the title in it
      return {
        ...this.$imageWallStyle.getTitlePosition(this.image),
        'display': 'flex',
        'position': 'absolute',
        'top': 0,
        'left': 0,
        'width': '100%',
        'height': '100%',
        'box-sizing': 'border-box',
        'padding': this.narrow ? '6px 8px' : '10px 12px',
      };
    },
    titleStyle() {
      const colors = this.$imageWallStyle.getTitleColors(this.image);
      return {
        ...this.$imageWallStyle.TITLE_TYPOGRAPHY,
        'color': colors.color,
        'background-color': colors.background,
        'padding': '4px 8px',
        'border-radius': '6px',
        'line-height': 1,
        'max-width': '100%',
      };
    },
  },
};
</script>
