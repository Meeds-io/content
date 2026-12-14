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
  <div class="d-flex align-center mt-4">
    <div class="text-header text-start flex-grow-1">{{ $t(labelKey) }}</div>
    <v-switch
      ref="input"
      :input-value="value"
      :aria-label="$t(labelKey)"
      :class="`${classPrefix}-${name}`"
      class="my-0 ms-auto"
      hide-details
      @change="$emit('input', !!$event)" />
  </div>
</template>
<script>
export default {
  props: {
    value: {
      type: Boolean,
      default: false,
    },
    // The name of the setting, as the suffix of the switch's class
    name: {
      type: String,
      default: null,
    },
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
      // A screen reader announces the input's native checked, which the browser restores after the switch's click:
      // it is set once the click is over
      window.setTimeout(() => {
        const input = this.$refs.input?.$el?.querySelector?.('input');
        if (input) {
          input.checked = !!this.value;
        }
      });
    },
  },
};
</script>
