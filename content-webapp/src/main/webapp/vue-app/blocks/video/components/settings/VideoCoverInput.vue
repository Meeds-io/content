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
  <div class="block-video-cover-input">
    <div class="text-header mt-4 mb-2">{{ $t('contentBlock.video.cover') }}</div>
    <div class="d-flex align-center">
      <div
        v-if="preview"
        class="overflow-hidden light-grey-background-color me-4 flex-shrink-0 block-video-cover-preview"
        style="width: 64px; height: 36px; border-radius: 6px;">
        <img
          :src="preview"
          :alt="value.altText || ''"
          style="width: 100%; height: 100%; object-fit: cover;">
      </div>
      <v-btn
        class="btn me-4 block-video-cover-upload"
        @click="openImageDrawer(false)">
        {{ $t('contentBlock.video.cover.upload') }}
      </v-btn>
      <v-btn
        v-if="value"
        class="btn block-video-cover-edit"
        @click="openImageDrawer(true)">
        {{ $t('contentBlock.video.cover.edit') }}
      </v-btn>
      <v-btn
        v-if="value"
        :title="$t('contentBlock.video.cover.delete')"
        :aria-label="$t('contentBlock.video.cover.delete')"
        class="ms-2 block-video-cover-delete"
        icon
        small
        @click="deleteImage">
        <v-icon class="error-color" size="14">fa-trash-alt</v-icon>
      </v-btn>
    </div>
    <div class="text-subtitle mt-2">{{ $t('contentBlock.video.cover.help') }}</div>
    <div
      v-if="tooLarge"
      class="error-color text-font-small-size text-start mt-2 block-video-cover-error"
      role="alert">
      {{ $t('contentBlock.video.cover.tooLarge', {0: $root.imageUploadLimit}) }}
    </div>
    <template v-if="value">
      <div class="text-header mt-4 mb-2">{{ $t('contentBlock.video.cover.altText') }}</div>
      <v-text-field
        :value="value.altText"
        :rules="active ? altTextRules : []"
        :counter="$videoStyle.MAX_ALT_TEXT_LENGTH"
        :aria-label="$t('contentBlock.video.cover.altText')"
        class="pt-0 mt-0 block-video-cover-alt-text"
        outlined
        dense
        @input="$emit('input', {...value, altText: $event || null})" />
    </template>
    <attachments-image-crop-drawer
      ref="imageDrawer"
      :max-image-width="$videoStyle.IMAGE_MAX_WIDTH"
      can-upload
      back-icon
      embedded
      @update="updateImage" />
  </div>
</template>
<script>
export default {
  props: {
    // The cover image: {fileId} kept, or {uploadId} new, with its altText
    value: {
      type: Object,
      default: null,
    },
    // Whether the host shows the input: a hidden one does not hold the drawer's form invalid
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
      return this.value?.fileId ? this.$videoStyle.getImageUrl(this.name, this.value.fileId) : null;
    },
    tooLarge() {
      return !!this.value?.uploadId && this.$videoStyle.isOverUploadLimit(this.preview, this.$root.imageUploadLimit);
    },
    altTextRules() {
      // The image drawer takes a longer text than a block keeps: the block keeps the trimmed text
      return [value => (value?.trim?.()?.length || 0) <= this.$videoStyle.MAX_ALT_TEXT_LENGTH
        || this.$t('contentBlock.video.cover.altTextTooLong', {0: this.$videoStyle.MAX_ALT_TEXT_LENGTH})];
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
  beforeDestroy() {
    // The drawer moves itself under the page's applications root: it is removed with this component
    this.$refs.imageDrawer?.$el?.remove();
  },
  methods: {
    openImageDrawer(edit) {
      // Upload takes a new image; Edit opens the image drawer on the cover
      this.$refs.imageDrawer.open(edit && this.value ? {src: this.preview, altText: this.value.altText} : null, true);
    },
    updateImage(data) {
      // The image drawer uploads the image again whenever it is applied, its alternative text changed alone included
      if (data?.uploadId) {
        this.$set(this.uploadPreviews, data.uploadId, data.src || data.data || null);
        this.$emit('input', {uploadId: data.uploadId, altText: data.altText || null});
      }
    },
    deleteImage() {
      this.$emit('input', null);
    },
  },
};
</script>
