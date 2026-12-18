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
  <div class="activity-list-source-suggester">
    <v-autocomplete
      :id="`activityListSourceSuggester${$root.applicationId}`"
      v-model="selection"
      :items="results"
      :search-input.sync="searchTerm"
      :loading="searching"
      :placeholder="placeholder"
      :aria-label="placeholder"
      item-text="label"
      item-value="key"
      class="pt-0"
      append-icon=""
      outlined
      dense
      hide-details
      hide-no-data
      return-object
      no-filter
      @change="add">
      <template #item="{ item }">
        <v-list-item-content class="activity-list-source-option">
          <v-list-item-title>{{ item.label }}</v-list-item-title>
        </v-list-item-content>
      </template>
    </v-autocomplete>
    <div class="d-flex flex-wrap mt-2">
      <v-chip
        v-for="source in value"
        :key="`${source.type}:${source.id}`"
        class="activity-list-source me-2 mb-2"
        close
        small
        :close-label="$t('activityList.removeItem', {0: source.label})"
        @click:close="remove(source)">
        <span class="text-truncate">{{ source.label }}</span>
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
    targets: {
      type: Array,
      default: () => [],
    },
    administrator: {
      type: Boolean,
      default: false,
    },
  },
  data: () => ({
    selection: null,
    searchTerm: null,
    results: [],
    searching: false,
    searchTimeout: null,
  }),
  computed: {
    placeholder() {
      return this.targets.length ? this.$t('activityList.settings.sourcePlaceholder.spacesAndTargets')
        : this.$t('activityList.settings.sourcePlaceholder.spaces');
    },
  },
  watch: {
    searchTerm(term) {
      window.clearTimeout(this.searchTimeout);
      this.searchTimeout = window.setTimeout(() => this.search((term || '').trim()), 300);
    },
  },
  methods: {
    async search(term) {
      this.searching = true;
      try {
        // A space administrator is offered the spaces they manage, a platform
        // administrator every space; the server checks it again on save
        const result = await this.$spaceService.getSpaces(term, 0, 10, this.administrator ? 'all' : 'manager').catch(() => null);
        const spaces = (result?.spaces || []).map(space => ({
          key: `space:${space.id}`,
          type: 'space',
          id: String(space.id),
          label: space.displayName,
        }));
        const lowerTerm = term.toLowerCase();
        const targets = this.targets
          .filter(target => !lowerTerm || target.label.toLowerCase().includes(lowerTerm))
          .map(target => ({key: `target:${target.name}`, type: 'target', id: target.name, label: target.label}));
        this.results = [...spaces, ...targets]
          .filter(item => !this.value.some(source => source.type === item.type && source.id === item.id));
      } finally {
        this.searching = false;
      }
    },
    add(item) {
      if (item) {
        this.$emit('input', [...this.value, {type: item.type, id: item.id, label: item.label}]);
      }
      this.$nextTick(() => {
        this.selection = null;
        this.searchTerm = null;
        this.results = [];
      });
    },
    remove(source) {
      this.$emit('input', this.value.filter(selected => selected.type !== source.type || selected.id !== source.id));
    },
  },
};
</script>
