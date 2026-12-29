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
  <div :class="`${classPrefix}-link-input`">
    <div class="text-header mt-4 mb-2">{{ $t(labelKey) }}</div>
    <v-text-field
      :value="url"
      :rules="rules"
      :placeholder="$t(placeholderKey)"
      :aria-label="$t(labelKey)"
      :class="`${classPrefix}-link-field`"
      class="pt-0"
      maxlength="2000"
      type="text"
      outlined
      dense
      @input="$emit('update:url', $event)" />
    <section-anchor-suggestions
      :value="url"
      @select="$emit('update:url', $event)" />
    <div
      v-if="sameTabSwitch"
      class="d-flex align-center mt-2">
      <div class="text-body text-start flex-grow-1">{{ $t(sameTabKey) }}</div>
      <v-switch
        ref="sameTabInput"
        :input-value="sameTab"
        :aria-label="$t(sameTabKey)"
        :class="`${classPrefix}-same-tab`"
        class="my-0 ms-auto"
        hide-details
        @change="$emit('update:same-tab', !!$event)" />
    </div>
    <v-checkbox
      v-else
      ref="sameTabInput"
      :input-value="sameTab"
      :label="$t(sameTabKey)"
      :class="`${classPrefix}-same-tab`"
      class="mt-0"
      hide-details
      @change="$emit('update:same-tab', !!$event)" />
  </div>
</template>
<script>
import {ALLOWED_LINK} from '../js/BlockTexts.js';

export default {
  props: {
    url: {
      type: String,
      default: null,
    },
    sameTab: {
      type: Boolean,
      default: false,
    },
    labelKey: {
      type: String,
      default: null,
    },
    placeholderKey: {
      type: String,
      default: null,
    },
    sameTabKey: {
      type: String,
      default: null,
    },
    classPrefix: {
      type: String,
      default: 'block',
    },
    // The same-tab choice as a switch at the end of its row, a checkbox otherwise
    sameTabSwitch: {
      type: Boolean,
      default: false,
    },
  },
  watch: {
    sameTab() {
      // A screen reader announces the input's native checked, which the browser restores after the click on the
      // switch or the checkbox: it is set once the click is over
      window.setTimeout(() => {
        const input = this.$refs.sameTabInput?.$el?.querySelector?.('input');
        if (input) {
          input.checked = !!this.sameTab;
        }
      });
    },
  },
  computed: {
    rules() {
      return [
        v => !v?.trim()?.length || ALLOWED_LINK.test(v.trim()) || this.$t('contentBlock.error.invalidUrl'),
      ];
    },
  },
};
</script>
