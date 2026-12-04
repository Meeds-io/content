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
  <styling-border-radius-input
    v-model="corners"
    :class="`${classPrefix}-radius`"
    class="mt-4"
    @refresh="update" />
</template>
<script>
export default {
  props: {
    value: {
      type: Object,
      default: null,
    },
    classPrefix: {
      type: String,
      default: 'block',
    },
  },
  data: () => ({
    corners: null,
  }),
  created() {
    // The shared radius input edits the four corners of the object it is given
    this.corners = {
      radiusTopLeft: this.value?.topLeft ?? null,
      radiusTopRight: this.value?.topRight ?? null,
      radiusBottomRight: this.value?.bottomRight ?? null,
      radiusBottomLeft: this.value?.bottomLeft ?? null,
    };
  },
  methods: {
    update() {
      const radius = [this.corners.radiusTopLeft, this.corners.radiusTopRight, this.corners.radiusBottomRight, this.corners.radiusBottomLeft];
      // Switched off, the block keeps the corners of the site's theme
      this.$emit('input', radius.every(Number.isInteger) ? {
        topLeft: radius[0],
        topRight: radius[1],
        bottomRight: radius[2],
        bottomLeft: radius[3],
      } : null);
    },
  },
};
</script>
