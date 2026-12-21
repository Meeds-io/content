<!--
This file is part of the Meeds project (https://meeds.io/).

Copyright (C) 2026 Meeds Association contact@meeds.io

This program is free software; you can redistribute it and/or
modify it under the terms of the GNU Lesser General Public
License as published by the Free Software Foundation; either
version 3 of the License, or (at your option) any later version.
This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
Lesser General Public License for more details.

You should have received a copy of the GNU Lesser General Public License
along with this program; if not, write to the Free Software Foundation,
Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
-->
<template>
  <div>
    <exo-identity-suggester
      id="newsletterAudienceSuggester"
      v-model="selection"
      :labels="labels"
      :search-options="{filterType: type === 'GROUPS' && 'all' || 'editable'}"
      :include-groups="type === 'GROUPS'"
      :all-groups-for-admin="type === 'GROUPS'"
      :disabled="disabled"
      name="newsletterAudienceSuggester"
      include-spaces />
    <div class="d-flex flex-wrap mt-2">
      <v-chip
        v-for="entry in value"
        :key="`${entry.kind}:${entry.reference}`"
        class="newsletterAudienceChip me-2 mb-2"
        small>
        <span class="text-truncate">{{ entry.name || entry.reference }}</span>
        <!-- A button of its own: the chip's close button carries no name in this Vuetify -->
        <v-btn
          :aria-label="$t('newsletters.audience.remove', {0: entry.name || entry.reference})"
          :title="$t('newsletters.audience.remove', {0: entry.name || entry.reference})"
          :disabled="disabled"
          class="newsletterAudienceChipRemove ms-1 me-n1"
          x-small
          icon
          @click="remove(entry)">
          <v-icon size="12">fa-times</v-icon>
        </v-btn>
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
    type: {
      type: String,
      required: true,
    },
    disabled: {
      type: Boolean,
      default: false,
    },
  },
  data: () => ({
    selection: null,
  }),
  computed: {
    labels() {
      return {
        placeholder: this.$t(this.type === 'GROUPS' && 'newsletters.audience.searchGroups' || 'newsletters.audience.searchSpaces'),
        noDataLabel: this.$t('newsletters.audience.noData'),
      };
    },
  },
  watch: {
    selection(item) {
      if (!item) {
        return;
      }
      const entry = item.providerId === 'group' ?
        {kind: 'GROUP', reference: item.groupId, name: item.profile?.fullName} :
        {kind: 'SPACE', reference: String(item.spaceId), name: item.profile?.fullName, avatarUrl: item.profile?.avatarUrl};
      if (entry.reference && !this.value.some(row => row.kind === entry.kind && row.reference === entry.reference)) {
        this.$emit('input', [...this.value, entry]);
      }
      // The field stays a search field: picked entries show below it. The reset waits for the next
      // tick, once the suggester has finished handling the pick it emitted
      this.$nextTick(() => this.selection = null);
    },
  },
  methods: {
    remove(entry) {
      this.$emit('input', this.value.filter(row => row !== entry));
    },
  },
};
</script>
