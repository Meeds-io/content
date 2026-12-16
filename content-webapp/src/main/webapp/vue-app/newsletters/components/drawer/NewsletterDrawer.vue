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
  <exo-drawer
    id="newsletterDrawer"
    ref="drawer"
    v-model="drawer"
    :loading="loading"
    allow-expand
    right
    @closed="reset">
    <template #title>
      {{ newsletterId && $t('newsletters.drawer.edit') || $t('newsletters.drawer.add') }}
    </template>
    <template #content>
      <v-stepper
        v-if="drawer && !loading"
        v-model="step"
        class="ma-0 py-0 elevation-0"
        vertical
        flat>
        <v-stepper-step
          id="newsletterSettingsStep"
          :step="1"
          :complete="step > 1"
          class="newsletterStep ma-4 pa-0"
          edit-icon="$complete"
          editable>
          {{ $t('newsletters.step.settings') }}
        </v-stepper-step>
        <v-stepper-content :step="1" class="pa-0 ma-0 no-border">
          <newsletter-settings-step
            :name.sync="form.name"
            :email-subject.sync="form.emailSubject"
            :errors="errors"
            @next="step = 2" />
        </v-stepper-content>
        <v-stepper-step
          id="newsletterRecipientsStep"
          :step="2"
          :editable="settingsValid"
          class="newsletterStep ma-4 pa-0">
          {{ $t('newsletters.step.recipients') }}
        </v-stepper-step>
        <v-stepper-content :step="2" class="pa-0 ma-0 no-border">
          <newsletter-recipients-step
            :audience-type.sync="form.audienceType"
            :audience.sync="form.audience"
            :emails.sync="form.emails"
            :errors="errors"
            :saving="saving"
            @next="save" />
        </v-stepper-content>
        <v-stepper-step
          id="newsletterContentStep"
          :step="3"
          class="newsletterStep ma-4 pa-0">
          {{ $t('newsletters.step.content') }}
        </v-stepper-step>
        <v-stepper-step
          id="newsletterSendingStep"
          :step="4"
          class="newsletterStep ma-4 pa-0">
          {{ $t('newsletters.step.sending') }}
        </v-stepper-step>
      </v-stepper>
    </template>
    <template #footer>
      <div class="d-flex">
        <v-spacer />
        <v-btn
          id="newsletterCancelButton"
          :disabled="saving"
          class="btn me-2"
          @click="$refs.drawer.close()">
          {{ $t('newsletters.button.cancel') }}
        </v-btn>
        <v-btn
          id="newsletterSaveButton"
          :disabled="!settingsValid || !recipientsValid || saving"
          :loading="saving"
          class="btn btn-primary"
          @click="save">
          {{ $t('newsletters.button.save') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
const SETTINGS_ERRORS = ['newsletter.invalidName', 'newsletter.invalidEmailSubject', 'newsletter.addressNotAvailable'];
const RECIPIENTS_ERRORS = ['newsletter.invalidAudience', 'newsletter.invalidEmailAddress'];

export default {
  data: () => ({
    drawer: false,
    loading: false,
    saving: false,
    step: 0,
    newsletterId: null,
    form: {},
    errors: {},
  }),
  computed: {
    settingsValid() {
      return !!this.form.name?.trim() && !!this.form.emailSubject?.trim();
    },
    recipientsValid() {
      const audienceType = this.form.audienceType;
      return !!audienceType && (!['GROUPS', 'SPACES'].includes(audienceType) || this.form.audience?.length > 0);
    },
  },
  methods: {
    open(newsletterId) {
      this.reset();
      this.newsletterId = newsletterId || null;
      this.$refs.drawer.open();
      this.step = 1;
      if (newsletterId) {
        this.loading = true;
        this.$newsletterService.getNewsletter(newsletterId)
          .then(newsletter => this.form = this.toForm(newsletter))
          .catch(() => {
            this.alert(this.$t('newsletters.error'), 'error');
            this.$refs.drawer.close();
          })
          .finally(() => this.loading = false);
      }
    },
    reset() {
      this.form = {name: '', emailSubject: '', audienceType: null, audience: [], emails: []};
      this.errors = {};
      this.saving = false;
      this.step = 0;
    },
    // Each user's own choices: a platform administrator picks spaces under Groups, and a space
    // administrator manages a Groups newsletter only when it holds spaces alone, which is Spaces
    toForm(newsletter) {
      let audienceType = newsletter.audienceType;
      if (this.$root.isAdministrator && audienceType === 'SPACES') {
        audienceType = 'GROUPS';
      } else if (!this.$root.isAdministrator && audienceType === 'GROUPS' && newsletter.audience.every(row => row.kind === 'SPACE')) {
        audienceType = 'SPACES';
      }
      return {
        name: newsletter.name,
        emailSubject: newsletter.emailSubject,
        audienceType,
        audience: ['GROUPS', 'SPACES'].includes(newsletter.audienceType) ? newsletter.audience.map(row => ({...row})) : [],
        emails: newsletter.emails.map(email => email.address),
      };
    },
    save() {
      if (!this.settingsValid || !this.recipientsValid || this.saving) {
        return;
      }
      this.saving = true;
      this.errors = {};
      const listed = ['GROUPS', 'SPACES'].includes(this.form.audienceType);
      this.$newsletterService.saveNewsletter(this.newsletterId, {
        name: this.form.name.trim(),
        emailSubject: this.form.emailSubject.trim(),
        audienceType: this.form.audienceType,
        audience: listed && this.form.audience.map(row => ({kind: row.kind, reference: row.reference})) || [],
        emailAddresses: this.form.emails,
      })
        .then(() => {
          this.alert(this.$t('newsletters.saved'), 'success');
          this.$emit('saved');
          this.$refs.drawer.close();
        })
        .catch(error => this.showRefusal(error.message))
        .finally(() => this.saving = false);
    },
    showRefusal(code) {
      if (SETTINGS_ERRORS.includes(code) || RECIPIENTS_ERRORS.includes(code)) {
        this.errors = {[code]: this.$t(code)};
        this.step = SETTINGS_ERRORS.includes(code) ? 1 : 2;
      } else if (code?.startsWith('newsletter.')) {
        this.alert(this.$t(code), 'error');
      } else {
        this.alert(this.$t('newsletters.error'), 'error');
      }
    },
    alert(message, type) {
      document.dispatchEvent(new CustomEvent('alert-message', {detail: {alertType: type, alertMessage: message}}));
    },
  },
};
</script>
