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
  <div
    v-if="hasLinks && (showHeader || canEdit || canHide)"
    :class="{
      'position-relative': showHeader,
      'pb-2': $root.isCard,
      'pb-4': !$root.isCard,
    }"
    class="d-flex align-center">
    <div v-if="header" class="flex-shrink-1 text-header text-start">
      <span class="text-truncate">{{ header }}</span>
    </div>
    <v-spacer />
    <div
      v-if="hasLinks && (seeMoreUrl || canEdit || canHide)"
      class="hover-swap-parent flex-grow-0 flex-shrink-0 text-end">
      <v-btn
        v-if="seeMoreUrl"
        :href="seeMoreUrl"
        :title="$t('links.label.seeMore')"
        :aria-label="$t('links.label.seeMore')"
        :target="seeMoreTarget"
        class="pa-0"
        color="primary"
        :rel="seeMoreTarget && 'nofollow noreferrer noopener' || null"
        small
        text>
        <span
          :class="canEdit && 'hover-swap-default'"
          class="text-none text-font-size">
          {{ $t('links.label.seeMore') }}
        </span>
        <v-icon
          v-if="canEdit"
          size="18"
          class="hover-swap-alt primary--text">
          fa-external-link-alt
        </v-icon>
      </v-btn>
      <v-btn
        v-if="canEdit"
        :title="$t('links.label.editSettings')"
        :aria-label="$t('links.label.editSettings')"
        class="hover-reveal"
        :class="{
          'position-absolute z-index-two t-0': !showHeader && !canHide,
          'r-0': !$vuetify.rtl,
          'l-0': $vuetify.rtl,
          'ma-1': !showHeader,
        }"
        small
        icon
        @click="$emit('edit')">
        <v-icon size="18">fa-cog</v-icon>
      </v-btn>
      <hide-application-button
        v-if="canHide"
        :name="$root.name"
        :label="hideLabel"
        :error-label="$t('links.label.hideError')"
        type="links"
        class="links-hide-button"
        @hidden="$emit('hidden')" />
    </div>
  </div>
  <div v-else-if="!hasLinks && canEdit" class="d-flex align-center justify-center">
    <v-btn
      class="primary"
      elevation="0"
      outlined
      border
      @click="$emit('add')">
      <v-icon size="18" class="me-2">fa-link</v-icon>
      {{ $t('links.label.addLinksButton') }}
    </v-btn>
  </div>
</template>
<script>
export default {
  props: {
    settings: {
      type: Object,
      default: null,
    },
    minWidth: {
      type: String,
      default: () => '33%',
    },
    canEdit: {
      type: Boolean,
      default: false,
    },
    hasLinks: {
      type: Boolean,
      default: false,
    },
  },
  computed: {
    showHeader() {
      return this.header?.length || this.seeMoreUrl?.length;
    },
    header() {
      return this.$t(this.settings?.header?.[this.$root.language] || this.settings?.header?.[this.$root.defaultLanguage]);
    },
    allowHide() {
      return !!this.settings?.allowHide;
    },
    canHide() {
      // A guest is never offered the hide button: its row stays out too
      return this.allowHide && !!eXo.env.portal.userName;
    },
    hideLabel() {
      return this.header?.length ? this.$t('links.label.hideList', {0: this.header}) : this.$t('links.label.hideListWithoutHeader');
    },
    seeMoreUrl() {
      return this.$utils.toLinkUrl(this.settings?.seeMore, {
        urls: true,
        email: true,
        phone: true,
        anchors: true,
      });
    },
    seeMoreTarget() {
      // An anchor is a section of this page
      return this.seeMoreUrl?.startsWith?.('#') ? null : '_blank';
    },
  },
};
</script>