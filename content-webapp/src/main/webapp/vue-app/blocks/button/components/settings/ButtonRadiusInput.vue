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
  <div class="block-button-radius">
    <v-radio-group
      v-model="mode"
      class="my-0"
      hide-details
      row>
      <v-radio
        :label="$t('contentBlock.button.radius.all')"
        value="all"
        class="block-button-radius-all" />
      <v-radio
        :label="$t('contentBlock.button.radius.each')"
        value="each"
        class="block-button-radius-each" />
    </v-radio-group>
    <div v-if="mode === 'all'" class="d-flex align-center mt-2">
      <div class="flex-grow-1 text-color">{{ $t('contentBlock.button.radius.all') }}</div>
      <number-input
        :value="value.topLeft"
        :min="0"
        :max="100"
        :step="1"
        class="ms-auto"
        @input="setAll" />
    </div>
    <template v-else>
      <div
        v-for="corner in corners"
        :key="corner"
        class="d-flex align-center mt-2">
        <div class="flex-grow-1 text-color">{{ $t(`contentBlock.button.radius.${corner}`) }}</div>
        <number-input
          :value="value[corner]"
          :min="0"
          :max="100"
          :step="1"
          class="ms-auto"
          @input="setCorner(corner, $event)" />
      </div>
    </template>
  </div>
</template>
<script>
export default {
  props: {
    value: {
      type: Object,
      default: null,
    },
  },
  data: () => ({
    mode: 'all',
    corners: ['topLeft', 'topRight', 'bottomRight', 'bottomLeft'],
  }),
  watch: {
    mode() {
      if (this.mode === 'all') {
        this.setAll(this.value.topLeft);
      }
    },
  },
  created() {
    const values = this.corners.map(corner => this.value[corner]);
    this.mode = values.every(radius => radius === values[0]) ? 'all' : 'each';
  },
  methods: {
    setAll(radius) {
      this.$emit('input', {topLeft: radius, topRight: radius, bottomRight: radius, bottomLeft: radius});
    },
    setCorner(corner, radius) {
      this.$emit('input', {...this.value, [corner]: radius});
    },
  },
};
</script>
