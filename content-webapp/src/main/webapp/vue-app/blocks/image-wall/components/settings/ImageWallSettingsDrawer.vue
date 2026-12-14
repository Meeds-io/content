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
      :loading="loading || saving"
      :confirm-close="modified"
      :confirm-close-labels="confirmCloseLabels"
      class="block-image-wall-settings-drawer"
      allow-expand
      eager
      @closed="reset">
      <template slot="title">
        {{ $t('contentBlock.imageWall.drawer.title') }}
      </template>
      <template v-if="settings" #content>
        <v-form
          ref="form"
          v-model="valid"
          class="pa-4"
          @submit.prevent="save">
          <div class="text-header mb-2">{{ $t('contentBlock.imageWall.images') }}</div>
          <block-item-list
            :items="settings.images"
            :max="$imageWallStyle.MAX_IMAGES"
            add-label-key="contentBlock.imageWall.addImage"
            class="block-image-wall-list-input"
            @input="settings.images = $event"
            @edit="editImage"
            @add="addImage">
            <template #default="{item, index}">
              {{ imageLabel(item, index) }}
            </template>
          </block-item-list>

          <block-choice-input
            v-model="settings.display"
            :choices="$imageWallStyle.DISPLAYS"
            label-key="contentBlock.imageWall.display"
            class-prefix="block-image-wall"
            name="display" />

          <div
            v-if="settings.display === 'grid'"
            class="d-flex align-center mt-4 block-image-wall-images-per-row-input">
            <div class="text-header text-start flex-grow-1">{{ $t('contentBlock.imageWall.imagesPerRow') }}</div>
            <v-btn
              :disabled="settings.imagesPerRow <= $imageWallStyle.MIN_IMAGES_PER_ROW"
              :title="$t('contentBlock.imageWall.imagesPerRow.less')"
              :aria-label="$t('contentBlock.imageWall.imagesPerRow.less')"
              class="block-image-wall-images-per-row-less"
              icon
              @click="settings.imagesPerRow--">
              <v-icon size="18" class="icon-default-color">fa-minus</v-icon>
            </v-btn>
            <div
              class="text-body mx-1 block-image-wall-images-per-row"
              role="status"
              aria-live="polite">
              {{ settings.imagesPerRow }}
            </div>
            <v-btn
              :disabled="settings.imagesPerRow >= $imageWallStyle.MAX_IMAGES_PER_ROW"
              :title="$t('contentBlock.imageWall.imagesPerRow.more')"
              :aria-label="$t('contentBlock.imageWall.imagesPerRow.more')"
              class="block-image-wall-images-per-row-more"
              icon
              @click="settings.imagesPerRow++">
              <v-icon size="18" class="icon-default-color">fa-plus</v-icon>
            </v-btn>
          </div>

          <block-choice-input
            v-model="settings.boxSize"
            :choices="$imageWallStyle.BOX_SIZES"
            label-key="contentBlock.imageWall.boxSize"
            class-prefix="block-image-wall"
            name="boxSize" />

          <block-choice-input
            v-model="settings.imageFit"
            :choices="$imageWallStyle.IMAGE_FITS"
            label-key="contentBlock.imageWall.imageFit"
            class-prefix="block-image-wall"
            name="imageFit" />

          <div class="d-flex align-center mt-4">
            <div class="text-header text-start flex-grow-1">{{ $t('contentBlock.imageWall.greyscale') }}</div>
            <v-switch
              ref="greyscale"
              v-model="settings.greyscale"
              :aria-label="$t('contentBlock.imageWall.greyscale')"
              class="my-0 ms-auto block-image-wall-greyscale"
              hide-details />
          </div>
        </v-form>
      </template>
      <template #footer>
        <div class="d-flex">
          <v-btn
            class="btn ms-auto me-2 block-image-wall-cancel"
            @click="close">
            {{ $t('contentBlock.label.cancel') }}
          </v-btn>
          <v-btn
            :disabled="disabled"
            :loading="saving"
            class="btn primary block-image-wall-save"
            @click="save">
            {{ $t('contentBlock.label.apply') }}
          </v-btn>
        </div>
      </template>
    </exo-drawer>
    <block-image-wall-image-drawer
      ref="imageDrawer"
      @apply="applyImage" />
  </div>
</template>
<script>
export default {
  data: () => ({
    drawer: false,
    loading: false,
    saving: false,
    valid: false,
    settings: null,
    originalSettings: null,
    editedIndex: -1,
  }),
  computed: {
    modified() {
      return !!this.settings && JSON.stringify(this.settings) !== this.originalSettings;
    },
    disabled() {
      return !this.valid || !this.modified;
    },
    confirmCloseLabels() {
      return {
        title: this.$t('contentBlock.title.confirmClose'),
        message: this.$t('contentBlock.message.confirmClose'),
        ok: this.$t('confirm.yes'),
        cancel: this.$t('confirm.no'),
      };
    },
  },
  watch: {
    'settings.greyscale'() {
      this.syncSwitch('greyscale');
    },
  },
  beforeDestroy() {
    // Each drawer moves itself under the page's applications root: it is removed with this component
    this.$refs.drawer?.$el?.remove();
    this.$refs.imageDrawer?.$el?.remove();
  },
  methods: {
    open() {
      this.reset();
      this.loading = true;
      this.$refs.drawer.open();
      return this.$blockService.getBlockForEdit(this.$root.name)
        .then(block => {
          this.settings = this.$imageWallStyle.toEditedSettings(block?.settings);
          this.originalSettings = JSON.stringify(this.settings);
        })
        .catch(() => {
          this.$root.$emit('alert-message', this.$t('contentBlock.error.loading'), 'error');
          this.close();
        })
        .finally(() => this.loading = false);
    },
    imageLabel(image, index) {
      return this.$imageWallStyle.getEditedTitle(image.title, this.$root.language, this.$root.defaultLanguage)
        || image.image?.altText
        || this.$t('contentBlock.imageWall.image.untitled', {0: index + 1});
    },
    addImage() {
      this.$refs.imageDrawer.open(null, this.$root.name);
    },
    editImage(index) {
      this.editedIndex = index;
      this.$refs.imageDrawer.open(this.settings.images[index], this.$root.name);
    },
    applyImage(image, isNew) {
      const images = this.settings.images.slice();
      if (isNew) {
        images.push(image);
      } else {
        images.splice(this.editedIndex, 1, image);
      }
      this.settings.images = images;
    },
    save() {
      if (this.disabled) {
        return;
      }
      this.saving = true;
      return this.$blockService.saveBlock(this.$root.name, this.$imageWallStyle.toStoredSettings(this.settings))
        .then(() => {
          this.originalSettings = JSON.stringify(this.settings);
          this.$emit('saved');
          this.$root.$emit('alert-message', this.$t('contentBlock.label.savedSuccessfully'), 'success');
          this.$nextTick().then(() => this.close());
        })
        .catch(e => {
          const key = e?.message?.startsWith?.('contentBlock.error.') && this.$te(e.message) ? e.message : 'contentBlock.error.saving';
          this.$root.$emit('alert-message', this.$t(key), 'error');
        })
        .finally(() => this.saving = false);
    },
    syncSwitch(key) {
      // A screen reader announces the input's native checked, which the browser restores after the switch's click:
      // it is set once the click is over
      window.setTimeout(() => {
        const input = this.$refs[key]?.$el?.querySelector?.('input');
        if (input && this.settings) {
          input.checked = !!this.settings[key];
        }
      });
    },
    close() {
      this.$refs.drawer.close();
    },
    reset() {
      this.settings = null;
      this.originalSettings = null;
    },
  },
};
</script>
