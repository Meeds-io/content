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
  <div :class="`${classPrefix}-${name}-input`">
    <div class="text-header mt-4 mb-2">{{ $t(labelKey) }}</div>
    <v-radio-group
      :value="value"
      class="my-0"
      hide-details
      row
      @change="$emit('input', $event)">
      <v-radio
        v-for="choice in choices"
        :key="choice"
        :label="$t(`${labelKey}.${choice}`)"
        :value="choice"
        :class="`${classPrefix}-${name}-${choice}`" />
    </v-radio-group>
  </div>
</template>
<script>
export default {
  props: {
    value: {
      type: [String, Number],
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
    // The label of the input, and with '.<choice>' the label of each choice
    labelKey: {
      type: String,
      default: null,
    },
    classPrefix: {
      type: String,
      default: 'block',
    },
  },
  watch: {
    value() {
      // A screen reader announces each input's native checked, which the browser restores after the radio's click:
      // it is set once the click is over
      window.setTimeout(() => {
        this.$el?.querySelectorAll?.('input[type="radio"]')
          ?.forEach?.((input, index) => input.checked = this.choices[index] === this.value);
      });
    },
  },
};
</script>
