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
    <p class="text-subtitle mb-4">
      {{ $t('newsletters.content.description') }}
    </p>
    <div id="newsletterTemplatesLabel" class="text-body font-weight-bold mb-2">
      {{ $t('newsletters.content.template') }}
    </div>
    <v-progress-linear
      v-if="loading"
      color="primary"
      class="mb-2"
      indeterminate />
    <p
      v-else-if="!templates.length"
      id="newsletterTemplatesEmpty"
      class="text-subtitle">
      {{ $t('newsletters.content.noTemplate') }}
    </p>
    <div
      v-else
      id="newsletterTemplates"
      role="radiogroup"
      aria-labelledby="newsletterTemplatesLabel"
      class="d-flex flex-wrap">
      <!-- Dimmed by the card's class while a save runs, never by its `disabled` property: a card that
           stops being clickable writes its own tabindex over the group's when it is clickable again,
           and every card then takes the Tab key -->
      <v-card
        v-for="template in templates"
        :id="`newsletterTemplate${template.id}`"
        :key="template.id"
        :aria-label="template.name"
        :aria-checked="String(template.id === selectedId)"
        :aria-disabled="String(saving)"
        :tabindex="template.id === focusableId ? 0 : -1"
        :class="[
          template.id === selectedId && 'primary-border-color newsletterTemplateSelected' || 'border-color',
          saving && 'v-card--disabled',
        ]"
        role="radio"
        tag="button"
        type="button"
        width="170"
        class="newsletterTemplateItem d-flex flex-column pa-3 me-3 mb-3 text-start"
        outlined
        flat
        @click="select(template.id)"
        @keydown="moveSelection">
        <span class="text-body text-truncate mb-2">{{ template.name }}</span>
        <v-img
          :src="illustrationSrc(template)"
          height="90"
          width="100%"
          class="border-color"
          aria-hidden="true"
          contain />
      </v-card>
    </div>
    <p class="text-subtitle mt-1 mb-4">
      {{ $t('newsletters.content.templatesHelp') }}
    </p>
    <div class="d-flex flex-wrap">
      <v-btn
        id="newsletterOpenBuilderButton"
        :disabled="loading || saving || (!hasDesign && !selectedId)"
        class="btn me-2 mb-2"
        outlined
        @click="$emit('open-builder', selectedId)">
        {{ $t('newsletters.content.openBuilder') }}
      </v-btn>
      <v-btn
        id="newsletterContentContinueButton"
        :disabled="loading || saving || (!hasDesign && !selectedId)"
        :loading="saving"
        class="btn btn-primary mb-2"
        @click="continueStep">
        {{ $t('newsletters.button.continue') }}
      </v-btn>
    </div>
    <exo-confirm-dialog
      ref="replaceDialog"
      :title="$t('newsletters.content.replace.title')"
      :message="$t('newsletters.content.replace.message')"
      :ok-label="$t('newsletters.content.replace.confirm')"
      :cancel-label="$t('newsletters.button.cancel')"
      content-class="newsletterReplaceDesignDialog"
      @dialog-opened="returnFocusToAsker"
      @ok="$emit('replace', selectedId)" />
    <exo-confirm-dialog
      ref="takeOverDialog"
      :title="$t('newsletters.content.takeOver.title')"
      :message="takeOverMessage"
      :ok-label="$t('newsletters.content.takeOver.confirm')"
      :cancel-label="$t('newsletters.button.cancel')"
      content-class="newsletterTakeOverDialog"
      @dialog-opened="returnFocusToOpenBuilder"
      @ok="$emit('take-over')" />
  </div>
</template>
<script>
import {escapeHtml} from '../../js/NewsletterForm.js';

// The Content step of a stored newsletter: the page templates offered for newsletters, as one group of
// radios. It saves and picks nothing itself: Continue hands the selected template to its owner, which
// saves the newsletter, then goes on, makes the design from the template, or asks here to confirm that
// a design is replaced. "Open the page builder" hands the selected template to its owner too, which
// makes or replaces the design from it the same way before opening the builder on it, and asks here
// to confirm taking over from a manager editing it. While a save runs, nothing is selected
export default {
  props: {
    // The template the newsletter's design was made from, if it has one
    templateId: {
      type: Number,
      default: null,
    },
    hasDesign: {
      type: Boolean,
      default: false,
    },
    // The Newsletter template the product ships
    defaultTemplateId: {
      type: Number,
      default: null,
    },
    saving: {
      type: Boolean,
      default: false,
    },
    // Counts the times the owner asked to confirm that the newsletter's design is replaced
    replaceAsked: {
      type: Number,
      default: 0,
    },
    // Whether the last replace confirmation was asked by "Open the page builder"
    replaceAskedByBuilder: {
      type: Boolean,
      default: false,
    },
    // Counts the times the owner asked to confirm taking over from the manager editing the design
    takeOverAsked: {
      type: Number,
      default: 0,
    },
    // The manager editing the design, when the refused opening named them
    lockedBy: {
      type: String,
      default: null,
    },
    newsletterName: {
      type: String,
      default: '',
    },
  },
  data: () => ({
    loading: false,
    templates: [],
    selectedId: null,
  }),
  computed: {
    // One radio of the group takes the Tab key: the checked one, else the first
    focusableId() {
      return this.templates.find(template => template.id === this.selectedId)?.id || this.templates[0]?.id;
    },
    // The dialog renders its message as HTML: the names are text
    takeOverMessage() {
      return this.lockedBy
        ? this.$t('newsletters.content.takeOver.message', {0: escapeHtml(this.newsletterName), 1: escapeHtml(this.lockedBy)})
        : this.$t('newsletters.content.takeOver.messageUnknown', {0: escapeHtml(this.newsletterName)});
    },
  },
  watch: {
    replaceAsked() {
      this.$refs.replaceDialog.open();
    },
    takeOverAsked() {
      this.$refs.takeOverDialog.open();
    },
  },
  created() {
    this.loading = true;
    this.$newsletterService.getNewsletterTemplates()
      .then(templates => {
        // The shipped Newsletter template first, then the other shipped ones, then the others in the
        // order they come
        const rank = template => (template.id === this.defaultTemplateId && 2) || (template.system && 1) || 0;
        this.templates = (templates || [])
          .filter(template => !template.disabled && template.name)
          .sort((a, b) => rank(b) - rank(a));
        this.selectedId = this.preselectedId();
      })
      .catch(() => this.alert(this.$t('newsletters.error'), 'error'))
      .finally(() => this.loading = false);
  },
  methods: {
    // A newsletter with a design shows the template it was made from, none when that template is no
    // longer offered: Continue then replaces nothing. Without a design, the shipped Newsletter
    // template, else the first one offered
    preselectedId() {
      if (this.hasDesign) {
        return this.templates.find(template => template.id === this.templateId)?.id || null;
      }
      return (this.templates.find(template => template.id === this.defaultTemplateId) || this.templates[0])?.id || null;
    },
    illustrationSrc(template) {
      return template.illustrationId
        && `${eXo.env.portal.context}/${eXo.env.portal.rest}/v1/social/attachments/pageTemplate/${template.id}/${template.illustrationId}`
        || '/layout/images/page-templates/DefaultPreview.webp';
    },
    select(templateId) {
      if (!this.saving) {
        this.selectedId = templateId;
      }
    },
    // The arrow keys move the choice in the group and the focus with it, as in a group of radios
    moveSelection(event) {
      const forward = this.$vuetify.rtl ? ['ArrowLeft', 'ArrowDown'] : ['ArrowRight', 'ArrowDown'];
      const backward = this.$vuetify.rtl ? ['ArrowRight', 'ArrowUp'] : ['ArrowLeft', 'ArrowUp'];
      const step = (forward.includes(event.key) && 1) || (backward.includes(event.key) && -1) || 0;
      if (!step || !this.templates.length || this.saving) {
        return;
      }
      event.preventDefault();
      let from = this.templates.findIndex(template => template.id === this.selectedId);
      if (from < 0) {
        // No card is checked: a forward key takes the first card, a backward key the last
        from = step > 0 ? -1 : 0;
      }
      const next = this.templates[(from + step + this.templates.length) % this.templates.length];
      this.selectedId = next.id;
      this.$nextTick(() => this.$el.querySelector(`#newsletterTemplate${next.id}`)?.focus());
    },
    continueStep() {
      this.$emit('continue', this.selectedId);
    },
    // The confirmation is asked once a save or a refused pick has answered, when the control that had
    // the focus may no longer hold it. Closed without a replace, the dialog gives the focus back to the
    // button that asked; a replace leaves it to the pick's answer
    returnFocusToAsker() {
      const asker = this.replaceAskedByBuilder ? '#newsletterOpenBuilderButton' : '#newsletterContentContinueButton';
      this.$refs.replaceDialog.returnFocusTo(this.$el.querySelector(asker));
    },
    // Closed without taking over, the dialog gives the focus back to the button that asked
    returnFocusToOpenBuilder() {
      this.$refs.takeOverDialog.returnFocusTo(this.$el.querySelector('#newsletterOpenBuilderButton'));
    },
    alert(message, type) {
      document.dispatchEvent(new CustomEvent('alert-message', {detail: {alertType: type, alertMessage: message}}));
    },
  },
};
</script>
