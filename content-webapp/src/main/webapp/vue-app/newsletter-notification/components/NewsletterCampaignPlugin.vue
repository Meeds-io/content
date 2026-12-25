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
    url-target="_blank"
    class="newsletterCampaignNotification">
    <template #avatar>
      <v-icon size="24" color="primary">fa-envelope-open-text</v-icon>
    </template>
  </user-notification-template>
</template>
<script>
import {escapeHtml} from '../../newsletters/js/NewsletterForm.js';

export default {
  props: {
    notification: {
      type: Object,
      default: null,
    },
  },
  computed: {
    // The template renders its message as HTML: the name is text
    message() {
      return this.$t('newsletter.notification.campaign', {
        0: `<span class="font-weight-bold">${escapeHtml(this.notification?.parameters?.NEWSLETTER_NAME || '')}</span>`,
      });
    },
    url() {
      return this.notification?.parameters?.CAMPAIGN_PATH;
    },
  },
};
</script>
