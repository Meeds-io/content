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
    content-class="uiPopup layout-drawer newsletterDeleteDialog"
    width="400px"
    max-width="100vw">
    <v-card
      id="newsletterDeleteDialog"
      ref="card"
      class="elevation-12 transparent"
      role="alertdialog"
      aria-modal="true"
      aria-labelledby="newsletterDeleteTitle"
      aria-describedby="newsletterDeleteMessage">
      <div class="ignore-vuetify-classes popupHeader ClearFix layout-drawer">
        <button
          id="newsletterDeleteCloseButton"
          :aria-label="$t('label.close')"
          type="button"
          class="uiIconClose pull-right no-border pa-0 transparent clickable"
          @click="dialog = false"></button>
        <span id="newsletterDeleteTitle" class="ignore-vuetify-classes text-title">{{ $t('newsletters.delete.title') }}</span>
      </div>
      <v-card-text id="newsletterDeleteMessage" class="pb-0">{{ $t('newsletters.delete.message', {0: name}) }}</v-card-text>
      <v-card-text class="py-0">
        <v-checkbox
          id="newsletterDeleteCampaigns"
          ref="campaigns"
          v-model="deleteCampaigns"
          :label="$t('newsletters.delete.campaigns')"
          class="mt-2"
          hide-details />
      </v-card-text>
      <v-card-actions>
        <v-spacer />
        <button
          id="newsletterDeleteConfirmButton"
          type="button"
          class="ignore-vuetify-classes btn btn-primary me-2"
          @click="confirm">
          {{ $t('newsletters.delete.confirm') }}
        </button>
        <button
          id="newsletterDeleteCancelButton"
          ref="cancelButton"
          type="button"
          class="ignore-vuetify-classes btn ms-2"
          @click="dialog = false">
          {{ $t('newsletters.delete.cancel') }}
        </button>
        <v-spacer />
      </v-card-actions>
    </v-card>
  </v-dialog>
</template>
<script>
// Asks before a newsletter is deleted, and whether the campaigns it has sent are deleted with it: a box
// that exo-confirm-dialog, which has no slot, cannot hold. It looks as that dialog does and shares its
// focus contract ($dialogFocus). The box is unchecked at each opening.
export default {
  props: {
    // The newsletter's name, as text
    name: {
      type: String,
      default: '',
    },
  },
  data: () => ({
    dialog: false,
    deleteCampaigns: false,
    confirmed: false,
  }),
  watch: {
    dialog() {
      if (this.dialog) {
        this.dialogFocus.open();
        this.$emit('dialog-opened');
        document.dispatchEvent(new CustomEvent('modalOpened'));
      } else {
        this.dialogFocus.close({confirmed: this.confirmed});
        this.$emit('dialog-closed');
        document.dispatchEvent(new CustomEvent('modalClosed'));
      }
    },
    // A screen reader reads the box's native state, which the browser puts back after a click that
    // Vuetify cancels: it is set once that click is over
    deleteCampaigns() {
      window.setTimeout(() => {
        const input = this.$refs.campaigns?.$el?.querySelector('input');
        if (input) {
          input.checked = this.deleteCampaigns;
        }
      }, 0);
    },
  },
  created() {
    this.dialogFocus = this.$dialogFocus.create({
      content: () => this.$refs.dialog?.$refs?.content || this.$refs.card?.$el,
      defaultButton: () => this.$refs.cancelButton,
    });
  },
  beforeDestroy() {
    this.dialogFocus.destroy();
  },
  methods: {
    open() {
      this.dialogFocus.capture();
      this.deleteCampaigns = false;
      this.confirmed = false;
      this.dialog = true;
    },
    // A dialog that is closing confirms nothing more
    confirm() {
      if (!this.dialog) {
        return;
      }
      this.confirmed = true;
      this.$emit('confirm', this.deleteCampaigns);
      this.dialog = false;
    },
    // Once closed, the dialog gives the focus to this element instead of the control that opened it
    returnFocusTo(element) {
      this.dialogFocus.returnFocusTo(element);
    },
  },
};
</script>
