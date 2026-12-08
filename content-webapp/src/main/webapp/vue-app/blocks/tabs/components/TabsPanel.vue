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
      v-if="tab.content"
      v-sanitized-document="tab.content"
      class="block-tabs-text rich-editor-content flex-grow-1"
      style="flex-basis: 0; min-width: 0;"></div>
    <figure
      v-if="hasImage || hasCaption"
      class="block-tabs-media flex-grow-1 ma-0"
      style="flex-basis: 0; min-width: 0;">
      <img
        v-if="hasImage"
        :src="$tabsStyle.getImageUrl(name, tab.image.fileId)"
        :alt="tab.image.altText || ''"
        class="block-tabs-image d-block"
        style="width: 100%; height: auto;"
        loading="lazy">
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
        <span v-if="tab.caption" class="block-tabs-caption-text text-sub-title me-2">{{ tab.caption }}</span>
        <a
          v-if="hasLink"
          :href="tab.captionLinkUrl"
          :target="target"
          :rel="target === '_blank' ? 'noopener noreferrer' : null"
          class="block-tabs-caption-link ms-auto text-no-wrap">
          {{ tab.captionLinkLabel }}
          <v-icon size="12" class="ms-1">{{ $vuetify.rtl ? 'fa-arrow-left' : 'fa-arrow-right' }}</v-icon>
        </a>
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
    vertical: {
      type: Boolean,
      default: false,
    },
  },
  computed: {
    mediaLeft() {
      // With the tabs on the left, the media is on the right
      return !this.vertical && this.tab.mediaPosition === 'left';
    },
    hasImage() {
      return this.$tabsStyle.hasImage(this.tab);
    },
    hasLink() {
      return !!this.tab.captionLinkUrl && !!this.tab.captionLinkLabel?.trim?.();
    },
    hasCaption() {
      return !!this.tab.caption?.trim?.() || this.hasLink;
    },
    color() {
      return this.$tabsStyle.getActiveColor(this.tab);
    },
    target() {
      return this.$tabsStyle.getLinkTarget(this.tab);
    },
  },
};
</script>
