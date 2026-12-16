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
      class="block-resource-list-settings-drawer"
      allow-expand
      eager
      @closed="reset">
      <template slot="title">
        {{ $t('contentBlock.resourceList.drawer.title') }}
      </template>
      <template v-if="settings" #content>
        <v-form
          ref="form"
          v-model="valid"
          class="pa-4"
          @submit.prevent="save">
          <div class="text-header mb-2">{{ $t('contentBlock.resourceList.resources') }}</div>
          <block-item-list
            :items="settings.resources"
            :max="$resourceListStyle.MAX_RESOURCES"
            add-label-key="contentBlock.resourceList.addResource"
            class="block-resource-list-resources-input"
            @input="settings.resources = $event"
            @edit="editResource"
            @add="addResource">
            <template #default="{item}">
              {{ resourceLabel(item) }}
            </template>
          </block-item-list>

          <block-choice-input
            v-model="settings.cardsPerRow"
            :choices="$resourceListStyle.CARDS_PER_ROW"
            label-key="contentBlock.resourceList.cardsPerRow"
            class-prefix="block-resource-list"
            name="cardsPerRow" />
          <block-switch-input
            v-model="settings.showSearch"
            label-key="contentBlock.resourceList.showSearch"
            class-prefix="block-resource-list"
            name="show-search" />
          <block-switch-input
            v-model="settings.showFilters"
            label-key="contentBlock.resourceList.showFilters"
            class-prefix="block-resource-list"
            name="show-filters" />
          <div class="text-subtitle mt-2">{{ $t('contentBlock.resourceList.showFilters.help') }}</div>
          <block-choice-input
            v-model="settings.filterStyle"
            :choices="$resourceListStyle.FILTER_STYLES"
            label-key="contentBlock.resourceList.filterStyle"
            class-prefix="block-resource-list"
            name="filterStyle" />
          <block-switch-input
            v-model="settings.showImage"
            label-key="contentBlock.resourceList.showImage"
            class-prefix="block-resource-list"
            name="show-image" />
          <block-switch-input
            v-model="settings.showCategory"
            label-key="contentBlock.resourceList.showCategory"
            class-prefix="block-resource-list"
            name="show-category" />
          <block-switch-input
            v-model="settings.showSummary"
            label-key="contentBlock.resourceList.showSummary"
            class-prefix="block-resource-list"
            name="show-summary" />

          <div class="text-header mt-4 mb-2">{{ $t('contentBlock.resourceList.resourcesPerPage') }}</div>
          <v-select
            v-model="settings.resourcesPerPage"
            :items="perPageChoices"
            :aria-label="$t('contentBlock.resourceList.resourcesPerPage')"
            class="pt-0 mt-0 block-resource-list-per-page"
            outlined
            dense
            hide-details />
          <block-choice-input
            v-model="settings.pagination"
            :choices="$resourceListStyle.PAGINATIONS"
            label-key="contentBlock.resourceList.pagination"
            class-prefix="block-resource-list"
            name="pagination" />

          <template v-if="settings.pagination === 'loadMore'">
            <div class="text-header mt-4 mb-2">{{ $t('contentBlock.resourceList.loadMoreLabel') }}</div>
            <translation-text-field
              id="blockResourceListLoadMoreLabel"
              v-model="settings.loadMoreLabel"
              :maxlength="$resourceListStyle.MAX_LOAD_MORE_LABEL_LENGTH"
              :placeholder="$t('contentBlock.resourceList.loadMore')"
              drawer-title="contentBlock.resourceList.loadMoreLabel.translation"
              class="width-auto flex-grow-1 block-resource-list-load-more-label"
              no-expand-icon
              back-icon />
            <div class="text-subtitle mt-2">{{ $t('contentBlock.resourceList.loadMoreLabel.help') }}</div>
          </template>
        </v-form>
      </template>
      <template #footer>
        <div class="d-flex">
          <v-btn
            class="btn ms-auto me-2 block-resource-list-cancel"
            @click="close">
            {{ $t('contentBlock.label.cancel') }}
          </v-btn>
          <v-btn
            :disabled="disabled"
            :loading="saving"
            class="btn primary block-resource-list-save"
            @click="save">
            {{ $t('contentBlock.label.apply') }}
          </v-btn>
        </div>
      </template>
    </exo-drawer>
    <block-resource-list-resource-drawer
      ref="resourceDrawer"
      @apply="applyResource" />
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
    editedIndex: null,
  }),
  computed: {
    modified() {
      return !!this.settings && this.snapshot() !== this.originalSettings;
    },
    disabled() {
      return !this.valid || !this.modified;
    },
    perPageChoices() {
      // A block saved by another writer than the drawer may hold a number the drawer does not offer
      const choices = this.$resourceListStyle.RESOURCES_PER_PAGE;
      const stored = this.settings?.resourcesPerPage;
      return choices.includes(stored) ? choices : [...choices, stored].sort((a, b) => a - b);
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
    this.$refs.resourceDrawer?.$el?.remove();
  },
  methods: {
    open() {
      this.reset();
      this.loading = true;
      this.$refs.drawer.open();
      return this.$blockService.getBlockForEdit(this.$root.name)
        .then(block => {
          this.settings = this.$resourceListStyle.toEditedSettings(block?.settings);
          this.originalSettings = this.snapshot();
        })
        .catch(() => {
          this.$root.$emit('alert-message', this.$t('contentBlock.error.loading'), 'error');
          this.close();
        })
        .finally(() => this.loading = false);
    },
    snapshot() {
      // What a save would store: a translatable field fills its empty text as soon as it shows, which changes nothing
      return JSON.stringify(this.$resourceListStyle.toStoredSettings(this.settings));
    },
    resourceLabel(resource) {
      return this.$resourceListStyle.getEditedText(resource.title, this.$root.language, this.$root.defaultLanguage)
        || this.$t('contentBlock.resourceList.untitledResource');
    },
    addResource() {
      this.editedIndex = null;
      this.$refs.resourceDrawer.open(null, this.settings.categories, this.$root.name);
    },
    editResource(index) {
      this.editedIndex = index;
      this.$refs.resourceDrawer.open(this.settings.resources[index], this.settings.categories, this.$root.name);
    },
    applyResource(resource, categories) {
      const resources = this.settings.resources.slice();
      if (this.editedIndex === null) {
        resources.push(resource);
      } else {
        resources.splice(this.editedIndex, 1, resource);
      }
      this.settings.resources = resources;
      this.settings.categories = categories;
      this.editedIndex = null;
    },
    save() {
      if (this.disabled) {
        return;
      }
      this.saving = true;
      return this.$blockService.saveBlock(this.$root.name, this.$resourceListStyle.toStoredSettings(this.settings))
        .then(() => {
          this.originalSettings = this.snapshot();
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
      this.editedIndex = null;
    },
  },
};
</script>
