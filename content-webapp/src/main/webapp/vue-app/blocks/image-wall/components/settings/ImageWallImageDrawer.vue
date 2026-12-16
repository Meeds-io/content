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
      class="block-image-wall-image-drawer"
      allow-expand
      go-back-button
      eager
      @closed="image = null">
      <template slot="title">
        {{ $t(isNew ? 'contentBlock.imageWall.image.addTitle' : 'contentBlock.imageWall.image.editTitle') }}
      </template>
      <template v-if="image" #content>
        <v-form
          v-model="valid"
          class="pa-4"
          @submit.prevent="apply">
          <div class="text-header mb-2">{{ $t('contentBlock.imageWall.image.title') }}</div>
          <translation-text-field
            id="blockImageWallImageTitle"
            v-model="image.title"
            :maxlength="$imageWallStyle.MAX_TITLE_LENGTH"
            drawer-title="contentBlock.imageWall.image.title.translation"
            class="width-auto flex-grow-1 block-image-wall-image-title-field"
            no-expand-icon
            back-icon />

          <div class="text-header mt-4 mb-2">{{ $t('contentBlock.imageWall.image.titlePosition') }}</div>
          <v-radio-group
            ref="titleVertical"
            v-model="image.titleVertical"
            :aria-label="$t('contentBlock.imageWall.image.titlePosition.vertical')"
            class="my-0 block-image-wall-image-title-vertical-input"
            hide-details
            row>
            <v-radio
              v-for="choice in $imageWallStyle.TITLE_VERTICALS"
              :key="choice"
              :label="$t(`contentBlock.imageWall.image.titlePosition.${choice}`)"
              :value="choice"
              :class="`block-image-wall-image-title-vertical-${choice}`" />
          </v-radio-group>
          <v-radio-group
            ref="titleHorizontal"
            v-model="image.titleHorizontal"
            :aria-label="$t('contentBlock.imageWall.image.titlePosition.horizontal')"
            class="my-0 block-image-wall-image-title-horizontal-input"
            hide-details
            row>
            <v-radio
              v-for="choice in $imageWallStyle.TITLE_HORIZONTALS"
              :key="choice"
              :label="$t(`contentBlock.imageWall.image.titlePosition.${choice}`)"
              :value="choice"
              :class="`block-image-wall-image-title-horizontal-${choice}`" />
          </v-radio-group>
          <div
            :style="previewStyle"
            class="d-flex position-relative overflow-hidden light-grey-background-color mt-2 block-image-wall-image-title-preview"
            aria-hidden="true">
            <img
              v-if="imagePreview"
              :src="imagePreview"
              :style="previewImageStyle"
              class="position-absolute t-0 l-0"
              alt="">
            <span
              v-if="titlePreview"
              :style="previewTitleStyle"
              class="position-relative text-truncate">
              {{ titlePreview }}
            </span>
          </div>
          <div class="text-subtitle mt-2">{{ $t('contentBlock.imageWall.image.titlePosition.help') }}</div>

          <div class="mt-4">
            <styling-color-picker
              :value="image.titleColor"
              :placeholder="$imageWallStyle.DEFAULT_TITLE_COLOR"
              :label="$t('contentBlock.imageWall.image.titleColor')"
              class="block-image-wall-image-title-color"
              resettable
              @input="image.titleColor = $event || null" />
          </div>
          <div class="mt-4">
            <styling-color-picker
              :value="image.titleBackground"
              :placeholder="$imageWallStyle.DEFAULT_TITLE_BACKGROUND"
              :label="$t('contentBlock.imageWall.image.titleBackground')"
              class="block-image-wall-image-title-background"
              resettable
              @input="image.titleBackground = $event || null" />
          </div>
          <div class="text-subtitle mt-2">{{ $t('contentBlock.imageWall.image.titleBackground.help') }}</div>
          <!-- The region is always there: a screen reader announces what appears inside an existing one -->
          <div role="status">
            <div
              v-if="lowContrast"
              class="error-color text-font-small-size text-start mt-2 block-image-wall-image-contrast-warning">
              {{ $t('contentBlock.warning.lowContrast') }}
            </div>
          </div>

          <div class="text-header mt-4 mb-2">{{ $t('contentBlock.imageWall.image.image') }}</div>
          <div class="d-flex align-center block-image-wall-image-file-input">
            <div
              v-if="imagePreview"
              class="d-flex align-center justify-center overflow-hidden light-grey-background-color me-4 block-image-wall-image-file-preview"
              style="width: 96px; height: 60px; border-radius: 6px;">
              <img
                :src="imagePreview"
                :alt="image.image.altText || ''"
                style="width: 100%; height: 100%; object-fit: contain;">
            </div>
            <v-btn
              class="btn me-4 block-image-wall-image-upload"
              @click="uploadImage">
              {{ $t('contentBlock.imageWall.image.upload') }}
            </v-btn>
            <v-btn
              v-if="imagePreview"
              class="btn block-image-wall-image-edit"
              @click="editImage">
              {{ $t('contentBlock.imageWall.image.edit') }}
            </v-btn>
          </div>
          <div class="text-subtitle mt-2">{{ $t('contentBlock.imageWall.image.image.help') }}</div>
          <v-alert
            v-if="imageTooLarge"
            type="error"
            class="mt-2 mb-0 block-image-wall-image-file-error"
            dense
            outlined
            text>
            {{ $t('contentBlock.imageWall.image.tooLarge', {0: $root.imageUploadLimit}) }}
          </v-alert>
          <v-alert
            v-else-if="altTextTooLong"
            type="error"
            class="mt-2 mb-0 block-image-wall-image-alt-text-error"
            dense
            outlined
            text>
            {{ $t('contentBlock.imageWall.image.altTextTooLong', {0: $imageWallStyle.MAX_ALT_TEXT_LENGTH}) }}
          </v-alert>

          <block-link-input
            :url="image.url"
            :same-tab="image.sameTab"
            label-key="contentBlock.imageWall.image.link"
            placeholder-key="contentBlock.imageWall.image.link.placeholder"
            same-tab-key="contentBlock.imageWall.image.sameTab"
            class-prefix="block-image-wall-image"
            same-tab-switch
            @update:url="image.url = $event"
            @update:same-tab="image.sameTab = $event" />
        </v-form>
      </template>
      <template #footer>
        <div class="d-flex">
          <v-btn
            class="btn ms-auto me-2 block-image-wall-image-cancel"
            @click="close">
            {{ $t('contentBlock.label.cancel') }}
          </v-btn>
          <v-btn
            :disabled="disabled"
            class="btn primary block-image-wall-image-apply"
            @click="apply">
            {{ $t('contentBlock.label.apply') }}
          </v-btn>
        </div>
      </template>
    </exo-drawer>
    <attachments-image-crop-drawer
      ref="imageDrawer"
      :max-image-width="$imageWallStyle.IMAGE_MAX_WIDTH"
      can-upload
      back-icon
      embedded
      @update="updateImage" />
  </div>
</template>
<script>
export default {
  data: () => ({
    drawer: false,
    valid: true,
    image: null,
    isNew: false,
    name: null,
    // The previews of the images uploaded in this editor, by upload id: an upload is not stored until the wall is saved
    uploadPreviews: {},
  }),
  computed: {
    hasImage() {
      return !!(this.image?.image?.fileId || this.image?.image?.uploadId);
    },
    imagePreview() {
      if (this.image?.image?.uploadId) {
        return this.uploadPreview;
      }
      return this.image?.image?.fileId ? this.$imageWallStyle.getImageUrl(this.name, this.image.image.fileId) : null;
    },
    uploadPreview() {
      return this.uploadPreviews[this.image?.image?.uploadId] || null;
    },
    imageTooLarge() {
      return !!this.image?.image?.uploadId
        && this.$imageWallStyle.isOverUploadLimit(this.uploadPreview, this.$root.imageUploadLimit);
    },
    // The image drawer takes a longer text than a block keeps: the block keeps the trimmed text
    altTextTooLong() {
      return (this.image?.image?.altText?.trim?.()?.length || 0) > this.$imageWallStyle.MAX_ALT_TEXT_LENGTH;
    },
    disabled() {
      // An image of the wall has an image file
      return !this.valid || !this.hasImage || this.imageTooLarge || this.altTextTooLong;
    },
    titlePreview() {
      return this.image
        && this.$imageWallStyle.getEditedTitle(this.image.title, this.$root.language, this.$root.defaultLanguage);
    },
    colors() {
      return this.$imageWallStyle.getTitleColors(this.image);
    },
    lowContrast() {
      // A title shows in its color on its background
      return !!this.titlePreview && this.$imageWallStyle.hasLowTitleContrast(this.colors.color, this.colors.background);
    },
    previewStyle() {
      return {
        ...this.$imageWallStyle.getTitlePosition(this.image),
        'height': '120px',
        'box-sizing': 'border-box',
        'padding': '10px 12px',
        'border-radius': '8px',
      };
    },
    previewImageStyle() {
      return {
        'width': '100%',
        'height': '100%',
        'object-fit': 'contain',
      };
    },
    previewTitleStyle() {
      return {
        ...this.$imageWallStyle.TITLE_TYPOGRAPHY,
        'color': this.colors.color,
        'background-color': this.colors.background,
        'padding': '4px 8px',
        'border-radius': '6px',
        'line-height': 1,
        'max-width': '100%',
      };
    },
  },
  watch: {
    'image.titleVertical'() {
      this.syncRadios('titleVertical', this.$imageWallStyle.TITLE_VERTICALS);
    },
    'image.titleHorizontal'() {
      this.syncRadios('titleHorizontal', this.$imageWallStyle.TITLE_HORIZONTALS);
    },
  },
  beforeDestroy() {
    // Each drawer moves itself under the page's applications root: it is removed with this component
    this.$refs.drawer?.$el?.remove();
    this.$refs.imageDrawer?.$el?.remove();
  },
  methods: {
    open(image, name) {
      this.isNew = !image;
      this.name = name;
      this.image = this.$imageWallStyle.toEditedImage(image);
      this.$refs.drawer.open();
    },
    syncRadios(key, choices) {
      // A screen reader announces each input's native checked, which the browser restores after the radio's click:
      // it is set once the click is over
      window.setTimeout(() => {
        this.$refs[key]?.$el?.querySelectorAll?.('input[type="radio"]')
          ?.forEach?.((input, index) => input.checked = !!this.image && choices[index] === this.image[key]);
      });
    },
    uploadImage() {
      this.$refs.imageDrawer.open(null, true);
    },
    editImage() {
      this.$refs.imageDrawer.open({src: this.imagePreview, altText: this.image.image.altText}, true);
    },
    updateImage(data) {
      // The image drawer uploads the image again whenever it is applied, its alternative text changed alone included
      if (data?.uploadId) {
        this.image.image = {uploadId: data.uploadId, altText: data.altText || null};
        this.$set(this.uploadPreviews, data.uploadId, data.src || data.data || null);
      }
    },
    apply() {
      if (this.disabled) {
        return;
      }
      this.$emit('apply', this.image, this.isNew);
      this.close();
    },
    close() {
      this.$refs.drawer.close();
    },
  },
};
</script>
