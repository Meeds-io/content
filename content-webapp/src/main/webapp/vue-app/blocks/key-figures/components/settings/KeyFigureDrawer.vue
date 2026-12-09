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
      class="block-key-figure-drawer"
      allow-expand
      go-back-button
      eager
      @closed="figure = null">
      <template slot="title">
        {{ $t('contentBlock.keyFigures.figure.editTitle') }}
      </template>
      <template v-if="figure" #content>
        <v-form
          v-model="valid"
          class="pa-4"
          @submit.prevent="apply">
          <div class="text-header mb-2">{{ $t('contentBlock.keyFigures.figure.number') }}</div>
          <v-text-field
            v-model="figure.number"
            :rules="numberRules"
            :aria-label="$t('contentBlock.keyFigures.figure.number')"
            class="pt-0 mt-0 block-key-figure-number-input"
            inputmode="numeric"
            hide-details="auto"
            outlined
            dense
            @input="keepDigits" />

          <div class="text-header mt-4 mb-2">{{ $t('contentBlock.keyFigures.figure.unit') }}</div>
          <translation-text-field
            id="blockKeyFigureUnit"
            v-model="figure.unit"
            :maxlength="$keyFiguresStyle.MAX_UNIT_LENGTH"
            drawer-title="contentBlock.keyFigures.figure.unit.translation"
            class="width-auto flex-grow-1 block-key-figure-unit-input"
            no-expand-icon
            back-icon />

          <div class="text-header mt-4 mb-2">{{ $t('contentBlock.keyFigures.figure.label') }}</div>
          <translation-text-field
            id="blockKeyFigureLabel"
            v-model="figure.label"
            :maxlength="$keyFiguresStyle.MAX_LABEL_LENGTH"
            drawer-title="contentBlock.keyFigures.figure.label.translation"
            class="width-auto flex-grow-1 block-key-figure-label-input"
            no-expand-icon
            back-icon />

          <block-key-figure-icon-input
            :icon.sync="figure.icon"
            :icon-name.sync="figure.iconName"
            :icon-image.sync="figure.iconImage"
            :preview="iconImagePreview"
            :too-large="iconImageTooLarge"
            @upload="openImageDrawer" />

          <div class="text-header mt-4 mb-2">{{ $t('contentBlock.keyFigures.figure.preview') }}</div>
          <div class="block-key-figure-preview light-grey-background-color border-radius pa-4">
            <block-key-figure
              :number="previewNumber"
              :unit="previewText(figure.unit)"
              :label="previewText(figure.label)"
              :icon-name="figure.icon === 'icon' ? figure.iconName : null"
              :icon-image-url="figure.icon === 'icon' ? iconImagePreview : null"
              :color="numberColor"
              size="preview" />
          </div>
          <div class="text-subtitle mt-2 block-key-figure-help">
            {{ $t('contentBlock.keyFigures.figure.help') }}
          </div>
        </v-form>
      </template>
      <template #footer>
        <div class="d-flex">
          <v-btn
            class="btn ms-auto me-2 block-key-figure-cancel"
            @click="close">
            {{ $t('contentBlock.label.cancel') }}
          </v-btn>
          <v-btn
            :disabled="disabled"
            class="btn primary block-key-figure-apply"
            @click="apply">
            {{ $t('contentBlock.label.apply') }}
          </v-btn>
        </div>
      </template>
    </exo-drawer>
    <attachments-image-crop-drawer
      ref="imageDrawer"
      :max-image-width="$keyFiguresStyle.ICON_IMAGE_MAX_WIDTH"
      can-upload
      back-icon
      embedded
      @update="updateIconImage" />
  </div>
</template>
<script>
export default {
  data: () => ({
    drawer: false,
    valid: true,
    figure: null,
    original: null,
    name: null,
    numberColor: null,
    // The images uploaded while the settings are open, by upload id: a figure shows its own when it is opened again
    uploadedPreviews: {},
  }),
  computed: {
    hasNumber() {
      return this.$keyFiguresStyle.NUMBER_PATTERN.test(this.figure?.number || '');
    },
    previewNumber() {
      return this.hasNumber ? Number(this.figure.number) : 0;
    },
    iconImagePreview() {
      const image = this.figure?.iconImage;
      if (image?.uploadId) {
        return this.uploadedPreviews[image.uploadId] || null;
      }
      return image?.fileId ? this.$keyFiguresStyle.getImageUrl(this.name, image.fileId) : null;
    },
    iconImageTooLarge() {
      return this.figure?.icon === 'icon' && !!this.figure.iconImage?.uploadId
        && this.$keyFiguresStyle.isOverUploadLimit(this.iconImagePreview, this.$root.imageUploadLimit);
    },
    disabled() {
      return !this.valid || !this.hasNumber || this.iconImageTooLarge;
    },
    numberRules() {
      return [
        value => !this.$keyFiguresStyle.TOO_LONG_NUMBER_PATTERN.test(value || '') || this.$t('contentBlock.keyFigures.figure.number.tooLong'),
        value => this.$keyFiguresStyle.NUMBER_PATTERN.test(value || '') || this.$t('contentBlock.keyFigures.figure.number.invalid'),
      ];
    },
  },
  beforeDestroy() {
    // Each drawer moves itself under the page's applications root: it is removed with this component
    this.$refs.drawer?.$el?.remove();
    this.$refs.imageDrawer?.$el?.remove();
  },
  methods: {
    open(figure, name, settings) {
      this.original = figure || null;
      this.name = name;
      this.numberColor = this.$keyFiguresStyle.getNumberColor(settings);
      this.figure = this.$keyFiguresStyle.toEditedFigure(figure);
      this.$refs.drawer.open();
    },
    keepDigits(value) {
      // The field holds digits only: anything else typed or pasted is dropped once the field has shown it
      const digits = (value || '').replace(/\D/g, '');
      if (digits !== value) {
        this.$nextTick(() => this.figure && (this.figure.number = digits));
      }
    },
    previewText(texts) {
      return this.$keyFiguresStyle.getText(texts, this.$root.language, this.$root.defaultLanguage) || null;
    },
    openImageDrawer() {
      this.$refs.imageDrawer.open(null, true);
    },
    updateIconImage(data) {
      if (data?.uploadId) {
        this.$set(this.uploadedPreviews, data.uploadId, data.src || data.data || null);
        this.figure.iconImage = {uploadId: data.uploadId};
        this.figure.iconName = null;
      }
    },
    apply() {
      if (this.disabled) {
        return;
      }
      this.$emit('apply', this.figure, this.original);
      this.close();
    },
    close() {
      this.$refs.drawer.close();
    },
  },
};
</script>
