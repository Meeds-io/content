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
  <user-notification-template
    :notification="notification"
    :message="message"
    :url="url"
    class="newsletterManagerNotification">
    <template #avatar>
      <v-icon size="24" :color="skipped ? 'warning' : 'primary'">{{ skipped ? 'fa-calendar-times' : 'fa-calendar-check' }}</v-icon>
    </template>
  </user-notification-template>
</template>
<script>
import {escapeHtml, stepperUrl} from '../../newsletters/js/NewsletterForm.js';

// What a scheduled newsletter's managers are told of one of its occurrences: the one to come, with what they are
// warned of, or the one whose campaign is not sent, with its reason. It opens the newsletter's stepper on its content.
export default {
  props: {
    notification: {
      type: Object,
      default: null,
    },
  },
  data: () => ({
    dateFormat: {
      weekday: 'long',
      year: 'numeric',
      month: 'long',
      day: 'numeric',
      hour: 'numeric',
      minute: '2-digit',
      timeZoneName: 'short',
    },
    timeFormat: {
      hour: 'numeric',
      minute: '2-digit',
      timeZoneName: 'short',
    },
  }),
  computed: {
    parameters() {
      return this.notification?.parameters || {};
    },
    skipped() {
      return this.notification?.plugin === 'NewsletterSkippedPlugin';
    },
    // What the managers are warned of for an occurrence to come: its sentence names the time alone
    warning() {
      return !this.skipped && this.parameters.WARNING || null;
    },
    // The occurrence is an instant: it is shown in the reader's own time
    run() {
      const run = Number(this.parameters.RUN);
      const format = this.warning ? this.timeFormat : this.dateFormat;
      return Number.isFinite(run) && run > 0 ? new Intl.DateTimeFormat(eXo.env.portal.language, format).format(new Date(run)) : '';
    },
    messageKey() {
      if (this.skipped) {
        return this.parameters.REASON ? `newsletter.notification.skipped.${this.parameters.REASON}` : 'newsletter.notification.notice';
      }
      return this.warning ? `newsletter.notification.notice.${this.warning}` : 'newsletter.notification.notice';
    },
    // The template renders its message as HTML: the name is text
    message() {
      return this.$t(this.messageKey, {
        0: `<span class="font-weight-bold">${escapeHtml(this.parameters.NEWSLETTER_NAME || '')}</span>`,
        1: escapeHtml(this.run),
      });
    },
    url() {
      return this.parameters.NEWSLETTER_ID ? stepperUrl(this.parameters.NEWSLETTER_ID, 'content') : null;
    },
  },
};
</script>
