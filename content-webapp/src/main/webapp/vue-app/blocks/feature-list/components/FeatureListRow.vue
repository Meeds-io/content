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
  <component
    :is="url ? 'a' : 'div'"
    :href="url"
    :target="target"
    :rel="rel"
    :style="rowStyle"
    class="block-feature-list-row d-flex align-center text-decoration-none text-start rounded-lg pa-3"
    @mouseenter="hover = true"
    @mouseleave="hover = false"
    @focus="focus = true"
    @blur="focus = false">
    <div
      v-if="iconImageUrl || iconName"
      :style="tileStyle"
      class="block-feature-list-icon-tile d-flex align-center justify-center flex-shrink-0 rounded-lg me-4">
      <img
        v-if="iconImageUrl"
        :src="iconImageUrl"
        class="block-feature-list-icon-image"
        style="max-width: 24px; max-height: 24px; object-fit: contain;"
        alt="">
      <v-icon
        v-else
        :style="{color: iconColor}"
        size="20"
        class="block-feature-list-icon">
        {{ iconName }}
      </v-icon>
    </div>
    <div
      :class="mobile ? 'flex-column' : 'align-center'"
      class="d-flex flex-grow-1 text-start"
      style="min-width: 0;">
      <div class="flex-grow-1" style="min-width: 0;">
        <div class="block-feature-list-title text-font-size font-weight-bold text-break">{{ item.title }}</div>
        <div
          v-if="item.description"
          class="block-feature-list-description text-font-small-size text-break">
          {{ item.description }}
        </div>
      </div>
      <div
        v-if="url && (item.linkLabel || active || mobile)"
        :class="mobile ? 'mt-1' : 'ms-4 flex-shrink-0'"
        class="block-feature-list-link d-flex align-center text-start">
        <span v-if="item.linkLabel" class="block-feature-list-link-label text-font-size font-weight-bold">{{ item.linkLabel }}</span>
        <v-icon
          v-if="active || mobile"
          size="16"
          class="block-feature-list-arrow text-color ms-2">
          {{ $vuetify.rtl ? 'fa-arrow-left' : 'fa-arrow-right' }}
        </v-icon>
      </div>
    </div>
  </component>
</template>
<script>
export default {
  props: {
    item: {
      type: Object,
      default: null,
    },
    name: {
      type: String,
      default: null,
    },
    iconBackground: {
      type: String,
      default: null,
    },
    hoverColor: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    hover: false,
    focus: false,
  }),
  computed: {
    mobile() {
      return this.$vuetify.breakpoint.smAndDown;
    },
    url() {
      return this.item.url || null;
    },
    target() {
      return this.url && !this.item.sameTab && !this.url.startsWith('#') ? '_blank' : null;
    },
    rel() {
      return this.target ? 'noopener noreferrer' : null;
    },
    // A row with no link has no hover effect
    active() {
      return !!this.url && (this.hover || this.focus);
    },
    iconImageUrl() {
      return this.item.icon === 'icon' && this.item.iconImage?.fileId
        ? this.$featureListStyle.getImageUrl(this.name, this.item.iconImage.fileId)
        : null;
    },
    iconName() {
      return this.item.icon === 'icon' && this.item.iconName || null;
    },
    rowStyle() {
      return {
        color: 'inherit',
        background: this.active ? this.hoverColor || this.$featureListStyle.DEFAULT_HOVER_COLOR : 'transparent',
      };
    },
    accentColor() {
      return this.$blockColors.getPrimaryColor();
    },
    tileStyle() {
      return {
        width: '40px',
        height: '40px',
        background: this.active
          ? this.accentColor
          : this.iconBackground || this.$featureListStyle.getDefaultIconBackground(),
      };
    },
    iconColor() {
      return this.active ? this.$blockColors.getReadableTextColor(this.accentColor) : this.accentColor;
    },
  },
};
</script>
