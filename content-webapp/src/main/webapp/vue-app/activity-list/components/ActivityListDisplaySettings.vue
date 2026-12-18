<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2026 Meeds Association contact@meeds.io

 This program is free software; you can redistribute it and/or
 modify it under the terms of the GNU Lesser General Public
 License as published by the Free Software Foundation; either
 version 3 of the License, or (at your option) any later version.
 This program is distributed in the hope that it will be useful,
 but WITHOUT ANY WARRANTY; without even the implied warranty of
 MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 Lesser General Public License for more details.

 You should have received a copy of the GNU Lesser General Public License
 along with this program; if not, write to the Free Software Foundation,
 Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.

-->
<template>
  <div class="activity-list-display-settings">
    <div class="text-header mb-2">{{ $t('activityList.settings.display') }}</div>
    <div class="font-weight-bold mb-1">{{ $t('activityList.settings.header') }}</div>
    <div class="d-flex align-center">
      <span>{{ $t('activityList.settings.updateTitle') }}</span>
      <v-spacer />
      <v-switch
        :id="`activityListTitleSwitch${$root.applicationId}`"
        :aria-label="$t('activityList.settings.updateTitle')"
        :input-value="value.titleEnabled"
        hide-details
        class="ma-0 width-fit-content"
        @change="update('titleEnabled', $event)" />
    </div>
    <v-text-field
      v-if="value.titleEnabled"
      :id="`activityListTitleInput${$root.applicationId}`"
      :value="value.title"
      :placeholder="$t('activityList.settings.titlePlaceholder')"
      :aria-label="$t('activityList.settings.updateTitle')"
      maxlength="100"
      class="pt-0 mb-2"
      outlined
      dense
      hide-details
      @input="update('title', $event)" />
    <div class="font-weight-bold mt-3 mb-1">{{ $t('activityList.settings.listOptions') }}</div>
    <div class="d-flex align-center">
      <span :id="`activityListLimitLabel${$root.applicationId}`">{{ $t('activityList.settings.limit') }}</span>
      <v-spacer />
      <v-btn
        :disabled="value.limit <= 1"
        :aria-label="$t('activityList.settings.decreaseLimit')"
        class="activity-list-limit-decrease"
        icon
        small
        @click="update('limit', value.limit - 1)">
        <v-icon size="14">fas fa-minus</v-icon>
      </v-btn>
      <span
        class="activity-list-limit px-2"
        :aria-labelledby="`activityListLimitLabel${$root.applicationId}`"
        aria-live="polite">{{ value.limit }}</span>
      <v-btn
        :disabled="value.limit >= 20"
        :aria-label="$t('activityList.settings.increaseLimit')"
        class="activity-list-limit-increase"
        icon
        small
        @click="update('limit', value.limit + 1)">
        <v-icon size="14">fas fa-plus</v-icon>
      </v-btn>
    </div>
    <div class="d-flex align-center mt-2">
      <span>{{ $t('activityList.settings.seeAll') }}</span>
      <v-spacer />
      <v-switch
        :id="`activityListSeeAllSwitch${$root.applicationId}`"
        :aria-label="$t('activityList.settings.seeAll')"
        :input-value="value.seeAllEnabled"
        hide-details
        class="ma-0 width-fit-content"
        @change="update('seeAllEnabled', $event)" />
    </div>
    <v-text-field
      v-if="value.seeAllEnabled"
      :id="`activityListSeeAllUrl${$root.applicationId}`"
      :value="value.seeAllUrl"
      :placeholder="$t('activityList.settings.seeAllUrl')"
      :aria-label="$t('activityList.settings.seeAllUrl')"
      :error-messages="seeAllUrlError"
      maxlength="2000"
      class="pt-0 mb-2"
      outlined
      dense
      @input="update('seeAllUrl', $event)" />
    <div class="d-flex align-center mt-2">
      <span>{{ $t('activityList.settings.showNumbers') }}</span>
      <v-spacer />
      <v-switch
        :id="`activityListNumbersSwitch${$root.applicationId}`"
        :aria-label="$t('activityList.settings.showNumbers')"
        :input-value="value.showNumbers"
        hide-details
        class="ma-0 width-fit-content"
        @change="update('showNumbers', $event)" />
    </div>
  </div>
</template>
<script>
import {isUrl} from '../js/ActivityListUrl.js';

export default {
  props: {
    value: {
      type: Object,
      default: null,
    },
  },
  computed: {
    seeAllUrlError() {
      return this.value.seeAllUrl && !isUrl(this.value.seeAllUrl) ? [this.$t('activityList.settings.invalidUrl')] : [];
    },
  },
  watch: {
    'value.titleEnabled'(enabled) {
      this.resyncChecked('activityListTitleSwitch', enabled);
    },
    'value.seeAllEnabled'(enabled) {
      this.resyncChecked('activityListSeeAllSwitch', enabled);
    },
    'value.showNumbers'(enabled) {
      this.resyncChecked('activityListNumbersSwitch', enabled);
    },
  },
  methods: {
    resyncChecked(id, checked) {
      // The browser restores the native state of a switch whose click
      // Vuetify cancels: it is set again once the click is over
      window.setTimeout(() => {
        const input = document.getElementById(`${id}${this.$root.applicationId}`);
        if (input) {
          input.checked = !!checked;
        }
      });
    },
    update(field, fieldValue) {
      this.$emit('input', {...this.value, [field]: fieldValue});
    },
  },
};
</script>
