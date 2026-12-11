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
  <div class="block-resource-list-category-input">
    <div class="text-header mt-4 mb-2">{{ $t('contentBlock.resourceList.resource.category') }}</div>
    <v-select
      :value="value"
      :items="choices"
      :aria-label="$t('contentBlock.resourceList.resource.category')"
      class="pt-0 mt-0 block-resource-list-category-select"
      outlined
      dense
      hide-details
      @change="$emit('input', $event)" />
    <translation-text-field
      v-if="category"
      id="blockResourceListCategoryName"
      :key="category.id"
      v-model="category.name"
      :maxlength="$resourceListStyle.MAX_CATEGORY_LENGTH"
      :placeholder="$t('contentBlock.resourceList.resource.category.name')"
      drawer-title="contentBlock.resourceList.resource.category.translation"
      class="width-auto flex-grow-1 mt-2 block-resource-list-category-name"
      no-expand-icon
      back-icon />
    <div class="text-subtitle mt-2">{{ $t('contentBlock.resourceList.resource.category.help') }}</div>
  </div>
</template>
<script>
export default {
  props: {
    // The id of the resource's category: empty for none, the new category's own for a new one
    value: {
      type: String,
      default: '',
    },
    // The categories of the list, as the drawer edits them
    categories: {
      type: Array,
      default: () => [],
    },
    // The category a resource gets when its editor picks 'New category'
    newCategory: {
      type: Object,
      default: null,
    },
  },
  computed: {
    choices() {
      const choices = [
        {text: this.$t('contentBlock.resourceList.resource.category.none'), value: ''},
        ...this.categories.map(category => ({
          text: this.$resourceListStyle.getEditedText(category.name, this.$root.language, this.$root.defaultLanguage)
            || this.$t('contentBlock.resourceList.resource.category.untitled'),
          value: category.id,
        })),
      ];
      if (this.newCategory && this.categories.length < this.$resourceListStyle.MAX_CATEGORIES) {
        choices.push({text: this.$t('contentBlock.resourceList.resource.category.new'), value: this.newCategory.id});
      }
      return choices;
    },
    // The picked category, whose name is edited here: for every resource that has it
    category() {
      return this.value === this.newCategory?.id
        ? this.newCategory
        : this.categories.find(category => category.id === this.value);
    },
  },
};
</script>
