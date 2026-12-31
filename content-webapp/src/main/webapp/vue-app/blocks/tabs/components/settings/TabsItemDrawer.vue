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
    class="block-tabs-item-drawer"
    allow-expand
    go-back-button
    eager
    @closed="tab = null">
    <template slot="title">
      {{ $t('contentBlock.tabs.tab.editTitle') }}
    </template>
    <template v-if="tab" #content>
      <v-form
        v-model="valid"
        class="pa-4"
        @submit.prevent="apply">
        <div class="text-header mb-2">{{ $t('contentBlock.tabs.tab.name') }}</div>
        <translation-text-field
          id="blockTabsTabName"
          v-model="tab.name"
          :maxlength="$tabsStyle.MAX_NAME_LENGTH"
          drawer-title="contentBlock.tabs.tab.name.translation"
          class="width-auto flex-grow-1 block-tabs-tab-name-input"
          no-expand-icon
          back-icon
          @input="followName" />
        <div v-if="!hasName" class="caption text-sub-title block-tabs-tab-name-required">
          {{ $t('contentBlock.tabs.tab.name.required') }}
        </div>
        <styling-color-picker
          :value="tab.activeColor"
          :placeholder="defaultActiveColor"
          :label="$t('contentBlock.tabs.tab.activeColor')"
          class="mt-4 block-tabs-tab-active-color"
          resettable
          @input="tab.activeColor = $event || null" />
        <v-alert
          v-if="lowContrast"
          type="warning"
          class="mt-2 mb-0 block-tabs-tab-contrast-warning"
          dense
          outlined
          text>
          {{ $t('contentBlock.warning.lowContrast') }}
        </v-alert>
        <translation-text-field
          ref="contentTranslation"
          v-model="tab.content"
          :field-value.sync="content"
          :maxlength="$tabsStyle.MAX_CONTENT_LENGTH"
          drawer-title="contentBlock.tabs.tab.content.translation"
          class="mt-4 block-tabs-tab-content"
          no-expand-icon
          back-icon
          rich-editor>
          <template #title>
            <span class="text-header">{{ $t('contentBlock.tabs.tab.content') }}</span>
          </template>
          <rich-editor
            v-if="drawer"
            id="blockTabsTabContent"
            v-model="content"
            :max-length="$tabsStyle.MAX_CONTENT_LENGTH"
            hide-chars-max-count
            :tag-enabled="false"
            ck-editor-type="blockTabsContent"
            disable-suggester />
        </translation-text-field>
        <v-alert
          v-if="contentTooLong"
          type="error"
          class="mt-2 mb-0 block-tabs-tab-content-error"
          dense
          outlined
          text>
          {{ $t('contentBlock.tabs.tab.contentTooLong') }}
        </v-alert>
        <block-choice-input
          v-model="tab.media"
          :choices="$tabsStyle.MEDIA"
          label-key="contentBlock.tabs.tab.media"
          class-prefix="block-tabs-tab"
          name="media" />
        <block-choice-input
          v-if="tab.media !== 'none'"
          v-model="tab.mediaPosition"
          :choices="$tabsStyle.MEDIA_POSITIONS"
          label-key="contentBlock.tabs.tab.mediaPosition"
          class-prefix="block-tabs-tab"
          name="mediaPosition" />
        <div v-show="tab.media === 'image'" class="block-tabs-tab-image-media">
          <block-tabs-image-input
            v-model="tab.image"
            :format.sync="tab.format"
            :orientation.sync="tab.orientation"
            :frame-color="frameColor"
            :active="tab.media === 'image'"
            :name="name"
            :upload-previews="uploadPreviews"
            :too-large.sync="imageTooLarge" />
        </div>
        <!-- Not kept: a hidden address with no value would hold the form invalid -->
        <block-video-source-input
          v-if="playsVideo"
          v-model="tab.video"
          :name="name"
          class-prefix="block-tabs-tab-video"
          url-id="blockTabsVideoUrl"
          @update:uploading="uploading = $event" />
        <div v-show="playsVideo" class="block-tabs-tab-video-cover">
          <block-video-cover-input
            v-model="tab.video.cover"
            :active="playsVideo"
            :name="name"
            :upload-previews="uploadPreviews"
            @update:too-large="coverTooLarge = $event" />
        </div>

        <block-tabs-caption-input
          :caption.sync="tab.caption"
          :link-label.sync="tab.captionLinkLabel"
          :link-url.sync="tab.captionLinkUrl"
          :link-same-tab.sync="tab.captionLinkSameTab" />

        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.tabs.tab.anchor') }}</div>
        <v-text-field
          v-model="tab.anchor"
          :rules="anchorRules"
          :maxlength="$tabsStyle.MAX_ANCHOR_LENGTH"
          :aria-label="$t('contentBlock.tabs.tab.anchor')"
          class="pt-0 mt-0 block-tabs-tab-anchor"
          outlined
          dense
          @input="editAnchor" />
        <v-alert
          v-if="anchorUsedOnPage"
          type="warning"
          class="mt-2 mb-0 block-tabs-tab-anchor-warning"
          dense
          outlined
          text>
          {{ $t('contentBlock.tabs.tab.anchor.usedOnPage') }}
        </v-alert>
      </v-form>
    </template>
    <template #footer>
      <div class="d-flex">
        <v-btn
          class="btn ms-auto me-2 block-tabs-tab-cancel"
          @click="close">
          {{ $t('contentBlock.label.cancel') }}
        </v-btn>
        <v-btn
          :disabled="disabled"
          class="btn primary block-tabs-tab-apply"
          @click="apply">
          {{ $t('contentBlock.label.apply') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
import {hasChosenVideo} from '../../../video/js/VideoSource.js';

export default {
  props: {
    // Previews of the images uploaded and not saved yet, by upload id: a tab applied and opened again shows them
    uploadPreviews: {
      type: Object,
      default: () => ({}),
    },
    // The color of the devices, one for every tab
    frameColor: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    drawer: false,
    valid: true,
    tab: null,
    original: null,
    name: null,
    usedAnchors: [],
    content: null,
    anchorEdited: false,
    imageTooLarge: false,
    coverTooLarge: false,
    uploading: false,
  }),
  computed: {
    hasName() {
      return Object.values(this.tab?.name || {}).some(value => value?.trim?.());
    },
    contentTooLong() {
      // The block keeps a text of at most this length in each language, its HTML markup included
      return Object.values(this.tab?.content || {}).some(value => (value?.length || 0) > this.$tabsStyle.MAX_CONTENT_LENGTH);
    },
    playsVideo() {
      return this.tab?.media === 'video';
    },
    videoIncomplete() {
      // A tab that shows a video is applied with its video
      return this.playsVideo && (!hasChosenVideo(this.tab.video) || this.uploading || this.coverTooLarge);
    },
    disabled() {
      return !this.valid || !this.hasName || this.contentTooLong || this.videoIncomplete
        || (this.tab?.media === 'image' && this.imageTooLarge);
    },
    defaultActiveColor() {
      return this.tab && this.$blockColors.getPrimaryColor();
    },
    lowContrast() {
      // The selected tab's name shows in its color on the application's background
      const color = this.tab?.activeColor || this.defaultActiveColor;
      return !!color && this.$blockColors.hasLowContrast(color, [this.$tabsStyle.getBackgroundColor(this.$root.$el)]);
    },
    anchorUsedOnPage() {
      // The page's element with this id is what a link ending with it targets (TabsView#selectAnchoredTab)
      const anchor = this.tab?.anchor;
      return !!anchor && this.$tabsStyle.ANCHOR_PATTERN.test(anchor) && !!document.getElementById(anchor);
    },
    anchorRules() {
      return [
        value => !value || this.$tabsStyle.ANCHOR_PATTERN.test(value) || this.$t('contentBlock.tabs.tab.anchor.invalid'),
        value => !value || !this.usedAnchors.includes(value) || this.$t('contentBlock.error.duplicateAnchor'),
      ];
    },
  },
  watch: {
    content() {
      // The editor edits the text in the default language, which the translation field keeps among the others
      this.$refs.contentTranslation?.setValue(this.content);
    },
  },
  methods: {
    editAnchor(value) {
      this.anchorEdited = true;
      // The help shows an anchor as it is in a link, '#it-teams': the field keeps the anchor alone
      if (value?.startsWith?.('#')) {
        this.$nextTick(() => this.tab.anchor = value.replace(/^#+/, ''));
      }
    },
    open(tab, name, usedAnchors) {
      this.original = tab || null;
      this.name = name;
      this.usedAnchors = usedAnchors || [];
      this.imageTooLarge = false;
      this.coverTooLarge = false;
      this.uploading = false;
      this.tab = this.$tabsStyle.toEditedTab(tab);
      // A tab with no anchor gets the one of its name, until its editor writes one
      this.anchorEdited = !!this.tab.anchor;
      // The editor shows the text in the default language only: another language's would be stored under it
      const defaultLanguage = this.$root.defaultLanguage?.replace?.('_', '-');
      this.content = this.tab.content[defaultLanguage] || this.tab.content[this.$root.defaultLanguage] || null;
      this.$refs.drawer.open();
    },
    followName() {
      if (!this.anchorEdited && this.tab) {
        const name = this.$tabsStyle.getText(this.tab.name, this.$root.defaultLanguage, this.$root.language);
        this.tab.anchor = this.$tabsStyle.toAnchor(name, this.usedAnchors);
      }
    },
    apply() {
      if (this.disabled) {
        return;
      }
      this.$emit('apply', this.tab, this.original);
      this.close();
    },
    close() {
      this.$refs.drawer.close();
    },
  },
};
</script>
