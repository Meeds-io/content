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
    <v-btn
      id="newsletterBuilderSendTestButton"
      :disabled="!newsletterId"
      class="btn"
      @click="$refs.testDialog.open()">
      {{ $t('newsletters.builder.sendTest') }}
    </v-btn>
    <newsletter-test-dialog ref="testDialog" :newsletter-id="newsletterId" />
  </div>
</template>
<script>
import NewsletterTestDialog from '../../newsletters/components/NewsletterTestDialog.vue';

// Send a test in the page builder opened on a newsletter: the test shows the design as last saved, what
// a sending would show now, not the draft being edited
export default {
  components: {
    'newsletter-test-dialog': NewsletterTestDialog,
  },
  computed: {
    newsletterId() {
      return Number(new URLSearchParams(window.location.search).get('newsletterId')) || null;
    },
  },
};
</script>
