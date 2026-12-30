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
  <div class="block-video-source">
    <block-choice-input
      :value="value.source"
      :choices="sources"
      :label-key="labelKey"
      :class-prefix="classPrefix"
      name="source"
      @input="set('source', $event)" />
    <template v-if="value.source === 'url'">
      <div class="text-header mt-4 mb-2">{{ $t('contentBlock.video.url') }}</div>
      <v-text-field
        :id="urlId"
        :value="value.url"
        :rules="rules"
        :placeholder="$t('contentBlock.video.url.placeholder')"
        :aria-label="$t('contentBlock.video.url')"
        :maxlength="$videoStyle.MAX_URL_LENGTH"
        :class="`${classPrefix}-url`"
        class="pt-0 mt-0"
        type="url"
        outlined
        dense
        @input="set('url', $event)" />
    </template>
    <block-video-document-input
      v-else-if="value.source === $videoStyle.DOCUMENTS_SOURCE"
      :value="value.document"
      :documents-source="documentsSource"
      @input="set('document', $event)" />
    <block-video-file-input
      v-else
      :value="value.video"
      :name="name"
      @input="set('video', $event)"
      @update:uploading="$emit('update:uploading', $event)" />
  </div>
</template>
<script>
export default {
  props: {
    // The video's source and the value of each source: {source, url, video, document}
    value: {
      type: Object,
      default: null,
    },
    // The block name, an uploaded video is kept under
    name: {
      type: String,
      default: null,
    },
    // The label of the source choice, and with '.<source>' the label of each source
    labelKey: {
      type: String,
      default: 'contentBlock.video.source',
    },
    classPrefix: {
      type: String,
      default: 'block-video',
    },
    urlId: {
      type: String,
      default: 'blockVideoUrl',
    },
  },
  data: () => ({
    documentsSource: null,
  }),
  computed: {
    rules() {
      return [
        v => !!v?.trim()?.length || ' ',
        v => !v?.trim()?.length || this.$videoStyle.VIDEO_URL.test(v.trim()) || this.$t('contentBlock.video.url.invalid'),
      ];
    },
    sources() {
      // The documents are offered where an application contributes them, and stay shown for a video already chosen there
      return this.$videoStyle.SOURCES.filter(source => source !== this.$videoStyle.DOCUMENTS_SOURCE
        || this.documentsSource
        || this.value?.source === source);
    },
    sourceExtensionEvent() {
      return `extension-${this.$videoStyle.SOURCE_EXTENSION_APP}-${this.$videoStyle.SOURCE_EXTENSION_TYPE}-updated`;
    },
  },
  created() {
    this.refreshDocumentsSource();
    document.addEventListener(this.sourceExtensionEvent, this.refreshDocumentsSource);
    // The modules that contribute a source are asked for when the input first shows: their extension refreshes the
    // choice
    this.$utils?.includeExtensions?.(this.$videoStyle.SOURCE_EXTENSION_MODULE)?.then?.(this.refreshDocumentsSource);
  },
  beforeDestroy() {
    document.removeEventListener(this.sourceExtensionEvent, this.refreshDocumentsSource);
  },
  methods: {
    refreshDocumentsSource() {
      this.documentsSource = this.$videoStyle.getDocumentsSource();
    },
    set(key, keyValue) {
      this.$emit('input', {...this.value, [key]: keyValue});
    },
  },
};
</script>
