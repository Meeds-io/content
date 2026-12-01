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
  <div :class="`block-button-${name}-input`">
    <div class="text-header mt-4 mb-2">{{ $t(`contentBlock.button.${name}`) }}</div>
    <v-radio-group
      :value="value"
      class="my-0"
      hide-details
      row
      @change="$emit('input', $event)">
      <v-radio
        v-for="choice in choices"
        :key="choice"
        :label="$t(`contentBlock.button.${name}.${choice}`)"
        :value="choice"
        :class="`block-button-${name}-${choice}`" />
    </v-radio-group>
  </div>
</template>
<script>
export default {
  props: {
    value: {
      type: String,
      default: null,
    },
    choices: {
      type: Array,
      default: () => [],
    },
    name: {
      type: String,
      default: null,
    },
  },
};
</script>
