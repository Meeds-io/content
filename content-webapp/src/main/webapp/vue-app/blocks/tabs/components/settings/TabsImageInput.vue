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
        v-if="preview"
        class="block-tabs-image-preview me-2"
        style="width: 96px; height: 54px;">
        <img
          :src="preview"
          :alt="value.altText || ''"
          style="width: 100%; height: 100%; object-fit: cover;">
      </div>
      <v-btn
        class="btn block-tabs-image-upload"
        text
        @click="openImageDrawer">
        <v-icon size="14" class="me-2">{{ value ? 'fa-edit' : 'fa-upload' }}</v-icon>
        {{ $t(value ? 'contentBlock.tabs.tab.editImage' : 'contentBlock.tabs.tab.uploadImage') }}
      </v-btn>
      <v-btn
        v-if="value"
        :title="$t('contentBlock.tabs.tab.deleteImage')"
        :aria-label="$t('contentBlock.tabs.tab.deleteImage')"
        class="block-tabs-image-delete"
        icon
        small
        @click="deleteImage">
        <v-icon class="error-color" size="14">fa-trash-alt</v-icon>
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
        :rules="altTextRules"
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
    // The block name, which a kept image is read from
    name: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    newPreview: null,
  }),
  computed: {
    preview() {
      if (this.value?.uploadId) {
        return this.newPreview;
      }
      return this.value?.fileId && this.$tabsStyle.getImageUrl(this.name, this.value.fileId);
    },
    tooLarge() {
      // The block refuses, at its save, a new image over the platform's upload limit: the image drawer allows more
      const limit = this.$root.imageUploadLimit;
      const base64 = this.value?.uploadId && this.newPreview?.split?.(',')?.[1];
      if (!(limit > 0) || !base64) {
        return false;
      }
      const size = base64.length * 3 / 4 - (base64.endsWith('==') ? 2 : (base64.endsWith('=') ? 1 : 0));
      return size > limit * 1024 * 1024;
    },
    altTextRules() {
      // The image drawer takes a longer text than a block keeps: the block keeps the trimmed text
      return [value => (value?.trim?.()?.length || 0) <= this.$tabsStyle.MAX_ALT_TEXT_LENGTH
        || this.$t('contentBlock.tabs.tab.altTextTooLong', {0: this.$tabsStyle.MAX_ALT_TEXT_LENGTH})];
    },
  },
  watch: {
    tooLarge() {
      this.$emit('update:too-large', this.tooLarge);
    },
  },
  methods: {
    openImageDrawer() {
      // Upload, then Edit opens 'Edit your picture' on the image
      this.$refs.imageDrawer.open(this.value ? {src: this.preview, altText: this.value.altText} : null, true);
    },
    updateImage(data) {
      // The image drawer uploads the image again whenever it is applied, its alternative text changed alone included
      if (data?.uploadId) {
        this.newPreview = data.src || data.data || null;
        this.$emit('input', {uploadId: data.uploadId, altText: data.altText || null});
      }
    },
    deleteImage() {
      this.newPreview = null;
      this.$emit('input', null);
    },
  },
};
</script>
