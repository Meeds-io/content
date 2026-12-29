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
      <div class="block-announcement-bar-application position-relative">
        <block-announcement-bar-view
          v-if="$root.hasMessage"
          :settings="$root.settings"
          @close="close" />
        <div
          v-else
          class="block-announcement-bar-empty d-flex align-center justify-center pa-2">
          <v-btn
            class="btn primary block-announcement-bar-add"
            elevation="0"
            outlined
            border
            small
            @click="editSettings">
            <v-icon size="16" class="me-2">fa-cog</v-icon>
            {{ $t('contentBlock.announcementBar.setUp') }}
          </v-btn>
        </div>
        <v-fab-transition hide-on-leave>
          <v-btn
            v-if="canEdit && hover && $root.hasMessage"
            :title="$t('contentBlock.announcementBar.editSettings')"
            :aria-label="$t('contentBlock.announcementBar.editSettings')"
            :class="$vuetify.rtl ? 'r-0' : 'l-0'"
            class="block-announcement-bar-edit position-absolute t-0 z-index-one white"
            small
            icon
            @click="editSettings">
            <v-icon size="18">fa-cog</v-icon>
          </v-btn>
        </v-fab-transition>
      </div>
    </v-hover>
    <block-announcement-bar-settings-drawer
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
    closed: false,
    inLayoutEditor: false,
  }),
  computed: {
    canEdit() {
      return !this.previewMode && this.$root.canEdit;
    },
    canView() {
      return !this.isClosed && (this.canEdit || (this.$root.initialized && this.$root.hasMessage));
    },
    isClosed() {
      // The layout editors always show the bar, for its settings to be edited
      return !this.inLayoutEditor && this.$root.hasMessage && !!this.$root.settings.closable && this.closed;
    },
  },
  watch: {
    canView() {
      this.updateVisibility();
    },
    '$root.settings'() {
      this.refreshClosed();
    },
  },
  created() {
    document.addEventListener('cms-preview-mode', this.switchToPreview);
    document.addEventListener('cms-edit-mode', this.switchToEdit);
    this.refreshClosed();
  },
  mounted() {
    // Until the settings are read, a visitor's application is an empty comment, which has a parent but no closest()
    const container = this.$root.$el.parentElement;
    this.inLayoutEditor = !!container?.closest('.layout-application[data-storage-id]');
    this.initSection(container?.closest('.layout-banner-top-section'));
    this.$root.$applicationLoaded();
    this.updateVisibility();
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
    initSection(section) {
      // A top banner section holding other applications, such as the site's navigation, is left as it is. The layout
      // renders the places of all of them at once, and fills each one later
      if (this.inLayoutEditor || section?.querySelectorAll('.layout-application')?.length !== 1) {
        return;
      }
      this.section = section;
      // The branding's sticky top bar makes every top banner section stick: this one leaves with the page
      section.classList.add('topbar-menu-scrolls-away');
      // The layout gives a banner section a fixed height, which would cut a message on several lines
      section.style.height = 'auto';
      section.style.minHeight = '0';
      section.style.maxHeight = 'none';
      // Beside a sidebar taller than the page, it would then stretch over the height left
      section.style.setProperty('flex-grow', '0', 'important');
    },
    updateVisibility() {
      this.$root.$updateApplicationVisibility(this.canView);
      // Only the application is hidden above: its section would leave an empty band over the top bar
      if (this.canView) {
        this.section?.style.removeProperty('display');
      } else {
        this.section?.style.setProperty('display', 'none', 'important');
      }
    },
    refreshClosed() {
      const {name, language, settings, lastModified} = this.$root;
      this.closed = !!settings?.message
        && this.$announcementBarClosing.isClosed(name, language, settings.message, lastModified);
    },
    close() {
      const {name, language, settings, lastModified} = this.$root;
      this.$announcementBarClosing.close(name, language, settings.message, lastModified);
      this.closed = true;
    },
    editSettings() {
      // The drawer and the inputs it uses are loaded for an editor only
      window.require(['SHARED/blockAnnouncementBarSettings'], settings => settings.init()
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
