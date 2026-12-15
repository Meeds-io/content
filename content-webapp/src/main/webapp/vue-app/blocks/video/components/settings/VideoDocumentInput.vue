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
  <div class="block-video-document-input">
    <div class="text-header mt-4 mb-2">{{ $t('contentBlock.video.document') }}</div>
    <div class="d-flex align-center">
      <v-icon
        v-if="hasDocument"
        size="20"
        class="me-2 icon-default-color">
        fa-film
      </v-icon>
      <div
        v-if="hasDocument"
        class="text-truncate me-4 block-video-document-name">
        {{ value.name || $t('contentBlock.video.document.chosen') }}
      </div>
      <v-btn
        v-if="documentsSource"
        :loading="picking"
        class="btn flex-shrink-0 block-video-document-choose"
        @click="pick">
        {{ hasDocument ? $t('contentBlock.video.document.change') : $t('contentBlock.video.document.choose') }}
      </v-btn>
    </div>
    <div class="text-subtitle mt-2">
      {{ documentsSource ? $t('contentBlock.video.document.help') : $t('contentBlock.video.document.unavailable') }}
    </div>
    <div
      class="text-subtitle text-start mt-2 block-video-document-public"
      role="status">
      <template v-if="hasDocument && $root.publicPage">
        <v-icon
          size="16"
          class="me-1 warning--text">
          fa-exclamation-triangle
        </v-icon>
        {{ $t('contentBlock.video.document.public') }}
      </template>
    </div>
    <div
      v-if="error"
      class="error-color text-font-small-size text-start mt-2 block-video-document-error"
      role="alert">
      {{ $t('contentBlock.video.document.error') }}
    </div>
  </div>
</template>
<script>
export default {
  props: {
    // The video of the documents: {url, name}
    value: {
      type: Object,
      default: null,
    },
    // What the platform contributes to choose a video in its documents, null when nothing does
    documentsSource: {
      type: Object,
      default: null,
    },
  },
  data: () => ({
    picking: false,
    error: false,
  }),
  computed: {
    hasDocument() {
      return !!this.value?.url;
    },
  },
  methods: {
    pick() {
      this.error = false;
      this.picking = true;
      return Promise.resolve()
        .then(() => this.documentsSource.pick({types: this.$videoStyle.VIDEO_TYPES}))
        .then(file => {
          // A file the application would not play is not kept: the drawer then says the choice failed
          if (file?.url && !this.$videoStyle.getDocumentUrl({document: file})) {
            throw new Error('The chosen file is not one of the documents service');
          } else if (file?.url) {
            this.$emit('input', {url: file.url, name: file.name || null});
          }
        })
        .catch(() => this.error = true)
        .finally(() => this.picking = false);
    },
  },
};
</script>
