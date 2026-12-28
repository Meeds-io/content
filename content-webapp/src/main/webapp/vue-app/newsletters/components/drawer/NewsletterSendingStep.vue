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
      :value="sending"
      :disabled="saving"
      class="mt-0 pt-0"
      hide-details
      @change="$emit('update:sending', $event)">
      <v-radio
        id="newsletterSendNow"
        :label="$t('newsletters.sending.now')"
        value="now" />
      <v-radio
        id="newsletterSendOnSchedule"
        :label="$t('newsletters.sending.schedule')"
        value="schedule" />
    </v-radio-group>
    <div
      v-if="scheduling"
      id="newsletterSchedule"
      class="ms-8 mt-2">
      <label for="newsletterScheduleFrequency" class="d-block mb-3">
        <span class="d-block font-weight-bold mb-1">{{ $t('newsletters.schedule.frequency') }}</span>
        <select
          id="newsletterScheduleFrequency"
          v-model="frequency"
          :disabled="saving"
          class="newsletterScheduleSelect ignore-vuetify-classes full-width my-0">
          <option
            v-for="option in frequencies"
            :key="option"
            :value="option">
            {{ $t(`newsletters.schedule.frequency.${option}`) }}
          </option>
        </select>
      </label>
      <div class="d-flex flex-wrap align-end mb-1">
        <label for="newsletterScheduleDay" class="d-block flex-grow-1 mb-2">
          <span class="d-block font-weight-bold mb-1">{{ $t('newsletters.schedule.day') }}</span>
          <select
            id="newsletterScheduleDay"
            v-model.number="day"
            :disabled="saving"
            class="newsletterScheduleSelect ignore-vuetify-classes full-width my-0">
            <option
              v-for="option in days"
              :key="option.value"
              :value="option.value">
              {{ option.text }}
            </option>
          </select>
        </label>
        <div class="mb-2">
          <!-- The shared time picker is a select of its own, with a margin before it: its name follows it -->
          <div id="newsletterScheduleTimeLabel" class="font-weight-bold ms-4 mb-1">
            {{ $t('newsletters.schedule.time') }}
          </div>
          <time-picker
            id="newsletterScheduleTime"
            :value="schedule.time"
            :disabled="saving"
            aria-labelledby="newsletterScheduleTimeLabel"
            @input="changeTime" />
        </div>
      </div>
      <div
        v-if="shortMonths"
        id="newsletterScheduleShortMonth"
        class="text-subtitle mb-3">
        {{ $t('newsletters.schedule.day.shortMonth') }}
      </div>
      <div
        v-if="timeZone"
        id="newsletterScheduleTimeZone"
        class="text-subtitle mb-3">
        {{ $t('newsletters.schedule.timeZone', {0: timeZone}) }}
      </div>
      <div id="newsletterScheduleModeLabel" class="font-weight-bold mb-1">
        {{ $t('newsletters.schedule.mode') }}
      </div>
      <v-radio-group
        ref="modes"
        :value="schedule.mode"
        :disabled="saving"
        class="mt-0 pt-0"
        hide-details
        @change="change({mode: $event})">
        <v-radio
          id="newsletterSendAutomatic"
          :label="$t('newsletters.schedule.mode.AUTOMATIC')"
          value="AUTOMATIC" />
        <v-radio
          id="newsletterSendAfterValidation"
          :label="$t('newsletters.schedule.mode.VALIDATION')"
          value="VALIDATION" />
      </v-radio-group>
      <p id="newsletterScheduleNotice" class="text-subtitle mt-3 mb-0">
        {{ notice }}
      </p>
    </div>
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
import {weekdayName} from '../../js/NewsletterForm.js';

// The Sending step: whether the newsletter is sent now or on a schedule, the schedule, and a test of it. It
// holds no value of its own: each change goes up as the whole schedule it gives. A schedule's time is read in
// the platform's time zone for newsletters, which the step names. A test shows the newsletter's design: there
// is none to send before a template is picked
export default {
  props: {
    sending: {
      type: String,
      default: 'now',
    },
    schedule: {
      type: Object,
      default: () => ({}),
    },
    timeZone: {
      type: String,
      default: null,
    },
    noticeMinutes: {
      type: Number,
      default: null,
    },
    hasDesign: {
      type: Boolean,
      default: false,
    },
    saving: {
      type: Boolean,
      default: false,
    },
  },
  data: () => ({
    frequencies: ['WEEKLY', 'MONTHLY'],
  }),
  computed: {
    scheduling() {
      return this.sending === 'schedule';
    },
    frequency: {
      get() {
        return this.schedule.frequency;
      },
      // A week has no day past its seventh: the schedule goes back to the day the step offers first
      set(frequency) {
        this.change({frequency, day: frequency === 'WEEKLY' && this.schedule.day > 7 ? 5 : this.schedule.day});
      },
    },
    day: {
      get() {
        return this.schedule.day;
      },
      set(day) {
        this.change({day});
      },
    },
    monthly() {
      return this.schedule.frequency === 'MONTHLY';
    },
    // Each week on a day of the week, or each month on a day of the month
    days() {
      return this.monthly
        ? Array.from({length: 31}, (_, index) => ({value: index + 1, text: String(index + 1)}))
        : [1, 2, 3, 4, 5, 6, 7].map(value => ({value, text: weekdayName(value, eXo.env.portal.language)}));
    },
    // The months that have no such day send the newsletter on their last one
    shortMonths() {
      return this.monthly && this.schedule.day > 28;
    },
    // The delay is the platform's: an hour unless its administrators set another
    notice() {
      return !this.noticeMinutes || this.noticeMinutes === 60
        ? this.$t('newsletters.schedule.noticeHour')
        : this.$t('newsletters.schedule.noticeMinutes', {0: this.noticeMinutes});
    },
  },
  watch: {
    sending() {
      this.syncChecked();
    },
    'schedule.mode'() {
      this.syncChecked();
    },
    // The schedule's fields are rendered once it is chosen: its group of modes is named then
    scheduling() {
      this.$nextTick(this.nameGroups);
    },
  },
  mounted() {
    this.nameGroups();
  },
  methods: {
    change(part) {
      this.$emit('update:schedule', {...this.schedule, ...part});
    },
    // The time picker tells its value as it is mounted too: only a change goes up
    changeTime(time) {
      if (time && time !== this.schedule.time) {
        this.change({time});
      }
    },
    // v-radio-group names its radiogroup by a legend it renders only with a label: the step's header names
    // the first one, the label above it the second
    nameGroups() {
      this.$refs.choices?.$el.querySelector?.('[role="radiogroup"]')?.setAttribute('aria-labelledby', 'newsletterSendingStep');
      this.$refs.modes?.$el.querySelector?.('[role="radiogroup"]')?.setAttribute('aria-labelledby', 'newsletterScheduleModeLabel');
    },
    // Vuetify cancels the click on a radio's input, and the browser then gives it back the checked state it had
    // before the click, which is the one a screen reader announces. Each input takes the state of its value
    // once the click is over: sooner, the browser undoes it
    syncChecked() {
      window.setTimeout(() => {
        const states = {
          newsletterSendNow: this.sending === 'now',
          newsletterSendOnSchedule: this.sending === 'schedule',
          newsletterSendAutomatic: this.schedule.mode === 'AUTOMATIC',
          newsletterSendAfterValidation: this.schedule.mode === 'VALIDATION',
        };
        Object.keys(states).forEach(id => {
          const input = this.$el?.querySelector?.(`#${id}`);
          if (input) {
            input.checked = states[id];
          }
        });
      });
    },
  },
};
</script>
