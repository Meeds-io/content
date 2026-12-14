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
  <table :style="tableStyle" class="block-comparison-table-grid">
    <colgroup>
      <col :style="{width: featureWidth}">
      <col
        v-for="column in columns"
        :key="column.id"
        :style="{width: columnWidth}">
    </colgroup>
    <thead>
      <tr>
        <td :style="headerStyle" class="block-comparison-table-corner"></td>
        <th
          v-for="column in columns"
          :key="column.id"
          :style="{...headerStyle, color: column.color}"
          class="block-comparison-table-column-name font-weight-bold text-center"
          scope="col">
          {{ column.name }}
        </th>
      </tr>
    </thead>
    <tbody
      v-for="(section, sectionIndex) in sections"
      :key="section.id"
      class="block-comparison-table-section">
      <tr v-if="section.group" class="block-comparison-table-group">
        <th
          :colspan="columns.length + 1"
          :style="groupStyle(sectionIndex)"
          class="block-comparison-table-group-title text-title text-start text-break"
          scope="rowgroup">
          {{ section.group.label }}
        </th>
      </tr>
      <tr
        v-for="(row, index) in section.rows"
        :key="row.id"
        class="block-comparison-table-row">
        <th
          :style="cellStyle(section, index)"
          class="block-comparison-table-feature text-body font-weight-normal text-start text-break"
          scope="row">
          {{ row.label }}
        </th>
        <td
          v-for="column in columns"
          :key="column.id"
          :style="cellStyle(section, index)"
          class="block-comparison-table-value text-center">
          <block-comparison-table-value
            :value="row.values[column.id]"
            :check-color="checkColor"
            :cross-color="crossColor" />
        </td>
      </tr>
    </tbody>
  </table>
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
    stickyHeader: {
      type: Boolean,
      default: false,
    },
  },
  data: () => ({
    backgroundColor: null,
    stickyTop: 0,
  }),
  computed: {
    tableStyle() {
      // Separate borders: a collapsed one does not follow a sticky cell
      return {'width': '100%', 'table-layout': 'fixed', 'border-collapse': 'separate', 'border-spacing': 0};
    },
    sections() {
      // A body of rows per group, which its title heads: the features above the first group have none
      return this.$comparisonTableStyle.getSections(this.rows);
    },
    featureWidth() {
      return `${this.$comparisonTableStyle.FEATURE_WIDTH}%`;
    },
    columnWidth() {
      // The columns share what the features leave, evenly
      return `${(100 - this.$comparisonTableStyle.FEATURE_WIDTH) / (this.columns.length || 1)}%`;
    },
    headerStyle() {
      const style = {
        'padding': '20px 5px',
        'vertical-align': 'bottom',
        'font-size': '22px',
        'line-height': 'normal',
        'overflow-wrap': 'break-word',
        'border-bottom': this.$comparisonTableStyle.DIVIDER,
      };
      return this.stickyHeader ? {
        ...style,
        'position': 'sticky',
        'top': `${this.stickyTop}px`,
        'z-index': 1,
        // The rows scroll under the header: it is painted with the color behind the table
        'background-color': this.backgroundColor,
      } : style;
    },
  },
  mounted() {
    this.backgroundColor = this.$comparisonTableStyle.getBackgroundColor(this.$el);
    this.stickyTop = this.$comparisonTableStyle.getStickyTop(this.$el);
  },
  methods: {
    groupStyle(sectionIndex) {
      const style = {'padding': '24px 0 6px'};
      if (sectionIndex > 0) {
        // A line separates a group from the rows above it
        style['border-top'] = this.$comparisonTableStyle.DIVIDER;
      }
      return style;
    },
    cellStyle(section, index) {
      return {
        'height': '34px',
        'padding': index === section.rows.length - 1 ? '0 0 16px' : 0,
        'vertical-align': 'middle',
      };
    },
  },
};
</script>
