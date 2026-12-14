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
  <v-responsive
    :aspect-ratio="aspectRatio"
    :max-width="maxWidth"
    class="block-video-view mx-auto overflow-hidden border-radius"
    style="background: linear-gradient(90deg, #1f2a3a, var(--allPagesPrimaryColor, #476a9c));">
    <iframe
      v-if="playing && playerUrl"
      :src="playerUrl"
      :title="$t('contentBlock.video.player')"
      class="block-video-embed d-block"
      style="width: 100%; height: 100%; border: 0;"
      allow="autoplay; encrypted-media; picture-in-picture; fullscreen"
      referrerpolicy="strict-origin-when-cross-origin"
      allowfullscreen></iframe>
    <video
      v-else-if="playing"
      ref="video"
      :src="videoUrl"
      :poster="coverUrl"
      :aria-label="$t('contentBlock.video.player')"
      class="block-video-player d-block"
      style="width: 100%; height: 100%; object-fit: contain; background: #000;"
      controls
      autoplay
      playsinline
      @error="stop"></video>
    <div
      v-else
      class="block-video-cover d-flex align-center justify-center position-relative"
      style="width: 100%; height: 100%;">
      <img
        v-if="coverUrl"
        :src="coverUrl"
        :alt="coverAltText"
        class="block-video-cover-image position-absolute"
        style="top: 0; left: 0; width: 100%; height: 100%; object-fit: cover;"
        loading="lazy">
      <v-btn
        :title="$t('contentBlock.video.play')"
        :aria-label="$t('contentBlock.video.play')"
        class="block-video-play white z-index-one"
        width="64"
        height="64"
        elevation="2"
        fab
        @click="play">
        <v-icon size="24" class="primary--text">fa-play</v-icon>
      </v-btn>
    </div>
  </v-responsive>
</template>
<script>
export default {
  props: {
    // The block name, the stored video and cover are read with
    name: {
      type: String,
      default: null,
    },
    settings: {
      type: Object,
      default: null,
    },
  },
  data: () => ({
    // The video is asked for once its visitor plays it: until then, only its cover loads
    playing: false,
  }),
  computed: {
    aspectRatio() {
      return this.$videoStyle.getAspectRatio(this.settings?.format);
    },
    maxWidth() {
      // A format taller than wide keeps the height of a landscape video of the same cell
      return this.aspectRatio < 1 ? 360 : null;
    },
    uploaded() {
      return this.settings?.source === 'upload';
    },
    playerUrl() {
      return this.uploaded ? null : this.$videoStyle.getPlayerUrl(this.settings?.url);
    },
    videoUrl() {
      return this.uploaded ? this.$videoStyle.getVideoUrl(this.name, this.settings?.video?.fileId) : this.settings?.url;
    },
    coverUrl() {
      const fileId = this.settings?.cover?.fileId;
      return fileId ? this.$videoStyle.getImageUrl(this.name, fileId) : null;
    },
    coverAltText() {
      return this.settings?.cover?.altText || '';
    },
    source() {
      return `${this.settings?.source}-${this.settings?.url}-${this.settings?.video?.fileId}`;
    },
  },
  watch: {
    source() {
      this.playing = false;
    },
  },
  methods: {
    play() {
      this.playing = true;
    },
    stop() {
      // A video that can't be read shows its cover again: its next play asks for it again
      this.playing = false;
    },
  },
};
</script>
