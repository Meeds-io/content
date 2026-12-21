<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2026 Meeds Association contact@meeds.io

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
    class="block-language-switcher-settings-drawer"
    allow-expand
    eager
    @closed="reset">
    <template slot="title">
      {{ $t('contentBlock.languageSwitcher.drawer.title') }}
    </template>
    <template v-if="settings" #content>
      <v-form
        ref="form"
        class="pa-4"
        @submit.prevent="save">
        <div class="text-header mb-2">{{ $t('contentBlock.languageSwitcher.languages') }}</div>
        <block-item-list
          ref="languages"
          :items="settings.languages"
          :item-class="languageClass"
          class="block-language-switcher-languages-input"
          no-add
          no-edit
          no-delete
          @input="settings.languages = $event">
          <template #default="{item}">
            <v-checkbox
              :input-value="item.selected"
              :disabled="item.locked"
              :label="item.label"
              :title="item.locked && $t('contentBlock.languageSwitcher.defaultLanguage') || null"
              class="block-language-switcher-language-checkbox my-0 py-0"
              hide-details
              dense
              @change="selectLanguage(item, $event)" />
          </template>
        </block-item-list>
        <div class="text-subtitle mt-2">{{ $t('contentBlock.languageSwitcher.languages.help') }}</div>
        <block-choice-input
          v-model="settings.display"
          :choices="$languageSwitcherStyle.DISPLAYS"
          label-key="contentBlock.languageSwitcher.display"
          class-prefix="block-language-switcher"
          name="display" />
        <block-choice-input
          v-model="settings.label"
          :choices="$languageSwitcherStyle.LABELS"
          label-key="contentBlock.languageSwitcher.labelKind"
          class-prefix="block-language-switcher"
          name="label" />
        <block-choice-input
          v-if="settings.display === 'inline'"
          v-model="settings.shape"
          :choices="$languageSwitcherStyle.SHAPES"
          label-key="contentBlock.languageSwitcher.shape"
          class-prefix="block-language-switcher"
          name="shape" />
        <div v-if="hasBackground" class="mt-4">
          <styling-color-picker
            :value="settings.backgroundColor"
            :placeholder="defaultBackgroundColor"
            :label="$t('contentBlock.languageSwitcher.backgroundColor')"
            class="block-language-switcher-background-color"
            resettable
            @input="settings.backgroundColor = $event || null" />
        </div>
        <div class="mt-4">
          <styling-color-picker
            :value="settings.selectedColor"
            :placeholder="primaryColor"
            :label="$t('contentBlock.languageSwitcher.selectedColor')"
            class="block-language-switcher-selected-color"
            resettable
            @input="settings.selectedColor = $event || null" />
        </div>
        <!-- The region is always there: a screen reader announces what appears inside an existing one -->
        <div role="status">
          <div
            v-if="lowContrast"
            class="error-color text-font-small-size text-start mt-2 block-language-switcher-contrast-warning">
            {{ $t('contentBlock.warning.lowContrast') }}
          </div>
        </div>
        <div class="block-language-switcher-hidden-note text-subtitle mt-4">
          {{ $t('contentBlock.languageSwitcher.hiddenWithOne') }}
        </div>
      </v-form>
    </template>
    <template #footer>
      <div class="d-flex">
        <v-btn
          class="btn ms-auto me-2 block-language-switcher-cancel"
          @click="close">
          {{ $t('contentBlock.label.cancel') }}
        </v-btn>
        <v-btn
          :disabled="disabled"
          :loading="saving"
          class="btn primary block-language-switcher-save"
          @click="save">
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
    loading: false,
    saving: false,
    settings: null,
    originalSettings: null,
  }),
  computed: {
    modified() {
      return !!this.settings && this.snapshot() !== this.originalSettings;
    },
    hasLanguage() {
      return !!this.settings?.languages?.some?.(language => language.selected);
    },
    disabled() {
      return !this.hasLanguage || !this.modified;
    },
    primaryColor() {
      return this.$blockColors.getPrimaryColor();
    },
    circle() {
      return this.settings?.display === 'inline' && this.settings?.shape === 'circle';
    },
    hasBackground() {
      // The background color fills the dropdown's button and the circles: inline text has none
      return this.settings?.display !== 'inline' || this.circle;
    },
    defaultBackgroundColor() {
      // A circle is always filled; the dropdown's button only with a chosen background
      return this.circle ? this.$languageSwitcherStyle.DEFAULT_BACKGROUND_COLOR : null;
    },
    lowContrast() {
      if (!this.settings) {
        return false;
      }
      const selectedColor = this.settings.selectedColor || this.primaryColor;
      const backgroundColor = this.settings.backgroundColor || this.defaultBackgroundColor;
      // Each text the switcher draws, on what it is drawn on: the selected language of the dropdown's list in the
      // selected color on the list's white surface, whatever the display, a switcher being a dropdown on mobile; a
      // circle's text in the more readable of a light and a dark text on its fill; the inline text in the selected
      // color on the top bar it is drawn on, scrolled or not; the dropdown's button label on its chosen background, a
      // button with none taking the top bar's own text color
      const pairs = [[selectedColor, this.$blockColors.LIGHT_TEXT_COLOR]];
      if (this.circle) {
        pairs.push([this.$blockColors.getReadableTextColor(selectedColor), selectedColor]);
      } else if (this.settings.display === 'inline') {
        this.$languageSwitcherStyle.getTopBarColors(this.$root.$el)
          .forEach(topBarColor => pairs.push([selectedColor, topBarColor]));
      }
      if (this.hasBackground && backgroundColor) {
        pairs.push([this.$blockColors.getReadableTextColor(backgroundColor), backgroundColor]);
      }
      return pairs.some(([text, background]) => this.$blockColors.hasLowContrast(text, [background]));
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
    // The drawer moves itself under the page's applications root: it is removed with this component
    this.$refs.drawer?.$el?.remove();
  },
  methods: {
    open() {
      this.reset();
      this.loading = true;
      this.$refs.drawer.open();
      return Promise.all([
        this.$blockService.getBlockForEdit(this.$root.name),
        this.$languageSwitcherStyle.getPlatformLanguages(),
      ])
        .then(([block, platformLanguages]) => {
          this.settings = this.$languageSwitcherStyle.toEditedSettings(block?.settings, platformLanguages);
          // A block never saved offers the site's default language: saving it as shown is a change.
          // The languages are compared as stored, so that one the platform no longer offers,
          // left out of the list shown, is a change to save
          const storedLanguages = block?.settings?.languages;
          this.originalSettings = JSON.stringify(storedLanguages?.length
            ? {...this.$languageSwitcherStyle.toStoredSettings(this.settings), languages: storedLanguages}
            : {});
        })
        .catch(() => {
          this.$root.$emit('alert-message', this.$t('contentBlock.error.loading'), 'error');
          this.close();
        })
        .finally(() => this.loading = false);
    },
    snapshot() {
      return JSON.stringify(this.$languageSwitcherStyle.toStoredSettings(this.settings));
    },
    languageClass(language) {
      return `block-language-switcher-language block-language-switcher-language-${language.id}`;
    },
    selectLanguage(language, selected) {
      this.settings.languages = this.settings.languages
        .map(row => (row.id === language.id && {...row, selected: !!selected || row.locked}) || row);
      // A screen reader announces each box's native checked, which the browser restores after the box's click:
      // it is set once the click is over
      window.setTimeout(() => {
        this.$refs.languages?.$el?.querySelectorAll?.('.block-item-row')?.forEach?.((row, index) => {
          const input = row.querySelector('input[type="checkbox"]');
          if (input && this.settings?.languages?.[index]) {
            input.checked = this.settings.languages[index].selected;
          }
        });
      });
    },
    save() {
      if (this.disabled) {
        return;
      }
      this.saving = true;
      return this.$blockService.saveBlock(this.$root.name, this.$languageSwitcherStyle.toStoredSettings(this.settings))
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
    },
  },
};
</script>
