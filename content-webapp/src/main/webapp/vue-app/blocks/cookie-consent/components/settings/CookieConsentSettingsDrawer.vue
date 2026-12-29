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
    :loading="loading || saving"
    :confirm-close="modified"
    :confirm-close-labels="confirmCloseLabels"
    class="block-cookie-consent-settings-drawer"
    eager
    @closed="reset">
    <template slot="title">
      {{ $t('contentBlock.cookieConsent.drawer.title') }}
    </template>
    <template v-if="settings" #content>
      <v-form
        ref="form"
        v-model="valid"
        class="pa-4"
        @submit.prevent="save">
        <div class="text-header mb-2">{{ $t('contentBlock.cookieConsent.title') }}</div>
        <translation-text-field
          id="blockCookieConsentTitle"
          v-model="settings.title"
          :rules="rules.title"
          :placeholder="$t('contentBlock.cookieConsent.title.default')"
          :maxlength="$cookieConsentSettings.MAX_LENGTHS.title"
          drawer-title="contentBlock.cookieConsent.title.translation"
          class="width-auto flex-grow-1 block-cookie-consent-title-field"
          no-expand-icon
          back-icon />
        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.cookieConsent.message') }}</div>
        <translation-text-field
          id="blockCookieConsentMessage"
          v-model="settings.message"
          :rules="rules.message"
          :placeholder="$t('contentBlock.cookieConsent.message.default')"
          :maxlength="$cookieConsentSettings.MAX_LENGTHS.message"
          drawer-title="contentBlock.cookieConsent.message.translation"
          class="width-auto flex-grow-1 block-cookie-consent-message-field"
          no-expand-icon
          back-icon />
        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.cookieConsent.policyLabel') }}</div>
        <translation-text-field
          id="blockCookieConsentPolicyLabel"
          v-model="settings.policyLabel"
          :rules="rules.policyLabel"
          :placeholder="$t('contentBlock.cookieConsent.policyLabel.default')"
          :maxlength="$cookieConsentSettings.MAX_LENGTHS.policyLabel"
          drawer-title="contentBlock.cookieConsent.policyLabel.translation"
          class="width-auto flex-grow-1 block-cookie-consent-policy-label-field"
          no-expand-icon
          back-icon />
        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.cookieConsent.policyUrl') }}</div>
        <v-text-field
          v-model="settings.policyUrl"
          :rules="rules.policyUrl"
          :placeholder="$t('contentBlock.cookieConsent.policyUrl.placeholder')"
          :aria-label="$t('contentBlock.cookieConsent.policyUrl')"
          class="pt-0 mt-0 block-cookie-consent-policy-url"
          hide-details="auto"
          outlined
          dense />
        <div class="text-subtitle text-start mt-1">{{ $t('contentBlock.cookieConsent.policyUrl.hint') }}</div>
        <block-choice-input
          v-model="settings.position"
          :choices="$cookieConsentSettings.POSITIONS"
          label-key="contentBlock.cookieConsent.position"
          class-prefix="block-cookie-consent"
          name="position" />
        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.cookieConsent.duration') }}</div>
        <v-select
          v-model="settings.duration"
          :items="durations"
          :aria-label="$t('contentBlock.cookieConsent.duration')"
          class="pt-0 mt-0 block-cookie-consent-duration"
          item-text="label"
          item-value="value"
          hide-details
          outlined
          dense />
        <div class="text-subtitle text-start mt-1">{{ $t('contentBlock.cookieConsent.duration.hint') }}</div>
        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.cookieConsent.categories') }}</div>
        <block-item-list
          :items="settings.categories"
          :max="$cookieConsentSettings.MAX_CATEGORIES"
          :can-delete="canDelete"
          add-label-key="contentBlock.cookieConsent.categories.add"
          class="block-cookie-consent-categories"
          @input="settings.categories = $event"
          @edit="$refs.categoryDrawer.open(settings.categories[$event])"
          @add="$refs.categoryDrawer.open(null)">
          <template #default="{item}">{{ getCategoryName(item) }}</template>
        </block-item-list>
        <div class="text-subtitle text-start mt-1">{{ $t('contentBlock.cookieConsent.categories.hint') }}</div>
      </v-form>
      <block-cookie-consent-category-drawer
        ref="categoryDrawer"
        :items="items"
        :loading="loadingItems"
        :error="itemsError"
        @apply="applyCategory" />
    </template>
    <template #footer>
      <div class="d-flex">
        <v-btn
          class="btn ms-auto me-2 block-cookie-consent-cancel"
          @click="close">
          {{ $t('contentBlock.label.cancel') }}
        </v-btn>
        <v-btn
          :disabled="disabled"
          :loading="saving"
          class="btn primary block-cookie-consent-save"
          @click="save">
          {{ $t('contentBlock.label.apply') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
import {ALLOWED_LINK} from '../../../common/js/BlockTexts.js';

export default {
  data: () => ({
    drawer: false,
    loading: false,
    saving: false,
    valid: false,
    settings: null,
    originalSettings: null,
    // What the categories can cover: {id, label}
    items: [],
    loadingItems: false,
    itemsError: false,
  }),
  computed: {
    rules() {
      const maxLengths = this.$cookieConsentSettings.MAX_LENGTHS;
      const maxLength = length => v => !v?.length || v.length <= length || this.$t('contentBlock.error.textTooLong');
      return {
        title: [maxLength(maxLengths.title)],
        message: [maxLength(maxLengths.message)],
        policyLabel: [maxLength(maxLengths.policyLabel)],
        policyUrl: [v => !v?.trim() || ALLOWED_LINK.test(v.trim()) || this.$t('contentBlock.error.invalidUrl')],
      };
    },
    durations() {
      return this.$cookieConsentSettings.DURATIONS.map(value => ({
        value,
        label: this.$t(`contentBlock.cookieConsent.duration.${value}`),
      }));
    },
    modified() {
      return !!this.settings && JSON.stringify(this.settings) !== this.originalSettings;
    },
    disabled() {
      return !this.valid || !this.modified;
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
  mounted() {
    document.querySelector('#vuetify-apps').appendChild(this.$el);
  },
  methods: {
    open() {
      this.reset();
      this.loading = true;
      this.$refs.drawer.open();
      return Promise.all([
        this.$blockService.getBlockForEdit(this.$root.name),
        this.$blockService.getConsentItems(this.$root.name),
      ])
        .then(([block, consentItems]) => {
          const embeddedContents = consentItems?.embeddedContents || [];
          this.settings = this.$cookieConsentSettings.toEditedSettings(block?.settings,
            this.$root.defaultLanguage,
            this.translate,
            embeddedContents.map(content => content.id));
          this.originalSettings = JSON.stringify(this.settings);
          this.items = embeddedContents.map(content => ({id: content.id, label: this.$t(content.labelKey)}));
          this.retrieveScripts(consentItems);
        })
        .catch(() => {
          this.$root.$emit('alert-message', this.$t('contentBlock.error.loading'), 'error');
          this.close();
        })
        .finally(() => this.loading = false);
    },
    retrieveScripts({siteType, siteName}) {
      // The addon that holds the scripts of a site lists them
      const {EXTENSION_APP, EXTENSION_TYPE, EXTENSION_MODULE} = this.$cookieConsentSettings;
      this.loadingItems = true;
      this.itemsError = false;
      return Promise.resolve(this.$utils?.includeExtensions?.(EXTENSION_MODULE))
        .then(() => Promise.all((extensionRegistry.loadExtensions(EXTENSION_APP, EXTENSION_TYPE) || [])
          .map(extension => extension.getItems(siteType, siteName))))
        .then(lists => {
          const scripts = lists.flat().map(item => ({
            id: item.key,
            label: this.$t(item.labelKey, {0: item.name, 1: item.pageTitle}),
          }));
          this.items = [...scripts, ...this.items];
        })
        .catch(() => this.itemsError = true)
        .finally(() => this.loadingItems = false);
    },
    translate(key) {
      return this.$t(key);
    },
    getCategoryName(category) {
      return this.$cookieConsentSettings.getCategoryName(category, this.$root.language, this.$root.defaultLanguage)
        || this.$t('contentBlock.cookieConsent.category.unnamed');
    },
    canDelete(category) {
      return category.id !== this.$cookieConsentSettings.NECESSARY;
    },
    applyCategory(category, original) {
      // An item is in one category: switched on in this one, it leaves the one it was in
      const others = item => ({...item, items: item.items.filter(id => !category.items.includes(id))});
      this.settings.categories = original
        ? this.settings.categories.map(item => (item === original ? category : others(item)))
        : [...this.settings.categories.map(others), category];
    },
    save() {
      if (this.disabled) {
        return;
      }
      this.saving = true;
      const settings = this.$cookieConsentSettings.toStoredSettings(this.settings, this.$root.defaultLanguage, this.translate);
      return this.$blockService.saveBlock(this.$root.name, settings)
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
      this.items = [];
      this.itemsError = false;
    },
  },
};
</script>
