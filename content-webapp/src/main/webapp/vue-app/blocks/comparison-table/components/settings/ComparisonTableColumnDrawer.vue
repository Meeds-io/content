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
  <exo-drawer
    ref="drawer"
    v-model="drawer"
    :right="!$vuetify.rtl"
    class="block-comparison-table-column-drawer"
    allow-expand
    go-back-button
    eager
    @closed="column = null">
    <template slot="title">
      {{ $t(original ? 'contentBlock.comparisonTable.column.editTitle' : 'contentBlock.comparisonTable.column.addTitle') }}
    </template>
    <template v-if="column" #content>
      <v-form class="pa-4" @submit.prevent="apply">
        <div class="text-header mb-2">{{ $t('contentBlock.comparisonTable.column.name') }}</div>
        <translation-text-field
          id="blockComparisonTableColumnName"
          v-model="column.name"
          :maxlength="$comparisonTableStyle.MAX_COLUMN_NAME_LENGTH"
          drawer-title="contentBlock.comparisonTable.column.name.translation"
          class="width-auto flex-grow-1 block-comparison-table-column-name-input"
          no-expand-icon
          back-icon />
        <div class="mt-4">
          <styling-color-picker
            :value="column.color"
            :placeholder="defaultColor"
            :label="$t('contentBlock.comparisonTable.column.color')"
            class="block-comparison-table-column-color"
            resettable
            @input="column.color = $event || null" />
        </div>
        <v-alert
          v-if="lowContrast"
          type="warning"
          class="mt-2 mb-0 block-comparison-table-column-contrast-warning"
          dense
          outlined
          text>
          {{ $t('contentBlock.warning.lowContrast') }}
        </v-alert>
      </v-form>
    </template>
    <template #footer>
      <div class="d-flex">
        <v-btn
          class="btn ms-auto me-2 block-comparison-table-column-cancel"
          @click="close">
          {{ $t('contentBlock.label.cancel') }}
        </v-btn>
        <v-btn
          :disabled="!hasName"
          class="btn primary block-comparison-table-column-apply"
          @click="apply">
          {{ $t('contentBlock.label.apply') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
export default {
  data: () => ({
    drawer: false,
    column: null,
    original: null,
  }),
  computed: {
    hasName() {
      return Object.values(this.column?.name || {}).some(value => value?.trim?.());
    },
    defaultColor() {
      return this.column && this.$blockColors.getPrimaryColor();
    },
    lowContrast() {
      // The name shows in its color on the application's background
      const color = this.column?.color || this.defaultColor;
      return !!color && this.$blockColors.hasLowContrast(color, [this.$comparisonTableStyle.getBackgroundColor(this.$root.$el)]);
    },
  },
  methods: {
    open(column) {
      this.original = column || null;
      this.column = this.$comparisonTableStyle.toEditedColumn(column);
      this.$refs.drawer.open();
    },
    apply() {
      if (!this.hasName) {
        return;
      }
      this.$emit('apply', this.column);
      this.close();
    },
    close() {
      this.$refs.drawer.close();
    },
  },
};
</script>
