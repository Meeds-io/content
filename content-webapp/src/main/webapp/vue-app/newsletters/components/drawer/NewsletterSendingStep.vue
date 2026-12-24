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
  <div class="d-flex flex-wrap pt-2">
    <v-btn
      id="newsletterSendTestButton"
      :disabled="saving || !hasDesign"
      class="px-0"
      color="primary"
      text
      @click="$emit('send-test')">
      <v-icon size="16" class="me-2">far fa-paper-plane</v-icon>
      {{ $t('newsletters.builder.sendTest') }}
    </v-btn>
  </div>
</template>
<script>
// The Sending step. A test shows the newsletter's design: there is none to send before a template is picked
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
};
</script>
