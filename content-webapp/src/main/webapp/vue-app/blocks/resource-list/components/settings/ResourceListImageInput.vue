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
  <div class="block-resource-list-image-input">
    <div class="text-header mb-2">{{ $t('contentBlock.resourceList.resource.image') }}</div>
    <div class="d-flex align-center">
      <div
        v-if="preview"
        class="d-flex align-center justify-center overflow-hidden light-grey-background-color me-4 block-resource-list-image-preview"
        style="width: 64px; height: 40px; border-radius: 6px;">
        <img
          :src="preview"
          :alt="image.altText || ''"
          style="width: 100%; height: 100%; object-fit: contain;">
      </div>
      <v-icon
        v-else-if="imageIcon"
        :size="32"
        class="me-4 icon-default-color block-resource-list-image-icon-preview">
        {{ imageIcon }}
      </v-icon>
      <font-icon-input
        :value="imageIcon"
        class="my-auto me-4 block-resource-list-image-choose"
        button-label="contentBlock.resourceList.resource.image.choose"
        no-label
        no-icon
        no-default
        @input="chooseIcon" />
      <v-btn
        class="btn block-resource-list-image-upload"
        @click="openImageDrawer">
        {{ $t('contentBlock.resourceList.resource.image.upload') }}
      </v-btn>
      <v-btn
        v-if="image || imageIcon"
        :title="$t('contentBlock.resourceList.resource.image.delete')"
        :aria-label="$t('contentBlock.resourceList.resource.image.delete')"
        class="ms-2 block-resource-list-image-delete"
        icon
        small
        @click="deleteImage">
        <v-icon class="error-color" size="14">fa-trash-alt</v-icon>
      </v-btn>
    </div>
    <v-alert
      v-if="tooLarge"
      type="error"
      class="mt-2 mb-0 block-resource-list-image-error"
      dense
      outlined
      text>
      {{ $t('contentBlock.resourceList.resource.image.tooLarge', {0: $root.imageUploadLimit}) }}
    </v-alert>
    <template v-if="image">
      <div class="text-header mt-4 mb-2">{{ $t('contentBlock.resourceList.resource.image.altText') }}</div>
      <v-text-field
        :value="image.altText"
        :rules="altTextRules"
        :counter="$resourceListStyle.MAX_ALT_TEXT_LENGTH"
        :aria-label="$t('contentBlock.resourceList.resource.image.altText')"
        class="pt-0 mt-0 block-resource-list-image-alt-text"
        outlined
        dense
        @input="$emit('update:image', {...image, altText: $event || null})" />
    </template>
    <attachments-image-crop-drawer
      ref="imageDrawer"
      :max-image-width="$resourceListStyle.IMAGE_MAX_WIDTH"
      can-upload
      back-icon
      embedded
      @update="updateImage" />
  </div>
</template>
<script>
export default {
  props: {
    // The uploaded image of the resource: its file id once stored, its upload id until then
    image: {
      type: Object,
      default: null,
    },
    // The icon of the library the resource shows when it has no uploaded image
    imageIcon: {
      type: String,
      default: null,
    },
    // The block name, the stored images are read with
    name: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    newImagePreview: null,
  }),
  computed: {
    preview() {
      if (this.image?.uploadId) {
        return this.newImagePreview;
      }
      return this.image?.fileId ? this.$resourceListStyle.getImageUrl(this.name, this.image.fileId) : null;
    },
    tooLarge() {
      return !!this.image?.uploadId
        && this.$resourceListStyle.isOverUploadLimit(this.newImagePreview, this.$root.imageUploadLimit);
    },
    altTextRules() {
      // The image drawer takes a longer text than a block keeps: the block keeps the trimmed text
      return [value => (value?.trim?.()?.length || 0) <= this.$resourceListStyle.MAX_ALT_TEXT_LENGTH
        || this.$t('contentBlock.resourceList.resource.image.altTextTooLong', {0: this.$resourceListStyle.MAX_ALT_TEXT_LENGTH})];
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
    openImageDrawer() {
      this.$refs.imageDrawer.open(this.image ? {src: this.preview, altText: this.image.altText} : null, true);
    },
    chooseIcon(icon) {
      this.$emit('update:image-icon', icon || null);
      if (icon) {
        this.newImagePreview = null;
        this.$emit('update:image', null);
      }
    },
    updateImage(data) {
      // The image drawer uploads the image again whenever it is applied, its alternative text changed alone included
      if (data?.uploadId) {
        this.newImagePreview = data.src || data.data || null;
        this.$emit('update:image-icon', null);
        this.$emit('update:image', {uploadId: data.uploadId, altText: data.altText || null});
      }
    },
    deleteImage() {
      this.newImagePreview = null;
      this.$emit('update:image', null);
      this.$emit('update:image-icon', null);
    },
  },
};
</script>
