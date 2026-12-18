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
  <li class="activity-list-item d-flex align-center py-1">
    <v-icon
      size="14"
      class="icon-default-color me-2"
      aria-hidden="true">
      fas fa-link
    </v-icon>
    <a
      :href="item.url"
      :title="item.title"
      class="activity-list-item-link text-truncate primary--text text-decoration-underline">
      {{ item.title }}
    </a>
    <span
      v-if="showNumbers && hasNumbers"
      class="activity-list-item-numbers d-flex align-center flex-shrink-0 text-subtitle ms-3">
      <span aria-hidden="true" class="d-flex align-center">
        <v-icon size="12" class="icon-default-color me-1">fas fa-thumbs-up</v-icon>
        <span class="me-3">{{ reactionsCount }}</span>
        <v-icon size="12" class="icon-default-color me-1">fas fa-comment</v-icon>
        <span>{{ commentsCount }}</span>
      </span>
      <span class="d-sr-only">{{ $t('activityList.numbers', {0: reactionsCount, 1: commentsCount}) }}</span>
    </span>
  </li>
</template>
<script>
export default {
  props: {
    item: {
      type: Object,
      default: null,
    },
    showNumbers: {
      type: Boolean,
      default: false,
    },
  },
  computed: {
    hasNumbers() {
      // The server leaves the numbers out when the window does not show them
      return this.item?.reactionsCount != null && this.item?.commentsCount != null;
    },
    reactionsCount() {
      return this.item?.reactionsCount || 0;
    },
    commentsCount() {
      return this.item?.commentsCount || 0;
    },
  },
};
</script>
