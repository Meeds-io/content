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
  <exo-drawer
    ref="drawer"
    v-model="drawer"
    :right="!$vuetify.rtl"
    :loading="loading || saving"
    :confirm-close="modified"
    :confirm-close-labels="confirmCloseLabels"
    class="block-video-settings-drawer"
    allow-expand
    eager
    @closed="reset">
    <template slot="title">
      {{ $t('contentBlock.video.drawer.title') }}
    </template>
    <template v-if="settings" #content>
      <v-form
        ref="form"
        v-model="valid"
        class="px-4 pb-4"
        @submit.prevent="save">
        <block-choice-input
          v-model="settings.source"
          :choices="sources"
          label-key="contentBlock.video.source"
          class-prefix="block-video"
          name="source" />

        <template v-if="settings.source === 'url'">
          <div class="text-header mt-4 mb-2">{{ $t('contentBlock.video.url') }}</div>
          <v-text-field
            id="blockVideoUrl"
            v-model="settings.url"
            :rules="rules.url"
            :placeholder="$t('contentBlock.video.url.placeholder')"
            :aria-label="$t('contentBlock.video.url')"
            :maxlength="$videoStyle.MAX_URL_LENGTH"
            class="pt-0 mt-0 block-video-url"
            type="url"
            outlined
            dense />
        </template>
        <block-video-document-input
          v-else-if="settings.source === $videoStyle.DOCUMENTS_SOURCE"
          v-model="settings.document"
          :documents-source="documentsSource" />
        <block-video-file-input
          v-else
          v-model="settings.video"
          :name="$root.name"
          @update:uploading="uploading = $event" />

        <block-video-cover-input
          v-model="settings.cover"
          :name="$root.name"
          @update:too-large="coverTooLarge = $event" />

        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.video.format') }}</div>
        <v-radio-group
          v-model="settings.format"
          class="my-0 block-video-format-input"
          hide-details
          row>
          <v-radio
            v-for="format in $videoStyle.FORMATS"
            :key="format.value"
            :label="format.value"
            :value="format.value"
            :class="`block-video-format-${format.name}`" />
        </v-radio-group>
      </v-form>
    </template>
    <template #footer>
      <div class="d-flex">
        <v-btn
          class="btn ms-auto me-2 block-video-cancel"
          @click="close">
          {{ $t('contentBlock.label.cancel') }}
        </v-btn>
        <v-btn
          :disabled="disabled"
          :loading="saving"
          class="btn primary block-video-save"
          @click="save">
          {{ $t('contentBlock.label.apply') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
export default {
  data: () => ({
    drawer: false,
    loading: false,
    saving: false,
    valid: false,
    uploading: false,
    coverTooLarge: false,
    settings: null,
    originalSettings: null,
    documentsSource: null,
  }),
  computed: {
    rules() {
      return {
        url: [
          v => !!v?.trim()?.length || ' ',
          v => !v?.trim()?.length || this.$videoStyle.VIDEO_URL.test(v.trim()) || this.$t('contentBlock.video.url.invalid'),
        ],
      };
    },
    modified() {
      return !!this.settings && JSON.stringify(this.settings) !== this.originalSettings;
    },
    sources() {
      // The documents are offered where an application contributes them, and stay shown for a video already chosen there
      return this.$videoStyle.SOURCES.filter(source => source !== this.$videoStyle.DOCUMENTS_SOURCE
        || this.documentsSource
        || this.settings?.source === source);
    },
    hasVideo() {
      if (this.settings?.source === 'upload') {
        return !!(this.settings.video?.fileId || this.settings.video?.uploadId);
      } else if (this.settings?.source === this.$videoStyle.DOCUMENTS_SOURCE) {
        return !!this.$videoStyle.getDocumentUrl(this.settings);
      }
      return !!this.settings?.url?.trim()?.length;
    },
    disabled() {
      return !this.valid || !this.modified || !this.hasVideo || this.uploading || this.coverTooLarge;
    },
    sourceExtensionEvent() {
      return `extension-${this.$videoStyle.SOURCE_EXTENSION_APP}-${this.$videoStyle.SOURCE_EXTENSION_TYPE}-updated`;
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
  watch: {
    'settings.format'() {
      // A screen reader announces each input's native checked, which the browser restores after the radio's click:
      // it is set once the click is over
      window.setTimeout(() => {
        this.$el?.querySelectorAll?.('.block-video-format-input input[type="radio"]')
          ?.forEach?.((input, index) => input.checked = this.$videoStyle.FORMATS[index].value === this.settings?.format);
      });
    },
  },
  created() {
    this.refreshDocumentsSource();
    document.addEventListener(this.sourceExtensionEvent, this.refreshDocumentsSource);
  },
  mounted() {
    document.querySelector('#vuetify-apps').appendChild(this.$el);
  },
  beforeDestroy() {
    document.removeEventListener(this.sourceExtensionEvent, this.refreshDocumentsSource);
  },
  methods: {
    refreshDocumentsSource() {
      this.documentsSource = this.$videoStyle.getDocumentsSource();
    },
    open() {
      this.reset();
      this.refreshDocumentsSource();
      // The modules that contribute a source are asked for at the first opening: their extension refreshes the choice
      this.$utils?.includeExtensions?.(this.$videoStyle.SOURCE_EXTENSION_MODULE)?.then?.(this.refreshDocumentsSource);
      this.loading = true;
      this.$refs.drawer.open();
      return this.$blockService.getBlockForEdit(this.$root.name)
        .then(block => {
          this.settings = this.$videoStyle.toEditedSettings(block?.settings);
          this.originalSettings = JSON.stringify(this.settings);
        })
        .catch(() => {
          this.$root.$emit('alert-message', this.$t('contentBlock.error.loading'), 'error');
          this.close();
        })
        .finally(() => this.loading = false);
    },
    save() {
      if (this.disabled) {
        return;
      }
      this.saving = true;
      return this.$blockService.saveBlock(this.$root.name, this.$videoStyle.toStoredSettings(this.settings))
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
      this.uploading = false;
      this.coverTooLarge = false;
    },
  },
};
</script>
