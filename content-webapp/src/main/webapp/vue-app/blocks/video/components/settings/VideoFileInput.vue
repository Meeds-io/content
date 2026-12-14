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
  <div class="block-video-file-input">
    <div class="text-header mt-4 mb-2">{{ $t('contentBlock.video.file') }}</div>
    <div class="d-flex align-center">
      <v-icon
        v-if="hasFile"
        size="20"
        class="me-2 icon-default-color">
        fa-film
      </v-icon>
      <div
        v-if="hasFile"
        class="text-truncate me-4 block-video-file-name">
        {{ fileName || $t('contentBlock.video.file.uploaded') }}
      </div>
      <v-btn
        :loading="uploading"
        class="btn flex-shrink-0 block-video-file-upload"
        @click="$refs.fileInput.click()">
        {{ hasFile ? $t('contentBlock.video.file.replace') : $t('contentBlock.video.file.upload') }}
      </v-btn>
      <input
        ref="fileInput"
        :accept="$videoStyle.VIDEO_TYPES.join(',')"
        :aria-label="$t('contentBlock.video.file')"
        class="d-none block-video-file"
        type="file"
        @change="uploadFile">
    </div>
    <v-progress-linear
      v-if="uploading"
      :value="progress"
      :aria-label="$t('contentBlock.video.file.uploading')"
      class="mt-2 block-video-file-progress"
      height="4" />
    <div class="text-subtitle mt-2">{{ helpText }}</div>
    <div
      v-if="errorKey"
      class="error-color text-font-small-size text-start mt-2 block-video-file-error"
      role="alert">
      {{ $t(errorKey, {0: $root.videoUploadLimit}) }}
    </div>
  </div>
</template>
<script>
export default {
  props: {
    // The video: {fileId} kept, or {uploadId} new
    value: {
      type: Object,
      default: null,
    },
    // The block name
    name: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    uploading: false,
    progress: 0,
    fileName: null,
    errorKey: null,
    progressTimer: null,
  }),
  computed: {
    hasFile() {
      return !!(this.value?.fileId || this.value?.uploadId);
    },
    helpText() {
      return this.$root.videoUploadLimit > 0
        ? this.$t('contentBlock.video.file.help', {0: this.$root.videoUploadLimit})
        : this.$t('contentBlock.video.file.helpNoLimit');
    },
  },
  watch: {
    uploading() {
      this.$emit('update:uploading', this.uploading);
    },
  },
  beforeDestroy() {
    this.stopProgress();
    this.$emit('update:uploading', false);
  },
  methods: {
    uploadFile(event) {
      const file = event?.target?.files?.[0];
      // The same file can be picked again after an error
      event.target.value = '';
      if (!file || this.uploading) {
        return;
      }
      this.errorKey = null;
      if (!this.$videoStyle.VIDEO_TYPES.includes(file.type)) {
        this.errorKey = 'contentBlock.error.invalidVideoType';
        return;
      } else if (this.$root.videoUploadLimit > 0 && file.size > this.$root.videoUploadLimit * 1024 * 1024) {
        this.errorKey = 'contentBlock.video.file.tooLarge';
        return;
      }
      const uploadId = this.$uploadService.generateRandomId();
      this.uploading = true;
      this.progress = 0;
      this.progressTimer = window.setInterval(() => this.$uploadService.getUploadProgress(uploadId)
        .then(percent => this.progress = Number(percent) || this.progress)
        .catch(() => null), 1000);
      return this.$uploadService.upload(file, uploadId)
        .then(receivedUploadId => {
          if (!receivedUploadId) {
            throw new Error('Upload refused');
          }
          this.fileName = file.name;
          this.$emit('input', {uploadId});
        })
        .catch(() => this.errorKey = 'contentBlock.video.file.uploadError')
        .finally(() => {
          this.stopProgress();
          this.uploading = false;
        });
    },
    stopProgress() {
      window.clearInterval(this.progressTimer);
      this.progressTimer = null;
    },
  },
};
</script>
