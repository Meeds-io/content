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
  <v-menu
    v-model="menu"
    content-class="newsletterItemMenuContent"
    offset-y
    left>
    <template #activator="{on, attrs}">
      <v-btn
        :id="`newsletterMenuButton${newsletter.id}`"
        :title="label"
        :aria-label="label"
        class="newsletterMenuButton"
        icon
        v-bind="attrs"
        v-on="on">
        <v-icon size="16">fas fa-ellipsis-v</v-icon>
      </v-btn>
    </template>
    <v-list dense>
      <v-list-item
        class="newsletterEditMenuItem px-3"
        dense
        @click="$emit('edit')">
        <v-list-item-icon class="me-2 justify-center">
          <v-icon size="14">fa-edit</v-icon>
        </v-list-item-icon>
        <v-list-item-title>{{ $t('newsletters.menu.edit') }}</v-list-item-title>
      </v-list-item>
      <v-list-item
        class="newsletterDeleteMenuItem px-3"
        dense
        @click="$emit('delete')">
        <v-list-item-icon class="me-2 justify-center">
          <v-icon size="14" class="error--text">fa-trash</v-icon>
        </v-list-item-icon>
        <v-list-item-title class="error--text">{{ $t('newsletters.menu.delete') }}</v-list-item-title>
      </v-list-item>
    </v-list>
  </v-menu>
</template>
<script>
export default {
  props: {
    newsletter: {
      type: Object,
      required: true,
    },
  },
  data: () => ({
    menu: false,
  }),
  computed: {
    label() {
      return this.$t('newsletters.menu.label', {0: this.newsletter.name});
    },
  },
};
</script>
