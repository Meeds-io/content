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
  <!-- The keyboard's way out of the settings, beside the close button -->
  <!-- eslint-disable-next-line vuejs-accessibility/no-static-element-interactions -->
  <div
    :aria-label="$t('contentBlock.cookieConsent.settings')"
    class="block-cookie-consent-choices application-background-color application-border-radius pa-5"
    role="dialog"
    @keydown.esc="close">
    <div class="mx-auto" style="max-width: 640px;">
      <div class="d-flex align-center mb-2">
        <div
          ref="title"
          class="text-header font-weight-bold text-start flex-grow-1"
          style="outline: none;"
          tabindex="-1">
          {{ $t('contentBlock.cookieConsent.settings') }}
        </div>
        <v-btn
          v-if="closable"
          :title="$t('contentBlock.cookieConsent.settings.close')"
          :aria-label="$t('contentBlock.cookieConsent.settings.close')"
          class="block-cookie-consent-close"
          icon
          @click="close">
          <v-icon size="18">fa-times</v-icon>
        </v-btn>
      </div>
      <div
        v-for="category in categories"
        :key="category.id"
        class="block-cookie-consent-category d-flex align-center py-3"
        style="border-top: 1px solid var(--allPagesBorderColor, #e1e8ee);">
        <div class="flex-grow-1 text-start me-4">
          <div class="text-body font-weight-bold text-break">
            {{ category.necessary ? $t('contentBlock.cookieConsent.settings.alwaysOn', {0: category.name}) : category.name }}
          </div>
          <div class="text-subtitle text-break">{{ category.description }}</div>
        </div>
        <v-switch
          :input-value="category.necessary || accepted.includes(category.id)"
          :disabled="category.necessary"
          :aria-label="category.name"
          :class="`block-cookie-consent-switch-${category.id}`"
          class="my-0 pt-0 flex-shrink-0"
          hide-details
          @change="toggle(category.id, $event)" />
      </div>
      <div class="d-flex justify-end mt-3">
        <v-btn
          class="primary--text me-2 block-cookie-consent-reject"
          text
          @click="$emit('save', [])">
          {{ $t('contentBlock.cookieConsent.rejectAll') }}
        </v-btn>
        <v-btn
          class="btn primary block-cookie-consent-save"
          elevation="0"
          @click="$emit('save', accepted)">
          {{ $t('contentBlock.cookieConsent.settings.save') }}
        </v-btn>
      </div>
    </div>
  </div>
</template>
<script>
export default {
  props: {
    settings: {
      type: Object,
      default: null,
    },
    // Whether a choice was made already: without one, the visitor chooses
    closable: {
      type: Boolean,
      default: false,
    },
  },
  data: () => ({
    accepted: [],
  }),
  computed: {
    categories() {
      return this.$cookieConsentSettings.getDisplayedCategories(this.settings, key => this.$t(key));
    },
  },
  created() {
    // Only Necessary is on until the visitor chooses
    this.accepted = this.categories
      .filter(category => !category.necessary && window.eXo?.consent?.isAccepted(category.id))
      .map(category => category.id);
  },
  mounted() {
    this.$nextTick(() => this.$refs.title?.focus({preventScroll: true}));
  },
  methods: {
    toggle(id, accepted) {
      this.accepted = this.accepted.filter(acceptedId => acceptedId !== id);
      if (accepted) {
        this.accepted.push(id);
      }
    },
    close() {
      // Back to the bar when nothing was chosen yet
      this.$emit('close');
    },
  },
};
</script>
