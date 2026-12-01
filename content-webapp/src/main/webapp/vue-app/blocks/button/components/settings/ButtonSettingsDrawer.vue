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

        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.button.link') }}</div>
        <v-text-field
          v-model="settings.url"
          :rules="rules.url"
          :placeholder="$t('contentBlock.button.link.placeholder')"
          :aria-label="$t('contentBlock.button.link')"
          class="pt-0 block-button-link-field"
          maxlength="2000"
          type="text"
          outlined
          dense />
        <v-checkbox
          v-model="settings.sameTab"
          :label="$t('contentBlock.button.sameTab')"
          class="mt-0 block-button-same-tab"
          hide-details />

        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.button.style') }}</div>
        <v-radio-group
          v-model="settings.style"
          class="my-0"
          hide-details
          row
          @change="applyStyleDefaults">
          <v-radio
            v-for="style in $buttonStyle.STYLES"
            :key="style"
            :label="$t(`contentBlock.button.style.${style}`)"
            :value="style"
            :class="`block-button-style-${style}`" />
        </v-radio-group>

        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.button.background') }}</div>
        <block-button-background-input v-model="settings.background" />

        <styling-color-picker
          v-model="settings.textColor"
          :label="$t('contentBlock.button.textColor')"
          class="mt-4 block-button-text-color" />
        <v-alert
          v-if="lowContrast"
          type="warning"
          class="mt-2 mb-0 block-button-contrast-warning"
          dense
          outlined
          text>
          {{ $t('contentBlock.warning.lowContrast') }}
        </v-alert>

        <styling-border-radius-input
          v-model="radius"
          class="mt-4 block-button-radius"
          @refresh="settings.radius = toRadius(radius)" />

        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.button.icon') }}</div>
        <v-radio-group
          v-model="settings.icon.position"
          class="my-0"
          hide-details
          row>
          <v-radio
            v-for="position in $buttonStyle.ICON_POSITIONS"
            :key="position"
            :label="$t(`contentBlock.button.icon.${position}`)"
            :value="position"
            :class="`block-button-icon-${position}`" />
        </v-radio-group>
        <template v-if="settings.icon.position !== 'none'">
          <div class="d-flex align-center mt-2">
            <v-icon :size="24" class="me-4 icon-default-color">{{ settings.icon.name }}</v-icon>
            <font-icon-input
              v-model="settings.icon.name"
              class="my-auto block-button-icon-update"
              button-label="contentBlock.button.icon.update"
              no-label
              no-icon
              no-default />
          </div>
          <div class="d-flex align-center mt-2">
            <div class="flex-grow-1 text-color">{{ $t('contentBlock.button.icon.size') }}</div>
            <number-input
              v-model="settings.icon.size"
              :min="8"
              :max="96"
              :step="1"
              class="ms-auto block-button-icon-size" />
          </div>
        </template>

        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.button.alignment') }}</div>
        <v-radio-group
          v-model="settings.alignment"
          class="my-0"
          hide-details
          row>
          <v-radio
            v-for="alignment in $buttonStyle.ALIGNMENTS"
            :key="alignment"
            :label="$t(`contentBlock.button.alignment.${alignment}`)"
            :value="alignment"
            :class="`block-button-alignment-${alignment}`" />
        </v-radio-group>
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
const ALLOWED_LINK = /^(https?:\/\/|mailto:|tel:|#|\/(?![/\\]))/i;

export default {
  data: () => ({
    drawer: false,
    loading: false,
    saving: false,
    valid: false,
    settings: null,
    originalSettings: null,
    originalBackgroundColor: null,
    radius: null,
    storedBackground: false,
    storedTextColor: false,
    previousStyle: null,
    maxLabelLength: 100,
  }),
  computed: {
    rules() {
      return {
        label: [
          v => !!v?.length || ' ',
          v => !v?.length || v.length <= this.maxLabelLength || this.$t('contentBlock.error.textTooLong'),
        ],
        url: [
          v => !v?.trim()?.length || ALLOWED_LINK.test(v.trim()) || this.$t('contentBlock.error.invalidUrl'),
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
      const settings = this.$buttonStyle.toStoredSettings(this.settings);
      settings.url = settings.url?.trim() || null;
      if (!this.$buttonStyle.isFilled(settings.style)
          && settings.background?.type === 'color'
          && !this.storedBackground
          && this.settings.background.color === this.originalBackgroundColor) {
        // An outlined or a text Button has no background until one is chosen
        delete settings.background;
      }
      return settings;
    },
    lowContrast() {
      // With no background of its own, the Button shows on its section's, which is not known here
      return !!this.settingsToStore?.background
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
          this.storedBackground = !!block?.settings?.background;
          this.storedTextColor = !!block?.settings?.textColor;
          const settings = this.$buttonStyle.toEditedSettings(block?.settings, this.$root.defaultLanguage);
          // The shared radius input edits the four corners of the object it is given
          this.radius = {
            radiusTopLeft: settings.radius?.topLeft ?? null,
            radiusTopRight: settings.radius?.topRight ?? null,
            radiusBottomRight: settings.radius?.bottomRight ?? null,
            radiusBottomLeft: settings.radius?.bottomLeft ?? null,
          };
          this.settings = settings;
          this.originalSettings = JSON.stringify(this.settings);
          this.originalBackgroundColor = this.settings.background.color;
          this.previousStyle = this.settings.style;
        })
        .catch(() => {
          this.$root.$emit('alert-message', this.$t('contentBlock.error.loading'), 'error');
          this.close();
        })
        .finally(() => this.loading = false);
    },
    applyStyleDefaults(style) {
      // A color nobody chose follows the style
      const defaultBackground = name => this.$buttonStyle.getDefaultBackgroundColor(name) || this.$buttonStyle.getPrimaryColor();
      if (!this.storedBackground && this.settings.background.color === defaultBackground(this.previousStyle)) {
        this.settings.background.color = defaultBackground(style);
        this.originalBackgroundColor = this.settings.background.color;
      }
      if (!this.storedTextColor && this.settings.textColor === this.$buttonStyle.getDefaultTextColor(this.previousStyle)) {
        this.settings.textColor = this.$buttonStyle.getDefaultTextColor(style);
      }
      this.previousStyle = style;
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
    toRadius(radius) {
      const corners = [radius.radiusTopLeft, radius.radiusTopRight, radius.radiusBottomRight, radius.radiusBottomLeft];
      // Switched off, the Button keeps the corners of the site's theme
      return corners.every(Number.isInteger) ? {
        topLeft: corners[0],
        topRight: corners[1],
        bottomRight: corners[2],
        bottomLeft: corners[3],
      } : null;
    },
    close() {
      this.$refs.drawer.close();
    },
    reset() {
      this.settings = null;
      this.originalSettings = null;
      this.originalBackgroundColor = null;
      this.radius = null;
      this.previousStyle = null;
      this.storedBackground = false;
      this.storedTextColor = false;
    },
  },
};
</script>
