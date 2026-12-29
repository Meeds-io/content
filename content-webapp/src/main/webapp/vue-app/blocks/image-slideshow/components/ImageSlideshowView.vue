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
    v-if="image"
    :aria-label="$t('contentBlock.imageSlideshow.label')"
    class="block-image-slideshow"
    role="group"
    aria-roledescription="carousel"
    @mouseenter="enterPointer"
    @mouseleave="leavePointer"
    @focusin="enterFocus"
    @focusout="leaveFocus"
    @touchstart.passive="startSwipe"
    @touchend.passive="endSwipe">
    <div
      :style="frameStyle"
      :aria-live="running ? 'off' : 'polite'"
      class="block-image-slideshow-frame position-relative overflow-hidden mx-auto">
      <transition
        v-if="devicesSettled || !hasDevice"
        :css="false"
        @before-enter="beforeEnter"
        @enter="enter"
        @leave="leave">
        <block-image-slideshow-device
          v-if="framed(image)"
          :key="deviceKey(image)"
          :format="image.format"
          :orientation="$imageSlideshowStyle.getOrientation(image)"
          :frame-color="frameColor"
          style="position: absolute; top: 0; left: 0;"
          @ratio="$set(deviceRatios, deviceKey(image), $event)">
          <transition
            :css="false"
            @before-enter="beforeEnter"
            @enter="enter"
            @leave="leave">
            <component
              v-bind="linkAttributes"
              :is="image.url ? 'a' : 'div'"
              :key="image.id"
              class="block-image-slideshow-slide d-block"
              style="position: absolute; top: 0; left: 0; width: 100%; height: 100%;">
              <img
                :src="imageUrl(image)"
                :alt="image.image.altText || ''"
                class="block-image-slideshow-image d-block"
                style="width: 100%; height: 100%; object-fit: cover;">
            </component>
          </transition>
        </block-image-slideshow-device>
        <component
          v-else
          v-bind="linkAttributes"
          :is="image.url ? 'a' : 'div'"
          :key="image.id"
          class="block-image-slideshow-slide d-block"
          style="position: absolute; top: 0; left: 0; width: 100%; height: 100%;">
          <img
            :src="imageUrl(image)"
            :alt="image.image.altText || ''"
            class="block-image-slideshow-image d-block"
            style="width: 100%; height: 100%; object-fit: contain;">
        </component>
      </transition>
      <template v-if="several">
        <v-btn
          :title="$t('contentBlock.imageSlideshow.previous')"
          :aria-label="$t('contentBlock.imageSlideshow.previous')"
          :style="arrowStyle(false)"
          class="block-image-slideshow-previous position-absolute white"
          icon
          @click="previous">
          <v-icon size="16">{{ $vuetify.rtl ? 'fa-chevron-right' : 'fa-chevron-left' }}</v-icon>
        </v-btn>
        <v-btn
          :title="$t('contentBlock.imageSlideshow.next')"
          :aria-label="$t('contentBlock.imageSlideshow.next')"
          :style="arrowStyle(true)"
          class="block-image-slideshow-next position-absolute white"
          icon
          @click="next">
          <v-icon size="16">{{ $vuetify.rtl ? 'fa-chevron-left' : 'fa-chevron-right' }}</v-icon>
        </v-btn>
      </template>
      <v-btn
        v-if="rotating"
        :title="$t(paused ? 'contentBlock.imageSlideshow.play' : 'contentBlock.imageSlideshow.pause')"
        :aria-label="$t(paused ? 'contentBlock.imageSlideshow.play' : 'contentBlock.imageSlideshow.pause')"
        :style="pauseStyle"
        class="block-image-slideshow-pause position-absolute white"
        icon
        @click="togglePause">
        <v-icon size="14">{{ paused ? 'fa-play' : 'fa-pause' }}</v-icon>
      </v-btn>
    </div>
    <div v-if="showDots" class="block-image-slideshow-dots d-flex justify-center mt-2">
      <v-btn
        v-for="(item, position) in images"
        :key="item.id"
        :aria-label="$t('contentBlock.imageSlideshow.show', {0: position + 1})"
        :aria-current="position === index ? 'true' : null"
        class="block-image-slideshow-dot"
        icon
        @click="show(position)">
        <v-icon :class="position === index ? 'primary--text' : 'icon-default-color'" size="10">fa-circle</v-icon>
      </v-btn>
    </div>
  </div>
</template>
<script>
import TabsRotation from '../../tabs/js/TabsRotation.js';
import {move, prepare} from '../js/ImageSlideshowMotion.js';

export default {
  // The rotation the Tabs play: it stops on a hovered or focused slideshow and on its pause button, and gives
  // `reducedMotion`
  mixins: [TabsRotation],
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
    index: 0,
    // 1 when the shown image replaces the one before it in the list, -1 for the one after it
    direction: 1,
    pointed: false,
    touchStart: null,
    ratio: null,
    // Whether the devices of the image drawer's module can be drawn: it is loaded for a slideshow that shows one
    devicesReady: false,
    // Whether that load ended, the devices drawn or not: a slideshow with a device shows its first image once it
    // knows how to draw it, so that the image does not change on its own at load
    devicesSettled: false,
    // The width of each drawn device divided by its height, by format and orientation
    deviceRatios: {},
  }),
  computed: {
    images() {
      return this.$imageSlideshowStyle.getVisibleImages(this.settings);
    },
    image() {
      return this.images[this.index] || this.images[0] || null;
    },
    sameTab() {
      return this.$imageSlideshowStyle.opensInSameTab(this.image) || !!this.image?.url?.startsWith?.('#');
    },
    // What makes the shown image a link, nothing for an image without one
    linkAttributes() {
      const url = this.image.url || null;
      return {
        'href': url,
        'target': url && !this.sameTab ? '_blank' : null,
        'rel': url && !this.sameTab ? 'noopener noreferrer' : null,
        'aria-label': url && !this.image.image.altText ? url : null,
      };
    },
    several() {
      return this.images.length > 1;
    },
    hasDevice() {
      return this.images.some(image => this.$imageSlideshowStyle.isDeviceImage(image));
    },
    frameColor() {
      return this.$imageSlideshowStyle.getSetting(this.settings, 'frameColor');
    },
    // The frame has the shape of its first image: of its device when it shows in one
    frameRatio() {
      const first = this.images[0];
      return (this.framed(first) && this.deviceRatio(first)) || this.ratio || this.$imageSlideshowStyle.DEFAULT_RATIO;
    },
    rotating() {
      return !!this.$imageSlideshowStyle.getSetting(this.settings, 'autoplay') && !this.reducedMotion && this.several;
    },
    duration() {
      return this.$imageSlideshowStyle.getInterval(this.settings);
    },
    showDots() {
      return this.several && !!this.$imageSlideshowStyle.getSetting(this.settings, 'showDots');
    },
    sliding() {
      return this.$imageSlideshowStyle.getTransition(this.settings) === 'slide';
    },
    // The side an image comes from, as a share of the frame's width: an image after the shown one comes from the end
    // of the line
    offset() {
      return this.direction * (this.$vuetify.rtl ? -100 : 100);
    },
    firstImageUrl() {
      return this.images[0] ? this.imageUrl(this.images[0]) : null;
    },
    nextImageUrl() {
      return this.several ? this.imageUrl(this.images[(this.index + 1) % this.images.length]) : null;
    },
    // The pause button stays in the corner at the end of the frame's last line
    pauseStyle() {
      return {
        bottom: '8px',
        [this.$vuetify.rtl ? 'left' : 'right']: '8px',
      };
    },
    frameStyle() {
      return {
        'aspect-ratio': `${this.frameRatio}`,
        // A device held vertically is taller than a window: its frame stays in view
        'max-height': this.framed(this.images[0]) ? this.$imageSlideshowStyle.MAX_FRAME_HEIGHT : null,
        // A device measures itself on the frame's height
        'container-type': 'size',
      };
    },
  },
  watch: {
    images() {
      if (this.index >= this.images.length) {
        this.index = 0;
      }
    },
    hasDevice: {
      immediate: true,
      handler() {
        if (this.hasDevice && !this.devicesReady) {
          window.require(['SHARED/imageCropper'], () => {
            this.devicesReady = true;
            this.devicesSettled = true;
          }, () => this.devicesSettled = true);
        }
      },
    },
    firstImageUrl: {
      immediate: true,
      handler() {
        this.readRatio();
      },
    },
    nextImageUrl: {
      immediate: true,
      handler() {
        // The next image is read while the shown one plays: it replaces it without an empty frame
        if (this.nextImageUrl) {
          new window.Image().src = this.nextImageUrl;
        }
      },
    },
  },
  methods: {
    imageUrl(image) {
      return this.$imageSlideshowStyle.getImageUrl(this.name, image.image.fileId);
    },
    framed(image) {
      return this.devicesReady && this.$imageSlideshowStyle.isDeviceImage(image);
    },
    deviceKey(image) {
      return `${image.format}-${this.$imageSlideshowStyle.getOrientation(image)}`;
    },
    // The shape of an image's device: of its screen until the device is drawn
    deviceRatio(image) {
      return this.deviceRatios[this.deviceKey(image)]
        || this.$imageFormatUtils.getDeviceScreenRatio(image.format, this.$imageSlideshowStyle.getOrientation(image));
    },
    // The frame keeps the shape of the first image, whatever image it shows
    readRatio() {
      this.ratio = null;
      const url = this.firstImageUrl;
      if (url) {
        const file = new window.Image();
        file.onload = () => {
          if (url === this.firstImageUrl && file.naturalWidth > 0 && file.naturalHeight > 0) {
            this.ratio = file.naturalWidth / file.naturalHeight;
          }
        };
        file.src = url;
      }
    },
    show(position) {
      if (position !== this.index) {
        this.direction = position > this.index ? 1 : -1;
        this.index = position;
      }
      this.elapsed = 0;
    },
    next() {
      const position = (this.index + 1) % this.images.length;
      this.show(position);
      this.direction = 1;
    },
    previous() {
      const position = (this.index + this.images.length - 1) % this.images.length;
      this.show(position);
      this.direction = -1;
    },
    enterPointer() {
      this.pointed = true;
      this.hovered = !!this.$imageSlideshowStyle.getSetting(this.settings, 'pauseOnHover');
    },
    leavePointer() {
      this.pointed = false;
      this.hovered = false;
    },
    startSwipe(event) {
      this.touchStart = event.changedTouches?.[0]?.clientX ?? null;
    },
    endSwipe(event) {
      const end = event.changedTouches?.[0]?.clientX;
      const distance = typeof end === 'number' && typeof this.touchStart === 'number' ? end - this.touchStart : 0;
      this.touchStart = null;
      if (this.several && Math.abs(distance) >= this.$imageSlideshowStyle.SWIPE_DISTANCE) {
        // A finger moving to the start of the line shows the next image
        if ((distance < 0) !== this.$vuetify.rtl) {
          this.next();
        } else {
          this.previous();
        }
      }
    },
    arrowStyle(forward) {
      return {
        'top': '50%',
        'transform': 'translateY(-50%)',
        [forward !== this.$vuetify.rtl ? 'right' : 'left']: '8px',
        // A hidden arrow stays reachable with the keyboard, which shows it
        'opacity': this.pointed || this.focused ? 1 : 0,
        'transition': this.reducedMotion ? 'none' : 'opacity 0.2s',
      };
    },
    beforeEnter(element) {
      if (!this.reducedMotion) {
        prepare(element, this.sliding, this.offset);
      }
    },
    enter(element, done) {
      if (this.reducedMotion) {
        done();
      } else {
        move(element, this.sliding, true, 0, done);
      }
    },
    leave(element, done) {
      if (this.reducedMotion) {
        done();
      } else {
        move(element, this.sliding, false, -this.offset, done);
      }
    },
  },
};
</script>
