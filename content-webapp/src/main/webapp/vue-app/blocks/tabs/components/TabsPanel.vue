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
  <div
    :class="mobile ? 'flex-column' : (mediaLeft ? 'flex-row-reverse' : 'flex-row')"
    class="block-tabs-panel-content d-flex"
    style="gap: 16px;">
    <div
      v-if="tab.content || hasLink"
      class="block-tabs-text-column flex-grow-1"
      style="flex-basis: 0; min-width: 0;">
      <div
        v-if="tab.content"
        v-sanitized-document="tab.content"
        class="block-tabs-text rich-editor-content"></div>
      <a
        v-if="hasLink"
        :href="tab.captionLinkUrl"
        :target="target"
        :rel="target === '_blank' ? 'noopener noreferrer' : null"
        :title="tab.captionLinkLabel"
        :class="tab.content && 'mt-4'"
        :style="linkStyle"
        class="btn block-tabs-link d-inline-block text-truncate align-top">
        {{ tab.captionLinkLabel }}
      </a>
    </div>
    <figure
      v-if="hasImage || hasVideo || hasCaption"
      class="block-tabs-media flex-grow-1 ma-0"
      style="flex-basis: 0; min-width: 0;">
      <img
        v-if="hasImage"
        :src="$tabsStyle.getImageUrl(name, tab.image.fileId)"
        :alt="tab.image.altText || ''"
        class="block-tabs-image d-block"
        style="width: 100%; height: auto;"
        loading="lazy">
      <block-video-view
        v-else-if="hasVideo"
        ref="video"
        :name="name"
        :settings="tab.video"
        class="block-tabs-video"
        @update:running="$emit('update:video-running', $event)" />
      <figcaption
        v-if="hasCaption"
        class="block-tabs-caption d-flex flex-wrap align-center py-3 px-4">
        <span
          :style="{backgroundColor: color}"
          class="block-tabs-caption-marker flex-shrink-0 rounded-circle me-2"
          style="width: 8px; height: 8px;"
          aria-hidden="true"></span>
        <span class="block-tabs-caption-name text-color font-weight-bold me-2">
          {{ tab.name }}
        </span>
        <span class="block-tabs-caption-text text-sub-title">{{ tab.caption }}</span>
      </figcaption>
    </figure>
  </div>
</template>
<script>
export default {
  props: {
    tab: {
      type: Object,
      default: null,
    },
    name: {
      type: String,
      default: null,
    },
    mobile: {
      type: Boolean,
      default: false,
    },
    // Whether the panel is the one shown
    selected: {
      type: Boolean,
      default: false,
    },
  },
  computed: {
    mediaLeft() {
      return this.tab.mediaPosition === 'left';
    },
    hasImage() {
      return this.$tabsStyle.hasImage(this.tab);
    },
    hasVideo() {
      return this.$tabsStyle.hasVideo(this.tab);
    },
    hasLink() {
      return !!this.tab.captionLinkUrl && !!this.tab.captionLinkLabel?.trim?.();
    },
    hasCaption() {
      return !!this.tab.caption?.trim?.();
    },
    color() {
      return this.$tabsStyle.getActiveColor(this.tab);
    },
    target() {
      return this.$tabsStyle.getLinkTarget(this.tab);
    },
    linkStyle() {
      // The skin's button is grey and its hover and focus color is important: the link takes the site's primary color
      const primary = `var(--allPagesPrimaryColor, ${this.$blockColors.FALLBACK_PRIMARY_COLOR})`;
      return {'border-color': primary, 'color': `${primary} !important`, 'max-width': '100%'};
    },
  },
  watch: {
    selected() {
      // The panel stays in the page once hidden: its video would go on being heard
      if (!this.selected) {
        this.$refs.video?.stop();
      }
    },
  },
};
</script>
