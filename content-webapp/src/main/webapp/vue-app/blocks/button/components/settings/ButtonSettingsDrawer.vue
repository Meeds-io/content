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
    :loading="loading || saving"
    :confirm-close="modified"
    :confirm-close-labels="confirmCloseLabels"
    class="block-button-settings-drawer"
    eager
    @closed="reset">
    <template slot="title">
      {{ $t('contentBlock.button.drawer.title') }}
    </template>
    <template v-if="settings" #content>
      <v-form
        ref="form"
        v-model="valid"
        class="pa-4"
        @submit.prevent="save">
        <div class="text-header mb-2">{{ $t('contentBlock.button.label') }}</div>
        <translation-text-field
          id="blockButtonLabel"
          v-model="settings.label"
          :rules="rules.label"
          :placeholder="$t('contentBlock.button.label.placeholder')"
          :maxlength="maxLabelLength"
          drawer-title="contentBlock.button.label.translation"
          class="width-auto flex-grow-1 block-button-label-field"
          no-expand-icon
          back-icon
          required />

        <block-choice-input
          v-model="settings.action"
          :choices="$buttonStyle.ACTIONS"
          label-key="contentBlock.button.action"
          class-prefix="block-button"
          name="action" />

        <block-video-source-input
          v-if="playsVideo"
          v-model="settings.video"
          :name="$root.name"
          label-key="contentBlock.button.video"
          class-prefix="block-button-video"
          url-id="blockButtonVideoUrl"
          @update:uploading="uploading = $event" />
        <block-link-input
          v-else
          :url="settings.url"
          :same-tab="settings.sameTab"
          label-key="contentBlock.button.link"
          placeholder-key="contentBlock.button.link.placeholder"
          same-tab-key="contentBlock.button.sameTab"
          class-prefix="block-button"
          same-tab-switch
          @update:url="settings.url = $event"
          @update:same-tab="settings.sameTab = $event" />

        <block-choice-input
          v-model="settings.style"
          :choices="$buttonStyle.STYLES"
          label-key="contentBlock.button.style"
          class-prefix="block-button"
          name="style" />

        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.button.background') }}</div>
        <block-button-background-input
          v-model="settings.background"
          :default-color="defaultBackgroundColor" />

        <styling-color-picker
          :value="settings.textColor"
          :placeholder="defaultTextColor"
          :label="$t('contentBlock.button.textColor')"
          class="mt-4 block-button-text-color"
          resettable
          @input="settings.textColor = $event || null" />
        <!-- The region is always there: a screen reader announces what appears inside an existing one -->
        <div role="status">
          <div
            v-if="lowContrast"
            class="error-color text-font-small-size text-start mt-2 block-button-contrast-warning">
            {{ $t('contentBlock.warning.lowContrast') }}
          </div>
        </div>

        <block-radius-input v-model="settings.radius" class-prefix="block-button" />

        <block-button-icon-input v-model="settings.icon" @update:uploading="uploadingImage = $event" />

        <block-choice-input
          v-model="settings.alignment"
          :choices="$buttonStyle.ALIGNMENTS"
          label-key="contentBlock.button.alignment"
          class-prefix="block-button"
          name="alignment" />
      </v-form>
    </template>
    <template #footer>
      <div class="d-flex">
        <v-btn
          class="btn ms-auto me-2 block-button-cancel"
          @click="close">
          {{ $t('contentBlock.label.cancel') }}
        </v-btn>
        <v-btn
          :disabled="disabled"
          :loading="saving"
          class="btn primary block-button-save"
          @click="save">
          {{ $t('contentBlock.label.save') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
import {hasChosenVideo} from '../../../video/js/VideoSource.js';

export default {
  data: () => ({
    drawer: false,
    loading: false,
    saving: false,
    valid: false,
    uploading: false,
    uploadingImage: false,
    settings: null,
    originalSettings: null,
    maxLabelLength: 100,
    // The icon the Button had before 'Play a video' gave it the play icon, given back with 'Open a link'
    iconBeforeVideo: null,
  }),
  computed: {
    rules() {
      return {
        label: [
          v => !!v?.length || ' ',
          v => !v?.length || v.length <= this.maxLabelLength || this.$t('contentBlock.error.textTooLong'),
        ],
      };
    },
    playsVideo() {
      return this.settings?.action === 'video';
    },
    hasVideo() {
      return hasChosenVideo(this.settings?.video);
    },
    modified() {
      return !!this.settings && JSON.stringify(this.settings) !== this.originalSettings;
    },
    hasLabel() {
      return !!this.settings?.label?.[this.$root.defaultLanguage]?.trim()?.length;
    },
    disabled() {
      // A Button that plays a video is saved with its video
      return !this.valid || !this.modified || !this.hasLabel || this.uploadingImage || (this.playsVideo && (!this.hasVideo || this.uploading));
    },
    settingsToStore() {
      if (!this.settings) {
        return null;
      }
      const settings = this.$buttonStyle.toStoredSettings(this.settings);
      settings.url = settings.url?.trim() || null;
      return settings;
    },
    defaultBackgroundColor() {
      return this.settings && this.$buttonStyle.getDefaultBackgroundColor(this.settings.style);
    },
    defaultTextColor() {
      // The color the label has while none is picked: it follows the style and the background
      return this.settings && this.$buttonStyle.getTextColor({...this.settingsToStore, textColor: null});
    },
    lowContrast() {
      // An outlined or a text Button with no background of its own shows on its section's, which is not known here
      return !!this.settings
        && (this.$buttonStyle.isFilled(this.settings.style) || !!this.settingsToStore.background)
        && this.$blockColors.hasLowContrast(this.$buttonStyle.getTextColor(this.settingsToStore),
          this.$buttonStyle.getBackgroundColors(this.settingsToStore));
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
    'settings.action'(action, previousAction) {
      // Only a choice of the editor changes the icon, not the opening of the drawer
      if (!previousAction || !action) {
        return;
      }
      if (action === 'video') {
        this.iconBeforeVideo = {...this.settings.icon};
        this.settings.icon = {...this.settings.icon, position: 'before', name: this.$buttonStyle.PLAY_ICON, image: null, imageAltText: {}};
      } else if (this.settings.icon.position === 'before' && this.settings.icon.name === this.$buttonStyle.PLAY_ICON
        && !this.$buttonStyle.hasIconImage(this.settings.icon)) {
        // The play icon the editor kept leaves with the video: the icon chosen before it comes back, none when the
        // video was chosen in an earlier opening
        const icon = this.iconBeforeVideo || {position: 'none', name: this.$buttonStyle.DEFAULT_ICON, image: null, imageAltText: {}};
        this.settings.icon = {...icon, size: this.settings.icon.size};
        this.iconBeforeVideo = null;
      }
    },
  },
  mounted() {
    document.querySelector('#vuetify-apps').appendChild(this.$el);
  },
  methods: {
    open() {
      this.reset();
      this.loading = true;
      this.$refs.drawer.open();
      return this.$blockService.getBlockForEdit(this.$root.name)
        .then(block => {
          this.settings = this.$buttonStyle.toEditedSettings(block?.settings, this.$root.defaultLanguage);
          this.originalSettings = JSON.stringify(this.settings);
        })
        .catch(() => {
          this.$root.$emit('alert-message', this.$t('contentBlock.error.loading'), 'error');
          this.close();
        })
        .finally(() => this.loading = false);
    },
    save() {
      if (this.disabled) {
        return;
      }
      this.saving = true;
      return this.$blockService.saveBlock(this.$root.name, this.settingsToStore)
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
      this.uploading = false;
      this.uploadingImage = false;
      this.iconBeforeVideo = null;
    },
  },
};
</script>
