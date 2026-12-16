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
    <div id="newsletterEmailsLabel" class="font-weight-bold mb-2">{{ $t('newsletters.emails.label') }}</div>
    <v-text-field
      id="newsletterEmailsInput"
      aria-labelledby="newsletterEmailsLabel"
      v-model="typed"
      :placeholder="$t('newsletters.emails.placeholder')"
      :error-messages="invalid && $t('newsletters.emails.invalid') || error"
      class="pt-0 mt-0"
      outlined
      dense
      @input="invalid = false"
      @keydown.enter.prevent="add" />
    <div class="d-flex flex-wrap">
      <v-chip
        v-for="address in value"
        :key="address.toLowerCase()"
        class="newsletterEmailChip me-2 mb-2"
        small>
        <span class="text-truncate">{{ address }}</span>
        <v-btn
          :aria-label="$t('newsletters.emails.remove', {0: address})"
          :title="$t('newsletters.emails.remove', {0: address})"
          class="newsletterEmailChipRemove ms-1 me-n1"
          x-small
          icon
          @click="$emit('input', value.filter(item => item !== address))">
          <v-icon size="12">fa-times</v-icon>
        </v-btn>
      </v-chip>
    </div>
  </div>
</template>
<script>
// The server's rule, but its parser: one address, 254 characters, ASCII
const MAX_LENGTH = 254;
const ASCII = /^[\x21-\x7e]+$/;

export default {
  props: {
    value: {
      type: Array,
      default: () => [],
    },
    error: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    typed: '',
    invalid: false,
  }),
  methods: {
    add() {
      const address = this.typed?.trim();
      if (!address) {
        return;
      }
      if (address.length > MAX_LENGTH || !ASCII.test(address) || !this.$utils.isValidEmail(address)) {
        this.invalid = true;
        return;
      }
      if (!this.value.some(item => item.toLowerCase() === address.toLowerCase())) {
        this.$emit('input', [...this.value, address]);
      }
      this.typed = '';
    },
  },
};
</script>
