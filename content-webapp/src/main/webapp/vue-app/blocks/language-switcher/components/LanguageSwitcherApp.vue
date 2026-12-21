<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2026 Meeds Association contact@meeds.io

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
      <div
        :style="applicationStyle"
        class="block-language-switcher-application application-background-image application-border-radius position-relative d-flex align-center">
        <block-language-switcher-view
          v-if="$root.hasLanguages"
          :settings="$root.settings"
          :languages="$root.languages" />
        <div
          v-else-if="canEdit && !$root.siteScoped"
          class="block-language-switcher-page-notice text-subtitle pa-2">
          {{ $t('contentBlock.languageSwitcher.siteOnly') }}
        </div>
        <v-btn
          v-else-if="canEdit"
          class="btn primary block-language-switcher-add"
          elevation="0"
          outlined
          border
          small
          @click="editSettings">
          <v-icon size="16" class="me-2">fa-cog</v-icon>
          {{ $t('contentBlock.languageSwitcher.setUp') }}
        </v-btn>
        <v-fab-transition hide-on-leave>
          <v-btn
            v-if="canEdit && hover && $root.hasLanguages"
            :title="$t('contentBlock.languageSwitcher.editSettings')"
            :aria-label="$t('contentBlock.languageSwitcher.editSettings')"
            class="block-language-switcher-edit position-absolute t-0 r-0 z-index-one white"
            small
            icon
            @click="editSettings">
            <v-icon size="14">fa-cog</v-icon>
          </v-btn>
        </v-fab-transition>
      </div>
    </v-hover>
    <block-language-switcher-settings-drawer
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
    applicationStyle() {
      // A top bar shows through its applications: the switcher paints the background the layout gives it, and none
      // by default
      return {
        backgroundColor: 'var(--appBackgroundColor, transparent)',
        // The skin falls back to the site's applications image: a top bar application takes none
        '--allPagesAppBackgroundImage': 'none',
      };
    },
    canView() {
      return this.canEdit || (this.$root.initialized && this.$root.hasLanguages);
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
      window.require(['SHARED/blockLanguageSwitcherSettings'], settings => settings.init()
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
