<!--

    This file is part of the Meeds project (https://meeds.io/).

  Copyright (C) 2020 - 2024 Meeds Association contact@meeds.io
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
  <v-sheet 
    v-if="showSettingsContainer"
    min-height="30"
    class="hover-swap-parent background-transparent d-flex flex-row align-center text-start px-2">
    <div class="d-flex latestNewsTitleContainer flex-column flex-grow-1 min-width-0 my-1">
      <span
        v-if="showHeader"
        :title="headerTitle"
        class="text-header">
        <span class="text-truncate">{{ headerTitle }}</span>
      </span>
    </div>
    <div v-if="seeAllDisplayed" class="d-flex flex-column my-auto">
      <!-- hover-swap-alt sits on a wrapper: on a v-btn, Vuetify's .v-btn position
           overrides the helper's absolute one and keeps the hidden button in the flow -->
      <div
        v-if="$root.canManageNewsList"
        class="hover-swap-alt">
        <v-btn
          :aria-label="$t('news.published.seeAll')"
          class="primary--text my-auto"
          icon
          small
          @click="seeAllNews">
          <v-icon
            size="18"
            icon>
            fas fa-external-link-alt
          </v-icon>
        </v-btn>
      </div>
      <v-btn
        :tabindex="$root.canManageNewsList ? '-1' : null"
        :aria-hidden="$root.canManageNewsList ? 'true' : null"
        :class="$root.canManageNewsList && 'hover-swap-default'"
        color="primary"
        class="pa-0 text-font-size"
        small
        text
        link
        @click="seeAllNews">
        <span class="primary--text text-none">
          {{ $t('news.published.seeAll') }}
        </span>
      </v-btn>
    </div>
    <!-- beside a See all, the settings button is swapped in with the icon and leaves the flow
         at rest, so no hidden button takes room after the link; alone, hover-reveal keeps its place -->
    <div
      :class="seeAllDisplayed && 'hover-swap-alt'"
      class="d-flex flex-column my-auto">
      <v-btn
        v-if="$root.canManageNewsList && showSettingsIcon"
        :class="classButtonOpenSettings"
        class="hover-reveal icon-default-color white-background"
        :title="$t('news.list.openSettings.title')"
        :aria-label="$t('news.latest.openSettings')"
        :width="settingButtonSize"
        :height="settingButtonSize"
        :min-width="settingButtonSize"
        :small="!settingButtonSize"
        icon
        @click="openDrawer">
        <v-icon
          size="18"
          icon>
          fas fa-cog
        </v-icon>
      </v-btn>
    </div>
    <news-hide-button class="my-auto" />
  </v-sheet>
</template>
<script>
export default {
  props: {
    settingButtonSize: {
      type: Number,
      default: null
    },
    hideOpenSettingButton: {
      type: Boolean,
      required: false,
      default: false
    },
    hideSeeAllButton: {
      type: Boolean,
      required: false,
      default: false
    },
    classButtonOpenSettings: {
      type: String,
      default: 'button-open-settings'
    }
  },
  data: () => ({
    seeAllUrl: '',
    showHeader: false,
    showSeeAll: false,
    language: eXo?.env?.portal?.language,
  }),
  computed: {
    headerTitle() {
      return this.$root.headerTitle || '';
    },
    showSettingsContainer(){
      return this.showHeader || this.showSeeAll || this.$root.canManageNewsList || this.$root.allowHide;
    },
    showSettingsIcon() {
      return !this.hideOpenSettingButton;
    },
    seeAllDisplayed() {
      return this.showSeeAll && !this.hideSeeAllButton;
    },
  },
  created() {
    this.$root.$on('saved-news-settings', () => {
      this.seeAllUrl = this.$root.seeAllUrl;
      this.showSeeAll = this.$root.showSeeAll;
      this.showHeader = this.$root.showHeader;
    });
    this.seeAllUrl = this.$root.seeAllUrl;
    this.showSeeAll = this.$root.showSeeAll;
    this.showHeader = this.$root.showHeader;
  },
  methods: {
    openDrawer() {
      this.$root.$emit('news-settings-drawer-open');
    },
    seeAllNews() {
      const target = this.seeAllUrl.startsWith(`${eXo.env.portal.context}/`) ? '_self' : '_blank';
      window.open(this.seeAllUrl, target);
    }
  },
};
</script>
