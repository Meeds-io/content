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
  <v-app>
    <div class="newsletterCampaign full-width">
      <newsletter-campaign-bar
        v-if="campaign && campaign.campaigns.length > 1"
        :newsletter-name="campaign.newsletterName"
        :campaigns="campaign.campaigns"
        :day="campaign.day"
        @open="open" />
      <newsletter-campaign-frame
        v-if="campaign"
        :html="campaign.html"
        :newsletter-name="campaign.newsletterName" />
      <v-card
        v-else-if="missing || failed"
        class="newsletterCampaignMissing d-flex flex-column align-center justify-center pa-8"
        min-height="50vh"
        role="alert"
        flat>
        <v-icon size="60" color="primary">
          far fa-envelope-open
        </v-icon>
        <div class="text-title mt-6">
          {{ missing ? $t('newsletters.campaign.missing') : $t('newsletters.error') }}
        </div>
        <div v-if="missing" class="text-body mt-2">
          {{ $t('newsletters.campaign.missingHint') }}
        </div>
      </v-card>
    </div>
  </v-app>
</template>
<script>
import {getCampaign, parsePath, toCampaignPath} from '../js/NewsletterCampaignPage.js';

export default {
  data: () => ({
    campaign: null,
    missing: false,
    failed: false,
    loadSequence: 0,
  }),
  created() {
    window.addEventListener('popstate', this.load);
    this.load().finally(() => this.$root.$applicationLoaded());
  },
  beforeDestroy() {
    window.removeEventListener('popstate', this.load);
  },
  methods: {
    open(day) {
      window.history.pushState(null, window.document.title, toCampaignPath(window.location.pathname, day));
      return this.load();
    },
    // An answer that a later opening has overtaken is dropped
    load() {
      const sequence = ++this.loadSequence;
      const {address, day} = parsePath(window.location.pathname);
      return getCampaign(address, day)
        .then(campaign => this.show(sequence, campaign, false))
        .catch(() => this.show(sequence, null, true));
    },
    show(sequence, campaign, failed) {
      if (sequence === this.loadSequence) {
        this.campaign = campaign;
        this.failed = failed;
        this.missing = !campaign && !failed;
      }
    },
  },
};
</script>
