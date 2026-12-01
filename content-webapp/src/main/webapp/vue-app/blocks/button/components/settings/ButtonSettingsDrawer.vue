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
    class="block-button-settings-drawer"
    eager
    @closed="reset">
    <template slot="title">
      {{ $t('contentBlock.button.drawer.title') }}
    </template>
    <template v-if="settings" #content>
      <v-form
        ref="form"
        v-model="valid"
        class="pa-4"
        @submit.prevent="save">
        <div class="text-header mb-2">{{ $t('contentBlock.button.label') }}</div>
        <translation-text-field
          id="blockButtonLabel"
          v-model="settings.label"
          :rules="rules.label"
          :placeholder="$t('contentBlock.button.label.placeholder')"
          :maxlength="maxLabelLength"
          drawer-title="contentBlock.button.label.translation"
          class="width-auto flex-grow-1 block-button-label-field"
          no-expand-icon
          back-icon
          required />

        <block-button-link-input
          :url="settings.url"
          :same-tab="settings.sameTab"
          @update:url="settings.url = $event"
          @update:same-tab="settings.sameTab = $event" />

        <block-button-choice-input
          v-model="settings.style"
          :choices="$buttonStyle.STYLES"
          name="style"
          @input="applyStyleDefaults" />

        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.button.background') }}</div>
        <block-button-background-input
          :value="settings.background"
          @input="setBackground" />

        <styling-color-picker
          :value="settings.textColor"
          :label="$t('contentBlock.button.textColor')"
          class="mt-4 block-button-text-color"
          @input="setTextColor" />
        <v-alert
          v-if="lowContrast"
          type="warning"
          class="mt-2 mb-0 block-button-contrast-warning"
          dense
          outlined
          text>
          {{ $t('contentBlock.warning.lowContrast') }}
        </v-alert>

        <block-button-radius-input v-model="settings.radius" />

        <block-button-icon-input v-model="settings.icon" />

        <block-button-choice-input
          v-model="settings.alignment"
          :choices="$buttonStyle.ALIGNMENTS"
          name="alignment" />
      </v-form>
    </template>
    <template #footer>
      <div class="d-flex">
        <v-btn
          class="btn ms-auto me-2 block-button-cancel"
          @click="close">
          {{ $t('contentBlock.label.cancel') }}
        </v-btn>
        <v-btn
          :disabled="disabled"
          :loading="saving"
          class="btn primary block-button-save"
          @click="save">
          {{ $t('contentBlock.label.save') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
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
    chosenBackground: false,
    chosenTextColor: false,
    maxLabelLength: 100,
  }),
  computed: {
    rules() {
      return {
        label: [
          v => !!v?.length || ' ',
          v => !v?.length || v.length <= this.maxLabelLength || this.$t('contentBlock.error.textTooLong'),
        ],
      };
    },
    modified() {
      return !!this.settings && JSON.stringify(this.settings) !== this.originalSettings;
    },
    hasLabel() {
      return !!this.settings?.label?.[this.$root.defaultLanguage]?.trim()?.length;
    },
    disabled() {
      return !this.valid || !this.modified || !this.hasLabel;
    },
    settingsToStore() {
      if (!this.settings) {
        return null;
      }
      const settings = this.$buttonStyle.toStoredSettings(this.settings, this.chosenBackground, this.chosenTextColor);
      settings.url = settings.url?.trim() || null;
      return settings;
    },
    lowContrast() {
      // An outlined or a text Button with no background of its own shows on its section's, which is not known here
      return !!this.settings
        && (this.$buttonStyle.isFilled(this.settings.style) || !!this.settingsToStore.background)
        && this.$blockColors.hasLowContrast(this.settings.textColor, this.$buttonStyle.getBackgroundColors(this.settingsToStore));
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
      return this.$blockService.getBlockForEdit(this.$root.name)
        .then(block => {
          // A stored color was chosen: one nobody chose is not stored
          this.chosenBackground = !!block?.settings?.background?.color;
          this.chosenTextColor = !!block?.settings?.textColor;
          this.settings = this.$buttonStyle.toEditedSettings(block?.settings, this.$root.defaultLanguage);
          this.originalSettings = JSON.stringify(this.settings);
        })
        .catch(() => {
          this.$root.$emit('alert-message', this.$t('contentBlock.error.loading'), 'error');
          this.close();
        })
        .finally(() => this.loading = false);
    },
    applyStyleDefaults(style) {
      // A color nobody chose follows the style
      if (!this.chosenBackground) {
        this.settings.background.color = this.$buttonStyle.getDefaultBackgroundColor(style);
      }
      this.applyTextDefault();
    },
    applyTextDefault() {
      // A text color nobody chose follows the style and the background
      if (!this.chosenTextColor) {
        this.settings.textColor = this.$buttonStyle.getTextColor({...this.settingsToStore, textColor: null});
      }
    },
    setBackground(background) {
      // Only another color is a choice: a change of the background's kind sends the same one back
      this.chosenBackground = this.chosenBackground || background.color !== this.settings.background.color;
      this.settings.background = background;
      this.applyTextDefault();
    },
    setTextColor(textColor) {
      this.chosenTextColor = this.chosenTextColor || textColor !== this.settings.textColor;
      this.settings.textColor = textColor;
    },
    save() {
      if (this.disabled) {
        return;
      }
      this.saving = true;
      return this.$blockService.saveBlock(this.$root.name, this.settingsToStore)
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
      this.chosenBackground = false;
      this.chosenTextColor = false;
    },
  },
};
</script>
