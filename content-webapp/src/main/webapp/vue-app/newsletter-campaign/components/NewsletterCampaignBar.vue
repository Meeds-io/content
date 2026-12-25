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
  <nav
    :aria-label="$t('newsletters.campaign.browse')"
    class="newsletterCampaignBar application-background-color border-bottom-color d-flex align-center justify-space-between px-4 py-2">
    <v-btn
      ref="previous"
      :disabled="!previous"
      :aria-label="previous ? $t('newsletters.campaign.previousOf', {0: label(previous)}) : $t('newsletters.campaign.previous')"
      class="newsletterCampaignPrevious px-2"
      text
      @click="$emit('open', previous.day)">
      <v-icon size="16" class="me-2">{{ $vuetify.rtl ? 'fa-chevron-right' : 'fa-chevron-left' }}</v-icon>
      <span class="d-none d-sm-inline">{{ $t('newsletters.campaign.previous') }}</span>
    </v-btn>
    <div class="d-flex flex-wrap align-center justify-center flex-grow-1 mx-2">
      <span class="newsletterCampaignPosition text-body font-weight-bold text-break me-3" aria-live="polite">
        {{ $t('newsletters.campaign.position', {0: newsletterName, 1: position, 2: campaigns.length}) }}
      </span>
      <select
        ref="date"
        :value="day"
        :aria-label="$t('newsletters.campaign.date')"
        class="newsletterCampaignDate ignore-vuetify-classes width-auto my-1"
        @change="$emit('open', $event.target.value)">
        <option
          v-for="campaign in campaigns"
          :key="campaign.day"
          :value="campaign.day">
          {{ label(campaign) }}
        </option>
      </select>
    </div>
    <v-btn
      ref="next"
      :disabled="!next"
      :aria-label="next ? $t('newsletters.campaign.nextOf', {0: label(next)}) : $t('newsletters.campaign.next')"
      class="newsletterCampaignNext px-2"
      text
      @click="$emit('open', next.day)">
      <span class="d-none d-sm-inline">{{ $t('newsletters.campaign.next') }}</span>
      <v-icon size="16" class="ms-2">{{ $vuetify.rtl ? 'fa-chevron-left' : 'fa-chevron-right' }}</v-icon>
    </v-btn>
  </nav>
</template>
<script>
import {toLocalTime} from '../../newsletters/js/NewsletterForm.js';

export default {
  props: {
    newsletterName: {
      type: String,
      default: null,
    },
    // The ones the user reads, newest first
    campaigns: {
      type: Array,
      default: () => [],
    },
    // What names the one that is read
    day: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    dateFormat: {year: 'numeric', month: 'short', day: 'numeric'},
  }),
  computed: {
    index() {
      return this.campaigns.findIndex(campaign => campaign.day === this.day);
    },
    position() {
      return this.campaigns.length - this.index;
    },
    previous() {
      return this.campaigns[this.index + 1] || null;
    },
    next() {
      return this.campaigns[this.index - 1] || null;
    },
  },
  watch: {
    // A button that got disabled loses the focus: the list of dates takes it
    day() {
      const focused = [this.$refs.previous, this.$refs.next].some(button => button.$el === window.document.activeElement);
      this.$nextTick(() => {
        if (focused && (!this.previous || !this.next)) {
          this.$refs.date.focus();
        }
      });
    },
  },
  methods: {
    // The campaigns sent on one day are told apart by their rank
    label(campaign) {
      const date = this.$dateUtil.formatDateObjectToDisplay(new Date(toLocalTime(campaign.date)), this.dateFormat, eXo.env.portal.language);
      return campaign.suffix > 1 ? `${date} (${campaign.suffix})` : date;
    },
  },
};
</script>
