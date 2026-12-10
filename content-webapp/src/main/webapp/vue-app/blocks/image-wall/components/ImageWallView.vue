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
    v-if="!band"
    :style="gridStyle"
    class="block-image-wall block-image-wall-grid">
    <block-image-wall-image
      v-for="image in images"
      :key="image.id"
      :image="image"
      :src="imageUrl(image)"
      :fit="settings.imageFit"
      :greyscale="!!settings.greyscale"
      :height="box.height"
      :narrow="narrow" />
  </div>
  <div
    v-else
    ref="band"
    :style="bandStyle"
    class="block-image-wall block-image-wall-band"
    @mouseenter="hover = true"
    @mouseleave="hover = false"
    @focusin="focus = true"
    @focusout="leave">
    <div
      ref="track"
      :style="trackStyle"
      class="block-image-wall-band-track d-flex flex-nowrap">
      <block-image-wall-image
        v-for="image in images"
        :key="image.id"
        :image="image"
        :src="imageUrl(image)"
        :fit="settings.imageFit"
        :greyscale="!!settings.greyscale"
        :height="box.height"
        :width="box.width"
        :narrow="narrow" />
      <template v-if="scrolling">
        <block-image-wall-image
          v-for="image in images"
          :key="`copy-${image.id}`"
          :image="image"
          :src="imageUrl(image)"
          :fit="settings.imageFit"
          :greyscale="!!settings.greyscale"
          :height="box.height"
          :width="box.width"
          :narrow="narrow"
          copy />
      </template>
    </div>
  </div>
</template>
<script>
import {canScroll, scroll} from '../js/ImageWallBand.js';

export default {
  props: {
    settings: {
      type: Object,
      default: null,
    },
    name: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    hover: false,
    focus: false,
    bandWidth: 0,
    observer: null,
    stop: null,
  }),
  computed: {
    images() {
      return this.$imageWallStyle.getVisibleImages(this.settings);
    },
    narrow() {
      return this.$vuetify.breakpoint.smAndDown;
    },
    band() {
      return this.settings?.display === 'band';
    },
    box() {
      return this.$imageWallStyle.getBoxSize(this.settings, this.narrow);
    },
    gridStyle() {
      return this.$imageWallStyle.getGridStyle(this.settings, this.narrow);
    },
    // The width of the row of images with the space after its last one, in pixels
    rowLength() {
      return this.images.length * ((this.box.width || 0) + this.box.gap);
    },
    // The band moves by itself when its images do not fit in its width, unless the visitor asked for reduced motion
    scrolling() {
      return this.band && canScroll() && this.bandWidth > 0 && this.rowLength - this.box.gap > this.bandWidth;
    },
    bandStyle() {
      // A band that does not move by itself is scrolled by hand
      return {'overflow-x': this.scrolling ? 'hidden' : 'auto'};
    },
    trackStyle() {
      return {
        'gap': `${this.box.gap}px`,
        'width': 'max-content',
        'padding-inline-end': this.scrolling ? `${this.box.gap}px` : null,
      };
    },
  },
  watch: {
    band() {
      this.$nextTick().then(this.watchBand);
    },
    scrolling: {
      immediate: true,
      handler() {
        this.$nextTick().then(this.move);
      },
    },
  },
  mounted() {
    this.watchBand();
  },
  beforeDestroy() {
    this.observer?.disconnect?.();
    this.stop?.();
  },
  methods: {
    imageUrl(image) {
      return this.$imageWallStyle.getImageUrl(this.name, image.image.fileId);
    },
    watchBand() {
      this.observer?.disconnect?.();
      this.observer = null;
      const band = this.$refs.band;
      if (!band) {
        this.bandWidth = 0;
        return;
      }
      this.bandWidth = band.clientWidth;
      if (window.ResizeObserver) {
        this.observer = new window.ResizeObserver(() => this.bandWidth = band.clientWidth);
        this.observer.observe(band);
      }
    },
    leave() {
      this.focus = false;
      // What the browser scrolled to show a focused link
      if (this.$refs.band) {
        this.$refs.band.scrollLeft = 0;
      }
    },
    move() {
      this.stop?.();
      this.stop = null;
      if (this.scrolling && this.$refs.track) {
        this.stop = scroll(this.$refs.track, {
          speed: this.$imageWallStyle.BAND_SPEED,
          getLength: () => this.rowLength,
          // The band is held while the pointer is over it
          isPaused: () => this.hover,
          // While one of its links has the focus, the band is back at its start and the browser brings the link into
          // view: a link moved out of the band could not be seen
          isAtStart: () => this.focus,
          rtl: this.$vuetify.rtl,
        });
      }
    },
  },
};
</script>
