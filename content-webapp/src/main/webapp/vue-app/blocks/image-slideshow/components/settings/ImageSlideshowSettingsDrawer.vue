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
      class="block-image-slideshow-settings-drawer"
      allow-expand
      eager
      @closed="reset">
      <template slot="title">
        {{ $t('contentBlock.imageSlideshow.drawer.title') }}
      </template>
      <template v-if="settings" #content>
        <div class="pa-4">
          <div class="text-header mb-2">{{ $t('contentBlock.imageSlideshow.images') }}</div>
          <block-item-list
            :items="settings.images"
            :max="$imageSlideshowStyle.MAX_IMAGES"
            add-label-key="contentBlock.imageSlideshow.addImage"
            class="block-image-slideshow-list-input"
            @input="settings.images = $event"
            @edit="editImage"
            @add="addImage">
            <template #default="{item, index}">
              {{ imageLabel(item, index) }}
            </template>
          </block-item-list>
          <v-alert
            v-if="refusal"
            type="error"
            class="mt-2 mb-0 block-image-slideshow-image-error"
            dense
            outlined
            text>
            {{ $t(refusal.key, refusal.params) }}
          </v-alert>

          <block-choice-input
            v-if="hasDevice"
            v-model="settings.frameColor"
            :choices="$imageSlideshowStyle.FRAME_COLORS"
            label-key="contentBlock.imageSlideshow.frameColor"
            class-prefix="block-image-slideshow"
            name="frame-color" />

          <block-switch-input
            v-model="settings.autoplay"
            label-key="contentBlock.imageSlideshow.autoplay"
            class-prefix="block-image-slideshow"
            name="autoplay" />
          <div class="text-subtitle mt-1">{{ $t('contentBlock.imageSlideshow.autoplay.help') }}</div>

          <block-choice-input
            v-if="settings.autoplay"
            v-model="settings.interval"
            :choices="$imageSlideshowStyle.INTERVALS"
            label-key="contentBlock.imageSlideshow.interval"
            class-prefix="block-image-slideshow"
            name="interval" />

          <block-choice-input
            v-model="settings.transition"
            :choices="$imageSlideshowStyle.TRANSITIONS"
            label-key="contentBlock.imageSlideshow.transition"
            class-prefix="block-image-slideshow"
            name="transition" />

          <block-switch-input
            v-if="settings.autoplay"
            v-model="settings.pauseOnHover"
            label-key="contentBlock.imageSlideshow.pauseOnHover"
            class-prefix="block-image-slideshow"
            name="pause-on-hover" />

          <block-switch-input
            v-model="settings.showDots"
            label-key="contentBlock.imageSlideshow.showDots"
            class-prefix="block-image-slideshow"
            name="show-dots" />
        </div>
      </template>
      <template #footer>
        <div class="d-flex">
          <v-btn
            class="btn ms-auto me-2 block-image-slideshow-cancel"
            @click="close">
            {{ $t('contentBlock.label.cancel') }}
          </v-btn>
          <v-btn
            :disabled="disabled"
            :loading="saving"
            class="btn primary block-image-slideshow-save"
            @click="save">
            {{ $t('contentBlock.label.apply') }}
          </v-btn>
        </div>
      </template>
    </exo-drawer>
    <attachments-image-crop-drawer
      ref="imageDrawer"
      :max-image-width="$imageSlideshowStyle.IMAGE_MAX_WIDTH"
      can-upload
      use-format
      device-formats
      back-icon
      embedded
      @update="updateImage" />
  </div>
</template>
<script>
export default {
  data: () => ({
    drawer: false,
    loading: false,
    saving: false,
    settings: null,
    originalSettings: null,
    // The place of the image its editor shows: -1 for a new image
    editedIndex: -1,
    // The previews of the images uploaded in this editor, by upload id: an upload is not stored until the slideshow
    // is saved
    uploadPreviews: {},
  }),
  computed: {
    // The colour of the devices is asked once an image shows in one
    hasDevice() {
      return !!this.settings?.images?.some(image => this.$imageSlideshowStyle.isDeviceImage(image));
    },
    // The image drawer draws its devices in the colour of the slideshow's
    deviceFrame() {
      return {frameColor: this.settings?.frameColor};
    },
    modified() {
      return !!this.settings && JSON.stringify(this.settings) !== this.originalSettings;
    },
    // The first image the save would refuse, with the reason to show
    refusal() {
      const images = this.settings?.images || [];
      const tooLarge = images.findIndex(image => image.image?.uploadId && this.$imageSlideshowStyle.isOverUploadLimit(
        this.uploadPreviews[image.image.uploadId], this.$root.imageUploadLimit));
      if (tooLarge >= 0) {
        return {
          key: 'contentBlock.imageSlideshow.image.tooLarge',
          params: {0: tooLarge + 1, 1: this.$root.imageUploadLimit},
        };
      }
      // The image drawer takes a longer text than a block keeps
      const maxLength = this.$imageSlideshowStyle.MAX_ALT_TEXT_LENGTH;
      const altTextTooLong = images.findIndex(image => (image.image?.altText?.trim?.()?.length || 0) > maxLength);
      return altTextTooLong < 0 ? null : {
        key: 'contentBlock.imageSlideshow.image.altTextTooLong',
        params: {0: altTextTooLong + 1, 1: maxLength},
      };
    },
    disabled() {
      return !this.modified || !!this.refusal;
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
          this.settings = this.$imageSlideshowStyle.toEditedSettings(block?.settings);
          this.originalSettings = JSON.stringify(this.settings);
        })
        .catch(() => {
          this.$root.$emit('alert-message', this.$t('contentBlock.error.loading'), 'error');
          this.close();
        })
        .finally(() => this.loading = false);
    },
    imageLabel(image, index) {
      return image.image?.altText || this.$t('contentBlock.imageSlideshow.image.untitled', {0: index + 1});
    },
    imagePreview(image) {
      return image.image?.uploadId
        ? this.uploadPreviews[image.image.uploadId]
        : this.$imageSlideshowStyle.getImageUrl(this.$root.name, image.image?.fileId);
    },
    addImage() {
      this.editedIndex = -1;
      this.$refs.imageDrawer.open({frame: this.deviceFrame});
    },
    editImage(index) {
      const image = this.settings.images[index];
      this.editedIndex = index;
      this.$refs.imageDrawer.open({
        src: this.imagePreview(image),
        altText: image.image?.altText,
        format: image.format,
        orientation: image.orientation,
        frame: this.deviceFrame,
        linkUrl: image.url,
        linkTarget: image.sameTab ? '' : '_blank',
      });
    },
    updateImage(data) {
      // The image drawer uploads the image again whenever it is applied, its link or its alternative text changed
      // alone included
      if (!data?.uploadId || !this.settings) {
        return;
      }
      const images = this.settings.images.slice();
      const image = this.$imageSlideshowStyle.toImage(data, images[this.editedIndex]?.id, this.$utils?.toLinkUrl);
      this.$set(this.uploadPreviews, data.uploadId, data.src || data.data || null);
      if (this.editedIndex >= 0) {
        images.splice(this.editedIndex, 1, image);
      } else {
        images.push(image);
      }
      this.settings.images = images;
    },
    save() {
      if (this.disabled) {
        return;
      }
      this.saving = true;
      return this.$blockService.saveBlock(this.$root.name, this.$imageSlideshowStyle.toStoredSettings(this.settings))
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
    close() {
      this.$refs.drawer.close();
    },
    reset() {
      this.settings = null;
      this.originalSettings = null;
      this.uploadPreviews = {};
    },
  },
};
</script>
