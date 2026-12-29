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
      class="block-feature-list-settings-drawer"
      allow-expand
      eager
      @closed="reset">
      <template slot="title">
        {{ $t('contentBlock.featureList.drawer.title') }}
      </template>
      <template v-if="settings" #content>
        <v-form
          ref="form"
          v-model="valid"
          class="pa-4"
          @submit.prevent="save">
          <block-choice-input
            v-model="settings.display"
            :choices="$featureListStyle.DISPLAYS"
            label-key="contentBlock.featureList.display"
            class-prefix="block-feature-list"
            name="display" />

          <div class="text-header mt-4 mb-2">{{ $t('contentBlock.featureList.items') }}</div>
          <block-item-list
            :items="settings.items"
            :max="$featureListStyle.MAX_ITEMS"
            add-label-key="contentBlock.featureList.addItem"
            class="block-feature-list-list-input"
            @input="settings.items = $event"
            @edit="editItem"
            @add="addItem">
            <template #default="{item}">
              {{ itemLabel(item) }}
            </template>
          </block-item-list>

          <!-- Dividers and the colors of the icon tile and of the hover belong to the list display -->
          <template v-if="list">
            <block-switch-input
              v-model="settings.dividers"
              label-key="contentBlock.featureList.dividers"
              class-prefix="block-feature-list"
              name="dividers" />

            <div class="mt-4">
              <styling-color-picker
                :value="settings.iconBackground"
                :placeholder="defaultIconBackground"
                :label="$t('contentBlock.featureList.iconBackground')"
                class="block-feature-list-icon-background"
                resettable
                @input="settings.iconBackground = $event || null" />
            </div>
            <div class="mt-4">
              <styling-color-picker
                :value="settings.hoverColor"
                :placeholder="$featureListStyle.DEFAULT_HOVER_COLOR"
                :label="$t('contentBlock.featureList.hoverColor')"
                class="block-feature-list-hover-color"
                resettable
                @input="settings.hoverColor = $event || null" />
            </div>
          </template>
          <!-- The region is always there: a screen reader announces what appears inside an existing one -->
          <div role="status">
            <div
              v-if="lowContrast"
              class="error-color text-font-small-size text-start mt-2 block-feature-list-contrast-warning">
              {{ $t('contentBlock.warning.lowContrast') }}
            </div>
          </div>
          <div class="text-subtitle mt-4 block-feature-list-help">
            {{ $t('contentBlock.featureList.drawer.help') }}
          </div>
        </v-form>
      </template>
      <template #footer>
        <div class="d-flex">
          <v-btn
            class="btn ms-auto me-2 block-feature-list-cancel"
            @click="close">
            {{ $t('contentBlock.label.cancel') }}
          </v-btn>
          <v-btn
            :disabled="disabled"
            :loading="saving"
            class="btn primary block-feature-list-save"
            @click="save">
            {{ $t('contentBlock.label.apply') }}
          </v-btn>
        </div>
      </template>
    </exo-drawer>
    <block-feature-list-item-drawer
      ref="itemDrawer"
      @apply="applyItem" />
  </div>
</template>
<script>
export default {
  data: () => ({
    drawer: false,
    loading: false,
    saving: false,
    valid: false,
    settings: null,
    originalSettings: null,
  }),
  computed: {
    modified() {
      return !!this.settings && JSON.stringify(this.settings) !== this.originalSettings;
    },
    disabled() {
      return !this.valid || !this.modified;
    },
    defaultIconBackground() {
      return this.settings && this.$featureListStyle.getDefaultIconBackground();
    },
    list() {
      return this.settings?.display === 'list';
    },
    lowContrast() {
      // The texts of a row of the list keep the text color of the application, which its container may set, over the hover color
      return this.list && this.$blockColors.hasLowContrast(
        this.$blockColors.resolveColor([this.$featureListStyle.ROW_TEXT_COLOR], this.$root.$el) || this.$blockColors.DARK_TEXT_COLOR,
        [this.settings.hoverColor || this.$featureListStyle.DEFAULT_HOVER_COLOR]);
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
  beforeDestroy() {
    // Each drawer moves itself under the page's applications root: it is removed with this component
    this.$refs.drawer?.$el?.remove();
    this.$refs.itemDrawer?.$el?.remove();
  },
  methods: {
    open() {
      this.reset();
      this.loading = true;
      this.$refs.drawer.open();
      return this.$blockService.getBlockForEdit(this.$root.name)
        .then(block => {
          this.settings = this.$featureListStyle.toEditedSettings(block?.settings);
          this.originalSettings = JSON.stringify(this.settings);
        })
        .catch(() => {
          this.$root.$emit('alert-message', this.$t('contentBlock.error.loading'), 'error');
          this.close();
        })
        .finally(() => this.loading = false);
    },
    itemLabel(item) {
      return this.$featureListStyle.getText(item.title, this.$root.language, this.$root.defaultLanguage);
    },
    addItem() {
      this.$refs.itemDrawer.open(null, this.$root.name, this.settings);
    },
    editItem(index) {
      this.$refs.itemDrawer.open(this.settings.items[index], this.$root.name, this.settings);
    },
    applyItem(item, original) {
      const items = this.settings.items.slice();
      const index = original ? items.indexOf(original) : -1;
      if (index < 0) {
        items.push(item);
      } else {
        items.splice(index, 1, item);
      }
      this.settings.items = items;
    },
    save() {
      if (this.disabled) {
        return;
      }
      this.saving = true;
      return this.$blockService.saveBlock(this.$root.name, this.$featureListStyle.toStoredSettings(this.settings))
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
