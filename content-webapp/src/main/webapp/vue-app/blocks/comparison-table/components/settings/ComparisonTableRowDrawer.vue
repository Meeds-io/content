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
    class="block-comparison-table-row-drawer"
    allow-expand
    go-back-button
    eager
    @closed="row = null">
    <template slot="title">
      {{ $t(original ? 'contentBlock.comparisonTable.row.editTitle' : 'contentBlock.comparisonTable.row.addTitle') }}
    </template>
    <template v-if="row" #content>
      <v-form class="pa-4" @submit.prevent="apply">
        <div class="text-header mb-2">{{ $t('contentBlock.comparisonTable.row.feature') }}</div>
        <translation-text-field
          id="blockComparisonTableRowFeature"
          v-model="row.label"
          :maxlength="$comparisonTableStyle.MAX_ROW_LABEL_LENGTH"
          drawer-title="contentBlock.comparisonTable.row.feature.translation"
          class="width-auto flex-grow-1 block-comparison-table-row-feature-input"
          no-expand-icon
          back-icon />

        <template v-if="groups.length">
          <div class="text-header mt-4 mb-2">{{ $t('contentBlock.comparisonTable.row.group') }}</div>
          <v-select
            v-model="groupId"
            :items="groupItems"
            :aria-label="$t('contentBlock.comparisonTable.row.group')"
            class="pt-0 mt-0 block-comparison-table-row-group-input"
            hide-details
            outlined
            dense />
        </template>

        <template v-if="columns.length">
          <div class="text-header mt-4">{{ $t('contentBlock.comparisonTable.row.values') }}</div>
          <block-comparison-table-value-input
            v-for="(column, index) in columns"
            :key="column.id"
            v-model="row.values[column.id]"
            :name="columnName(column)"
            :index="index" />
          <div class="text-subtitle mt-4 block-comparison-table-row-help">
            {{ $t('contentBlock.comparisonTable.row.help') }}
          </div>
        </template>
        <div v-else class="text-subtitle mt-4 block-comparison-table-row-no-column">
          {{ $t('contentBlock.comparisonTable.row.noColumn') }}
        </div>
      </v-form>
    </template>
    <template #footer>
      <div class="d-flex">
        <v-btn
          class="btn ms-auto me-2 block-comparison-table-row-cancel"
          @click="close">
          {{ $t('contentBlock.label.cancel') }}
        </v-btn>
        <v-btn
          :disabled="!hasFeature"
          class="btn primary block-comparison-table-row-apply"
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
    row: null,
    original: null,
    groupId: '',
    columns: [],
    groups: [],
  }),
  computed: {
    hasFeature() {
      return Object.values(this.row?.label || {}).some(value => value?.trim?.());
    },
    groupItems() {
      return [
        {value: '', text: this.$t('contentBlock.comparisonTable.row.noGroup')},
        ...this.groups.map(group => ({value: group.id, text: this.text(group.label)})),
      ];
    },
  },
  methods: {
    open(row, settings) {
      this.original = row || null;
      this.columns = settings.columns;
      this.groups = this.$comparisonTableStyle.getGroups(settings.rows);
      this.row = this.$comparisonTableStyle.toEditedRow(row, this.columns);
      // A new feature joins the last group
      this.groupId = row
        ? this.$comparisonTableStyle.getGroupId(settings.rows, row.id)
        : (this.groups[this.groups.length - 1]?.id || '');
      this.$refs.drawer.open();
    },
    text(texts) {
      return this.$comparisonTableStyle.getText(texts, this.$root.language, this.$root.defaultLanguage);
    },
    columnName(column) {
      return this.text(column.name) || this.$t('contentBlock.comparisonTable.untitledColumn');
    },
    apply() {
      if (!this.hasFeature) {
        return;
      }
      this.$emit('apply', this.row, this.groupId);
      this.close();
    },
    close() {
      this.$refs.drawer.close();
    },
  },
};
</script>
