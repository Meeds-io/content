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
  <div class="activity-list-content-settings mt-4">
    <div class="text-header mb-2">{{ $t('activityList.settings.content') }}</div>
    <div :id="`activityListTypeLabel${$root.applicationId}`" class="font-weight-bold">{{ $t('activityList.settings.type') }}</div>
    <v-radio-group
      :value="value.type"
      :aria-labelledby="`activityListTypeLabel${$root.applicationId}`"
      class="mt-1 mb-2"
      hide-details
      @change="update('type', $event)">
      <v-radio
        v-for="type in types"
        :key="type"
        :value="type"
        :label="$t(`activityList.settings.type.${type}`)"
        :class="`activity-list-type-${type.toLowerCase()}`" />
    </v-radio-group>
    <activity-list-selector
      v-if="selected"
      :value="value.selections"
      @input="update('selections', $event)" />
    <template v-else>
      <div class="font-weight-bold mt-3 mb-1">{{ $t('activityList.settings.source') }}</div>
      <activity-list-source-suggester
        :value="value.sources"
        :targets="articles ? targets : []"
        :administrator="$root.administrator"
        @input="update('sources', $event)" />
      <div class="font-weight-bold mt-3">{{ $t('activityList.settings.category') }}</div>
      <v-checkbox
        :id="`activityListIncludeCategory${$root.applicationId}`"
        :input-value="value.includeEnabled"
        :label="$t('activityList.settings.includeCategory')"
        class="mt-1"
        hide-details
        @change="update('includeEnabled', !!$event)" />
      <content-list-category-picker
        v-if="value.includeEnabled"
        :value="value.includeCategories"
        class="activity-list-include-categories ms-8 mt-2"
        @input="update('includeCategories', $event)" />
      <v-checkbox
        :id="`activityListExcludeCategory${$root.applicationId}`"
        :input-value="value.excludeEnabled"
        :label="$t('activityList.settings.excludeCategory')"
        class="mt-2"
        hide-details
        @change="update('excludeEnabled', !!$event)" />
      <content-list-category-picker
        v-if="value.excludeEnabled"
        :value="value.excludeCategories"
        class="activity-list-exclude-categories ms-8 mt-2"
        @input="update('excludeCategories', $event)" />
      <div
        v-if="categoryInBothLists"
        class="activity-list-category-in-both-lists error--text mt-1"
        role="alert">
        {{ $t('activityList.settings.categoryInBothLists') }}
      </div>
      <div :id="`activityListPeriodLabel${$root.applicationId}`" class="font-weight-bold mt-3">{{ $t('activityList.settings.period') }}</div>
      <v-radio-group
        :value="value.period"
        :aria-labelledby="`activityListPeriodLabel${$root.applicationId}`"
        class="mt-1"
        hide-details
        row
        @change="update('period', $event)">
        <v-radio
          v-for="period in periods"
          :key="period"
          :value="period"
          :label="$t(`activityList.settings.period.${period}`)"
          :class="`activity-list-period-${period.toLowerCase()}`" />
      </v-radio-group>
      <div v-if="value.period === 'CUSTOM'" class="d-flex mt-2">
        <div class="flex-grow-1 me-2">
          <div>{{ $t('activityList.settings.periodFrom') }}</div>
          <date-picker
            :value="value.periodFrom"
            :max-value="value.periodTo"
            min-value="2000-01-01"
            class="activity-list-period-from"
            return-iso
            top
            @input="update('periodFrom', toDay($event))" />
        </div>
        <div class="flex-grow-1">
          <div>{{ $t('activityList.settings.periodTo') }}</div>
          <date-picker
            :value="value.periodTo"
            :min-value="value.periodFrom"
            max-value="2100-12-31"
            class="activity-list-period-to"
            return-iso
            top
            @input="update('periodTo', toDay($event))" />
        </div>
      </div>
    </template>
  </div>
</template>
<script>
export default {
  props: {
    value: {
      type: Object,
      default: null,
    },
    targets: {
      type: Array,
      default: () => [],
    },
  },
  data: () => ({
    types: ['ANY_ACTIVITY', 'POSTS', 'ARTICLES', 'SELECTED'],
    periods: ['WEEK', 'MONTH', 'QUARTER', 'CUSTOM'],
  }),
  computed: {
    selected() {
      return this.value.type === 'SELECTED';
    },
    articles() {
      return this.value.type === 'ARTICLES';
    },
    categoryInBothLists() {
      if (!this.value.includeEnabled || !this.value.excludeEnabled) {
        return false;
      }
      const excluded = this.value.excludeCategories.map(category => category.id);
      return this.value.includeCategories.some(category => excluded.includes(category.id));
    },
  },
  watch: {
    'value.type'(type) {
      this.resyncRadios('activity-list-type-', this.types, type);
    },
    'value.period'(period) {
      this.resyncRadios('activity-list-period-', this.periods, period);
    },
    'value.includeEnabled'(enabled) {
      this.resyncChecked('activityListIncludeCategory', enabled);
    },
    'value.excludeEnabled'(enabled) {
      this.resyncChecked('activityListExcludeCategory', enabled);
    },
  },
  methods: {
    resyncRadios(classPrefix, values, selected) {
      // The browser restores the native state of a radio whose click Vuetify
      // cancels: each radio of the group is set again once the click is over
      window.setTimeout(() => values.forEach(value => {
        const input = this.$el?.querySelector?.(`.${classPrefix}${value.toLowerCase()} input`);
        if (input) {
          input.checked = value === selected;
        }
      }));
    },
    resyncChecked(id, checked) {
      // The browser restores the native state of a checkbox whose click
      // Vuetify cancels: it is set again once the click is over
      window.setTimeout(() => {
        const input = document.getElementById(`${id}${this.$root.applicationId}`);
        if (input) {
          input.checked = !!checked;
        }
      });
    },
    update(field, fieldValue) {
      const form = {...this.value, [field]: fieldValue};
      if (field === 'type' && fieldValue !== 'ARTICLES') {
        // News targets are sources of articles only
        form.sources = form.sources.filter(source => source.type === 'space');
      }
      this.$emit('input', form);
    },
    toDay(value) {
      return value && String(value).substring(0, 10) || null;
    },
  },
};
</script>
