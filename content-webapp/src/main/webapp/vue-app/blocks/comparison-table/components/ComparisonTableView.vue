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
  <block-comparison-table-column-view
    v-if="mobile"
    :columns="columns"
    :rows="rows"
    :check-color="checkColor"
    :cross-color="crossColor"
    class="block-comparison-table" />
  <block-comparison-table-grid
    v-else
    :columns="columns"
    :rows="rows"
    :check-color="checkColor"
    :cross-color="crossColor"
    :sticky-header="stickyHeader"
    class="block-comparison-table" />
</template>
<script>
export default {
  props: {
    settings: {
      type: Object,
      default: null,
    },
  },
  computed: {
    columns() {
      return this.$comparisonTableStyle.getVisibleColumns(this.settings).map(column => ({
        id: column.id,
        name: column.name,
        color: this.$comparisonTableStyle.getColumnColor(column),
      }));
    },
    rows() {
      return this.$comparisonTableStyle.getVisibleRows(this.settings);
    },
    mobile() {
      return this.$vuetify.breakpoint.smAndDown;
    },
    checkColor() {
      return this.$comparisonTableStyle.getCheckColor(this.settings);
    },
    crossColor() {
      return this.$comparisonTableStyle.getCrossColor(this.settings);
    },
    stickyHeader() {
      return (this.settings?.stickyHeader ?? this.$comparisonTableStyle.DEFAULTS.stickyHeader) === true;
    },
  },
};
</script>
