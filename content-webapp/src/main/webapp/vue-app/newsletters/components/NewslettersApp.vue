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
      <h2 class="text-title mt-0 mb-4">{{ $t('newsletters.title') }}</h2>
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
        :no-data-text="$t('newsletters.empty')"
        :item-class="() => 'newsletterRow'"
        :mobile-breakpoint="0"
        item-key="id"
        class="newslettersTable"
        disable-pagination
        disable-sort
        hide-default-footer>
        <template #[`item.name`]="{item}">
          <span class="font-weight-bold">{{ item.name }}</span>
        </template>
        <template #[`item.recipients`]="{item}">
          {{ recipientsLabel(item) }}
        </template>
        <template #[`item.sending`]>
          {{ $t('newsletters.sending.none') }}
        </template>
        <template #[`item.status`]="{item}">
          <v-chip
            class="newsletterStatus"
            small
            label>
            {{ $t(`newsletters.status.${item.status}`) }}
          </v-chip>
        </template>
        <template #[`item.actions`]="{item}">
          <newsletter-item-menu
            :newsletter="item"
            @edit="$refs.drawer.open(item.id)"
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
    <newsletter-drawer ref="drawer" @saved="load()" />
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
import {stepperOfUrl} from '../js/NewsletterForm.js';

export default {
  data: () => ({
    newsletters: [],
    hasMore: false,
    loading: false,
    pageSize: 20,
    loadSequence: 0,
    readCount: 0,
    toDelete: null,
  }),
  computed: {
    headers() {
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
      return this.toDelete && this.$t('newsletters.delete.message', {0: this.escape(this.toDelete.name)}) || '';
    },
  },
  mounted() {
    this.nameTable();
    this.load();
    this.openAskedStepper();
  },
  methods: {
    // A page address naming a newsletter opens its stepper on the step it names, as on the way back from
    // the page builder; the address then drops them, so that a reload opens nothing again
    openAskedStepper() {
      const asked = stepperOfUrl(window.location.search);
      if (asked) {
        window.history.replaceState(window.history.state, window.document.title, window.location.pathname);
        this.$refs.drawer.open(asked.newsletterId, asked.step);
      }
    },
    // Show more reads the rows that follow the ones read so far; anything else reads the first page
    // again. The rows are ordered by last change: when another manager changes the list between two
    // reads, a row read twice is shown once, and a row moved above the offset shows at the next reload.
    // An answer older than the last load started is dropped.
    load(more) {
      const sequence = ++this.loadSequence;
      this.loading = true;
      return this.$newsletterService.getNewsletters('DRAFT', more && this.readCount || 0, this.pageSize)
        .then(page => {
          if (sequence !== this.loadSequence) {
            return;
          }
          if (more) {
            const shown = new Set(this.newsletters.map(newsletter => newsletter.id));
            this.newsletters = this.newsletters.concat(page.newsletters.filter(newsletter => !shown.has(newsletter.id)));
            this.readCount += page.newsletters.length;
          } else {
            this.newsletters = page.newsletters;
            this.readCount = page.newsletters.length;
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
      if (item.audienceType === 'GROUPS' || item.audienceType === 'SPACES') {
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
    escape(text) {
      const element = document.createElement('div');
      element.textContent = text;
      return element.innerHTML;
    },
    alert(message, type) {
      document.dispatchEvent(new CustomEvent('alert-message', {detail: {alertType: type, alertMessage: message}}));
    },
  },
};
</script>
