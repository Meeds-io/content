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
  <v-btn
    id="newsletterBuilderSaveButton"
    :loading="saving"
    :disabled="saving || !newsletterId || !opening"
    class="btn btn-primary"
    @click="save">
    {{ $t('newsletters.builder.save') }}
  </v-btn>
</template>
<script>
import {saveDesign} from '../../newsletters/js/NewsletterService.js';
import {stepperUrl} from '../../newsletters/js/NewsletterForm.js';

// Save in the page builder opened on a newsletter: the editor stores its draft as its own Save draft
// does, the newsletter's design is then saved from that stored draft, and the page goes back to the
// newsletter's stepper, on its Content step. A refused Save keeps the builder open and tells why
export default {
  data: () => ({
    saving: false,
  }),
  computed: {
    newsletterId() {
      return Number(new URLSearchParams(window.location.search).get('newsletterId')) || null;
    },
    // The opening the stepper was answered, which the design lock names
    opening() {
      return new URLSearchParams(window.location.search).get('opening');
    },
  },
  beforeDestroy() {
    this.stopListening();
  },
  methods: {
    save() {
      if (this.saving) {
        return;
      }
      this.saving = true;
      this.$root.$on('layout-draft-saved', this.saveDesign);
      this.$root.$on('layout-draft-save-error', this.draftNotSaved);
      this.$root.$emit('layout-save-draft');
    },
    saveDesign() {
      this.stopListening();
      return saveDesign(this.newsletterId, this.opening)
        // The button stays busy while the page leaves
        .then(() => window.location.assign(stepperUrl(this.newsletterId, 'content')))
        .catch(error => {
          this.saving = false;
          this.$root.$emit('alert-message', this.$t(this.refusalKey(error.message)), 'error');
        });
    },
    // The editor tells its own failure
    draftNotSaved() {
      this.stopListening();
      this.saving = false;
    },
    stopListening() {
      this.$root.$off('layout-draft-saved', this.saveDesign);
      this.$root.$off('layout-draft-save-error', this.draftNotSaved);
    },
    refusalKey(code) {
      switch (code) {
      case 'newsletter.invalidDesign':
        return code;
      case '409':
        return 'newsletters.builder.conflict';
      case '403':
        return 'newsletters.builder.notAllowed';
      case '503':
        return 'newsletters.builder.notReady';
      default:
        return 'newsletters.error';
      }
    },
  },
};
</script>
