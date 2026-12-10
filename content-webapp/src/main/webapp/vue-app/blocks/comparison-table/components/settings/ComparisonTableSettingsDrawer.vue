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
  <div>
    <exo-drawer
      ref="drawer"
      v-model="drawer"
      :right="!$vuetify.rtl"
      :loading="loading || saving"
      :confirm-close="modified"
      :confirm-close-labels="confirmCloseLabels"
      class="block-comparison-table-settings-drawer"
      allow-expand
      eager
      @closed="reset">
      <template slot="title">
        {{ $t('contentBlock.comparisonTable.drawer.title') }}
      </template>
      <template v-if="settings" #content>
        <v-form class="pa-4" @submit.prevent="save">
          <div class="text-header mb-2">{{ $t('contentBlock.comparisonTable.columns') }}</div>
          <block-item-list
            :items="settings.columns"
            :max="$comparisonTableStyle.MAX_COLUMNS"
            add-label-key="contentBlock.comparisonTable.addColumn"
            class="block-comparison-table-columns-input"
            @input="settings.columns = $event"
            @edit="editColumn(settings.columns[$event])"
            @add="editColumn()">
            <template #default="{item}">
              {{ label(item.name) || $t('contentBlock.comparisonTable.untitledColumn') }}
            </template>
          </block-item-list>

          <div class="text-header mt-4 mb-2">{{ $t('contentBlock.comparisonTable.rows') }}</div>
          <block-item-list
            :items="settings.rows"
            :item-class="rowClass"
            class="block-comparison-table-rows-input"
            no-add
            @input="settings.rows = $event"
            @edit="editRow(settings.rows[$event])">
            <template #default="{item}">
              <span v-if="item.kind === 'group'" class="font-weight-bold">
                {{ $t('contentBlock.comparisonTable.groupLabel', {0: label(item.label)}) }}
              </span>
              <template v-else>{{ label(item.label) || $t('contentBlock.comparisonTable.untitledRow') }}</template>
            </template>
          </block-item-list>
          <div v-if="settings.rows.length < $comparisonTableStyle.MAX_ROWS" class="d-flex flex-wrap mt-2">
            <v-btn
              class="btn block-comparison-table-add-row me-2"
              text
              @click="editRow()">
              <v-icon size="14" class="me-2">fa-plus</v-icon>
              {{ $t('contentBlock.comparisonTable.addRow') }}
            </v-btn>
            <v-btn
              class="btn block-comparison-table-add-group"
              text
              @click="editGroup()">
              <v-icon size="14" class="me-2">fa-plus</v-icon>
              {{ $t('contentBlock.comparisonTable.addGroup') }}
            </v-btn>
          </div>

          <div
            v-for="color in colors"
            :key="color.key"
            class="mt-4">
            <styling-color-picker
              :value="settings[color.key]"
              :placeholder="color.fallback"
              :label="$t(`contentBlock.comparisonTable.${color.key}`)"
              :class="`block-comparison-table-${color.name}-color`"
              resettable
              @input="settings[color.key] = $event || null" />
            <v-alert
              v-if="color.lowContrast"
              :class="`block-comparison-table-${color.name}-contrast-warning`"
              type="warning"
              class="mt-2 mb-0"
              dense
              outlined
              text>
              {{ $t(`contentBlock.comparisonTable.${color.key}.lowContrast`) }}
            </v-alert>
          </div>

          <div class="d-flex align-center mt-4">
            <div class="text-header text-start flex-grow-1">{{ $t('contentBlock.comparisonTable.stickyHeader') }}</div>
            <v-switch
              ref="stickyHeader"
              v-model="settings.stickyHeader"
              :aria-label="$t('contentBlock.comparisonTable.stickyHeader')"
              class="my-0 ms-auto block-comparison-table-sticky-header"
              hide-details />
          </div>
        </v-form>
      </template>
      <template #footer>
        <div class="d-flex">
          <v-btn
            class="btn ms-auto me-2 block-comparison-table-cancel"
            @click="close">
            {{ $t('contentBlock.label.cancel') }}
          </v-btn>
          <v-btn
            :disabled="!modified"
            :loading="saving"
            class="btn primary block-comparison-table-save"
            @click="save">
            {{ $t('contentBlock.label.apply') }}
          </v-btn>
        </div>
      </template>
    </exo-drawer>
    <block-comparison-table-column-drawer
      ref="columnDrawer"
      @apply="applyColumn" />
    <block-comparison-table-row-drawer
      ref="rowDrawer"
      @apply="applyRow" />
    <block-comparison-table-group-drawer
      ref="groupDrawer"
      @apply="applyGroup" />
  </div>
</template>
<script>
export default {
  data: () => ({
    drawer: false,
    loading: false,
    saving: false,
    settings: null,
    originalSettings: null,
  }),
  computed: {
    modified() {
      return !!this.settings && JSON.stringify(this.settings) !== this.originalSettings;
    },
    colors() {
      // The checks and the crosses show in their color on the application's background
      const background = this.settings && this.$comparisonTableStyle.getBackgroundColor(this.$root.$el);
      return !this.settings ? [] : [
        {key: 'checkColor', name: 'check', fallback: this.$comparisonTableStyle.DEFAULT_CHECK_COLOR},
        {key: 'crossColor', name: 'cross', fallback: this.$comparisonTableStyle.DEFAULT_CROSS_COLOR},
      ].map(color => ({
        ...color,
        // The warning is about a color the editor chose: the default one is the platform's
        lowContrast: !!this.settings[color.key] && this.$blockColors.hasLowContrast(this.settings[color.key], [background]),
      }));
    },
    confirmCloseLabels() {
      return {
        title: this.$t('contentBlock.title.confirmClose'),
        message: this.$t('contentBlock.message.confirmClose'),
        ok: this.$t('confirm.yes'),
        cancel: this.$t('confirm.no'),
      };
    },
  },
  watch: {
    'settings.stickyHeader'() {
      // A screen reader announces the input's native checked, which the browser restores after the switch's click:
      // it is set once the click is over
      window.setTimeout(() => {
        const input = this.$refs.stickyHeader?.$el?.querySelector?.('input');
        if (input && this.settings) {
          input.checked = !!this.settings.stickyHeader;
        }
      });
    },
  },
  beforeDestroy() {
    // Each drawer moves itself under the page's applications root: it is removed with this component
    ['drawer', 'columnDrawer', 'rowDrawer', 'groupDrawer'].forEach(drawer => this.$refs[drawer]?.$el?.remove());
  },
  methods: {
    open() {
      this.reset();
      this.loading = true;
      this.$refs.drawer.open();
      return this.$blockService.getBlockForEdit(this.$root.name)
        .then(block => {
          this.settings = this.$comparisonTableStyle.toEditedSettings(block?.settings);
          this.originalSettings = JSON.stringify(this.settings);
        })
        .catch(() => {
          this.$root.$emit('alert-message', this.$t('contentBlock.error.loading'), 'error');
          this.close();
        })
        .finally(() => this.loading = false);
    },
    label(texts) {
      return this.$comparisonTableStyle.getText(texts, this.$root.language, this.$root.defaultLanguage);
    },
    rowClass(item) {
      return item.kind === 'group' ? 'block-comparison-table-settings-group light-grey-background-color' : null;
    },
    editColumn(column) {
      this.$refs.columnDrawer.open(column);
    },
    editRow(row) {
      if (row?.kind === 'group') {
        this.editGroup(row);
      } else {
        this.$refs.rowDrawer.open(row, this.settings);
      }
    },
    editGroup(group) {
      this.$refs.groupDrawer.open(group);
    },
    applyColumn(column) {
      const columns = this.settings.columns.slice();
      const index = columns.findIndex(current => current.id === column.id);
      if (index < 0) {
        columns.push(column);
      } else {
        columns.splice(index, 1, column);
      }
      this.settings.columns = columns;
    },
    applyRow(row, groupId) {
      this.settings.rows = this.$comparisonTableStyle.placeRow(this.settings.rows, row, groupId);
    },
    applyGroup(group) {
      const rows = this.settings.rows.slice();
      const index = rows.findIndex(current => current.id === group.id);
      if (index < 0) {
        rows.push(group);
      } else {
        rows.splice(index, 1, group);
      }
      this.settings.rows = rows;
    },
    save() {
      if (!this.modified) {
        return;
      }
      this.saving = true;
      return this.$blockService.saveBlock(this.$root.name, this.$comparisonTableStyle.toStoredSettings(this.settings))
        .then(() => {
          this.originalSettings = JSON.stringify(this.settings);
          this.$emit('saved');
          this.$root.$emit('alert-message', this.$t('contentBlock.label.savedSuccessfully'), 'success');
          this.$nextTick().then(() => this.close());
        })
        .catch(e => {
          const key = e?.message?.startsWith?.('contentBlock.error.') && this.$te(e.message) ? e.message : 'contentBlock.error.saving';
          this.$root.$emit('alert-message', this.$t(key), 'error');
        })
        .finally(() => this.saving = false);
    },
    close() {
      this.$refs.drawer.close();
    },
    reset() {
      this.settings = null;
      this.originalSettings = null;
    },
  },
};
</script>
