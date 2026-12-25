<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2026 Meeds Association contact@meeds.io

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
  <v-app
    v-if="displayed"
    class="activity-list-app transparent"
    flat>
    <v-hover v-slot="{ hover }">
      <div class="activity-list position-relative pa-4">
        <v-btn
          v-if="canEdit"
          :aria-label="$t('activityList.settings.button')"
          :title="$t('activityList.settings.button')"
          :style="hover || buttonFocused ? '' : 'opacity: 0;'"
          class="activity-list-settings-button position-absolute t-0 r-0 ma-2"
          icon
          small
          @focus="buttonFocused = true"
          @blur="buttonFocused = false"
          @click="openSettings">
          <v-icon size="18">fas fa-cog</v-icon>
        </v-btn>
        <div
          v-if="title"
          class="activity-list-title text-title mb-2 pe-8">
          {{ title }}
        </div>
        <ul
          v-if="items.length"
          class="activity-list-items ps-0 mb-0">
          <activity-list-item
            v-for="item in items"
            :key="item.activityId ? `activity:${item.activityId}` : `news:${item.objectId}`"
            :item="item"
            :show-numbers="showNumbers" />
        </ul>
        <div
          v-else-if="!loading"
          class="activity-list-empty text-subtitle py-2">
          {{ $t('activityList.empty') }}
        </div>
        <a
          v-if="seeAllUrl && hasMore"
          :href="seeAllUrl"
          class="activity-list-see-all d-inline-block primary--text mt-2">
          {{ $t('activityList.seeAll') }}
        </a>
        <activity-list-left-out
          v-if="inBuilder && leftOut.length"
          :items="leftOut" />
      </div>
    </v-hover>
    <activity-list-settings-drawer
      v-if="canEdit"
      ref="settingsDrawer" />
  </v-app>
</template>
<script>
export default {
  data: () => ({
    items: [],
    hasMore: false,
    leftOut: [],
    inBuilder: false,
    loading: true,
    buttonFocused: false,
  }),
  computed: {
    canEdit() {
      return this.$root.canEdit;
    },
    settings() {
      return this.$root.settings || {};
    },
    title() {
      return this.settings.headerTitle;
    },
    seeAllUrl() {
      return this.settings.seeAllUrl;
    },
    showNumbers() {
      return this.settings.showNumbers !== 'false';
    },
    displayed() {
      // A viewer who may not edit the page sees nothing when nothing is
      // listed for them
      return this.canEdit || this.items.length > 0;
    },
  },
  created() {
    this.retrieveItems();
  },
  mounted() {
    // The draft's Preview shows what the recipients get: only the page builder tells what is left out
    this.inBuilder = this.canEdit && !!this.$root.$el?.closest?.('#layoutEditor');
  },
  methods: {
    retrieveItems() {
      this.loading = true;
      return this.$activityListService.getItems(this.$root.applicationId, this.$root.pageRef, this.$root.language)
        .then(result => {
          this.items = result?.items || [];
          this.hasMore = !!result?.hasMore;
          this.leftOut = result?.leftOut || [];
        })
        .catch(() => {
          this.items = [];
          this.hasMore = false;
          this.leftOut = [];
        })
        .finally(() => this.loading = false);
    },
    openSettings() {
      this.$refs.settingsDrawer.open();
    },
  },
};
</script>
