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
  <div class="block-button-icon-input">
    <div class="text-header mt-4 mb-2">{{ $t('contentBlock.button.icon') }}</div>
    <v-radio-group
      :value="value.position"
      class="my-0"
      hide-details
      row
      @change="set('position', $event)">
      <v-radio
        v-for="position in $buttonStyle.ICON_POSITIONS"
        :key="position"
        :label="$t(`contentBlock.button.icon.${position}`)"
        :value="position"
        :class="`block-button-icon-${position}`" />
    </v-radio-group>
    <template v-if="value.position !== 'none'">
      <div class="text-header mt-4 mb-2">{{ $t('contentBlock.button.icon.update') }}</div>
      <div class="d-flex align-center">
        <v-img
          v-if="hasImage"
          :src="imagePreview"
          class="me-4 flex-grow-0 flex-shrink-0 block-button-image-preview"
          width="24"
          height="24"
          contain
          eager />
        <v-icon
          v-else
          :size="24"
          class="me-4 icon-default-color">
          {{ value.name }}
        </v-icon>
        <font-icon-input
          :value="hasImage ? null : value.name"
          class="my-auto me-2 block-button-icon-choose"
          button-label="contentBlock.button.icon.choose"
          no-label
          no-icon
          no-default
          @input="chooseIcon" />
        <v-btn
          :loading="uploading"
          class="btn block-button-image-upload"
          @click="$refs.fileInput.click()">
          {{ $t('contentBlock.button.icon.upload') }}
        </v-btn>
        <input
          ref="fileInput"
          :accept="$buttonStyle.IMAGE_TYPES.join(',')"
          :aria-label="$t('contentBlock.button.icon.upload')"
          class="d-none block-button-image-file"
          type="file"
          @change="uploadImage">
      </div>
      <div class="d-flex align-center mt-2">
        <div class="flex-grow-1 text-start text-color">{{ hasImage ? $t('contentBlock.button.icon.imageSize') : $t('contentBlock.button.icon.size') }}</div>
        <number-input
          :value="value.size"
          :min="8"
          :max="96"
          :step="1"
          class="ms-auto block-button-icon-size"
          @input="set('size', $event)" />
      </div>
      <template v-if="hasImage">
        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.button.icon.altText') }}</div>
        <translation-text-field
          id="blockButtonImageAltText"
          :value="value.imageAltText"
          :rules="altTextRules"
          :placeholder="$t('contentBlock.button.icon.altText')"
          :maxlength="$buttonStyle.MAX_ALT_TEXT_LENGTH"
          drawer-title="contentBlock.button.icon.altText.translation"
          class="width-auto flex-grow-1 block-button-image-alt-text"
          no-expand-icon
          back-icon
          @input="set('imageAltText', $event)" />
      </template>
    </template>
  </div>
</template>
<script>
export default {
  props: {
    value: {
      type: Object,
      default: null,
    },
  },
  data: () => ({
    uploading: false,
    // The images uploaded and not saved yet, by upload id: the settings keep the upload id alone
    previews: {},
    // The upload whose image is still wanted: none once an icon was chosen since it started
    currentUploadId: null,
  }),
  computed: {
    hasImage() {
      return this.$buttonStyle.hasIconImage(this.value);
    },
    imagePreview() {
      const image = this.value.image;
      return image.uploadId ? this.previews[image.uploadId] : this.$buttonStyle.getImageUrl(this.$root.name, image.fileId);
    },
    altTextRules() {
      return [
        v => !v?.length || v.length <= this.$buttonStyle.MAX_ALT_TEXT_LENGTH || this.$t('contentBlock.error.textTooLong'),
      ];
    },
  },
  watch: {
    uploading() {
      this.$emit('update:uploading', this.uploading);
    },
    'value.name'() {
      this.dropUpload();
    },
  },
  beforeDestroy() {
    this.dropUpload();
    Object.values(this.previews).forEach(url => window.URL.revokeObjectURL(url));
    this.$emit('update:uploading', false);
  },
  methods: {
    dropUpload() {
      this.currentUploadId = null;
      this.uploading = false;
    },
    chooseIcon(name) {
      this.dropUpload();
      this.$emit('input', {...this.value, name, image: null, imageAltText: {}});
    },
    uploadImage(event) {
      const file = event?.target?.files?.[0];
      // The same file can be picked again after an error
      event.target.value = '';
      if (!file || this.uploading) {
        return;
      }
      if (!this.$buttonStyle.IMAGE_TYPES.includes(file.type)) {
        this.displayError('contentBlock.button.icon.invalidImageType');
        return;
      } else if (file.size > this.$buttonStyle.MAX_IMAGE_SIZE * 1024) {
        this.displayError('contentBlock.button.icon.imageTooLarge');
        return;
      }
      const uploadId = this.$uploadService.generateRandomId();
      this.currentUploadId = uploadId;
      this.uploading = true;
      return this.$uploadService.upload(file, uploadId)
        .then(receivedUploadId => {
          if (this.currentUploadId !== uploadId) {
            return;
          }
          if (!receivedUploadId) {
            throw new Error('Upload refused');
          }
          this.$set(this.previews, uploadId, window.URL.createObjectURL(file));
          // Another image has another alternative text
          this.$emit('input', {...this.value, image: {uploadId}, imageAltText: {}});
        })
        .catch(() => {
          if (this.currentUploadId === uploadId) {
            this.displayError('contentBlock.button.icon.uploadError');
          }
        })
        .finally(() => {
          if (this.currentUploadId === uploadId) {
            this.dropUpload();
          }
        });
    },
    displayError(key) {
      this.$root.$emit('alert-message', this.$t(key, {0: this.$buttonStyle.MAX_IMAGE_SIZE}), 'error');
    },
    set(field, fieldValue) {
      this.$emit('input', {...this.value, [field]: fieldValue});
    },
  },
};
</script>
