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
  <v-icon
    v-if="type === 'check'"
    :color="checkColor"
    :aria-label="$t('contentBlock.comparisonTable.value.check')"
    class="block-comparison-table-check"
    role="img"
    size="20">
    fa-check
  </v-icon>
  <v-icon
    v-else-if="type === 'cross'"
    :color="crossColor"
    :aria-label="$t('contentBlock.comparisonTable.value.cross')"
    class="block-comparison-table-cross"
    role="img"
    size="20">
    fa-times
  </v-icon>
  <span
    v-else-if="type === 'text'"
    class="block-comparison-table-text text-body text-break">{{ value.text }}</span>
</template>
<script>
export default {
  props: {
    value: {
      type: Object,
      default: null,
    },
    checkColor: {
      type: String,
      default: null,
    },
    crossColor: {
      type: String,
      default: null,
    },
  },
  computed: {
    type() {
      return this.value?.type || null;
    },
  },
};
</script>
