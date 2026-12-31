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
  <div class="block-tabs-image-input">
    <div class="text-header mt-4 mb-2">{{ $t('contentBlock.tabs.tab.image') }}</div>
    <div class="d-flex align-center">
      <div
        class="block-tabs-image-preview grey-background border-radius overflow-hidden flex-shrink-0 me-3"
        style="width: 80px; height: 48px;">
        <img
          v-if="preview"
          :src="preview"
          :alt="value.altText || ''"
          style="width: 100%; height: 100%; object-fit: cover;">
      </div>
      <v-btn
        class="btn me-3 block-tabs-image-upload"
        @click="openImageDrawer(false)">
        {{ $t('contentBlock.tabs.tab.uploadImage') }}
      </v-btn>
      <v-btn
        :disabled="!value"
        class="btn block-tabs-image-edit"
        @click="openImageDrawer(true)">
        {{ $t('contentBlock.tabs.tab.editImage') }}
      </v-btn>
    </div>
    <v-alert
      v-if="tooLarge"
      type="error"
      class="mt-2 mb-0 block-tabs-image-error"
      dense
      outlined
      text>
      {{ $t('contentBlock.tabs.tab.imageTooLarge', {0: $root.imageUploadLimit}) }}
    </v-alert>
    <template v-if="value">
      <div class="text-header mt-4 mb-2">{{ $t('contentBlock.tabs.tab.altText') }}</div>
      <v-text-field
        :value="value.altText"
        :rules="active ? altTextRules : []"
        :counter="$tabsStyle.MAX_ALT_TEXT_LENGTH"
        :aria-label="$t('contentBlock.tabs.tab.altText')"
        class="pt-0 mt-0 block-tabs-image-alt-text"
        outlined
        dense
        @input="$emit('input', {...value, altText: $event})" />
    </template>
    <attachments-image-crop-drawer
      ref="imageDrawer"
      :max-image-width="$tabsStyle.IMAGE_MAX_WIDTH"
      can-upload
      use-format
      device-formats
      back-icon
      embedded
      @update="updateImage" />
  </div>
</template>
<script>
export default {
  props: {
    // The image: {fileId} kept, or {uploadId} new, with its altText
    value: {
      type: Object,
      default: null,
    },
    format: {
      type: String,
      default: null,
    },
    // The way the device of a device format is held
    orientation: {
      type: String,
      default: null,
    },
    // The color of the devices, one for every tab
    frameColor: {
      type: String,
      default: null,
    },
    // Whether the tab shows its image: a hidden input does not hold the drawer's form invalid
    active: {
      type: Boolean,
      default: true,
    },
    // The block name, which a kept image is read from
    name: {
      type: String,
      default: null,
    },
    // The previews of the images uploaded and not saved yet, by upload id: given by a host that outlives this input
    uploadPreviews: {
      type: Object,
      default: () => ({}),
    },
  },
  computed: {
    preview() {
      if (this.value?.uploadId) {
        return this.uploadPreviews[this.value.uploadId] || null;
      }
      return this.value?.fileId && this.$tabsStyle.getImageUrl(this.name, this.value.fileId);
    },
    tooLarge() {
      return !!this.value?.uploadId && this.$tabsStyle.isOverUploadLimit(this.preview, this.$root.imageUploadLimit);
    },
    altTextRules() {
      // The image drawer takes a longer text than a block keeps: the block keeps the trimmed text
      return [value => (value?.trim?.()?.length || 0) <= this.$tabsStyle.MAX_ALT_TEXT_LENGTH
        || this.$t('contentBlock.tabs.tab.altTextTooLong', {0: this.$tabsStyle.MAX_ALT_TEXT_LENGTH})];
    },
  },
  watch: {
    tooLarge: {
      immediate: true,
      handler() {
        this.$emit('update:too-large', this.tooLarge);
      },
    },
  },
  methods: {
    openImageDrawer(edit) {
      // Upload takes a new image; Edit opens 'Edit your picture' on the tab's image
      const frame = {frameColor: this.frameColor};
      this.$refs.imageDrawer.open(edit && this.value ? {
        src: this.preview,
        altText: this.value.altText,
        format: this.format,
        orientation: this.orientation,
        frame,
      } : {frame}, true);
    },
    updateImage(data) {
      // The image drawer uploads the image again whenever it is applied, its alternative text changed alone included
      if (data?.uploadId) {
        this.$set(this.uploadPreviews, data.uploadId, data.src || data.data || null);
        this.$emit('input', {uploadId: data.uploadId, altText: data.altText || null});
        this.$emit('update:format', data.format || null);
        this.$emit('update:orientation', data.orientation || null);
      }
    },
  },
};
</script>
