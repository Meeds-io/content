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
    <div :id="`${id}Label`" class="font-weight-bold mb-2">{{ $t('newsletters.emails.label') }}</div>
    <v-text-field
      :id="`${id}Input`"
      :aria-labelledby="`${id}Label`"
      :value="typed"
      :disabled="disabled"
      :placeholder="(!inside || !value.length) && $t('newsletters.emails.placeholder') || ''"
      :error-messages="invalid && $t('newsletters.emails.invalid') || error"
      class="pt-0 mt-0"
      outlined
      dense
      @input="type"
      @keydown.enter.prevent="add">
      <template v-if="inside && value.length" #prepend-inner>
        <div class="d-flex flex-wrap">
          <v-chip
            v-for="address in value"
            :key="address.toLowerCase()"
            class="newsletterEmailChip me-2 mb-1"
            small>
            <span class="text-truncate">{{ address }}</span>
            <v-btn
              :aria-label="$t('newsletters.emails.remove', {0: address})"
              :title="$t('newsletters.emails.remove', {0: address})"
              :disabled="disabled"
              class="newsletterEmailChipRemove ms-1 me-n1"
              x-small
              icon
              @click="$emit('input', value.filter(item => item !== address))">
              <v-icon size="12">fa-times</v-icon>
            </v-btn>
          </v-chip>
        </div>
      </template>
    </v-text-field>
    <div v-if="!inside" class="d-flex flex-wrap">
      <v-chip
        v-for="address in value"
        :key="address.toLowerCase()"
        class="newsletterEmailChip me-2 mb-2"
        small>
        <span class="text-truncate">{{ address }}</span>
        <v-btn
          :aria-label="$t('newsletters.emails.remove', {0: address})"
          :title="$t('newsletters.emails.remove', {0: address})"
          :disabled="disabled"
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
    // Starts the ids of its field and label: the page may hold two of them
    id: {
      type: String,
      default: 'newsletterEmails',
    },
    value: {
      type: Array,
      default: () => [],
    },
    // Whether the addresses are shown inside the field, else below it
    inside: {
      type: Boolean,
      default: false,
    },
    error: {
      type: String,
      default: null,
    },
    disabled: {
      type: Boolean,
      default: false,
    },
  },
  data: () => ({
    typed: '',
    // Whether the field shows its message: a text that is no address was to be added
    invalid: false,
    // Whether the field holds a text that is not added, as last told to its owner
    pending: false,
  }),
  methods: {
    type(text) {
      this.typed = text;
      this.invalid = false;
      this.tell();
    },
    // Adds what is typed: at Enter, and when its step calls it before a save. Returns whether nothing
    // is left typed: a text that is no address stays, with the message. Losing the focus adds nothing:
    // a chip drawn while a button below is being pressed would move that button from under the pointer
    add() {
      const address = this.typed?.trim();
      if (address && !this.isAddress(address)) {
        this.invalid = true;
        this.tell();
        return false;
      }
      if (address && !this.value.some(item => item.toLowerCase() === address.toLowerCase())) {
        this.$emit('input', [...this.value, address]);
      }
      this.typed = '';
      this.tell();
      return true;
    },
    isAddress(text) {
      return text.length <= MAX_LENGTH && ASCII.test(text) && this.$utils.isValidEmail(text);
    },
    // Tells the owner when the field starts or stops holding a text that is not added
    tell() {
      const pending = !!this.typed?.trim();
      if (pending !== this.pending) {
        this.pending = pending;
        this.$emit('pending', pending);
      }
    },
  },
};
</script>
