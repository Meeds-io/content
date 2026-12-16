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

<!-- How the links are aligned: horizontally, and vertically as well in the Cards display -->
<template>
  <div>
    <div class="text-color mb-2">
      {{ $t('links.label.align') }}
    </div>
    <div class="d-flex mb-4">
      <div
        v-for="axis in axes"
        :key="axis.key"
        :aria-label="$t(axis.label)"
        class="col-6 pa-0"
        role="group">
        <v-radio-group
          :value="settings[axis.key]"
          class="mt-0 pa-0"
          hide-details
          @change="update(axis.key, $event)">
          <v-radio
            v-for="(label, alignment) in axis.labels"
            :key="alignment"
            :value="alignment"
            class="ma-0 pa-0">
            <template #label>
              <span class="text-body">{{ $t(label) }}</span>
            </template>
          </v-radio>
        </v-radio-group>
      </div>
    </div>
  </div>
</template>
<script>
import {isCards} from '../../js/linksDisplay.js';
import {syncRadios} from '../../js/syncRadios.js';

const V_ALIGN = {
  key: 'vAlign',
  label: 'links.label.align.vertical',
  labels: {
    START: 'links.label.top',
    CENTER: 'links.label.middle',
    END: 'links.label.bottom',
  },
};

export default {
  props: {
    settings: {
      type: Object,
      default: null,
    },
  },
  computed: {
    axes() {
      // The start is the left in a left-to-right page, the right in a right-to-left one
      const hAlign = {
        key: 'hAlign',
        label: 'links.label.align.horizontal',
        labels: {
          START: this.$vuetify.rtl ? 'links.label.right' : 'links.label.left',
          CENTER: 'links.label.center',
          END: this.$vuetify.rtl ? 'links.label.left' : 'links.label.right',
        },
      };
      return isCards(this.settings) ? [hAlign, V_ALIGN] : [hAlign];
    },
  },
  methods: {
    update(key, alignment) {
      this.$emit('update', key, alignment);
      syncRadios(this.$el);
    },
  },
};
</script>
