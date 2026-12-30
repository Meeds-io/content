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
  <div :class="alignmentClass" class="block-button d-flex">
    <component
      :is="tag"
      ref="trigger"
      :href="url"
      :target="target"
      :rel="rel"
      :type="playsVideo ? 'button' : null"
      :aria-haspopup="playsVideo ? 'dialog' : null"
      :style="buttonStyle"
      class="block-button-link d-inline-flex align-center justify-center px-4 py-2 font-weight-bold text-decoration-none"
      @click="playsVideo && openVideo()">
      <v-icon
        v-if="iconPosition === 'before'"
        :size="iconSize"
        :color="textColor"
        class="block-button-icon me-2">
        {{ iconName }}
      </v-icon>
      <span class="block-button-label">{{ settings.label }}</span>
      <v-icon
        v-if="iconPosition === 'after'"
        :size="iconSize"
        :color="textColor"
        class="block-button-icon ms-2">
        {{ iconName }}
      </v-icon>
    </component>
    <v-dialog
      v-if="playsVideo"
      v-model="videoOpened"
      :fullscreen="$vuetify.breakpoint.smAndDown"
      content-class="block-button-video-dialog"
      max-width="960"
      overlay-opacity="0.8">
      <div
        :aria-label="settings.label"
        class="block-button-video-popup position-relative black d-flex flex-column justify-center fill-height"
        role="dialog"
        aria-modal="true">
        <div class="d-flex justify-end">
          <v-btn
            ref="close"
            :title="$t('contentBlock.button.video.close')"
            :aria-label="$t('contentBlock.button.video.close')"
            class="block-button-video-close"
            dark
            icon
            @click="videoOpened = false">
            <v-icon size="20">fa-times</v-icon>
          </v-btn>
        </div>
        <!-- The player leaves with the popup, which stops its video -->
        <block-video-view
          v-if="videoOpened"
          ref="player"
          :name="$root.name"
          :settings="settings.video"
          class="block-button-video-player" />
      </div>
    </v-dialog>
  </div>
</template>
<script>
export default {
  props: {
    settings: {
      type: Object,
      default: null,
    },
  },
  data: () => ({
    videoOpened: false,
  }),
  watch: {
    videoOpened() {
      if (!this.videoOpened) {
        // The popup opens from no activator of its own: the keyboard goes back to the Button that opened it, and the
        // keystroke that closed the popup, Enter held included, does not press the Button again
        this.$openingKeystrokeGuard?.stop?.(this.guardOpeningKeystroke);
        this.$openingKeystrokeGuard?.ignore?.(this.guardOpeningKeystroke);
        this.$nextTick(() => this.$refs.trigger?.focus?.());
      }
    },
  },
  computed: {
    playsVideo() {
      return this.settings?.action === 'video';
    },
    tag() {
      if (this.playsVideo) {
        return 'button';
      }
      return this.url ? 'a' : 'span';
    },
    url() {
      return this.playsVideo ? null : (this.settings?.url || null);
    },
    target() {
      return this.url && !this.settings?.sameTab && !this.url.startsWith('#') ? '_blank' : null;
    },
    rel() {
      return this.target ? 'noopener noreferrer' : null;
    },
    buttonStyle() {
      return this.$buttonStyle.getButtonStyle(this.settings);
    },
    textColor() {
      return this.$buttonStyle.getTextColor(this.settings);
    },
    iconPosition() {
      return this.settings?.icon?.position || 'none';
    },
    iconName() {
      return this.settings?.icon?.name || this.$buttonStyle.DEFAULT_ICON;
    },
    iconSize() {
      return this.settings?.icon?.size || this.$buttonStyle.DEFAULT_ICON_SIZE;
    },
    alignmentClass() {
      if (this.settings?.alignment === 'center') {
        return 'justify-center';
      } else if (this.settings?.alignment === 'right') {
        return 'justify-end';
      } else {
        return 'justify-start';
      }
    },
  },
  beforeDestroy() {
    this.$openingKeystrokeGuard?.stop?.(this.guardOpeningKeystroke);
  },
  methods: {
    guardOpeningKeystroke(event) {
      this.$openingKeystrokeGuard.handle(event, this.guardOpeningKeystroke);
    },
    openVideo() {
      if (!this.$videoStyle.hasVideo(this.settings.video)) {
        // No video to play, as in a copy that could not take its uploaded video: the press asks for one
        this.$emit('set-up');
        return;
      }
      // The keystroke that pressed the Button, Enter held included, does not press the button the popup gives the
      // keyboard to
      this.$openingKeystrokeGuard?.ignore?.(this.guardOpeningKeystroke);
      this.videoOpened = true;
      // Played within the press that opened the popup, which lets a browser start a video with sound. A player that
      // tells its video is blocked (the cookie consent of EXO-95194) is left for its visitor to load
      this.$nextTick(() => {
        if (this.$refs.player && !this.$refs.player.blocked) {
          this.$refs.player.play();
        }
        // The video of a platform plays in that platform's frame, which keeps the keys, Esc included, from the popup:
        // the popup keeps the keyboard when it opens, until its visitor goes into the frame. A video file plays in
        // the page's own player, whose controls take the keys
        this.$nextTick(() => {
          if (this.$refs.player?.playerUrl || this.$refs.player?.blocked) {
            this.$refs.close?.$el?.focus?.();
          }
        });
      });
    },
  },
};
</script>
