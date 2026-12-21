<!--
This file is part of the Meeds project (https://meeds.io/).

Copyright (C) 2026 Meeds Association contact@meeds.io

This program is free software; you can redistribute it and/or
modify it under the terms of the GNU Lesser General Public
License as published by the Free Software Foundation; either
version 3 of the License, or (at your option) any later version.
This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
Lesser General Public License for more details.

You should have received a copy of the GNU Lesser General Public License
along with this program; if not, write to the Free Software Foundation,
Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
-->
<template>
  <div class="px-4 pb-4">
    <v-radio-group
      :value="audienceType"
      :error-messages="errors['newsletter.invalidAudience']"
      :disabled="saving"
      class="mt-0 pt-0"
      hide-details="auto"
      @change="changeAudienceType">
      <v-radio
        v-for="choice in choices"
        :id="`newsletterAudience${choice}`"
        :key="choice"
        :value="choice"
        :label="$t(`newsletters.audience.${choice}`)"
        class="newsletterAudienceChoice mb-2" />
    </v-radio-group>
    <p
      v-if="audienceType === 'PUBLIC'"
      id="newsletterPublicStatement"
      class="text-subtitle mt-2 mb-0">
      {{ $t('newsletters.audience.publicStatement') }}
    </p>
    <newsletter-audience-picker
      v-if="audienceType === 'GROUPS' || audienceType === 'SPACES'"
      :value="audience"
      :type="audienceType"
      :disabled="saving"
      class="mt-4"
      @input="$emit('update:audience', $event)" />
    <newsletter-emails-input
      ref="emails"
      :value="emails"
      :error="errors['newsletter.invalidEmailAddress']"
      :disabled="saving"
      class="mt-4"
      @input="$emit('update:emails', $event)"
      @pending="$emit('update:emailPending', $event)" />
    <v-btn
      id="newsletterRecipientsContinueButton"
      :disabled="!valid || saving"
      :loading="saving"
      class="btn btn-primary mt-4"
      @click="continueStep">
      {{ $t('newsletters.button.continue') }}
    </v-btn>
  </div>
</template>
<script>
import {hasAudience} from '../../js/NewsletterForm.js';

export default {
  props: {
    audienceType: {
      type: String,
      default: null,
    },
    audience: {
      type: Array,
      default: () => [],
    },
    emails: {
      type: Array,
      default: () => [],
    },
    errors: {
      type: Object,
      default: () => ({}),
    },
    saving: {
      type: Boolean,
      default: false,
    },
  },
  computed: {
    choices() {
      return this.$root.isAdministrator ? ['ALL_USERS', 'INTERNAL', 'GUESTS', 'GROUPS', 'PUBLIC'] : ['SPACES', 'PUBLIC'];
    },
    valid() {
      return hasAudience({audienceType: this.audienceType, audience: this.audience});
    },
  },
  mounted() {
    this.nameRadioGroup();
  },
  updated() {
    this.nameRadioGroup();
  },
  watch: {
    // The native radio keeps the state it had before a click: ui-ux.md §3
    audienceType() {
      window.setTimeout(() => this.choices.forEach(choice => {
        const input = this.$el?.querySelector?.(`#newsletterAudience${choice}`);
        if (input) {
          input.checked = choice === this.audienceType;
        }
      }));
    },
  },
  methods: {
    // v-radio-group names its radiogroup by a legend it renders only with a label: the step's header names it
    nameRadioGroup() {
      this.$el?.querySelector?.('[role="radiogroup"]')?.setAttribute('aria-labelledby', 'newsletterRecipientsStep');
    },
    // Continue first adds what is typed in the email field, and the step is saved only when nothing
    // is left typed there
    continueStep() {
      if (this.$refs.emails.add()) {
        this.$emit('next');
      }
    },
    changeAudienceType(audienceType) {
      if (audienceType !== this.audienceType && !['GROUPS', 'SPACES'].includes(audienceType)) {
        this.$emit('update:audience', []);
      }
      this.$emit('update:audienceType', audienceType);
    },
  },
};
</script>
