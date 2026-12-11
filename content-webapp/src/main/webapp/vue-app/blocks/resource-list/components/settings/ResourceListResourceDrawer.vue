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
  <exo-drawer
    ref="drawer"
    v-model="drawer"
    :right="!$vuetify.rtl"
    class="block-resource-list-resource-drawer"
    allow-expand
    go-back-button
    eager
    @closed="resource = null">
    <template slot="title">
      {{ $t(isNew ? 'contentBlock.resourceList.resource.addTitle' : 'contentBlock.resourceList.resource.editTitle') }}
    </template>
    <template v-if="resource" #content>
      <v-form
        v-model="valid"
        class="pa-4"
        @submit.prevent="apply">
        <block-resource-list-image-input
          :key="resource.id"
          :image.sync="resource.image"
          :image-icon.sync="resource.imageIcon"
          :too-large.sync="imageTooLarge"
          :name="name" />
        <block-resource-list-category-input
          v-model="resource.category"
          :categories="categories"
          :new-category="newCategory" />

        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.resourceList.resource.title') }}</div>
        <translation-text-field
          id="blockResourceListResourceTitle"
          v-model="resource.title"
          :maxlength="$resourceListStyle.MAX_TITLE_LENGTH"
          drawer-title="contentBlock.resourceList.resource.title.translation"
          class="width-auto flex-grow-1 block-resource-list-resource-title"
          no-expand-icon
          back-icon />
        <div v-if="!hasTitle" class="text-subtitle block-resource-list-resource-title-required">
          {{ $t('contentBlock.resourceList.resource.title.required') }}
        </div>

        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.resourceList.resource.summary') }}</div>
        <translation-text-field
          id="blockResourceListResourceSummary"
          v-model="resource.summary"
          :maxlength="$resourceListStyle.MAX_SUMMARY_LENGTH"
          drawer-title="contentBlock.resourceList.resource.summary.translation"
          class="width-auto flex-grow-1 block-resource-list-resource-summary"
          no-expand-icon
          back-icon />

        <block-link-input
          :url="resource.url"
          :same-tab="resource.sameTab"
          label-key="contentBlock.resourceList.resource.link"
          placeholder-key="contentBlock.resourceList.resource.link.placeholder"
          same-tab-key="contentBlock.resourceList.resource.sameTab"
          class-prefix="block-resource-list-resource"
          same-tab-switch
          @update:url="resource.url = $event"
          @update:same-tab="resource.sameTab = $event" />
      </v-form>
    </template>
    <template #footer>
      <div class="d-flex">
        <v-btn
          class="btn ms-auto me-2 block-resource-list-resource-cancel"
          @click="close">
          {{ $t('contentBlock.label.cancel') }}
        </v-btn>
        <v-btn
          :disabled="disabled"
          class="btn primary block-resource-list-resource-apply"
          @click="apply">
          {{ $t('contentBlock.label.apply') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
export default {
  data: () => ({
    drawer: false,
    valid: true,
    resource: null,
    isNew: false,
    name: null,
    // The categories of the list, edited here: the settings keep them once the resource is applied
    categories: [],
    newCategory: null,
    imageTooLarge: false,
  }),
  computed: {
    hasTitle() {
      return Object.values(this.resource?.title || {}).some(value => value?.trim?.());
    },
    disabled() {
      // A resource with no title would be a link with no name
      return !this.valid || !this.hasTitle || this.imageTooLarge;
    },
  },
  beforeDestroy() {
    // The drawer moves itself under the page's applications root: it is removed with this component
    this.$refs.drawer?.$el?.remove();
  },
  methods: {
    open(resource, categories, name) {
      this.isNew = !resource;
      this.name = name;
      this.imageTooLarge = false;
      this.categories = (categories || []).map(this.$resourceListStyle.toEditedCategory);
      this.newCategory = this.$resourceListStyle.toEditedCategory();
      this.resource = this.$resourceListStyle.toEditedResource(resource);
      this.$refs.drawer.open();
    },
    apply() {
      if (this.disabled) {
        return;
      }
      // A new category joins the list once a resource has it
      const categories = this.resource.category === this.newCategory.id
        ? [...this.categories, this.newCategory]
        : this.categories;
      this.$emit('apply', this.resource, categories);
      this.close();
    },
    close() {
      this.$refs.drawer.close();
    },
  },
};
</script>
