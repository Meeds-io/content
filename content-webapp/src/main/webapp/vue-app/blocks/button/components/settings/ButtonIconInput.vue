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
  <div class="block-button-icon-input">
    <div class="text-header mt-4 mb-2">{{ $t('contentBlock.button.icon') }}</div>
    <v-radio-group
      :value="value.position"
      class="my-0"
      hide-details
      row
      @change="set('position', $event)">
      <v-radio
        v-for="position in $buttonStyle.ICON_POSITIONS"
        :key="position"
        :label="$t(`contentBlock.button.icon.${position}`)"
        :value="position"
        :class="`block-button-icon-${position}`" />
    </v-radio-group>
    <template v-if="value.position !== 'none'">
      <div class="text-header mt-4 mb-2">{{ $t('contentBlock.button.icon.update') }}</div>
      <div class="d-flex align-center">
        <v-icon :size="24" class="me-4 icon-default-color">{{ value.name }}</v-icon>
        <font-icon-input
          :value="value.name"
          class="my-auto block-button-icon-choose"
          button-label="contentBlock.button.icon.choose"
          no-label
          no-icon
          no-default
          @input="set('name', $event)" />
      </div>
      <div class="d-flex align-center mt-2">
        <div class="flex-grow-1 text-start text-color">{{ $t('contentBlock.button.icon.size') }}</div>
        <number-input
          :value="value.size"
          :min="8"
          :max="96"
          :step="1"
          class="ms-auto block-button-icon-size"
          @input="set('size', $event)" />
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
  methods: {
    set(field, fieldValue) {
      this.$emit('input', {...this.value, [field]: fieldValue});
    },
  },
};
</script>
