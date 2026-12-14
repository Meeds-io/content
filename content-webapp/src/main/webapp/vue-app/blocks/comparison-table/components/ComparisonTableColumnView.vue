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
  <div class="block-comparison-table-column-view">
    <div
      v-if="columns.length > 1"
      :aria-label="$t('contentBlock.comparisonTable.columnChoice')"
      :style="toggleStyle"
      class="block-comparison-table-toggle d-flex light-grey-background-color"
      role="radiogroup">
      <button
        v-for="(column, index) in columns"
        :key="column.id"
        ref="options"
        :aria-checked="column.id === selectedId ? 'true' : 'false'"
        :tabindex="column.id === selectedId ? 0 : -1"
        :style="optionStyle(column)"
        :class="column.id === selectedId && 'block-comparison-table-toggle-selected white'"
        class="block-comparison-table-toggle-option flex-grow-1 flex-shrink-1 font-weight-bold text-truncate"
        type="button"
        role="radio"
        @click="select(index)"
        @keydown.left.prevent="select(index + ($vuetify.rtl ? 1 : -1), true)"
        @keydown.right.prevent="select(index + ($vuetify.rtl ? -1 : 1), true)"
        @keydown.up.prevent="select(index - 1, true)"
        @keydown.down.prevent="select(index + 1, true)">
        {{ column.name }}
      </button>
    </div>
    <div
      v-else-if="selected"
      :style="{color: selected.color}"
      class="block-comparison-table-column-name text-title text-break">
      {{ selected.name }}
    </div>
    <div
      v-for="(row, index) in rows"
      :key="row.id"
      :style="rowStyle(index)"
      :class="row.kind === 'group' ? 'block-comparison-table-group' : 'block-comparison-table-row'">
      <div
        v-if="row.kind === 'group'"
        class="block-comparison-table-group-title text-body font-weight-bold text-start text-break">
        {{ row.label }}
      </div>
      <div v-else class="d-flex align-center">
        <span class="block-comparison-table-feature text-body text-start text-break flex-grow-1 me-2">{{ row.label }}</span>
        <span class="block-comparison-table-value flex-shrink-0 text-end">
          <block-comparison-table-value
            :value="selected && row.values[selected.id]"
            :check-color="checkColor"
            :cross-color="crossColor" />
        </span>
      </div>
    </div>
  </div>
</template>
<script>
export default {
  props: {
    columns: {
      type: Array,
      default: () => [],
    },
    rows: {
      type: Array,
      default: () => [],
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
  data: () => ({
    chosenId: null,
  }),
  computed: {
    selected() {
      // The column a visitor picked, the first one until then or once it is gone
      return this.columns.find(column => column.id === this.chosenId) || this.columns[0] || null;
    },
    selectedId() {
      return this.selected?.id || null;
    },
    toggleStyle() {
      return {'gap': '4px', 'padding': '4px', 'border-radius': '999px'};
    },
  },
  methods: {
    select(index, focus) {
      const count = this.columns.length;
      const column = this.columns[(index + count) % count];
      if (!column) {
        return;
      }
      this.chosenId = column.id;
      if (focus) {
        // The arrow keys move the choice and the focus together, as in a group of radio buttons
        this.$nextTick(() => this.$refs.options?.[this.columns.indexOf(column)]?.focus?.());
      }
    },
    optionStyle(column) {
      const selected = column.id === this.selectedId;
      return {
        'min-width': 0,
        'padding': '8px 6px',
        'border-radius': '999px',
        'font-size': '12px',
        'line-height': '14px',
        'color': selected ? column.color : 'var(--allPagesGreyColorLighten1, #707070)',
        'box-shadow': selected ? '0 1px 3px rgba(0, 0, 0, 0.12)' : 'none',
      };
    },
    rowStyle(index) {
      const style = {'margin-top': '10px'};
      if (index === 0 || this.$comparisonTableStyle.hasDivider(this.rows, index)) {
        style['padding-top'] = '10px';
        style['border-top'] = this.$comparisonTableStyle.DIVIDER;
      }
      return style;
    },
  },
};
</script>
