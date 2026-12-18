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
  <div class="activity-list-selector">
    <v-autocomplete
      :id="`activityListSelector${$root.applicationId}`"
      v-model="selection"
      :items="results"
      :search-input.sync="searchTerm"
      :loading="searching"
      :placeholder="$t('activityList.settings.searchActivities')"
      :aria-label="$t('activityList.settings.searchActivities')"
      :no-data-text="searchTerm ? $t('activityList.settings.noActivityFound') : ''"
      item-text="title"
      item-value="key"
      class="pt-0"
      append-icon=""
      outlined
      dense
      :hide-no-data="!searchedTerm || searching || searchedTerm !== (searchTerm || '').trim()"
      hide-details
      return-object
      no-filter
      @change="add">
      <template #item="{ item }">
        <v-list-item-content class="activity-list-search-result">
          <v-list-item-title>{{ item.title }}</v-list-item-title>
        </v-list-item-content>
      </template>
    </v-autocomplete>
    <div class="d-flex flex-wrap mt-2">
      <v-chip
        v-for="item in value"
        :key="`${item.objectType}:${item.objectId}`"
        class="activity-list-selected-item me-2 mb-2"
        close
        small
        :close-label="$t('activityList.removeItem', {0: item.title})"
        @click:close="remove(item)">
        <span class="text-truncate">{{ item.title }}</span>
      </v-chip>
    </div>
  </div>
</template>
<script>
export default {
  props: {
    value: {
      type: Array,
      default: () => [],
    },
  },
  data: () => ({
    selection: null,
    searchTerm: null,
    results: [],
    searching: false,
    searchedTerm: null,
    searchTimeout: null,
  }),
  watch: {
    searchTerm(term) {
      window.clearTimeout(this.searchTimeout);
      if (!term || term.trim().length < 2) {
        this.results = [];
        return;
      }
      this.searchTimeout = window.setTimeout(() => this.search(term.trim()), 500);
    },
  },
  methods: {
    async search(term) {
      this.searching = true;
      try {
        const [activities, articles] = await Promise.all([
          this.$activityListService.searchContentLinks('activity', term).catch(() => []),
          this.$activityListService.searchContentLinks('news', term).catch(() => []),
        ]);
        this.results = [...(activities || []), ...(articles || [])]
          .filter(link => link?.objectId)
          .map(link => ({
            key: `${link.objectType}:${link.objectId}`,
            objectType: link.objectType,
            objectId: String(link.objectId),
            title: link.title || String(link.objectId),
          }))
          .filter(item => !this.value.some(selected => selected.objectType === item.objectType && selected.objectId === item.objectId));
      } finally {
        this.searchedTerm = term;
        this.searching = false;
      }
    },
    add(item) {
      if (item && this.value.length < 20) {
        this.$emit('input', [...this.value, {objectType: item.objectType, objectId: item.objectId, title: item.title}]);
      }
      this.$nextTick(() => {
        this.selection = null;
        this.searchTerm = null;
        this.results = [];
      });
    },
    remove(item) {
      this.$emit('input', this.value.filter(selected => selected.objectType !== item.objectType || selected.objectId !== item.objectId));
    },
  },
};
</script>
