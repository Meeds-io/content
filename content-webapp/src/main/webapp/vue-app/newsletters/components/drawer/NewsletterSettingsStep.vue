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
    <div id="newsletterNameLabel" class="font-weight-bold mb-2">{{ $t('newsletters.settings.name') }}</div>
    <v-text-field
      id="newsletterNameInput"
      aria-labelledby="newsletterNameLabel"
      :value="name"
      :error-messages="errors['newsletter.invalidName'] || errors['newsletter.addressNotAvailable']"
      :disabled="saving"
      maxlength="200"
      class="pt-0 mt-0 mb-2"
      outlined
      dense
      @input="$emit('update:name', $event)" />
    <div id="newsletterEmailSubjectLabel" class="font-weight-bold mb-2">{{ $t('newsletters.settings.emailSubject') }}</div>
    <v-text-field
      id="newsletterEmailSubjectInput"
      aria-labelledby="newsletterEmailSubjectLabel"
      :value="emailSubject"
      :error-messages="errors['newsletter.invalidEmailSubject']"
      :disabled="saving"
      maxlength="250"
      class="pt-0 mt-0 mb-2"
      outlined
      dense
      @input="$emit('update:emailSubject', $event)" />
    <v-btn
      id="newsletterSettingsContinueButton"
      :disabled="!name?.trim() || !emailSubject?.trim() || saving"
      :loading="saving"
      class="btn btn-primary"
      @click="$emit('next')">
      {{ $t('newsletters.button.continue') }}
    </v-btn>
  </div>
</template>
<script>
export default {
  props: {
    name: {
      type: String,
      default: null,
    },
    emailSubject: {
      type: String,
      default: null,
    },
    errors: {
      type: Object,
      default: () => ({}),
    },
    saving: {
      type: Boolean,
      default: false,
    },
  },
};
</script>
