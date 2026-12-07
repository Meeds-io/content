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
  <card-carousel
    v-if="carousel"
    :parent-class="{'block-cards-grid-carousel flex-grow-1 flex-shrink-0': true}"
    class="block-cards-grid-carousel-container"
    dense>
    <div
      v-for="card in cards"
      :key="card.id"
      :style="{width: cardWidth, minWidth: cardWidth}"
      class="block-cards-grid-carousel-item d-flex pa-2">
      <block-cards-grid-card
        :card="card"
        :settings="settings"
        :name="name" />
    </div>
  </card-carousel>
  <div
    v-else
    :style="gridStyle"
    class="block-cards-grid">
    <block-cards-grid-card
      v-for="card in cards"
      :key="card.id"
      :card="card"
      :settings="settings"
      :name="name" />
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
    cards() {
      return this.settings?.cards || [];
    },
    cardsPerRow() {
      // Mobile: one card per row, one at a time in the carousel
      return this.$vuetify.breakpoint.smAndDown ? 1 : (this.settings?.cardsPerRow || 3);
    },
    carousel() {
      return this.settings?.display === 'carousel';
    },
    cardWidth() {
      return `${100 / this.cardsPerRow}%`;
    },
    gridStyle() {
      return {
        'display': 'grid',
        'grid-template-columns': `repeat(${this.cardsPerRow}, minmax(0, 1fr))`,
        'gap': '16px',
        // Cards in a row have one height, with or without an image
        'align-items': 'stretch',
      };
    },
  },
};
</script>
