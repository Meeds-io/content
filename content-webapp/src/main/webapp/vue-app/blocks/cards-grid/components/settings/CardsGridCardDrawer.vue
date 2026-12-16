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
      class="block-cards-grid-card-drawer"
      allow-expand
      go-back-button
      eager
      @closed="card = null">
      <template slot="title">
        {{ $t(isNew ? 'contentBlock.cardsGrid.card.addTitle' : 'contentBlock.cardsGrid.card.editTitle') }}
      </template>
      <template v-if="card" #content>
        <v-form
          v-model="valid"
          class="pa-4"
          @submit.prevent="apply">
          <div class="text-header mb-2">{{ $t('contentBlock.cardsGrid.card.image') }}</div>
          <div class="d-flex flex-wrap align-center block-cards-grid-card-image-input">
            <div
              v-if="imagePreview"
              class="block-cards-grid-card-image-preview me-2"
              style="width: 96px; height: 54px;">
              <img
                :src="imagePreview"
                :alt="card.image.altText || ''"
                style="width: 100%; height: 100%; object-fit: cover;">
            </div>
            <v-icon
              v-else-if="card.imageIcon"
              :size="32"
              class="me-4 icon-default-color block-cards-grid-card-image-icon-preview">
              {{ card.imageIcon }}
            </v-icon>
            <span v-else-if="card.image" class="me-2 text-truncate">{{ $t('contentBlock.cardsGrid.card.newImage') }}</span>
            <font-icon-input
              :value="card.imageIcon"
              class="my-auto me-2 block-cards-grid-card-image-choose"
              button-label="contentBlock.cardsGrid.card.chooseImage"
              no-label
              no-icon
              no-default
              @input="chooseImageIcon" />
            <v-btn
              class="btn block-cards-grid-card-image-upload"
              text
              @click="openImageDrawer(false)">
              {{ $t('contentBlock.cardsGrid.card.uploadImage') }}
            </v-btn>
            <v-btn
              v-if="card.image"
              :title="$t('contentBlock.cardsGrid.card.editImage')"
              :aria-label="$t('contentBlock.cardsGrid.card.editImage')"
              class="block-cards-grid-card-image-edit"
              icon
              large
              @click="openImageDrawer(true)">
              <v-icon size="16" class="icon-default-color">fa-edit</v-icon>
            </v-btn>
            <v-btn
              v-if="card.image || card.imageIcon"
              :title="$t('contentBlock.cardsGrid.card.deleteImage')"
              :aria-label="$t('contentBlock.cardsGrid.card.deleteImage')"
              class="block-cards-grid-card-image-delete"
              icon
              large
              @click="deleteImage">
              <v-icon size="16" class="error-color">fa-trash-alt</v-icon>
            </v-btn>
          </div>
          <v-alert
            v-if="imageTooLarge"
            type="error"
            class="mt-2 mb-0 block-cards-grid-card-image-error"
            dense
            outlined
            text>
            {{ $t('contentBlock.cardsGrid.card.imageTooLarge', {0: $root.imageUploadLimit}) }}
          </v-alert>
          <template v-if="card.image">
            <div class="text-header mt-4 mb-2">{{ $t('contentBlock.cardsGrid.card.altText') }}</div>
            <v-text-field
              v-model="card.image.altText"
              :rules="altTextRules"
              :counter="$cardsGridStyle.MAX_ALT_TEXT_LENGTH"
              :aria-label="$t('contentBlock.cardsGrid.card.altText')"
              class="pt-0 mt-0 block-cards-grid-card-alt-text"
              outlined
              dense />
          </template>

          <div class="text-header mt-4 mb-2">{{ $t('contentBlock.cardsGrid.card.badgeIcon') }}</div>
          <div class="d-flex flex-wrap align-center block-cards-grid-card-badge-input">
            <img
              v-if="badgePreview"
              :src="badgePreview"
              class="me-4 block-cards-grid-card-badge-image-preview"
              style="width: 24px; height: 24px; object-fit: contain;"
              alt="">
            <v-icon
              v-else-if="card.badgeIcon"
              :size="24"
              class="me-4 icon-default-color">
              {{ card.badgeIcon }}
            </v-icon>
            <span v-else-if="card.badgeImage" class="me-2 text-truncate">{{ $t('contentBlock.cardsGrid.card.newImage') }}</span>
            <font-icon-input
              :value="card.badgeIcon"
              class="my-auto me-2 block-cards-grid-card-badge-update"
              button-label="contentBlock.cardsGrid.card.badgeIcon.update"
              no-label
              no-icon
              no-default
              @input="chooseBadgeIcon" />
            <v-btn
              class="btn block-cards-grid-card-badge-upload"
              text
              @click="$refs.badgeDrawer.open(null, true)">
              {{ $t('contentBlock.cardsGrid.card.badgeIcon.upload') }}
            </v-btn>
            <v-btn
              v-if="card.badgeIcon || card.badgeImage"
              :title="$t('contentBlock.cardsGrid.card.badgeIcon.delete')"
              :aria-label="$t('contentBlock.cardsGrid.card.badgeIcon.delete')"
              class="block-cards-grid-card-badge-delete"
              icon
              large
              @click="deleteBadge">
              <v-icon size="16" class="error-color">fa-trash-alt</v-icon>
            </v-btn>
          </div>
          <v-alert
            v-if="badgeTooLarge"
            type="error"
            class="mt-2 mb-0 block-cards-grid-card-badge-error"
            dense
            outlined
            text>
            {{ $t('contentBlock.cardsGrid.card.badgeIcon.tooLarge', {0: $root.imageUploadLimit}) }}
          </v-alert>

          <styling-color-picker
            :value="card.accentColor"
            :placeholder="defaultAccentColor"
            :label="$t('contentBlock.cardsGrid.card.accentColor')"
            class="mt-4 block-cards-grid-card-accent-color"
            resettable
            @input="card.accentColor = $event || null" />
          <div class="caption text-sub-title">{{ $t('contentBlock.cardsGrid.card.accentColor.help') }}</div>
          <!-- The region is always there: a screen reader announces what appears inside an existing one -->
          <div role="status">
            <div
              v-if="lowContrast"
              class="error-color text-font-small-size text-start mt-2 block-cards-grid-card-contrast-warning">
              {{ $t('contentBlock.warning.lowContrast') }}
            </div>
          </div>

          <div class="text-header mt-4 mb-2">{{ $t('contentBlock.cardsGrid.card.topic') }}</div>
          <translation-text-field
            id="blockCardsGridCardTopic"
            v-model="card.topic"
            :maxlength="100"
            drawer-title="contentBlock.cardsGrid.card.topic.translation"
            class="width-auto flex-grow-1 block-cards-grid-card-topic-field"
            no-expand-icon
            back-icon />
          <div class="text-header mt-4 mb-2">{{ $t('contentBlock.cardsGrid.card.name') }}</div>
          <translation-text-field
            id="blockCardsGridCardName"
            v-model="card.name"
            :maxlength="150"
            drawer-title="contentBlock.cardsGrid.card.name.translation"
            class="width-auto flex-grow-1 block-cards-grid-card-name-field"
            no-expand-icon
            back-icon />
          <div class="text-header mt-4 mb-2">{{ $t('contentBlock.cardsGrid.card.subtitle') }}</div>
          <translation-text-field
            id="blockCardsGridCardSubtitle"
            v-model="card.subtitle"
            :maxlength="300"
            drawer-title="contentBlock.cardsGrid.card.subtitle.translation"
            class="width-auto flex-grow-1 block-cards-grid-card-subtitle-field"
            no-expand-icon
            back-icon />

          <block-link-input
            :url="card.url"
            :same-tab="card.sameTab"
            label-key="contentBlock.cardsGrid.card.link"
            placeholder-key="contentBlock.cardsGrid.card.link.placeholder"
            same-tab-key="contentBlock.cardsGrid.card.sameTab"
            class-prefix="block-cards-grid-card"
            same-tab-switch
            @update:url="card.url = $event"
            @update:same-tab="card.sameTab = $event" />

          <div class="text-header mt-4 mb-2">{{ $t('contentBlock.cardsGrid.card.buttonLabel') }}</div>
          <translation-text-field
            id="blockCardsGridCardButtonLabel"
            v-model="card.buttonLabel"
            :maxlength="50"
            drawer-title="contentBlock.cardsGrid.card.buttonLabel.translation"
            class="width-auto flex-grow-1 block-cards-grid-card-button-label-field"
            no-expand-icon
            back-icon />
          <div class="caption text-sub-title">{{ $t('contentBlock.cardsGrid.card.buttonLabel.help') }}</div>
          <v-alert
            v-if="buttonLabelMissing"
            type="warning"
            class="mt-2 mb-0 block-cards-grid-card-button-label-warning"
            dense
            outlined
            text>
            {{ $t('contentBlock.cardsGrid.card.buttonLabelMissing') }}
          </v-alert>
        </v-form>
      </template>
      <template #footer>
        <div class="d-flex">
          <v-btn
            class="btn ms-auto me-2 block-cards-grid-card-cancel"
            @click="close">
            {{ $t('contentBlock.label.cancel') }}
          </v-btn>
          <v-btn
            :disabled="!valid || imageTooLarge || badgeTooLarge"
            class="btn primary block-cards-grid-card-apply"
            @click="apply">
            {{ $t('contentBlock.label.apply') }}
          </v-btn>
        </div>
      </template>
    </exo-drawer>
    <attachments-image-crop-drawer
      ref="imageDrawer"
      :max-image-width="$cardsGridStyle.IMAGE_MAX_WIDTH"
      can-upload
      back-icon
      embedded
      @update="updateImage" />
    <attachments-image-crop-drawer
      ref="badgeDrawer"
      :max-image-width="$cardsGridStyle.BADGE_IMAGE_MAX_WIDTH"
      can-upload
      back-icon
      embedded
      @update="updateBadgeImage" />
  </div>
</template>
<script>
export default {
  data: () => ({
    drawer: false,
    valid: true,
    card: null,
    isNew: false,
    name: null,
    clickable: null,
    // Previews of the images uploaded and not saved yet, by upload id: the card keeps the upload id alone
    // None is dropped while the settings stay open: a cancelled edit leaves the card with an earlier upload
    uploadPreviews: {},
  }),
  computed: {
    defaultAccentColor() {
      return this.card && this.$blockColors.getPrimaryColor();
    },
    imageTooLarge() {
      return !!this.card?.image?.uploadId && this.$cardsGridStyle.isOverUploadLimit(this.uploadPreviews[this.card.image.uploadId], this.$root.imageUploadLimit);
    },
    badgeTooLarge() {
      return !!this.card?.badgeImage?.uploadId && this.$cardsGridStyle.isOverUploadLimit(this.uploadPreviews[this.card.badgeImage.uploadId], this.$root.imageUploadLimit);
    },
    badgePreview() {
      if (this.card?.badgeImage?.uploadId) {
        return this.uploadPreviews[this.card.badgeImage.uploadId] || null;
      }
      return this.card?.badgeImage?.fileId && this.$cardsGridStyle.getImageUrl(this.name, this.card.badgeImage.fileId);
    },
    lowContrast() {
      // The accent color fills the card's button and its badge, whose label and library icon take the more readable
      // of a light and a dark text
      const accentColor = this.card && (this.card.accentColor || this.defaultAccentColor);
      if (!accentColor) {
        return false;
      }
      const hasButton = !!this.card.url?.trim?.() && Object.values(this.card.buttonLabel || {}).some(value => value?.trim?.());
      return (hasButton || !!this.card.badgeIcon)
        && this.$blockColors.hasLowContrast(this.$blockColors.getReadableTextColor(accentColor), [accentColor]);
    },
    buttonLabelMissing() {
      // With the button alone clickable, a card with a link and no button label can't be opened
      return this.clickable === 'button'
        && !!this.card?.url?.trim?.()
        && !Object.values(this.card.buttonLabel || {}).some(value => value?.trim?.());
    },
    altTextRules() {
      // The image drawer takes a longer text than a block keeps: the block keeps the trimmed text
      return [value => (value?.trim?.()?.length || 0) <= this.$cardsGridStyle.MAX_ALT_TEXT_LENGTH
        || this.$t('contentBlock.cardsGrid.card.altTextTooLong', {0: this.$cardsGridStyle.MAX_ALT_TEXT_LENGTH})];
    },
    imagePreview() {
      if (this.card?.image?.uploadId) {
        return this.uploadPreviews[this.card.image.uploadId] || null;
      }
      return this.card?.image?.fileId && this.$cardsGridStyle.getImageUrl(this.name, this.card.image.fileId);
    },
  },
  beforeDestroy() {
    // Each drawer moves itself under the page's applications root: it is removed with this component
    this.$refs.drawer?.$el?.remove();
    this.$refs.imageDrawer?.$el?.remove();
    this.$refs.badgeDrawer?.$el?.remove();
  },
  methods: {
    open(card, name, clickable) {
      this.isNew = !card;
      this.name = name;
      this.clickable = clickable;
      this.card = this.$cardsGridStyle.toEditedCard(card);
      this.$refs.drawer.open();
    },
    openImageDrawer(edit) {
      // Upload takes a new image; Edit opens 'Edit your picture' on the card's image
      this.$refs.imageDrawer.open(edit && this.card.image ? {src: this.imagePreview, altText: this.card.image.altText} : null, true);
    },
    chooseImageIcon(icon) {
      this.card.imageIcon = icon || null;
      if (icon) {
        this.card.image = null;
      }
    },
    updateImage(data) {
      // The image drawer uploads the image again whenever it is applied, its alternative text changed alone included
      if (data?.uploadId) {
        this.card.imageIcon = null;
        this.card.image = {uploadId: data.uploadId, altText: data.altText || null};
        this.$set(this.uploadPreviews, data.uploadId, data.src || data.data || null);
      }
    },
    chooseBadgeIcon(icon) {
      this.card.badgeIcon = icon || null;
      if (icon) {
        this.card.badgeImage = null;
      }
    },
    updateBadgeImage(data) {
      if (data?.uploadId) {
        this.card.badgeIcon = null;
        this.card.badgeImage = {uploadId: data.uploadId};
        this.$set(this.uploadPreviews, data.uploadId, data.src || data.data || null);
      }
    },
    deleteBadge() {
      this.card.badgeIcon = null;
      this.card.badgeImage = null;
    },
    deleteImage() {
      this.card.image = null;
      this.card.imageIcon = null;
    },
    apply() {
      this.$emit('apply', this.card);
      this.close();
    },
    close() {
      this.$refs.drawer.close();
    },
  },
};
</script>
