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
  <div class="activity-list-left-out mt-2">
    <v-btn
      :aria-expanded="expanded ? 'true' : 'false'"
      class="activity-list-left-out-button px-0"
      small
      text
      @click="expanded = !expanded">
      <v-icon
        size="14"
        class="icon-default-color me-2"
        aria-hidden="true">
        fas fa-eye-slash
      </v-icon>
      <span class="text-subtitle text-none">{{ $t('activityList.leftOut') }}</span>
      <v-icon
        size="12"
        class="icon-default-color ms-2"
        aria-hidden="true">
        {{ expanded ? 'fas fa-chevron-up' : 'fas fa-chevron-down' }}
      </v-icon>
    </v-btn>
    <ul v-if="expanded" class="activity-list-left-out-items ps-0 mb-0">
      <li
        v-for="(item, index) in titled"
        :key="index"
        class="activity-list-left-out-item py-1">
        <div :title="item.title" class="text-body text-truncate">{{ item.title }}</div>
        <div class="text-subtitle">{{ $t(`activityList.leftOut.${item.reason}`) }}</div>
      </li>
      <li v-if="hidden" class="activity-list-left-out-hidden text-subtitle py-1">
        {{ $t(`activityList.leftOut.hidden.${hidden.reason}`) }}
      </li>
    </ul>
  </div>
</template>
<script>
export default {
  props: {
    items: {
      type: Array,
      default: () => [],
    },
  },
  data: () => ({
    expanded: false,
  }),
  computed: {
    titled() {
      return this.items.filter(item => item.title);
    },
    hidden() {
      // The server answers one entry without a title for all those the manager can't open
      return this.items.find(item => !item.title);
    },
  },
};
</script>
