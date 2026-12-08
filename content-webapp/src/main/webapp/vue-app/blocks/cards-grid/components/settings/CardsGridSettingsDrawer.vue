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
      class="block-cards-grid-settings-drawer"
      eager
      @closed="reset">
      <template slot="title">
        {{ $t('contentBlock.cardsGrid.drawer.title') }}
      </template>
      <template v-if="settings" #content>
        <v-form
          ref="form"
          v-model="valid"
          class="pa-4"
          @submit.prevent="save">
          <div class="text-header mb-2">{{ $t('contentBlock.cardsGrid.cards') }}</div>
          <block-item-list
            :items="settings.cards"
            :max="$cardsGridStyle.MAX_CARDS"
            add-label-key="contentBlock.cardsGrid.addCard"
            class="block-cards-grid-cards"
            @input="settings.cards = $event"
            @edit="editCard"
            @add="addCard">
            <template #default="{item}">
              {{ cardLabel(item) }}
            </template>
          </block-item-list>

          <block-choice-input
            v-model="settings.display"
            :choices="$cardsGridStyle.DISPLAYS"
            label-key="contentBlock.cardsGrid.display"
            class-prefix="block-cards-grid"
            name="display" />
          <block-choice-input
            v-model="settings.cardsPerRow"
            :choices="$cardsGridStyle.CARDS_PER_ROW"
            label-key="contentBlock.cardsGrid.cardsPerRow"
            class-prefix="block-cards-grid"
            name="cardsPerRow" />
          <block-choice-input
            v-model="settings.imageFit"
            :choices="$cardsGridStyle.IMAGE_FITS"
            label-key="contentBlock.cardsGrid.imageFit"
            class-prefix="block-cards-grid"
            name="imageFit" />

          <styling-color-picker
            :value="settings.labelColor"
            :placeholder="defaultLabelColor"
            :label="$t('contentBlock.cardsGrid.labelColor')"
            class="mt-4 block-cards-grid-label-color"
            resettable
            @input="settings.labelColor = $event || null" />
          <v-alert
            v-if="lowContrast"
            type="warning"
            class="mt-2 mb-0 block-cards-grid-contrast-warning"
            dense
            outlined
            text>
            {{ $t('contentBlock.warning.lowContrast') }}
          </v-alert>

          <block-choice-input
            v-model="settings.clickable"
            :choices="$cardsGridStyle.CLICKABLE"
            label-key="contentBlock.cardsGrid.clickable"
            class-prefix="block-cards-grid"
            name="clickable" />

          <div class="d-flex align-center mt-4">
            <div class="text-header text-start flex-grow-1">{{ $t('contentBlock.cardsGrid.shadow') }}</div>
            <v-switch
              v-model="settings.shadow"
              :aria-label="$t('contentBlock.cardsGrid.shadow')"
              class="my-0 ms-auto block-cards-grid-shadow"
              hide-details />
          </div>
          <block-radius-input v-model="settings.radius" class-prefix="block-cards-grid" />
        </v-form>
      </template>
      <template #footer>
        <div class="d-flex">
          <v-btn
            class="btn ms-auto me-2 block-cards-grid-cancel"
            @click="close">
            {{ $t('contentBlock.label.cancel') }}
          </v-btn>
          <v-btn
            :disabled="disabled"
            :loading="saving"
            class="btn primary block-cards-grid-save"
            @click="save">
            {{ $t('contentBlock.label.save') }}
          </v-btn>
        </div>
      </template>
    </exo-drawer>
    <block-cards-grid-card-drawer
      ref="cardDrawer"
      @apply="applyCard" />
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
      return !!this.settings && JSON.stringify(this.settings) !== this.originalSettings;
    },
    disabled() {
      return !this.valid || !this.modified;
    },
    lowContrast() {
      // The texts show on the card's surface, read where the application sits
      const cardColor = this.$cardsGridStyle.getCardBackgroundColor(this.$root.$el);
      return !!this.settings?.labelColor && this.$blockColors.hasLowContrast(this.settings.labelColor, [cardColor]);
    },
    defaultLabelColor() {
      return this.settings && this.$cardsGridStyle.getDefaultLabelColor(this.$root.$el);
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
    this.$refs.cardDrawer?.$el?.remove();
  },
  methods: {
    open() {
      this.reset();
      this.loading = true;
      this.$refs.drawer.open();
      return this.$blockService.getBlockForEdit(this.$root.name)
        .then(block => {
          this.settings = this.$cardsGridStyle.toEditedSettings(block?.settings);
          this.originalSettings = JSON.stringify(this.settings);
        })
        .catch(() => {
          this.$root.$emit('alert-message', this.$t('contentBlock.error.loading'), 'error');
          this.close();
        })
        .finally(() => this.loading = false);
    },
    cardLabel(card) {
      const language = this.$root.language;
      const defaultLanguage = this.$root.defaultLanguage;
      const text = card.name?.[language] || card.name?.[defaultLanguage] || Object.values(card.name || {}).find(value => value)
        || card.topic?.[language] || card.topic?.[defaultLanguage] || Object.values(card.topic || {}).find(value => value);
      return text || this.$t('contentBlock.cardsGrid.untitledCard');
    },
    addCard() {
      this.editedIndex = null;
      this.$refs.cardDrawer.open(null, this.$root.name, this.settings.clickable);
    },
    editCard(index) {
      this.editedIndex = index;
      this.$refs.cardDrawer.open(this.settings.cards[index], this.$root.name, this.settings.clickable);
    },
    applyCard(card) {
      const cards = this.settings.cards.slice();
      if (this.editedIndex === null) {
        cards.push(card);
      } else {
        cards.splice(this.editedIndex, 1, card);
      }
      this.settings.cards = cards;
      this.editedIndex = null;
    },
    save() {
      if (this.disabled) {
        return;
      }
      this.saving = true;
      return this.$blockService.saveBlock(this.$root.name, this.$cardsGridStyle.toStoredSettings(this.settings))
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
      this.editedIndex = null;
    },
  },
};
</script>
