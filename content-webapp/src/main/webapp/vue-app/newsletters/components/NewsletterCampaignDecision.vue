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
    <exo-confirm-dialog
      ref="approveDialog"
      :title="$t('newsletters.send.title')"
      :message="approveMessage"
      :ok-label="$t('newsletters.send.confirm')"
      :cancel-label="$t('newsletters.button.cancel')"
      content-class="newsletterApproveDialog"
      @dialog-opened="returnFocusToMenu('approveDialog')"
      @ok="send" />
    <exo-confirm-dialog
      ref="cancelDialog"
      :title="$t('newsletters.campaign.cancel.title')"
      :message="cancelMessage"
      :ok-label="$t('newsletters.campaign.cancel.confirm')"
      :cancel-label="$t('newsletters.button.cancel')"
      content-class="newsletterCancelCampaignDialog"
      @dialog-opened="returnFocusToMenu('cancelDialog')"
      @ok="cancelCampaign" />
  </div>
</template>
<script>
import {campaignRefusalKey, escapeHtml, formatNumber, toLocalTime} from '../js/NewsletterForm.js';

// What a manager decides of the campaign of a row that waits for an approval: it is sent, or cancelled. An
// approval asks first only when the campaign's preparation found something to warn of; a cancellation
// always asks. Whatever the answer, the list is read again: the row no longer waits, or waits again.
export default {
  data: () => ({
    // The row decided of
    newsletter: null,
    recipientsCount: 0,
    warning: null,
    // Whether the audience the campaign was prepared for is Public, as its count answers
    publicAudience: false,
    // While a request of a decision is not answered, another one is not made
    deciding: false,
    dateFormat: {year: 'numeric', month: 'short', day: 'numeric'},
  }),
  computed: {
    // The dialogs render their message as HTML: the name is text
    name() {
      return escapeHtml(this.newsletter?.name || '');
    },
    // A campaign prepared for a Public audience with no email address is sent to no one: it is published,
    // as Send now says
    approveMessage() {
      let message;
      if (this.publicAudience && !this.recipientsCount) {
        message = this.$t('newsletters.send.publish', {0: this.name});
      } else if (this.recipientsCount === 1) {
        message = this.$t('newsletters.send.messageOne', {0: this.name});
      } else {
        message = this.$t('newsletters.send.message', {0: this.name, 1: formatNumber(this.recipientsCount)});
      }
      const warningKey = this.warning && `newsletters.send.warning.${this.warning}`;
      const warning = warningKey && this.$te(warningKey) ? this.$t(warningKey, {0: this.name}) : null;
      return [message, warning].filter(Boolean).join(' ');
    },
    // The day of the occurrence the campaign was made for, as the list writes a day
    campaignDay() {
      const date = this.newsletter?.waitingCampaign?.date;
      return date ? this.$dateUtil.formatDateObjectToDisplay(new Date(toLocalTime(date)), this.dateFormat, eXo.env.portal.language) : '';
    },
    cancelMessage() {
      return this.$t('newsletters.campaign.cancel.message', {0: escapeHtml(this.campaignDay), 1: this.name});
    },
  },
  methods: {
    // The campaign is sent at once unless its row says that its preparation found something to warn of:
    // its recipients are then counted, and its manager confirms with that number and the warning the
    // count answers, which is the campaign's of now
    approve(newsletter) {
      if (this.deciding) {
        return Promise.resolve();
      }
      this.newsletter = newsletter;
      if (!newsletter.waitingCampaign.warning) {
        return this.send();
      }
      this.deciding = true;
      return this.$newsletterService.countCampaignRecipients(newsletter.waitingCampaign.id)
        .then(recipients => {
          this.recipientsCount = recipients.count;
          this.warning = recipients.warning || null;
          this.publicAudience = !!recipients.publicAudience;
          this.deciding = false;
          this.$refs.approveDialog.open();
        })
        .catch(error => this.refused(error));
    },
    cancel(newsletter) {
      if (!this.deciding) {
        this.newsletter = newsletter;
        this.$refs.cancelDialog.open();
      }
    },
    send() {
      const name = this.newsletter.name;
      this.deciding = true;
      return this.$newsletterService.approveCampaign(this.newsletter.waitingCampaign.id)
        .then(() => this.decided(this.$t('newsletters.campaign.approved', {0: name}), 'success'))
        .catch(error => this.refused(error));
    },
    cancelCampaign() {
      const name = this.newsletter.name;
      const day = this.campaignDay;
      this.deciding = true;
      return this.$newsletterService.cancelCampaign(this.newsletter.waitingCampaign.id)
        .then(() => this.decided(this.$t('newsletters.campaign.cancelled', {0: day, 1: name}), 'success'))
        .catch(error => this.refused(error));
    },
    // A campaign prepared again is not an error of its approver's: it waits for them again
    refused(error) {
      const key = campaignRefusalKey(error?.message);
      this.decided(this.$t(key), key === 'newsletter.contentChanged' ? 'warning' : 'error');
    },
    decided(message, type) {
      this.deciding = false;
      document.dispatchEvent(new CustomEvent('alert-message', {detail: {alertType: type, alertMessage: message}}));
      this.$emit('decided');
    },
    // Closed without deciding, a dialog gives the focus back to the options button of its row
    returnFocusToMenu(dialog) {
      this.$refs[dialog].returnFocusTo(document.querySelector(`#newsletterMenuButton${this.newsletter?.id}`));
    },
  },
};
</script>
