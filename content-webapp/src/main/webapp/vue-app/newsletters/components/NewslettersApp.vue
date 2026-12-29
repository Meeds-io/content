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
    <v-card
      id="newslettersApp"
      class="card-border-radius pa-5"
      flat>
      <div class="d-flex align-center mb-4">
        <application-toolbar
          id="newslettersToolbar"
          :right-text-filter="{
            minCharacters: 0,
            placeholder: $t('newsletters.search'),
          }"
          :cone-button-aria-label="$t('newsletters.search')"
          class="flex-grow-1"
          height="36"
          no-text-truncate
          compact
          @filter-text-input-end-typing="search"
          @filter-expand="searching = $event">
          <template #left>
            <h2 class="text-title my-0 ms-n4">{{ $t('newsletters.title') }}</h2>
          </template>
        </application-toolbar>
        <v-btn
          v-if="$root.canCreate && !searching"
          id="newslettersFilterButton"
          :aria-label="filterLabel"
          :title="filterLabel"
          class="align-self-end width-auto ms-4 px-0"
          small
          text
          @click="$refs.filterDrawer.open(status)">
          <v-icon size="20" :class="filtered && 'primary--text' || 'icon-default-color'">fas fa-sliders-h</v-icon>
          <span v-if="filtered" class="primary--text ps-1">(1)</span>
        </v-btn>
      </div>
      <v-btn
        v-if="$root.canCreate"
        id="newslettersAddButton"
        class="btn btn-primary mb-4"
        @click="$refs.drawer.open()">
        <v-icon size="14" class="me-2">fa-plus</v-icon>
        <span class="text-none">{{ $t('newsletters.add') }}</span>
      </v-btn>
      <v-data-table
        id="newslettersTable"
        ref="table"
        :headers="headers"
        :items="newsletters"
        :loading="loading"
        :no-data-text="emptyText"
        :item-class="() => 'newsletterRow'"
        :mobile-breakpoint="0"
        item-key="id"
        class="newslettersTable"
        disable-pagination
        disable-sort
        hide-default-footer>
        <template #[`item.name`]="{item}">
          <div class="font-weight-bold py-2">{{ item.name }}</div>
        </template>
        <template #[`item.recipients`]="{item}">
          <div class="py-2">{{ recipientsLabel(item) }}</div>
        </template>
        <template #[`item.date`]="{item}">
          <date-format :value="toLocalTime(item.date)" :format="dateFormat" />
        </template>
        <template #[`item.campaignsCount`]="{item}">
          <a
            v-if="item.path || item.lastCampaignPath"
            :href="item.path || item.lastCampaignPath"
            :aria-label="campaignsLabel(item)"
            class="newsletterCampaignsLink">{{ formatNumber(item.campaignsCount) }}</a>
          <template v-else>{{ formatNumber(item.campaignsCount) }}</template>
        </template>
        <template #[`item.sending`]="{item}">
          <span class="newsletterSending">{{ sendingLabel(item) }}</span>
        </template>
        <template #[`item.status`]="{item}">
          <v-chip
            :color="statusColor(item)"
            :outlined="!!statusColor(item)"
            class="newsletterStatus"
            small
            label>
            {{ $t(`newsletters.status.${statusOf(item)}`) }}
          </v-chip>
        </template>
        <template #[`item.actions`]="{item}">
          <newsletter-item-menu
            :newsletter="item"
            @approve="$refs.campaignDecision.approve(item)"
            @cancel-campaign="$refs.campaignDecision.cancel(item)"
            @edit="$refs.drawer.open(item.newsletterId || item.id)"
            @copy-link="copyLink(item)"
            @delete="confirmDelete(item)" />
        </template>
      </v-data-table>
      <v-btn
        v-if="hasMore"
        id="newslettersShowMore"
        :loading="loading"
        :disabled="loading"
        class="loadMoreButton border-color elevation-0 mt-4"
        block
        @click="load(true)">
        {{ $t('newsletters.showMore') }}
      </v-btn>
    </v-card>
    <newsletter-drawer
      ref="drawer"
      @saved="load()"
      @sent="load()"
      @scheduled="showScheduled" />
    <newsletter-filter-drawer ref="filterDrawer" @apply="applyStatus" />
    <newsletter-campaign-decision ref="campaignDecision" @decided="load()" />
    <exo-confirm-dialog
      ref="deleteDialog"
      :title="$t('newsletters.delete.title')"
      :message="deleteMessage"
      :ok-label="$t('newsletters.delete.confirm')"
      :cancel-label="$t('newsletters.delete.cancel')"
      @ok="deleteNewsletter" />
  </v-app>
</template>
<script>
import {escapeHtml, formatNumber, scheduleLabel, stepperOfUrl, toLocalTime} from '../js/NewsletterForm.js';

export default {
  data: () => ({
    // The rows: sent campaigns under PUBLISHED, else newsletters
    newsletters: [],
    status: 'PUBLISHED',
    query: '',
    searching: false,
    dateFormat: {year: 'numeric', month: 'short', day: 'numeric'},
    hasMore: false,
    loading: false,
    pageSize: 20,
    loadSequence: 0,
    readCount: 0,
    toDelete: null,
  }),
  computed: {
    published() {
      return this.status === 'PUBLISHED';
    },
    filtered() {
      return !this.published;
    },
    filterLabel() {
      return this.filtered ? this.$t('newsletters.filter.applied', {0: this.$t(`newsletters.filter.${this.status}`)}) : this.$t('newsletters.filter.open');
    },
    emptyText() {
      if (this.loading) {
        return '';
      } else if (this.query) {
        return this.$t('newsletters.noResult');
      }
      return this.$t(this.published ? 'newsletters.published.empty' : 'newsletters.empty');
    },
    headers() {
      if (this.published) {
        return [
          {text: this.$t('newsletters.column.name'), value: 'name'},
          {text: this.$t('newsletters.column.sentOn'), value: 'date'},
          {text: this.$t('newsletters.column.recipients'), value: 'recipients'},
          {text: this.$t('newsletters.column.campaigns'), value: 'campaignsCount'},
          {text: this.$t('newsletters.column.actions'), value: 'actions', align: 'end', class: 'newslettersActionsHeader'},
        ];
      }
      return [
        {text: this.$t('newsletters.column.name'), value: 'name'},
        {text: this.$t('newsletters.column.recipients'), value: 'recipients'},
        {text: this.$t('newsletters.column.sending'), value: 'sending'},
        {text: this.$t('newsletters.column.campaigns'), value: 'campaignsCount'},
        {text: this.$t('newsletters.column.status'), value: 'status'},
        {text: this.$t('newsletters.column.actions'), value: 'actions', align: 'end', class: 'newslettersActionsHeader'},
      ];
    },
    deleteMessage() {
      // The dialog renders its message as HTML: the name is text
      return this.toDelete && this.$t('newsletters.delete.message', {0: escapeHtml(this.toDelete.name)}) || '';
    },
  },
  mounted() {
    this.nameTable();
    this.load();
    this.openAskedStepper();
  },
  methods: {
    formatNumber,
    toLocalTime,
    // A page address naming a newsletter opens its stepper on the step it names, as on the way back from
    // the page builder; the address then drops them, so that a reload opens nothing again
    openAskedStepper() {
      const asked = stepperOfUrl(window.location.search);
      if (asked) {
        window.history.replaceState(window.history.state, window.document.title, window.location.pathname);
        this.$refs.drawer.open(asked.newsletterId, asked.step);
      }
    },
    search(query) {
      const searched = query?.trim() || '';
      if (searched !== this.query) {
        this.query = searched;
        this.load();
      }
    },
    // The rows of two statuses have neither the same columns nor the same ids: none is shown under the other
    applyStatus(status) {
      if (status !== this.status) {
        this.status = status;
        this.newsletters = [];
        this.hasMore = false;
        this.load();
      }
    },
    read(offset) {
      return this.published
        ? this.$newsletterService.getCampaigns(this.query, offset, this.pageSize).then(page => ({rows: page.campaigns, hasMore: page.hasMore}))
        : this.$newsletterService.getNewsletters(this.status, this.query, offset, this.pageSize)
          .then(page => ({rows: page.newsletters, hasMore: page.hasMore}));
    },
    // Show more reads the rows that follow the ones read so far; anything else reads the first page
    // again. The rows are ordered by last change or sending: when another manager changes the list between two
    // reads, a row read twice is shown once, and a row moved above the offset shows at the next reload.
    // An answer older than the last load started is dropped.
    load(more) {
      const sequence = ++this.loadSequence;
      this.loading = true;
      return this.read(more && this.readCount || 0)
        .then(page => {
          if (sequence !== this.loadSequence) {
            return;
          }
          if (more) {
            const shown = new Set(this.newsletters.map(newsletter => newsletter.id));
            this.newsletters = this.newsletters.concat(page.rows.filter(newsletter => !shown.has(newsletter.id)));
            this.readCount += page.rows.length;
          } else {
            this.newsletters = page.rows;
            this.readCount = page.rows.length;
          }
          this.hasMore = page.hasMore;
        })
        .catch(() => sequence === this.loadSequence && this.alert(this.$t('newsletters.error'), 'error'))
        .finally(() => {
          if (sequence === this.loadSequence) {
            this.loading = false;
          }
        });
    },
    recipientsLabel(item) {
      let label;
      const listed = item.audienceType === 'GROUPS' || item.audienceType === 'SPACES';
      if (listed && !item.audience.length) {
        // None is left to name: each was deleted, or is hidden from the user
        label = this.$t(`newsletters.audience.${item.audienceType}`);
      } else if (listed) {
        label = this.$t(`newsletters.recipients.${item.audienceType}`, {0: item.audience.map(row => row.name || row.reference).join(', ')});
      } else {
        label = this.$t(`newsletters.recipients.${item.audienceType}`);
      }
      if (item.emailsCount === 1) {
        return this.$t('newsletters.recipients.withEmail', {0: label});
      } else if (item.emailsCount > 1) {
        return this.$t('newsletters.recipients.withEmails', {0: label, 1: item.emailsCount});
      }
      return label;
    },
    // A newsletter just scheduled is shown where it is listed from now on
    showScheduled() {
      if (this.status === 'SCHEDULED') {
        this.load();
      } else {
        this.applyStatus('SCHEDULED');
      }
    },
    // When a newsletter is sent: its schedule, read in the platform's time zone for newsletters
    sendingLabel(item) {
      return item.schedule
        ? scheduleLabel(item.schedule, eXo.env.portal.language, (key, params) => this.$t(key, params))
        : this.$t('newsletters.sending.none');
    },
    // A campaign that waits for an approval is what its managers have to act on: it comes before the
    // newsletter's own status
    statusOf(item) {
      return item.waiting ? 'WAITING' : item.status;
    },
    statusColor(item) {
      if (item.waiting) {
        return 'warning';
      }
      return item.status === 'SCHEDULED' ? 'info' : null;
    },
    // Its name says what the number opens: the campaign of a row's date or, for a newsletter, the one it
    // sent last
    campaignsLabel(item) {
      if (!item.path) {
        return this.$t('newsletters.campaigns.latestLabel', {0: item.name, 1: formatNumber(item.campaignsCount)});
      }
      return this.$t('newsletters.campaigns.label', {
        0: item.name,
        1: formatNumber(item.campaignsCount),
        2: this.$dateUtil.formatDateObjectToDisplay(new Date(toLocalTime(item.date)), this.dateFormat, eXo.env.portal.language),
      });
    },
    // The clipboard exists on a secure address only: on another one, the copy is told to have failed
    copyLink(item) {
      return Promise.resolve()
        .then(() => navigator.clipboard.writeText(`${window.location.origin}${item.path}`))
        .then(() => this.alert(this.$t('newsletters.linkCopied'), 'success'))
        .catch(() => this.alert(this.$t('newsletters.error'), 'error'));
    },
    confirmDelete(item) {
      this.toDelete = item;
      this.$refs.deleteDialog.open();
    },
    deleteNewsletter() {
      const newsletter = this.toDelete;
      return this.$newsletterService.deleteNewsletter(newsletter.id)
        .then(() => this.alert(this.$t('newsletters.deleted', {0: newsletter.name}), 'success'))
        .catch(() => this.alert(this.$t('newsletters.error'), 'error'))
        .finally(() => this.load());
    },
    // The table's name goes on its <table>: v-data-table puts its own attributes on a wrapper
    nameTable() {
      this.$refs.table?.$el?.querySelector?.('table')?.setAttribute('aria-label', this.$t('newsletters.title'));
    },
    alert(message, type) {
      document.dispatchEvent(new CustomEvent('alert-message', {detail: {alertType: type, alertMessage: message}}));
    },
  },
};
</script>
