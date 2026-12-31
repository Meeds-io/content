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
  <!-- The frame always takes the whole width of its parent: the box is what limits a device held vertically -->
  <div
    v-if="framed && frameReady"
    :style="boxStyle"
    class="block-tabs-media-box mx-auto">
    <image-frame-view
      :format="device ? tab.format : null"
      :orientation="orientation"
      :frame="$tabsStyle.getFrame(settings, tab)"
      class="block-tabs-media-frame">
      <block-tabs-media-content
        ref="content"
        :tab="tab"
        :name="name"
        :device="device"
        framed
        @update:video-in-use="$emit('update:video-in-use', $event)" />
    </image-frame-view>
  </div>
  <block-tabs-media-content
    v-else-if="!framed || frameSettled"
    ref="content"
    :tab="tab"
    :name="name"
    @update:video-in-use="$emit('update:video-in-use', $event)" />
</template>
<script>
export default {
  props: {
    tab: {
      type: Object,
      default: null,
    },
    name: {
      type: String,
      default: null,
    },
    settings: {
      type: Object,
      default: null,
    },
  },
  data: () => ({
    // Whether the frame of the image drawer's module can be drawn: it is loaded for a media that shows in one
    frameReady: false,
    // Whether that load ended, the frame drawn or not: a framed media shows once it knows, so that it does not change
    // on its own at load
    frameSettled: false,
  }),
  computed: {
    framed() {
      return this.$tabsStyle.isFramed(this.settings, this.tab);
    },
    device() {
      return this.$tabsStyle.isDeviceImage(this.tab);
    },
    orientation() {
      return this.$tabsStyle.getOrientation(this.tab);
    },
    boxStyle() {
      if (this.orientation !== 'vertical') {
        return null;
      }
      const ratio = this.$imageFormatUtils.getDeviceScreenRatio(this.tab.format, this.orientation);
      return {maxWidth: `${Math.round(this.$tabsStyle.VERTICAL_DEVICE_HEIGHT * ratio)}px`};
    },
  },
  watch: {
    framed: {
      immediate: true,
      handler() {
        if (this.framed && !this.frameReady) {
          window.require(['SHARED/imageCropper'], () => {
            this.frameReady = true;
            this.frameSettled = true;
          }, () => this.frameSettled = true);
        }
      },
    },
  },
  methods: {
    stop() {
      this.$refs.content?.stop();
    },
  },
};
</script>
