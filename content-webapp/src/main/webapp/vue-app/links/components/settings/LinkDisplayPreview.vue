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
  <v-card
    class="d-flex align-center justify-center tinted-surface-background-color"
    flat>
    <!-- Taller than its cards, so that Top, Middle and Bottom show where the list goes -->
    <v-card
      :min-height="minHeight"
      width="340"
      max-width="100%"
      class="d-flex flex-column flex-grow-0 align-center justify-center overflow-hidden pa-4 layout-drawer-application"
      flat>
      <links-header
        ref="header"
        :settings="settings"
        class="full-width"
        has-links />
      <links-list
        ref="list"
        :settings="settings"
        :links="linksToDisplay" />
    </v-card>
  </v-card>
</template>
<script>
// The free height kept around the cards, padding included, whatever the number of their lines
const ALIGNMENT_ROOM = 160;

export default {
  props: {
    settings: {
      type: Object,
      default: null,
    },
    links: {
      type: Array,
      default: null,
    },
  },
  data: () => ({
    contentHeight: 0,
  }),
  computed: {
    minHeight() {
      return this.isCards ? Math.max(300, this.contentHeight + ALIGNMENT_ROOM) : 72;
    },
    isCards() {
      return !this.settings?.type || this.settings.type === 'CARD';
    },
    isColumn() {
      return this.settings?.type === 'COLUMN';
    },
    linksToDisplay() {
      return this.links?.slice?.(0, 3) || [];
    },
  },
  mounted() {
    this.observer = new ResizeObserver(() => this.measure());
    this.observe();
  },
  // The header comes and goes with the settings: its new element is observed
  updated() {
    this.observe();
  },
  beforeDestroy() {
    this.observer?.disconnect();
  },
  methods: {
    observe() {
      this.observer.disconnect();
      [this.$refs.header?.$el, this.$refs.list?.$el]
        .filter(element => element instanceof Element)
        .forEach(element => this.observer.observe(element));
      this.measure();
    },
    measure() {
      this.contentHeight = (this.$refs.header?.$el?.offsetHeight || 0) + (this.$refs.list?.$el?.offsetHeight || 0);
    },
  },
};
</script>
