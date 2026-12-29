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
    :style="{'background-color': $announcementBarStyle.getBackgroundColor(settings), color: textColor}"
    class="block-announcement-bar d-flex align-center px-4 py-2">
    <!-- As wide as the close icon, for the announcement to stay centered on the bar -->
    <span
      v-if="settings.closable"
      class="d-none d-sm-block flex-shrink-0 me-2"
      style="width: 28px"></span>
    <div class="d-flex align-center justify-sm-center flex-grow-1">
      <span
        v-if="settings.badge"
        :style="$announcementBarStyle.getBadgeStyle(settings)"
        class="block-announcement-bar-badge flex-shrink-0 font-weight-bold px-2 me-2 me-sm-3">{{ settings.badge }}</span>
      <div class="d-flex flex-column flex-sm-row align-sm-center text-start">
        <span class="block-announcement-bar-message text-break font-weight-bold me-sm-3">{{ settings.message }}</span>
        <a
          v-if="hasLink"
          :href="settings.url"
          :target="target"
          :rel="target && 'noopener noreferrer'"
          :style="{color: linkColor}"
          class="block-announcement-bar-link flex-shrink-0 font-weight-bold text-decoration-none">
          {{ settings.linkLabel }}
          <v-icon
            :color="linkColor"
            size="16"
            class="ms-1">
            {{ $vuetify.rtl ? 'fas fa-arrow-left' : 'fas fa-arrow-right' }}
          </v-icon>
        </a>
      </div>
    </div>
    <v-btn
      v-if="settings.closable"
      :title="$t('contentBlock.announcementBar.close')"
      :aria-label="$t('contentBlock.announcementBar.close')"
      :color="textColor"
      class="block-announcement-bar-close flex-shrink-0 ms-2"
      small
      icon
      @click="$emit('close')">
      <v-icon :color="textColor" size="18">fas fa-times</v-icon>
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
  },
  computed: {
    hasLink() {
      return !!this.settings.linkLabel && !!this.settings.url;
    },
    target() {
      return this.settings.sameTab || this.settings.url.startsWith('#') ? null : '_blank';
    },
    textColor() {
      return this.$announcementBarStyle.getTextColor(this.settings);
    },
    linkColor() {
      return this.$announcementBarStyle.getLinkColor(this.settings);
    },
  },
};
</script>
