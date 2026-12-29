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
      <div class="block-cookie-consent-application position-relative">
        <!-- Moved out of its section on a page: one with a blur or a transform would hold it, and the section is hidden -->
        <div
          ref="overlay"
          :class="overlayClass"
          :style="overlayStyle">
          <block-cookie-consent-choices
            v-if="choosing"
            :settings="$root.settings"
            :closable="!inLayoutEditor && hasChoice"
            @save="save"
            @close="choosing = false" />
          <block-cookie-consent-view
            v-else-if="displayed"
            :settings="$root.settings"
            @accept="acceptAll"
            @reject="save([])"
            @customize="choosing = true" />
        </div>
        <v-fab-transition hide-on-leave>
          <v-btn
            v-if="canEdit && hover"
            :title="$t('contentBlock.cookieConsent.editSettings')"
            :aria-label="$t('contentBlock.cookieConsent.editSettings')"
            :class="$vuetify.rtl ? 'l-0' : 'r-0'"
            class="block-cookie-consent-edit position-absolute t-0 z-index-one white"
            small
            icon
            @click="editSettings">
            <v-icon size="18">fa-cog</v-icon>
          </v-btn>
        </v-fab-transition>
      </div>
    </v-hover>
    <block-cookie-consent-settings-drawer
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
    inLayoutEditor: false,
    // The settings are shown, asked for from the bar or from a #cookie-settings link
    choosing: false,
    hasChoice: false,
  }),
  computed: {
    canEdit() {
      return this.inLayoutEditor && !this.previewMode && this.$root.canEdit;
    },
    canView() {
      // Without rules, the published layout of the site doesn't hold this consent: there is nothing to choose
      return this.$root.initialized && !!this.$root.settings && (this.inLayoutEditor || this.isSiteConsent);
    },
    isSiteConsent() {
      return !!window.eXo?.consent && window.eXo.consent.application === this.$root.name;
    },
    siteRules() {
      try {
        return JSON.parse(window.eXo?.env?.portal?.siteConsent || 'null');
      } catch (e) {
        return null;
      }
    },
    displayed() {
      return this.inLayoutEditor || !this.hasChoice;
    },
    isBox() {
      return this.$root.settings?.position === 'box';
    },
    isMobile() {
      return this.$vuetify.breakpoint.smAndDown;
    },
    overlayClass() {
      return {
        'block-cookie-consent-overlay': true,
        'block-cookie-consent-box': this.isBox,
        'application-border-radius': true,
        'position-fixed': !this.inLayoutEditor,
      };
    },
    overlayStyle() {
      if (this.inLayoutEditor) {
        return this.isBox ? {'max-width': '400px'} : {};
      }
      // Over the page and its sticky bars, under the drawers and the dialogs
      const style = {'z-index': 'calc(var(--allPagesZindexDrawer, 1035) - 1)', 'max-height': '100vh', 'overflow-y': 'auto', 'box-shadow': '0 0 24px rgba(23, 41, 77, .2)'};
      if (!this.isBox) {
        return {...style, left: 0, right: 0, bottom: 0};
      } else if (this.isMobile) {
        return {...style, left: '12px', right: '12px', bottom: '12px'};
      } else {
        return {...style, [this.$vuetify.rtl ? 'right' : 'left']: '24px', bottom: '24px', width: '400px'};
      }
    },
  },
  watch: {
    canView: {
      handler() {
        this.$nextTick(this.placeOverlay);
      },
    },
  },
  created() {
    document.addEventListener('cms-preview-mode', this.switchToPreview);
    document.addEventListener('cms-edit-mode', this.switchToEdit);
    if (window.eXo?.consent) {
      // Of two consents of a layout, the one the site has its rules from is shown. A copied site has the rules of the
      // consent it is a copy of, which has another name: the first one of the page is then shown
      if (!window.eXo.consent.application || this.siteRules?.block === this.$root.name) {
        window.eXo.consent.application = this.$root.name;
      }
      document.addEventListener(window.eXo.consent.CHANGE_EVENT, this.refreshChoice);
      document.addEventListener(window.eXo.consent.OPEN_SETTINGS_EVENT, this.openChoices);
      this.refreshChoice();
    }
  },
  mounted() {
    // Until the settings are read, the application is an empty comment, which has a parent but no closest()
    this.inLayoutEditor = !!this.$root.$el.parentElement?.closest('.layout-application[data-storage-id]');
    this.$root.$applicationLoaded();
    this.$nextTick(this.placeOverlay);
  },
  beforeDestroy() {
    document.removeEventListener('cms-preview-mode', this.switchToPreview);
    document.removeEventListener('cms-edit-mode', this.switchToEdit);
    if (window.eXo?.consent) {
      document.removeEventListener(window.eXo.consent.CHANGE_EVENT, this.refreshChoice);
      document.removeEventListener(window.eXo.consent.OPEN_SETTINGS_EVENT, this.openChoices);
    }
    this.$refs.overlay?.remove();
  },
  methods: {
    switchToPreview() {
      this.previewMode = true;
    },
    switchToEdit() {
      this.previewMode = false;
    },
    placeOverlay() {
      // The application itself takes no place on a page: only its overlay shows
      this.$root.$updateApplicationVisibility(this.inLayoutEditor);
      const overlay = this.$refs.overlay;
      if (overlay && !this.inLayoutEditor) {
        const applications = document.querySelector('#vuetify-apps');
        if (applications && overlay.parentElement !== applications) {
          applications.appendChild(overlay);
        }
        this.openChoices();
      }
    },
    refreshChoice() {
      this.hasChoice = !!window.eXo.consent.hasChoice();
    },
    openChoices() {
      // A request made before the application shows is taken once it does
      if (this.canView && !this.inLayoutEditor && window.eXo.consent.takeSettingsRequest()) {
        this.choosing = true;
      }
    },
    acceptAll() {
      this.save(this.siteRules?.categories?.map(category => category.id) || []);
    },
    save(categoryIds) {
      this.choosing = false;
      // The layout editors show the consent for its settings to be edited: nothing is chosen there
      if (!this.inLayoutEditor) {
        window.eXo.consent.save(categoryIds);
      }
    },
    editSettings() {
      // The drawer and the inputs it uses are loaded for an editor only
      window.require(['SHARED/blockCookieConsentSettings'], settings => settings.init()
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
