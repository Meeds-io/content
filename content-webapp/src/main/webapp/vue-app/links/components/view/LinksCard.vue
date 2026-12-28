<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2020 - 2023 Meeds Association contact@meeds.io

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
    v-bind="isCard && {
      hover: true,
      outlined: true,
      class: 'mx-2 mt-2 mb-5'
    } || {
      text: true,
      class: isIconOnly ? 'transparent' : 'mx-2 transparent',
    }"
    :is="isCard && 'v-card' || 'v-btn'"
    :href="url"
    :target="target"
    :min-width="itemWidth"
    :width="itemWidth"
    :max-width="itemWidth"
    :min-height="itemHeight"
    :height="displayDescription && 'auto' || itemHeight"
    :max-height="!displayDescription && itemHeight || null">
    <v-card
      :title="description || name"
      :min-width="itemWidth"
      :max-width="itemWidth"
      :min-height="itemHeight"
      :max-height="!displayDescription && itemHeight || null"
      class="d-flex flex-column full-height full-width transparent border-box-sizing align-center justify-start overflow-hidden text-none"
      flat>
      <links-icon
        v-if="showIcon"
        :icon-size="iconSize"
        :icon-url="iconUrl"
        :icon="icon"
        :class="(showName || displayDescription) && 'pb-0 col-6 align-end' || 'col-12 align-center'"
        class="justify-center" />
      <div
        v-if="showName && name"
        :class="!showIcon && !displayDescription && 'pb-3 my-auto'"
        class="pt-3 px-1 full-width text-truncate-2 text-body">
        {{ showName && name || '' }}
        <v-icon
          v-if="target === '_blank'"
          size="12"
          class="icon-default-color">
          fa-external-link-alt
        </v-icon>
      </div>
      <div
        v-if="displayDescription"
        :class="showName && name && 'pt-1' || 'pt-3'"
        class="pb-3 px-1 full-width text-wrap text-truncate-3 text-subtitle">
        {{ description }}
      </div>
    </v-card>
  </component>
</template>
<script>
export default {
  props: {
    link: {
      type: Object,
      default: null,
    },
    type: {
      type: String,
      default: null,
    },
    showName: {
      type: Boolean,
      default: false,
    },
    showDescription: {
      type: Boolean,
      default: false,
    },
    showIcon: {
      type: Boolean,
      default: false,
    },
    largeIcon: {
      type: Boolean,
      default: false,
    },
    iconSize: {
      type: Number,
      default: () => 0,
    },
  },
  computed: {
    name() {
      return this.$t(this.link?.name?.[this.$root.language] || this.link?.name?.[this.$root.defaultLanguage]);
    },
    description() {
      return this.$t(this.link?.description?.[this.$root.language] || this.link?.description?.[this.$root.defaultLanguage]);
    },
    url() {
      return this.$utils.toLinkUrl(this.link?.url, {
        urls: true,
        email: true,
        phone: true,
        anchors: true,
      });
    },
    target() {
      // An anchor is a section of this page
      return (this.link?.sameTab || this.url?.startsWith?.('#')) && '_self' || '_blank';
    },
    iconUrl() {
      if (this.link?.iconSrc) {
        return this.$utils.convertImageDataAsSrc(this.link.iconSrc);
      } else {
        return this.link?.iconUrl;
      }
    },
    icon() {
      return this.link?.icon;
    },
    itemSize() {
      return this.iconSize >= 20 ? this.iconSize * 5 : (this.iconSize < 20 && this.iconSize > 15 ? this.iconSize * 7 : this.iconSize * 8);
    },
    itemWidth() {
      if (this.isIconOnly) {
        return this.iconSize + 16;
      } else if (this.isColumn) {
        return this.showName && this.itemSize || Number.parseInt(this.itemSize / 2);
      } else {
        return 168;
      }
    },
    itemHeight() {
      return this.itemWidth;
    },
    // A row of icons, such as social networks: each link takes its icon's size,
    // with 8px around it, instead of the size a name or a description needs
    isIconOnly() {
      return this.isRow && this.showIcon && !this.showName && !this.showDescription;
    },
    isCard() {
      return this.type === 'CARD';
    },
    isColumn() {
      return this.type === 'COLUMN';
    },
    isRow() {
      return this.type === 'ROW';
    },
    displayDescription() {
      return this.isRow && this.showDescription && !!this.description;
    },
  },
};
</script>