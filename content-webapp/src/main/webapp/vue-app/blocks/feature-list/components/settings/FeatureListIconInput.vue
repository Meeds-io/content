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
  <div class="block-feature-list-icon-settings">
    <div class="text-header mb-2">{{ $t('contentBlock.featureList.item.icon') }}</div>
    <div class="d-flex align-center">
      <img
        v-if="preview"
        :src="preview"
        class="block-feature-list-icon-image-preview me-4"
        style="height: 20px; max-width: 40px; object-fit: contain;"
        alt="">
      <v-icon
        v-else-if="iconName"
        :size="20"
        class="me-4 icon-default-color block-feature-list-icon-preview">
        {{ iconName }}
      </v-icon>
      <font-icon-input
        :value="iconName"
        class="my-auto me-2 block-feature-list-icon-choose"
        button-label="contentBlock.featureList.item.icon.choose"
        no-label
        no-icon
        no-default
        @input="chooseIcon" />
      <v-btn
        class="btn block-feature-list-icon-upload"
        @click="$emit('upload')">
        {{ $t('contentBlock.featureList.item.icon.upload') }}
      </v-btn>
      <v-btn
        v-if="iconName || iconImage"
        :title="$t('contentBlock.featureList.item.icon.remove')"
        :aria-label="$t('contentBlock.featureList.item.icon.remove')"
        class="block-feature-list-icon-remove ms-2"
        icon
        small
        @click="remove">
        <v-icon class="error-color" size="14">fa-trash-alt</v-icon>
      </v-btn>
    </div>
    <v-alert
      v-if="tooLarge"
      type="error"
      class="mt-2 mb-0 block-feature-list-icon-error"
      dense
      outlined
      text>
      {{ $t('contentBlock.featureList.item.icon.tooLarge', {0: $root.imageUploadLimit}) }}
    </v-alert>
  </div>
</template>
<script>
export default {
  props: {
    // An icon of the library
    iconName: {
      type: String,
      default: null,
    },
    // An uploaded image, shown in place of the library's icon: {fileId} kept, or {uploadId} new
    iconImage: {
      type: Object,
      default: null,
    },
    // The address the uploaded image shows from
    preview: {
      type: String,
      default: null,
    },
    tooLarge: {
      type: Boolean,
      default: false,
    },
  },
  methods: {
    chooseIcon(iconName) {
      this.$emit('update:icon-name', iconName || null);
      // An icon of the library replaces the uploaded one
      if (iconName && this.iconImage) {
        this.$emit('update:icon-image', null);
      }
    },
    remove() {
      this.$emit('update:icon-name', null);
      this.$emit('update:icon-image', null);
    },
  },
};
</script>
