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
    v-if="stack"
    :class="mobile ? '' : 'pe-2'"
    class="block-feature-list block-feature-list-stack">
    <block-feature-list-stack-row
      v-for="(item, index) in items"
      :key="item.id"
      :item="item"
      :class="index ? 'mt-3' : ''" />
  </div>
  <div v-else class="block-feature-list block-feature-list-rows">
    <template v-for="(item, index) in items">
      <v-divider
        v-if="index && dividers"
        :key="`divider-${item.id}`"
        class="block-feature-list-divider" />
      <block-feature-list-row
        :key="item.id"
        :item="item"
        :name="name"
        :icon-background="settings.iconBackground"
        :hover-color="settings.hoverColor" />
    </template>
  </div>
</template>
<script>
export default {
  props: {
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
    items() {
      return this.$featureListStyle.getVisibleItems(this.settings);
    },
    stack() {
      return this.settings?.display === 'stack';
    },
    dividers() {
      return this.settings?.dividers !== false;
    },
    mobile() {
      return this.$vuetify.breakpoint.smAndDown;
    },
  },
};
</script>
