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
    style="background: linear-gradient(90deg, #1f2a3a, var(--allPagesPrimaryColor, #476a9c));"
    @pointerenter.native="pointed = true"
    @pointerleave.native="pointed = false">
    <iframe
      v-if="playing && playerUrl"
      ref="embed"
      :src="playerUrl"
      :title="$t('contentBlock.video.player')"
      class="block-video-embed d-block"
      style="width: 100%; height: 100%; border: 0;"
      allow="autoplay; encrypted-media; picture-in-picture; fullscreen"
      referrerpolicy="strict-origin-when-cross-origin"
      allowfullscreen></iframe>
    <video
      v-if="!playerUrl"
      v-show="playing"
      ref="video"
      :poster="playing ? coverUrl : null"
      :aria-label="$t('contentBlock.video.player')"
      class="block-video-player"
      style="display: block; width: 100%; height: 100%; object-fit: contain; background: #000;"
      preload="none"
      controls
      playsinline
      @play="running = true"
      @pause="running = false"
      @error="stop"></video>
    <div
      v-if="!playing"
      class="block-video-cover d-flex align-center justify-center position-relative"
      style="width: 100%; height: 100%;">
      <img
        v-if="coverUrl"
        :src="coverUrl"
        :alt="coverAltText"
        class="block-video-cover-image position-absolute"
        style="top: 0; left: 0; width: 100%; height: 100%; object-fit: cover;"
        loading="lazy">
      <div
        v-if="blocked"
        class="block-video-blocked z-index-one text-center white--text pa-4"
        style="background: rgba(0, 0, 0, .45); border-radius: 8px;">
        <div class="font-weight-bold mb-3">{{ $t('contentBlock.video.blocked') }}</div>
        <v-btn
          class="block-video-load white primary--text"
          elevation="0"
          @click="load">
          {{ $t('contentBlock.video.load') }}
        </v-btn>
      </div>
      <v-btn
        v-else
        :title="playLabel"
        :aria-label="playLabel"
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
    // Whether the video runs: the frame of another site does not tell when its video ends or is paused, it runs until
    // it leaves
    running: false,
    pointed: false,
    // Whether the visitor's cookie choice lets the page embed videos of other sites
    embedsAccepted: true,
  }),
  computed: {
    inUse() {
      // For the host to know. A browser pauses the video while its seek bar is held, and keeps the events of its
      // controls from the page: the pointer over the player tells its visitor is not done with it
      return this.playing && (this.running || this.pointed);
    },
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
      return this.uploaded || this.fromDocuments ? null : this.$videoStyle.getPlayerUrl(this.settings?.url);
    },
    fromDocuments() {
      return this.settings?.source === this.$videoStyle.DOCUMENTS_SOURCE;
    },
    fromOtherSite() {
      if (this.uploaded || this.fromDocuments || !this.hasVideo) {
        return false;
      }
      try {
        return new URL(this.settings.url, window.location.href).origin !== window.location.origin;
      } catch (e) {
        return true;
      }
    },
    blocked() {
      return this.fromOtherSite && !this.embedsAccepted;
    },
    videoUrl() {
      if (this.fromDocuments) {
        return this.$videoStyle.getDocumentUrl(this.settings);
      }
      return this.uploaded ? this.$videoStyle.getVideoUrl(this.name, this.settings?.video?.fileId) : this.settings?.url;
    },
    hasVideo() {
      return this.$videoStyle.hasVideo(this.settings);
    },
    playLabel() {
      // With no video yet, the button asks for one: it is named after what it does
      return this.$t(this.hasVideo ? 'contentBlock.video.play' : 'contentBlock.video.setUp');
    },
    coverUrl() {
      const fileId = this.settings?.cover?.fileId;
      return fileId ? this.$videoStyle.getImageUrl(this.name, fileId) : null;
    },
    coverAltText() {
      return this.settings?.cover?.altText || '';
    },
    source() {
      return `${this.settings?.source}-${this.settings?.url}-${this.settings?.video?.fileId}-${this.settings?.document?.url}`;
    },
  },
  watch: {
    source() {
      this.stop();
    },
    inUse() {
      this.$emit('update:in-use', this.inUse);
    },
  },
  mounted() {
    // The layout editors block nothing, nor does a site without consent rules
    if (window.eXo?.env?.portal?.siteConsent && !this.$el.closest('.layout-application[data-storage-id]')) {
      this.refreshConsent();
      if (window.eXo.consent) {
        document.addEventListener(window.eXo.consent.CHANGE_EVENT, this.refreshConsent);
      }
    }
  },
  beforeDestroy() {
    if (this.inUse) {
      this.$emit('update:in-use', false);
    }
    if (window.eXo?.consent) {
      document.removeEventListener(window.eXo.consent.CHANGE_EVENT, this.refreshConsent);
    }
  },
  methods: {
    refreshConsent() {
      // Without the script that holds the visitor's choice, nothing is accepted
      this.embedsAccepted = !!window.eXo.consent?.isItemAccepted(this.$videoStyle.CONSENT_ITEM);
    },
    load() {
      // Accepts the category of the embedded videos, for the whole site, then plays this one. Without the script that
      // holds the choice, this video alone is accepted
      if (window.eXo.consent) {
        window.eXo.consent.accept(window.eXo.consent.getItemCategory(this.$videoStyle.CONSENT_ITEM));
      } else {
        this.embedsAccepted = true;
      }
      this.play();
    },
    play() {
      if (!this.hasVideo) {
        // No video yet: the press asks for one
        this.$emit('set-up');
        return;
      }
      const video = this.$refs.video;
      if (video) {
        // The player is given its video and started by the press itself: a browser refuses a video with sound
        // that starts once the press is over
        video.src = this.videoUrl;
        video.play()?.catch?.(() => null);
      } else {
        this.running = true;
      }
      this.playing = true;
      // The play button leaves with the cover: the keyboard goes on from the player
      this.$nextTick(() => (this.$refs.video || this.$refs.embed)?.focus?.());
    },
    stop() {
      // A video that can't be read shows its cover again: its next play asks for it again
      const video = this.$refs.video;
      if (video?.hasAttribute('src')) {
        video.removeAttribute('src');
        video.load();
      }
      this.playing = false;
      this.running = false;
    },
  },
};
</script>
