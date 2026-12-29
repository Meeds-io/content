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
  <section
    :aria-label="title"
    :class="stacked ? 'flex-column' : 'align-center'"
    class="block-cookie-consent-view application-background-color application-border-radius d-flex pa-5">
    <div class="flex-grow-1 text-start">
      <div class="text-header font-weight-bold mb-2 block-cookie-consent-title">{{ title }}</div>
      <div class="text-body text-break block-cookie-consent-message">{{ message }}</div>
      <a
        v-if="policyUrl"
        :href="policyUrl"
        class="primary--text font-weight-bold d-inline-block mt-2 block-cookie-consent-policy">
        {{ policyLabel }}
        <v-icon
          size="12"
          class="primary--text ms-1">
          {{ $vuetify.rtl ? 'fas fa-arrow-left' : 'fas fa-arrow-right' }}
        </v-icon>
      </a>
    </div>
    <div
      :class="stacked ? 'mt-4 flex-wrap justify-center' : 'ms-6 flex-shrink-0'"
      class="d-flex align-center"
      style="gap: 8px;">
      <v-btn
        v-for="button in buttons"
        :key="button.name"
        :class="[button.class, `block-cookie-consent-${button.name}`]"
        :style="button.style"
        :text="button.name === 'customize'"
        elevation="0"
        @click="$emit(button.name)">
        {{ $t(button.labelKey) }}
      </v-btn>
    </div>
  </section>
</template>
<script>
export default {
  props: {
    settings: {
      type: Object,
      default: null,
    },
  },
  computed: {
    isMobile() {
      return this.$vuetify.breakpoint.smAndDown;
    },
    stacked() {
      return this.isMobile || this.settings?.position === 'box';
    },
    title() {
      return this.settings?.title || this.$t(this.$cookieConsentSettings.getDefaultTextKey('title'));
    },
    message() {
      return this.settings?.message || this.$t(this.$cookieConsentSettings.getDefaultTextKey('message'));
    },
    policyLabel() {
      return this.settings?.policyLabel || this.$t(this.$cookieConsentSettings.getDefaultTextKey('policyLabel'));
    },
    policyUrl() {
      return this.$cookieConsentSettings.getPolicyUrl(this.settings?.policyUrl, window.eXo?.env?.portal);
    },
    buttons() {
      // The buttons' own padding is counted in, for them to end where the text does
      const full = {'flex': '1 1 100%', 'box-sizing': 'border-box'};
      const half = {'flex': '1 1 0', 'box-sizing': 'border-box'};
      // Refusing is as easy as accepting: both buttons have the same look and the same size
      const accept = {name: 'accept', class: 'btn primary ma-0', labelKey: 'contentBlock.cookieConsent.acceptAll'};
      const reject = {name: 'reject', class: 'btn primary ma-0', labelKey: 'contentBlock.cookieConsent.rejectAll'};
      const customize = {name: 'customize', class: 'primary--text ma-0', labelKey: 'contentBlock.cookieConsent.customize'};
      // In the order they are shown, which is the keyboard's
      if (this.isMobile) {
        return [accept, reject, customize].map(button => ({...button, style: full}));
      } else if (this.stacked) {
        return [{...reject, style: half}, {...accept, style: half}, {...customize, style: full}];
      }
      return [customize, {...reject, style: {'min-width': '110px'}}, {...accept, style: {'min-width': '110px'}}];
    },
  },
};
</script>
