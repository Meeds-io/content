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
      class="block-key-figures-settings-drawer"
      allow-expand
      eager
      @closed="reset">
      <template slot="title">
        {{ $t('contentBlock.keyFigures.drawer.title') }}
      </template>
      <template v-if="settings" #content>
        <v-form
          ref="form"
          v-model="valid"
          class="pa-4"
          @submit.prevent="save">
          <div class="text-header mb-2">{{ $t('contentBlock.keyFigures.figures') }}</div>
          <block-item-list
            :items="settings.figures"
            :max="$keyFiguresStyle.MAX_FIGURES"
            add-label-key="contentBlock.keyFigures.addFigure"
            class="block-key-figures-list-input"
            @input="settings.figures = $event"
            @edit="editFigure"
            @add="addFigure">
            <template #default="{item}">
              {{ figureLabel(item) }}
            </template>
          </block-item-list>

          <block-choice-input
            v-model="settings.figuresPerRow"
            :choices="$keyFiguresStyle.FIGURES_PER_ROW"
            label-key="contentBlock.keyFigures.figuresPerRow"
            class-prefix="block-key-figures"
            name="figuresPerRow" />

          <div class="mt-4">
            <styling-color-picker
              :value="settings.numberColor"
              :placeholder="defaultNumberColor"
              :label="$t('contentBlock.keyFigures.numberColor')"
              class="block-key-figures-number-color"
              resettable
              @input="settings.numberColor = $event || null" />
          </div>
          <!-- The region is always there: a screen reader announces what appears inside an existing one -->
          <div role="status">
            <div
              v-if="lowContrast"
              class="error-color text-font-small-size text-start mt-2 block-key-figures-contrast-warning">
              {{ $t('contentBlock.warning.lowContrast') }}
            </div>
          </div>

          <div class="d-flex align-center mt-4">
            <div class="text-header text-start flex-grow-1">{{ $t('contentBlock.keyFigures.countUp') }}</div>
            <v-switch
              ref="countUp"
              v-model="settings.countUp"
              :aria-label="$t('contentBlock.keyFigures.countUp')"
              class="my-0 ms-auto block-key-figures-count-up"
              hide-details />
          </div>
        </v-form>
      </template>
      <template #footer>
        <div class="d-flex">
          <v-btn
            class="btn ms-auto me-2 block-key-figures-cancel"
            @click="close">
            {{ $t('contentBlock.label.cancel') }}
          </v-btn>
          <v-btn
            :disabled="disabled"
            :loading="saving"
            class="btn primary block-key-figures-save"
            @click="save">
            {{ $t('contentBlock.label.apply') }}
          </v-btn>
        </div>
      </template>
    </exo-drawer>
    <block-key-figure-drawer
      ref="figureDrawer"
      @apply="applyFigure" />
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
    defaultNumberColor() {
      return this.settings && this.$blockColors.getPrimaryColor();
    },
    lowContrast() {
      // The numbers show in their color on the application's background
      const color = this.settings?.numberColor || this.defaultNumberColor;
      return !!color && this.$blockColors.hasLowContrast(color, [this.$keyFiguresStyle.getBackgroundColor(this.$root.$el)]);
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
    'settings.countUp'() {
      this.syncSwitch('countUp');
    },
  },
  beforeDestroy() {
    // Each drawer moves itself under the page's applications root: it is removed with this component
    this.$refs.drawer?.$el?.remove();
    this.$refs.figureDrawer?.$el?.remove();
  },
  methods: {
    open() {
      this.reset();
      this.loading = true;
      this.$refs.drawer.open();
      return this.$blockService.getBlockForEdit(this.$root.name)
        .then(block => {
          this.settings = this.$keyFiguresStyle.toEditedSettings(block?.settings);
          this.originalSettings = JSON.stringify(this.settings);
        })
        .catch(() => {
          this.$root.$emit('alert-message', this.$t('contentBlock.error.loading'), 'error');
          this.close();
        })
        .finally(() => this.loading = false);
    },
    figureLabel(figure) {
      const unit = this.$keyFiguresStyle.getText(figure.unit, this.$root.language, this.$root.defaultLanguage);
      const label = this.$keyFiguresStyle.getText(figure.label, this.$root.language, this.$root.defaultLanguage);
      const number = unit ? `${figure.number} ${unit}` : figure.number;
      return label ? `${number} : ${label}` : number;
    },
    addFigure() {
      this.$refs.figureDrawer.open(null, this.$root.name, this.settings);
    },
    editFigure(index) {
      this.$refs.figureDrawer.open(this.settings.figures[index], this.$root.name, this.settings);
    },
    applyFigure(figure, original) {
      const figures = this.settings.figures.slice();
      const index = original ? figures.indexOf(original) : -1;
      if (index < 0) {
        figures.push(figure);
      } else {
        figures.splice(index, 1, figure);
      }
      this.settings.figures = figures;
    },
    save() {
      if (this.disabled) {
        return;
      }
      this.saving = true;
      return this.$blockService.saveBlock(this.$root.name, this.$keyFiguresStyle.toStoredSettings(this.settings))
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
    syncSwitch(key) {
      // A screen reader announces the input's native checked, which the browser restores after the switch's click:
      // it is set once the click is over
      window.setTimeout(() => {
        const input = this.$refs[key]?.$el?.querySelector?.('input');
        if (input && this.settings) {
          input.checked = !!this.settings[key];
        }
      });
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
