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
    class="block-comparison-table-group-drawer"
    allow-expand
    go-back-button
    eager
    @closed="group = null">
    <template slot="title">
      {{ $t(original ? 'contentBlock.comparisonTable.group.editTitle' : 'contentBlock.comparisonTable.group.addTitle') }}
    </template>
    <template v-if="group" #content>
      <v-form class="pa-4" @submit.prevent="apply">
        <div class="text-header mb-2">{{ $t('contentBlock.comparisonTable.group.name') }}</div>
        <translation-text-field
          id="blockComparisonTableGroupName"
          v-model="group.label"
          :maxlength="$comparisonTableStyle.MAX_ROW_LABEL_LENGTH"
          drawer-title="contentBlock.comparisonTable.group.name.translation"
          class="width-auto flex-grow-1 block-comparison-table-group-name-input"
          no-expand-icon
          back-icon />
        <div class="text-subtitle mt-2 block-comparison-table-group-help">
          {{ $t('contentBlock.comparisonTable.group.help') }}
        </div>
      </v-form>
    </template>
    <template #footer>
      <div class="d-flex">
        <v-btn
          class="btn ms-auto me-2 block-comparison-table-group-cancel"
          @click="close">
          {{ $t('contentBlock.label.cancel') }}
        </v-btn>
        <v-btn
          :disabled="!hasName"
          class="btn primary block-comparison-table-group-apply"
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
    group: null,
    original: null,
  }),
  computed: {
    hasName() {
      return Object.values(this.group?.label || {}).some(value => value?.trim?.());
    },
  },
  methods: {
    open(group) {
      this.original = group || null;
      this.group = this.$comparisonTableStyle.toEditedRow(group, [], this.$comparisonTableStyle.GROUP);
      this.$refs.drawer.open();
    },
    apply() {
      if (!this.hasName) {
        return;
      }
      this.$emit('apply', this.group);
      this.close();
    },
    close() {
      this.$refs.drawer.close();
    },
  },
};
</script>
