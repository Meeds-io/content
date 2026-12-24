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
  <exo-drawer
    id="newsletterFilterDrawer"
    ref="drawer"
    right>
    <template #title>
      {{ $t('newsletters.filter.title') }}
    </template>
    <template #content>
      <div class="pa-4">
        <div id="newsletterFilterStatusLabel" class="text-header mb-2">{{ $t('newsletters.filter.status') }}</div>
        <v-radio-group
          ref="statuses"
          v-model="status"
          class="mt-0 pt-0"
          hide-details>
          <v-radio
            v-for="choice in statuses"
            :id="`newsletterFilter${choice}`"
            :key="choice"
            :value="choice"
            :label="$t(`newsletters.filter.${choice}`)" />
        </v-radio-group>
      </div>
    </template>
    <template #footer>
      <div class="d-flex">
        <v-btn
          id="newsletterFilterResetButton"
          color="primary"
          text
          @click="status = 'PUBLISHED'">
          {{ $t('newsletters.filter.reset') }}
        </v-btn>
        <v-spacer />
        <v-btn
          id="newsletterFilterApplyButton"
          class="btn btn-primary"
          @click="apply">
          {{ $t('newsletters.filter.apply') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
export default {
  data: () => ({
    statuses: ['PUBLISHED', 'SCHEDULED', 'DRAFT'],
    status: 'PUBLISHED',
  }),
  watch: {
    // The native radio keeps the state it had before a click: ui-ux.md §3
    status() {
      window.setTimeout(() => this.statuses.forEach(choice => {
        const input = this.$refs.statuses?.$el?.querySelector?.(`#newsletterFilter${choice}`);
        if (input) {
          input.checked = choice === this.status;
        }
      }));
    },
  },
  methods: {
    open(status) {
      this.status = status;
      this.$refs.drawer.open();
      this.$nextTick(() => this.nameRadioGroup());
    },
    // v-radio-group names its radiogroup by a legend it renders only with a label: the title above names it
    nameRadioGroup() {
      this.$refs.statuses?.$el?.querySelector?.('[role="radiogroup"]')?.setAttribute('aria-labelledby', 'newsletterFilterStatusLabel');
    },
    apply() {
      this.$emit('apply', this.status);
      this.$refs.drawer.close();
    },
  },
};
</script>
