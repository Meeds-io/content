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
    v-if="loadMore"
    class="block-resource-list-load-more-container d-flex justify-center">
    <button
      v-if="page < pagesCount"
      :style="loadMoreStyle"
      class="block-resource-list-load-more"
      type="button"
      @click="$emit('input', page + 1)">
      {{ loadMoreLabel || $t('contentBlock.resourceList.loadMore') }}
    </button>
  </div>
  <nav
    v-else
    :aria-label="$t('contentBlock.resourceList.pages')"
    class="block-resource-list-pages d-flex flex-wrap align-center justify-center">
    <span class="text-subtitle me-1" aria-hidden="true">{{ $t('contentBlock.resourceList.pages') }}</span>
    <button
      v-for="number in pagesCount"
      :key="number"
      :aria-label="$t('contentBlock.resourceList.page', {0: number})"
      :aria-current="number === page ? 'page' : null"
      :style="pageStyles[number === page ? 'current' : 'other']"
      :class="number === page ? 'block-resource-list-page-current' : 'text-subtitle-color'"
      class="block-resource-list-page text-body"
      type="button"
      @click="$emit('input', number)">
      {{ number }}
    </button>
  </nav>
</template>
<script>
export default {
  props: {
    // The shown page, or with 'Load more' the number of pages shown
    page: {
      type: Number,
      default: 1,
    },
    pagesCount: {
      type: Number,
      default: 1,
    },
    loadMore: {
      type: Boolean,
      default: false,
    },
    loadMoreLabel: {
      type: String,
      default: null,
    },
  },
  computed: {
    loadMoreStyle() {
      const primary = this.$resourceListStyle.PRIMARY_COLOR;
      return {
        'padding': '10px 20px',
        'border': `1px solid ${primary}`,
        'border-radius': '999px',
        'background-color': this.$resourceListStyle.CARD_BACKGROUND,
        'color': primary,
        'font-family': 'inherit',
        'font-size': '12px',
        'line-height': '12px',
        'font-weight': 'bold',
        'cursor': 'pointer',
      };
    },
    pageStyles() {
      const number = {
        'min-width': '24px',
        'padding': '4px 6px',
        'border': 0,
        'background': 'transparent',
        'font-family': 'inherit',
        'cursor': 'pointer',
      };
      return {
        current: {...number, 'color': 'inherit', 'font-weight': 'bold'},
        other: number,
      };
    },
  },
};
</script>
