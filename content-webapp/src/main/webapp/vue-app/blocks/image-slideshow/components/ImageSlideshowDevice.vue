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
    class="block-image-slideshow-device-box d-flex align-center justify-center"
    style="width: 100%; height: 100%;">
    <div
      ref="device"
      :style="deviceStyle"
      class="block-image-slideshow-device flex-shrink-0">
      <image-frame-view
        :format="format"
        :orientation="orientation"
        :frame="frame">
        <slot></slot>
      </image-frame-view>
    </div>
  </div>
</template>
<script>
export default {
  props: {
    format: {
      type: String,
      default: null,
    },
    orientation: {
      type: String,
      default: null,
    },
    frameColor: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    // The width of the drawn device divided by its height, once it is drawn
    measured: null,
    resizeObserver: null,
  }),
  computed: {
    frame() {
      return {frameColor: this.frameColor};
    },
    // Until the device is drawn, it has the shape of its screen
    ratio() {
      return this.measured || this.$imageFormatUtils.getDeviceScreenRatio(this.format, this.orientation);
    },
    // A device is as wide as its box, or as wide as its box's height allows: it shows whole in a box of another shape
    deviceStyle() {
      return {width: `min(100%, calc(100cqh * ${this.ratio}))`};
    },
  },
  mounted() {
    // A device drawn in a hidden part of the page has no size yet: it is measured once it has one
    if (window.ResizeObserver) {
      this.resizeObserver = new window.ResizeObserver(() => this.measure());
      this.resizeObserver.observe(this.$refs.device);
    } else {
      this.$nextTick(() => this.measure());
    }
  },
  beforeDestroy() {
    this.resizeObserver?.disconnect?.();
  },
  methods: {
    // The shape of a device is the same at any width: it is measured once
    measure() {
      const device = this.$refs.device;
      if (!this.measured && device?.offsetWidth > 0 && device?.offsetHeight > 0) {
        this.measured = device.offsetWidth / device.offsetHeight;
        this.resizeObserver?.disconnect?.();
        this.$emit('ratio', this.measured);
      }
    },
  },
};
</script>
