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
  <v-dialog
    ref="dialog"
    v-model="dialog"
    :persistent="sending"
    content-class="uiPopup layout-drawer"
    width="500px"
    max-width="100vw">
    <v-card
      id="newsletterTestDialog"
      ref="card"
      class="elevation-12"
      role="dialog"
      aria-modal="true"
      aria-labelledby="newsletterTestTitle"
      aria-describedby="newsletterTestHint">
      <v-card-title class="pb-2">
        <span id="newsletterTestTitle" class="text-title">{{ $t('newsletters.builder.sendTest') }}</span>
        <v-spacer />
        <v-btn
          id="newsletterTestCloseButton"
          :aria-label="$t('newsletters.test.close')"
          :title="$t('newsletters.test.close')"
          :disabled="sending"
          icon
          @click="dialog = false">
          <v-icon size="18">fa-times</v-icon>
        </v-btn>
      </v-card-title>
      <v-card-text>
        <newsletter-emails-input
          v-if="dialog"
          id="newsletterTestEmails"
          ref="emails"
          :value="addresses"
          :error="error"
          :disabled="sending"
          inside
          @input="change" />
        <div id="newsletterTestHint" class="text-subtitle">{{ $t('newsletters.test.hint') }}</div>
      </v-card-text>
      <v-card-actions>
        <v-spacer />
        <v-btn
          id="newsletterTestCancelButton"
          ref="cancelButton"
          :disabled="sending"
          class="btn me-2"
          @click="dialog = false">
          {{ $t('newsletters.button.cancel') }}
        </v-btn>
        <v-btn
          id="newsletterTestConfirmButton"
          :loading="sending"
          :disabled="sending"
          class="btn btn-primary"
          @click="confirm">
          {{ $t('newsletters.test.confirm') }}
        </v-btn>
      </v-card-actions>
    </v-card>
  </v-dialog>
</template>
<script>
import NewsletterEmailsInput from './drawer/NewsletterEmailsInput.vue';
import {sendTest} from '../js/NewsletterService.js';

// The refusals the field shows; any other is told in an alert
const FIELD_REFUSALS = new Set(['newsletter.invalidEmailAddress', 'newsletter.test.noAddress', 'newsletter.test.tooManyAddresses']);

// Asks who receives a test of a newsletter, the manager's own address first, then queues it. It is used
// by the stepper and by the page builder, which registers no component of the stepper: it imports its own
export default {
  components: {
    'newsletter-emails-input': NewsletterEmailsInput,
  },
  props: {
    newsletterId: {
      type: Number,
      default: null,
    },
  },
  data: () => ({
    dialog: false,
    addresses: [],
    error: null,
    sending: false,
    // Names what is asked for: confirmed again after an answer that was lost, it sends no second email
    requestId: null,
    // Counts the openings: an address read for one is not written in the next
    uses: 0,
  }),
  watch: {
    dialog() {
      if (this.dialog) {
        this.dialogFocus.open();
        document.dispatchEvent(new CustomEvent('modalOpened'));
      } else {
        this.dialogFocus.close({confirmed: false});
        document.dispatchEvent(new CustomEvent('modalClosed'));
      }
    },
  },
  created() {
    this.dialogFocus = this.$dialogFocus.create({
      content: () => this.$refs.dialog?.$refs?.content || this.$refs.card?.$el,
      defaultButton: () => this.$refs.cancelButton?.$el,
    });
  },
  beforeDestroy() {
    this.dialogFocus.destroy();
  },
  methods: {
    open() {
      this.dialogFocus.capture();
      const use = ++this.uses;
      this.addresses = [];
      this.error = null;
      this.requestId = this.newRequestId();
      this.dialog = true;
      return this.$userService.getUser(eXo.env.portal.userName)
        .then(user => {
          // Typed meanwhile, an address is never replaced
          if (use === this.uses && user?.email && !this.addresses.length) {
            this.addresses = [user.email];
          }
        })
        .catch(() => {
          // The field stays empty: the manager types an address
        });
    },
    change(addresses) {
      this.addresses = addresses;
      this.error = null;
      this.requestId = this.newRequestId();
    },
    // What is typed and not added yet is added first; a text that is no address stops here, with its message
    confirm() {
      if (this.sending || !this.$refs.emails.add()) {
        return Promise.resolve(false);
      }
      this.sending = true;
      this.error = null;
      const addresses = this.addresses;
      return sendTest(this.newsletterId, this.requestId, addresses)
        .then(() => {
          this.dialog = false;
          this.alert(this.$t('newsletters.test.sent', {0: addresses.join(', ')}), 'success');
          return true;
        })
        .catch(error => {
          if (FIELD_REFUSALS.has(error.message)) {
            this.error = this.$t(error.message);
          } else {
            this.alert(this.$t(error.message === 'newsletter.test.saveFirst' ? error.message : 'newsletters.error'), 'error');
          }
          return false;
        })
        .finally(() => this.sending = false);
    },
    // crypto.randomUUID exists on a secure address only, which a platform served over http is not
    newRequestId() {
      return Array.from(window.crypto.getRandomValues(new Uint8Array(16)), byte => byte.toString(16).padStart(2, '0')).join('');
    },
    alert(message, type) {
      document.dispatchEvent(new CustomEvent('alert-message', {detail: {alertType: type, alertMessage: message}}));
    },
  },
};
</script>
