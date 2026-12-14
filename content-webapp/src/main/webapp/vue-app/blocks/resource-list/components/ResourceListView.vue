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
  <div class="block-resource-list d-flex flex-column align-center">
    <div
      v-if="showSearch"
      :style="searchStyle"
      class="block-resource-list-search d-flex align-center px-4 mb-6"
      role="search">
      <input
        v-model="search"
        :placeholder="$t('contentBlock.resourceList.search')"
        :aria-label="$t('contentBlock.resourceList.search')"
        class="block-resource-list-search-input flex-grow-1 text-body ma-0 pa-0"
        style="border: 0; outline: 0; background: transparent; box-shadow: none; min-width: 0; height: 38px;"
        type="search"
        @input="page = 1"
        @focus="searchFocused = true"
        @blur="searchFocused = false">
      <v-icon size="18" class="icon-default-color ms-2">fa-search</v-icon>
    </div>
    <block-resource-list-filters
      v-if="showFilters"
      :categories="categories"
      :value="pickedCategoryId"
      :filter-style="settings.filterStyle"
      class="mb-6"
      @input="pickCategory" />
    <div
      v-if="shownResources.length"
      :style="gridStyle"
      class="block-resource-list-cards full-width">
      <block-resource-list-card
        v-for="resource in shownResources"
        :key="resource.id"
        :resource="resource"
        :settings="settings"
        :name="name" />
    </div>
    <div
      v-else
      class="block-resource-list-no-result text-body text-subtitle-color py-6">
      {{ $t('contentBlock.resourceList.noResult') }}
    </div>
    <!-- Announces the result of a search or of a filter, which changes the list without moving the focus -->
    <div
      class="block-resource-list-status d-sr-only"
      role="status"
      aria-live="polite">
      {{ $t('contentBlock.resourceList.resultCount', {0: matchingResources.length}) }}
    </div>
    <block-resource-list-pagination
      v-if="pagesCount > 1"
      :page="currentPage"
      :pages-count="pagesCount"
      :load-more="loadMore"
      :load-more-label="settings.loadMoreLabel"
      class="mt-6"
      @input="showPage" />
  </div>
</template>
<script>
export default {
  props: {
    settings: {
      type: Object,
      default: null,
    },
    resources: {
      type: Array,
      default: () => [],
    },
    name: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    search: '',
    searchFocused: false,
    categoryId: '',
    page: 1,
  }),
  computed: {
    showSearch() {
      return this.$resourceListStyle.isShown(this.settings, 'showSearch');
    },
    categories() {
      return this.$resourceListStyle.getUsedCategories(this.settings);
    },
    showFilters() {
      // 'All' alone filters nothing
      return this.$resourceListStyle.isShown(this.settings, 'showFilters') && !!this.categories.length;
    },
    pickedCategoryId() {
      // A filter that is not shown, or whose category is not one anymore, filters nothing
      return this.showFilters && this.categories.some(category => category.id === this.categoryId) ? this.categoryId : '';
    },
    matchingResources() {
      return this.$resourceListStyle.filterResources(this.resources, this.pickedCategoryId, this.showSearch ? this.search : '');
    },
    perPage() {
      return this.$resourceListStyle.getResourcesPerPage(this.settings);
    },
    pagesCount() {
      return Math.ceil(this.matchingResources.length / this.perPage);
    },
    currentPage() {
      return Math.min(Math.max(this.page, 1), Math.max(this.pagesCount, 1));
    },
    loadMore() {
      return this.settings?.pagination === 'loadMore';
    },
    shownResources() {
      // 'Load more' adds a page under the ones shown, 'Pages' shows one page at a time
      const start = this.loadMore ? 0 : (this.currentPage - 1) * this.perPage;
      return this.matchingResources.slice(start, this.currentPage * this.perPage);
    },
    gridStyle() {
      return this.$resourceListStyle.getGridStyle(this.settings, this.$vuetify.breakpoint.smAndDown);
    },
    searchStyle() {
      return {
        'width': '100%',
        // A narrow screen shows the search at its full width
        'max-width': this.$vuetify.breakpoint.smAndDown ? '100%' : '520px',
        'height': '40px',
        'box-sizing': 'border-box',
        // The field has no outline of its own: its frame shows the focus
        'border': `1px solid ${this.searchFocused ? this.$resourceListStyle.PRIMARY_COLOR : this.$resourceListStyle.BORDER_COLOR}`,
        'box-shadow': this.searchFocused ? `0 0 0 1px ${this.$resourceListStyle.PRIMARY_COLOR}` : 'none',
        'border-radius': '20px',
        'background-color': this.$resourceListStyle.CARD_BACKGROUND,
      };
    },
  },
  methods: {
    pickCategory(categoryId) {
      this.categoryId = categoryId;
      this.page = 1;
    },
    showPage(page) {
      const firstAdded = (page - 1) * this.perPage;
      this.page = page;
      if (this.loadMore && page >= this.pagesCount) {
        // The 'Load more' button leaves once every resource shows: the focus it had goes to the first card it added
        this.$nextTick(() => {
          const card = this.$el.querySelectorAll('.block-resource-list-card')[firstAdded];
          if (card) {
            if (card.tagName !== 'A') {
              card.setAttribute('tabindex', '-1');
            }
            card.focus();
          }
        });
      }
    },
  },
};
</script>
