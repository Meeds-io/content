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
    :is="resource.url ? 'a' : 'div'"
    :href="resource.url || null"
    :target="resource.url ? target : null"
    :rel="resource.url && target === '_blank' ? 'noopener noreferrer' : null"
    :style="cardStyle"
    :class="{'block-resource-list-card-link': !!resource.url}"
    class="block-resource-list-card d-flex flex-column overflow-hidden text-decoration-none">
    <div
      v-if="hasImage"
      :style="imageStyle"
      class="block-resource-list-card-image d-flex align-center justify-center flex-shrink-0">
      <img
        v-if="imageUrl"
        :src="imageUrl"
        :alt="resource.image.altText || ''"
        class="d-block"
        style="width: 100%; height: 100%; object-fit: contain;"
        loading="lazy">
      <v-icon
        v-else
        :style="{color: cardStyle.color}"
        size="48">
        {{ resource.imageIcon }}
      </v-icon>
    </div>
    <div class="block-resource-list-card-body d-flex flex-column flex-grow-1 text-start pa-5">
      <div
        v-if="categoryName"
        class="block-resource-list-card-category text-subtitle mb-2">
        [{{ categoryName }}]
      </div>
      <div class="block-resource-list-card-title text-body font-weight-bold text-break">
        {{ resource.title }}
      </div>
      <div
        v-if="summary"
        class="block-resource-list-card-summary text-body text-subtitle-color text-break mt-2">
        {{ summary }}
      </div>
    </div>
  </component>
</template>
<script>
export default {
  props: {
    resource: {
      type: Object,
      default: null,
    },
    settings: {
      type: Object,
      default: null,
    },
    name: {
      type: String,
      default: null,
    },
  },
  computed: {
    target() {
      return this.$resourceListStyle.getTarget(this.resource);
    },
    imageUrl() {
      return this.resource?.image?.fileId && this.$resourceListStyle.getImageUrl(this.name, this.resource.image.fileId);
    },
    // The resource's image: an uploaded image, else an icon of the library
    hasImage() {
      return this.$resourceListStyle.isShown(this.settings, 'showImage') && (!!this.imageUrl || !!this.resource?.imageIcon);
    },
    categoryName() {
      return this.$resourceListStyle.isShown(this.settings, 'showCategory')
        ? this.$resourceListStyle.getCategoryName(this.settings, this.resource?.category)
        : '';
    },
    summary() {
      return this.$resourceListStyle.isShown(this.settings, 'showSummary') ? this.resource?.summary : '';
    },
    cardStyle() {
      return {
        'border': `1px solid ${this.$resourceListStyle.BORDER_COLOR}`,
        'border-radius': '8px',
        'background-color': this.$resourceListStyle.CARD_BACKGROUND,
        // Its texts keep the platform's text color, a whole-card link included
        'color': this.$resourceListStyle.TEXT_COLOR,
      };
    },
    imageStyle() {
      return {
        'height': '120px',
        'border-bottom': `1px solid ${this.$resourceListStyle.BORDER_COLOR}`,
      };
    },
  },
};
</script>
