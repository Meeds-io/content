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
  <div>
    <newsletter-delete-dialog
      ref="newsletterDialog"
      :name="name"
      @dialog-opened="returnFocusToMenu('newsletterDialog')"
      @dialog-closed="closed"
      @confirm="deleteNewsletter" />
    <exo-confirm-dialog
      ref="campaignDialog"
      :title="$t('newsletters.campaign.delete.title')"
      :message="campaignMessage"
      :ok-label="$t('newsletters.delete.confirm')"
      :cancel-label="$t('newsletters.delete.cancel')"
      content-class="newsletterDeleteCampaignDialog"
      @dialog-opened="returnFocusToMenu('campaignDialog')"
      @dialog-closed="closed"
      @ok="deleteCampaign" />
  </div>
</template>
<script>
import {campaignRefusalKey, escapeHtml, toLocalTime} from '../js/NewsletterForm.js';

// What a manager deletes from the list: a newsletter, from its row under Scheduled or Drafts, with the
// campaigns it has sent when they ask for it; or a sent campaign, from its row under Published. Each
// asks first. Whatever the answer of the deletion, the list is read again.
export default {
  data: () => ({
    // The row deleted: a newsletter, or a sent campaign
    row: null,
    // While a deletion is not answered, another one is not asked
    deleting: false,
    // Whether the dialog opened last still waits for its answer: one opening sends one deletion at
    // most, and none once it is closed, whatever is clicked while the dialog fades
    asked: false,
    dateFormat: {year: 'numeric', month: 'short', day: 'numeric'},
  }),
  computed: {
    name() {
      return this.row?.name || '';
    },
    // The campaign's day, as the list writes it
    campaignDay() {
      const date = this.row?.date;
      return date ? this.$dateUtil.formatDateObjectToDisplay(new Date(toLocalTime(date)), this.dateFormat, eXo.env.portal.language) : '';
    },
    // exo-confirm-dialog renders its message as HTML: the name is text
    campaignMessage() {
      return this.$t('newsletters.campaign.delete.message', {0: escapeHtml(this.campaignDay), 1: escapeHtml(this.name)});
    },
  },
  methods: {
    confirmNewsletter(newsletter) {
      if (!this.deleting) {
        this.row = newsletter;
        this.asked = true;
        this.$refs.newsletterDialog.open();
      }
    },
    confirmCampaign(campaign) {
      if (!this.deleting) {
        this.row = campaign;
        this.asked = true;
        this.$refs.campaignDialog.open();
      }
    },
    deleteNewsletter(deleteCampaigns) {
      if (!this.asked) {
        return Promise.resolve();
      }
      this.asked = false;
      const name = this.name;
      this.deleting = true;
      return this.$newsletterService.deleteNewsletter(this.row.id, deleteCampaigns)
        .then(() => this.deleted(this.$t('newsletters.deleted', {0: name}), 'success'))
        .catch(() => this.deleted(this.$t('newsletters.error'), 'error'));
    },
    deleteCampaign() {
      if (!this.asked) {
        return Promise.resolve();
      }
      this.asked = false;
      const name = this.name;
      const day = this.campaignDay;
      this.deleting = true;
      return this.$newsletterService.deleteCampaign(this.row.id)
        .then(() => this.deleted(this.$t('newsletters.campaign.deleted', {0: day, 1: name}), 'success'))
        .catch(error => this.deleted(this.$t(campaignRefusalKey(error?.message)), 'error'));
    },
    // Cancelled, or confirmed already: a confirmation clicked while the dialog fades deletes nothing
    closed() {
      this.asked = false;
    },
    deleted(message, type) {
      this.deleting = false;
      document.dispatchEvent(new CustomEvent('alert-message', {detail: {alertType: type, alertMessage: message}}));
      this.$emit('deleted');
    },
    // Closed without deleting, a dialog gives the focus back to the options button of its row
    returnFocusToMenu(dialog) {
      this.$refs[dialog].returnFocusTo(document.querySelector(`#newsletterMenuButton${this.row?.id}`));
    },
  },
};
</script>
