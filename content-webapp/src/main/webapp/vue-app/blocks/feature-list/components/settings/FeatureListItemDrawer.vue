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
  <div>
    <exo-drawer
      ref="drawer"
      v-model="drawer"
      :right="!$vuetify.rtl"
      class="block-feature-list-item-drawer"
      allow-expand
      go-back-button
      eager
      @closed="item = null">
      <template slot="title">
        {{ $t(original ? 'contentBlock.featureList.item.editTitle' : 'contentBlock.featureList.item.addTitle') }}
      </template>
      <template v-if="item" #content>
        <v-form
          v-model="valid"
          class="pa-4"
          @submit.prevent="apply">
          <!-- The stack shows the title and the chips only: what it doesn't show isn't asked -->
          <block-feature-list-icon-input
            v-if="!stack"
            :icon-name.sync="item.iconName"
            :icon-image.sync="item.iconImage"
            :preview="iconImagePreview"
            :too-large="iconImageTooLarge"
            @upload="openImageDrawer" />

          <div class="text-header mt-4 mb-2">{{ $t('contentBlock.featureList.item.title') }}</div>
          <translation-text-field
            id="blockFeatureListItemTitle"
            v-model="item.title"
            :maxlength="$featureListStyle.MAX_TITLE_LENGTH"
            drawer-title="contentBlock.featureList.item.title.translation"
            class="width-auto flex-grow-1 block-feature-list-item-title"
            no-expand-icon
            back-icon />
          <div v-if="!hasTitle" class="text-subtitle block-feature-list-item-title-required">
            {{ $t('contentBlock.featureList.item.title.required') }}
          </div>
          <div v-if="stack" class="text-subtitle mt-1 block-feature-list-item-title-help">
            {{ $t('contentBlock.featureList.item.title.help') }}
          </div>

          <template v-if="!stack">
            <div class="text-header mt-4 mb-2">{{ $t('contentBlock.featureList.item.description') }}</div>
            <translation-text-field
              id="blockFeatureListItemDescription"
              v-model="item.description"
              :maxlength="$featureListStyle.MAX_DESCRIPTION_LENGTH"
              drawer-title="contentBlock.featureList.item.description.translation"
              class="width-auto flex-grow-1 block-feature-list-item-description"
              no-expand-icon
              back-icon />

            <div class="text-header mt-4 mb-2">{{ $t('contentBlock.featureList.item.linkLabel') }}</div>
            <translation-text-field
              id="blockFeatureListItemLinkLabel"
              v-model="item.linkLabel"
              :maxlength="$featureListStyle.MAX_LINK_LABEL_LENGTH"
              drawer-title="contentBlock.featureList.item.linkLabel.translation"
              class="width-auto flex-grow-1 block-feature-list-item-link-label"
              no-expand-icon
              back-icon />
          </template>

          <block-link-input
            :url="item.url"
            :same-tab="item.sameTab"
            label-key="contentBlock.featureList.item.url"
            placeholder-key="contentBlock.featureList.item.url.placeholder"
            same-tab-key="contentBlock.featureList.item.sameTab"
            class-prefix="block-feature-list-item"
            same-tab-switch
            @update:url="item.url = $event"
            @update:same-tab="item.sameTab = $event" />

          <template v-if="stack">
            <block-feature-list-chips-input v-model="item.chips" />

            <div class="text-header mt-4 mb-2">{{ $t('contentBlock.featureList.item.background') }}</div>
            <block-button-background-input
              v-model="item.background"
              :default-color="$featureListStyle.DEFAULT_ROW_BACKGROUND" />
            <div role="status">
              <div
                v-if="lowContrast"
                class="error-color text-font-small-size text-start mt-2 block-feature-list-item-contrast-warning">
                {{ $t('contentBlock.warning.lowContrast') }}
              </div>
            </div>
          </template>
        </v-form>
      </template>
      <template #footer>
        <div class="d-flex">
          <v-btn
            class="btn ms-auto me-2 block-feature-list-item-cancel"
            @click="close">
            {{ $t('contentBlock.label.cancel') }}
          </v-btn>
          <v-btn
            :disabled="disabled"
            class="btn primary block-feature-list-item-apply"
            @click="apply">
            {{ $t('contentBlock.label.apply') }}
          </v-btn>
        </div>
      </template>
    </exo-drawer>
    <attachments-image-crop-drawer
      ref="imageDrawer"
      :max-image-width="$featureListStyle.ICON_IMAGE_MAX_WIDTH"
      can-upload
      back-icon
      embedded
      @update="updateIconImage" />
  </div>
</template>
<script>
export default {
  data: () => ({
    drawer: false,
    valid: true,
    item: null,
    original: null,
    name: null,
    display: null,
    // The images uploaded while the settings are open, by upload id: an item shows its own when it is opened again
    uploadedPreviews: {},
  }),
  computed: {
    stack() {
      return this.display === 'stack';
    },
    hasTitle() {
      return Object.values(this.item?.title || {}).some(value => value?.trim?.());
    },
    iconImagePreview() {
      const image = this.item?.iconImage;
      if (image?.uploadId) {
        return this.uploadedPreviews[image.uploadId] || null;
      }
      return image?.fileId ? this.$featureListStyle.getImageUrl(this.name, image.fileId) : null;
    },
    iconImageTooLarge() {
      return !!this.item?.iconImage?.uploadId
        && this.$featureListStyle.isOverUploadLimit(this.iconImagePreview, this.$root.imageUploadLimit);
    },
    lowContrast() {
      const background = this.item?.background;
      return !!background && this.$blockColors.hasLowContrast(
        this.$featureListStyle.getRowTextColor(background),
        this.$featureListStyle.getRowBackgroundColors(background));
    },
    disabled() {
      return !this.valid || !this.hasTitle || this.iconImageTooLarge;
    },
  },
  beforeDestroy() {
    // Each drawer moves itself under the page's applications root: it is removed with this component
    this.$refs.drawer?.$el?.remove();
    this.$refs.imageDrawer?.$el?.remove();
  },
  methods: {
    open(item, name, settings) {
      this.original = item || null;
      this.name = name;
      this.display = settings.display;
      this.item = this.$featureListStyle.toEditedItem(item);
      this.$refs.drawer.open();
    },
    openImageDrawer() {
      this.$refs.imageDrawer.open(null, true);
    },
    updateIconImage(data) {
      if (data?.uploadId) {
        this.$set(this.uploadedPreviews, data.uploadId, data.src || data.data || null);
        this.item.iconImage = {uploadId: data.uploadId};
        this.item.iconName = null;
      }
    },
    apply() {
      if (this.disabled) {
        return;
      }
      this.$emit('apply', this.item, this.original);
      this.close();
    },
    close() {
      this.$refs.drawer.close();
    },
  },
};
</script>
