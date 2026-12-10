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
  <div class="block-comparison-table-value-input mt-4">
    <div class="text-body font-weight-bold text-start text-truncate">{{ name }}</div>
    <v-radio-group
      ref="types"
      :value="value.type"
      :aria-label="name"
      class="my-0"
      hide-details
      row
      @change="update({type: $event})">
      <v-radio
        v-for="type in $comparisonTableStyle.CELL_TYPES"
        :key="type"
        :label="$t(`contentBlock.comparisonTable.row.value.${type}`)"
        :value="type"
        :class="`block-comparison-table-value-${type}`" />
    </v-radio-group>
    <translation-text-field
      v-if="value.type === 'text'"
      :id="`blockComparisonTableValueText${index}`"
      :value="value.text"
      :maxlength="$comparisonTableStyle.MAX_CELL_TEXT_LENGTH"
      drawer-title="contentBlock.comparisonTable.row.value.text.translation"
      class="width-auto flex-grow-1 mt-2 block-comparison-table-value-text-input"
      no-expand-icon
      back-icon
      @input="update({text: $event})" />
  </div>
</template>
<script>
export default {
  props: {
    // The value of a feature in a column: its type and, for a text, the text per language
    value: {
      type: Object,
      default: () => ({type: null, text: {}}),
    },
    // The name of the column
    name: {
      type: String,
      default: null,
    },
    index: {
      type: Number,
      default: 0,
    },
  },
  watch: {
    'value.type'() {
      // A screen reader announces each input's native checked, which the browser restores after the radio's click:
      // it is set once the click is over
      window.setTimeout(() => {
        this.$refs.types?.$el?.querySelectorAll?.('input[type="radio"]')
          ?.forEach?.((input, index) => input.checked = this.$comparisonTableStyle.CELL_TYPES[index] === this.value.type);
      });
    },
  },
  methods: {
    update(change) {
      this.$emit('input', {...this.value, ...change});
    },
  },
};
</script>
