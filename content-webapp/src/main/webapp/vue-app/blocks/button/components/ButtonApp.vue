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
  <v-app v-if="canView">
    <v-hover v-model="hover" :disabled="!canEdit">
      <div class="block-button-application position-relative">
        <block-button-view
          v-if="$root.hasLabel"
          :settings="$root.settings"
          @set-up="canEdit && editSettings()" />
        <div
          v-else-if="canEdit"
          class="block-button-empty d-flex align-center justify-center pa-4">
          <v-btn
            class="btn primary block-button-add"
            elevation="0"
            outlined
            border
            @click="editSettings">
            <v-icon size="18" class="me-2">fa-cog</v-icon>
            {{ $t('contentBlock.button.setUp') }}
          </v-btn>
        </div>
        <v-fab-transition hide-on-leave>
          <v-btn
            v-if="canEdit && hover && $root.hasLabel"
            :title="$t('contentBlock.button.editSettings')"
            :aria-label="$t('contentBlock.button.editSettings')"
            class="block-button-edit position-absolute t-0 r-0 z-index-one white"
            small
            icon
            @click="editSettings">
            <v-icon size="18">fa-cog</v-icon>
          </v-btn>
        </v-fab-transition>
      </div>
    </v-hover>
    <block-button-settings-drawer
      v-if="canEdit && edit"
      ref="drawer"
      @saved="$root.retrieveSettings()" />
  </v-app>
</template>
<script>
export default {
  data: () => ({
    hover: false,
    edit: false,
    previewMode: false,
  }),
  computed: {
    canEdit() {
      return !this.previewMode && this.$root.canEdit;
    },
    canView() {
      return this.canEdit || (this.$root.initialized && this.$root.hasLabel && this.playable);
    },
    playable() {
      // A Button that plays a video is shown to its visitors once it has one
      return this.$root.settings?.action !== 'video' || this.$videoStyle.hasVideo(this.$root.settings.video);
    },
  },
  watch: {
    canView() {
      this.$root.$updateApplicationVisibility(this.canView);
    },
  },
  created() {
    document.addEventListener('cms-preview-mode', this.switchToPreview);
    document.addEventListener('cms-edit-mode', this.switchToEdit);
  },
  mounted() {
    this.$root.$applicationLoaded();
    this.$root.$updateApplicationVisibility(this.canView);
  },
  beforeDestroy() {
    document.removeEventListener('cms-preview-mode', this.switchToPreview);
    document.removeEventListener('cms-edit-mode', this.switchToEdit);
  },
  methods: {
    switchToPreview() {
      this.previewMode = true;
    },
    switchToEdit() {
      this.previewMode = false;
    },
    editSettings() {
      // The drawer and the inputs it uses are loaded for an editor only
      window.require(['SHARED/blockButtonSettings'], settings => settings.init()
        .then(() => {
          this.edit = true;
          return this.$nextTick();
        })
        .then(() => this.$refs.drawer.open())
        .catch(this.displayLoadingError), this.displayLoadingError);
    },
    displayLoadingError() {
      this.$root.$emit('alert-message', this.$t('contentBlock.error.loading'), 'error');
    },
  },
};
</script>
