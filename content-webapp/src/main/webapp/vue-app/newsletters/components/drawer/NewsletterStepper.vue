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
  <v-stepper
    :value="step"
    class="ma-0 py-0 elevation-0"
    vertical
    flat
    @change="$emit('update:step', $event)">
    <newsletter-step-header
      id="newsletterSettingsStep"
      ref="header1"
      :step="1"
      :current="step"
      :editable="!saving">
      {{ $t('newsletters.step.settings') }}
    </newsletter-step-header>
    <v-stepper-content
      :step="1"
      :inert="step !== 1"
      class="pa-0 ma-0 no-border">
      <newsletter-settings-step
        :name="form.name"
        :email-subject="form.emailSubject"
        :errors="errors"
        :saving="saving"
        @update:name="$emit('change', {name: $event})"
        @update:emailSubject="$emit('change', {emailSubject: $event})"
        @next="$emit('next', 1)" />
    </v-stepper-content>
    <newsletter-step-header
      id="newsletterRecipientsStep"
      ref="header2"
      :step="2"
      :current="step"
      :editable="settingsValid && !saving">
      {{ $t('newsletters.step.recipients') }}
    </newsletter-step-header>
    <v-stepper-content
      :step="2"
      :inert="step !== 2"
      class="pa-0 ma-0 no-border">
      <newsletter-recipients-step
        :audience-type="form.audienceType"
        :audience="form.audience"
        :emails="form.emails"
        :errors="errors"
        :saving="saving"
        @update:audienceType="$emit('change', {audienceType: $event})"
        @update:audience="$emit('change', {audience: $event})"
        @update:emails="$emit('change', {emails: $event})"
        @update:emailPending="$emit('change', {emailPending: $event})"
        @next="$emit('next', 2)" />
    </v-stepper-content>
    <newsletter-step-header
      id="newsletterContentStep"
      ref="header3"
      :step="3"
      :current="step"
      :editable="created && !saving">
      {{ $t('newsletters.step.content') }}
    </newsletter-step-header>
    <v-stepper-content
      :step="3"
      :inert="step !== 3"
      class="pa-0 ma-0 no-border">
      <newsletter-content-step
        v-if="created"
        :template-id="design.templateId"
        :has-design="design.hasDesign"
        :default-template-id="design.defaultTemplateId"
        :saving="saving"
        :replace-asked="replaceAsked"
        :replace-asked-by-builder="replaceAskedByBuilder"
        :take-over-asked="takeOverAsked"
        :locked-by="lockedBy"
        :newsletter-name="form.name"
        @continue="$emit('continue-content', $event)"
        @replace="$emit('replace', $event)"
        @open-builder="$emit('open-builder', $event)"
        @take-over="$emit('take-over')" />
    </v-stepper-content>
    <newsletter-step-header
      id="newsletterSendingStep"
      ref="header4"
      :step="4"
      :current="step"
      :editable="created && !saving">
      {{ $t('newsletters.step.sending') }}
    </newsletter-step-header>
    <v-stepper-content
      :step="4"
      :inert="step !== 4"
      class="pa-0 ma-0 no-border">
      <newsletter-sending-step
        v-if="created"
        :sending="form.sending"
        :schedule="form.schedule"
        :time-zone="design.timeZone"
        :notice-minutes="design.noticeMinutes"
        :has-design="design.hasDesign"
        :saving="saving"
        @update:sending="$emit('change', {sending: $event})"
        @update:schedule="$emit('change', {schedule: $event})"
        @send-test="$emit('send-test')" />
    </v-stepper-content>
  </v-stepper>
</template>
<script>
// The four steps of a newsletter. It holds no value of its own: each field's change goes up as the
// part of the form it changes, one event per field, which its owner applies in the order they come.
// While a save runs, no step is opened and no field is changed: the steps disable theirs. A vertical
// stepper keeps the content of a closed step in the page, at no height: it is made inert, so that
// neither the Tab key nor a screen reader reaches its fields
export default {
  props: {
    step: {
      type: Number,
      default: 0,
    },
    form: {
      type: Object,
      required: true,
    },
    errors: {
      type: Object,
      default: () => ({}),
    },
    // What the stored newsletter tells of its design: the template it was made from, whether it has
    // one, and the template preselected while it has none
    design: {
      type: Object,
      default: () => ({}),
    },
    saving: {
      type: Boolean,
      default: false,
    },
    settingsValid: {
      type: Boolean,
      default: false,
    },
    // Counts the times the Content step is asked to confirm that the newsletter's design is replaced
    replaceAsked: {
      type: Number,
      default: 0,
    },
    // Whether the last replace confirmation was asked by "Open the page builder"
    replaceAskedByBuilder: {
      type: Boolean,
      default: false,
    },
    // Counts the times the Content step is asked to confirm taking over from the manager editing the design
    takeOverAsked: {
      type: Number,
      default: 0,
    },
    lockedBy: {
      type: String,
      default: null,
    },
    // Whether the newsletter exists: its Content and Sending steps are opened once it does
    created: {
      type: Boolean,
      default: false,
    },
  },
  methods: {
    // Gives the focus to the header of the open step
    focusOpenStep() {
      this.$refs[`header${this.step}`]?.$el?.focus();
    },
  },
};
</script>
