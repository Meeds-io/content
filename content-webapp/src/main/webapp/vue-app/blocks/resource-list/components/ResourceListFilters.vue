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
    :aria-label="$t('contentBlock.resourceList.filters')"
    :class="pills ? 'block-resource-list-pills' : 'block-resource-list-tabs'"
    :style="listStyle"
    class="block-resource-list-filters d-flex flex-nowrap"
    role="group">
    <button
      v-for="filter in filters"
      :key="filter.id"
      :aria-pressed="filter.id === value ? 'true' : 'false'"
      :style="filterStyles[filter.id === value ? 'picked' : 'other']"
      :class="filterClass(filter)"
      class="block-resource-list-filter flex-shrink-0 text-no-wrap"
      type="button"
      @click="$emit('input', filter.id)">
      {{ filter.name }}
    </button>
  </div>
</template>
<script>
export default {
  props: {
    categories: {
      type: Array,
      default: () => [],
    },
    // The id of the picked category, empty for 'All'
    value: {
      type: String,
      default: '',
    },
    filterStyle: {
      type: String,
      default: null,
    },
  },
  computed: {
    pills() {
      return this.filterStyle === 'pills';
    },
    filters() {
      return [
        {id: this.$resourceListStyle.ALL, name: this.$t('contentBlock.resourceList.all')},
        ...this.categories.map(category => ({id: category.id, name: category.name})),
      ];
    },
    listStyle() {
      return {
        'gap': this.pills ? '8px' : '28px',
        // The filters that do not fit slide horizontally
        'max-width': '100%',
        'overflow-x': 'auto',
        'scrollbar-width': 'none',
      };
    },
    filterStyles() {
      const primary = this.$resourceListStyle.PRIMARY_COLOR;
      const common = {
        'font-family': 'inherit',
        'font-style': this.$resourceListStyle.SUBTITLE_FONT_STYLE,
        'cursor': 'pointer',
      };
      if (this.pills) {
        const pill = {
          ...common,
          'padding': '7px 14px',
          'border-radius': '999px',
          'font-weight': 'bold',
        };
        return {
          picked: {
            ...pill,
            'background-color': primary,
            'border': `1px solid ${primary}`,
            // The more readable of a light and a dark text on the site's primary color
            'color': this.$blockColors.getReadableTextColor(this.$blockColors.getPrimaryColor()),
          },
          other: {
            ...pill,
            'background-color': this.$resourceListStyle.CARD_BACKGROUND,
            'border': `1px solid ${this.$resourceListStyle.BORDER_COLOR}`,
            'color': primary,
          },
        };
      }
      const tab = {
        ...common,
        'padding': '6px 0',
        'background': 'transparent',
        'border': 0,
      };
      return {
        picked: {...tab, 'border-bottom': `2px solid ${primary}`, 'color': primary, 'font-weight': 'bold'},
        other: {...tab, 'border-bottom': '2px solid transparent', },
      };
    },
  },
  methods: {
    // The typography follows the subtitle text style of the layout. Its helper class
    // forces a color too, so it is used whole only where its color is the one wanted.
    filterClass(filter) {
      if (filter.id === this.value) {
        return 'block-resource-list-filter-picked text-subtitle-font-size';
      }
      return this.pills ? 'text-subtitle-font-size' : 'text-subtitle';
    },
  },
};
</script>
