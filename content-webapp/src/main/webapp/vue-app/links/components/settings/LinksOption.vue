<!--
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
-->

<!-- A line of the display options: a label with its switch, or with the control given in the slot -->
<template>
  <div class="d-flex align-center mb-4">
    <div class="flex-grow-1 flex-shrink-1 text-color me-2">
      <div>
        {{ label }}
        <v-chip
          v-if="isNew"
          color="primary"
          class="ms-1 px-1"
          label
          x-small
          dark>
          {{ $t('links.label.new') }}
        </v-chip>
      </div>
      <div v-if="hint" class="text-subtitle">{{ hint }}</div>
    </div>
    <div v-if="$slots.default" class="flex-grow-0 flex-shrink-0">
      <slot></slot>
    </div>
    <v-switch
      v-else-if="value !== null"
      :input-value="value"
      :aria-label="label"
      class="my-0 me-n2 pt-0 flex-grow-0 flex-shrink-0"
      dense
      hide-details
      @change="$emit('input', !!$event)" />
  </div>
</template>
<script>
export default {
  props: {
    label: {
      type: String,
      default: null,
    },
    hint: {
      type: String,
      default: null,
    },
    // The switch's state, null for none
    value: {
      type: Boolean,
      default: null,
    },
    isNew: {
      type: Boolean,
      default: false,
    },
  },
};
</script>
