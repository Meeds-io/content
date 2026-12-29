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
    class="block-cookie-consent-category-drawer"
    go-back-button
    eager
    @closed="category = null">
    <template slot="title">
      {{ $t('contentBlock.cookieConsent.category.drawer.title') }}
    </template>
    <template v-if="category" #content>
      <v-form class="pa-4" @submit.prevent="apply">
        <div class="text-header mb-2">{{ $t('contentBlock.cookieConsent.category.name') }}</div>
        <translation-text-field
          id="blockCookieConsentCategoryName"
          v-model="category.name"
          :placeholder="$t('contentBlock.cookieConsent.category.name.placeholder')"
          :maxlength="$cookieConsentSettings.MAX_LENGTHS.name"
          drawer-title="contentBlock.cookieConsent.category.name.translation"
          class="width-auto flex-grow-1 block-cookie-consent-category-name"
          no-expand-icon
          back-icon
          required />
        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.cookieConsent.category.description') }}</div>
        <translation-text-field
          id="blockCookieConsentCategoryDescription"
          v-model="category.description"
          :placeholder="$t('contentBlock.cookieConsent.category.description.placeholder')"
          :maxlength="$cookieConsentSettings.MAX_LENGTHS.description"
          drawer-title="contentBlock.cookieConsent.category.description.translation"
          class="width-auto flex-grow-1 block-cookie-consent-category-description"
          no-expand-icon
          back-icon />
        <div class="d-flex align-center mt-4">
          <div class="text-header text-start flex-grow-1">{{ $t('contentBlock.cookieConsent.category.alwaysOn') }}</div>
          <v-switch
            :input-value="necessary"
            :aria-label="$t('contentBlock.cookieConsent.category.alwaysOn')"
            class="my-0 ms-auto block-cookie-consent-category-always-on"
            disabled
            hide-details />
        </div>
        <div v-if="necessary" class="text-subtitle text-start mt-1">
          {{ $t('contentBlock.cookieConsent.category.alwaysOn.hint') }}
        </div>
        <div class="text-header font-weight-bold mt-4">{{ $t('contentBlock.cookieConsent.category.covers') }}</div>
        <v-progress-linear
          v-if="loading && !necessary"
          class="mt-2"
          color="primary"
          indeterminate />
        <div
          v-for="item in displayedItems"
          :key="item.id"
          class="block-cookie-consent-category-item d-flex align-center mt-3">
          <div class="text-body text-start text-break flex-grow-1 me-4">{{ item.label }}</div>
          <v-switch
            :input-value="necessary || category.items.includes(item.id)"
            :disabled="necessary"
            :aria-label="item.label"
            class="my-0 pt-0 ms-auto flex-shrink-0"
            hide-details
            @change="toggle(item.id, $event)" />
        </div>
        <!-- The region is always there: a screen reader announces what appears inside an existing one -->
        <div role="status">
          <div v-if="error && !necessary" class="error-color text-start mt-2">
            {{ $t('contentBlock.cookieConsent.category.covers.error') }}
          </div>
        </div>
        <div class="text-subtitle text-start mt-2 block-cookie-consent-category-hint">{{ $t(hintKey) }}</div>
      </v-form>
    </template>
    <template #footer>
      <div class="d-flex">
        <v-btn
          class="btn ms-auto me-2 block-cookie-consent-category-cancel"
          @click="close">
          {{ $t('contentBlock.label.cancel') }}
        </v-btn>
        <v-btn
          :disabled="!hasName"
          class="btn primary block-cookie-consent-category-apply"
          @click="apply">
          {{ $t('contentBlock.label.apply') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
export default {
  props: {
    // What a category can cover: {id, label}
    items: {
      type: Array,
      default: () => [],
    },
    loading: {
      type: Boolean,
      default: false,
    },
    error: {
      type: Boolean,
      default: false,
    },
  },
  data: () => ({
    drawer: false,
    category: null,
    original: null,
  }),
  computed: {
    necessary() {
      return this.category?.id === this.$cookieConsentSettings.NECESSARY;
    },
    displayedItems() {
      return this.necessary
        ? this.$cookieConsentSettings.NECESSARY_ITEMS.map(id => ({id, label: this.$t(`contentBlock.cookieConsent.necessary.${id}`)}))
        : this.items;
    },
    hintKey() {
      if (this.necessary) {
        return 'contentBlock.cookieConsent.category.covers.necessary';
      }
      return !this.items.length && !this.loading && !this.error
        ? 'contentBlock.cookieConsent.category.covers.none'
        : 'contentBlock.cookieConsent.category.covers.hint';
    },
    hasName() {
      return Object.values(this.category?.name || {}).some(value => value?.trim?.());
    },
  },
  methods: {
    open(category) {
      this.original = category || null;
      this.category = category
        ? JSON.parse(JSON.stringify(category))
        : this.$cookieConsentSettings.toEditedCategory(null, this.$root.defaultLanguage, key => this.$t(key));
      this.$refs.drawer.open();
    },
    toggle(id, covered) {
      this.category.items = this.category.items.filter(item => item !== id);
      if (covered) {
        this.category.items.push(id);
      }
    },
    apply() {
      if (!this.hasName) {
        return;
      }
      this.$emit('apply', this.category, this.original);
      this.close();
    },
    close() {
      this.$refs.drawer.close();
    },
  },
};
</script>
