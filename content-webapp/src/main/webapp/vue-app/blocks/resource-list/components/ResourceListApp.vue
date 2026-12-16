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
      <div class="block-resource-list-application position-relative">
        <div v-if="$root.hasResources" class="block-resource-list-body border-box-sizing pa-5">
          <block-resource-list-view
            :settings="$root.settings"
            :resources="$root.resources"
            :name="$root.name" />
        </div>
        <div
          v-else-if="canEdit"
          class="block-resource-list-empty d-flex align-center justify-center pa-4">
          <v-btn
            class="btn primary block-resource-list-add"
            elevation="0"
            outlined
            border
            @click="editSettings">
            <v-icon size="18" class="me-2">fa-cog</v-icon>
            {{ $t('contentBlock.resourceList.setUp') }}
          </v-btn>
        </div>
        <v-fab-transition hide-on-leave>
          <v-btn
            v-if="canEdit && hover && $root.hasResources"
            :title="$t('contentBlock.resourceList.editSettings')"
            :aria-label="$t('contentBlock.resourceList.editSettings')"
            class="block-resource-list-edit position-absolute t-0 r-0 z-index-one white"
            small
            icon
            @click="editSettings">
            <v-icon size="18">fa-cog</v-icon>
          </v-btn>
        </v-fab-transition>
      </div>
    </v-hover>
    <block-resource-list-settings-drawer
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
      return this.canEdit || (this.$root.initialized && this.$root.hasResources);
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
      // The drawers and the inputs they use are loaded for an editor only
      window.require(['SHARED/blockResourceListSettings'], settings => settings.init()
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
