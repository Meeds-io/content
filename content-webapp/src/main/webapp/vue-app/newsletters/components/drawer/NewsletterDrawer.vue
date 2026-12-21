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
      {{ adding && $t('newsletters.drawer.add') || $t('newsletters.drawer.edit') }}
    </template>
    <template #content>
      <newsletter-stepper
        v-if="drawer && !loading"
        :step.sync="step"
        :form="form"
        :errors="errors"
        :saving="saving"
        :settings-valid="settingsValid"
        :created="!!newsletterId"
        @change="form = {...form, ...$event}"
        @next="next" />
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
        <!-- Disabled: a newsletter is sent or scheduled by the choice of its Sending step, which the stepper does not hold -->
        <v-btn
          id="newsletterSendingButton"
          class="btn btn-primary"
          disabled>
          {{ $t('newsletters.button.schedule') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
import {emptyForm, toForm, toSave, hasRecipients, stepOfRefusal} from '../../js/NewsletterForm.js';

export default {
  data: () => ({
    drawer: false,
    loading: false,
    saving: false,
    adding: false,
    uses: 0,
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
      return hasRecipients(this.form);
    },
  },
  created() {
    // By newsletter id: settled once every save of that newsletter sent so far is answered, whichever
    // use of the drawer sent it
    this.saves = {};
  },
  methods: {
    // The read waits for the saves of that newsletter still running: closed during a save and opened
    // again on the same newsletter, the drawer never shows it as it was before that save
    open(newsletterId) {
      this.reset();
      const use = this.uses;
      this.newsletterId = newsletterId || null;
      this.adding = !newsletterId;
      this.$refs.drawer.open();
      this.step = 1;
      if (newsletterId) {
        this.loading = true;
        (this.saves[newsletterId] || Promise.resolve()).then(() => this.$newsletterService.getNewsletter(newsletterId))
          .then(newsletter => this.during(use, () => this.form = toForm(newsletter, this.$root.isAdministrator)))
          .catch(() => this.during(use, () => {
            this.alert(this.$t('newsletters.error'), 'error');
            this.$refs.drawer.close();
          }))
          .finally(() => this.during(use, () => this.loading = false));
      }
    },
    // Opening the drawer and closing it each start a new use of it
    reset() {
      this.uses++;
      this.form = emptyForm();
      this.errors = {};
      this.loading = false;
      this.saving = false;
      this.adding = false;
      this.newsletterId = null;
      this.step = 0;
    },
    // A step's Continue saves the newsletter, then opens the next step. Settings' Continue only opens
    // Recipients while the Recipients step cannot be saved: on a new newsletter, when the choice
    // lacks its groups or spaces, or when the email field holds a text that is not added: the
    // Recipients step's Continue adds it, or tells that it is no address
    next(step) {
      if (step === 1 && (!this.newsletterId || !this.recipientsValid)) {
        this.step = 2;
        return Promise.resolve();
      }
      return this.save().then(saved => {
        if (saved) {
          this.step = step + 1;
        }
      });
    },
    // Runs what an answer changes only in the use of the drawer that asked for it: closed, or opened
    // on another newsletter, the drawer holds another form, which that answer must not write to
    during(use, change) {
      return use === this.uses && change();
    },
    // Resolves to whether the stepper now shows the newsletter as it was stored. Nothing is typed or
    // opened while it runs: the stepper is given `saving`, which disables its fields and its headers
    save() {
      if (!this.settingsValid || !this.recipientsValid || this.saving) {
        return Promise.resolve(false);
      }
      const use = this.uses;
      this.saving = true;
      this.errors = {};
      const id = this.newsletterId;
      const save = this.$newsletterService.saveNewsletter(id, toSave(this.form));
      if (id) {
        const answered = save.then(() => null, () => null);
        this.saves[id] = (this.saves[id] || Promise.resolve()).then(() => answered);
      }
      return save
        .then(newsletter => {
          this.alert(this.$t('newsletters.saved'), 'success');
          this.$emit('saved');
          return this.during(use, () => {
            this.newsletterId = newsletter.id;
            this.form = toForm(newsletter, this.$root.isAdministrator);
            return true;
          });
        })
        .catch(error => {
          if (use === this.uses) {
            this.showRefusal(error.message);
          } else {
            this.alert(this.$t('newsletters.error'), 'error');
          }
          return false;
        })
        .finally(() => this.during(use, () => this.saving = false));
    },
    showRefusal(code) {
      const step = stepOfRefusal(code);
      if (step) {
        this.errors = {[code]: this.$t(code)};
        this.step = step;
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
