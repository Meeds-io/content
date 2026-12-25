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
  <div class="px-4 pb-4">
    <v-radio-group
      ref="choices"
      :disabled="saving"
      value="now"
      class="mt-0 pt-0"
      hide-details>
      <v-radio
        id="newsletterSendNow"
        :label="$t('newsletters.sending.now')"
        value="now" />
      <!-- Disabled: a newsletter has no schedule yet -->
      <v-radio
        id="newsletterSendOnSchedule"
        :label="$t('newsletters.sending.schedule')"
        value="schedule"
        disabled />
    </v-radio-group>
    <v-btn
      id="newsletterSendTestButton"
      :disabled="saving || !hasDesign"
      class="px-0 mt-2"
      color="primary"
      text
      @click="$emit('send-test')">
      <v-icon size="16" class="me-2">far fa-paper-plane</v-icon>
      {{ $t('newsletters.builder.sendTest') }}
    </v-btn>
  </div>
</template>
<script>
// The Sending step: when the newsletter is sent, and a test of it. A test shows the newsletter's design:
// there is none to send before a template is picked
export default {
  props: {
    hasDesign: {
      type: Boolean,
      default: false,
    },
    saving: {
      type: Boolean,
      default: false,
    },
  },
  mounted() {
    // v-radio-group names its radiogroup by a legend it renders only with a label: the step's header names it
    this.$refs.choices.$el.querySelector?.('[role="radiogroup"]')?.setAttribute('aria-labelledby', 'newsletterSendingStep');
  },
};
</script>
